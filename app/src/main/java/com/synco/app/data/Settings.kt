package com.synco.app.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject

/** A persisted value that is also Compose state, so the UI recomposes when it changes. */
class Pref<T>(private val load: () -> T, private val save: (T) -> Unit) {
    private val state = mutableStateOf(load())
    var value: T
        get() = state.value
        set(v) {
            state.value = v
            save(v)
        }
}

data class Bookmark(val name: String, val url: String)

enum class Panel(val key: String) {
    MEDIA("media"), APPS("apps"), WEB("web"), KEYBOARD("keyboard"),
    FN("fn"), CTRL("ctrl"), POWER("power"), CLIPBOARD("clipboard")
}

/** All user settings. Created once in [com.synco.app.SyncoApplication]. */
class Settings(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("synco", Context.MODE_PRIVATE)

    private fun bool(key: String, def: Boolean) =
        Pref({ sp.getBoolean(key, def) }, { sp.edit().putBoolean(key, it).apply() })

    private fun float(key: String, def: Float) =
        Pref({ sp.getFloat(key, def) }, { sp.edit().putFloat(key, it).apply() })

    private fun string(key: String, def: String) =
        Pref({ sp.getString(key, def) ?: def }, { sp.edit().putString(key, it).apply() })

    // Interface
    val mouseButtons = bool("mouseButtons", true)
    val gyroButton = bool("gyroButton", false)
    val scrollStrip = bool("scrollStrip", true)
    val leftHanded = bool("leftHanded", false)
    val enabledPanels = Pref(
        { (sp.getStringSet("panels", null) ?: Panel.entries.map { it.key }.toSet()).toSet() },
        { sp.edit().putStringSet("panels", it).apply() }
    )

    // Touchpad
    val trackingSpeed = float("trackingSpeed", 0.6f)
    val scrollSpeed = float("scrollSpeed", 0.4f)
    val naturalScroll = bool("naturalScroll", true)
    val buttonLock = bool("buttonLock", false)

    // Input
    val haptics = bool("haptics", true)
    val keyboardBuffer = bool("keyboardBuffer", false)
    val modifiersOnTap = bool("modifiersOnTap", false)

    // General
    val volumeButtons = bool("volumeButtons", false)
    val tapSounds = bool("tapSounds", false)
    val autoReconnect = bool("autoReconnect", false)
    val rememberCode = bool("rememberCode", true)
    val keepScreenOn = bool("keepScreenOn", true)
    val lockPortrait = bool("lockPortrait", false)

    // Appearance
    val wallpaper = string("wallpaper", "synco")

    val deviceName = string("deviceName", Build.MODEL ?: "Android")

    // Web bookmarks
    val bookmarks = Pref(
        {
            val raw = sp.getString("bookmarks", null)
            if (raw == null) {
                listOf(
                    Bookmark("YouTube", "https://www.youtube.com"),
                    Bookmark("Google", "https://www.google.com"),
                    Bookmark("GitHub", "https://github.com"),
                )
            } else {
                val arr = JSONArray(raw)
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    Bookmark(o.getString("name"), o.getString("url"))
                }
            }
        },
        { list ->
            val arr = JSONArray()
            list.forEach { arr.put(JSONObject().put("name", it.name).put("url", it.url)) }
            sp.edit().putString("bookmarks", arr.toString()).apply()
        }
    )

    // Connection memory
    var lastTarget: String?
        get() = sp.getString("lastTarget", null)
        set(v) = sp.edit().putString("lastTarget", v).apply()

    fun savedCode(targetId: String): String? = sp.getString("code:$targetId", null)
    fun saveCode(targetId: String, code: String?) {
        sp.edit().apply { if (code == null) remove("code:$targetId") else putString("code:$targetId", code) }.apply()
    }

    /** Manually added computers (IP addresses), so they show up in the list again. */
    var manualHosts: List<String>
        get() = sp.getString("manualHosts", "")!!.split(',').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("manualHosts", v.distinct().takeLast(8).joinToString(",")).apply()
}
