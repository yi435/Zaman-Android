package com.studytimer.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.studytimer.app.domain.model.AccentPalette
import com.studytimer.app.domain.goals.GoalDurationUnit
import com.studytimer.app.domain.goals.SubjectStudyGoal
import com.studytimer.app.domain.goals.SubjectStudyGoalCodec
import com.studytimer.app.domain.model.AlertSettings
import com.studytimer.app.domain.model.CompletionSound
import com.studytimer.app.domain.model.AppearanceSettings
import com.studytimer.app.domain.model.ClockBackgroundStyle
import com.studytimer.app.domain.model.ClockFontStyle
import com.studytimer.app.domain.model.ThemeMode
import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.model.TimerPolicy
import com.studytimer.app.domain.model.TimerPreferencesSnapshot
import com.studytimer.app.domain.model.TimerPreset
import com.studytimer.app.domain.model.OneSessionOverride
import com.studytimer.app.domain.validation.OneSessionOverrideCodec
import com.studytimer.app.domain.validation.TimerPresetCodec
import com.studytimer.app.domain.validation.TimerPresetValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.studyTimerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "study_timer_prefs"
)

class UserPreferencesRepository(
    context: Context,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    private val dataStore = context.applicationContext.studyTimerDataStore

    val preferencesSnapshotFlow: Flow<TimerPreferencesSnapshot> = dataStore.data.map { prefs ->
        val baseConfig = TimerConfig(
            focusMinutes = (prefs[KEY_FOCUS_MINUTES] ?: 25).coerceIn(
                TimerPresetValidator.MIN_FOCUS_MINUTES,
                TimerPresetValidator.MAX_FOCUS_MINUTES,
            ),
            shortBreakMinutes = (prefs[KEY_SHORT_BREAK_MINUTES] ?: 5).coerceIn(
                TimerPresetValidator.MIN_SHORT_BREAK_MINUTES,
                TimerPresetValidator.MAX_SHORT_BREAK_MINUTES,
            ),
            longBreakMinutes = (prefs[KEY_LONG_BREAK_MINUTES] ?: 15).coerceIn(
                TimerPresetValidator.MIN_LONG_BREAK_MINUTES,
                TimerPresetValidator.MAX_LONG_BREAK_MINUTES,
            ),
            longBreakInterval = (prefs[KEY_LONG_BREAK_INTERVAL] ?: 4).coerceIn(
                TimerPresetValidator.MIN_LONG_BREAK_INTERVAL,
                TimerPresetValidator.MAX_LONG_BREAK_INTERVAL,
            ),
            customCountdownMinutes = (prefs[KEY_CUSTOM_COUNTDOWN_MINUTES] ?: 30).coerceIn(
                TimerPresetValidator.MIN_COUNTDOWN_MINUTES,
                TimerPresetValidator.MAX_COUNTDOWN_MINUTES,
            ),
            autoStartBreak = prefs[KEY_AUTO_START_BREAK] ?: false,
            autoStartNextFocus = prefs[KEY_AUTO_START_NEXT_FOCUS] ?: false,
        )
        val presets = TimerPresetCodec.decode(prefs[KEY_SAVED_PRESETS])
        val rawActiveId = prefs[KEY_ACTIVE_PRESET_ID]?.takeIf { it.isNotBlank() }
        val resolvedActiveId = rawActiveId?.takeIf { id -> presets.any { it.id == id } }
        val oneSessionOverride = OneSessionOverrideCodec.decode(prefs[KEY_ONE_SESSION_OVERRIDE])
        TimerPreferencesSnapshot(
            baseConfig = baseConfig,
            presets = presets,
            activePresetId = resolvedActiveId,
            oneSessionOverride = oneSessionOverride,
            globalAutoStartBreak = prefs[KEY_GLOBAL_AUTO_START_BREAK],
            globalAutoStartNextFocus = prefs[KEY_GLOBAL_AUTO_START_NEXT_FOCUS],
        )
    }

    val timerPolicyFlow: Flow<TimerPolicy> = preferencesSnapshotFlow.map { it.effectivePolicy }

    val lastSelectedSubjectIdFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_SELECTED_SUBJECT_ID]?.takeIf { it.isNotBlank() }
    }

    val appearanceSettingsFlow: Flow<AppearanceSettings> = dataStore.data.map { prefs ->
        AppearanceSettings(
            themeMode = ThemeMode.fromStored(prefs[KEY_THEME_MODE]),
            accentPalette = AccentPalette.fromStored(prefs[KEY_ACCENT_PALETTE]),
            keepScreenOnWhileRunning = prefs[KEY_KEEP_SCREEN_ON] ?: false,
            clockFontStyle = ClockFontStyle.fromStored(prefs[KEY_CLOCK_FONT_STYLE]),
            clockBackgroundStyle = ClockBackgroundStyle.fromStored(prefs[KEY_CLOCK_BACKGROUND_STYLE]),
            hasCustomClockBackground = prefs[KEY_HAS_CUSTOM_CLOCK_BACKGROUND] ?: false,
            customClockBackgroundRevision = prefs[KEY_CLOCK_BACKGROUND_REVISION] ?: 0L,
        )
    }

    val subjectGoalsFlow: Flow<List<SubjectStudyGoal>> = dataStore.data.map { prefs ->
        SubjectStudyGoalCodec.decode(prefs[KEY_SUBJECT_GOALS])
    }

    val alertSettingsFlow: Flow<AlertSettings> = dataStore.data.map { prefs ->
        AlertSettings(
            completionSound = CompletionSound.fromStored(prefs[KEY_COMPLETION_SOUND]),
            vibrationEnabled = prefs[KEY_COMPLETION_VIBRATION] ?: true,
            customSoundFileName = prefs[KEY_CUSTOM_SOUND_FILE_NAME]?.takeIf { it.isNotBlank() },
            customSoundDisplayName = prefs[KEY_CUSTOM_SOUND_DISPLAY_NAME]?.takeIf { it.isNotBlank() },
            customSoundRevision = prefs[KEY_CUSTOM_SOUND_REVISION] ?: 0L,
        )
    }

    suspend fun currentSnapshot(): TimerPreferencesSnapshot = preferencesSnapshotFlow.first()

    suspend fun currentPolicy(): TimerPolicy = timerPolicyFlow.first()

    suspend fun currentAlertSettings(): AlertSettings = alertSettingsFlow.first()

    suspend fun currentLastSelectedSubjectId(): String? = lastSelectedSubjectIdFlow.first()

    /**
     * Adjusts the active configuration's custom countdown minutes (updates active preset if one
     * is selected, or Base Settings when Default is active so Base Settings are never clobbered).
     */
    suspend fun setCustomCountdownMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            TimerPresetValidator.MIN_COUNTDOWN_MINUTES,
            TimerPresetValidator.MAX_COUNTDOWN_MINUTES,
        )
        dataStore.edit { prefs ->
            val presets = TimerPresetCodec.decode(prefs[KEY_SAVED_PRESETS])
            val activeId = prefs[KEY_ACTIVE_PRESET_ID]?.takeIf { id -> presets.any { it.id == id } }
            if (activeId == null) {
                prefs[KEY_CUSTOM_COUNTDOWN_MINUTES] = clamped
            } else {
                val updated = presets.map { p ->
                    if (p.id == activeId) p.copy(config = p.config.copy(customCountdownMinutes = clamped)) else p
                }
                prefs[KEY_SAVED_PRESETS] = TimerPresetCodec.encode(updated)
            }
        }
    }

    suspend fun updateBaseConfig(config: TimerConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_FOCUS_MINUTES] = config.focusMinutes
            prefs[KEY_SHORT_BREAK_MINUTES] = config.shortBreakMinutes
            prefs[KEY_LONG_BREAK_MINUTES] = config.longBreakMinutes
            prefs[KEY_LONG_BREAK_INTERVAL] = config.longBreakInterval
            prefs[KEY_CUSTOM_COUNTDOWN_MINUTES] = config.customCountdownMinutes
            prefs[KEY_AUTO_START_BREAK] = config.autoStartBreak
            prefs[KEY_AUTO_START_NEXT_FOCUS] = config.autoStartNextFocus
        }
    }

    suspend fun updateGlobalAutoTransitions(
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_GLOBAL_AUTO_START_BREAK] = autoStartBreak
            prefs[KEY_GLOBAL_AUTO_START_NEXT_FOCUS] = autoStartNextFocus
            prefs[KEY_AUTO_START_BREAK] = autoStartBreak
            prefs[KEY_AUTO_START_NEXT_FOCUS] = autoStartNextFocus
        }
    }

    suspend fun updateBaseAutoTransitions(
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
    ) = updateGlobalAutoTransitions(
        autoStartBreak = autoStartBreak,
        autoStartNextFocus = autoStartNextFocus,
    )

    suspend fun resetBaseConfigToClassic() {
        dataStore.edit { prefs ->
            prefs[KEY_FOCUS_MINUTES] = TimerConfig.CLASSIC_DEFAULT.focusMinutes
            prefs[KEY_SHORT_BREAK_MINUTES] = TimerConfig.CLASSIC_DEFAULT.shortBreakMinutes
            prefs[KEY_LONG_BREAK_MINUTES] = TimerConfig.CLASSIC_DEFAULT.longBreakMinutes
            prefs[KEY_LONG_BREAK_INTERVAL] = TimerConfig.CLASSIC_DEFAULT.longBreakInterval
            prefs[KEY_CUSTOM_COUNTDOWN_MINUTES] = TimerConfig.CLASSIC_DEFAULT.customCountdownMinutes
        }
    }

    suspend fun selectPreset(presetId: String?) {
        dataStore.edit { prefs ->
            if (presetId.isNullOrBlank()) {
                prefs.remove(KEY_ACTIVE_PRESET_ID)
            } else {
                val presets = TimerPresetCodec.decode(prefs[KEY_SAVED_PRESETS])
                if (presets.any { it.id == presetId }) {
                    prefs[KEY_ACTIVE_PRESET_ID] = presetId
                } else {
                    prefs.remove(KEY_ACTIVE_PRESET_ID)
                }
            }
        }
    }

    suspend fun createPreset(
        name: String,
        config: TimerConfig,
        activateImmediately: Boolean = true,
    ): TimerPreset {
        val created = TimerPreset(
            id = idGenerator(),
            name = name,
            config = config,
        )
        dataStore.edit { prefs ->
            val current = TimerPresetCodec.decode(prefs[KEY_SAVED_PRESETS])
            prefs[KEY_SAVED_PRESETS] = TimerPresetCodec.encode(current + created)
            if (activateImmediately) {
                prefs[KEY_ACTIVE_PRESET_ID] = created.id
            }
        }
        return created
    }

    suspend fun updatePreset(
        presetId: String,
        name: String,
        config: TimerConfig,
    ): Boolean {
        var found = false
        dataStore.edit { prefs ->
            val current = TimerPresetCodec.decode(prefs[KEY_SAVED_PRESETS])
            val updated = current.map { existing ->
                if (existing.id == presetId) {
                    found = true
                    existing.copy(name = name, config = config)
                } else {
                    existing
                }
            }
            if (found) {
                prefs[KEY_SAVED_PRESETS] = TimerPresetCodec.encode(updated)
            }
        }
        return found
    }

    /**
     * Deletes a saved preset without touching Base Settings. If the deleted preset was active,
     * clears `active_preset_id` so Base Settings take effect cleanly.
     */
    suspend fun deletePreset(presetId: String): Boolean {
        var removed = false
        dataStore.edit { prefs ->
            val current = TimerPresetCodec.decode(prefs[KEY_SAVED_PRESETS])
            val remaining = current.filterNot { it.id == presetId }
            removed = remaining.size != current.size
            if (removed) {
                if (remaining.isEmpty()) {
                    prefs.remove(KEY_SAVED_PRESETS)
                } else {
                    prefs[KEY_SAVED_PRESETS] = TimerPresetCodec.encode(remaining)
                }
                if (prefs[KEY_ACTIVE_PRESET_ID] == presetId) {
                    prefs.remove(KEY_ACTIVE_PRESET_ID)
                }
            }
        }
        return removed
    }

    suspend fun setOneSessionOverride(override: OneSessionOverride?) {
        dataStore.edit { prefs ->
            if (override == null) {
                prefs.remove(KEY_ONE_SESSION_OVERRIDE)
            } else {
                prefs[KEY_ONE_SESSION_OVERRIDE] = OneSessionOverrideCodec.encode(override)
            }
        }
    }

    suspend fun setLastSelectedSubjectId(subjectId: String?) {
        dataStore.edit { prefs ->
            val cleaned = subjectId?.takeIf { it.isNotBlank() }
            if (cleaned == null) {
                prefs.remove(KEY_LAST_SELECTED_SUBJECT_ID)
            } else {
                prefs[KEY_LAST_SELECTED_SUBJECT_ID] = cleaned
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        dataStore.edit { prefs ->
            prefs[KEY_ACCENT_PALETTE] = palette.name
        }
    }

    suspend fun setKeepScreenOnWhileRunning(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun setClockFontStyle(style: ClockFontStyle) {
        dataStore.edit { prefs ->
            prefs[KEY_CLOCK_FONT_STYLE] = style.name
        }
    }

    suspend fun setClockBackgroundStyle(style: ClockBackgroundStyle) {
        dataStore.edit { prefs ->
            prefs[KEY_CLOCK_BACKGROUND_STYLE] = style.name
        }
    }

    suspend fun setHasCustomClockBackground(hasCustom: Boolean, selectImmediately: Boolean = false) {
        dataStore.edit { prefs ->
            prefs[KEY_HAS_CUSTOM_CLOCK_BACKGROUND] = hasCustom
            prefs[KEY_CLOCK_BACKGROUND_REVISION] = (prefs[KEY_CLOCK_BACKGROUND_REVISION] ?: 0L) + 1L
            if (hasCustom && selectImmediately) {
                prefs[KEY_CLOCK_BACKGROUND_STYLE] = ClockBackgroundStyle.CUSTOM_PHOTO.name
            } else if (!hasCustom && prefs[KEY_CLOCK_BACKGROUND_STYLE] == ClockBackgroundStyle.CUSTOM_PHOTO.name) {
                prefs[KEY_CLOCK_BACKGROUND_STYLE] = ClockBackgroundStyle.WARM_INK.name
            }
        }
    }

    suspend fun setCompletionSound(sound: CompletionSound) {
        dataStore.edit { prefs ->
            prefs[KEY_COMPLETION_SOUND] = sound.name
        }
    }

    suspend fun setCompletionVibration(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_COMPLETION_VIBRATION] = enabled
        }
    }

    suspend fun setCustomCompletionSound(
        fileName: String,
        displayName: String,
        revision: Long,
        selectImmediately: Boolean = true,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_CUSTOM_SOUND_FILE_NAME] = fileName
            prefs[KEY_CUSTOM_SOUND_DISPLAY_NAME] = displayName
            prefs[KEY_CUSTOM_SOUND_REVISION] = revision
            if (selectImmediately) {
                prefs[KEY_COMPLETION_SOUND] = CompletionSound.CUSTOM.name
            }
        }
    }

    suspend fun clearCustomCompletionSound() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_CUSTOM_SOUND_FILE_NAME)
            prefs.remove(KEY_CUSTOM_SOUND_DISPLAY_NAME)
            if (CompletionSound.fromStored(prefs[KEY_COMPLETION_SOUND]) == CompletionSound.CUSTOM) {
                prefs[KEY_COMPLETION_SOUND] = CompletionSound.SYSTEM_DEFAULT.name
            }
        }
    }

    suspend fun currentSubjectGoals(): List<SubjectStudyGoal> =
        subjectGoalsFlow.first()

    suspend fun addSubjectGoal(
        subjectId: String,
        targetDurationMinutes: Int,
        startDateIso: String,
        createdAtWallMs: Long,
        durationUnit: GoalDurationUnit,
        durationValue: Int,
        endAtWallMs: Long,
    ): SubjectStudyGoal {
        val created = SubjectStudyGoal(
            id = idGenerator(),
            subjectId = subjectId,
            targetDurationMinutes = targetDurationMinutes,
            startDateIso = startDateIso,
            createdAtWallMs = createdAtWallMs,
            durationUnit = durationUnit,
            durationValue = durationValue,
            endAtWallMs = endAtWallMs,
        )
        dataStore.edit { prefs ->
            val current = SubjectStudyGoalCodec.decode(prefs[KEY_SUBJECT_GOALS])
            prefs[KEY_SUBJECT_GOALS] = SubjectStudyGoalCodec.encode(current + created)
        }
        return created
    }

    suspend fun updateSubjectGoal(updatedGoal: SubjectStudyGoal): Boolean {
        var found = false
        dataStore.edit { prefs ->
            val current = SubjectStudyGoalCodec.decode(prefs[KEY_SUBJECT_GOALS])
            val updated = current.map { existing ->
                if (existing.id == updatedGoal.id) {
                    found = true
                    updatedGoal
                } else {
                    existing
                }
            }
            if (found) {
                prefs[KEY_SUBJECT_GOALS] = SubjectStudyGoalCodec.encode(updated)
            }
        }
        return found
    }

    suspend fun deleteSubjectGoal(goalId: String): Boolean {
        var removed = false
        dataStore.edit { prefs ->
            val current = SubjectStudyGoalCodec.decode(prefs[KEY_SUBJECT_GOALS])
            val remaining = current.filterNot { it.id == goalId }
            removed = remaining.size != current.size
            if (removed) {
                if (remaining.isEmpty()) {
                    prefs.remove(KEY_SUBJECT_GOALS)
                } else {
                    prefs[KEY_SUBJECT_GOALS] = SubjectStudyGoalCodec.encode(remaining)
                }
            }
        }
        return removed
    }

    suspend fun deleteSubjectGoalsForSubject(subjectId: String) {
        dataStore.edit { prefs ->
            val current = SubjectStudyGoalCodec.decode(prefs[KEY_SUBJECT_GOALS])
            val remaining = current.filterNot { it.subjectId == subjectId }
            if (remaining.size != current.size) {
                if (remaining.isEmpty()) {
                    prefs.remove(KEY_SUBJECT_GOALS)
                } else {
                    prefs[KEY_SUBJECT_GOALS] = SubjectStudyGoalCodec.encode(remaining)
                }
            }
        }
    }

    suspend fun clearSubjectGoals() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_SUBJECT_GOALS)
        }
    }

    companion object {
        // Preserved Slice 1/2A Base Settings keys
        private val KEY_FOCUS_MINUTES = intPreferencesKey("focus_minutes")
        private val KEY_SHORT_BREAK_MINUTES = intPreferencesKey("short_break_minutes")
        private val KEY_LONG_BREAK_MINUTES = intPreferencesKey("long_break_minutes")
        private val KEY_LONG_BREAK_INTERVAL = intPreferencesKey("long_break_interval")
        private val KEY_CUSTOM_COUNTDOWN_MINUTES = intPreferencesKey("custom_countdown_minutes")
        private val KEY_AUTO_START_BREAK = booleanPreferencesKey("auto_start_break")
        private val KEY_AUTO_START_NEXT_FOCUS = booleanPreferencesKey("auto_start_next_focus")
        private val KEY_LAST_SELECTED_SUBJECT_ID = stringPreferencesKey("last_selected_subject_id")

        // Additive Slice 3A preset keys
        private val KEY_SAVED_PRESETS = stringPreferencesKey("saved_presets_json")
        private val KEY_ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")

        // Additive Slice 3B appearance & screen behavior keys
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on_while_running")

        // Additive Slice 3C completion alert keys
        private val KEY_GLOBAL_AUTO_START_BREAK = booleanPreferencesKey("global_auto_start_break")
        private val KEY_GLOBAL_AUTO_START_NEXT_FOCUS = booleanPreferencesKey("global_auto_start_next_focus")
        private val KEY_COMPLETION_SOUND = stringPreferencesKey("completion_sound")
        private val KEY_COMPLETION_VIBRATION = booleanPreferencesKey("completion_vibration_enabled")
        private val KEY_CUSTOM_SOUND_FILE_NAME = stringPreferencesKey("custom_sound_file_name")
        private val KEY_CUSTOM_SOUND_DISPLAY_NAME = stringPreferencesKey("custom_sound_display_name")
        private val KEY_CUSTOM_SOUND_REVISION = longPreferencesKey("custom_sound_revision")

        // Additive Reading Room bounded one-session override key
        private val KEY_ONE_SESSION_OVERRIDE = stringPreferencesKey("one_session_override_v1")

        // Additive Full-Screen Clock style keys
        private val KEY_CLOCK_FONT_STYLE = stringPreferencesKey("clock_font_style")
        private val KEY_CLOCK_BACKGROUND_STYLE = stringPreferencesKey("clock_background_style")
        private val KEY_HAS_CUSTOM_CLOCK_BACKGROUND = booleanPreferencesKey("has_custom_clock_background")
        private val KEY_CLOCK_BACKGROUND_REVISION = longPreferencesKey("clock_background_revision")

        // Additive seven-day subject study goals key
        private val KEY_SUBJECT_GOALS = stringPreferencesKey("subject_goals_v1")
    }
}
