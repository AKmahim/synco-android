package com.synco.app.net

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

/** Callbacks from a transport. Called on a background thread. */
interface TransportListener {
    fun onLine(line: String)
    fun onClosed(error: Throwable?)
}

/** A bidirectional, newline-delimited message pipe to the Mac. */
interface Transport {
    suspend fun connect()
    /** Sends one message; suspends until the transport accepted it. */
    suspend fun send(line: String)
    fun close()
}

// ---------------------------------------------------------------------------------------------
// Wi-Fi (TCP)
// ---------------------------------------------------------------------------------------------

class TcpTransport(
    private val host: String,
    private val port: Int,
    private val listener: TransportListener,
) : Transport {
    private var socket: Socket? = null
    private var out: OutputStream? = null
    @Volatile private var closed = false

    override suspend fun connect() = withContext(Dispatchers.IO) {
        val s = Socket()
        s.tcpNoDelay = true
        s.keepAlive = true
        s.connect(InetSocketAddress(host, port), 4000)
        socket = s
        out = BufferedOutputStream(s.getOutputStream())

        thread(name = "synco-tcp-reader", isDaemon = true) {
            var error: Throwable? = null
            try {
                val reader = s.getInputStream().bufferedReader(Charsets.UTF_8)
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isNotEmpty()) listener.onLine(line)
                }
            } catch (t: Throwable) {
                error = t
            }
            if (!closed) {
                closed = true
                listener.onClosed(error)
            }
        }
        Unit
    }

    override suspend fun send(line: String) = withContext(Dispatchers.IO) {
        val o = out ?: throw IOException("Not connected")
        o.write((line + "\n").toByteArray(Charsets.UTF_8))
        o.flush()
    }

    override fun close() {
        closed = true
        runCatching { socket?.close() }
    }
}

// ---------------------------------------------------------------------------------------------
// Bluetooth LE (GATT client)
// ---------------------------------------------------------------------------------------------

@SuppressLint("MissingPermission") // permissions are checked before a BleTransport is created
class BleTransport(
    private val context: Context,
    private val device: BluetoothDevice,
    private val listener: TransportListener,
) : Transport {
    private var gatt: BluetoothGatt? = null
    private var rx: BluetoothGattCharacteristic? = null
    @Volatile private var payloadSize = 20
    private val ready = CompletableDeferred<Unit>()
    @Volatile private var pendingWrite: CompletableDeferred<Boolean>? = null
    private val inbound = ByteArrayOutputStream()
    @Volatile private var closed = false

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                g.requestMtu(247)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                g.close()
                if (!ready.isCompleted) {
                    ready.completeExceptionally(IOException("Bluetooth connection failed (status $status)"))
                } else if (!closed) {
                    closed = true
                    listener.onClosed(IOException("Bluetooth disconnected"))
                }
                pendingWrite?.complete(false)
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            payloadSize = if (status == BluetoothGatt.GATT_SUCCESS) mtu - 3 else 20
            g.discoverServices()
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(Proto.BLE_SERVICE)
            val rxChar = service?.getCharacteristic(Proto.BLE_RX)
            val txChar = service?.getCharacteristic(Proto.BLE_TX)
            if (rxChar == null || txChar == null) {
                ready.completeExceptionally(IOException("Synco is not running on this computer"))
                g.disconnect()
                return
            }
            rx = rxChar
            g.setCharacteristicNotification(txChar, true)
            val cccd = txChar.getDescriptor(Proto.CCCD)
            if (cccd == null) {
                ready.complete(Unit)
                return
            }
            writeDescriptor(g, cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            ready.complete(Unit)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            pendingWrite?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        // API 33+
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            received(value)
        }

        // API < 33
        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            c.value?.let { received(it) }
        }
    }

    private fun received(bytes: ByteArray) {
        val lines = mutableListOf<String>()
        synchronized(inbound) {
            for (b in bytes) {
                if (b == '\n'.code.toByte()) {
                    lines += inbound.toString(Charsets.UTF_8.name())
                    inbound.reset()
                } else {
                    inbound.write(b.toInt())
                }
            }
        }
        lines.filter { it.isNotEmpty() }.forEach(listener::onLine)
    }

    @Suppress("DEPRECATION")
    override suspend fun connect() {
        gatt = withContext(Dispatchers.Main) {
            device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        }
        try {
            withTimeout(15_000) { ready.await() }
        } catch (t: Throwable) {
            close()
            throw if (t is IOException) t else IOException("Bluetooth connection timed out")
        }
    }

    override suspend fun send(line: String) {
        val bytes = (line + "\n").toByteArray(Charsets.UTF_8)
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(offset + payloadSize, bytes.size)
            writeChunk(bytes.copyOfRange(offset, end))
            offset = end
        }
    }

    private suspend fun writeChunk(chunk: ByteArray) {
        val g = gatt ?: throw IOException("Not connected")
        val c = rx ?: throw IOException("Not connected")
        repeat(50) {
            if (closed) throw IOException("Disconnected")
            val done = CompletableDeferred<Boolean>()
            pendingWrite = done
            if (writeCharacteristic(g, c, chunk)) {
                // Android reports completion even for write-without-response; wait for it so
                // the stack's single outstanding-operation slot is free again.
                withTimeoutOrNull(1_000) { done.await() }
                return
            }
            delay(4) // stack busy, retry shortly
        }
        throw IOException("Bluetooth write failed")
    }

    @Suppress("DEPRECATION")
    private fun writeCharacteristic(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray): Boolean {
        val type = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        return if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(c, value, type) == BluetoothGatt.GATT_SUCCESS
        } else {
            c.writeType = type
            c.value = value
            g.writeCharacteristic(c)
        }
    }

    @Suppress("DEPRECATION")
    private fun writeDescriptor(g: BluetoothGatt, d: BluetoothGattDescriptor, value: ByteArray) {
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(d, value)
        } else {
            d.value = value
            g.writeDescriptor(d)
        }
    }

    override fun close() {
        closed = true
        pendingWrite?.complete(false)
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
    }
}
