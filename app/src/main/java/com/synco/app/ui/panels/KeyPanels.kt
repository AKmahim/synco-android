package com.synco.app.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.automirrored.filled.ViewQuilt
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synco.app.SyncoApplication
import com.synco.app.net.RemoteClient
import com.synco.app.ui.ModifierState
import com.synco.app.ui.RColors

private fun sendKey(key: String, mods: ModifierState) {
    RemoteClient.key(key, mods.active())
    mods.consume()
}

// ---------------------------------------------------------------------------------------------
// Modifier row (the "Ctrl" toolbar toggle)
// ---------------------------------------------------------------------------------------------

@Composable
fun ModifierRow(mods: ModifierState) {
    val onTap = SyncoApplication.settings.modifiersOnTap.value
    Row(
        Modifier
            .fillMaxWidth()
            .background(RColors.Panel)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .height(50.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val windows = (RemoteClient.state.collectAsState().value as? com.synco.app.net.ConnState.Connected)?.isWindows == true
        val keys = if (windows) {
            listOf("Shift" to "shift", "Ctrl" to "ctrl", "Win" to "win", "Alt" to "option")
        } else {
            listOf("Shift" to "shift", "Ctrl" to "ctrl", "Cmd" to "cmd", "Option" to "option")
        }
        for ((label, key) in keys) {
            val mode = mods.mode(key)
            KeyButton(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                highlighted = mode != null,
                outlined = mode == ModifierState.Mode.Locked,
                // "Send Modifiers on Tap": tap sends the key itself, long-press makes it sticky.
                onLongClick = { mods.lock(key) },
                onClick = {
                    if (onTap && mode == null) RemoteClient.key(key) else mods.toggle(key)
                },
            ) { KeyLabel(label, 15) }
        }
        IconKey(Icons.AutoMirrored.Filled.ViewQuilt, "App switcher") { RemoteClient.system("appswitcher") }
        IconKey(Icons.Filled.Apps, if (windows) "Start" else "Launchpad") { RemoteClient.system("launchpad") }
        IconKey(Icons.Filled.DesktopWindows, "Show desktop") { RemoteClient.system("desktop") }
    }
}

@Composable
private fun RowScope.IconKey(icon: ImageVector, description: String, onClick: () -> Unit) {
    KeyButton(
        Modifier
            .weight(1f)
            .fillMaxHeight(),
        onClick = onClick,
    ) { Icon(icon, description, tint = RColors.TextPrimary) }
}

// ---------------------------------------------------------------------------------------------
// Fn / numeric keypad panel
// ---------------------------------------------------------------------------------------------

private data class PadKey(val fn: String?, val fnKey: String?, val num: String, val numKey: String)

@Composable
fun FnPanel(mods: ModifierState) {
    var numMode by rememberSaveable { mutableStateOf(false) }
    val keyHeight = 52.dp
    val gap = 6.dp

    @Composable
    fun RowScope.Plain(label: String, key: String, repeat: Boolean = false, size: Int = 16) {
        KeyButton(Modifier.weight(1f).height(keyHeight), repeat = repeat, onClick = { sendKey(key, mods) }) {
            KeyLabel(label, size)
        }
    }

    @Composable
    fun RowScope.IconPlain(icon: ImageVector, key: String) {
        KeyButton(Modifier.weight(1f).height(keyHeight), repeat = true, onClick = { sendKey(key, mods) }) {
            Icon(icon, key, tint = RColors.TextPrimary, modifier = Modifier.size(30.dp))
        }
    }

    @Composable
    fun RowScope.Pad(k: PadKey, weight: Float = 1f) {
        KeyButton(
            Modifier.weight(weight).height(keyHeight),
            onClick = { sendKey(if (numMode || k.fnKey == null) k.numKey else k.fnKey, mods) },
        ) {
            if (k.fn != null) {
                Text(
                    k.fn,
                    Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 4.dp),
                    color = if (numMode) RColors.TextSecondary else RColors.Accent,
                    fontSize = 12.sp,
                )
            }
            Text(
                k.num,
                Modifier.align(if (k.fn != null) Alignment.BottomEnd else Alignment.Center)
                    .padding(end = if (k.fn != null) 10.dp else 0.dp, bottom = if (k.fn != null) 4.dp else 0.dp),
                color = if (numMode || k.fn == null) RColors.TextPrimary else RColors.TextSecondary,
                fontSize = 19.sp,
            )
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .background(RColors.Panel)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        Column(Modifier.weight(6f), verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Plain("Esc", "esc")
                Plain("Tab", "tab")
                KeyButton(Modifier.weight(1f).height(keyHeight), onClick = { numMode = !numMode }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("FN", color = if (!numMode) RColors.Accent else RColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("NUM", color = if (numMode) RColors.Accent else RColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Pad(PadKey("F1", "f1", "⌫", "backspace"))
                Pad(PadKey("F2", "f2", "/", "kpdiv"))
                Pad(PadKey("F3", "f3", "*", "kpmul"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Plain("Insert", "insert", size = 14)
                Plain("Home", "home", size = 14)
                Plain("PgUp", "pageup", size = 14)
                Pad(PadKey("F4", "f4", "7", "kp7"))
                Pad(PadKey("F5", "f5", "8", "kp8"))
                Pad(PadKey("F6", "f6", "9", "kp9"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Plain("Delete", "delete", repeat = true, size = 14)
                Plain("End", "end", size = 14)
                Plain("PgDn", "pagedown", size = 14)
                Pad(PadKey("F7", "f7", "4", "kp4"))
                Pad(PadKey("F8", "f8", "5", "kp5"))
                Pad(PadKey("F9", "f9", "6", "kp6"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Spacer(Modifier.weight(1f))
                IconPlain(Icons.Filled.ArrowDropUp, "up")
                Spacer(Modifier.weight(1f))
                Pad(PadKey("F10", "f10", "1", "kp1"))
                Pad(PadKey("F11", "f11", "2", "kp2"))
                Pad(PadKey("F12", "f12", "3", "kp3"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                IconPlain(Icons.AutoMirrored.Filled.ArrowLeft, "left")
                IconPlain(Icons.Filled.ArrowDropDown, "down")
                IconPlain(Icons.AutoMirrored.Filled.ArrowRight, "right")
                // "0" spans two columns
                Pad(PadKey(null, null, "0", "kp0"), weight = 2f)
                Pad(PadKey(null, null, ".", "kpdot"))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
            Row { Plain("−", "kpminus", size = 20) }
            Row { Plain("+", "kpplus", size = 20) }
            Row { Plain("=", "kpequals", size = 20) }
            KeyButton(
                Modifier
                    .fillMaxWidth()
                    .height(keyHeight * 2 + gap),
                onClick = { sendKey("kpenter", mods) },
            ) {
                Column(Modifier.fillMaxSize().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("enter", color = RColors.TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    Text("return", color = RColors.TextPrimary, fontSize = 14.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Keyboard panel: drives the phone's soft keyboard and forwards what you type.
// ---------------------------------------------------------------------------------------------

/** Text kept in the hidden field so backspace on an "empty" field still produces an event. */
private const val SENTINEL = "        "

@Composable
fun KeyboardPanel(mods: ModifierState) {
    val buffered = SyncoApplication.settings.keyboardBuffer.value
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(RColors.Panel)
    ) {
        // Extra keys the phone keyboard lacks
        Row(
            Modifier
                .fillMaxWidth()
                .padding(6.dp)
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SmallKey("esc", mods) { KeyLabel("Esc", 14) }
            SmallKey("tab", mods) { KeyLabel("Tab", 14) }
            SmallKey("left", mods, repeat = true) { Icon(Icons.AutoMirrored.Filled.ArrowLeft, null, tint = RColors.TextPrimary) }
            SmallKey("up", mods, repeat = true) { Icon(Icons.Filled.ArrowDropUp, null, tint = RColors.TextPrimary) }
            SmallKey("down", mods, repeat = true) { Icon(Icons.Filled.ArrowDropDown, null, tint = RColors.TextPrimary) }
            SmallKey("right", mods, repeat = true) { Icon(Icons.AutoMirrored.Filled.ArrowRight, null, tint = RColors.TextPrimary) }
            SmallKey("backspace", mods, repeat = true) { Icon(Icons.AutoMirrored.Filled.Backspace, null, tint = RColors.TextPrimary, modifier = Modifier.size(18.dp)) }
            SmallKey("return", mods) { Icon(Icons.AutoMirrored.Filled.KeyboardReturn, null, tint = RColors.TextPrimary, modifier = Modifier.size(18.dp)) }
        }

        if (buffered) BufferedInput(focus) else DirectInput(focus, mods)
    }
}

@Composable
private fun RowScope.SmallKey(key: String, mods: ModifierState, repeat: Boolean = false, content: @Composable () -> Unit) {
    KeyButton(
        Modifier
            .weight(1f)
            .fillMaxHeight(),
        repeat = repeat,
        onClick = { sendKey(key, mods) },
    ) { content() }
}

/** Every keystroke is sent immediately. Handles IME composition by diffing the field. */
@Composable
private fun DirectInput(focus: FocusRequester, mods: ModifierState) {
    var value by remember { mutableStateOf(TextFieldValue(SENTINEL, TextRange(SENTINEL.length))) }

    BasicTextField(
        value = value,
        onValueChange = { next ->
            val old = value.text
            val new = next.text
            var p = 0
            while (p < old.length && p < new.length && old[p] == new[p]) p++
            repeat(old.length - p) { RemoteClient.key("backspace") }
            val inserted = new.substring(p)
            if (inserted.isNotEmpty()) {
                val active = mods.active()
                if (active.isNotEmpty() && inserted.length == 1) {
                    // e.g. Cmd + c → shortcut
                    RemoteClient.key(inserted, active)
                    mods.consume()
                } else {
                    RemoteClient.text(inserted)
                }
            }
            // Keep the field short; reset when nothing is being composed.
            value = if (next.composition == null && (new.length < 2 || new.length > 40 || '\n' in new)) {
                TextFieldValue(SENTINEL, TextRange(SENTINEL.length))
            } else {
                next
            }
        },
        modifier = Modifier
            .size(1.dp)
            .focusRequester(focus),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.None,
        ),
        textStyle = TextStyle(color = Color.Transparent),
        singleLine = false,
    )
}

/** "Keyboard Buffer" mode: type freely, then send everything with Return. */
@Composable
private fun BufferedInput(focus: FocusRequester) {
    var text by remember { mutableStateOf("") }
    fun send() {
        if (text.isNotEmpty()) RemoteClient.text(text)
        RemoteClient.key("return")
        text = ""
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.replace("\n", "") },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus),
            placeholder = { Text("Type, then press Return to send") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
        )
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = { send() }) {
            Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = RColors.Accent)
        }
    }
}
