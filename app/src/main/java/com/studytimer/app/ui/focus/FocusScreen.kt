package com.studytimer.app.ui.focus

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studytimer.app.data.repository.SubjectMutationResult
import com.studytimer.app.domain.model.CompletionDraft
import com.studytimer.app.domain.model.CompletionStatus
import com.studytimer.app.domain.model.RecoveryNotice
import com.studytimer.app.domain.model.Subject
import com.studytimer.app.domain.model.TimerMode
import com.studytimer.app.domain.model.TimerPhase
import com.studytimer.app.domain.model.TimerStatus
import com.studytimer.app.domain.timer.TimerActionTarget
import com.studytimer.app.ui.theme.ReadingRoomClockFontFamily
import com.studytimer.app.ui.theme.StudyColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    uiState: FocusUiState,
    isFullScreen: Boolean,
    onToggleFullScreen: (Boolean) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onFinishEarly: (TimerActionTarget?) -> Unit,
    onFinishAndSave: (TimerActionTarget?) -> Unit,
    onOpenDraftEditor: (completionId: String) -> Unit,
    onDismissDraftEditor: () -> Unit,
    onCreateSubjectInline: (rawName: String, onResult: (SubjectMutationResult) -> Unit) -> Unit,
    onSkipPhase: () -> Unit,
    onStopCycle: () -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onSelectPreset: (String?) -> Unit,
    onStartOpenBreak: (Int) -> Unit,
    onClearOneSessionOverride: () -> Unit,
    onSaveInlinePomodoro: (
        scope: InlineEditScope,
        presetNameText: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        onResult: (errorSummary: String?) -> Unit,
    ) -> Unit,
    onSaveInlineCountdown: (
        scope: InlineEditScope,
        countdownMinutesText: String,
        onResult: (errorSummary: String?) -> Unit,
    ) -> Unit,
    onDismissRecoveryNotice: () -> Unit,
    onDismissExactAlarmBanner: () -> Unit,
    onSaveDraft: (completionId: String, subjectId: String?, topic: String, notes: String) -> Unit,
    onDiscardDraft: (completionId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val display = uiState.display
    val isBreakPhase = display.phase == TimerPhase.SHORT_BREAK || display.phase == TimerPhase.LONG_BREAK
    val isOpenEndedBreak = display.mode == TimerMode.STOPWATCH && display.phase == TimerPhase.SHORT_BREAK
    val isCountUpDisplay = display.phase == TimerPhase.STOPWATCH

    val accent = when {
        isBreakPhase -> StudyColors.BreakAccent
        display.status == TimerStatus.PAUSED -> StudyColors.WarningAccent
        else -> StudyColors.FocusAccent
    }
    val onAccent = when {
        isBreakPhase -> StudyColors.OnBreakAccent
        display.status == TimerStatus.PAUSED -> StudyColors.OnWarningAccent
        else -> StudyColors.OnFocusAccent
    }

    var showDraftInbox by rememberSaveable { mutableStateOf(false) }
    val editorDraft = uiState.activeEditorDraft

    var showInlinePomodoroSheet by remember { mutableStateOf(false) }
    var showInlineCountdownSheet by remember { mutableStateOf(false) }
    var showOpenBreakPicker by remember { mutableStateOf(false) }
    var fullScreenPureBlack by rememberSaveable { mutableStateOf(false) }

    val formattedTime = formatDuration(display.displayMs, countUp = isCountUpDisplay)

    if (isFullScreen) {
        FullScreenClockView(
            formattedTime = formattedTime,
            uiState = uiState,
            isBreakPhase = isBreakPhase,
            isOpenEndedBreak = isOpenEndedBreak,
            accent = accent,
            onAccent = onAccent,
            pureBlackBackground = fullScreenPureBlack,
            onTogglePureBlack = { fullScreenPureBlack = !fullScreenPureBlack },
            onExitFullScreen = { onToggleFullScreen(false) },
            onStart = onStart,
            onPause = onPause,
            onResume = onResume,
            onFinishEarly = { onFinishEarly(uiState.actionTarget) },
            onFinishAndSave = { onFinishAndSave(uiState.actionTarget) },
            onSkipPhase = onSkipPhase,
            onOpenBreakPicker = { showOpenBreakPicker = true },
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(StudyColors.Canvas),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top utility row: labeled Drafts bell with live count + Full-screen toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DraftInboxBellButton(
                        draftCount = uiState.pendingDrafts.size,
                        onClick = { showDraftInbox = true },
                    )
                    IconButton(
                        onClick = { onToggleFullScreen(true) },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Enter full-screen clock",
                            tint = StudyColors.TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Centered quiet mode switcher (Focus · Pomodoro · Countdown)
                QuietModeRow(
                    selectedMode = display.mode,
                    enabled = uiState.isModeSwitchAllowed,
                    onSelectMode = onSelectMode,
                )

                // Quiet contextual banners (only shown when directly relevant — never on clean count-up Focus)
                if (display.recoveryNotice == RecoveryNotice.CLOCK_SKEW_PAUSED) {
                    Spacer(modifier = Modifier.height(10.dp))
                    InfoBanner(
                        icon = Icons.Rounded.WarningAmber,
                        tint = StudyColors.WarningAccent,
                        container = StudyColors.WarningAccentDim,
                        text = "Device clock shifted after reboot. Timer paused safely.",
                        actionLabel = "Dismiss",
                        onAction = onDismissRecoveryNotice,
                    )
                }

                val needsAlarmPrecision = display.mode != TimerMode.STOPWATCH || isOpenEndedBreak
                if (needsAlarmPrecision && !uiState.exactAlarmGranted && !uiState.exactAlarmBannerDismissed) {
                    Spacer(modifier = Modifier.height(10.dp))
                    InfoBanner(
                        icon = Icons.Rounded.NotificationsActive,
                        tint = StudyColors.FocusAccent,
                        container = StudyColors.FocusAccentDim,
                        text = "Background alarms are inexact. Allow exact alarms for on-time alerts.",
                        actionLabel = "Allow",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        onDismiss = onDismissExactAlarmBanner,
                    )
                }



                Spacer(modifier = Modifier.weight(1f, fill = true))
                Spacer(modifier = Modifier.height(20.dp))

                // Quiet phase eyebrow (omitted on fresh idle open-ended Focus for calm emptiness)
                val showEyebrow = display.mode != TimerMode.STOPWATCH ||
                    display.status != TimerStatus.IDLE ||
                    isOpenEndedBreak
                if (showEyebrow) {
                    ReadingRoomPhaseEyebrow(
                        display = display,
                        isOpenEndedBreak = isOpenEndedBreak,
                        accumulatedStudyMs = uiState.accumulatedStudyMs,
                        accent = accent,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Authoritative Reading Room Clock Numerals (tappable in Pomodoro/Countdown to edit inline)
                val canTapClockToEdit = display.mode != TimerMode.STOPWATCH
                val clockModifier = if (canTapClockToEdit) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Edit timer durations",
                            onClick = {
                                if (display.mode == TimerMode.POMODORO) {
                                    showInlinePomodoroSheet = true
                                } else if (display.mode == TimerMode.CUSTOM_COUNTDOWN) {
                                    showInlineCountdownSheet = true
                                }
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                } else {
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                }

                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = ReadingRoomClockFontFamily,
                        fontSize = if (formattedTime.length > 5) 66.sp else 80.sp,
                        lineHeight = 86.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (isBreakPhase) StudyColors.BreakAccent else StudyColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = clockModifier.semantics {
                        contentDescription = "Timer $formattedTime"
                    },
                )

                // Whisper-thin progress hairline ONLY for countdown / break / Pomodoro (never on count-up Focus)
                if (!isCountUpDisplay) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { display.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .width(180.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = accent,
                        trackColor = StudyColors.SurfaceMuted,
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {},
                    )
                }

                // Inline editable duration pill directly on Pomodoro / Countdown screens
                if (display.mode == TimerMode.POMODORO) {
                    Spacer(modifier = Modifier.height(18.dp))
                    val cfg = uiState.effectiveConfig
                    val sourceTag = when {
                        uiState.hasOneSessionOverride -> "This session"
                        uiState.activePresetName != null -> uiState.activePresetName
                        else -> "Default"
                    }
                    InlineConfigTrigger(
                        primaryText = "${cfg.focusMinutes} / ${cfg.shortBreakMinutes} / ${cfg.longBreakMinutes} min",
                        secondaryTag = sourceTag,
                        showClearOverride = uiState.hasOneSessionOverride,
                        onEditClick = { showInlinePomodoroSheet = true },
                        onClearOverride = onClearOneSessionOverride,
                    )
                } else if (display.mode == TimerMode.CUSTOM_COUNTDOWN) {
                    Spacer(modifier = Modifier.height(18.dp))
                    val sourceTag = when {
                        uiState.hasOneSessionOverride -> "This session"
                        uiState.activePresetName != null -> uiState.activePresetName
                        else -> "Default"
                    }
                    InlineConfigTrigger(
                        primaryText = "${uiState.customCountdownMinutes} min countdown",
                        secondaryTag = sourceTag,
                        showClearOverride = uiState.hasOneSessionOverride,
                        onEditClick = { showInlineCountdownSheet = true },
                        onClearOverride = onClearOneSessionOverride,
                    )
                }

                if (uiState.pendingPolicyAppliesNextPhase) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Active segment keeps its duration; edits apply on the next phase.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextMuted,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.weight(1.15f, fill = true))
                Spacer(modifier = Modifier.height(24.dp))

                // Calm, brief primary & secondary session controls
                FocusActionControls(
                    uiState = uiState,
                    isBreakPhase = isBreakPhase,
                    isOpenEndedBreak = isOpenEndedBreak,
                    accent = accent,
                    onAccent = onAccent,
                    onStart = onStart,
                    onPause = onPause,
                    onResume = onResume,
                    onReset = onReset,
                    onFinishEarly = { onFinishEarly(uiState.actionTarget) },
                    onFinishAndSave = { onFinishAndSave(uiState.actionTarget) },
                    onSkipPhase = onSkipPhase,
                    onStopCycle = onStopCycle,
                    onOpenBreakPicker = { showOpenBreakPicker = true },
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Inline Pomodoro editor sheet (one-session vs saved preset/default choice)
    if (showInlinePomodoroSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInlinePomodoroSheet = false },
            sheetState = sheetState,
            containerColor = StudyColors.Surface,
            contentColor = StudyColors.TextPrimary,
        ) {
            InlinePomodoroEditorSheet(
                uiState = uiState,
                onSelectPreset = { id ->
                    onSelectPreset(id)
                    showInlinePomodoroSheet = false
                },
                onSave = { scope, presetName, focusTxt, shortTxt, longTxt, intervalTxt, onErr ->
                    onSaveInlinePomodoro(scope, presetName, focusTxt, shortTxt, longTxt, intervalTxt) { err ->
                        if (err == null) {
                            showInlinePomodoroSheet = false
                        } else {
                            onErr(err)
                        }
                    }
                },
                onDismiss = { showInlinePomodoroSheet = false },
            )
        }
    }

    // Inline Countdown editor sheet (one-session vs saved default/preset choice)
    if (showInlineCountdownSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInlineCountdownSheet = false },
            sheetState = sheetState,
            containerColor = StudyColors.Surface,
            contentColor = StudyColors.TextPrimary,
        ) {
            InlineCountdownEditorSheet(
                uiState = uiState,
                onSave = { scope, minutesText, onErr ->
                    onSaveInlineCountdown(scope, minutesText) { err ->
                        if (err == null) {
                            showInlineCountdownSheet = false
                        } else {
                            onErr(err)
                        }
                    }
                },
                onDismiss = { showInlineCountdownSheet = false },
            )
        }
    }

    // Open-ended Focus manual timed break picker sheet
    if (showOpenBreakPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOpenBreakPicker = false },
            sheetState = sheetState,
            containerColor = StudyColors.Surface,
            contentColor = StudyColors.TextPrimary,
        ) {
            OpenBreakPickerSheet(
                defaultBreakMinutes = uiState.effectiveConfig.shortBreakMinutes,
                onStartBreak = { mins ->
                    showOpenBreakPicker = false
                    onStartOpenBreak(mins)
                },
                onDismiss = { showOpenBreakPicker = false },
            )
        }
    }

    // Opt-in Draft Inbox sheet (opened from the labeled Drafts bell)
    if (showDraftInbox) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDraftInbox = false },
            sheetState = sheetState,
            containerColor = StudyColors.Surface,
            contentColor = StudyColors.TextPrimary,
        ) {
            DraftInboxSheetContent(
                drafts = uiState.pendingDrafts,
                onOpenDraft = { completionId ->
                    showDraftInbox = false
                    onOpenDraftEditor(completionId)
                },
                onDiscardDraft = onDiscardDraft,
                onClose = { showDraftInbox = false },
            )
        }
    }

    // Opt-in Completion Draft editor sheet (ONLY opened by explicit Finish & Save or from Draft Inbox).
    // Dismissing keeps the draft persisted in the inbox.
    if (editorDraft != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissDraftEditor,
            sheetState = sheetState,
            containerColor = StudyColors.Surface,
            contentColor = StudyColors.TextPrimary,
        ) {
            CompletionDraftSheetContent(
                draft = editorDraft,
                subjects = uiState.subjects,
                lastSelectedSubjectId = uiState.lastSelectedSubjectId,
                onCreateSubjectInline = onCreateSubjectInline,
                onSave = { subjectId, topic, notes ->
                    onSaveDraft(editorDraft.completionId, subjectId, topic, notes)
                },
                onDiscard = {
                    onDiscardDraft(editorDraft.completionId)
                },
                onKeepDraft = onDismissDraftEditor,
            )
        }
    }
}

@Composable
private fun FullScreenClockView(
    formattedTime: String,
    uiState: FocusUiState,
    isBreakPhase: Boolean,
    isOpenEndedBreak: Boolean,
    accent: Color,
    onAccent: Color,
    pureBlackBackground: Boolean,
    onTogglePureBlack: () -> Unit,
    onExitFullScreen: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinishEarly: () -> Unit,
    onFinishAndSave: () -> Unit,
    onSkipPhase: () -> Unit,
    onOpenBreakPicker: () -> Unit,
) {
    val display = uiState.display
    var controlsVisible by remember { mutableStateOf(false) }
    var showEntryHint by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(2_600L)
        showEntryHint = false
    }

    LaunchedEffect(controlsVisible, display.status) {
        if (controlsVisible && display.status == TimerStatus.RUNNING) {
            delay(4_000L)
            controlsVisible = false
        }
    }

    val bgColor = if (pureBlackBackground) StudyColors.FullScreenBlack else StudyColors.Canvas
    val clockColor = when {
        pureBlackBackground && isBreakPhase -> StudyColors.BreakAccent
        pureBlackBackground -> StudyColors.FullScreenOnBlackPrimary
        isBreakPhase -> StudyColors.BreakAccent
        else -> StudyColors.TextPrimary
    }
    val subTextColor = if (pureBlackBackground) StudyColors.FullScreenOnBlackMuted else StudyColors.TextSecondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = if (controlsVisible) "Hide clock controls" else "Show clock controls",
                onClick = {
                    showEntryHint = false
                    controlsVisible = !controlsVisible
                },
            )
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        // Pure unobstructed large Reading Room numerals centered on screen (zero decorative chrome)
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isBreakPhase) {
                Text(
                    text = if (isOpenEndedBreak) "Break" else if (display.phase == TimerPhase.LONG_BREAK) "Long Break" else "Short Break",
                    style = MaterialTheme.typography.labelLarge,
                    color = StudyColors.BreakAccent,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = ReadingRoomClockFontFamily,
                    fontSize = if (formattedTime.length > 5) 78.sp else 104.sp,
                    lineHeight = 110.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = clockColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.semantics {
                    contentDescription = "Full-screen timer $formattedTime"
                },
            )
            if (display.status == TimerStatus.PAUSED) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Paused",
                    style = MaterialTheme.typography.bodyMedium,
                    color = subTextColor,
                )
            }
        }

        // Subtle first-entry cue (fades out cleanly)
        AnimatedVisibility(
            visible = showEntryHint && !controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Text(
                text = "Tap anywhere for controls · Back to exit",
                style = MaterialTheme.typography.bodyMedium,
                color = subTextColor,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }

        // Tap-to-reveal accessible overlay controls
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = onTogglePureBlack,
                        shape = RoundedCornerShape(999.dp),
                        color = StudyColors.Surface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, StudyColors.BorderSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Contrast,
                                contentDescription = null,
                                tint = StudyColors.TextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (pureBlackBackground) "Warm Canvas" else "Pure Black",
                                style = MaterialTheme.typography.labelLarge,
                                color = StudyColors.TextPrimary,
                            )
                        }
                    }

                    Surface(
                        onClick = onExitFullScreen,
                        shape = RoundedCornerShape(999.dp),
                        color = StudyColors.Surface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, StudyColors.BorderSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FullscreenExit,
                                contentDescription = "Exit full-screen clock",
                                tint = StudyColors.TextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Exit",
                                style = MaterialTheme.typography.labelLarge,
                                color = StudyColors.TextPrimary,
                            )
                        }
                    }
                }

                // Minimal bottom session controls
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudyColors.Surface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, StudyColors.BorderSubtle),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when (display.status) {
                            TimerStatus.IDLE -> {
                                Button(
                                    onClick = onStart,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = onAccent,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Start")
                                }
                            }

                            TimerStatus.RUNNING -> {
                                FilledTonalButton(
                                    onClick = onPause,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pause")
                                }
                            }

                            TimerStatus.PAUSED -> {
                                Button(
                                    onClick = onResume,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = onAccent,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Resume")
                                }
                            }
                        }

                        if (display.mode == TimerMode.STOPWATCH && display.phase == TimerPhase.STOPWATCH && display.status != TimerStatus.IDLE) {
                            OutlinedButton(
                                onClick = onOpenBreakPicker,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text("Break")
                            }
                        }

                        if (isBreakPhase) {
                            OutlinedButton(
                                onClick = onSkipPhase,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(if (isOpenEndedBreak) "Back to Focus" else "Skip Break")
                            }
                        } else if (display.status != TimerStatus.IDLE) {
                            OutlinedButton(
                                onClick = onFinishEarly,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text("Finish")
                            }
                            FilledTonalButton(
                                onClick = onFinishAndSave,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.semantics {
                                    contentDescription = "Finish and save"
                                },
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietModeRow(
    selectedMode: TimerMode,
    enabled: Boolean,
    onSelectMode: (TimerMode) -> Unit,
) {
    val modes = listOf(
        TimerMode.STOPWATCH to "Focus",
        TimerMode.POMODORO to "Pomodoro",
        TimerMode.CUSTOM_COUNTDOWN to "Countdown",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        modes.forEach { (mode, label) ->
            val selected = selectedMode == mode
            val bg = if (selected) StudyColors.SurfaceElevated else Color.Transparent
            val fg = when {
                selected -> StudyColors.TextPrimary
                enabled -> StudyColors.TextMuted
                else -> StudyColors.TextMuted.copy(alpha = 0.45f)
            }
            Surface(
                onClick = { if (enabled) onSelectMode(mode) },
                enabled = enabled || selected,
                shape = RoundedCornerShape(999.dp),
                color = bg,
                border = if (selected) BorderStroke(1.dp, StudyColors.BorderSubtle) else null,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = fg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun ReadingRoomPhaseEyebrow(
    display: com.studytimer.app.domain.timer.TimerDisplayState,
    isOpenEndedBreak: Boolean,
    accumulatedStudyMs: Long,
    accent: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val label = when {
            isOpenEndedBreak -> "Break · Focus paused at ${formatDuration(accumulatedStudyMs, countUp = true)}"
            display.mode == TimerMode.STOPWATCH && display.status == TimerStatus.RUNNING -> "Focusing"
            display.mode == TimerMode.STOPWATCH && display.status == TimerStatus.PAUSED -> "Paused"
            display.phase == TimerPhase.SHORT_BREAK -> "Short Break"
            display.phase == TimerPhase.LONG_BREAK -> "Long Break"
            display.phase == TimerPhase.CUSTOM_COUNTDOWN -> when (display.status) {
                TimerStatus.IDLE -> "Countdown"
                TimerStatus.RUNNING -> "Counting down"
                TimerStatus.PAUSED -> "Paused"
            }
            else -> when (display.status) {
                TimerStatus.IDLE -> "Pomodoro Focus"
                TimerStatus.RUNNING -> "Focusing"
                TimerStatus.PAUSED -> "Paused"
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (display.phase == TimerPhase.SHORT_BREAK || display.phase == TimerPhase.LONG_BREAK) accent else StudyColors.TextSecondary,
        )

        if (display.mode == TimerMode.POMODORO) {
            val dotCount = display.longBreakInterval.coerceIn(1, 8)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(dotCount) { idx ->
                    val filled = idx < display.completedFocusCountInCycle
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (filled) StudyColors.FocusAccent else StudyColors.SurfaceMuted)
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineConfigTrigger(
    primaryText: String,
    secondaryTag: String,
    showClearOverride: Boolean,
    onEditClick: () -> Unit,
    onClearOverride: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onEditClick,
            shape = RoundedCornerShape(999.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = StudyColors.TextPrimary,
                )
                Text(
                    text = "· $secondaryTag",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit durations",
                    tint = StudyColors.FocusAccent,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        if (showClearOverride) {
            IconButton(
                onClick = onClearOverride,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Revert one-session duration edit",
                    tint = StudyColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun FocusActionControls(
    uiState: FocusUiState,
    isBreakPhase: Boolean,
    isOpenEndedBreak: Boolean,
    accent: Color,
    onAccent: Color,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onFinishEarly: () -> Unit,
    onFinishAndSave: () -> Unit,
    onSkipPhase: () -> Unit,
    onStopCycle: () -> Unit,
    onOpenBreakPicker: () -> Unit,
) {
    val display = uiState.display
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (display.status) {
            TimerStatus.IDLE -> {
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (display.phase) {
                            TimerPhase.SHORT_BREAK -> "Start Short Break"
                            TimerPhase.LONG_BREAK -> "Start Long Break"
                            TimerPhase.CUSTOM_COUNTDOWN -> "Start Countdown"
                            TimerPhase.STOPWATCH, TimerPhase.FOCUS -> "Start"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                val showSkipBreak = display.mode == TimerMode.POMODORO && isBreakPhase
                val showStopCycle = display.mode == TimerMode.POMODORO &&
                    (display.completedFocusCountInCycle > 0 || display.phase != TimerPhase.FOCUS)

                if (showSkipBreak || showStopCycle) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (showSkipBreak) {
                            FilledTonalButton(
                                onClick = onSkipPhase,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Skip Break")
                            }
                        }
                        if (showStopCycle) {
                            OutlinedButton(
                                onClick = onStopCycle,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stop Cycle")
                            }
                        }
                    }
                }
            }

            TimerStatus.RUNNING -> {
                if (isOpenEndedBreak) {
                    Button(
                        onClick = onSkipPhase,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudyColors.BreakAccent,
                            contentColor = StudyColors.OnBreakAccent,
                        ),
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Back to Focus", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onPause,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pause Break")
                        }
                        OutlinedButton(
                            onClick = onReset,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset")
                        }
                    }
                } else {
                    Button(
                        onClick = onPause,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudyColors.SurfaceElevated,
                            contentColor = StudyColors.TextPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pause", style = MaterialTheme.typography.titleMedium)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (!isBreakPhase) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onFinishEarly,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Finish", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = onFinishAndSave,
                                modifier = Modifier.weight(1.25f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Finish & Save", maxLines = 1)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (display.mode == TimerMode.STOPWATCH && display.phase == TimerPhase.STOPWATCH) {
                                OutlinedButton(
                                    onClick = onOpenBreakPicker,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Break", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = onReset,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Reset", maxLines = 1)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (display.mode == TimerMode.POMODORO) {
                                FilledTonalButton(
                                    onClick = onSkipPhase,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Skip Break", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = onReset,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Reset", maxLines = 1)
                            }
                        }
                    }
                }
            }

            TimerStatus.PAUSED -> {
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOpenEndedBreak) "Resume Break" else "Resume",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!isBreakPhase) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onFinishEarly,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Finish", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onFinishAndSave,
                            modifier = Modifier.weight(1.25f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Finish & Save", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (display.mode == TimerMode.STOPWATCH && display.phase == TimerPhase.STOPWATCH) {
                            OutlinedButton(
                                onClick = onOpenBreakPicker,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Break", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onReset,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Reset", maxLines = 1)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onSkipPhase,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(if (isOpenEndedBreak) "Back to Focus" else "Skip Break", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onReset,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Reset", maxLines = 1)
                        }
                    }
                }

                if (display.mode == TimerMode.POMODORO) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onStopCycle) {
                        Text("Stop & Reset Pomodoro Cycle", color = StudyColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun InlinePomodoroEditorSheet(
    uiState: FocusUiState,
    onSelectPreset: (String?) -> Unit,
    onSave: (
        scope: InlineEditScope,
        presetNameText: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        onError: (String) -> Unit,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val cfg = uiState.effectiveConfig
    var focusText by rememberSaveable { mutableStateOf(cfg.focusMinutes.toString()) }
    var shortText by rememberSaveable { mutableStateOf(cfg.shortBreakMinutes.toString()) }
    var longText by rememberSaveable { mutableStateOf(cfg.longBreakMinutes.toString()) }
    var intervalText by rememberSaveable { mutableStateOf(cfg.longBreakInterval.toString()) }
    var scope by rememberSaveable { mutableStateOf(InlineEditScope.ONE_SESSION_ONLY) }
    var newPresetName by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val quickRhythms = remember {
        listOf(
            Triple("25 / 5", 25, 5) to 15,
            Triple("50 / 5", 50, 5) to 15,
            Triple("50 / 10", 50, 10) to 20,
            Triple("1 / 1 (QA)", 1, 1) to 3,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Pomodoro Timing",
            style = MaterialTheme.typography.headlineSmall,
            color = StudyColors.TextPrimary,
        )

        if (uiState.display.status != TimerStatus.IDLE) {
            Text(
                text = "Your active timer will keep its current duration; changes apply on the next phase.",
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextMuted,
            )
        }

        // Quick saved preset switcher when presets exist
        if (uiState.presets.isNotEmpty()) {
            Text("Saved presets", style = MaterialTheme.typography.labelLarge, color = StudyColors.TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "inline_preset_default") {
                    FilterChip(
                        selected = uiState.activePresetId == null && !uiState.hasOneSessionOverride,
                        onClick = { onSelectPreset(null) },
                        label = {
                            Text("Default (${uiState.baseConfig.focusMinutes}/${uiState.baseConfig.shortBreakMinutes})")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.SurfaceElevated,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
                items(uiState.presets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = uiState.activePresetId == preset.id && !uiState.hasOneSessionOverride,
                        onClick = { onSelectPreset(preset.id) },
                        label = {
                            Text(
                                text = "${preset.name} (${preset.config.focusMinutes}/${preset.config.shortBreakMinutes})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 180.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.SurfaceElevated,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
            }
        }

        // Quick rhythm chips
        Text("Quick rhythm", style = MaterialTheme.typography.labelLarge, color = StudyColors.TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickRhythms, key = { it.first.first }) { (triple, longMin) ->
                val (label, fMin, sMin) = triple
                FilterChip(
                    selected = focusText == fMin.toString() && shortText == sMin.toString(),
                    onClick = {
                        focusText = fMin.toString()
                        shortText = sMin.toString()
                        longText = longMin.toString()
                        errorMessage = null
                    },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudyColors.FocusAccentDim,
                        selectedLabelColor = StudyColors.TextPrimary,
                        containerColor = StudyColors.SurfaceElevated,
                        labelColor = StudyColors.TextSecondary,
                    ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = focusText,
                onValueChange = { focusText = it.filter(Char::isDigit); errorMessage = null },
                label = { Text("Focus (m)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = shortText,
                onValueChange = { shortText = it.filter(Char::isDigit); errorMessage = null },
                label = { Text("Short (m)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = longText,
                onValueChange = { longText = it.filter(Char::isDigit); errorMessage = null },
                label = { Text("Long (m)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = intervalText,
                onValueChange = { intervalText = it.filter(Char::isDigit); errorMessage = null },
                label = { Text("Every N") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }

        HorizontalDivider(color = StudyColors.BorderSubtle)

        Text(
            text = "Apply changes to",
            style = MaterialTheme.typography.labelLarge,
            color = StudyColors.TextSecondary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "scope_one") {
                FilterChip(
                    selected = scope == InlineEditScope.ONE_SESSION_ONLY,
                    onClick = { scope = InlineEditScope.ONE_SESSION_ONLY; errorMessage = null },
                    label = { Text("This session only") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudyColors.FocusAccentDim,
                        selectedLabelColor = StudyColors.TextPrimary,
                        containerColor = StudyColors.SurfaceElevated,
                        labelColor = StudyColors.TextSecondary,
                    ),
                )
            }
            item(key = "scope_default") {
                FilterChip(
                    selected = scope == InlineEditScope.SAVE_TO_DEFAULT,
                    onClick = { scope = InlineEditScope.SAVE_TO_DEFAULT; errorMessage = null },
                    label = { Text("Save as Default") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudyColors.FocusAccentDim,
                        selectedLabelColor = StudyColors.TextPrimary,
                        containerColor = StudyColors.SurfaceElevated,
                        labelColor = StudyColors.TextSecondary,
                    ),
                )
            }
            if (uiState.activePresetId != null && uiState.activePresetName != null) {
                item(key = "scope_update_preset") {
                    FilterChip(
                        selected = scope == InlineEditScope.UPDATE_ACTIVE_PRESET,
                        onClick = { scope = InlineEditScope.UPDATE_ACTIVE_PRESET; errorMessage = null },
                        label = {
                            Text(
                                text = "Update ${uiState.activePresetName}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 160.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.SurfaceElevated,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
            }
            item(key = "scope_new_preset") {
                FilterChip(
                    selected = scope == InlineEditScope.SAVE_AS_NEW_PRESET,
                    onClick = { scope = InlineEditScope.SAVE_AS_NEW_PRESET; errorMessage = null },
                    label = { Text("New Preset") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudyColors.FocusAccentDim,
                        selectedLabelColor = StudyColors.TextPrimary,
                        containerColor = StudyColors.SurfaceElevated,
                        labelColor = StudyColors.TextSecondary,
                    ),
                )
            }
        }

        val scopeExplanation = when (scope) {
            InlineEditScope.ONE_SESSION_ONLY -> "Applies to this Pomodoro focus and its immediate break, then reverts to your saved timing."
            InlineEditScope.SAVE_TO_DEFAULT -> "Updates your app-wide Default Pomodoro timing."
            InlineEditScope.UPDATE_ACTIVE_PRESET -> "Overwrites saved preset \"${uiState.activePresetName ?: ""}\"."
            InlineEditScope.SAVE_AS_NEW_PRESET -> "Saves a new named preset and selects it."
        }
        Text(text = scopeExplanation, style = MaterialTheme.typography.bodyMedium, color = StudyColors.TextMuted)

        if (scope == InlineEditScope.SAVE_AS_NEW_PRESET) {
            OutlinedTextField(
                value = newPresetName,
                onValueChange = { newPresetName = it; errorMessage = null },
                label = { Text("Preset name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        errorMessage?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodyMedium, color = StudyColors.DangerAccent)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    onSave(scope, newPresetName, focusText, shortText, longText, intervalText) { err ->
                        errorMessage = err
                    }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudyColors.FocusAccent,
                    contentColor = StudyColors.OnFocusAccent,
                ),
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun InlineCountdownEditorSheet(
    uiState: FocusUiState,
    onSave: (
        scope: InlineEditScope,
        minutesText: String,
        onError: (String) -> Unit,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var minutesText by rememberSaveable { mutableStateOf(uiState.customCountdownMinutes.toString()) }
    var scope by rememberSaveable { mutableStateOf(InlineEditScope.ONE_SESSION_ONLY) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val quickMinutes = remember { listOf(1, 15, 25, 30, 45, 60, 90) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Countdown Duration",
            style = MaterialTheme.typography.headlineSmall,
            color = StudyColors.TextPrimary,
        )

        if (uiState.display.status != TimerStatus.IDLE) {
            Text(
                text = "Your active countdown keeps its current duration; edits apply to the next countdown.",
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextMuted,
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickMinutes, key = { it }) { mins ->
                FilterChip(
                    selected = minutesText == mins.toString(),
                    onClick = { minutesText = mins.toString(); errorMessage = null },
                    label = { Text("${mins}m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudyColors.FocusAccentDim,
                        selectedLabelColor = StudyColors.TextPrimary,
                        containerColor = StudyColors.SurfaceElevated,
                        labelColor = StudyColors.TextSecondary,
                    ),
                )
            }
        }

        OutlinedTextField(
            value = minutesText,
            onValueChange = { minutesText = it.filter(Char::isDigit); errorMessage = null },
            label = { Text("Minutes (1–240)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = "Apply changes to",
            style = MaterialTheme.typography.labelLarge,
            color = StudyColors.TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = scope == InlineEditScope.ONE_SESSION_ONLY,
                onClick = { scope = InlineEditScope.ONE_SESSION_ONLY },
                label = { Text("This session only") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StudyColors.FocusAccentDim,
                    selectedLabelColor = StudyColors.TextPrimary,
                    containerColor = StudyColors.SurfaceElevated,
                    labelColor = StudyColors.TextSecondary,
                ),
            )
            FilterChip(
                selected = scope == InlineEditScope.SAVE_TO_DEFAULT,
                onClick = { scope = InlineEditScope.SAVE_TO_DEFAULT },
                label = { Text("Save as Default") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StudyColors.FocusAccentDim,
                    selectedLabelColor = StudyColors.TextPrimary,
                    containerColor = StudyColors.SurfaceElevated,
                    labelColor = StudyColors.TextSecondary,
                ),
            )
        }

        Text(
            text = if (scope == InlineEditScope.ONE_SESSION_ONLY) {
                "Applies to this countdown only, then reverts to your saved default."
            } else {
                "Updates your app-wide default countdown duration."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = StudyColors.TextMuted,
        )

        errorMessage?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodyMedium, color = StudyColors.DangerAccent)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    onSave(scope, minutesText) { err -> errorMessage = err }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudyColors.FocusAccent,
                    contentColor = StudyColors.OnFocusAccent,
                ),
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OpenBreakPickerSheet(
    defaultBreakMinutes: Int,
    onStartBreak: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var minutesText by rememberSaveable { mutableStateOf(defaultBreakMinutes.coerceIn(1, 60).toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val options = remember { listOf(1, 5, 10, 15, 20) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Take a Timed Break",
            style = MaterialTheme.typography.headlineSmall,
            color = StudyColors.TextPrimary,
        )
        Text(
            text = "Pauses your open-ended Focus time while the break counts down. Break minutes are never added to your saved study duration.",
            style = MaterialTheme.typography.bodyMedium,
            color = StudyColors.TextSecondary,
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options, key = { it }) { mins ->
                FilterChip(
                    selected = minutesText == mins.toString(),
                    onClick = { minutesText = mins.toString(); errorText = null },
                    label = { Text("${mins}m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudyColors.BreakAccentDim,
                        selectedLabelColor = StudyColors.TextPrimary,
                        containerColor = StudyColors.SurfaceElevated,
                        labelColor = StudyColors.TextSecondary,
                    ),
                )
            }
        }

        OutlinedTextField(
            value = minutesText,
            onValueChange = { minutesText = it.filter(Char::isDigit); errorText = null },
            label = { Text("Break minutes (1–60)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )

        errorText?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodyMedium, color = StudyColors.DangerAccent)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val mins = minutesText.toIntOrNull()
                    if (mins == null || mins !in 1..60) {
                        errorText = "Enter a break between 1 and 60 minutes."
                    } else {
                        onStartBreak(mins)
                    }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudyColors.BreakAccent,
                    contentColor = StudyColors.OnBreakAccent,
                ),
            ) {
                Text("Start Break", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun InfoBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    container: Color,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(actionLabel, color = tint, fontWeight = FontWeight.SemiBold)
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = StudyColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftInboxBellButton(
    draftCount: Int,
    onClick: () -> Unit,
) {
    val hasDrafts = draftCount > 0
    val label = if (hasDrafts) "Drafts ($draftCount)" else "Drafts"
    val a11yDescription = if (hasDrafts) {
        "Drafts inbox, $draftCount unsaved"
    } else {
        "Drafts inbox, none unsaved"
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (hasDrafts) StudyColors.FocusAccentDim else StudyColors.Surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasDrafts) StudyColors.FocusAccent.copy(alpha = 0.65f) else StudyColors.BorderSubtle,
        ),
        modifier = Modifier.semantics {
            contentDescription = a11yDescription
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (hasDrafts) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                contentDescription = null,
                tint = if (hasDrafts) StudyColors.FocusAccent else StudyColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (hasDrafts) StudyColors.TextPrimary else StudyColors.TextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DraftInboxSheetContent(
    drafts: List<CompletionDraft>,
    onOpenDraft: (completionId: String) -> Unit,
    onDiscardDraft: (completionId: String) -> Unit,
    onClose: () -> Unit,
) {
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)
    }
    val zoneId = remember { ZoneId.systemDefault() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Unsaved Drafts (${drafts.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = StudyColors.TextPrimary,
            )
            TextButton(onClick = onClose) {
                Text("Close", color = StudyColors.TextSecondary)
            }
        }

        if (drafts.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudyColors.SurfaceElevated,
                border = BorderStroke(1.dp, StudyColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No unsaved session drafts right now. Completed or finished study sessions wait here until you save or discard them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextSecondary,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Text(
                text = "Open a draft to add optional details and save it to Statistics, or discard it.",
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextSecondary,
            )

            drafts.forEach { draft ->
                val modeLabel = when (draft.mode) {
                    TimerMode.STOPWATCH -> "Focus"
                    TimerMode.POMODORO -> "Pomodoro"
                    TimerMode.CUSTOM_COUNTDOWN -> "Countdown"
                }
                val statusLabel = when (draft.completionStatus) {
                    CompletionStatus.COMPLETED -> "Completed"
                    CompletionStatus.FINISHED_EARLY -> "Finished early"
                }
                val endedLabel = Instant.ofEpochMilli(draft.endedAtWallMs)
                    .atZone(zoneId)
                    .format(dateFormatter)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudyColors.SurfaceElevated,
                    border = BorderStroke(1.dp, StudyColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${formatDuration(draft.actualDurationMs, countUp = true)} · $modeLabel",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StudyColors.TextPrimary,
                                )
                                Text(
                                    text = "$statusLabel · $endedLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudyColors.TextSecondary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onDiscardDraft(draft.completionId) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = StudyColors.DangerAccent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Discard", color = StudyColors.DangerAccent)
                            }
                            FilledTonalButton(
                                onClick = { onOpenDraft(draft.completionId) },
                                modifier = Modifier.weight(1.25f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Open & Save")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletionDraftSheetContent(
    draft: CompletionDraft,
    subjects: List<Subject>,
    lastSelectedSubjectId: String?,
    onCreateSubjectInline: (rawName: String, onResult: (SubjectMutationResult) -> Unit) -> Unit,
    onSave: (subjectId: String?, topic: String, notes: String) -> Unit,
    onDiscard: () -> Unit,
    onKeepDraft: () -> Unit,
) {
    val defaultSubjectId = remember(draft.completionId, subjects, lastSelectedSubjectId) {
        lastSelectedSubjectId?.takeIf { id -> subjects.any { it.id == id } }
    }
    var selectedSubjectId by rememberSaveable(draft.completionId) { mutableStateOf(defaultSubjectId) }
    var newlyCreatedSubject by remember(draft.completionId) { mutableStateOf<Subject?>(null) }
    var showInlineSubjectField by rememberSaveable(draft.completionId) { mutableStateOf(false) }
    var newSubjectName by rememberSaveable(draft.completionId) { mutableStateOf("") }
    var newSubjectError by remember(draft.completionId) { mutableStateOf<String?>(null) }
    var isCreatingSubject by remember(draft.completionId) { mutableStateOf(false) }

    var topic by rememberSaveable(draft.completionId) { mutableStateOf("") }
    var notes by rememberSaveable(draft.completionId) { mutableStateOf("") }

    // Include any subject just created inline so it stays selectable immediately before Flow re-emits.
    val visibleSubjects = remember(subjects, newlyCreatedSubject) {
        val created = newlyCreatedSubject
        if (created != null && subjects.none { it.id == created.id }) {
            listOf(created) + subjects
        } else {
            subjects
        }
    }
    val effectiveSubjectId = selectedSubjectId?.takeIf { id -> visibleSubjects.any { it.id == id } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = when (draft.completionStatus) {
                    CompletionStatus.COMPLETED -> "Save Session"
                    CompletionStatus.FINISHED_EARLY -> "Save Early Session"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = StudyColors.TextPrimary,
            )
            TextButton(onClick = onKeepDraft) {
                Text("Keep Draft", color = StudyColors.TextSecondary)
            }
        }

        Text(
            text = "Recorded ${formatDuration(draft.actualDurationMs, countUp = true)} (${
                when (draft.mode) {
                    TimerMode.POMODORO -> "Pomodoro"
                    TimerMode.CUSTOM_COUNTDOWN -> "Countdown"
                    TimerMode.STOPWATCH -> "Focus"
                }
            }). Subject, topic, and notes are all optional.",
            style = MaterialTheme.typography.bodyMedium,
            color = StudyColors.TextSecondary,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Subject (optional)",
                style = MaterialTheme.typography.labelLarge,
                color = StudyColors.TextSecondary,
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "draft_subject_none") {
                    FilterChip(
                        selected = effectiveSubjectId == null,
                        onClick = { selectedSubjectId = null },
                        label = { Text("None", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.SurfaceElevated,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
                items(visibleSubjects, key = { it.id }) { subject ->
                    FilterChip(
                        selected = effectiveSubjectId == subject.id,
                        onClick = { selectedSubjectId = subject.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(subject.colorHex))
                            )
                        },
                        label = {
                            Text(
                                text = subject.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 180.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.SurfaceElevated,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
                item(key = "draft_subject_new") {
                    FilterChip(
                        selected = showInlineSubjectField,
                        onClick = {
                            showInlineSubjectField = !showInlineSubjectField
                            newSubjectError = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("New subject", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.SurfaceElevated,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
            }

            if (showInlineSubjectField) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newSubjectName,
                        onValueChange = {
                            newSubjectName = it
                            newSubjectError = null
                        },
                        label = { Text("New subject name") },
                        singleLine = true,
                        isError = newSubjectError != null,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(
                        enabled = !isCreatingSubject,
                        onClick = {
                            if (isCreatingSubject) return@FilledTonalButton
                            isCreatingSubject = true
                            onCreateSubjectInline(newSubjectName) { result ->
                                isCreatingSubject = false
                                when (result) {
                                    is SubjectMutationResult.Success -> {
                                        newlyCreatedSubject = result.subject
                                        selectedSubjectId = result.subject.id
                                        newSubjectName = ""
                                        newSubjectError = null
                                        showInlineSubjectField = false
                                    }

                                    is SubjectMutationResult.Error -> {
                                        newSubjectError = result.message
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Add")
                    }
                }
                newSubjectError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.DangerAccent,
                    )
                }
            }
        }

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Topic (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDiscard,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Discard", color = StudyColors.DangerAccent)
            }
            Button(
                onClick = { onSave(effectiveSubjectId, topic, notes) },
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudyColors.FocusAccent,
                    contentColor = StudyColors.OnFocusAccent,
                ),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Session", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatDuration(durationMs: Long, countUp: Boolean): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    val totalSeconds = if (countUp) {
        safeMs / 1_000L
    } else {
        (safeMs + 999L) / 1_000L
    }
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
