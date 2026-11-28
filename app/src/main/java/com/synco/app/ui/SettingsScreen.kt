package com.synco.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synco.app.BuildConfigInfo
import com.synco.app.SyncoApplication
import com.synco.app.data.Panel
import com.synco.app.data.Pref

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val s = SyncoApplication.settings
    val context = LocalContext.current
    var customizePanels by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (importWallpaper(context, uri)) {
                // A new id forces the wallpaper to reload.
                s.wallpaper.value = "photo:${System.currentTimeMillis()}"
            } else {
                Toast.makeText(context, "Couldn't load that photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(RColors.SectionHeader)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(RColors.Background)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(Icons.AutoMirrored.Filled.ArrowBackIos, "Back", tint = Palette.Text, onClick = onBack)
            Text(
                "Settings",
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = RColors.TextPrimary,
            )
            Spacer(Modifier.size(44.dp))
        }

        LazyColumn(Modifier.weight(1f)) {
            item { Header("Interface") }
            item { NavRow("Customize Panels", null) { customizePanels = true } }
            item { SwitchRow("Mouse Buttons", null, s.mouseButtons) }
            item { SwitchRow("Gyro Mouse Button", "Move the cursor by tilting your phone", s.gyroButton) }
            item { SwitchRow("One-Hand Slider", "Scroll strip beside the touchpad", s.scrollStrip) }
            item { SwitchRow("Left-Handed Mode", "Flip mouse layout and controls", s.leftHanded) }

            item { Header("Touchpad") }
            item { SliderRow("Tracking Speed", "Sensitivity of mouse tracking finger movement", s.trackingSpeed) }
            item { SliderRow("Scrolling Speed", "Responsiveness of content to scroll input", s.scrollSpeed) }
            item { SwitchRow("Scrolling Direction: Natural", "Content tracks finger movement", s.naturalScroll) }
            item { SwitchRow("Mouse Button Lock", "Hold a mouse button 1 second to keep it pressed for dragging", s.buttonLock) }

            item { Header("Input") }
            item { SwitchRow("Show Input Feedback", "Vibrate on taps and key presses", s.haptics) }
            item { SwitchRow("Keyboard Buffer", "Buffer input and press Return to send", s.keyboardBuffer) }
            item { SwitchRow("Send Modifiers on Tap", "Tap to send; long-press to activate", s.modifiersOnTap) }

            item { Header("General") }
            item { SwitchRow("Use Volume Buttons", "Control computer volume with phone buttons", s.volumeButtons) }
            item { SwitchRow("Tap Sounds", null, s.tapSounds) }
            item { SwitchRow("Auto-Reconnect", "Reconnect to the last computer on launch", s.autoReconnect) }
            item { SwitchRow("Remember Connection Code", "Save code for future connections", s.rememberCode) }
            item { SwitchRow("Disable Screen Sleep", "Keep the screen on while using the remote", s.keepScreenOn) }
            item { SwitchRow("Lock Portrait Orientation", null, s.lockPortrait) }
            item { NavRow("Device Name", s.deviceName.value) { editName = true } }

            item { Header("Appearance") }
            item {
                Column(
                    Modifier
                        .background(RColors.Row)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (row in wallpaperPresets.chunked(4)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (p in row) {
                                val selected = s.wallpaper.value == p.id
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .then(if (selected) Modifier.border(2.dp, RColors.Accent, RoundedCornerShape(6.dp)) else Modifier)
                                        .clickable { s.wallpaper.value = p.id },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Wallpaper(p.id, Modifier.fillMaxSize())
                                    if (selected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(36.dp))
                                }
                            }
                        }
                    }
                }
            }
            item {
                NavRow(
                    "Wallpaper from Photos",
                    if (s.wallpaper.value.startsWith("photo")) "In use" else null,
                ) {
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }

            item { Header("Help") }
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(RColors.Row)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (line in listOf(
                        "One finger: move the pointer · tap to click",
                        "Tap, then tap-and-hold and move: drag",
                        "Two fingers: scroll · two-finger tap: right click",
                        "Three fingers: swipe up for Mission Control, down for App Exposé, left/right to switch Spaces",
                        "Ctrl toolbar button: sticky Shift/Ctrl/Cmd/Option. Tap once for the next key, twice to lock.",
                    )) {
                        Text("• $line", color = RColors.TextSecondary, fontSize = 14.sp)
                    }
                }
            }
            item {
                Text(
                    "Synco ${BuildConfigInfo.versionName(context)}",
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    textAlign = TextAlign.Center,
                    color = RColors.TextSecondary,
                    fontSize = 13.sp,
                )
            }
        }
    }

    if (customizePanels) CustomizePanelsDialog { customizePanels = false }
    if (editName) DeviceNameDialog { editName = false }
}

@Composable
private fun Header(title: String) {
    Column(Modifier.background(RColors.SectionHeader)) {
        Text(
            title,
            Modifier.padding(start = 20.dp, top = 28.dp, bottom = 8.dp),
            color = Palette.TextMuted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
        )
        HorizontalDivider(color = RColors.Divider)
    }
}

@Composable
private fun RowShell(onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(RColors.Row)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) { content() }
        HorizontalDivider(color = RColors.Divider)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, pref: Pref<Boolean>) {
    RowShell(onClick = { pref.value = !pref.value }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = RColors.TextPrimary, fontSize = 17.sp)
                if (subtitle != null) Text(subtitle, color = RColors.TextSecondary, fontSize = 13.sp)
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = pref.value,
                onCheckedChange = { pref.value = it },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = Palette.Accent,
                    checkedThumbColor = Palette.Text,
                    uncheckedTrackColor = Palette.Raised,
                    uncheckedThumbColor = Palette.TextMuted,
                    uncheckedBorderColor = Palette.Border,
                ),
            )
        }
    }
}

@Composable
private fun SliderRow(title: String, subtitle: String, pref: Pref<Float>) {
    RowShell(onClick = null) {
        Column {
            Text(title, color = RColors.TextPrimary, fontSize = 17.sp)
            Slider(
                value = pref.value,
                onValueChange = { pref.value = it },
                colors = SliderDefaults.colors(
                    thumbColor = Palette.Text,
                    activeTrackColor = Palette.Accent,
                    inactiveTrackColor = Palette.Raised,
                ),
            )
            Row {
                Text("Slow", color = RColors.TextPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text("Fast", color = RColors.TextPrimary, fontSize = 15.sp)
            }
            Text(subtitle, color = RColors.TextSecondary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun NavRow(title: String, value: String?, onClick: () -> Unit) {
    RowShell(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = RColors.TextPrimary, fontSize = 17.sp, modifier = Modifier.weight(1f))
            if (value != null) Text(value, color = RColors.TextSecondary, fontSize = 15.sp)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = RColors.TextSecondary)
        }
    }
}

@Composable
private fun CustomizePanelsDialog(onDismiss: () -> Unit) {
    val pref = SyncoApplication.settings.enabledPanels
    val labels = mapOf(
        Panel.MEDIA to "Media controls", Panel.APPS to "Applications", Panel.WEB to "Web browser",
        Panel.KEYBOARD to "Keyboard", Panel.FN to "Function keys & number pad", Panel.CTRL to "Modifier keys (Ctrl)",
        Panel.POWER to "Power", Panel.CLIPBOARD to "Clipboard",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Panels") },
        text = {
            Column {
                for (p in Panel.entries) {
                    val on = p.key in pref.value
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { pref.value = if (on) pref.value - p.key else pref.value + p.key },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = on, onCheckedChange = { pref.value = if (it) pref.value + p.key else pref.value - p.key })
                        Text(labels[p] ?: p.key)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun DeviceNameDialog(onDismiss: () -> Unit) {
    val pref = SyncoApplication.settings.deviceName
    var name by remember { mutableStateOf(pref.value) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Device Name") },
        text = {
            Column {
                Text("Shown on your computer as the connected device.", color = RColors.TextSecondary)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(name, { name = it.take(40) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { pref.value = name.trim(); onDismiss() }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
