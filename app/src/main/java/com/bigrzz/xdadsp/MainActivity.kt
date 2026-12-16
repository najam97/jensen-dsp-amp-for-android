package com.bigrzz.xdadsp

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bigrzz.xdadsp.data.BleUiState
import com.bigrzz.xdadsp.data.NearbyAmp
import com.bigrzz.xdadsp.dsp.AmpProfiles
import com.bigrzz.xdadsp.dsp.AppSettings
import com.bigrzz.xdadsp.dsp.DspProtocol
import com.bigrzz.xdadsp.dsp.EqResponse
import com.bigrzz.xdadsp.dsp.EqPresets
import com.bigrzz.xdadsp.dsp.GroupSettings
import com.bigrzz.xdadsp.dsp.HardwareCapabilities
import com.bigrzz.xdadsp.dsp.HueWheelMath
import com.bigrzz.xdadsp.dsp.MASTER_VOLUME_MAX
import com.bigrzz.xdadsp.dsp.PresetSnapshot
import com.bigrzz.xdadsp.dsp.RgbSettings
import kotlinx.coroutines.launch
import kotlin.math.ln
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val viewModel: DspViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions(),
            ) {
                if (it.values.all { granted -> granted }) viewModel.scan()
            }
            val startScan = {
                if (viewModel.hasBluetoothPermissions()) {
                    viewModel.scan()
                } else {
                    permissionLauncher.launch(requiredBlePermissions())
                }
            }
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            JensenTheme(settings.darkTheme, settings.accentTheme) {
                DspApp(settings, viewModel, startScan, onQuit = { finishAffinity() })
            }
        }
    }
}

private fun requiredBlePermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

@Composable
private fun JensenTheme(
    darkTheme: Boolean,
    accentTheme: String,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val accent = when (accentTheme) {
        "blue" -> Color(0xFF3569D4)
        "teal" -> Color(0xFF007F7A)
        "purple" -> Color(0xFF7652B5)
        else -> Color(0xFFFF762E)
    }
    val dynamicColors = accentTheme == "system" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        dynamicColors && darkTheme -> dynamicDarkColorScheme(context)
        dynamicColors -> dynamicLightColorScheme(context)
        darkTheme -> darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            background = Color(0xFF101113),
            surface = Color(0xFF1A1C20),
            onSurface = Color(0xFFF4F4F6),
            onSurfaceVariant = Color(0xFFAAADB4),
            error = Color(0xFFFF6B6B),
        )
        else -> lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            background = Color(0xFFF5F5F7),
            surface = Color.White,
            onSurface = Color(0xFF1B1B1F),
            onSurfaceVariant = Color(0xFF5F6368),
            error = Color(0xFFB3261E),
        )
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
private fun DspApp(
    settings: AppSettings,
    viewModel: DspViewModel,
    startScan: () -> Unit,
    onQuit: () -> Unit,
) {
    val ble by viewModel.bleState.collectAsStateWithLifecycle()
    val storageError by viewModel.storageError.collectAsStateWithLifecycle()
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val diagnosticError by viewModel.diagnosticError.collectAsStateWithLifecycle()
    val diagnosticExportUri by viewModel.diagnosticExportUri.collectAsStateWithLifecycle()
    val diagnosticExporting by viewModel.diagnosticExporting.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf("Control") }
    val tabs = listOf("Control", "EQ", "Xover", "Lights", "Presets")
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(diagnosticExportUri) {
        val uri = diagnosticExportUri ?: return@LaunchedEffect
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Jensen DSP diagnostic log")
                putExtra(Intent.EXTRA_TEXT, "Diagnostic log attached. It may contain amplifier settings and device information.")
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "Diagnostic log", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share diagnostic log"))
        } catch (error: ActivityNotFoundException) {
            viewModel.reportDiagnosticExportError(error.message ?: "No app can share a text file.")
        } catch (error: SecurityException) {
            viewModel.reportDiagnosticExportError(error.message ?: "The exported file could not be shared.")
        } catch (error: Exception) {
            viewModel.reportDiagnosticExportError(error.message ?: "The diagnostic file could not be shared.")
        } finally {
            viewModel.consumeDiagnosticExport()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SectionTitle("JENSEN DSP", "Connection and app settings")
                    ConnectionPanel(ble, settings, viewModel, startScan)
                    AppearancePanel(settings, viewModel)
                    if (BuildConfig.DEBUG) {
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                selectedTab = "Diagnostics"
                                coroutineScope.launch { drawerState.close() }
                            },
                        ) {
                            Text("Diagnostics · debug build")
                        }
                    }
                    OutlinedButton(onClick = onQuit, modifier = Modifier.fillMaxWidth()) {
                        Text("Quit app")
                    }
                }
            }
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { coroutineScope.launch { drawerState.open() } }) {
                            Text("☰", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    title = {
                        Column {
                            Text(
                                "JENSEN DSP",
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                ble.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ble.ready) Color(0xFF23834A) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    },
                    actions = {
                        Surface(
                            modifier = Modifier.padding(end = 16.dp),
                            shape = MaterialTheme.shapes.small,
                            color = if (ble.ready) Color(0xFF193A2A) else MaterialTheme.colorScheme.surface,
                        ) {
                            Text(
                                if (ble.ready) "LINKED" else "OFFLINE",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (ble.ready) Color(0xFF75D69A) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Text(tab.take(1), fontWeight = FontWeight.Bold) },
                            label = { Text(tab, maxLines = 1) },
                        )
                    }
                }
            }
        ) { insets ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(insets)
                    .padding(horizontal = 16.dp),
            ) {
                if (storageError != null) {
                    NoticeCard(storageError!!, isWarning = true)
                }
                if (ble.error != null) {
                    NoticeCard(ble.error!!, isWarning = true)
                }
                if (operationError != null) {
                    NoticeCard(operationError!!, isWarning = true)
                }
                when (selectedTab) {
                    "Control" -> ControlScreen(settings, ble, viewModel)
                    "EQ" -> EqScreen(settings, viewModel)
                    "Xover" -> CrossoverScreen(settings, viewModel)
                    "Lights" -> RgbScreen(settings.rgb, viewModel)
                    "Presets" -> PresetsScreen(settings, viewModel)
                    "Diagnostics" -> if (BuildConfig.DEBUG) {
                        DiagnosticsScreen(
                            error = diagnosticError,
                            exporting = diagnosticExporting,
                            viewModel = viewModel,
                        )
                    } else {
                        ControlScreen(settings, ble, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(
    error: String?,
    exporting: Boolean,
    viewModel: DspViewModel,
) {
    val snapshot by viewModel.diagnosticState.collectAsStateWithLifecycle()
    ScrollScreen {
        SectionTitle("Diagnostics", "Local BLE capture · debug build only")
        Panel {
            Text(
                "Capture is off by default and records only this app's own BLE operations. It cannot sniff BLE traffic from Bluetooth LE Explorer or another app.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Raw GATT payloads can reveal amplifier settings. Bluetooth addresses are omitted unless you explicitly opt in. Logs are held in a bounded memory buffer and are lost when the app closes unless you export/share them.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "For service discovery, start capture before scanning and connecting. Capture does not send commands or change amplifier settings by itself.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Include full Bluetooth address", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Optional privacy-sensitive identifier; off by default.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Switch(
                    checked = snapshot.includeBluetoothAddress,
                    onCheckedChange = viewModel::setDiagnosticAddressInclusion,
                )
            }
        }
        Panel {
            Text(
                if (snapshot.capturing) "CAPTURE ACTIVE" else "Capture stopped",
                color = if (snapshot.capturing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "${snapshot.entries.size} entries · ${snapshot.bytesUsed} bytes buffered" +
                    if (snapshot.droppedEntries > 0) " · ${snapshot.droppedEntries} older entries dropped at size limit" else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (snapshot.capturing) {
                    Button(onClick = viewModel::stopDiagnosticCapture) { Text("Stop capture") }
                } else {
                    Button(onClick = viewModel::startDiagnosticCapture) { Text("Start capture") }
                }
                OutlinedButton(onClick = viewModel::clearDiagnosticLog) { Text("Clear log") }
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !snapshot.capturing && snapshot.entries.isNotEmpty() && !exporting,
                onClick = viewModel::exportDiagnosticLog,
            ) {
                Text(if (exporting) "Preparing text file…" else "Export / share .txt")
            }
            if (error != null) NoticeCard(error, isWarning = true)
        }
        Panel {
            SectionTitle("Recent events", "Showing up to 30 newest entries; export includes the full bounded buffer.")
            Text(
                snapshot.entries.takeLast(30).joinToString(separator = "\n").ifEmpty {
                    "No events captured. Start capture before connecting to the amplifier."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScrollScreen(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun SectionTitle(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Panel(compact: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            content = content,
        )
    }
}

@Composable
private fun NoticeCard(message: String, isWarning: Boolean = false) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isWarning) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Text(
            message,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (isWarning) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun AppearancePanel(settings: AppSettings, viewModel: DspViewModel) {
    Panel {
        SectionTitle("Appearance", "Material 3 · saved on this phone")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (settings.darkTheme) "Dark theme" else "Light theme", fontWeight = FontWeight.SemiBold)
                Text("Switch between light and dark", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.darkTheme, onCheckedChange = viewModel::setDarkTheme)
        }
        Text("Accent color", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "orange" to "Orange",
                "blue" to "Blue",
                "teal" to "Teal",
                "purple" to "Purple",
                "system" to "Material You",
            ).forEach { (value, label) ->
                FilterChip(
                    selected = settings.accentTheme == value,
                    onClick = { viewModel.setAccentTheme(value) },
                    label = { Text(label) },
                )
            }
        }
        Text(
            "Material You uses the device wallpaper palette on Android 12 and newer.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ControlScreen(
    settings: AppSettings,
    ble: BleUiState,
    viewModel: DspViewModel,
) {
    ScrollScreen {
        MasterPanel(
            master = settings.master,
            muted = settings.muted,
            onMasterChange = viewModel::setMaster,
            onMasterChangeFinished = viewModel::applyMaster,
            onMuteChange = viewModel::setMuted,
            status = { TransferStatus(ble) },
        )
        ActiveProfilePanel(
            modelId = settings.modelId,
            profileConfirmed = settings.profileConfirmed,
            bleReady = ble.ready,
            connectedName = ble.connectedName,
            onSelectModel = viewModel::selectModel,
        )
    }
}

@Composable
private fun MasterPanel(
    master: Int,
    muted: Boolean,
    onMasterChange: (Float) -> Unit,
    onMasterChangeFinished: () -> Unit,
    onMuteChange: (Boolean) -> Unit,
    status: @Composable () -> Unit,
) {
    Panel(compact = true) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Master",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                "0–$MASTER_VOLUME_MAX · legacy command mirrors this value across outputs",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                "$master",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Slider(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                value = master.toFloat(),
                onValueChange = onMasterChange,
                onValueChangeFinished = onMasterChangeFinished,
                valueRange = 0f..MASTER_VOLUME_MAX.toFloat(),
                steps = MASTER_VOLUME_MAX - 1,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Mute", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Switch(checked = muted, onCheckedChange = onMuteChange)
            }
            status()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveProfilePanel(
    modelId: String,
    profileConfirmed: Boolean,
    bleReady: Boolean,
    connectedName: String?,
    onSelectModel: (String) -> Unit,
) {
    Panel(compact = true) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Active profile",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                "A profile selects packet channel groups; it is not device readback.",
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Text(
                modelId,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            val detected = if (bleReady) AmpProfiles.detect(connectedName.orEmpty()) else null
            if (detected != null) {
                Text(
                    "Profile matched to connected device name · ${detected.id}",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    maxItemsInEachRow = 2,
                    horizontalArrangement = Arrangement.Center,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AmpProfiles.all.forEach { profile ->
                        FilterChip(
                            selected = modelId == profile.id,
                            onClick = { onSelectModel(profile.id) },
                            label = { Text(profile.id) },
                        )
                    }
                }
            }
            Text(
                "Use the detected model when it appears in the Bluetooth name. Otherwise confirm the amplifier model before sending controls.",
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Text(
                if (profileConfirmed) {
                    "Profile confirmed. Saved defaults are not pushed on connection; supported edits auto-send while connected."
                } else {
                    "Confirm the correct profile before control edits can be sent."
                },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(name = "Control panels · 360dp", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ControlPanelsCompactPreview() {
    JensenTheme(darkTheme = true, accentTheme = "orange") {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MasterPanel(
                master = 18,
                muted = false,
                onMasterChange = {},
                onMasterChangeFinished = {},
                onMuteChange = {},
                status = { Text("Connected. No control values have been written.") },
            )
            ActiveProfilePanel(
                modelId = "XDA94RB",
                profileConfirmed = true,
                bleReady = false,
                connectedName = null,
                onSelectModel = {},
            )
        }
    }
}

@Composable
private fun ConnectionPanel(
    ble: BleUiState,
    settings: AppSettings,
    viewModel: DspViewModel,
    startScan: () -> Unit,
) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SectionTitle("Amplifier link", ble.connectedName ?: "Scan and choose a BLE device")
            }
            if (ble.ready) {
                OutlinedButton(onClick = viewModel::disconnect) { Text("Disconnect") }
            } else {
                Button(onClick = startScan, enabled = !ble.scanning) {
                    Text(if (ble.scanning) "Scanning…" else "Scan")
                }
            }
        }
        if (ble.ready) {
            Text(
                if (ble.notificationsEnabled) "AE02 notifications active · payloads shown raw; no DSP readback decoder exists."
                else "AE01 is writable. AE02 notifications are unavailable; DSP readback is not supported.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (ble.lastNotification != null) {
                Text("Latest AE02: ${ble.lastNotification}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = viewModel::pushCurrentSettings,
                enabled = settings.profileConfirmed,
            ) {
                Text("Apply current settings to amp")
            }
            if (!settings.profileConfirmed) {
                Text(
                    "This device name did not identify a supported model. Select the matching profile before applying settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                "This is an explicit write. GATT callback success confirms transport only, not DSP acceptance.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (ble.devices.isEmpty() && !ble.scanning) {
            Text("Nearby devices are not connected until selected.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ble.devices.forEach { device -> DeviceRow(device, viewModel) }
        if (ble.pendingWrites > 0) {
            Text("${ble.pendingWrites} GATT write(s) pending", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DeviceRow(device: NearbyAmp, viewModel: DspViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(device.name, fontWeight = FontWeight.SemiBold)
            Text("${device.address} · ${device.rssi} dBm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = { viewModel.connect(device.device) }) { Text("Connect") }
    }
}

@Composable
private fun TransferStatus(ble: BleUiState) {
    Text(
        when {
            !ble.ready -> "Offline · edits stay local until the amplifier is connected."
            ble.pendingWrites > 0 -> "Sending latest control values · GATT only, not hardware-confirmed."
            ble.lastWrite != null -> ble.lastWrite
            else -> "Connected · no current DSP settings readback is supported."
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EqScreen(settings: AppSettings, viewModel: DspViewModel) {
    val profile = AmpProfiles.byId(settings.modelId)
    val activeGroup = settings.group(settings.activeGroupId) ?: settings.groups.first()
    val groupProfile = profile.group(activeGroup.id)
    ScrollScreen {
        SectionTitle("Equalizer", "10-band graphic EQ mapped to the amplifier's documented five-band packet.")
        Panel {
            Text("Channel-pair crossover context", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                profile.groups.forEach { group ->
                    FilterChip(
                        selected = activeGroup.id == group.id,
                        onClick = { viewModel.selectGroup(group.id) },
                        label = { Text("${group.label} · ${group.channels}") },
                    )
                }
            }
            Text(
                when {
                    activeGroup.mode == "full" -> "${groupProfile?.label ?: activeGroup.id}: Full range · no cutoff selected"
                    else -> "${groupProfile?.label ?: activeGroup.id}: ${activeGroup.mode.uppercase()} ${activeGroup.frequency} Hz · ${activeGroup.slope} dB/oct"
                },
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "This crossover is the value saved in the app, not amplifier readback. The verified graphic-EQ command is shared across speaker outputs; selecting a pair changes its crossover context, not independent EQ routing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        EqResponseGraph(
            eqGains = settings.eqGains,
            group = activeGroup,
            isSub = groupProfile?.isSub == true,
        )
        GraphicEqPanel(settings, viewModel)
    }
}

@Composable
private fun EqResponseGraph(
    eqGains: List<Int>,
    group: GroupSettings,
    isSub: Boolean,
) {
    val points = EqResponse.points(eqGains, isSub)
    val cutoffHz = EqResponse.cutoffFrequency(group)
    val minimumHz = 20
    val maximumHz = if (isSub) 400 else 20000
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val curveColor = MaterialTheme.colorScheme.primary
    val cutoffColor = MaterialTheme.colorScheme.tertiary
    Panel(compact = true) {
        Text("EQ response preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "Configured app values · no amplifier readback",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(Modifier.fillMaxWidth().height(144.dp)) {
            val left = 8.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 8.dp.toPx()
            val bottom = size.height - 8.dp.toPx()
            val plotWidth = right - left
            val plotHeight = bottom - top
            val logRange = ln(maximumHz.toDouble()) - ln(minimumHz.toDouble())
            fun xForFrequency(frequencyHz: Int): Float {
                val fraction = (ln(frequencyHz.toDouble()) - ln(minimumHz.toDouble())) / logRange
                return left + fraction.toFloat().coerceIn(0f, 1f) * plotWidth
            }
            fun yForGain(gainDb: Int): Float =
                bottom - ((gainDb.coerceIn(-9, 9) + 9) / 18f) * plotHeight

            listOf(-9, 0, 9).forEach { gain ->
                val y = yForGain(gain)
                drawLine(
                    color = gridColor,
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            cutoffHz?.let { frequency ->
                val x = xForFrequency(frequency)
                drawLine(
                    color = cutoffColor,
                    start = Offset(x, top),
                    end = Offset(x, bottom),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                )
            }
            val curve = Path()
            points.forEachIndexed { index, point ->
                val position = Offset(xForFrequency(point.frequencyHz), yForGain(point.gainDb))
                if (index == 0) curve.moveTo(position.x, position.y) else curve.lineTo(position.x, position.y)
            }
            drawPath(
                path = curve,
                color = curveColor,
                style = Stroke(width = 3.dp.toPx()),
            )
            points.forEach { point ->
                drawCircle(
                    color = curveColor,
                    radius = 3.dp.toPx(),
                    center = Offset(xForFrequency(point.frequencyHz), yForGain(point.gainDb)),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("${minimumHz} Hz", style = MaterialTheme.typography.labelSmall)
            Text(if (isSub) "100 Hz" else "1 kHz", style = MaterialTheme.typography.labelSmall)
            Text(if (isSub) "400 Hz" else "20 kHz", style = MaterialTheme.typography.labelSmall)
        }
        Text(
            cutoffHz?.let { "${group.mode.uppercase()} cutoff · ${it} Hz · ${group.slope} dB/oct" }
                ?: "Full range · no cutoff selected",
            style = MaterialTheme.typography.labelMedium,
            color = cutoffColor,
        )
        Text(
            "The curve uses the five EQ gains sent for this output type; the dashed line marks the configured crossover. Filter shape is not simulated.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GraphicEqPanel(settings: AppSettings, viewModel: DspViewModel) {
    val labels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    Panel {
        SectionTitle("10-band graphic EQ", "Mapped onto the DSP's documented five hardware EQ centers.")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EqPresets.values.forEach { (name, gains) ->
                FilterChip(
                    selected = settings.eqGains == gains,
                    onClick = { viewModel.applyEqPreset(name) },
                    label = { Text(name) },
                )
            }
        }
        settings.eqGains.indices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { index ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${labels[index]} Hz", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text(
                                "%+d dB".format(settings.eqGains[index]),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Slider(
                            modifier = Modifier.fillMaxWidth().height(36.dp),
                            value = settings.eqGains[index].toFloat(),
                            onValueChange = { viewModel.setEqGain(index, it) },
                            onValueChangeFinished = viewModel::applyGraphicEq,
                            valueRange = -9f..9f,
                            steps = 17,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Button(onClick = viewModel::applyGraphicEq, modifier = Modifier.fillMaxWidth()) {
            Text("Apply shared graphic EQ")
        }
        Text(
            "The ten app bands are interpolated to 63 / 240 / 1,000 / 6,500 / 12,000 Hz; transmitted gains are limited to ±9 dB. The inspected command does not route speaker EQ independently to front and rear pairs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CrossoverScreen(settings: AppSettings, viewModel: DspViewModel) {
    val profile = AmpProfiles.byId(settings.modelId)
    val activeGroup = settings.group(settings.activeGroupId) ?: settings.groups.first()
    val groupProfile = profile.group(activeGroup.id)
    val outputGroups = profile.groups.filter { it.outputChannels.isNotEmpty() }
    val outputLevelsReady = DspProtocol.outputLevels(settings, profile) != null
    val outputSummary = profile.groups.mapNotNull { group ->
        settings.group(group.id)?.outputLevel?.let { "${group.channels}=$it" }
    }.joinToString(", ")
    var confirmOutputApply by rememberSaveable { mutableStateOf(false) }
    val minimum = 32
    val maximum = if (groupProfile?.isSub == true) 350 else 320
    ScrollScreen {
        SectionTitle("Crossovers", "Filter settings are selected per output channel group.")
        Panel {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                profile.groups.forEach { group ->
                    FilterChip(
                        selected = activeGroup.id == group.id,
                        onClick = { viewModel.selectGroup(group.id) },
                        label = { Text("${group.label} · ${group.channels}") },
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("full", "hpf", "lpf")
                    .filterNot { it == "hpf" && groupProfile?.isSub == true }
                    .forEach { mode ->
                        FilterChip(
                            selected = activeGroup.mode == mode,
                            onClick = {
                                viewModel.patchGroup(activeGroup.id) { it.copy(mode = mode) }
                            },
                            label = { Text(mode.uppercase()) },
                        )
                    }
            }
            Text(
                if (activeGroup.mode == "full") "Frequency bypass · 20 Hz protocol value"
                else "Cutoff ${activeGroup.frequency} Hz · ${activeGroup.slope} dB/oct",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Slider(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                enabled = activeGroup.mode != "full",
                value = activeGroup.frequency.toFloat(),
                onValueChange = { value ->
                    viewModel.patchGroup(activeGroup.id) { it.copy(frequency = value.roundToInt()) }
                },
                onValueChangeFinished = { viewModel.applyGroup(activeGroup.id) },
                valueRange = minimum.toFloat()..maximum.toFloat(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 12, 18).forEach { slope ->
                    FilterChip(
                        selected = activeGroup.slope == slope,
                        onClick = {
                            viewModel.patchGroup(activeGroup.id) { it.copy(slope = slope) }
                        },
                        label = { Text("$slope dB") },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("45 Hz bass boost", fontWeight = FontWeight.SemiBold)
                    Text(
                        "The verified hardware packet is on/off only; the upstream 0–12 dB slider value is not encoded.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Switch(
                    checked = activeGroup.bassBoost,
                    onCheckedChange = { enabled ->
                        viewModel.patchGroup(activeGroup.id) { group -> group.copy(bassBoost = enabled) }
                    },
                )
            }
        }
        if (outputGroups.isNotEmpty()) {
            Panel {
                SectionTitle(
                    "Output levels",
                    if (HardwareCapabilities.hasPairOutputLevelCommand) {
                        "OEM-confirmed 0–10 steps · 0x83 full-vector command"
                    } else {
                        "Unavailable · no verified output-level command."
                    },
                )
                outputGroups.forEach { outputGroup ->
                    val group = settings.group(outputGroup.id) ?: return@forEach
                    Text(
                        "${outputGroup.label} · ${outputGroup.channels}",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        group.outputLevel?.toString() ?: "Not initialized",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (group.outputLevel == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    if (group.outputLevel == null) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            (0..10).forEach { level ->
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.setOutputLevel(outputGroup.id, level) },
                                    label = { Text("$level") },
                                )
                            }
                        }
                    } else {
                        Slider(
                            modifier = Modifier.fillMaxWidth().height(36.dp),
                            enabled = HardwareCapabilities.hasPairOutputLevelCommand,
                            value = group.outputLevel.coerceIn(0, 10).toFloat(),
                            onValueChange = {
                                viewModel.setOutputLevel(outputGroup.id, it.roundToInt())
                            },
                            valueRange = 0f..10f,
                            steps = 9,
                        )
                    }
                }
                Text(
                    "Values stay local until explicitly applied. A pair uses the same value for both channels; single-channel outputs must also be initialized. Apply rewrites every output in one 0x83 packet, not only a pair. No partial-write or readback behavior is verified. Physical persistence and audible effect are unverified.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (!settings.profileConfirmed) {
                    Text(
                        "Select and confirm the amplifier profile before applying output levels.",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(
                    onClick = { confirmOutputApply = true },
                    enabled = outputLevelsReady && settings.profileConfirmed &&
                        HardwareCapabilities.hasPairOutputLevelCommand,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Apply all output levels")
                }
                if (!outputLevelsReady) {
                    Text(
                        "Choose a value for every output channel before applying.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    "Master and preset writes still use the existing master-mirrors-outputs command; use this full-vector action afterward to restore these configured values.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (!HardwareCapabilities.hasIndependentAmplifierGain) {
            Panel {
                SectionTitle("X-OVER input gain", "Not transferred to hardware.")
                Text(
                    "The upstream 200 mV–6.0 V input-gain value is local app state only. It is separate from the OEM 0–10 output levels above.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (profile.remoteBass) {
            Panel {
                Text(
                    "Remote bass level is not exposed: no verified level-transfer command is available.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (confirmOutputApply) {
            AlertDialog(
                onDismissRequest = { confirmOutputApply = false },
                title = { Text("Apply all output levels?") },
                text = {
                    Text(
                        "This 0x83 write sends master ${settings.master} and replaces the output level on every channel ($outputSummary), not only the pair you changed. The app cannot read back current hardware values. Continue only if this full vector is intended.",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmOutputApply = false
                            viewModel.applyAllOutputLevels()
                        },
                    ) {
                        Text("Apply all")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmOutputApply = false }) {
                        Text("Cancel")
                    }
                },
            )
        }
    }
}

@Composable
private fun RgbScreen(rgb: RgbSettings, viewModel: DspViewModel) {
    val (red, green, blue) = DspProtocol.rgbComponents(rgb)
    val selectedColor = Color(red / 255f, green / 255f, blue / 255f)
    ScrollScreen {
        SectionTitle("RGB illumination", "Choose a color and fine-tune its saturation and brightness.")
        Panel {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("off", "solid", "cycle", "breathe").forEach { mode ->
                    FilterChip(
                        selected = rgb.mode == mode,
                        onClick = { viewModel.setRgb(rgb.copy(mode = mode), true) },
                        label = { Text(mode.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    color = if (rgb.mode == "off") MaterialTheme.colorScheme.surfaceVariant else selectedColor,
                    shape = MaterialTheme.shapes.medium,
                ) {}
            }
            HueWheel(
                hue = rgb.hue,
                previewColor = selectedColor,
                onHueChange = { hue -> viewModel.setRgb(rgb.copy(hue = hue), false) },
                onHueChangeFinished = viewModel::applyRgb,
            )
            Text("Hue ${rgb.hue}°", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Saturation ${rgb.saturation}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                value = rgb.saturation.toFloat(),
                onValueChange = { viewModel.setRgb(rgb.copy(saturation = it.roundToInt()), false) },
                onValueChangeFinished = viewModel::applyRgb,
                valueRange = 0f..100f,
            )
            Text("Brightness ${rgb.brightness}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                value = rgb.brightness.toFloat(),
                onValueChange = { viewModel.setRgb(rgb.copy(brightness = it.roundToInt()), false) },
                onValueChangeFinished = viewModel::applyRgb,
                valueRange = 5f..100f,
            )
            Text(
                "The hue wheel changes color only. Off / solid / cycle / breathe, color and brightness are supported by the known command; animation speed is not sent.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun HueWheel(
    hue: Int,
    previewColor: Color,
    onHueChange: (Int) -> Unit,
    onHueChangeFinished: () -> Unit,
) {
    val hueChanged = rememberUpdatedState(onHueChange)
    val hueFinished = rememberUpdatedState(onHueChangeFinished)
    val latestHue = rememberUpdatedState(hue)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val wheelSize = maxWidth.coerceAtMost(176.dp)
        Canvas(
            modifier = Modifier
                .size(wheelSize)
                .semantics {
                    contentDescription = "RGB hue wheel"
                    stateDescription = "$hue degrees"
                }
                .pointerInput(Unit) {
                    detectTapGestures { position ->
                        hueChanged.value(
                            HueWheelMath.hueAt(
                                position.x,
                                position.y,
                                size.width / 2f,
                                size.height / 2f,
                                minOf(size.width, size.height) * 0.25f,
                                latestHue.value,
                            ),
                        )
                        hueFinished.value()
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { position ->
                            hueChanged.value(
                                HueWheelMath.hueAt(
                                    position.x,
                                    position.y,
                                    size.width / 2f,
                                    size.height / 2f,
                                    minOf(size.width, size.height) * 0.25f,
                                    latestHue.value,
                                ),
                            )
                        },
                        onDragEnd = { hueFinished.value() },
                        onDrag = { change, _ ->
                            hueChanged.value(
                                HueWheelMath.hueAt(
                                    change.position.x,
                                    change.position.y,
                                    size.width / 2f,
                                    size.height / 2f,
                                    minOf(size.width, size.height) * 0.25f,
                                    latestHue.value,
                                ),
                            )
                            change.consume()
                        },
                    )
                },
        ) {
            val ringWidth = size.minDimension * 0.11f
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val radius = size.minDimension / 2f - ringWidth / 2f
            for (degree in 0 until 360 step 2) {
                drawArc(
                    color = Color.hsv(degree.toFloat(), 1f, 1f),
                    startAngle = degree - 90f,
                    sweepAngle = 3f,
                    useCenter = false,
                    style = Stroke(width = ringWidth),
                )
            }
            val angle = Math.toRadians((hue - 90).toDouble())
            val marker = Offset(
                centerX + kotlin.math.cos(angle).toFloat() * radius,
                centerY + kotlin.math.sin(angle).toFloat() * radius,
            )
            drawCircle(Color.White, radius = ringWidth * 0.39f, center = marker)
            drawCircle(Color.hsv(hue.toFloat(), 1f, 1f), radius = ringWidth * 0.25f, center = marker)
        }
        Surface(
            modifier = Modifier
                .size(wheelSize * 0.4f)
                .semantics { contentDescription = "Selected light color preview" },
            shape = CircleShape,
            color = previewColor,
            tonalElevation = 3.dp,
        ) {}
    }
}

@Preview(name = "RGB wheel · 320dp", showBackground = true, widthDp = 320, heightDp = 480)
@Composable
private fun HueWheelCompactPreview() {
    val selectedColor = Color.hsv(210f, 0.82f, 0.78f)
    JensenTheme(darkTheme = true, accentTheme = "orange") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                color = selectedColor,
                shape = MaterialTheme.shapes.medium,
            ) {}
            HueWheel(
                hue = 210,
                previewColor = selectedColor,
                onHueChange = {},
                onHueChangeFinished = {},
            )
        }
    }
}

@Composable
private fun PresetsScreen(settings: AppSettings, viewModel: DspViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    val transferStatus by viewModel.presetTransferStatus.collectAsStateWithLifecycle()
    ScrollScreen {
        SectionTitle("Presets", "Built-in EQ profiles and presets saved on this phone.")
        Panel {
            SectionTitle("Built-in EQ presets", "Selecting one updates the shared 10-band graphic EQ.")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EqPresets.values.forEach { (presetName, gains) ->
                    FilterChip(
                        selected = settings.eqGains == gains,
                        onClick = { viewModel.applyEqPreset(presetName) },
                        label = { Text(presetName) },
                    )
                }
            }
            Text(
                "The graphic EQ write is shared across speaker outputs. Parametric EQ is not included because no transfer command is verified.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Panel {
            SectionTitle("Most recent preset write")
            Text(transferStatus, style = MaterialTheme.typography.bodyMedium)
            Text(
                "The amplifier has no decoded state readback in this app. A successful GATT callback is not confirmation that the preset is active on the amplifier.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Panel {
            SectionTitle("Saved on this phone", "Presets save supported controls to this phone for explicit hardware writes.")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Preset name") },
                singleLine = true,
            )
            Button(
                onClick = {
                    viewModel.addPreset(name)
                    name = ""
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save current settings")
            }
            Text(
                "Preset apply uses the existing master command, which mirrors its value across outputs; saved output levels are not transferred there. To send them, initialize every output and use Apply all output levels on Xover.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        settings.presets.forEach { preset ->
            PresetRow(preset, settings.modelId, viewModel)
        }
        Panel {
            SectionTitle("Hardware confirmation")
            Text(
                "The existing protocol has no decoded state readback. A successful write callback is transport evidence only; app settings cannot be reconciled against actual DSP values after reconnect.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PresetRow(preset: PresetSnapshot, selectedModelId: String, viewModel: DspViewModel) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(preset.name, fontWeight = FontWeight.Bold)
                Text("${preset.modelId} · saved on phone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(
                onClick = { viewModel.deletePreset(preset.id) },
            ) { Text("Delete") }
        }
        Button(
            onClick = { viewModel.applyPreset(preset) },
            enabled = selectedModelId == preset.modelId,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (selectedModelId == preset.modelId) "Apply preset" else "Choose ${preset.modelId} profile to apply")
        }
    }
}
