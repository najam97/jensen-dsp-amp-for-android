package com.bigrzz.xdadsp

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.core.content.FileProvider
import com.bigrzz.xdadsp.data.AndroidBleRepository
import com.bigrzz.xdadsp.data.BleUiState
import com.bigrzz.xdadsp.data.DiagnosticLogger
import com.bigrzz.xdadsp.data.DiagnosticSnapshot
import com.bigrzz.xdadsp.data.SettingsStore
import com.bigrzz.xdadsp.dsp.AmpProfiles
import com.bigrzz.xdadsp.dsp.AppSettings
import com.bigrzz.xdadsp.dsp.DspProtocol
import com.bigrzz.xdadsp.dsp.EqPresets
import com.bigrzz.xdadsp.dsp.GroupSettings
import com.bigrzz.xdadsp.dsp.MASTER_VOLUME_MAX
import com.bigrzz.xdadsp.dsp.PresetSnapshot
import com.bigrzz.xdadsp.dsp.RgbSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

class DspViewModel(application: Application) : AndroidViewModel(application) {
    private val diagnosticLogger = DiagnosticLogger()
    private val bleRepository = AndroidBleRepository(application, diagnosticLogger)
    private val settingsStore = SettingsStore(application)
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    val bleState: StateFlow<BleUiState> = bleRepository.state
    private val writeMutex = Mutex()
    private val realtimeJobs = mutableMapOf<String, Job>()
    private val pendingRealtimeActions = mutableMapOf<String, () -> Unit>()
    private val pendingGroupChanges = mutableMapOf<String, GroupChanges>()

    private data class GroupChanges(
        val crossover: Boolean = false,
        val bassBoost: Boolean = false,
    )

    private val _storageError = MutableStateFlow<String?>(null)
    val storageError: StateFlow<String?> = _storageError.asStateFlow()
    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()
    private val _presetTransferStatus = MutableStateFlow(
        "No preset has been sent to this amplifier during this session.",
    )
    val presetTransferStatus: StateFlow<String> = _presetTransferStatus.asStateFlow()

    val diagnosticState: StateFlow<DiagnosticSnapshot> = diagnosticLogger.state
    private val _diagnosticError = MutableStateFlow<String?>(null)
    val diagnosticError: StateFlow<String?> = _diagnosticError.asStateFlow()
    private val _diagnosticExportUri = MutableStateFlow<Uri?>(null)
    val diagnosticExportUri: StateFlow<Uri?> = _diagnosticExportUri.asStateFlow()
    private val _diagnosticExporting = MutableStateFlow(false)
    val diagnosticExporting: StateFlow<Boolean> = _diagnosticExporting.asStateFlow()

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { loaded ->
                val profile = AmpProfiles.byId(loaded.modelId)
                val normalized = loaded.forProfile(
                    profile,
                    confirmProfile = loaded.profileConfirmed && loaded.modelId == profile.id,
                )
                _settings.value = normalized
                if (normalized != loaded) updateSettings { normalized }
            }
        }
        viewModelScope.launch {
            settingsStore.error.collect { _storageError.value = it }
        }
    }

    fun hasBluetoothPermissions() = bleRepository.hasRequiredPermissions()

    fun scan() {
        diagnosticLogger.record("USER requested BLE scan")
        viewModelScope.launch {
            try {
                bleRepository.scan()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                bleRepository.disconnect()
                reportError(error)
            }
        }
    }

    fun connect(device: BluetoothDevice) {
        if (diagnosticLogger.isCapturing) {
            diagnosticLogger.recordBluetoothDevice(
                "USER requested connection",
                try {
                    device.name ?: "Bluetooth device"
                } catch (_: SecurityException) {
                    "Bluetooth device"
                },
                try {
                    device.address
                } catch (_: SecurityException) {
                    null
                },
            )
        }
        viewModelScope.launch {
            try {
                bleRepository.connect(device)
                val detected = AmpProfiles.detect(bleState.value.connectedName.orEmpty())
                if (detected != null) {
                    selectModel(detected.id)
                } else {
                    updateSettings { it.copy(profileConfirmed = false) }
                }
                DspProtocol.resetSequence()
                bleRepository.writeFrames(DspProtocol.hello())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportError(error)
            }
        }
    }

    fun disconnect() {
        diagnosticLogger.record("USER requested disconnect")
        bleRepository.disconnect()
    }

    fun selectModel(modelId: String) {
        cancelRealtimeWrites()
        diagnosticLogger.record("APP profile selected=$modelId")
        val profile = AmpProfiles.byId(modelId)
        updateSettings { it.forProfile(profile) }
    }

    fun setDarkTheme(enabled: Boolean) = updateSettings { it.copy(darkTheme = enabled) }

    fun setAccentTheme(accent: String) {
        if (accent !in setOf("orange", "blue", "teal", "purple", "system")) return
        updateSettings { it.copy(accentTheme = accent) }
    }

    fun setMaster(value: Float) {
        updateSettings {
            it.copy(master = value.roundToInt().coerceIn(0, MASTER_VOLUME_MAX))
        }
        scheduleRealtimeWrite("master") { sendMaster() }
    }

    fun applyMaster() {
        flushRealtimeWrite("master") { sendMaster() }
    }

    private fun sendMaster() {
        val current = _settings.value
        val profile = AmpProfiles.byId(current.modelId)
        send(
            listOf(DspProtocol.master(current.master, current.muted, profile.channelCount)),
            operation = "Master apply value=${current.master} muted=${current.muted}",
        )
    }

    fun setMuted(muted: Boolean) {
        updateSettings { it.copy(muted = muted) }
        applyMaster()
    }

    fun setEqGain(index: Int, value: Float) {
        updateSettings { current ->
            val gains = current.eqGains.toMutableList()
            if (index in gains.indices) gains[index] = value.roundToInt()
            current.copy(eqGains = gains, eqPreset = "custom")
        }
        scheduleRealtimeWrite("eq") { sendGraphicEq(null) }
    }

    fun applyGraphicEq() = flushRealtimeWrite("eq") { sendGraphicEq(null) }

    private fun sendGraphicEq(presetName: String?) {
        val current = _settings.value
        send(
            DspProtocol.graphic(current.eqGains, current.eqPreset, AmpProfiles.byId(current.modelId)),
            presetName,
            operation = "Graphic EQ apply preset=${presetName ?: current.eqPreset}",
        )
    }

    fun applyEqPreset(name: String) {
        val gains = EqPresets.values[name] ?: return
        updateSettings { it.copy(eqGains = gains, eqPreset = EqPresets.idFor(name)) }
        cancelRealtimeWrite("eq")
        sendGraphicEq(name)
    }

    fun selectGroup(id: String) {
        diagnosticLogger.record("USER selected crossover group=$id")
        updateSettings { it.copy(activeGroupId = id) }
    }

    fun patchGroup(id: String, transform: (GroupSettings) -> GroupSettings) {
        val previous = _settings.value.group(id) ?: return
        val patched = transform(previous)
        if (patched == previous) return
        updateSettings { current ->
            current.copy(groups = current.groups.map { if (it.id == id) patched else it })
        }
        val changes = GroupChanges(
            crossover = previous.mode != patched.mode ||
                previous.frequency != patched.frequency ||
                previous.slope != patched.slope,
            bassBoost = previous.bassBoost != patched.bassBoost,
        )
        if (!changes.crossover && !changes.bassBoost) return
        val pending = pendingGroupChanges[id]
        pendingGroupChanges[id] = GroupChanges(
            crossover = changes.crossover || pending?.crossover == true,
            bassBoost = changes.bassBoost || pending?.bassBoost == true,
        )
        scheduleRealtimeWrite("group:$id") { sendPendingGroupChanges(id) }
    }

    fun setOutputLevel(id: String, value: Int) {
        val profile = AmpProfiles.byId(_settings.value.modelId)
        if (profile.group(id)?.outputChannels.isNullOrEmpty()) return
        updateSettings { current ->
            current.copy(
                groups = current.groups.map {
                    if (it.id == id) it.copy(outputLevel = value.coerceIn(0, 10)) else it
                },
            )
        }
    }

    fun applyAllOutputLevels() {
        val current = _settings.value
        if (!current.profileConfirmed) {
            _operationError.value = "Select and confirm the amplifier profile before applying output levels."
            return
        }
        val profile = AmpProfiles.byId(current.modelId)
        val frame = DspProtocol.outputLevelsFrame(current, profile)
        if (frame == null) {
            _operationError.value = "Choose a 0–10 output level for every channel before applying all outputs."
            return
        }
        send(
            listOf(frame),
            operation = "Explicit full output-vector apply channels=${profile.channelCount}",
        )
    }

    fun applyGroup(id: String = _settings.value.activeGroupId) {
        flushRealtimeWrite("group:$id") {
            sendGroupChanges(id, pendingGroupChanges.remove(id) ?: GroupChanges(crossover = true))
        }
    }

    private fun sendPendingGroupChanges(id: String) {
        val changes = pendingGroupChanges.remove(id) ?: return
        sendGroupChanges(id, changes)
    }

    private fun sendGroupChanges(id: String, changes: GroupChanges) {
        val current = _settings.value
        val profile = AmpProfiles.byId(current.modelId)
        val group = current.group(id) ?: return
        try {
            val frames = buildList {
                if (changes.crossover) addAll(DspProtocol.crossover(group, profile))
                if (changes.bassBoost) addAll(DspProtocol.bassBoost(group, profile))
            }
            send(frames, operation = "Crossover apply group=$id mode=${group.mode} frequencyHz=${group.frequency} slopeDb=${group.slope} bassBoost=${group.bassBoost}")
        } catch (error: IllegalArgumentException) {
            reportError(error)
        }
    }

    fun setRgb(rgb: RgbSettings, applyToHardware: Boolean) {
        updateSettings { it.copy(rgb = rgb) }
        if (applyToHardware) {
            cancelRealtimeWrite("rgb")
            sendRgb(rgb)
        } else {
            scheduleRealtimeWrite("rgb") { sendRgb(_settings.value.rgb) }
        }
    }

    fun applyRgb() = flushRealtimeWrite("rgb") { sendRgb(_settings.value.rgb) }

    private fun sendRgb(rgb: RgbSettings) {
        send(
            listOf(DspProtocol.rgb(rgb)),
            operation = "RGB apply mode=${rgb.mode} hue=${rgb.hue} saturation=${rgb.saturation} brightness=${rgb.brightness}",
        )
    }

    fun addPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = _settings.value
        val preset = current.snapshot(
            id = "preset-${System.currentTimeMillis()}",
            name = trimmed,
            now = System.currentTimeMillis(),
        )
        updateSettings { it.copy(presets = (listOf(preset) + it.presets).take(24)) }
    }

    fun applyPreset(preset: PresetSnapshot) {
        cancelRealtimeWrites()
        val current = _settings.value.withSnapshot(preset)
        updateSettings { current }
        val profile = AmpProfiles.byId(current.modelId)
        send(
            DspProtocol.applySettings(current, profile),
            preset.name,
            operation = "Preset apply name=${preset.name}",
        )
    }

    fun deletePreset(id: String) = updateSettings { current ->
        current.copy(presets = current.presets.filterNot { it.id == id })
    }

    fun pushCurrentSettings() {
        cancelRealtimeWrites()
        val current = _settings.value
        send(
            DspProtocol.applySettings(current, AmpProfiles.byId(current.modelId)),
            operation = "Explicit apply all current settings",
        )
    }

    fun setDiagnosticAddressInclusion(include: Boolean) =
        diagnosticLogger.setIncludeBluetoothAddress(include)

    fun startDiagnosticCapture() {
        if (!BuildConfig.DEBUG) return
        _diagnosticError.value = null
        diagnosticLogger.startCapture()
        val link = bleState.value
        diagnosticLogger.record(
            "Capture context appVersion=${BuildConfig.VERSION_NAME} androidApi=${android.os.Build.VERSION.SDK_INT} profile=${_settings.value.modelId} linkReady=${link.ready} notificationSubscription=${link.notificationsEnabled}; start capture before connecting to include GATT discovery.",
        )
    }

    fun stopDiagnosticCapture() = diagnosticLogger.stopCapture()

    fun clearDiagnosticLog() {
        diagnosticLogger.clear()
        _diagnosticError.value = null
    }

    fun exportDiagnosticLog() {
        if (!BuildConfig.DEBUG) return
        if (diagnosticLogger.state.value.capturing) {
            _diagnosticError.value = "Stop capture before exporting the diagnostic log."
            return
        }
        if (diagnosticLogger.state.value.entries.isEmpty()) {
            _diagnosticError.value = "There are no captured events to export."
            return
        }
        if (_diagnosticExporting.value) return
        _diagnosticExporting.value = true
        _diagnosticError.value = null
        viewModelScope.launch {
            try {
                val application = getApplication<Application>()
                val file = File(application.cacheDir, "diagnostics/jensen-dsp-diagnostics.txt")
                withContext(Dispatchers.IO) {
                    diagnosticLogger.exportTo(file)
                }
                _diagnosticExportUri.value = FileProvider.getUriForFile(
                    application,
                    "${application.packageName}.fileprovider",
                    file,
                )
            } catch (error: Exception) {
                _diagnosticError.value =
                    "Could not export diagnostic log: ${error.message ?: error.javaClass.simpleName}"
            } finally {
                _diagnosticExporting.value = false
            }
        }
    }

    fun consumeDiagnosticExport() {
        _diagnosticExportUri.value = null
    }

    fun reportDiagnosticExportError(error: String) {
        _diagnosticError.value = "Could not share diagnostic log: $error"
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        viewModelScope.launch {
            try {
                settingsStore.save(updated)
                _storageError.value = null
            } catch (error: IOException) {
                _storageError.value = "Settings were not saved: ${error.message ?: "storage error"}"
            }
        }
    }

    private fun scheduleRealtimeWrite(key: String, action: () -> Unit) {
        pendingRealtimeActions[key] = action
        if (realtimeJobs[key]?.isActive == true) return
        realtimeJobs[key] = viewModelScope.launch {
            while (true) {
                delay(120L)
                val latest = pendingRealtimeActions.remove(key) ?: break
                latest()
                if (pendingRealtimeActions[key] == null) break
            }
            realtimeJobs.remove(key)
        }
    }

    private fun flushRealtimeWrite(key: String, fallback: () -> Unit) {
        realtimeJobs.remove(key)?.cancel()
        val latest = pendingRealtimeActions.remove(key)
        (latest ?: fallback)()
    }

    private fun cancelRealtimeWrite(key: String) {
        realtimeJobs.remove(key)?.cancel()
        pendingRealtimeActions.remove(key)
    }

    private fun cancelRealtimeWrites() {
        realtimeJobs.values.forEach(Job::cancel)
        realtimeJobs.clear()
        pendingRealtimeActions.clear()
        pendingGroupChanges.clear()
    }

    private fun send(
        frames: List<ByteArray>,
        presetName: String? = null,
        operation: String,
    ) {
        if (frames.isEmpty()) return
        diagnosticLogger.record("USER action=$operation frames=${frames.size}")
        if (!bleState.value.ready) {
            if (presetName != null) {
                _presetTransferStatus.value = "$presetName is selected locally; connect to an amplifier to send it."
            }
            return
        }
        if (!_settings.value.profileConfirmed) {
            _operationError.value = "Select the correct amplifier profile before sending DSP controls."
            if (presetName != null) {
                _presetTransferStatus.value = "$presetName was not sent: confirm the amplifier profile first."
            }
            return
        }
        viewModelScope.launch {
            try {
                _operationError.value = null
                if (presetName != null) _presetTransferStatus.value = "Sending $presetName…"
                writeMutex.withLock {
                    if (!bleState.value.ready) {
                        throw IllegalStateException("The amplifier disconnected before queued writes could start.")
                    }
                    bleRepository.writeFrames(frames)
                }
                if (presetName != null) {
                    _presetTransferStatus.value =
                        "$presetName sent · GATT write callbacks received; amplifier state is unconfirmed."
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (presetName != null) {
                    _presetTransferStatus.value = "$presetName write failed; amplifier state is unknown."
                }
                reportError(error)
            }
        }
    }

    private fun reportError(error: Exception) {
        _operationError.value = error.message ?: "DSP operation failed."
        diagnosticLogger.record("APP error ${error.message ?: error.javaClass.simpleName}")
        android.util.Log.e("DspViewModel", "DSP operation failed", error)
    }
}
