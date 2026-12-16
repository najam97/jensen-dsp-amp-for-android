package com.bigrzz.xdadsp

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bigrzz.xdadsp.data.BleUiState
import com.bigrzz.xdadsp.data.NearbyAmp
import com.bigrzz.xdadsp.dsp.AmpProfiles
import com.bigrzz.xdadsp.dsp.AppSettings
import com.bigrzz.xdadsp.dsp.EqPresets
import com.bigrzz.xdadsp.dsp.GroupSettings
import com.bigrzz.xdadsp.dsp.HardwareCapabilities
import com.bigrzz.xdadsp.dsp.PeqBandSettings
import com.bigrzz.xdadsp.dsp.PresetSnapshot
import com.bigrzz.xdadsp.dsp.RgbSettings
import kotlin.math.roundToInt

private val JensenOrange = Color(0xFFFF762E)
private val DeepBackground = Color(0xFF101113)
private val RaisedSurface = Color(0xFF1A1C20)
private val MutedText = Color(0xFFAAADB4)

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
            JensenTheme {
                DspApp(viewModel, startScan)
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
private fun JensenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = JensenOrange,
            onPrimary = Color(0xFF241006),
            secondary = Color(0xFFFFB184),
            background = DeepBackground,
            surface = RaisedSurface,
            onSurface = Color(0xFFF4F4F6),
            onSurfaceVariant = MutedText,
            error = Color(0xFFFF6B6B),
        ),
        content = content,
    )
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
private fun DspApp(viewModel: DspViewModel, startScan: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ble by viewModel.bleState.collectAsStateWithLifecycle()
    val storageError by viewModel.storageError.collectAsStateWithLifecycle()
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf("Control") }
    val tabs = listOf("Control", "EQ", "Xover", "Lights", "Presets")

    Scaffold(
        containerColor = DeepBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("JENSEN DSP", fontWeight = FontWeight.Black, color = JensenOrange)
                        Text(
                            ble.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ble.ready) Color(0xFF75D69A) else MutedText,
                            maxLines = 1,
                        )
                    }
                },
                actions = {
                    Surface(
                        modifier = Modifier.padding(end = 16.dp),
                        shape = MaterialTheme.shapes.small,
                        color = if (ble.ready) Color(0xFF193A2A) else Color(0xFF2A2B30),
                    ) {
                        Text(
                            if (ble.ready) "LINKED" else "OFFLINE",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (ble.ready) Color(0xFF75D69A) else MutedText,
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF17181B)) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Text(tab.take(1), fontWeight = FontWeight.Bold) },
                        label = { Text(tab, maxLines = 1) },
                    )
                }
            }
        },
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
                "Control" -> ControlScreen(settings, ble, viewModel, startScan)
                "EQ" -> EqScreen(settings, viewModel)
                "Xover" -> CrossoverScreen(settings, viewModel)
                "Lights" -> RgbScreen(settings.rgb, viewModel)
                "Presets" -> PresetsScreen(settings, viewModel)
            }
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
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedText)
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = RaisedSurface),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
            containerColor = if (isWarning) Color(0xFF38251E) else Color(0xFF22262C),
        ),
    ) {
        Text(
            message,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (isWarning) Color(0xFFFFC5A3) else MutedText,
        )
    }
}

@Composable
private fun ControlScreen(
    settings: AppSettings,
    ble: BleUiState,
    viewModel: DspViewModel,
    startScan: () -> Unit,
) {
    ScrollScreen {
        ConnectionPanel(ble, settings, viewModel, startScan)
        Panel {
            SectionTitle("Master", "Hardware command · 0–40")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${settings.master}", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Text("LEVEL", style = MaterialTheme.typography.labelMedium, color = MutedText)
                Spacer(Modifier.weight(1f))
                Text("Mute", color = MutedText)
                Switch(checked = settings.muted, onCheckedChange = viewModel::setMuted)
            }
            Slider(
                value = settings.master.toFloat(),
                onValueChange = viewModel::setMaster,
                onValueChangeFinished = viewModel::applyMaster,
                valueRange = 0f..40f,
                steps = 39,
            )
            TransferStatus(ble)
        }
        Panel {
            SectionTitle("Active profile", "A profile selects packet channel groups; it is not device readback.")
            Text(settings.modelId, color = JensenOrange, fontWeight = FontWeight.Bold)
            val detected = if (ble.ready) AmpProfiles.detect(ble.connectedName.orEmpty()) else null
            if (detected != null) {
                Text(
                    "Profile matched to connected device name · ${detected.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AmpProfiles.all.forEach { profile ->
                        FilterChip(
                            selected = settings.modelId == profile.id,
                            onClick = { viewModel.selectModel(profile.id) },
                            label = { Text(profile.id) },
                        )
                    }
                }
            }
            Text(
                "Use the detected model when it appears in the Bluetooth name. Otherwise confirm the amplifier model before sending controls.",
                color = MutedText,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                if (settings.profileConfirmed) {
                    "Profile confirmed. Connection still does not apply saved defaults; each hardware change is explicit."
                } else {
                    "Confirm the correct profile before sending controls. Connection never applies saved defaults."
                },
                color = MutedText,
                style = MaterialTheme.typography.bodySmall,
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
                color = MutedText,
            )
            if (ble.lastNotification != null) {
                Text("Latest AE02: ${ble.lastNotification}", style = MaterialTheme.typography.labelSmall, color = MutedText)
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
                    color = JensenOrange,
                )
            }
            Text(
                "This is an explicit write. GATT callback success confirms transport only, not DSP acceptance.",
                style = MaterialTheme.typography.labelSmall,
                color = MutedText,
            )
        } else if (ble.devices.isEmpty() && !ble.scanning) {
            Text("Nearby devices are not connected until selected.", style = MaterialTheme.typography.bodySmall, color = MutedText)
        }
        ble.devices.forEach { device -> DeviceRow(device, viewModel) }
        if (ble.pendingWrites > 0) {
            Text("${ble.pendingWrites} GATT write(s) pending", color = JensenOrange, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DeviceRow(device: NearbyAmp, viewModel: DspViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(device.name, fontWeight = FontWeight.SemiBold)
            Text("${device.address} · ${device.rssi} dBm", style = MaterialTheme.typography.labelSmall, color = MutedText)
        }
        OutlinedButton(onClick = { viewModel.connect(device.device) }) { Text("Connect") }
    }
}

@Composable
private fun TransferStatus(ble: BleUiState) {
    Text(
        when {
            !ble.ready -> "Local value only until connected and explicitly applied."
            ble.pendingWrites > 0 -> "Waiting for GATT write callback · not hardware-confirmed."
            ble.lastWrite != null -> ble.lastWrite
            else -> "Connected. No control values have been written."
        },
        style = MaterialTheme.typography.labelSmall,
        color = MutedText,
    )
}

@Composable
private fun EqScreen(settings: AppSettings, viewModel: DspViewModel) {
    val labels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    ScrollScreen {
        SectionTitle("10-band graphic EQ", "Mapped to the DSP's five documented hardware EQ centers.")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EqPresets.values.forEach { (name, gains) ->
                FilterChip(
                    selected = settings.eqGains == gains,
                    onClick = { viewModel.applyEqPreset(name) },
                    label = { Text(name) },
                )
            }
        }
        Panel {
            settings.eqGains.forEachIndexed { index, gain ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${labels[index]} Hz", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text("%+d dB".format(gain), color = JensenOrange, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = gain.toFloat(),
                        onValueChange = { viewModel.setEqGain(index, it) },
                        onValueChangeFinished = viewModel::applyGraphicEq,
                        valueRange = -15f..15f,
                        steps = 29,
                    )
                }
            }
            Button(onClick = viewModel::applyGraphicEq, modifier = Modifier.fillMaxWidth()) {
                Text("Apply graphic EQ")
            }
            Text(
                "The app interpolates these ten local bands onto 63 / 240 / 1,000 / 6,500 / 12,000 Hz and clamps transmitted gains to ±9 dB, matching the existing protocol encoder.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedText,
            )
        }
        ParametricEqPanel(settings.peqBands, viewModel)
    }
}

@Composable
private fun ParametricEqPanel(bands: List<PeqBandSettings>, viewModel: DspViewModel) {
    Panel {
        SectionTitle("6-band parametric EQ", "Local-only · no PEQ transfer command is present in the protocol.")
        bands.forEachIndexed { index, band ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Band ${index + 1}", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("Enabled", color = MutedText, style = MaterialTheme.typography.labelSmall)
                    Switch(
                        checked = band.enabled,
                        onCheckedChange = { viewModel.patchPeq(index, band.copy(enabled = it)) },
                    )
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("peak", "lshelf", "hshelf", "notch", "hpf", "lpf").forEach { type ->
                        FilterChip(
                            selected = band.type == type,
                            onClick = { viewModel.patchPeq(index, band.copy(type = type)) },
                            label = { Text(type.uppercase()) },
                        )
                    }
                }
                Text("Frequency ${band.frequency} Hz", style = MaterialTheme.typography.labelMedium, color = MutedText)
                Slider(
                    value = band.frequency.toFloat(),
                    onValueChange = { viewModel.patchPeq(index, band.copy(frequency = it.roundToInt())) },
                    valueRange = 20f..20000f,
                )
                if (band.type in listOf("peak", "lshelf", "hshelf", "notch")) {
                    Text("Gain ${band.gain} dB · Q ${"%.2f".format(band.q)}", style = MaterialTheme.typography.labelMedium, color = MutedText)
                    Slider(
                        value = band.gain,
                        onValueChange = { viewModel.patchPeq(index, band.copy(gain = it)) },
                        valueRange = -15f..15f,
                    )
                    Slider(
                        value = band.q,
                        onValueChange = { viewModel.patchPeq(index, band.copy(q = it)) },
                        valueRange = 0.3f..8f,
                    )
                }
            }
        }
        Text(
            "These settings persist on this phone and are included in local presets. They are never represented as applied to the amplifier.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText,
        )
    }
}

@Composable
private fun CrossoverScreen(settings: AppSettings, viewModel: DspViewModel) {
    val profile = AmpProfiles.byId(settings.modelId)
    val activeGroup = settings.group(settings.activeGroupId) ?: settings.groups.first()
    val groupProfile = profile.group(activeGroup.id)
    val minimum = if (groupProfile?.isSub == true) 32 else 32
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
                                viewModel.patchGroup(
                                    activeGroup.id,
                                    activeGroup.copy(mode = mode),
                                    applyToHardware = true,
                                )
                            },
                            label = { Text(mode.uppercase()) },
                        )
                    }
            }
            Text(
                if (activeGroup.mode == "full") "Frequency bypass · 20 Hz protocol value"
                else "Cutoff ${activeGroup.frequency} Hz · ${activeGroup.slope} dB/oct",
                color = JensenOrange,
                fontWeight = FontWeight.Bold,
            )
            Slider(
                enabled = activeGroup.mode != "full",
                value = activeGroup.frequency.toFloat(),
                onValueChange = {
                    viewModel.patchGroup(activeGroup.id, activeGroup.copy(frequency = it.roundToInt()), false)
                },
                onValueChangeFinished = { viewModel.applyGroup(activeGroup.id) },
                valueRange = minimum.toFloat()..maximum.toFloat(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 12, 18).forEach { slope ->
                    FilterChip(
                        selected = activeGroup.slope == slope,
                        onClick = {
                            viewModel.patchGroup(activeGroup.id, activeGroup.copy(slope = slope), true)
                        },
                        label = { Text("$slope dB") },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("45 Hz bass boost", fontWeight = FontWeight.SemiBold)
                    Text("Protocol is on/off; no level value is encoded.", color = MutedText, style = MaterialTheme.typography.labelSmall)
                }
                Switch(
                    checked = activeGroup.bassBoost,
                    onCheckedChange = {
                        viewModel.patchGroup(activeGroup.id, activeGroup.copy(bassBoost = it), true)
                    },
                )
            }
        }
        Panel {
            SectionTitle("Input gain", "Local-only · no gain command is present in the proven packet encoder.")
            Text(
                "No gain control is offered: the inspected packet encoders contain no gain command. Separate front/rear crossover selection does not prove separate amplifier gain support.",
                color = MutedText,
                style = MaterialTheme.typography.bodySmall,
            )
            if (profile.remoteBass) {
                Text("Remote bass level is not exposed: the protocol source contains no verified level-transfer command.", color = MutedText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun RgbScreen(rgb: RgbSettings, viewModel: DspViewModel) {
    ScrollScreen {
        SectionTitle("RGB illumination", "Solid / cycle / breathe and color values use the existing RGB command.")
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
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                color = if (rgb.mode == "off") Color(0xFF26272B) else Color(
                    android.graphics.Color.HSVToColor(
                        floatArrayOf(
                            rgb.hue.toFloat(),
                            rgb.saturation / 100f,
                            rgb.brightness / 100f,
                        ),
                    ),
                ),
                shape = MaterialTheme.shapes.medium,
            ) {}
            Text("Hue ${rgb.hue}°", color = MutedText)
            Slider(
                value = rgb.hue.toFloat(),
                onValueChange = { viewModel.setRgb(rgb.copy(hue = it.roundToInt()), false) },
                onValueChangeFinished = viewModel::applyRgb,
                valueRange = 0f..359f,
            )
            Text("Saturation ${rgb.saturation}%", color = MutedText)
            Slider(
                value = rgb.saturation.toFloat(),
                onValueChange = { viewModel.setRgb(rgb.copy(saturation = it.roundToInt()), false) },
                onValueChangeFinished = viewModel::applyRgb,
                valueRange = 0f..100f,
            )
            Text("Brightness ${rgb.brightness}%", color = MutedText)
            Slider(
                value = rgb.brightness.toFloat(),
                onValueChange = { viewModel.setRgb(rgb.copy(brightness = it.roundToInt()), false) },
                onValueChangeFinished = viewModel::applyRgb,
                valueRange = 5f..100f,
            )
            Text("RGB animation speed is not sent by the known command and is not offered as a hardware control.", color = MutedText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PresetsScreen(settings: AppSettings, viewModel: DspViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    ScrollScreen {
        SectionTitle("Local presets", "Saved to this phone · applying one is an explicit hardware write.")
        Panel {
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
            Text("Only the profile's supported commands are sent. PEQ remains local-only; unsupported gain is not offered.", color = MutedText, style = MaterialTheme.typography.bodySmall)
        }
        settings.presets.forEach { preset ->
            PresetRow(preset, settings.modelId, viewModel)
        }
        Panel {
            SectionTitle("Hardware confirmation")
            Text(
                "The existing protocol has no decoded state readback. A successful write callback is transport evidence only; app settings cannot be reconciled against actual DSP values after reconnect.",
                color = MutedText,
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
                Text("${preset.modelId} · saved on phone", style = MaterialTheme.typography.labelSmall, color = MutedText)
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
