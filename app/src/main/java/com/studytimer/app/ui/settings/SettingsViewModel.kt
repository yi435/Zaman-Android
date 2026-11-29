package com.studytimer.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.studytimer.app.BuildConfig
import com.studytimer.app.data.repository.TimerRepository
import com.studytimer.app.domain.export.StudyDataExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.ZoneId
import com.studytimer.app.domain.model.AccentPalette
import com.studytimer.app.domain.model.AlertSettings
import com.studytimer.app.domain.model.CompletionSound
import com.studytimer.app.domain.model.AppearanceSettings
import com.studytimer.app.domain.model.ThemeMode
import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.model.TimerPreferencesSnapshot
import com.studytimer.app.domain.validation.TimerConfigValidationResult
import com.studytimer.app.domain.validation.TimerPresetValidationResult
import com.studytimer.app.domain.validation.TimerPresetValidator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataOperationStatus {
    data object Idle : DataOperationStatus
    data class Success(val message: String) : DataOperationStatus
    data class Info(val message: String) : DataOperationStatus
    data class Error(val message: String) : DataOperationStatus
}

data class SettingsUiState(
    val preferences: TimerPreferencesSnapshot = TimerPreferencesSnapshot(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val alertSettings: AlertSettings = AlertSettings(),
    val exactAlarmGranted: Boolean = true,
    val isDataOperationRunning: Boolean = false,
    val dataOperationStatus: DataOperationStatus = DataOperationStatus.Idle,
)

class SettingsViewModel(
    private val timerRepository: TimerRepository,
) : ViewModel() {

    private val dataOperationRunningFlow = MutableStateFlow(false)
    private val dataOperationStatusFlow = MutableStateFlow<DataOperationStatus>(DataOperationStatus.Idle)

    private val dataOpPairFlow = combine(
        dataOperationRunningFlow,
        dataOperationStatusFlow,
    ) { running, status -> running to status }

    val uiState: StateFlow<SettingsUiState> = combine(
        timerRepository.preferencesSnapshotFlow,
        timerRepository.appearanceSettingsFlow,
        timerRepository.alertSettingsFlow,
        timerRepository.exactAlarmGranted,
        dataOpPairFlow,
    ) { prefs, appearance, alerts, exactAlarm, dataOp ->
        SettingsUiState(
            preferences = prefs,
            appearance = appearance,
            alertSettings = alerts,
            exactAlarmGranted = exactAlarm,
            isDataOperationRunning = dataOp.first,
            dataOperationStatus = dataOp.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun suggestedExportFileName(): String = StudyDataExporter.defaultFileName(
        nowWallMs = timerRepository.clockProvider.sample().wallClockMs,
        zoneId = ZoneId.systemDefault(),
    )

    fun onExportCancelled() {
        if (dataOperationRunningFlow.value) return
        dataOperationStatusFlow.value = DataOperationStatus.Info("Export cancelled.")
    }

    fun exportStudyDataToUri(contentResolver: ContentResolver, uri: Uri) {
        if (dataOperationRunningFlow.value) return
        dataOperationRunningFlow.value = true
        dataOperationStatusFlow.value = DataOperationStatus.Idle
        viewModelScope.launch {
            try {
                val snapshot = timerRepository.createExportSnapshot(
                    appPackage = BuildConfig.APPLICATION_ID,
                    appVersionName = BuildConfig.VERSION_NAME,
                )
                withContext(Dispatchers.IO) {
                    val stream = contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Destination could not be opened for writing.")
                    stream.use { out ->
                        out.write(snapshot.jsonContent.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
                dataOperationStatusFlow.value = DataOperationStatus.Success(
                    "Exported ${snapshot.sessionCount} session(s) and ${snapshot.subjectCount} subject(s) (schema v${snapshot.schemaVersion})."
                )
            } catch (t: Throwable) {
                val reason = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to write export file."
                dataOperationStatusFlow.value = DataOperationStatus.Error("Export failed: $reason")
            } finally {
                dataOperationRunningFlow.value = false
            }
        }
    }

    fun eraseAllStudyData() {
        if (dataOperationRunningFlow.value) return
        dataOperationRunningFlow.value = true
        dataOperationStatusFlow.value = DataOperationStatus.Idle
        viewModelScope.launch {
            try {
                val res = timerRepository.eraseAllStudyData()
                dataOperationStatusFlow.value = DataOperationStatus.Success(
                    "Erased ${res.sessionsDeleted} session(s), ${res.subjectsDeleted} subject(s), and ${res.draftsDeleted} pending draft(s). Timer reset; preferences kept."
                )
            } catch (t: Throwable) {
                val reason = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to erase study data."
                dataOperationStatusFlow.value = DataOperationStatus.Error("Erase failed: $reason")
            } finally {
                dataOperationRunningFlow.value = false
            }
        }
    }

    fun refreshExactAlarmStatus() {
        timerRepository.refreshExactAlarmStatus()
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            timerRepository.setThemeMode(mode)
        }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch {
            timerRepository.setAccentPalette(palette)
        }
    }

    fun setKeepScreenOnWhileRunning(enabled: Boolean) {
        viewModelScope.launch {
            timerRepository.setKeepScreenOnWhileRunning(enabled)
        }
    }

    fun setCompletionSound(sound: CompletionSound) {
        viewModelScope.launch {
            timerRepository.setCompletionSound(sound)
        }
    }

    fun setCompletionVibration(enabled: Boolean) {
        viewModelScope.launch {
            timerRepository.setCompletionVibration(enabled)
        }
    }

    fun saveBaseConfig(
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
        onResult: (TimerConfigValidationResult) -> Unit,
    ) {
        val result = TimerPresetValidator.validateConfig(
            focusMinutesText = focusText,
            shortBreakMinutesText = shortBreakText,
            longBreakMinutesText = longBreakText,
            longBreakIntervalText = intervalText,
            customCountdownMinutesText = countdownText,
            autoStartBreak = autoStartBreak,
            autoStartNextFocus = autoStartNextFocus,
        )
        if (result is TimerConfigValidationResult.Valid) {
            viewModelScope.launch {
                timerRepository.updateBaseConfig(result.config)
                onResult(result)
            }
        } else {
            onResult(result)
        }
    }

    fun updateBaseAutoTransitions(autoStartBreak: Boolean, autoStartNextFocus: Boolean) {
        viewModelScope.launch {
            timerRepository.updateBaseAutoTransitions(
                autoStartBreak = autoStartBreak,
                autoStartNextFocus = autoStartNextFocus,
            )
        }
    }

    fun resetBaseToClassic(onDone: (TimerConfig) -> Unit) {
        viewModelScope.launch {
            timerRepository.resetBaseConfigToClassic()
            onDone(TimerConfig.CLASSIC_DEFAULT)
        }
    }

    fun selectPreset(presetId: String?) {
        viewModelScope.launch {
            timerRepository.selectPreset(presetId)
        }
    }

    fun createPreset(
        rawName: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
        onResult: (TimerPresetValidationResult) -> Unit,
    ) {
        val existing = uiState.value.preferences.presets
        val result = TimerPresetValidator.validatePreset(
            rawName = rawName,
            focusMinutesText = focusText,
            shortBreakMinutesText = shortBreakText,
            longBreakMinutesText = longBreakText,
            longBreakIntervalText = intervalText,
            customCountdownMinutesText = countdownText,
            autoStartBreak = autoStartBreak,
            autoStartNextFocus = autoStartNextFocus,
            existingPresets = existing,
            excludePresetId = null,
        )
        if (result is TimerPresetValidationResult.Valid) {
            viewModelScope.launch {
                timerRepository.createPreset(
                    name = result.normalizedName,
                    config = result.config,
                    activateImmediately = true,
                )
                onResult(result)
            }
        } else {
            onResult(result)
        }
    }

    fun updatePreset(
        presetId: String,
        rawName: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
        onResult: (TimerPresetValidationResult) -> Unit,
    ) {
        val existing = uiState.value.preferences.presets
        val result = TimerPresetValidator.validatePreset(
            rawName = rawName,
            focusMinutesText = focusText,
            shortBreakMinutesText = shortBreakText,
            longBreakMinutesText = longBreakText,
            longBreakIntervalText = intervalText,
            customCountdownMinutesText = countdownText,
            autoStartBreak = autoStartBreak,
            autoStartNextFocus = autoStartNextFocus,
            existingPresets = existing,
            excludePresetId = presetId,
        )
        if (result is TimerPresetValidationResult.Valid) {
            viewModelScope.launch {
                timerRepository.updatePreset(
                    presetId = presetId,
                    name = result.normalizedName,
                    config = result.config,
                )
                onResult(result)
            }
        } else {
            onResult(result)
        }
    }

    fun deletePreset(presetId: String) {
        viewModelScope.launch {
            timerRepository.deletePreset(presetId)
        }
    }

    companion object {
        fun factory(timerRepository: TimerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SettingsViewModel(timerRepository = timerRepository) as T
            }
    }
}
