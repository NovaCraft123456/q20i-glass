package com.nova.q20iglass.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nova.q20iglass.MainApplication
import com.nova.q20iglass.audio.DspRack
import com.nova.q20iglass.audio.ReverbPreset
import com.nova.q20iglass.audio.StereoMode
import com.nova.q20iglass.bluetooth.AmbientMode
import com.nova.q20iglass.bluetooth.DeviceState
import com.nova.q20iglass.data.AppSettings
import com.nova.q20iglass.data.PresetRepository
import com.nova.q20iglass.integration.IntegrationDetector
import com.nova.q20iglass.integration.IntegrationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Q20iViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MainApplication
    private val container = app.container
    private val settingsRepository = container.settingsRepository
    private val bluetooth = container.bluetoothManager

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val deviceState: StateFlow<DeviceState> = bluetooth.state
    val dspRack: DspRack = DspRack()

    private val _permissionGranted = MutableStateFlow(bluetooth.hasBluetoothPermission())
    val permissionGranted: StateFlow<Boolean> = _permissionGranted.asStateFlow()

    private val _integration = MutableStateFlow<IntegrationStatus?>(null)
    val integration: StateFlow<IntegrationStatus?> = _integration.asStateFlow()

    private var dspSignature: String? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { applySettingsToDsp(it) }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun setStereoMode(mode: StereoMode) = updateSettings { it.copy(stereoMode = mode) }

    fun applyReverbPreset(preset: ReverbPreset) = updateSettings { current ->
        current.copy(
            reverbEnabled = true,
            reverbPreset = preset,
            roomSize = preset.roomSize,
            wetMix = preset.mix,
            dryMix = 1f,
            decay = preset.decay,
            damping = preset.damping
        )
    }

    fun selectEqPreset(name: String) {
        if (!PresetRepository.isKnown(name)) return
        updateSettings { it.copy(eqPresetName = name) }
    }

    fun updateCustomEqBand(index: Int, gainDb: Float) = updateSettings { current ->
        if (index !in 0..7) current else {
            val bands = current.customEqBands.toMutableList()
            while (bands.size < 8) bands.add(0f)
            bands[index] = gainDb.coerceIn(-12f, 12f)
            current.copy(eqPresetName = PresetRepository.CUSTOM_NAME, customEqBands = bands.toList())
        }
    }

    fun setCustomEqBands(bands: List<Float>) = updateSettings { current ->
        current.copy(
            eqPresetName = PresetRepository.CUSTOM_NAME,
            customEqBands = List(8) { i -> (bands.getOrNull(i) ?: 0f).coerceIn(-12f, 12f) }
        )
    }

    fun resetToDefaults() {
        viewModelScope.launch { settingsRepository.resetToDefaults() }
    }

    fun selectAmbientMode(mode: AmbientMode) {
        bluetooth.requestAmbientMode(mode)
    }

    /** Called from PopupActivity.onResume. Event-driven: one refresh, no polling. */
    fun onPopupResumed() {
        _permissionGranted.value = bluetooth.hasBluetoothPermission()
        bluetooth.refreshConnection()
    }

    fun refreshPermissionState() {
        _permissionGranted.value = bluetooth.hasBluetoothPermission()
    }

    fun refreshIntegrationStatus() {
        viewModelScope.launch {
            _integration.value = withContext(Dispatchers.IO) {
                IntegrationDetector.collect(getApplication())
            }
        }
    }

    fun onPopupClosed() {
        bluetooth.onPopupClosed(settings.value.lowIdleActivity)
    }

    override fun onCleared() {
        bluetooth.onPopupClosed(settings.value.lowIdleActivity)
        super.onCleared()
    }

    private fun applySettingsToDsp(s: AppSettings) {
        val signature = buildString {
            append(s.eqPresetName).append('|')
            append(s.customEqBands.joinToString(",")).append('|')
            append(s.stereoMode.name).append('|')
            append(s.reverbEnabled).append('|')
            append(s.reverbPreset.name).append('|')
            append(s.roomSize).append('|').append(s.wetMix).append('|').append(s.dryMix).append('|')
            append(s.decay).append('|').append(s.damping).append('|')
            append(s.soundBoosterDb).append('|').append(s.limiterEnabled)
        }
        if (signature == dspSignature) return
        dspSignature = signature

        dspRack.eq.enabled = true
        dspRack.eq.setBands(PresetRepository.bandsFor(s.eqPresetName, s.customEqBands))
        dspRack.stereo.mode = s.stereoMode
        dspRack.stereo.bypass = false
        if (dspRack.reverb.preset != s.reverbPreset) {
            dspRack.reverb.preset = s.reverbPreset
        }
        dspRack.reverb.bypass = !s.reverbEnabled
        dspRack.reverb.roomSize = s.roomSize
        dspRack.reverb.wetMix = s.wetMix
        dspRack.reverb.dryMix = s.dryMix
        dspRack.reverb.decay = s.decay
        dspRack.reverb.damping = s.damping
        dspRack.limiter.enabled = s.limiterEnabled
        dspRack.limiter.gainDb = s.soundBoosterDb
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return Q20iViewModel(application) as T
                }
            }
    }
}
