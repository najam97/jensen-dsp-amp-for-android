package com.bigrzz.xdadsp

import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bigrzz.xdadsp.data.AndroidBleRepository
import com.bigrzz.xdadsp.data.BleUiState
import com.bigrzz.xdadsp.data.SettingsStore
import com.bigrzz.xdadsp.dsp.AmpProfiles
import com.bigrzz.xdadsp.dsp.AppSettings
import com.bigrzz.xdadsp.dsp.DspProtocol
import com.bigrzz.xdadsp.dsp.EqPresets
import com.bigrzz.xdadsp.dsp.GroupSettings
import com.bigrzz.xdadsp.dsp.PeqBandSettings
import com.bigrzz.xdadsp.dsp.PresetSnapshot
import com.bigrzz.xdadsp.dsp.RgbSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.math.roundToInt

class DspViewModel(application: Application) : AndroidViewModel(application) {
    private val bleRepository = AndroidBleRepository(application)
    private val settingsStore = SettingsStore(application)
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    val bleState: StateFlow<BleUiState> = bleRepository.state

    private val _storageError = MutableStateFlow<String?>(null)
    val storageError: StateFlow<String?> = _storageError.asStateFlow()
    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()
    private val _presetTransferStatus = MutableStateFlow(
        "No preset has been sent to this amplifier during this session.",
    )
    val presetTransferStatus: StateFlow<String> = _presetTransferStatus.asStateFlow()

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { loaded ->
                _settings.value = loaded.forProfile(AmpProfiles.byId(loaded.modelId))
            }
        }
        viewModelScope.launch {
            settingsStore.error.collect { _storageError.value = it }
        }
    }

    fun hasBluetoothPermissions() = bleRepository.hasRequiredPermissions()

    fun scan() {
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

    fun disconnect() = bleRepository.disconnect()

    fun selectModel(modelId: String) {
        val profile = AmpProfiles.byId(modelId)
        updateSettings { it.forProfile(profile) }
    }

    fun setDarkTheme(enabled: Boolean) = updateSettings { it.copy(darkTheme = enabled) }

    fun setAccentTheme(accent: String) {
        if (accent !in setOf("orange", "blue", "teal", "purple", "system")) return
        updateSettings { it.copy(accentTheme = accent) }
    }

    fun setEqMode(mode: String) {
        if (mode !in setOf("graphic", "parametric")) return
        updateSettings { it.copy(eqMode = mode) }
    }

    fun setMaster(value: Float) = updateSettings {
        it.copy(master = value.roundToInt().coerceIn(0, 40))
    }

    fun applyMaster() {
        val current = _settings.value
        send(listOf(DspProtocol.master(current.master, current.muted, AmpProfiles.byId(current.modelId).channelCount)))
    }

    fun setMuted(muted: Boolean) {
        updateSettings { it.copy(muted = muted) }
        applyMaster()
    }

    fun setEqGain(index: Int, value: Float) = updateSettings { current ->
        val gains = current.eqGains.toMutableList()
        if (index in gains.indices) gains[index] = value.roundToInt()
        current.copy(eqGains = gains, eqPreset = "custom")
    }

    fun applyGraphicEq() {
        applyGraphicEq(presetName = null)
    }

    private fun applyGraphicEq(presetName: String?) {
        val current = _settings.value
        send(
            DspProtocol.graphic(current.eqGains, current.eqPreset, AmpProfiles.byId(current.modelId)),
            presetName,
        )
    }

    fun applyEqPreset(name: String) {
        val gains = EqPresets.values[name] ?: return
        updateSettings { it.copy(eqGains = gains, eqPreset = EqPresets.idFor(name)) }
        applyGraphicEq(name)
    }

    fun selectGroup(id: String) {
        updateSettings { it.copy(activeGroupId = id) }
    }

    fun patchGroup(id: String, patch: GroupSettings, applyToHardware: Boolean) {
        updateSettings { current ->
            current.copy(groups = current.groups.map { if (it.id == id) patch else it })
        }
        if (applyToHardware) applyGroup(id)
    }

    fun applyGroup(id: String = _settings.value.activeGroupId) {
        val current = _settings.value
        val profile = AmpProfiles.byId(current.modelId)
        val group = current.group(id) ?: return
        try {
            send(DspProtocol.group(group, profile))
        } catch (error: IllegalArgumentException) {
            reportError(error)
        }
    }

    fun setRgb(rgb: RgbSettings, applyToHardware: Boolean) {
        updateSettings { it.copy(rgb = rgb) }
        if (applyToHardware) send(listOf(DspProtocol.rgb(rgb)))
    }

    fun applyRgb() {
        send(listOf(DspProtocol.rgb(_settings.value.rgb)))
    }

    fun patchPeq(index: Int, band: PeqBandSettings) = updateSettings { current ->
        current.copy(peqBands = current.peqBands.mapIndexed { i, old -> if (i == index) band else old })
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
        val current = _settings.value.withSnapshot(preset)
        updateSettings { current }
        send(DspProtocol.applySettings(current, AmpProfiles.byId(current.modelId)), preset.name)
    }

    fun deletePreset(id: String) = updateSettings { current ->
        current.copy(presets = current.presets.filterNot { it.id == id })
    }

    fun pushCurrentSettings() {
        val current = _settings.value
        send(DspProtocol.applySettings(current, AmpProfiles.byId(current.modelId)))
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

    private fun send(frames: List<ByteArray>, presetName: String? = null) {
        if (frames.isEmpty()) return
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
                bleRepository.writeFrames(frames)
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
        android.util.Log.e("DspViewModel", "DSP operation failed", error)
    }
}
