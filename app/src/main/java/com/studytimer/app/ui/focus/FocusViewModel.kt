package com.studytimer.app.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytimer.app.data.os.AlarmSchedulePrecision
import com.studytimer.app.data.repository.StudyHistoryRepository
import com.studytimer.app.data.repository.SubjectMutationResult
import com.studytimer.app.data.repository.TimerRepository
import com.studytimer.app.domain.model.ActiveTimerState
import com.studytimer.app.domain.model.AppearanceSettings
import com.studytimer.app.domain.model.ClockBackgroundStyle
import com.studytimer.app.domain.model.ClockFontStyle
import com.studytimer.app.domain.model.CompletionDraft
import com.studytimer.app.domain.model.RecoveryNotice
import com.studytimer.app.domain.model.Subject
import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.model.TimerMode
import com.studytimer.app.domain.model.TimerPhase
import com.studytimer.app.domain.model.TimerPreferencesSnapshot
import com.studytimer.app.domain.model.TimerPreset
import com.studytimer.app.domain.model.TimerStatus
import com.studytimer.app.domain.timer.TimerActionTarget
import com.studytimer.app.domain.timer.TimerDisplayState
import com.studytimer.app.domain.timer.TimerEngine
import com.studytimer.app.domain.validation.TimerConfigValidationResult
import com.studytimer.app.domain.validation.TimerPresetValidationResult
import com.studytimer.app.domain.validation.TimerPresetValidator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InlineEditScope {
    ONE_SESSION_ONLY,
    SAVE_TO_DEFAULT,
    UPDATE_ACTIVE_PRESET,
    SAVE_AS_NEW_PRESET,
}

data class FocusUiState(
    val display: TimerDisplayState = TimerDisplayState(
        mode = TimerMode.STOPWATCH,
        phase = TimerPhase.STOPWATCH,
        status = TimerStatus.IDLE,
        displayMs = 0L,
        progress = 0f,
        completedFocusCountInCycle = 0,
        longBreakInterval = 4,
        recoveryNotice = RecoveryNotice.NONE,
    ),
    val actionTarget: TimerActionTarget? = null,
    val accumulatedStudyMs: Long = 0L,
    val effectiveConfig: TimerConfig = TimerConfig.CLASSIC_DEFAULT,
    val customCountdownMinutes: Int = 30,
    val baseConfig: TimerConfig = TimerConfig.CLASSIC_DEFAULT,
    val presets: List<TimerPreset> = emptyList(),
    val activePresetId: String? = null,
    val activePresetName: String? = null,
    val hasOneSessionOverride: Boolean = false,
    val pendingPolicyAppliesNextPhase: Boolean = false,
    val pendingDrafts: List<CompletionDraft> = emptyList(),
    val activeEditorDraft: CompletionDraft? = null,
    val subjects: List<Subject> = emptyList(),
    val lastSelectedSubjectId: String? = null,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val exactAlarmGranted: Boolean = true,
    val exactAlarmBannerDismissed: Boolean = false,
    val lastAlarmPrecision: AlarmSchedulePrecision? = null,
    val isModeSwitchAllowed: Boolean = true,
)

class FocusViewModel(
    private val repository: TimerRepository,
    private val historyRepository: StudyHistoryRepository,
    private val engine: TimerEngine = TimerEngine(),
) : ViewModel() {

    private val exactAlarmBannerDismissed = MutableStateFlow(false)
    private val activeEditorDraftIdFlow = MutableStateFlow<String?>(null)
    private var lastAutoReconciledSegmentId: String? = null

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val tickerFlow = repository.activeTimerStateFlow
        .map { it.status == TimerStatus.RUNNING }
        .distinctUntilChanged()
        .flatMapLatest { running ->
            if (!running) {
                flowOf(0L)
            } else {
                flow {
                    var tick = 0L
                    while (true) {
                        emit(tick++)
                        delay(250L)
                    }
                }
            }
        }

    private val subjectMetadataFlow = combine(
        repository.subjectsFlow,
        repository.lastSelectedSubjectIdFlow,
        repository.appearanceSettingsFlow,
    ) { subjects, lastId, appearance -> Triple(subjects, lastId, appearance) }

    private val draftPresentationFlow = combine(
        repository.pendingDraftsFlow,
        activeEditorDraftIdFlow,
    ) { drafts, editorId -> drafts to editorId }

    val uiState: StateFlow<FocusUiState> = combine(
        repository.activeTimerStateFlow,
        repository.preferencesSnapshotFlow,
        draftPresentationFlow,
        subjectMetadataFlow,
        repository.exactAlarmGranted,
        exactAlarmBannerDismissed,
        repository.lastAlarmPrecision,
        tickerFlow,
    ) { values ->
        val activeState = values[0] as ActiveTimerState
        val prefsSnapshot = values[1] as TimerPreferencesSnapshot
        val policy = prefsSnapshot.effectivePolicyFor(activeState.mode)
        @Suppress("UNCHECKED_CAST")
        val draftPair = values[2] as Pair<List<CompletionDraft>, String?>
        val drafts = draftPair.first
        val editorDraftId = draftPair.second
        val activeEditorDraft = editorDraftId?.let { id ->
            drafts.firstOrNull { it.completionId == id }
        }
        @Suppress("UNCHECKED_CAST")
        val subjectMeta = values[3] as Triple<List<Subject>, String?, AppearanceSettings>
        val exactGranted = values[4] as Boolean
        val dismissed = values[5] as Boolean
        val precision = values[6] as AlarmSchedulePrecision?

        val sample = repository.clockProvider.sample()
        val display = engine.computeDisplay(activeState, sample, policy)

        if (
            activeState.status == TimerStatus.RUNNING &&
            activeState.phase != TimerPhase.STOPWATCH &&
            display.displayMs == 0L &&
            activeState.segmentId != null &&
            activeState.segmentId != lastAutoReconciledSegmentId
        ) {
            lastAutoReconciledSegmentId = activeState.segmentId
            viewModelScope.launch { repository.reconcile() }
        } else if (activeState.status != TimerStatus.RUNNING) {
            lastAutoReconciledSegmentId = null
        }

        val pendingNextPhase = activeState.status != TimerStatus.IDLE &&
            activeState.mode != TimerMode.STOPWATCH &&
            activeState.plannedDurationMs != policy.durationFor(activeState.phase)

        FocusUiState(
            display = display,
            actionTarget = TimerActionTarget.fromState(activeState),
            accumulatedStudyMs = activeState.accumulatedElapsedMs,
            effectiveConfig = prefsSnapshot.effectiveConfigFor(activeState.mode),
            customCountdownMinutes = prefsSnapshot.effectiveConfigFor(TimerMode.CUSTOM_COUNTDOWN).customCountdownMinutes,
            baseConfig = prefsSnapshot.baseConfig,
            presets = prefsSnapshot.presets,
            activePresetId = prefsSnapshot.activePresetId,
            activePresetName = prefsSnapshot.activePreset?.name,
            hasOneSessionOverride = prefsSnapshot.hasOneSessionOverrideFor(activeState.mode),
            pendingPolicyAppliesNextPhase = pendingNextPhase,
            pendingDrafts = drafts,
            activeEditorDraft = activeEditorDraft,
            subjects = subjectMeta.first,
            lastSelectedSubjectId = subjectMeta.second,
            appearance = subjectMeta.third,
            exactAlarmGranted = exactGranted,
            exactAlarmBannerDismissed = dismissed,
            lastAlarmPrecision = precision,
            isModeSwitchAllowed = activeState.status == TimerStatus.IDLE,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FocusUiState(),
    )

    fun onStart() = viewModelScope.launch { repository.start() }
    fun onPause() = viewModelScope.launch { repository.pause() }
    fun onResume() = viewModelScope.launch { repository.resume() }
    fun onReset() = viewModelScope.launch { repository.reset() }
    fun onFinishEarly(expectedTarget: TimerActionTarget?) {
        val target = expectedTarget ?: return
        viewModelScope.launch { repository.finishStudy(target) }
    }

    /**
     * Explicit Finish & Save: finishes active/paused study matching [expectedTarget] and opens the
     * draft editor ONLY for the exact draft freshly created by this action (never for stale UI
     * presses, breaks, zero-elapsed finishes, or preexisting drafts).
     */
    fun onFinishAndSave(expectedTarget: TimerActionTarget?) {
        val target = expectedTarget ?: return
        viewModelScope.launch {
            val createdDraftId = repository.finishStudyAndReturnCreatedDraftId(target)
            if (createdDraftId != null) {
                activeEditorDraftIdFlow.value = createdDraftId
            }
        }
    }

    fun onOpenDraftEditor(completionId: String) {
        activeEditorDraftIdFlow.value = completionId
    }

    fun onDismissDraftEditor() {
        activeEditorDraftIdFlow.value = null
    }

    fun onCreateSubjectInline(
        rawName: String,
        onResult: (SubjectMutationResult) -> Unit,
    ) = viewModelScope.launch {
        val result = historyRepository.addSubject(rawName)
        onResult(result)
    }
    fun onSkipPhase() = viewModelScope.launch { repository.skipPhase() }
    fun onStopCycle() = viewModelScope.launch { repository.stopCycle() }
    fun onSelectMode(mode: TimerMode) = viewModelScope.launch { repository.selectMode(mode) }
    fun onSelectPreset(presetId: String?) = viewModelScope.launch { repository.selectPreset(presetId) }
    fun onSetClockFontStyle(style: ClockFontStyle) = viewModelScope.launch {
        repository.setClockFontStyle(style)
    }

    fun onSetClockBackgroundStyle(style: ClockBackgroundStyle) = viewModelScope.launch {
        repository.setClockBackgroundStyle(style)
    }

    fun onSetKeepScreenOn(enabled: Boolean) = viewModelScope.launch {
        repository.setKeepScreenOnWhileRunning(enabled)
    }

    fun onCustomBackgroundSaved() = viewModelScope.launch {
        repository.setHasCustomClockBackground(hasCustom = true, selectImmediately = true)
    }

    fun onCustomBackgroundRemoved() = viewModelScope.launch {
        repository.setHasCustomClockBackground(hasCustom = false, selectImmediately = false)
    }

    fun onStartOpenBreak(durationMinutes: Int) = viewModelScope.launch {
        repository.startOpenBreak(durationMinutes)
    }

    fun onClearOneSessionOverride() = viewModelScope.launch {
        repository.clearOneSessionOverride()
    }

    fun onSaveInlinePomodoro(
        scope: InlineEditScope,
        presetNameText: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        onResult: (errorSummary: String?) -> Unit,
    ) {
        val current = uiState.value
        val existing = current.effectiveConfig
        if (scope == InlineEditScope.SAVE_AS_NEW_PRESET) {
            val validation = TimerPresetValidator.validatePreset(
                rawName = presetNameText,
                focusMinutesText = focusText,
                shortBreakMinutesText = shortBreakText,
                longBreakMinutesText = longBreakText,
                longBreakIntervalText = intervalText,
                customCountdownMinutesText = existing.customCountdownMinutes.toString(),
                autoStartBreak = existing.autoStartBreak,
                autoStartNextFocus = existing.autoStartNextFocus,
                existingPresets = current.presets,
            )
            when (validation) {
                is TimerPresetValidationResult.Invalid -> {
                    val msg = listOfNotNull(
                        validation.nameError,
                        validation.focusError,
                        validation.shortBreakError,
                        validation.longBreakError,
                        validation.intervalError,
                    ).firstOrNull() ?: "Check the timer values."
                    onResult(msg)
                }

                is TimerPresetValidationResult.Valid -> {
                    viewModelScope.launch {
                        repository.createPreset(validation.normalizedName, validation.config, activateImmediately = true)
                        onResult(null)
                    }
                }
            }
            return
        }

        val validation = TimerPresetValidator.validateConfig(
            focusMinutesText = focusText,
            shortBreakMinutesText = shortBreakText,
            longBreakMinutesText = longBreakText,
            longBreakIntervalText = intervalText,
            customCountdownMinutesText = existing.customCountdownMinutes.toString(),
            autoStartBreak = existing.autoStartBreak,
            autoStartNextFocus = existing.autoStartNextFocus,
        )
        when (validation) {
            is TimerConfigValidationResult.Invalid -> {
                val msg = listOfNotNull(
                    validation.focusError,
                    validation.shortBreakError,
                    validation.longBreakError,
                    validation.intervalError,
                ).firstOrNull() ?: "Check the timer values."
                onResult(msg)
            }

            is TimerConfigValidationResult.Valid -> {
                viewModelScope.launch {
                    when (scope) {
                        InlineEditScope.ONE_SESSION_ONLY -> {
                            repository.setOneSessionOverride(TimerMode.POMODORO, validation.config)
                        }

                        InlineEditScope.SAVE_TO_DEFAULT -> {
                            repository.updateBaseConfig(validation.config)
                            repository.selectPreset(null)
                        }

                        InlineEditScope.UPDATE_ACTIVE_PRESET -> {
                            val activeId = current.activePresetId
                            val activeName = current.activePresetName
                            if (activeId != null && activeName != null) {
                                repository.updatePreset(activeId, activeName, validation.config)
                                repository.clearOneSessionOverride()
                            } else {
                                repository.updateBaseConfig(validation.config)
                            }
                        }

                        InlineEditScope.SAVE_AS_NEW_PRESET -> Unit
                    }
                    onResult(null)
                }
            }
        }
    }

    fun onCreatePreset(
        rawName: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        onResult: (TimerPresetValidationResult) -> Unit,
    ) {
        val current = uiState.value
        val existing = current.effectiveConfig
        val result = TimerPresetValidator.validatePreset(
            rawName = rawName,
            focusMinutesText = focusText,
            shortBreakMinutesText = shortBreakText,
            longBreakMinutesText = longBreakText,
            longBreakIntervalText = intervalText,
            customCountdownMinutesText = countdownText,
            autoStartBreak = existing.autoStartBreak,
            autoStartNextFocus = existing.autoStartNextFocus,
            existingPresets = current.presets,
            excludePresetId = null,
        )
        if (result is TimerPresetValidationResult.Valid) {
            viewModelScope.launch {
                repository.createPreset(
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

    fun onUpdatePreset(
        presetId: String,
        rawName: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        onResult: (TimerPresetValidationResult) -> Unit,
    ) {
        val current = uiState.value
        val existing = current.presets.firstOrNull { it.id == presetId }?.config ?: current.effectiveConfig
        val result = TimerPresetValidator.validatePreset(
            rawName = rawName,
            focusMinutesText = focusText,
            shortBreakMinutesText = shortBreakText,
            longBreakMinutesText = longBreakText,
            longBreakIntervalText = intervalText,
            customCountdownMinutesText = countdownText,
            autoStartBreak = existing.autoStartBreak,
            autoStartNextFocus = existing.autoStartNextFocus,
            existingPresets = current.presets,
            excludePresetId = presetId,
        )
        if (result is TimerPresetValidationResult.Valid) {
            viewModelScope.launch {
                repository.updatePreset(
                    presetId = presetId,
                    name = result.normalizedName,
                    config = result.config,
                )
                if (presetId == current.activePresetId) {
                    repository.clearOneSessionOverride()
                }
                onResult(result)
            }
        } else {
            onResult(result)
        }
    }

    fun onDeletePreset(presetId: String) = viewModelScope.launch {
        repository.deletePreset(presetId)
    }

    fun onResetBaseToClassic() = viewModelScope.launch {
        repository.resetBaseConfigToClassic()
        repository.selectPreset(null)
    }

    fun onSaveInlineCountdown(
        scope: InlineEditScope,
        presetNameText: String,
        countdownMinutesText: String,
        onResult: (errorSummary: String?) -> Unit,
    ) {
        val current = uiState.value
        val existing = current.effectiveConfig
        if (scope == InlineEditScope.SAVE_AS_NEW_PRESET) {
            val validation = TimerPresetValidator.validatePreset(
                rawName = presetNameText,
                focusMinutesText = existing.focusMinutes.toString(),
                shortBreakMinutesText = existing.shortBreakMinutes.toString(),
                longBreakMinutesText = existing.longBreakMinutes.toString(),
                longBreakIntervalText = existing.longBreakInterval.toString(),
                customCountdownMinutesText = countdownMinutesText,
                autoStartBreak = existing.autoStartBreak,
                autoStartNextFocus = existing.autoStartNextFocus,
                existingPresets = current.presets,
            )
            when (validation) {
                is TimerPresetValidationResult.Invalid -> {
                    val msg = listOfNotNull(validation.nameError, validation.countdownError)
                        .firstOrNull() ?: "Check the preset name and countdown minutes."
                    onResult(msg)
                }
                is TimerPresetValidationResult.Valid -> {
                    viewModelScope.launch {
                        repository.createPreset(validation.normalizedName, validation.config, activateImmediately = true)
                        onResult(null)
                    }
                }
            }
            return
        }
        val validation = TimerPresetValidator.validateConfig(
            focusMinutesText = existing.focusMinutes.toString(),
            shortBreakMinutesText = existing.shortBreakMinutes.toString(),
            longBreakMinutesText = existing.longBreakMinutes.toString(),
            longBreakIntervalText = existing.longBreakInterval.toString(),
            customCountdownMinutesText = countdownMinutesText,
            autoStartBreak = existing.autoStartBreak,
            autoStartNextFocus = existing.autoStartNextFocus,
        )
        when (validation) {
            is TimerConfigValidationResult.Invalid -> {
                onResult(validation.countdownError ?: "Enter countdown minutes (1–240).")
            }

            is TimerConfigValidationResult.Valid -> {
                viewModelScope.launch {
                    when (scope) {
                        InlineEditScope.ONE_SESSION_ONLY -> {
                            repository.setOneSessionOverride(TimerMode.CUSTOM_COUNTDOWN, validation.config)
                        }

                        InlineEditScope.SAVE_TO_DEFAULT -> {
                            repository.updateBaseConfig(
                                current.baseConfig.copy(customCountdownMinutes = validation.config.customCountdownMinutes)
                            )
                            repository.selectPreset(null)
                        }

                        InlineEditScope.UPDATE_ACTIVE_PRESET -> {
                            val activeId = current.activePresetId
                            val activeName = current.activePresetName
                            if (activeId != null && activeName != null) {
                                repository.updatePreset(activeId, activeName, validation.config)
                                repository.clearOneSessionOverride()
                            } else {
                                repository.setCustomCountdownMinutes(validation.config.customCountdownMinutes)
                            }
                        }

                        InlineEditScope.SAVE_AS_NEW_PRESET -> Unit
                    }
                    onResult(null)
                }
            }
        }
    }

    fun onDismissRecoveryNotice() = viewModelScope.launch { repository.dismissRecoveryNotice() }
    fun onDismissExactAlarmBanner() {
        exactAlarmBannerDismissed.value = true
    }

    fun onSaveDraft(
        completionId: String,
        subjectId: String?,
        topic: String,
        notes: String,
    ) = viewModelScope.launch {
        repository.saveDraft(
            completionId = completionId,
            subjectId = subjectId,
            topic = topic,
            notes = notes,
        )
        if (activeEditorDraftIdFlow.value == completionId) {
            activeEditorDraftIdFlow.value = null
        }
    }

    fun onDiscardDraft(completionId: String) = viewModelScope.launch {
        repository.discardDraft(completionId)
        if (activeEditorDraftIdFlow.value == completionId) {
            activeEditorDraftIdFlow.value = null
        }
    }

    companion object {
        fun factory(
            repository: TimerRepository,
            historyRepository: StudyHistoryRepository,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FocusViewModel(
                        repository = repository,
                        historyRepository = historyRepository,
                    ) as T
            }
    }
}
