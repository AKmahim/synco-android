package com.synco.app.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopMac
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.synco.app.SyncoApplication
import com.synco.app.net.ConnState
import com.synco.app.net.Discovery
import com.synco.app.net.Proto
import com.synco.app.net.RemoteClient
import com.synco.app.net.Target
import com.synco.app.net.TransportKind

@Composable
fun ConnectScreen(canGoBack: Boolean, onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val discovery = remember { Discovery(context.applicationContext) }
    val wifi by discovery.wifi.collectAsState()
    val bluetooth by discovery.bluetooth.collectAsState()
    val scanning by discovery.scanning.collectAsState()
    val state by RemoteClient.state.collectAsState()

    var btPermission by remember { mutableStateOf(discovery.hasBluetoothPermission()) }
    var btOn by remember { mutableStateOf(discovery.isBluetoothOn()) }
    var showAdd by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        discovery.start()
        onDispose { discovery.stop() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        btPermission = discovery.hasBluetoothPermission()
        btOn = discovery.isBluetoothOn()
        if (btPermission) discovery.startBle()
    }
    val enableBtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        btOn = discovery.isBluetoothOn()
        if (btOn) discovery.startBle()
    }

    fun requestBluetooth() {
        val perms = if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        permissionLauncher.launch(perms)
    }

    /** Tapping the computer you're already connected to just returns to the remote. */
    fun select(t: Target) {
        val s = RemoteClient.state.value
        if (s is ConnState.Connected && s.target.id == t.id) onBack() else RemoteClient.connect(t)
    }

    fun scanQr() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        val task = try {
            GmsBarcodeScanning.getClient(context, options).startScan()
        } catch (e: Exception) {
            // Never let a scanner problem take the whole app down.
            Toast.makeText(context, "QR scanner unavailable. Enter the IP address instead.", Toast.LENGTH_LONG).show()
            return
        }
        task
            .addOnSuccessListener { barcode ->
                val parsed = barcode.rawValue?.let { Target.fromPairingUri(it) }
                if (parsed == null) {
                    Toast.makeText(context, "That isn't a Synco QR code", Toast.LENGTH_SHORT).show()
                } else {
                    val (target, code) = parsed
                    SyncoApplication.settings.manualHosts += target.host
                    RemoteClient.connect(target, code)
                }
            }
            .addOnFailureListener {
                Toast.makeText(context, "QR scanner unavailable: ${it.message}", Toast.LENGTH_LONG).show()
            }
            .addOnCanceledListener { /* user backed out of the scanner */ }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(RColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (canGoBack) {
                CircleIconButton(Icons.AutoMirrored.Filled.ArrowBackIos, "Back", onClick = onBack)
            } else {
                Spacer(Modifier.size(48.dp))
            }
            Text(
                "Connect to computer",
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = RColors.TextPrimary,
            )
            CircleIconButton(Icons.Filled.Add, "Add computer") { showAdd = true }
        }
        HorizontalDivider(color = RColors.Divider)

        LazyColumn(Modifier.weight(1f)) {
            item { SectionIcon(Icons.Filled.Wifi, trailing = if (scanning) "Searching…" else null) }
            items(wifi, key = { it.id }) { t -> ComputerRow(t, state) { select(t) } }
            if (wifi.isEmpty() && !scanning) {
                item {
                    HintRow("No computers found. Open Synco on your Mac or PC and make sure both devices are on the same Wi-Fi network, or tap + to scan its QR code.")
                }
            }

            item { SectionIcon(Icons.Filled.Bluetooth) }
            when {
                !btPermission -> item {
                    ActionRow("Allow Bluetooth access to find nearby computers", "Allow") { requestBluetooth() }
                }
                !btOn -> item {
                    ActionRow("Bluetooth is off", "Turn on") {
                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    }
                }
                bluetooth.isEmpty() -> item { HintRow("Searching for nearby computers…") }
                else -> items(bluetooth, key = { it.id }) { t ->
                    ComputerRow(t, state) { select(t) }
                }
            }

            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                ) {
                    OutlinedButton(onClick = {
                        btPermission = discovery.hasBluetoothPermission()
                        btOn = discovery.isBluetoothOn()
                        discovery.stop(); discovery.start()
                    }) {
                        Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Refresh")
                    }
                    OutlinedButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Settings")
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddComputerDialog(
            onDismiss = { showAdd = false },
            onScanQr = { showAdd = false; scanQr() },
            onConnect = { host ->
                showAdd = false
                val (h, p) = host.split(':').let { it[0].trim() to (it.getOrNull(1)?.toIntOrNull() ?: Proto.TCP_PORT) }
                SyncoApplication.settings.manualHosts += if (p == Proto.TCP_PORT) h else "$h:$p"
                RemoteClient.connect(Target(TransportKind.WIFI, h, h, p))
            },
        )
    }

    ConnectionDialogs(state)
}

@Composable
private fun ConnectionDialogs(state: ConnState) {
    when (state) {
        is ConnState.Connecting -> AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            dismissButton = { TextButton(onClick = { RemoteClient.disconnect() }) { Text("Cancel") } },
            title = { Text(if (state.reconnecting) "Reconnecting…" else "Connecting…") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(state.target.name)
                }
            },
        )

        is ConnState.NeedCode -> CodeDialog(state)

        is ConnState.Failed -> AlertDialog(
            onDismissRequest = { RemoteClient.reset() },
            confirmButton = { TextButton(onClick = { RemoteClient.connect(state.target) }) { Text("Retry") } },
            dismissButton = { TextButton(onClick = { RemoteClient.reset() }) { Text("Close") } },
            title = { Text("Couldn't connect") },
            text = {
                Text(
                    "${state.message}\n\nCheck that Synco is running on ${state.target.name}" +
                        if (state.target.kind == TransportKind.WIFI) " and that both devices are on the same network." else " and that Bluetooth is on."
                )
            },
        )

        else -> {}
    }
}

@Composable
private fun CodeDialog(state: ConnState.NeedCode) {
    var code by remember(state) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { RemoteClient.reset() },
        title = { Text("Connection code") },
        text = {
            Column {
                Text(
                    if (state.wrongCode) "That code didn't match. Check the code shown in Synco's Preferences on ${state.target.name}."
                    else "Enter the 6-digit code shown in Synco's Preferences on ${state.target.name}.",
                    color = if (state.wrongCode) RColors.Danger else RColors.TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { v -> code = v.filter(Char::isDigit).take(6) },
                    singleLine = true,
                    placeholder = { Text("000000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, letterSpacing = 6.sp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = code.length == 6, onClick = { RemoteClient.connect(state.target, code) }) {
                Text("Connect")
            }
        },
        dismissButton = { TextButton(onClick = { RemoteClient.reset() }) { Text("Cancel") } },
    )
}

@Composable
private fun AddComputerDialog(onDismiss: () -> Unit, onScanQr: () -> Unit, onConnect: (String) -> Unit) {
    var host by remember { mutableStateOf("") }
    val valid = host.trim().matches(Regex("""\d{1,3}(\.\d{1,3}){3}(:\d+)?"""))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add computer") },
        text = {
            Column {
                OutlinedButton(onClick = onScanQr, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.QrCodeScanner, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Scan QR Code")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "On your computer: Synco Preferences → Show QR Code",
                    fontSize = 12.sp,
                    color = RColors.TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
                Text("Or enter its IP address", color = RColors.TextSecondary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it.filter { c -> c.isDigit() || c == '.' || c == ':' } },
                    singleLine = true,
                    placeholder = { Text("192.168.1.20") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onConnect(host.trim()) }) { Text("Connect") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SectionIcon(icon: ImageVector, trailing: String? = null) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = Palette.TextMuted, modifier = Modifier.size(22.dp))
            Spacer(Modifier.weight(1f))
            if (trailing != null) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = RColors.TextSecondary)
                Spacer(Modifier.width(8.dp))
                Text(trailing, color = RColors.TextSecondary, fontSize = 13.sp)
            }
        }
        HorizontalDivider(color = RColors.Divider)
    }
}

@Composable
private fun ComputerRow(target: Target, state: ConnState, onClick: () -> Unit) {
    val connected = state is ConnState.Connected && state.target.id == target.id
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Palette.Raised)
                    .border(1.dp, Palette.Border, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (target.kind == TransportKind.WIFI) Icons.Filled.DesktopMac else Icons.Filled.Computer,
                    null,
                    tint = Palette.Accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (target.kind == TransportKind.BLUETOOTH) "${target.name} - Bluetooth" else target.name,
                    color = RColors.TextPrimary,
                    fontSize = 19.sp,
                )
                if (target.kind == TransportKind.WIFI && target.name != target.host) {
                    Text(target.host, color = RColors.TextSecondary, fontSize = 13.sp)
                }
            }
            if (connected) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Palette.Accent)
                )
                Spacer(Modifier.width(6.dp))
                Text("Connected", color = Palette.Accent, fontSize = 13.sp)
            }
        }
        HorizontalDivider(color = RColors.Divider)
    }
}

@Composable
private fun HintRow(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
        color = RColors.TextSecondary,
        fontSize = 14.sp,
    )
}

@Composable
private fun ActionRow(text: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = RColors.TextSecondary, fontSize = 14.sp)
        TextButton(onClick = onClick) { Text(action) }
    }
}

@Composable
fun CircleIconButton(icon: ImageVector, description: String, tint: Color = Palette.Text, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.Raised)
            .border(1.dp, Palette.Border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(20.dp))
    }
}
