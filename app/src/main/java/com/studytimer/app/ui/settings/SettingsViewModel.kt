package com.studytimer.app.ui.settings

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytimer.app.BuildConfig
import com.studytimer.app.data.os.CustomSoundImportResult
import com.studytimer.app.data.os.CustomSoundStorage
import com.studytimer.app.data.repository.TimerRepository
import com.studytimer.app.domain.export.StudyDataExporter
import com.studytimer.app.domain.model.AccentPalette
import com.studytimer.app.domain.model.AlertSettings
import com.studytimer.app.domain.model.AppearanceSettings
import com.studytimer.app.domain.model.CompletionSound
import com.studytimer.app.domain.model.ThemeMode
import com.studytimer.app.domain.model.TimerPreferencesSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.ZoneId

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
    val isImportingSound: Boolean = false,
    val soundImportStatus: DataOperationStatus = DataOperationStatus.Idle,
    val isDataOperationRunning: Boolean = false,
    val dataOperationStatus: DataOperationStatus = DataOperationStatus.Idle,
)

class SettingsViewModel(
    private val timerRepository: TimerRepository,
) : ViewModel() {

    private val dataOperationRunningFlow = MutableStateFlow(false)
    private val dataOperationStatusFlow = MutableStateFlow<DataOperationStatus>(DataOperationStatus.Idle)
    private val soundImportingFlow = MutableStateFlow(false)
    private val soundImportStatusFlow = MutableStateFlow<DataOperationStatus>(DataOperationStatus.Idle)

    private val opsFlow = combine(
        dataOperationRunningFlow,
        dataOperationStatusFlow,
        soundImportingFlow,
        soundImportStatusFlow,
    ) { dataRunning, dataStatus, soundRunning, soundStatus ->
        OpsTuple(dataRunning, dataStatus, soundRunning, soundStatus)
    }

    private data class OpsTuple(
        val dataRunning: Boolean,
        val dataStatus: DataOperationStatus,
        val soundRunning: Boolean,
        val soundStatus: DataOperationStatus,
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        timerRepository.preferencesSnapshotFlow,
        timerRepository.appearanceSettingsFlow,
        timerRepository.alertSettingsFlow,
        timerRepository.exactAlarmGranted,
        opsFlow,
    ) { prefs, appearance, alerts, exactAlarm, ops ->
        SettingsUiState(
            preferences = prefs,
            appearance = appearance,
            alertSettings = alerts,
            exactAlarmGranted = exactAlarm,
            isImportingSound = ops.soundRunning,
            soundImportStatus = ops.soundStatus,
            isDataOperationRunning = ops.dataRunning,
            dataOperationStatus = ops.dataStatus,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun refreshExactAlarmStatus() {
        timerRepository.refreshExactAlarmStatus()
    }

    fun updateGlobalAutoTransitions(autoStartBreak: Boolean, autoStartNextFocus: Boolean) {
        viewModelScope.launch {
            timerRepository.updateBaseAutoTransitions(
                autoStartBreak = autoStartBreak,
                autoStartNextFocus = autoStartNextFocus,
            )
        }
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

    fun setCompletionSound(sound: CompletionSound) {
        soundImportStatusFlow.value = DataOperationStatus.Idle
        viewModelScope.launch {
            timerRepository.setCompletionSound(sound)
        }
    }

    fun setCompletionVibration(enabled: Boolean) {
        viewModelScope.launch {
            timerRepository.setCompletionVibration(enabled)
        }
    }

    fun importCustomSound(context: Context, sourceUri: Uri, onImported: (fileName: String) -> Unit = {}) {
        if (soundImportingFlow.value) return
        val appContext = context.applicationContext
        soundImportingFlow.value = true
        soundImportStatusFlow.value = DataOperationStatus.Idle
        viewModelScope.launch {
            try {
                CustomSoundStorage.soundOpMutex.withLock {
                    val current = timerRepository.currentAlertSettings()
                    val previousFileName = current.customSoundFileName
                    val previousRevision = current.customSoundRevision
                    val nextRev = previousRevision + 1L

                    when (
                        val result = CustomSoundStorage.stageImportFromUri(
                            context = appContext,
                            sourceUri = sourceUri,
                            nextRevision = nextRev,
                        )
                    ) {
                        is CustomSoundImportResult.Success -> {
                            try {
                                timerRepository.commitCustomCompletionSound(
                                    fileName = result.fileName,
                                    displayName = result.displayName,
                                    revision = result.revision,
                                    previousRevision = previousRevision,
                                )
                            } catch (commitError: Throwable) {
                                // Roll back ONLY the newly staged clip; keep previous clip, prefs, and channel intact!
                                withContext(Dispatchers.IO) {
                                    CustomSoundStorage.deleteSoundFile(appContext, result.fileName)
                                }
                                throw commitError
                            }
                            // Delete previous file ONLY after replacement file, DataStore, and new channel all succeeded.
                            if (!previousFileName.isNullOrBlank() && previousFileName != result.fileName) {
                                withContext(Dispatchers.IO) {
                                    CustomSoundStorage.deleteSoundFile(appContext, previousFileName)
                                }
                            }
                            soundImportStatusFlow.value = DataOperationStatus.Success(
                                "Imported \"${result.displayName}\" for completion alerts."
                            )
                            onImported(result.fileName)
                        }
                        is CustomSoundImportResult.Error -> {
                            soundImportStatusFlow.value = DataOperationStatus.Error(result.message)
                        }
                    }
                }
            } catch (t: Throwable) {
                val msg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to import audio clip."
                soundImportStatusFlow.value = DataOperationStatus.Error(msg)
            } finally {
                soundImportingFlow.value = false
            }
        }
    }

    fun removeCustomSound(context: Context) {
        if (soundImportingFlow.value) return
        val appContext = context.applicationContext
        soundImportingFlow.value = true
        viewModelScope.launch {
            try {
                CustomSoundStorage.soundOpMutex.withLock {
                    val current = timerRepository.currentAlertSettings()
                    val previousFileName = current.customSoundFileName
                    val previousRevision = current.customSoundRevision
                    // Commit DataStore switch away from CUSTOM and ensure fallback channel BEFORE deleting file.
                    timerRepository.clearCustomCompletionSound(previousRevision = previousRevision)
                    if (!previousFileName.isNullOrBlank()) {
                        withContext(Dispatchers.IO) {
                            CustomSoundStorage.deleteSoundFile(appContext, previousFileName)
                        }
                    }
                    soundImportStatusFlow.value = DataOperationStatus.Info("Removed imported sound.")
                }
            } catch (t: Throwable) {
                val msg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to remove imported sound."
                soundImportStatusFlow.value = DataOperationStatus.Error(msg)
            } finally {
                soundImportingFlow.value = false
            }
        }
    }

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

    companion object {
        fun factory(timerRepository: TimerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SettingsViewModel(timerRepository = timerRepository) as T
            }
    }
}
