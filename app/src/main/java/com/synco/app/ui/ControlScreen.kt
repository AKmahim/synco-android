package com.synco.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopMac
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synco.app.SyncoApplication
import com.synco.app.data.Panel
import com.synco.app.net.ConnState
import com.synco.app.net.RemoteClient
import com.synco.app.ui.panels.AppsPanel
import com.synco.app.ui.panels.ClipboardPanel
import com.synco.app.ui.panels.FnPanel
import com.synco.app.ui.panels.KeyboardPanel
import com.synco.app.ui.panels.MediaPanel
import com.synco.app.ui.panels.ModifierRow
import com.synco.app.ui.panels.PowerPanel
import com.synco.app.ui.panels.WebPanel
import kotlinx.coroutines.delay

/** Sticky modifier keys (Shift/Ctrl/Cmd/Option) toggled from the Ctrl row. */
@Stable
class ModifierState {
    enum class Mode { OneShot, Locked }

    private val modes = mutableStateMapOf<String, Mode>()

    fun mode(key: String): Mode? = modes[key]
    fun active(): List<String> = modes.keys.toList()

    fun toggle(key: String) {
        modes[key] = when (modes[key]) {
            null -> Mode.OneShot
            Mode.OneShot -> Mode.Locked
            Mode.Locked -> return run { modes.remove(key) }
        }
    }

    fun lock(key: String) { modes[key] = Mode.Locked }

    /** Called after a key/click used the modifiers: one-shot ones are released. */
    fun consume() {
        modes.filterValues { it == Mode.OneShot }.keys.toList().forEach { modes.remove(it) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlScreen(onOpenComputers: () -> Unit, onOpenSettings: () -> Unit) {
    val settings = SyncoApplication.settings
    val state by RemoteClient.state.collectAsState()
    val focus by RemoteClient.focus.collectAsState()
    val mods = remember { ModifierState() }
    var activePanel by rememberSaveable { mutableStateOf<String?>(null) }
    var ctrlRow by rememberSaveable { mutableStateOf(false) }
    val leftHanded = settings.leftHanded.value

    // Closing the system keyboard (back gesture) also closes the keyboard panel.
    val imeVisible = WindowInsets.isImeVisible
    var imeWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeWasVisible && !imeVisible && activePanel == Panel.KEYBOARD.key) {
            delay(100)
            activePanel = null
        }
        imeWasVisible = imeVisible
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(RColors.Panel)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom))
    ) {
        // ---- Trackpad area
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Wallpaper(settings.wallpaper.value, Modifier.fillMaxSize())
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                TopBar(state, focus, onOpenComputers)
                Row(Modifier.weight(1f)) {
                    if (leftHanded && settings.scrollStrip.value) ScrollStrip(Modifier)
                    Touchpad(
                        Modifier
                            .weight(1f)
                            .fillMaxSize(), mods
                    )
                    if (!leftHanded && settings.scrollStrip.value) ScrollStrip(Modifier)
                }
            }
            if (settings.gyroButton.value) {
                GyroButton(
                    Modifier
                        .align(if (leftHanded) Alignment.BottomEnd else Alignment.BottomStart)
                        .padding(16.dp)
                )
            }
            StatusOverlay(state, onOpenComputers, Modifier.align(Alignment.Center))
        }

        // ---- Mouse buttons
        if (settings.mouseButtons.value) MouseButtons(mods, leftHanded)

        // ---- Toolbar
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Palette.Border)
        )
        Toolbar(
            activePanel = activePanel,
            ctrlRow = ctrlRow,
            onSelect = { key ->
                if (key == Panel.CTRL.key) ctrlRow = !ctrlRow
                else activePanel = if (activePanel == key) null else key
            },
            onOpenComputers = onOpenComputers,
            onOpenSettings = onOpenSettings,
        )

        // ---- Panels
        if (ctrlRow) ModifierRow(mods)
        when (activePanel) {
            Panel.MEDIA.key -> MediaPanel()
            Panel.APPS.key -> AppsPanel()
            Panel.WEB.key -> WebPanel()
            Panel.KEYBOARD.key -> KeyboardPanel(mods)
            Panel.FN.key -> FnPanel(mods)
            Panel.POWER.key -> PowerPanel()
            Panel.CLIPBOARD.key -> ClipboardPanel()
        }
    }
}

@Composable
private fun TopBar(state: ConnState, focus: com.synco.app.net.FocusInfo?, onClick: () -> Unit) {
    val name = (state as? ConnState.Connected)?.computerName ?: "Not connected"
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.Surface.copy(alpha = 0.92f))
            .border(1.dp, Palette.Border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Icon(
                if ((state as? ConnState.Connected)?.isWindows == true) Icons.Filled.Computer else Icons.Filled.DesktopMac,
                null, tint = Palette.TextMuted, modifier = Modifier.size(22.dp),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (state is ConnState.Connected) Palette.Accent else Palette.Danger)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            name,
            Modifier.weight(1f, fill = false),
            color = Palette.Text,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (focus != null && focus.app.isNotEmpty()) {
            Text("  ·  ", color = Palette.TextMuted)
            focus.icon?.let {
                Image(it, null, Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                focus.title.ifEmpty { focus.app },
                Modifier.weight(1f),
                color = Palette.Text,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.TextMuted)
    }
}

@Composable
private fun StatusOverlay(state: ConnState, onOpenComputers: () -> Unit, modifier: Modifier) {
    val message: String
    var busy = false
    when (state) {
        is ConnState.Connected -> {
            if (state.accessibilityOk) return
            message = "Allow Synco in System Settings → Privacy & Security → Accessibility on ${state.computerName} so it can control the pointer."
        }
        is ConnState.Connecting -> { message = "Reconnecting to ${state.target.name}…"; busy = true }
        is ConnState.Failed -> message = "Connection lost: ${state.message}"
        is ConnState.NeedCode -> message = "A connection code is needed."
        ConnState.Idle -> message = "Not connected"
    }
    Column(
        modifier
            .padding(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.Surface.copy(alpha = 0.94f))
            .border(1.dp, Palette.Border, RoundedCornerShape(10.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
        else Icon(Icons.Filled.Warning, null, tint = Palette.Danger)
        Spacer(Modifier.height(12.dp))
        Text(message, color = Palette.Text, fontSize = 14.sp)
        if (state !is ConnState.Connected) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenComputers) { Text("Computers") }
        }
    }
}

/** Left / middle / right buttons. Press = button down, release = button up (so you can drag). */
@Composable
private fun MouseButtons(mods: ModifierState, leftHanded: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(76.dp)
            .background(Palette.Base)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val order = if (leftHanded) listOf("r", "m", "l") else listOf("l", "m", "r")
        for (b in order) {
            MouseButton(b, mods, Modifier.weight(if (b == "m") 0.14f else 0.43f))
        }
    }
}

@Composable
private fun MouseButton(button: String, mods: ModifierState, modifier: Modifier) {
    val view = LocalView.current
    val lockEnabled = SyncoApplication.settings.buttonLock.value
    var pressed by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf(false) }

    Box(
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed || locked) RColors.KeyPressed else RColors.MouseButton)
            .border(
                if (locked) 2.dp else 1.dp,
                if (locked) Palette.Accent else Palette.Border,
                RoundedCornerShape(8.dp),
            )
            .pointerInput(lockEnabled) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    Feedback.tap(view)
                    if (locked) {
                        // Any tap releases a locked button.
                        waitForUpOrCancellation()
                        RemoteClient.mouse(button, "up", mods.active())
                        locked = false
                    } else {
                        RemoteClient.mouse(button, "down", mods.active())
                        val up = waitForUpOrCancellation()
                        val held = (up?.uptimeMillis ?: down.uptimeMillis) - down.uptimeMillis
                        if (lockEnabled && held >= 1000) {
                            locked = true // keep it pressed for dragging
                            Feedback.heavy(view)
                        } else {
                            RemoteClient.mouse(button, "up", mods.active())
                        }
                    }
                    mods.consume()
                    pressed = false
                }
            }
    )
}

@Composable
private fun Toolbar(
    activePanel: String?,
    ctrlRow: Boolean,
    onSelect: (String) -> Unit,
    onOpenComputers: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val enabled = SyncoApplication.settings.enabledPanels.value
    var menu by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .background(RColors.Toolbar)
            .height(60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ToolbarIcon(Icons.Filled.Menu, "Menu", selected = false) { menu = true }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Computers") }, onClick = { menu = false; onOpenComputers() })
                DropdownMenuItem(text = { Text("Settings") }, onClick = { menu = false; onOpenSettings() })
                DropdownMenuItem(text = { Text("Disconnect") }, onClick = { menu = false; RemoteClient.disconnect(); onOpenComputers() })
            }
        }
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (p in Panel.entries) {
                if (p.key !in enabled) continue
                val selected = if (p == Panel.CTRL) ctrlRow else activePanel == p.key
                when (p) {
                    Panel.MEDIA -> ToolbarIcon(Icons.Outlined.PlayCircle, "Media", selected) { onSelect(p.key) }
                    Panel.APPS -> ToolbarIcon(Icons.Outlined.Apps, "Apps", selected) { onSelect(p.key) }
                    Panel.WEB -> ToolbarIcon(Icons.Outlined.Language, "Web", selected) { onSelect(p.key) }
                    Panel.KEYBOARD -> ToolbarIcon(Icons.Outlined.Keyboard, "Keyboard", selected) { onSelect(p.key) }
                    Panel.FN -> ToolbarLabel("Fn", selected) { onSelect(p.key) }
                    Panel.CTRL -> ToolbarLabel("Ctrl", selected) { onSelect(p.key) }
                    Panel.POWER -> ToolbarIcon(Icons.Outlined.PowerSettingsNew, "Power", selected) { onSelect(p.key) }
                    Panel.CLIPBOARD -> ToolbarIcon(Icons.Outlined.ContentPaste, "Clipboard", selected) { onSelect(p.key) }
                }
            }
        }
    }
}

@Composable
private fun ToolbarIcon(icon: ImageVector, description: String, selected: Boolean, onClick: () -> Unit) {
    ToolbarSlot(selected, onClick) {
        Icon(icon, description, tint = if (selected) Palette.Accent else RColors.IconMuted, modifier = Modifier.size(26.dp))
    }
}

/** A toolbar cell; the selected one sits on a soft purple pill. */
@Composable
private fun ToolbarSlot(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(width = 64.dp, height = 56.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 52.dp, height = 40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) Palette.Accent.copy(alpha = 0.14f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun ToolbarLabel(label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Palette.Accent else RColors.IconMuted
    ToolbarSlot(selected, onClick) {
        Box(
            Modifier
                .border(1.dp, color, RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
