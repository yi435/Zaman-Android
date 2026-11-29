package com.studytimer.app.ui.focus

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.text.style.TextOverflow
import com.studytimer.app.domain.model.Subject
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studytimer.app.domain.model.CompletionDraft
import com.studytimer.app.domain.model.CompletionStatus
import com.studytimer.app.domain.model.RecoveryNotice
import com.studytimer.app.domain.model.TimerMode
import com.studytimer.app.domain.model.TimerPhase
import com.studytimer.app.domain.model.TimerStatus
import com.studytimer.app.ui.theme.StudyColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    uiState: FocusUiState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onFinishEarly: () -> Unit,
    onSkipPhase: () -> Unit,
    onStopCycle: () -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onSelectPreset: (String?) -> Unit,
    onAdjustCustomCountdown: (Int) -> Unit,
    onDismissRecoveryNotice: () -> Unit,
    onDismissExactAlarmBanner: () -> Unit,
    onSaveDraft: (completionId: String, subjectId: String?, topic: String, notes: String) -> Unit,
    onDiscardDraft: (completionId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val display = uiState.display
    val isBreakPhase = display.phase == TimerPhase.SHORT_BREAK || display.phase == TimerPhase.LONG_BREAK
    val accent = when (display.phase) {
        TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> StudyColors.BreakAccent
        else -> if (display.status == TimerStatus.PAUSED) StudyColors.WarningAccent else StudyColors.FocusAccent
    }
    val onAccent = when (display.phase) {
        TimerPhase.SHORT_BREAK, TimerPhase.LONG_BREAK -> StudyColors.OnBreakAccent
        else -> if (display.status == TimerStatus.PAUSED) StudyColors.OnWarningAccent else StudyColors.OnFocusAccent
    }

    var draftSheetDismissedForId by remember { mutableStateOf<String?>(null) }
    val activeDraft = uiState.pendingDrafts.firstOrNull()
    val showDraftSheet = activeDraft != null && draftSheetDismissedForId != activeDraft.completionId

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudyColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Mode switcher
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val modes = listOf(
                TimerMode.POMODORO to "Pomodoro",
                TimerMode.CUSTOM_COUNTDOWN to "Countdown",
                TimerMode.STOPWATCH to "Stopwatch",
            )
            modes.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = display.mode == mode,
                    onClick = { onSelectMode(mode) },
                    enabled = uiState.isModeSwitchAllowed || display.mode == mode,
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = StudyColors.SurfaceElevated,
                        activeContentColor = StudyColors.TextPrimary,
                        inactiveContainerColor = StudyColors.Surface,
                        inactiveContentColor = StudyColors.TextSecondary,
                        disabledActiveContainerColor = StudyColors.SurfaceElevated,
                        disabledActiveContentColor = StudyColors.TextPrimary,
                        disabledInactiveContainerColor = StudyColors.Surface,
                        disabledInactiveContentColor = StudyColors.TextMuted.copy(alpha = 0.55f),
                        activeBorderColor = StudyColors.BorderSubtle,
                        inactiveBorderColor = StudyColors.BorderSubtle,
                        disabledActiveBorderColor = StudyColors.BorderSubtle,
                        disabledInactiveBorderColor = StudyColors.BorderSubtle.copy(alpha = 0.6f),
                    ),
                ) {
                    Text(text = label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Quick preset selector (visible when saved presets exist; Default is always 1-tap available)
        if (uiState.presets.isNotEmpty() && display.mode != TimerMode.STOPWATCH) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "preset_default") {
                    val base = uiState.baseConfig
                    FilterChip(
                        selected = uiState.activePresetId == null,
                        onClick = { onSelectPreset(null) },
                        label = {
                            Text(
                                text = "Default (${base.focusMinutes}/${base.shortBreakMinutes}/${base.longBreakMinutes})",
                                maxLines = 1,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.Surface,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
                items(uiState.presets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = uiState.activePresetId == preset.id,
                        onClick = { onSelectPreset(preset.id) },
                        label = {
                            Text(
                                text = "${preset.name} (${preset.config.focusMinutes}/${preset.config.shortBreakMinutes})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 190.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                            containerColor = StudyColors.Surface,
                            labelColor = StudyColors.TextSecondary,
                        ),
                    )
                }
            }
        }

        if (uiState.pendingPolicyAppliesNextPhase) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Current timer keeps its original duration; updated settings apply on the next phase.",
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextMuted,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Clock-skew recovery banner
        if (display.recoveryNotice == RecoveryNotice.CLOCK_SKEW_PAUSED) {
            InfoBanner(
                icon = Icons.Rounded.WarningAmber,
                tint = StudyColors.WarningAccent,
                container = StudyColors.WarningAccentDim,
                text = "Device clock shifted after reboot. Timer paused safely to protect accuracy.",
                actionLabel = "Dismiss",
                onAction = onDismissRecoveryNotice,
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Non-blocking exact alarm affordance
        if (!uiState.exactAlarmGranted && !uiState.exactAlarmBannerDismissed) {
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
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Pending draft pill if user closed the sheet temporarily
        if (activeDraft != null && !showDraftSheet) {
            Surface(
                onClick = { draftSheetDismissedForId = null },
                shape = RoundedCornerShape(12.dp),
                color = StudyColors.SurfaceElevated,
                border = BorderStroke(1.dp, StudyColors.FocusAccent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${uiState.pendingDrafts.size} unsaved session draft(s) ready",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextPrimary,
                    )
                    Text(
                        text = "Review",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudyColors.FocusAccent,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Phase label + Pomodoro cycle dots
        PhaseHeader(
            phase = display.phase,
            status = display.status,
            mode = display.mode,
            completedInCycle = display.completedFocusCountInCycle,
            interval = display.longBreakInterval,
            accent = accent,
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Timer ring
        val ringTrackColor = StudyColors.SurfaceElevated
        Box(
            modifier = Modifier.size(268.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 10.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(inset, inset)

                drawArc(
                    color = ringTrackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                val sweep = (display.progress.coerceIn(0f, 1f)) * 360f
                if (sweep > 0.5f) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatDuration(display.displayMs, countUp = display.mode == TimerMode.STOPWATCH),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = StudyColors.TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when (display.status) {
                        TimerStatus.IDLE -> "Ready"
                        TimerStatus.RUNNING -> if (display.mode == TimerMode.STOPWATCH) "Counting up" else "In progress"
                        TimerStatus.PAUSED -> "Paused"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextSecondary,
                )
            }
        }

        // Custom countdown duration adjuster (IDLE only)
        if (display.mode == TimerMode.CUSTOM_COUNTDOWN && display.status == TimerStatus.IDLE) {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onAdjustCustomCountdown(-5) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) { Text("-5m") }
                IconButton(onClick = { onAdjustCustomCountdown(-1) }) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease 1 minute")
                }
                Text(
                    text = "${uiState.customCountdownMinutes} min",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )
                IconButton(onClick = { onAdjustCustomCountdown(1) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase 1 minute")
                }
                OutlinedButton(
                    onClick = { onAdjustCustomCountdown(5) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) { Text("+5m") }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Primary One-Tap CTA
        when (display.status) {
            TimerStatus.IDLE -> {
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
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
                            TimerPhase.STOPWATCH -> "Start Stopwatch"
                            TimerPhase.CUSTOM_COUNTDOWN -> "Start Countdown"
                            TimerPhase.FOCUS -> "Start Focus"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                // Secondary controls while IDLE (Skip Break / Stop Cycle)
                val showSkipBreak = display.mode == TimerMode.POMODORO &&
                    (display.phase == TimerPhase.SHORT_BREAK || display.phase == TimerPhase.LONG_BREAK)
                val showStopCycle = display.mode == TimerMode.POMODORO &&
                    (display.completedFocusCountInCycle > 0 || display.phase != TimerPhase.FOCUS)

                if (showSkipBreak || showStopCycle) {
                    Spacer(modifier = Modifier.height(12.dp))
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
                Button(
                    onClick = onPause,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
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

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isBreakPhase) {
                        FilledTonalButton(
                            onClick = onFinishEarly,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (display.mode == TimerMode.STOPWATCH) "Finish" else "Finish Early")
                        }
                    }
                    if (display.mode == TimerMode.POMODORO && isBreakPhase) {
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
            }

            TimerStatus.PAUSED -> {
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Resume", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isBreakPhase) {
                        FilledTonalButton(
                            onClick = onFinishEarly,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (display.mode == TimerMode.STOPWATCH) "Finish" else "Finish Early")
                        }
                    }
                    if (display.mode == TimerMode.POMODORO && isBreakPhase) {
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

                if (display.mode == TimerMode.POMODORO) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onStopCycle) {
                        Text("Stop & Reset Pomodoro Cycle", color = StudyColors.TextSecondary)
                    }
                }
            }
        }
    }

    if (activeDraft != null && draftSheetDismissedForId != activeDraft.completionId) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { draftSheetDismissedForId = activeDraft.completionId },
            sheetState = sheetState,
            containerColor = StudyColors.Surface,
            contentColor = StudyColors.TextPrimary,
        ) {
            CompletionDraftSheetContent(
                draft = activeDraft,
                subjects = uiState.subjects,
                lastSelectedSubjectId = uiState.lastSelectedSubjectId,
                onSave = { subjectId, topic, notes ->
                    draftSheetDismissedForId = null
                    onSaveDraft(activeDraft.completionId, subjectId, topic, notes)
                },
                onDiscard = {
                    draftSheetDismissedForId = null
                    onDiscardDraft(activeDraft.completionId)
                },
            )
        }
    }
}

@Composable
private fun PhaseHeader(
    phase: TimerPhase,
    status: TimerStatus,
    mode: TimerMode,
    completedInCycle: Int,
    interval: Int,
    accent: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        ) {
            Text(
                text = when (phase) {
                    TimerPhase.FOCUS -> "POMODORO FOCUS"
                    TimerPhase.SHORT_BREAK -> "SHORT BREAK"
                    TimerPhase.LONG_BREAK -> "LONG BREAK"
                    TimerPhase.CUSTOM_COUNTDOWN -> "CUSTOM COUNTDOWN"
                    TimerPhase.STOPWATCH -> "STOPWATCH"
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    letterSpacing = 1.sp,
                    fontSize = 12.sp,
                ),
                color = accent,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        if (mode == TimerMode.POMODORO) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val filledCount = (completedInCycle % interval).let { rem ->
                    if (rem == 0 && completedInCycle > 0 && phase == TimerPhase.LONG_BREAK) interval else rem
                }
                repeat(interval) { index ->
                    val isFilled = index < filledCount
                    val isCurrent = index == filledCount && phase == TimerPhase.FOCUS && status != TimerStatus.IDLE
                    Box(
                        modifier = Modifier
                            .size(if (isCurrent) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isFilled -> StudyColors.FocusAccent
                                    isCurrent -> StudyColors.TextPrimary
                                    else -> StudyColors.SurfaceMuted
                                }
                            )
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$completedInCycle completed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextMuted,
                )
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
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAction) {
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
private fun CompletionDraftSheetContent(
    draft: CompletionDraft,
    subjects: List<Subject>,
    lastSelectedSubjectId: String?,
    onSave: (subjectId: String?, topic: String, notes: String) -> Unit,
    onDiscard: () -> Unit,
) {
    val validRecentId = remember(subjects, lastSelectedSubjectId) {
        lastSelectedSubjectId?.takeIf { id -> subjects.any { it.id == id } }
    }
    var selectedSubjectId by rememberSaveable(draft.completionId) {
        mutableStateOf(validRecentId)
    }
    // Keep selection valid if a subject was removed while sheet is open.
    val effectiveSubjectId = selectedSubjectId?.takeIf { id -> subjects.any { it.id == id } }
    val orderedSubjects = remember(subjects, validRecentId) {
        if (validRecentId == null) {
            subjects
        } else {
            val recent = subjects.firstOrNull { it.id == validRecentId }
            val rest = subjects.filterNot { it.id == validRecentId }
            if (recent != null) listOf(recent) + rest else subjects
        }
    }

    var topic by rememberSaveable(draft.completionId) { mutableStateOf("") }
    var notes by rememberSaveable(draft.completionId) { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        val statusLabel = when (draft.completionStatus) {
            CompletionStatus.COMPLETED -> "Session completed"
            CompletionStatus.FINISHED_EARLY -> "Finished early"
        }
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.headlineSmall,
            color = StudyColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${draft.mode.name.replace('_', ' ')} • ${formatDuration(draft.actualDurationMs, countUp = true)}",
            style = MaterialTheme.typography.bodyMedium,
            color = StudyColors.FocusAccent,
        )

        if (orderedSubjects.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Subject (optional)",
                style = MaterialTheme.typography.labelLarge,
                color = StudyColors.TextSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item(key = "none") {
                    FilterChip(
                        selected = effectiveSubjectId == null,
                        onClick = { selectedSubjectId = null },
                        label = { Text("None", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                        ),
                    )
                }
                items(orderedSubjects, key = { it.id }) { subject ->
                    val isSelected = effectiveSubjectId == subject.id
                    val isRecent = validRecentId == subject.id
                    FilterChip(
                        selected = isSelected,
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
                                text = if (isRecent) "${subject.name} (Recent)" else subject.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 190.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudyColors.FocusAccentDim,
                            selectedLabelColor = StudyColors.TextPrimary,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Topic (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onDiscard,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Discard", color = StudyColors.TextSecondary)
            }
            Button(
                onClick = { onSave(effectiveSubjectId, topic, notes) },
                modifier = Modifier
                    .weight(1.4f)
                    .height(50.dp),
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

fun formatDuration(durationMs: Long, countUp: Boolean = false): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    val totalSeconds = if (countUp) safeMs / 1000L else (safeMs + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
