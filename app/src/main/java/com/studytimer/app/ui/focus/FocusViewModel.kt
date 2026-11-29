package com.studytimer.app.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.studytimer.app.data.os.AlarmSchedulePrecision
import com.studytimer.app.data.repository.TimerRepository
import com.studytimer.app.domain.model.ActiveTimerState
import com.studytimer.app.domain.model.CompletionDraft
import com.studytimer.app.domain.model.RecoveryNotice
import com.studytimer.app.domain.model.Subject
import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.model.TimerMode
import com.studytimer.app.domain.model.TimerPhase
import com.studytimer.app.domain.model.TimerPreferencesSnapshot
import com.studytimer.app.domain.model.TimerPreset
import com.studytimer.app.domain.model.TimerStatus
import com.studytimer.app.domain.timer.TimerDisplayState
import com.studytimer.app.domain.timer.TimerEngine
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

data class FocusUiState(
    val display: TimerDisplayState = TimerDisplayState(
        mode = TimerMode.POMODORO,
        phase = TimerPhase.FOCUS,
        status = TimerStatus.IDLE,
        displayMs = 25L * 60L * 1000L,
        progress = 0f,
        completedFocusCountInCycle = 0,
        longBreakInterval = 4,
        recoveryNotice = RecoveryNotice.NONE,
    ),
    val customCountdownMinutes: Int = 30,
    val baseConfig: TimerConfig = TimerConfig.CLASSIC_DEFAULT,
    val presets: List<TimerPreset> = emptyList(),
    val activePresetId: String? = null,
    val pendingPolicyAppliesNextPhase: Boolean = false,
    val pendingDrafts: List<CompletionDraft> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val lastSelectedSubjectId: String? = null,
    val exactAlarmGranted: Boolean = true,
    val exactAlarmBannerDismissed: Boolean = false,
    val lastAlarmPrecision: AlarmSchedulePrecision? = null,
    val isModeSwitchAllowed: Boolean = true,
)

class FocusViewModel(
    private val repository: TimerRepository,
    private val engine: TimerEngine = TimerEngine(),
) : ViewModel() {

    private val exactAlarmBannerDismissed = MutableStateFlow(false)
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
    ) { subjects, lastId -> subjects to lastId }

    val uiState: StateFlow<FocusUiState> = combine(
        repository.activeTimerStateFlow,
        repository.preferencesSnapshotFlow,
        repository.pendingDraftsFlow,
        subjectMetadataFlow,
        repository.exactAlarmGranted,
        exactAlarmBannerDismissed,
        repository.lastAlarmPrecision,
        tickerFlow,
    ) { values ->
        val activeState = values[0] as ActiveTimerState
        val prefsSnapshot = values[1] as TimerPreferencesSnapshot
        val policy = prefsSnapshot.effectivePolicy
        @Suppress("UNCHECKED_CAST")
        val drafts = values[2] as List<CompletionDraft>
        @Suppress("UNCHECKED_CAST")
        val subjectMeta = values[3] as Pair<List<Subject>, String?>
        val exactGranted = values[4] as Boolean
        val dismissed = values[5] as Boolean
        val precision = values[6] as AlarmSchedulePrecision?

        val sample = repository.clockProvider.sample()
        val display = engine.computeDisplay(activeState, sample, policy)

        if (
            activeState.status == TimerStatus.RUNNING &&
            activeState.mode != TimerMode.STOPWATCH &&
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
            customCountdownMinutes = prefsSnapshot.effectiveConfig.customCountdownMinutes,
            baseConfig = prefsSnapshot.baseConfig,
            presets = prefsSnapshot.presets,
            activePresetId = prefsSnapshot.activePresetId,
            pendingPolicyAppliesNextPhase = pendingNextPhase,
            pendingDrafts = drafts,
            subjects = subjectMeta.first,
            lastSelectedSubjectId = subjectMeta.second,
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
    fun onFinishEarly() = viewModelScope.launch { repository.finishEarly() }
    fun onSkipPhase() = viewModelScope.launch { repository.skipPhase() }
    fun onStopCycle() = viewModelScope.launch { repository.stopCycle() }
    fun onSelectMode(mode: TimerMode) = viewModelScope.launch { repository.selectMode(mode) }
    fun onSelectPreset(presetId: String?) = viewModelScope.launch { repository.selectPreset(presetId) }
    fun onAdjustCustomCountdown(deltaMinutes: Int) = viewModelScope.launch {
        val next = (uiState.value.customCountdownMinutes + deltaMinutes).coerceIn(1, 240)
        repository.setCustomCountdownMinutes(next)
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
    }

    fun onDiscardDraft(completionId: String) = viewModelScope.launch {
        repository.discardDraft(completionId)
    }

    companion object {
        fun factory(repository: TimerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FocusViewModel(repository = repository) as T
            }
    }
}
