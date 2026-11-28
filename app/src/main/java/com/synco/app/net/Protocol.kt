package com.synco.app.net

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Shared constants. Keep in sync with the Mac app (Protocol.swift). */
object Proto {
    const val VERSION = 1
    const val TCP_PORT = 47390
    const val NSD_TYPE = "_synco._tcp."

    val BLE_SERVICE: UUID = UUID.fromString("2B3E2D41-2E29-4FA6-9B31-59648166BDFE")
    /** Phone -> Mac */
    val BLE_RX: UUID = UUID.fromString("66B2FD2F-AAAA-430F-8598-598ACD49F3BE")
    /** Mac -> Phone (notify) */
    val BLE_TX: UUID = UUID.fromString("14415C49-D0BA-4D53-93AA-D307E6836323")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}

/** Builds one protocol message: {"t": type, ...fields}. */
fun message(type: String, vararg fields: Pair<String, Any?>): String {
    val o = JSONObject().put("t", type)
    for ((k, v) in fields) {
        when (v) {
            null -> {}
            is Collection<*> -> if (v.isNotEmpty()) o.put(k, JSONArray(v))
            is Float -> o.put(k, round2(v.toDouble()))
            is Double -> o.put(k, round2(v))
            else -> o.put(k, v)
        }
    }
    return o.toString()
}

private fun round2(d: Double) = Math.round(d * 100.0) / 100.0

enum class TransportKind { WIFI, BLUETOOTH }

/** A computer the phone can connect to. */
data class Target(
    val kind: TransportKind,
    val name: String,
    val host: String = "",
    val port: Int = Proto.TCP_PORT,
    /** Bluetooth MAC address for BLE targets. */
    val address: String = "",
) {
    val id: String get() = if (kind == TransportKind.WIFI) "wifi:$host:$port" else "ble:$address"

    fun serialize(): String = JSONObject()
        .put("kind", kind.name).put("name", name).put("host", host)
        .put("port", port).put("address", address).toString()

    companion object {
        fun parse(s: String?): Target? = runCatching {
            val o = JSONObject(s!!)
            Target(
                TransportKind.valueOf(o.getString("kind")), o.getString("name"),
                o.optString("host"), o.optInt("port", Proto.TCP_PORT), o.optString("address"),
            )
        }.getOrNull()

        /** Parses the pairing QR code shown by the Mac app: synco://connect?host=…&port=…&name=…&code=… */
        fun fromPairingUri(raw: String): Pair<Target, String?>? {
            val uri = runCatching { android.net.Uri.parse(raw.trim()) }.getOrNull() ?: return null
            if (uri.scheme != "synco") return null
            val host = uri.getQueryParameter("host") ?: return null
            val port = uri.getQueryParameter("port")?.toIntOrNull() ?: Proto.TCP_PORT
            val name = uri.getQueryParameter("name") ?: host
            return Target(TransportKind.WIFI, name, host, port) to uri.getQueryParameter("code")
        }
    }
}
