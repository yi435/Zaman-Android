package com.studytimer.app.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.studytimer.app.data.os.AlertSoundPreviewPlayer
import com.studytimer.app.domain.model.AccentPalette
import com.studytimer.app.domain.model.CompletionSound
import com.studytimer.app.domain.model.ThemeMode
import com.studytimer.app.ui.theme.StudyColors
import com.studytimer.app.ui.theme.accentPreviewColor

private enum class NotificationAvailability {
    ENABLED,
    DENIED_API33_PLUS,
    DISABLED_IN_SYSTEM_SETTINGS,
}

private fun evaluateNotificationAvailability(context: Context): NotificationAvailability {
    val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val runtimeGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        when {
            runtimeGranted && systemEnabled -> NotificationAvailability.ENABLED
            !runtimeGranted -> NotificationAvailability.DENIED_API33_PLUS
            else -> NotificationAvailability.DISABLED_IN_SYSTEM_SETTINGS
        }
    } else {
        if (systemEnabled) {
            NotificationAvailability.ENABLED
        } else {
            NotificationAvailability.DISABLED_IN_SYSTEM_SETTINGS
        }
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(intent) }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        runCatching { context.startActivity(intent) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onRefreshExactAlarm: () -> Unit,
    onUpdateGlobalAutoTransitions: (autoStartBreak: Boolean, autoStartNextFocus: Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentPalette: (AccentPalette) -> Unit,
    onSetCompletionSound: (CompletionSound) -> Unit,
    onSetCompletionVibration: (Boolean) -> Unit,
    onImportCustomSound: (Context, Uri, (String) -> Unit) -> Unit,
    onRemoveCustomSound: (Context) -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenDataPrivacy: () -> Unit,
) {
    val context = LocalContext.current
    val previewPlayer = remember(context) { AlertSoundPreviewPlayer(context) }
    var previewError by remember { mutableStateOf<String?>(null) }
    DisposableEffect(previewPlayer) {
        onDispose { previewPlayer.stop() }
    }

    var notificationAvailability by remember { mutableStateOf(evaluateNotificationAvailability(context)) }
    var requestedNotificationInSession by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        notificationAvailability = evaluateNotificationAvailability(context)
    }

    val soundPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            previewError = null
            onImportCustomSound(context, uri) { fileName ->
                previewPlayer.playPreview(
                    sound = CompletionSound.CUSTOM,
                    customSoundFileName = fileName,
                    onError = { err -> previewError = err },
                )
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationAvailability = evaluateNotificationAvailability(context)
        onRefreshExactAlarm()
    }

    val prefs = uiState.preferences
    val appearance = uiState.appearance
    val alerts = uiState.alertSettings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudyColors.Canvas)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, color = StudyColors.TextPrimary)

        // 1. Global Auto-Start Transitions card (near top, applies across all presets & modes)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Timer Transitions",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )
                SettingsToggleRow(
                    title = "Auto-start breaks",
                    subtitle = "Starts breaks after Pomodoro focus or Countdown completes.",
                    checked = prefs.effectiveAutoStartBreak,
                    onCheckedChange = { checked ->
                        onUpdateGlobalAutoTransitions(checked, prefs.effectiveAutoStartNextFocus)
                    },
                )
                HorizontalDivider(color = StudyColors.BorderSubtle)
                SettingsToggleRow(
                    title = "Auto-start next focus",
                    subtitle = "Resumes Focus after timed breaks, starts next Pomodoro focus, or continues into Focus after a Countdown break.",
                    checked = prefs.effectiveAutoStartNextFocus,
                    onCheckedChange = { checked ->
                        onUpdateGlobalAutoTransitions(prefs.effectiveAutoStartBreak, checked)
                    },
                )
                Text(
                    text = "Applies globally across all presets. Explicit Finish always stops.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextMuted,
                )
            }
        }

        // 2. Permissions & Reliability card (Notifications & Exact Alarms near top)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Notifications & Alarms",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Completion notifications",
                            style = MaterialTheme.typography.bodyLarge,
                            color = StudyColors.TextPrimary,
                        )
                        Text(
                            text = when (notificationAvailability) {
                                NotificationAvailability.ENABLED -> "Enabled"
                                NotificationAvailability.DENIED_API33_PLUS -> "Off — tap Enable for completion alerts"
                                NotificationAvailability.DISABLED_IN_SYSTEM_SETTINGS -> "Disabled in Android notification settings"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (notificationAvailability == NotificationAvailability.ENABLED) {
                                StudyColors.BreakAccent
                            } else {
                                StudyColors.WarningAccent
                            },
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    when (notificationAvailability) {
                        NotificationAvailability.ENABLED -> {
                            OutlinedButton(
                                onClick = { openAppNotificationSettings(context) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("System")
                            }
                        }
                        NotificationAvailability.DENIED_API33_PLUS -> {
                            FilledTonalButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val activity = context.findActivity()
                                        val shouldShowRationale = activity != null &&
                                            ActivityCompat.shouldShowRequestPermissionRationale(
                                                activity,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            )
                                        if (requestedNotificationInSession && !shouldShowRationale) {
                                            openAppNotificationSettings(context)
                                        } else {
                                            requestedNotificationInSession = true
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        openAppNotificationSettings(context)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Enable")
                            }
                        }
                        NotificationAvailability.DISABLED_IN_SYSTEM_SETTINGS -> {
                            OutlinedButton(
                                onClick = { openAppNotificationSettings(context) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Settings")
                            }
                        }
                    }
                }

                HorizontalDivider(color = StudyColors.BorderSubtle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Exact alarms",
                            style = MaterialTheme.typography.bodyLarge,
                            color = StudyColors.TextPrimary,
                        )
                        Text(
                            text = if (uiState.exactAlarmGranted) {
                                "Allowed — background completions fire on time"
                            } else {
                                "Inexact — Android may delay background alerts"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (uiState.exactAlarmGranted) {
                                StudyColors.BreakAccent
                            } else {
                                StudyColors.WarningAccent
                            },
                        )
                    }
                    if (!uiState.exactAlarmGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(modifier = Modifier.width(10.dp))
                        FilledTonalButton(
                            onClick = { openExactAlarmSettings(context) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        // 3. Completion Alerts (Built-in previews, local sound import, and vibration)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Alert Sound & Vibration",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudyColors.TextPrimary,
                    )
                    OutlinedButton(
                        onClick = {
                            previewError = null
                            previewPlayer.playPreview(
                                sound = alerts.completionSound,
                                customSoundFileName = alerts.customSoundFileName,
                                onError = { err -> previewError = err },
                            )
                        },
                        enabled = alerts.completionSound != CompletionSound.SILENT,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview")
                    }
                }

                val soundChoices = remember(alerts.hasCustomSound) {
                    buildList {
                        add(CompletionSound.SYSTEM_DEFAULT)
                        add(CompletionSound.GENTLE_CHIME)
                        add(CompletionSound.SOFT_BELL)
                        if (alerts.hasCustomSound) add(CompletionSound.CUSTOM)
                        add(CompletionSound.SILENT)
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(soundChoices, key = { it.name }) { sound ->
                        val chipLabel = if (sound == CompletionSound.CUSTOM) {
                            alerts.customSoundDisplayName?.take(20) ?: "Custom"
                        } else {
                            sound.label
                        }
                        FilterChip(
                            selected = alerts.completionSound == sound,
                            onClick = {
                                previewError = null
                                onSetCompletionSound(sound)
                                if (sound != CompletionSound.SILENT) {
                                    previewPlayer.playPreview(
                                        sound = sound,
                                        customSoundFileName = alerts.customSoundFileName,
                                        onError = { err -> previewError = err },
                                    )
                                } else {
                                    previewPlayer.stop()
                                }
                            },
                            label = { Text(chipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudyColors.FocusAccentDim,
                                selectedLabelColor = StudyColors.TextPrimary,
                                containerColor = StudyColors.SurfaceElevated,
                                labelColor = StudyColors.TextSecondary,
                            ),
                        )
                    }
                }

                // Local sound import row (uses Android picker OpenDocument; no broad storage permissions)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            soundPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        enabled = !uiState.isImportingSound,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (uiState.isImportingSound) "Importing…"
                            else if (alerts.hasCustomSound) "Change Local Sound"
                            else "Import Local Sound"
                        )
                    }
                    if (alerts.hasCustomSound) {
                        TextButton(
                            onClick = {
                                previewPlayer.stop()
                                previewError = null
                                onRemoveCustomSound(context)
                            },
                            enabled = !uiState.isImportingSound,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = StudyColors.DangerAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove", color = StudyColors.DangerAccent)
                        }
                    }
                }

                if (alerts.hasCustomSound && !alerts.customSoundDisplayName.isNullOrBlank()) {
                    Text(
                        text = "Imported: ${alerts.customSoundDisplayName} (stored privately in Zaman)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextSecondary,
                    )
                }

                previewError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.DangerAccent,
                    )
                }

                when (val status = uiState.soundImportStatus) {
                    DataOperationStatus.Idle -> Unit
                    is DataOperationStatus.Success -> Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.BreakAccent,
                    )
                    is DataOperationStatus.Info -> Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextSecondary,
                    )
                    is DataOperationStatus.Error -> Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.DangerAccent,
                    )
                }

                HorizontalDivider(color = StudyColors.BorderSubtle)

                SettingsToggleRow(
                    title = "Vibrate on completion",
                    subtitle = "Uses dedicated Android notification channels so system overrides stay intact.",
                    checked = alerts.vibrationEnabled,
                    onCheckedChange = onSetCompletionVibration,
                )
            }
        }

        // 4. Appearance card (compact Theme & Accent; clock font/background/awake live in Full Screen)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = appearance.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ThemeMode.entries.size,
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = StudyColors.FocusAccentDim,
                                activeContentColor = StudyColors.TextPrimary,
                                inactiveContainerColor = StudyColors.SurfaceElevated,
                                inactiveContentColor = StudyColors.TextSecondary,
                                activeBorderColor = StudyColors.FocusAccent,
                                inactiveBorderColor = StudyColors.BorderSubtle,
                            ),
                        ) {
                            Text(mode.label, maxLines = 1)
                        }
                    }
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(AccentPalette.entries, key = { it.name }) { palette ->
                        val swatch = accentPreviewColor(palette, isDark = StudyColors.IsDark)
                        FilterChip(
                            selected = appearance.accentPalette == palette,
                            onClick = { onSetAccentPalette(palette) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                            },
                            label = { Text(palette.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudyColors.FocusAccentDim,
                                selectedLabelColor = StudyColors.TextPrimary,
                                containerColor = StudyColors.SurfaceElevated,
                                labelColor = StudyColors.TextSecondary,
                            ),
                        )
                    }
                }
                Text(
                    text = "Timer durations & presets live on Focus. Clock font, background, and Keep screen on live in Full Screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextMuted,
                )
            }
        }

        // 5. Direct Subjects shortcut + Quiet Data & privacy drill-in
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                SettingsDrillInRow(
                    icon = Icons.Rounded.Bookmark,
                    title = "Subjects",
                    subtitle = "Create, rename, or remove study subjects",
                    onClick = onOpenSubjects,
                )
                HorizontalDivider(
                    color = StudyColors.BorderSubtle,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsDrillInRow(
                    icon = Icons.Rounded.Shield,
                    title = "Data & privacy",
                    subtitle = "Offline storage, JSON export, and erase study data",
                    onClick = onOpenDataPrivacy,
                )
            }
        }
    }
}

@Composable
fun DataPrivacyScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onSuggestedExportFileName: () -> String,
    onExportToUri: (android.content.ContentResolver, Uri) -> Unit,
    onExportCancelled: () -> Unit,
    onEraseAllStudyData: () -> Unit,
) {
    val context = LocalContext.current
    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            onExportToUri(context.contentResolver, uri)
        } else {
            onExportCancelled()
        }
    }
    var showEraseAllDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudyColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = StudyColors.TextPrimary,
                )
            }
            Text(
                text = "Data & privacy",
                style = MaterialTheme.typography.headlineSmall,
                color = StudyColors.TextPrimary,
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Local-only storage",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )
                Text(
                    text = "All sessions, subjects, goals, and custom media stay on this device with no internet permission and Android Auto Backup disabled. Export writes a UTF-8 JSON archive (schema v1: subjects and saved sessions) only to the location you choose.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = { exportDocumentLauncher.launch(onSuggestedExportFileName()) },
                        enabled = !uiState.isDataOperationRunning,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (uiState.isDataOperationRunning) "Working…" else "Export JSON")
                    }
                    OutlinedButton(
                        onClick = { showEraseAllDialog = true },
                        enabled = !uiState.isDataOperationRunning,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudyColors.DangerAccent.copy(alpha = 0.65f)),
                    ) {
                        Text("Erase Study Data", color = StudyColors.DangerAccent)
                    }
                }

                when (val status = uiState.dataOperationStatus) {
                    DataOperationStatus.Idle -> Unit
                    is DataOperationStatus.Success -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudyColors.BreakAccentDim,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = status.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudyColors.TextPrimary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    is DataOperationStatus.Info -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudyColors.SurfaceElevated,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = status.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudyColors.TextSecondary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    is DataOperationStatus.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudyColors.DangerAccent.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = status.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudyColors.DangerAccent,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEraseAllDialog) {
        AlertDialog(
            onDismissRequest = { if (!uiState.isDataOperationRunning) showEraseAllDialog = false },
            containerColor = StudyColors.Surface,
            titleContentColor = StudyColors.TextPrimary,
            textContentColor = StudyColors.TextSecondary,
            title = { Text("Erase all local study data?") },
            text = {
                Text(
                    "This permanently deletes all saved study sessions, subjects, 7-day study goals, pending completion drafts, your recent subject selection, any temporary one-session override, and resets the active timer (cancelling any scheduled alarm).\n\nTheme, accent, alert sound, base timer defaults, and saved presets are preserved. Consider exporting JSON first."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEraseAllDialog = false
                        onEraseAllStudyData()
                    },
                    enabled = !uiState.isDataOperationRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudyColors.DangerAccent,
                        contentColor = StudyColors.OnDangerAccent,
                    ),
                ) {
                    Text("Erase Data", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEraseAllDialog = false },
                    enabled = !uiState.isDataOperationRunning,
                ) {
                    Text("Cancel", color = StudyColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun SettingsDrillInRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = StudyColors.Surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = StudyColors.FocusAccent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = StudyColors.TextPrimary,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextSecondary,
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = StudyColors.TextMuted,
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = StudyColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = StudyColors.TextSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
