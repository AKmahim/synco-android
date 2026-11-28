package com.synco.app.ui.panels

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopAccessDisabled
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synco.app.SyncoApplication
import com.synco.app.data.Bookmark
import com.synco.app.net.RemoteApp
import com.synco.app.net.RemoteClient
import com.synco.app.ui.Feedback
import com.synco.app.ui.Palette
import com.synco.app.ui.RColors

@Composable
private fun PanelSurface(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(RColors.Panel)
            .heightIn(max = 340.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp)
    ) { content() }
}

// ---------------------------------------------------------------------------------------------
// Media
// ---------------------------------------------------------------------------------------------

@Composable
fun MediaPanel() {
    PanelSurface {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            // Circular pad: volume up/down, previous/next, play/pause in the middle
            Box(
                Modifier
                    .size(230.dp)
                    .clip(CircleShape)
                    .background(Palette.Raised)
                    .border(1.dp, Palette.Border, CircleShape),
            ) {
                PadButton(Icons.Filled.Add, "Volume up", Modifier.align(Alignment.TopCenter), repeat = true) { RemoteClient.media("volup") }
                PadButton(Icons.Filled.Remove, "Volume down", Modifier.align(Alignment.BottomCenter), repeat = true) { RemoteClient.media("voldown") }
                PadButton(Icons.Filled.FastRewind, "Previous", Modifier.align(Alignment.CenterStart)) { RemoteClient.media("prev") }
                PadButton(Icons.Filled.FastForward, "Next", Modifier.align(Alignment.CenterEnd)) { RemoteClient.media("next") }
                KeyButton(
                    Modifier
                        .size(104.dp)
                        .align(Alignment.Center),
                    color = Palette.Accent,
                    corner = 52.dp,
                    onClick = { RemoteClient.media("play") },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlayArrow, "Play / pause", tint = Palette.OnAccent, modifier = Modifier.size(30.dp))
                        Icon(Icons.Filled.Pause, null, tint = Palette.OnAccent, modifier = Modifier.size(26.dp))
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                RoundButton(Icons.AutoMirrored.Filled.VolumeOff, "Mute") { RemoteClient.media("mute") }
                RoundButton(Icons.Filled.Fullscreen, "Full screen") { RemoteClient.key("f", listOf("ctrl", "cmd")) }
                RoundButton(Icons.Filled.Close, "Close window", tint = Palette.Danger) { RemoteClient.key("w", listOf("cmd")) }
            }
        }
    }
}

@Composable
private fun PadButton(icon: ImageVector, description: String, modifier: Modifier, repeat: Boolean = false, onClick: () -> Unit) {
    KeyButton(
        modifier.size(68.dp),
        color = Color.Transparent,
        corner = 34.dp,
        repeat = repeat,
        onClick = onClick,
    ) { Icon(icon, description, tint = Palette.Text, modifier = Modifier.size(30.dp)) }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, tint: Color = Palette.Text, onClick: () -> Unit) {
    KeyButton(
        Modifier.size(64.dp),
        color = Palette.Raised,
        corner = 10.dp,
        onClick = onClick,
    ) { Icon(icon, description, tint = tint) }
}

// ---------------------------------------------------------------------------------------------
// Apps
// ---------------------------------------------------------------------------------------------

@Composable
fun AppsPanel() {
    val apps by RemoteClient.apps.collectAsState()
    LaunchedEffect(Unit) { RemoteClient.request("apps") }

    Column(
        Modifier
            .fillMaxWidth()
            .background(RColors.Panel)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Tap an app to open it on your computer", color = RColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { RemoteClient.request("apps") }) {
                Icon(Icons.Filled.Refresh, "Refresh", tint = RColors.TextSecondary)
            }
        }
        val list = apps
        if (list == null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(Modifier.size(28.dp)) }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(64.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) { ShelfLabel("Dock") }
                items(list.dock, key = { "d" + it.id }) { AppTile(it) }
                if (list.other.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { ShelfLabel("Also running") }
                    items(list.other, key = { "o" + it.id }) { AppTile(it) }
                }
            }
        }
    }
}

@Composable
private fun ShelfLabel(text: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(text, color = RColors.TextSecondary, fontSize = 12.sp)
        HorizontalDivider(Modifier.padding(top = 4.dp), color = RColors.Divider)
    }
}

@Composable
private fun AppTile(app: RemoteApp) {
    val view = LocalView.current
    Column(
        Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                Feedback.tap(view)
                RemoteClient.openApp(app.id)
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (app.icon != null) {
            Image(app.icon, app.name, Modifier.size(46.dp))
        } else {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RColors.Key)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            app.name,
            color = RColors.TextPrimary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier
                .padding(top = 3.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(if (app.running) Palette.Accent else Color.Transparent)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Web browser
// ---------------------------------------------------------------------------------------------

private data class WebAction(val icon: ImageVector, val label: String, val key: String, val mods: List<String>)

private val webActions = listOf(
    WebAction(Icons.AutoMirrored.Filled.ArrowBack, "Back", "[", listOf("cmd")),
    WebAction(Icons.AutoMirrored.Filled.ArrowForward, "Forward", "]", listOf("cmd")),
    WebAction(Icons.Filled.Tab, "New tab", "t", listOf("cmd")),
    WebAction(Icons.Filled.Fullscreen, "Full screen", "f", listOf("ctrl", "cmd")),
    WebAction(Icons.Filled.Close, "Close tab", "w", listOf("cmd")),
    WebAction(Icons.Filled.ZoomOut, "Zoom out", "-", listOf("cmd")),
    WebAction(Icons.Filled.ZoomIn, "Zoom in", "=", listOf("cmd")),
    WebAction(Icons.Filled.Refresh, "Reload", "r", listOf("cmd")),
    WebAction(Icons.Filled.Home, "Home", "h", listOf("cmd", "shift")),
    WebAction(Icons.AutoMirrored.Filled.OpenInNew, "New window", "n", listOf("cmd")),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebPanel() {
    val settings = SyncoApplication.settings
    var editing by remember { mutableStateOf(false) }

    PanelSurface {
        Column(Modifier.padding(horizontal = 12.dp)) {
            for (row in webActions.chunked(5)) {
                Row(Modifier.fillMaxWidth()) {
                    for (a in row) {
                        KeyButton(
                            Modifier
                                .weight(1f)
                                .height(60.dp),
                            color = Color.Transparent,
                            onClick = { RemoteClient.key(a.key, a.mods) },
                        ) { Icon(a.icon, a.label, tint = Palette.Text, modifier = Modifier.size(28.dp)) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                for (b in settings.bookmarks.value) {
                    AssistChip(
                        onClick = { RemoteClient.openUrl(b.url) },
                        label = { Text(b.name, fontSize = 15.sp) },
                        leadingIcon = { Icon(Icons.Filled.Bookmark, null, Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(8.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = Palette.Raised,
                            labelColor = Palette.Text,
                            leadingIconContentColor = Palette.TextMuted,
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Palette.Border),
                    )
                }
                IconButton(onClick = { editing = true }) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Palette.Raised)
                            .border(1.dp, Palette.Border, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Edit, "Edit bookmarks", tint = Palette.TextMuted, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }

    if (editing) BookmarksDialog(onDismiss = { editing = false })
}

@Composable
private fun BookmarksDialog(onDismiss: () -> Unit) {
    val settings = SyncoApplication.settings
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bookmarks") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (b in settings.bookmarks.value) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name)
                            Text(b.url, fontSize = 12.sp, color = RColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { settings.bookmarks.value = settings.bookmarks.value - b }) {
                            Icon(Icons.Filled.Delete, "Remove", tint = RColors.TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(url, { url = it.trim() }, label = { Text("URL") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.isNotBlank(),
                onClick = {
                    val full = if ("://" in url) url else "https://$url"
                    settings.bookmarks.value = settings.bookmarks.value + Bookmark(name.trim(), full)
                    name = ""; url = ""
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

// ---------------------------------------------------------------------------------------------
// Power
// ---------------------------------------------------------------------------------------------

private data class PowerAction(val icon: ImageVector, val label: String, val action: String, val confirm: Boolean)

private val powerActions = listOf(
    PowerAction(Icons.Filled.Bedtime, "Sleep", "sleep", false),
    PowerAction(Icons.Filled.DesktopAccessDisabled, "Display Off", "displaysleep", false),
    PowerAction(Icons.Filled.Lock, "Lock Screen", "lock", false),
    PowerAction(Icons.AutoMirrored.Filled.Logout, "Log Out", "logout", true),
    PowerAction(Icons.Filled.RestartAlt, "Restart", "restart", true),
    PowerAction(Icons.Filled.PowerSettingsNew, "Shut Down", "shutdown", true),
)

@Composable
fun PowerPanel() {
    var pending by remember { mutableStateOf<PowerAction?>(null) }
    PanelSurface {
        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in powerActions.chunked(3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (p in row) PowerTile(p) { if (p.confirm) pending = p else RemoteClient.system(p.action) }
                }
            }
        }
    }
    pending?.let { p ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("${p.label}?") },
            text = {
                val mac = (RemoteClient.state.value as? com.synco.app.net.ConnState.Connected)?.isWindows != true
                Text(
                    "Your computer will ${p.label.lowercase()} now. Unsaved work may be lost." +
                        if (mac) "\n\nThe first time, macOS asks to let Synco control System Events." else ""
                )
            },
            confirmButton = {
                TextButton(onClick = { RemoteClient.system(p.action); pending = null }) {
                    Text(p.label, color = Palette.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RowScope.PowerTile(p: PowerAction, onClick: () -> Unit) {
    KeyButton(
        Modifier
            .weight(1f)
            .height(92.dp),
        corner = 10.dp,
        onClick = onClick,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(p.icon, null, tint = if (p.confirm) Palette.Danger else Palette.Text, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(6.dp))
            Text(p.label, color = RColors.TextPrimary, fontSize = 13.sp)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Clipboard
// ---------------------------------------------------------------------------------------------

@Composable
fun ClipboardPanel() {
    val context = LocalContext.current
    val clipboard = remember { context.getSystemService(ClipboardManager::class.java) }
    var composing by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        RemoteClient.clipboard.collect { text ->
            clipboard?.setPrimaryClip(ClipData.newPlainText("From computer", text))
            val msg = if (text.isEmpty()) "The computer's clipboard has no text" else "Copied ${text.length} characters from your computer"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    PanelSurface {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ClipAction(Icons.Outlined.PhoneAndroid, "Copy to computer", Palette.Text) {
                composing = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() ?: ""
            }
            ClipAction(Icons.Outlined.Computer, "Copy from computer", Palette.Accent) {
                RemoteClient.request("clip.get")
            }
        }
    }

    composing?.let { initial ->
        var text by remember(initial) { mutableStateOf(initial) }
        AlertDialog(
            onDismissRequest = { composing = null },
            title = { Text("Copy to computer") },
            text = {
                OutlinedTextField(
                    text, { text = it },
                    modifier = Modifier.heightIn(min = 120.dp),
                    placeholder = { Text("Text to put on your computer's clipboard") },
                )
            },
            confirmButton = {
                TextButton(enabled = text.isNotEmpty(), onClick = {
                    RemoteClient.setClipboard(text)
                    Toast.makeText(context, "Copied to your computer's clipboard", Toast.LENGTH_SHORT).show()
                    composing = null
                }) { Text("Copy") }
            },
            dismissButton = { TextButton(onClick = { composing = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ClipAction(icon: ImageVector, label: String, accent: Color, onClick: () -> Unit) {
    val view = LocalView.current
    Column(
        Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.Raised)
            .border(1.dp, Palette.Border, RoundedCornerShape(10.dp))
            .clickable { Feedback.tap(view); onClick() }
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(14.dp))
        Text(label, color = RColors.TextPrimary, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}
