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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.studytimer.app.domain.model.AccentPalette
import com.studytimer.app.domain.model.CompletionSound
import com.studytimer.app.domain.model.ThemeMode
import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.model.TimerPreset
import com.studytimer.app.domain.validation.TimerConfigValidationResult
import com.studytimer.app.domain.validation.TimerPresetValidationResult
import com.studytimer.app.domain.validation.TimerPresetValidator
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
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentPalette: (AccentPalette) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetCompletionSound: (CompletionSound) -> Unit,
    onSetCompletionVibration: (Boolean) -> Unit,
    onSuggestedExportFileName: () -> String,
    onExportToUri: (android.content.ContentResolver, Uri) -> Unit,
    onExportCancelled: () -> Unit,
    onEraseAllStudyData: () -> Unit,
    onSaveBaseConfig: (
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
        onResult: (TimerConfigValidationResult) -> Unit,
    ) -> Unit,
    onUpdateBaseAutoTransitions: (autoStartBreak: Boolean, autoStartNextFocus: Boolean) -> Unit,
    onResetBaseToClassic: (onDone: (TimerConfig) -> Unit) -> Unit,
    onSelectPreset: (String?) -> Unit,
    onCreatePreset: (
        rawName: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
        onResult: (TimerPresetValidationResult) -> Unit,
    ) -> Unit,
    onUpdatePreset: (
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
    ) -> Unit,
    onDeletePreset: (String) -> Unit,
) {
    val context = LocalContext.current
    var notificationAvailability by remember { mutableStateOf(evaluateNotificationAvailability(context)) }
    var requestedNotificationInSession by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        notificationAvailability = evaluateNotificationAvailability(context)
    }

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

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationAvailability = evaluateNotificationAvailability(context)
        onRefreshExactAlarm()
    }

    val prefs = uiState.preferences
    val appearance = uiState.appearance
    val base = prefs.baseConfig

    var focusText by rememberSaveable { mutableStateOf(base.focusMinutes.toString()) }
    var shortBreakText by rememberSaveable { mutableStateOf(base.shortBreakMinutes.toString()) }
    var longBreakText by rememberSaveable { mutableStateOf(base.longBreakMinutes.toString()) }
    var intervalText by rememberSaveable { mutableStateOf(base.longBreakInterval.toString()) }
    var countdownText by rememberSaveable { mutableStateOf(base.customCountdownMinutes.toString()) }
    var baseErrors by remember { mutableStateOf<TimerConfigValidationResult.Invalid?>(null) }
    var baseSavedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(base) {
        focusText = base.focusMinutes.toString()
        shortBreakText = base.shortBreakMinutes.toString()
        longBreakText = base.longBreakMinutes.toString()
        intervalText = base.longBreakInterval.toString()
        countdownText = base.customCountdownMinutes.toString()
        baseErrors = null
    }

    var showCreatePreset by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<TimerPreset?>(null) }
    var deletingPreset by remember { mutableStateOf<TimerPreset?>(null) }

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

        // 1. Appearance & Screen card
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
                    text = "Appearance & Screen",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )

                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.labelLarge,
                    color = StudyColors.TextSecondary,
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

                Text(
                    text = "Accent",
                    style = MaterialTheme.typography.labelLarge,
                    color = StudyColors.TextSecondary,
                )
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

                HorizontalDivider(color = StudyColors.BorderSubtle)

                ToggleSettingRow(
                    title = "Keep screen on while running",
                    subtitle = "Only while a timer is running in the foreground",
                    checked = appearance.keepScreenOnWhileRunning,
                    onCheckedChange = onSetKeepScreenOn,
                )
            }
        }

        // 2. Timer Presets card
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
                        text = "Timer Presets",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudyColors.TextPrimary,
                    )
                    FilledTonalButton(
                        onClick = { showCreatePreset = true },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Preset")
                    }
                }

                PresetListRow(
                    name = "Default (Base)",
                    summary = buildConfigSummary(base),
                    isActive = prefs.activePresetId == null,
                    canEditOrDelete = false,
                    onSelect = { onSelectPreset(null) },
                    onEdit = {},
                    onDelete = {},
                )

                prefs.presets.forEach { preset ->
                    HorizontalDivider(color = StudyColors.BorderSubtle)
                    PresetListRow(
                        name = preset.name,
                        summary = buildConfigSummary(preset.config),
                        isActive = prefs.activePresetId == preset.id,
                        canEditOrDelete = true,
                        onSelect = { onSelectPreset(preset.id) },
                        onEdit = { editingPreset = preset },
                        onDelete = { deletingPreset = preset },
                    )
                }
            }
        }

        // 3. Base Timer Settings card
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
                    text = "Default (Base) Timer Settings",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )
                val activePreset = prefs.activePreset
                if (activePreset != null) {
                    Text(
                        text = "Preset \"${activePreset.name}\" is active; base settings remain preserved.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextSecondary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompactIntField(
                        label = "Focus (m)",
                        value = focusText,
                        onValueChange = {
                            focusText = it
                            baseErrors = baseErrors?.copy(focusError = null)
                            baseSavedNotice = false
                        },
                        error = baseErrors?.focusError,
                        modifier = Modifier.weight(1f),
                    )
                    CompactIntField(
                        label = "Short (m)",
                        value = shortBreakText,
                        onValueChange = {
                            shortBreakText = it
                            baseErrors = baseErrors?.copy(shortBreakError = null)
                            baseSavedNotice = false
                        },
                        error = baseErrors?.shortBreakError,
                        modifier = Modifier.weight(1f),
                    )
                    CompactIntField(
                        label = "Long (m)",
                        value = longBreakText,
                        onValueChange = {
                            longBreakText = it
                            baseErrors = baseErrors?.copy(longBreakError = null)
                            baseSavedNotice = false
                        },
                        error = baseErrors?.longBreakError,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompactIntField(
                        label = "Long break every",
                        value = intervalText,
                        onValueChange = {
                            intervalText = it
                            baseErrors = baseErrors?.copy(intervalError = null)
                            baseSavedNotice = false
                        },
                        error = baseErrors?.intervalError,
                        modifier = Modifier.weight(1f),
                    )
                    CompactIntField(
                        label = "Countdown (m)",
                        value = countdownText,
                        onValueChange = {
                            countdownText = it
                            baseErrors = baseErrors?.copy(countdownError = null)
                            baseSavedNotice = false
                        },
                        error = baseErrors?.countdownError,
                        modifier = Modifier.weight(1f),
                    )
                }

                listOfNotNull(
                    baseErrors?.focusError,
                    baseErrors?.shortBreakError,
                    baseErrors?.longBreakError,
                    baseErrors?.intervalError,
                    baseErrors?.countdownError,
                ).forEach { err ->
                    Text(err, style = MaterialTheme.typography.bodyMedium, color = StudyColors.DangerAccent)
                }

                HorizontalDivider(color = StudyColors.BorderSubtle)

                ToggleSettingRow(
                    title = "Auto-start breaks",
                    subtitle = "Start breaks automatically after focus completes",
                    checked = base.autoStartBreak,
                    onCheckedChange = { checked ->
                        onUpdateBaseAutoTransitions(checked, base.autoStartNextFocus)
                    },
                )

                ToggleSettingRow(
                    title = "Auto-start next focus",
                    subtitle = "Start focus automatically after a break finishes on time",
                    checked = base.autoStartNextFocus,
                    onCheckedChange = { checked ->
                        onUpdateBaseAutoTransitions(base.autoStartBreak, checked)
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            onResetBaseToClassic { classic ->
                                focusText = classic.focusMinutes.toString()
                                shortBreakText = classic.shortBreakMinutes.toString()
                                longBreakText = classic.longBreakMinutes.toString()
                                intervalText = classic.longBreakInterval.toString()
                                countdownText = classic.customCountdownMinutes.toString()
                                baseErrors = null
                                baseSavedNotice = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Reset 25/5/15", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            onSaveBaseConfig(
                                focusText,
                                shortBreakText,
                                longBreakText,
                                intervalText,
                                countdownText,
                                base.autoStartBreak,
                                base.autoStartNextFocus,
                            ) { result ->
                                when (result) {
                                    is TimerConfigValidationResult.Valid -> {
                                        baseErrors = null
                                        baseSavedNotice = true
                                    }
                                    is TimerConfigValidationResult.Invalid -> {
                                        baseErrors = result
                                        baseSavedNotice = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudyColors.FocusAccent,
                            contentColor = StudyColors.OnFocusAccent,
                        ),
                    ) {
                        Text(if (baseSavedNotice) "Saved" else "Save Base Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 4. Alerts & Permissions (Optional) card
        val alerts = uiState.alertSettings
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Alerts & Permissions (Optional)",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Completion Sound",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudyColors.TextPrimary,
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(CompletionSound.entries, key = { it.name }) { sound ->
                            FilterChip(
                                selected = alerts.completionSound == sound,
                                onClick = { onSetCompletionSound(sound) },
                                label = { Text(sound.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudyColors.FocusAccentDim,
                                    selectedLabelColor = StudyColors.TextPrimary,
                                    containerColor = StudyColors.SurfaceElevated,
                                    labelColor = StudyColors.TextSecondary,
                                ),
                            )
                        }
                    }
                    ToggleSettingRow(
                        title = "Completion vibration",
                        subtitle = "Vibrate when a timer segment completes",
                        checked = alerts.vibrationEnabled,
                        onCheckedChange = onSetCompletionVibration,
                    )
                    Text(
                        text = "System channel settings, Do Not Disturb, or mute can override app sound and vibration.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextMuted,
                    )
                }

                HorizontalDivider(color = StudyColors.BorderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val (statusText, statusColor) = when (notificationAvailability) {
                        NotificationAvailability.ENABLED ->
                            "Allowed — completion alerts enabled" to StudyColors.BreakAccent
                        NotificationAvailability.DENIED_API33_PLUS ->
                            "Not allowed — timer still completes and saves locally" to StudyColors.TextSecondary
                        NotificationAvailability.DISABLED_IN_SYSTEM_SETTINGS ->
                            "Disabled in system settings — timer still works offline" to StudyColors.WarningAccent
                    }

                    Text(
                        text = "Completion Notifications",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudyColors.TextPrimary,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = statusColor,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            notificationAvailability == NotificationAvailability.DENIED_API33_PLUS
                        ) {
                            val activity = context.findActivity()
                            val canPromptAgain = !requestedNotificationInSession ||
                                (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                                    activity,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ))
                            FilledTonalButton(
                                onClick = {
                                    if (canPromptAgain) {
                                        requestedNotificationInSession = true
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        openAppNotificationSettings(context)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(if (canPromptAgain) "Allow Notifications" else "Open System Settings")
                            }
                        }

                        OutlinedButton(
                            onClick = { openAppNotificationSettings(context) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Notification Settings")
                        }
                    }
                }

                HorizontalDivider(color = StudyColors.BorderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val exactStatusText = when {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
                            "Exact alarms supported automatically on this Android version"
                        uiState.exactAlarmGranted ->
                            "Allowed — background completion alarms fire on time"
                        else ->
                            "Inexact fallback active — allow exact alarms for on-time alerts"
                    }
                    val exactStatusColor = if (uiState.exactAlarmGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        StudyColors.BreakAccent
                    } else {
                        StudyColors.TextSecondary
                    }

                    Text(
                        text = "Exact Background Alarms",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudyColors.TextPrimary,
                    )
                    Text(
                        text = exactStatusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = exactStatusColor,
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        OutlinedButton(
                            onClick = { openExactAlarmSettings(context) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(if (uiState.exactAlarmGranted) "Manage Exact Alarms" else "Allow Exact Alarms")
                        }
                    }
                }
            }
        }

        // 5. Data & Privacy card (SAF Export + Confirmed Bulk Erase)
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
                    text = "Data & Privacy",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                )
                Text(
                    text = "Export saved sessions and subjects to a versioned UTF-8 JSON file you choose. In-app import is not included in this prototype.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (!uiState.isDataOperationRunning) {
                                exportDocumentLauncher.launch(onSuggestedExportFileName())
                            }
                        },
                        enabled = !uiState.isDataOperationRunning,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = if (uiState.isDataOperationRunning) "Working…" else "Export JSON",
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (!uiState.isDataOperationRunning) {
                                showEraseAllDialog = true
                            }
                        },
                        enabled = !uiState.isDataOperationRunning,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "Erase Study Data",
                            color = if (uiState.isDataOperationRunning) StudyColors.TextMuted else StudyColors.DangerAccent,
                            maxLines = 1,
                        )
                    }
                }

                when (val status = uiState.dataOperationStatus) {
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
            }
        }
    }

    if (showEraseAllDialog) {
        AlertDialog(
            onDismissRequest = { showEraseAllDialog = false },
            containerColor = StudyColors.Surface,
            titleContentColor = StudyColors.TextPrimary,
            textContentColor = StudyColors.TextSecondary,
            title = { Text("Erase all study data?") },
            text = {
                Text(
                    "This permanently deletes all saved study sessions, subjects, pending completion drafts, recent subject selection, and resets any active or paused timer (cancelling pending alarms).\n\n" +
                        "Your appearance, alert preferences, base timer settings, and saved presets will be kept."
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
                TextButton(onClick = { showEraseAllDialog = false }) {
                    Text("Cancel", color = StudyColors.TextSecondary)
                }
            },
        )
    }

    if (showCreatePreset) {
        PresetEditorSheet(
            existingPreset = null,
            seedConfig = base,
            onDismiss = { showCreatePreset = false },
            onSubmit = { name, f, sb, lb, iv, cd, ab, af, onResult ->
                onCreatePreset(name, f, sb, lb, iv, cd, ab, af) { result ->
                    onResult(result)
                    if (result is TimerPresetValidationResult.Valid) {
                        showCreatePreset = false
                    }
                }
            },
        )
    }

    editingPreset?.let { preset ->
        PresetEditorSheet(
            existingPreset = preset,
            seedConfig = preset.config,
            onDismiss = { editingPreset = null },
            onSubmit = { name, f, sb, lb, iv, cd, ab, af, onResult ->
                onUpdatePreset(preset.id, name, f, sb, lb, iv, cd, ab, af) { result ->
                    onResult(result)
                    if (result is TimerPresetValidationResult.Valid) {
                        editingPreset = null
                    }
                }
            },
        )
    }

    deletingPreset?.let { preset ->
        val wasActive = prefs.activePresetId == preset.id
        AlertDialog(
            onDismissRequest = { deletingPreset = null },
            containerColor = StudyColors.Surface,
            titleContentColor = StudyColors.TextPrimary,
            textContentColor = StudyColors.TextSecondary,
            title = { Text("Delete preset?") },
            text = {
                Text(
                    buildString {
                        append("Delete \"${preset.name}\"? Your Default (Base) settings will remain intact.")
                        if (wasActive) {
                            append(" The timer will switch back to Default for future phases without disturbing an active segment.")
                        }
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePreset(preset.id)
                        deletingPreset = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudyColors.DangerAccent,
                        contentColor = StudyColors.OnDangerAccent,
                    ),
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPreset = null }) {
                    Text("Cancel", color = StudyColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun PresetListRow(
    name: String,
    summary: String,
    isActive: Boolean,
    canEditOrDelete: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = StudyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StudyColors.FocusAccentDim,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = StudyColors.FocusAccent,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Active", style = MaterialTheme.typography.labelLarge, color = StudyColors.FocusAccent)
                        }
                    }
                }
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isActive) {
            TextButton(onClick = onSelect) {
                Text("Use", color = StudyColors.FocusAccent)
            }
        }
        if (canEditOrDelete) {
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit preset", tint = StudyColors.TextSecondary)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset", tint = StudyColors.DangerAccent)
            }
        }
    }
}

@Composable
private fun CompactIntField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter { it.isDigit() }) },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = error != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

/**
 * Single merged accessible switch row exposing label, subtitle, checked state, and toggle action
 * on one semantic Role.Switch node (zero unlabeled child checkable nodes).
 */
@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = StudyColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = StudyColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PresetEditorSheet(
    existingPreset: TimerPreset?,
    seedConfig: TimerConfig,
    onDismiss: () -> Unit,
    onSubmit: (
        rawName: String,
        focusText: String,
        shortBreakText: String,
        longBreakText: String,
        intervalText: String,
        countdownText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
        onResult: (TimerPresetValidationResult) -> Unit,
    ) -> Unit,
) {
    val sheetKey = existingPreset?.id ?: "new_preset"
    var name by rememberSaveable(sheetKey) { mutableStateOf(existingPreset?.name.orEmpty()) }
    var focusText by rememberSaveable(sheetKey) { mutableStateOf(seedConfig.focusMinutes.toString()) }
    var shortBreakText by rememberSaveable(sheetKey) { mutableStateOf(seedConfig.shortBreakMinutes.toString()) }
    var longBreakText by rememberSaveable(sheetKey) { mutableStateOf(seedConfig.longBreakMinutes.toString()) }
    var intervalText by rememberSaveable(sheetKey) { mutableStateOf(seedConfig.longBreakInterval.toString()) }
    var countdownText by rememberSaveable(sheetKey) { mutableStateOf(seedConfig.customCountdownMinutes.toString()) }
    var autoStartBreak by rememberSaveable(sheetKey) { mutableStateOf(seedConfig.autoStartBreak) }
    var autoStartNextFocus by rememberSaveable(sheetKey) { mutableStateOf(seedConfig.autoStartNextFocus) }
    var errors by remember { mutableStateOf<TimerPresetValidationResult.Invalid?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudyColors.Surface,
        contentColor = StudyColors.TextPrimary,
    ) {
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
                text = if (existingPreset == null) "New Timer Preset" else "Edit Preset",
                style = MaterialTheme.typography.headlineSmall,
                color = StudyColors.TextPrimary,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errors = errors?.copy(nameError = null)
                },
                label = { Text("Preset name") },
                singleLine = true,
                isError = errors?.nameError != null,
                supportingText = {
                    val err = errors?.nameError
                    if (err != null) {
                        Text(err, color = StudyColors.DangerAccent)
                    } else {
                        Text("${name.trim().length}/${TimerPresetValidator.MAX_PRESET_NAME_LENGTH}")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompactIntField(
                    label = "Focus (m)",
                    value = focusText,
                    onValueChange = { focusText = it; errors = errors?.copy(focusError = null) },
                    error = errors?.focusError,
                    modifier = Modifier.weight(1f),
                )
                CompactIntField(
                    label = "Short (m)",
                    value = shortBreakText,
                    onValueChange = { shortBreakText = it; errors = errors?.copy(shortBreakError = null) },
                    error = errors?.shortBreakError,
                    modifier = Modifier.weight(1f),
                )
                CompactIntField(
                    label = "Long (m)",
                    value = longBreakText,
                    onValueChange = { longBreakText = it; errors = errors?.copy(longBreakError = null) },
                    error = errors?.longBreakError,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompactIntField(
                    label = "Long break every",
                    value = intervalText,
                    onValueChange = { intervalText = it; errors = errors?.copy(intervalError = null) },
                    error = errors?.intervalError,
                    modifier = Modifier.weight(1f),
                )
                CompactIntField(
                    label = "Countdown (m)",
                    value = countdownText,
                    onValueChange = { countdownText = it; errors = errors?.copy(countdownError = null) },
                    error = errors?.countdownError,
                    modifier = Modifier.weight(1f),
                )
            }

            listOfNotNull(
                errors?.focusError,
                errors?.shortBreakError,
                errors?.longBreakError,
                errors?.intervalError,
                errors?.countdownError,
            ).forEach { err ->
                Text(err, style = MaterialTheme.typography.bodyMedium, color = StudyColors.DangerAccent)
            }

            ToggleSettingRow(
                title = "Auto-start breaks",
                subtitle = "Begin break immediately after focus completes",
                checked = autoStartBreak,
                onCheckedChange = { autoStartBreak = it },
            )
            ToggleSettingRow(
                title = "Auto-start next focus",
                subtitle = "Begin next focus after break finishes on time",
                checked = autoStartNextFocus,
                onCheckedChange = { autoStartNextFocus = it },
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Cancel", color = StudyColors.TextSecondary)
                }
                Button(
                    onClick = {
                        onSubmit(
                            name,
                            focusText,
                            shortBreakText,
                            longBreakText,
                            intervalText,
                            countdownText,
                            autoStartBreak,
                            autoStartNextFocus,
                        ) { res ->
                            if (res is TimerPresetValidationResult.Invalid) {
                                errors = res
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudyColors.FocusAccent,
                        contentColor = StudyColors.OnFocusAccent,
                    ),
                ) {
                    Text(
                        text = if (existingPreset == null) "Create Preset" else "Save Preset",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private fun buildConfigSummary(config: TimerConfig): String {
    val autoParts = buildList {
        if (config.autoStartBreak) add("Auto-break")
        if (config.autoStartNextFocus) add("Auto-focus")
    }
    val baseSummary = config.summaryText()
    return if (autoParts.isEmpty()) baseSummary else "$baseSummary • ${autoParts.joinToString(", ")}"
}
