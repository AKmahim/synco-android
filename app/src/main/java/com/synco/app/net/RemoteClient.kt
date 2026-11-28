package com.synco.app.net

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.synco.app.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.cancellation.CancellationException

sealed interface ConnState {
    data object Idle : ConnState
    data class Connecting(val target: Target, val reconnecting: Boolean = false) : ConnState
    data class Connected(
        val target: Target,
        val computerName: String,
        val accessibilityOk: Boolean,
        /** "macOS" or "Windows": decides labels like Cmd/Option vs Win/Alt. */
        val os: String = "macOS",
    ) : ConnState {
        val isWindows: Boolean get() = os.equals("Windows", ignoreCase = true)
    }
    data class NeedCode(val target: Target, val wrongCode: Boolean) : ConnState
    data class Failed(val target: Target, val message: String) : ConnState
}

data class FocusInfo(val app: String, val title: String, val icon: ImageBitmap?)
data class RemoteApp(val id: String, val name: String, val running: Boolean, val icon: ImageBitmap?)
data class AppList(val dock: List<RemoteApp>, val other: List<RemoteApp>)

/**
 * The single connection to a computer (Mac or Windows PC). UI code calls the input helpers (move, click, key, …);
 * mouse/scroll deltas are coalesced so a slow link never builds up a backlog.
 */
@SuppressLint("StaticFieldLeak") // holds the application context only
object RemoteClient {
    private lateinit var appContext: Context
    private lateinit var settings: Settings
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow<ConnState>(ConnState.Idle)
    val state: StateFlow<ConnState> = _state

    private val _focus = MutableStateFlow<FocusInfo?>(null)
    val focus: StateFlow<FocusInfo?> = _focus

    private val _apps = MutableStateFlow<AppList?>(null)
    val apps: StateFlow<AppList?> = _apps

    private val _clipboard = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val clipboard: SharedFlow<String> = _clipboard

    private var transport: Transport? = null
    private var connectJob: Job? = null
    private var senderJob: Job? = null
    private var pingJob: Job? = null
    private var userClosed = false
    private var helloReply: kotlinx.coroutines.CompletableDeferred<JSONObject>? = null
    @Volatile private var lastReceived = 0L

    // Outgoing
    private var outbox = Channel<String>(Channel.UNLIMITED)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val lock = Any()
    private var moveX = 0f
    private var moveY = 0f
    private var scrollX = 0f
    private var scrollY = 0f

    fun init(context: Context, settings: Settings) {
        appContext = context.applicationContext
        this.settings = settings
    }

    val isConnected: Boolean get() = _state.value is ConnState.Connected

    // -----------------------------------------------------------------------------------------
    // Connection lifecycle
    // -----------------------------------------------------------------------------------------

    fun connect(target: Target, code: String? = null) {
        val previous = connectJob
        connectJob = scope.launch {
            previous?.cancelAndJoin()
            teardown()
            userClosed = false
            runConnection(target, code, reconnecting = false)
        }
    }

    fun disconnect() {
        userClosed = true
        connectJob?.cancel()
        scope.launch { teardown() }
        _state.value = ConnState.Idle
        _focus.value = null
    }

    /** Clears an error / code prompt without connecting. */
    fun reset() {
        if (_state.value !is ConnState.Connected) _state.value = ConnState.Idle
    }

    private suspend fun runConnection(target: Target, explicitCode: String?, reconnecting: Boolean) {
        var attempt = 0
        var isReconnect = reconnecting
        while (scope.isActive && !userClosed) {
            _state.value = ConnState.Connecting(target, isReconnect)
            val code = explicitCode ?: settings.savedCode(target.id)
            val result = try {
                openSession(target, code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                SessionResult.Error(e.message ?: "Could not connect")
            }

            when (result) {
                is SessionResult.Authenticated -> {
                    attempt = 0
                    if (code != null && settings.rememberCode.value) settings.saveCode(target.id, code)
                    settings.lastTarget = target.serialize()
                    _state.value = ConnState.Connected(target, result.name, result.accessibilityOk, result.os)
                    request("focus")
                    // Suspend until the link drops.
                    val reason = awaitClose()
                    teardown()
                    if (userClosed) return
                    _focus.value = null
                    isReconnect = true
                    if (reason != null) delay(300)
                }
                is SessionResult.NeedCode -> {
                    teardown()
                    if (result.wrong) settings.saveCode(target.id, null)
                    _state.value = ConnState.NeedCode(target, wrongCode = result.wrong)
                    return
                }
                is SessionResult.Error -> {
                    teardown()
                    attempt++
                    // First connection: fail fast. After a drop: keep retrying for a while.
                    if (!isReconnect || attempt >= 8) {
                        _state.value = ConnState.Failed(target, result.message)
                        return
                    }
                    delay(minOf(500L * attempt, 3_000L))
                }
            }
        }
    }

    private sealed interface SessionResult {
        data class Authenticated(val name: String, val accessibilityOk: Boolean, val os: String) : SessionResult
        data class NeedCode(val wrong: Boolean) : SessionResult
        data class Error(val message: String) : SessionResult
    }

    private val closed = Channel<Throwable?>(Channel.CONFLATED)

    private suspend fun awaitClose(): Throwable? = closed.receive()

    /** Incremented on every teardown so callbacks from an old link are ignored. */
    @Volatile private var generation = 0

    private fun listenerFor(gen: Int) = object : TransportListener {
        override fun onLine(line: String) {
            if (gen != generation) return
            lastReceived = System.currentTimeMillis()
            handleIncoming(line)
        }

        override fun onClosed(error: Throwable?) {
            if (gen != generation) return
            closed.trySend(error)
            helloReply?.completeExceptionally(error ?: java.io.IOException("Connection closed"))
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun openSession(target: Target, code: String?): SessionResult {
        // Drain any stale close signal from a previous link.
        closed.tryReceive()
        val listener = listenerFor(generation)
        val t: Transport = when (target.kind) {
            TransportKind.WIFI -> TcpTransport(target.host, target.port, listener)
            TransportKind.BLUETOOTH -> {
                val manager = appContext.getSystemService(BluetoothManager::class.java)
                val adapter = manager?.adapter ?: return SessionResult.Error("Bluetooth is not available")
                if (!adapter.isEnabled) return SessionResult.Error("Bluetooth is turned off")
                BleTransport(appContext, adapter.getRemoteDevice(target.address), listener)
            }
        }
        transport = t
        val reply = kotlinx.coroutines.CompletableDeferred<JSONObject>()
        helloReply = reply
        t.connect()
        lastReceived = System.currentTimeMillis()
        t.send(message("hello", "name" to settings.deviceName.value, "code" to (code ?: ""), "v" to Proto.VERSION))

        val msg = withTimeoutOrNull(8_000) { reply.await() }
            ?: return SessionResult.Error("The computer did not respond")
        return when (msg.optString("t")) {
            "welcome" -> {
                startSender(t)
                startPing()
                SessionResult.Authenticated(msg.optString("name", target.name), msg.optBoolean("ax", true), msg.optString("os", "macOS"))
            }
            "auth" -> SessionResult.NeedCode(wrong = msg.optString("reason") == "wrong")
            else -> SessionResult.Error("Unexpected reply")
        }
    }

    private suspend fun teardown() {
        generation++
        senderJob?.cancel()
        pingJob?.cancel()
        senderJob = null
        pingJob = null
        transport?.close()
        transport = null
        helloReply = null
        outbox.close()
        outbox = Channel(Channel.UNLIMITED)
        synchronized(lock) { moveX = 0f; moveY = 0f; scrollX = 0f; scrollY = 0f }
    }

    private fun startSender(t: Transport) {
        val box = outbox
        senderJob = scope.launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    wake.receive()
                    while (true) {
                        val mv = takeMove()
                        if (mv != null) t.send(mv)
                        val sc = takeScroll()
                        if (sc != null) t.send(sc)
                        val m = box.tryReceive().getOrNull()
                        if (m != null) t.send(m)
                        if (mv == null && sc == null && m == null) break
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                closed.trySend(e)
            }
        }
    }

    private fun startPing() {
        pingJob = scope.launch {
            while (isActive) {
                delay(4_000)
                enqueue(message("ping"))
                // Nothing heard for a while (Wi-Fi dropped without a TCP reset): reconnect.
                if (System.currentTimeMillis() - lastReceived > 14_000) {
                    closed.trySend(java.io.IOException("Connection timed out"))
                    return@launch
                }
            }
        }
    }

    private fun takeMove(): String? = synchronized(lock) {
        if (moveX == 0f && moveY == 0f) return null
        val m = message("m", "x" to moveX, "y" to moveY)
        moveX = 0f; moveY = 0f
        m
    }

    private fun takeScroll(): String? = synchronized(lock) {
        if (scrollX == 0f && scrollY == 0f) return null
        val m = message("s", "x" to scrollX, "y" to scrollY)
        scrollX = 0f; scrollY = 0f
        m
    }

    // -----------------------------------------------------------------------------------------
    // Incoming
    // -----------------------------------------------------------------------------------------

    private fun handleIncoming(line: String) {
        val msg = runCatching { JSONObject(line) }.getOrNull() ?: return
        when (msg.optString("t")) {
            "welcome", "auth" -> helloReply?.complete(msg)
            "focus" -> {
                _focus.value = FocusInfo(msg.optString("app"), msg.optString("title"), decodeIcon(msg.optString("icon")))
                val s = _state.value
                if (s is ConnState.Connected && msg.has("ax") && s.accessibilityOk != msg.optBoolean("ax")) {
                    _state.value = s.copy(accessibilityOk = msg.optBoolean("ax"))
                }
            }
            "apps" -> {
                fun parse(key: String): List<RemoteApp> {
                    val arr = msg.optJSONArray(key) ?: return emptyList()
                    return (0 until arr.length()).map {
                        val o = arr.getJSONObject(it)
                        RemoteApp(o.optString("id"), o.optString("name"), o.optBoolean("running"), decodeIcon(o.optString("icon")))
                    }
                }
                _apps.value = AppList(parse("dock"), parse("other"))
            }
            "clip" -> _clipboard.tryEmit(msg.optString("s"))
        }
    }

    private fun decodeIcon(b64: String?): ImageBitmap? {
        if (b64.isNullOrEmpty()) return null
        return runCatching {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    // -----------------------------------------------------------------------------------------
    // Outgoing helpers used by the UI
    // -----------------------------------------------------------------------------------------

    private fun enqueue(line: String) {
        if (senderJob == null) return
        outbox.trySend(line)
        wake.trySend(Unit)
    }

    fun move(dx: Float, dy: Float) {
        if (senderJob == null) return
        synchronized(lock) { moveX += dx; moveY += dy }
        wake.trySend(Unit)
    }

    /** [dx]/[dy] in scroll pixels; positive y scrolls towards the top of the document. */
    fun scroll(dx: Float, dy: Float) {
        if (senderJob == null) return
        synchronized(lock) { scrollX += dx; scrollY += dy }
        wake.trySend(Unit)
    }

    /** [button]: "l", "r" or "m". [action]: "click", "down", "up" or "dbl". */
    fun mouse(button: String, action: String, modifiers: Collection<String> = emptyList(), clickCount: Int? = null) =
        enqueue(message("b", "b" to button, "a" to action, "m" to modifiers, "n" to clickCount))

    fun key(key: String, modifiers: Collection<String> = emptyList()) =
        enqueue(message("k", "k" to key, "m" to modifiers))

    fun text(s: String) = enqueue(message("txt", "s" to s))
    fun media(k: String) = enqueue(message("media", "k" to k))
    fun system(action: String) = enqueue(message("sys", "a" to action))
    fun openApp(id: String) = enqueue(message("open", "id" to id))
    fun openUrl(url: String) = enqueue(message("url", "u" to url))
    fun setClipboard(s: String) = enqueue(message("clip.set", "s" to s))
    fun request(type: String) = enqueue(message(type))
}
