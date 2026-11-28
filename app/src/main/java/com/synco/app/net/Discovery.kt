package com.synco.app.net

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Finds computers running Synco:
 *  - Wi-Fi: Bonjour/NSD, plus a quick scan of the local /24 subnet as a fallback
 *    (works even when Bonjour is blocked on the Mac or by the router).
 *  - Bluetooth: BLE scan for the Synco GATT service.
 */
class Discovery(private val context: Context) {
    private val _wifi = MutableStateFlow<List<Target>>(emptyList())
    val wifi: StateFlow<List<Target>> = _wifi

    private val _bluetooth = MutableStateFlow<List<Target>>(emptyList())
    val bluetooth: StateFlow<List<Target>> = _bluetooth

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var nsdListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var bleCallback: ScanCallback? = null
    private var scanJob: Job? = null

    fun start() {
        scope.cancel()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        _wifi.value = emptyList()
        _bluetooth.value = emptyList()
        startNsd()
        scanSubnet()
        startBle()
    }

    fun stop() {
        stopNsd()
        stopBle()
        scope.cancel()
    }

    private fun addWifi(t: Target) = _wifi.update { list ->
        val existing = list.indexOfFirst { it.host == t.host && it.port == t.port }
        when {
            existing < 0 -> list + t
            // Prefer the Bonjour name over an IP-only placeholder.
            list[existing].name == list[existing].host && t.name != t.host ->
                list.toMutableList().also { it[existing] = t }
            else -> list
        }
    }

    // ---------------------------------------------------------------- NSD / Bonjour

    private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val resolving = AtomicBoolean(false)

    private fun startNsd() {
        val nsd = context.getSystemService(NsdManager::class.java) ?: return
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        multicastLock = wifi?.createMulticastLock("synco-nsd")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                resolveQueue.add(service)
                resolveNext(nsd)
            }
        }
        nsdListener = listener
        runCatching { nsd.discoverServices(Proto.NSD_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    /** NsdManager can only resolve one service at a time on older Android versions. */
    @Suppress("DEPRECATION")
    private fun resolveNext(nsd: NsdManager) {
        if (!resolving.compareAndSet(false, true)) return
        val next = resolveQueue.poll() ?: run { resolving.set(false); return }
        nsd.resolveService(next, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                resolving.set(false)
                resolveNext(nsd)
            }

            override fun onServiceResolved(info: NsdServiceInfo) {
                val addr = if (Build.VERSION.SDK_INT >= 34) {
                    info.hostAddresses.firstOrNull { it is Inet4Address } ?: info.hostAddresses.firstOrNull()
                } else {
                    info.host
                }
                addr?.hostAddress?.let { host ->
                    addWifi(Target(TransportKind.WIFI, info.serviceName, host, info.port))
                }
                resolving.set(false)
                resolveNext(nsd)
            }
        })
    }

    private fun stopNsd() {
        val nsd = context.getSystemService(NsdManager::class.java)
        nsdListener?.let { runCatching { nsd?.stopServiceDiscovery(it) } }
        nsdListener = null
        resolveQueue.clear()
        resolving.set(false)
        runCatching { multicastLock?.release() }
        multicastLock = null
    }

    // ---------------------------------------------------------------- Subnet scan

    /** Probes every address in the phone's /24 on the Synco port. Takes ~1–2 s. */
    fun scanSubnet() {
        scanJob?.cancel()
        scanJob = scope.launch {
            _scanning.value = true
            try {
                val prefix = localSubnetPrefix() ?: return@launch
                val self = localIPv4()
                val gate = Semaphore(48)
                val jobs = (1..254).map { i ->
                    val host = "$prefix.$i"
                    launch {
                        if (host == self) return@launch
                        gate.withPermit { probe(host)?.let(::addWifi) }
                    }
                }
                jobs.forEach { it.join() }
                // Manually added hosts (may be on another subnet).
                com.synco.app.SyncoApplication.settings.manualHosts.forEach { entry ->
                    val host = entry.substringBefore(':')
                    val port = entry.substringAfter(':', "").toIntOrNull() ?: Proto.TCP_PORT
                    launch { probe(host, port)?.let(::addWifi) }
                }
            } finally {
                _scanning.value = false
            }
        }
    }

    private fun probe(host: String, port: Int = Proto.TCP_PORT): Target? {
        return runCatching { probeOrThrow(host, port) }.getOrNull()
    }

    private fun probeOrThrow(host: String, port: Int): Target? {
        Socket().use { s ->
            s.connect(InetSocketAddress(host, port), 350)
            s.soTimeout = 1200
            s.getOutputStream().apply { write((message("probe") + "\n").toByteArray()); flush() }
            val line = s.getInputStream().bufferedReader().readLine() ?: return null
            val o = JSONObject(line)
            if (o.optString("t") != "info") return null
            return Target(TransportKind.WIFI, o.optString("name", host), host, port)
        }
    }

    private fun localIPv4(): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        for (n in listOfNotNull(cm.activeNetwork)) {
            val caps = cm.getNetworkCapabilities(n) ?: continue
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) continue
            val addr = cm.getLinkProperties(n)?.linkAddresses
                ?.firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress }
            if (addr != null) return addr.address.hostAddress
        }
        return null
    }

    private fun localSubnetPrefix(): String? = localIPv4()?.substringBeforeLast('.')

    // ---------------------------------------------------------------- Bluetooth LE

    fun hasBluetoothPermission(): Boolean {
        val perms = if (Build.VERSION.SDK_INT >= 31) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return perms.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    fun isBluetoothOn(): Boolean =
        context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun startBle() {
        if (!hasBluetoothPermission() || bleCallback != null) return
        val scanner = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?.takeIf { it.isEnabled }?.bluetoothLeScanner ?: return
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val address = result.device.address
                val name = result.scanRecord?.deviceName
                    ?: runCatching { result.device.name }.getOrNull()
                    ?: "No Name"
                _bluetooth.update { list ->
                    val i = list.indexOfFirst { it.address == address }
                    val t = Target(TransportKind.BLUETOOTH, name, address = address)
                    when {
                        i < 0 -> list + t
                        list[i].name == "No Name" && name != "No Name" -> list.toMutableList().also { it[i] = t }
                        else -> list
                    }
                }
            }
        }
        val filters = listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(Proto.BLE_SERVICE)).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        runCatching { scanner.startScan(filters, settings, cb) }.onSuccess { bleCallback = cb }
    }

    @SuppressLint("MissingPermission")
    private fun stopBle() {
        val cb = bleCallback ?: return
        bleCallback = null
        runCatching {
            context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner?.stopScan(cb)
        }
    }
}
