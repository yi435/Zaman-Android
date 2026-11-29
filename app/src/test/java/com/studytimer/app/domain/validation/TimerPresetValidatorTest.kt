package com.studytimer.app.domain.validation

import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.model.TimerPreferencesSnapshot
import com.studytimer.app.domain.model.OneSessionOverride
import com.studytimer.app.domain.model.OneSessionStage
import com.studytimer.app.domain.model.TimerMode
import com.studytimer.app.domain.model.TimerPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerPresetValidatorTest {

    private val existingPresets = listOf(
        TimerPreset(
            id = "p-1",
            name = "Deep Work",
            config = TimerConfig(focusMinutes = 50, shortBreakMinutes = 10, longBreakMinutes = 20, longBreakInterval = 3),
        )
    )

    @Test
    fun supportsShortOneMinuteDurationsForEmulatorNaturalTransitionQa() {
        val result = TimerPresetValidator.validatePreset(
            rawName = "  Quick QA  ",
            focusMinutesText = "1",
            shortBreakMinutesText = "1",
            longBreakMinutesText = "2",
            longBreakIntervalText = "2",
            customCountdownMinutesText = "1",
            autoStartBreak = true,
            autoStartNextFocus = false,
            existingPresets = existingPresets,
        )
        assertTrue(result is TimerPresetValidationResult.Valid)
        val valid = result as TimerPresetValidationResult.Valid
        assertEquals("Quick QA", valid.normalizedName)
        assertEquals(1, valid.config.focusMinutes)
        assertEquals(1, valid.config.shortBreakMinutes)
        assertEquals(2, valid.config.longBreakMinutes)
        assertEquals(2, valid.config.longBreakInterval)
        assertEquals(1, valid.config.customCountdownMinutes)
        assertTrue(valid.config.autoStartBreak)
    }

    @Test
    fun rejectsBlankReservedDuplicateAndOutOfRangeValuesWithInlineErrors() {
        val blankName = TimerPresetValidator.validatePreset(
            rawName = "   ",
            focusMinutesText = "25",
            shortBreakMinutesText = "5",
            longBreakMinutesText = "15",
            longBreakIntervalText = "4",
            customCountdownMinutesText = "30",
            autoStartBreak = false,
            autoStartNextFocus = false,
            existingPresets = existingPresets,
        ) as TimerPresetValidationResult.Invalid
        assertNotNull(blankName.nameError)

        val reserved = TimerPresetValidator.validatePreset(
            rawName = "default",
            focusMinutesText = "25",
            shortBreakMinutesText = "5",
            longBreakMinutesText = "15",
            longBreakIntervalText = "4",
            customCountdownMinutesText = "30",
            autoStartBreak = false,
            autoStartNextFocus = false,
            existingPresets = existingPresets,
        ) as TimerPresetValidationResult.Invalid
        assertNotNull(reserved.nameError)

        val dup = TimerPresetValidator.validatePreset(
            rawName = "deep work",
            focusMinutesText = "25",
            shortBreakMinutesText = "5",
            longBreakMinutesText = "15",
            longBreakIntervalText = "4",
            customCountdownMinutesText = "30",
            autoStartBreak = false,
            autoStartNextFocus = false,
            existingPresets = existingPresets,
        ) as TimerPresetValidationResult.Invalid
        assertNotNull(dup.nameError)

        val outOfRange = TimerPresetValidator.validateConfig(
            focusMinutesText = "0",
            shortBreakMinutesText = "61",
            longBreakMinutesText = "91",
            longBreakIntervalText = "1",
            customCountdownMinutesText = "241",
            autoStartBreak = false,
            autoStartNextFocus = false,
        ) as TimerConfigValidationResult.Invalid
        assertNotNull(outOfRange.focusError)
        assertNotNull(outOfRange.shortBreakError)
        assertNotNull(outOfRange.longBreakError)
        assertNotNull(outOfRange.intervalError)
        assertNotNull(outOfRange.countdownError)

        // Editing own preset allows case-only rename
        val selfRename = TimerPresetValidator.validatePreset(
            rawName = "DEEP WORK",
            focusMinutesText = "45",
            shortBreakMinutesText = "10",
            longBreakMinutesText = "20",
            longBreakIntervalText = "3",
            customCountdownMinutesText = "45",
            autoStartBreak = false,
            autoStartNextFocus = false,
            existingPresets = existingPresets,
            excludePresetId = "p-1",
        )
        assertTrue(selfRename is TimerPresetValidationResult.Valid)
    }

    @Test
    fun codecRoundTripsSpecialCharactersAndHandlesCorruptInputSafely() {
        val original = listOf(
            TimerPreset(
                id = "id-1",
                name = "Exam\tPrep \\ Sprint",
                config = TimerConfig(
                    focusMinutes = 1,
                    shortBreakMinutes = 1,
                    longBreakMinutes = 3,
                    longBreakInterval = 2,
                    customCountdownMinutes = 10,
                    autoStartBreak = true,
                    autoStartNextFocus = true,
                ),
            ),
            TimerPreset(
                id = "id-2",
                name = "Classic Plus",
                config = TimerConfig(focusMinutes = 30, shortBreakMinutes = 5, longBreakMinutes = 15, longBreakInterval = 4),
            ),
        )

        val encoded = TimerPresetCodec.encode(original)
        val decoded = TimerPresetCodec.decode(encoded)
        assertEquals(original, decoded)

        assertTrue(TimerPresetCodec.decode(null).isEmpty())
        assertTrue(TimerPresetCodec.decode("").isEmpty())
        assertTrue(TimerPresetCodec.decode("corrupt-header\nbad").isEmpty())
    }

    @Test
    fun preferencesSnapshotRetainsBaseConfigWhenSwitchingFromOrDeletingPreset() {
        val customBase = TimerConfig(focusMinutes = 20, shortBreakMinutes = 4, longBreakMinutes = 12, longBreakInterval = 3)
        val preset = existingPresets.first()

        val withPresetActive = TimerPreferencesSnapshot(
            baseConfig = customBase,
            presets = listOf(preset),
            activePresetId = preset.id,
        )
        assertEquals(50L * 60_000L, withPresetActive.effectivePolicy.focusDurationMs)

        // Switching back to Default (activePresetId = null) restores untouched customBase
        val switchedToDefault = withPresetActive.copy(activePresetId = null)
        assertEquals(20L * 60_000L, switchedToDefault.effectivePolicy.focusDurationMs)

        // Deleting the active preset also falls back cleanly to untouched customBase
        val afterPresetDeleted = withPresetActive.copy(presets = emptyList())
        assertEquals(20L * 60_000L, afterPresetDeleted.effectivePolicy.focusDurationMs)
    }

    @Test
    fun oneSessionOverrideChangesEffectiveConfigWithoutMutatingBaseOrSavedPreset() {
        val savedPreset = TimerPreset(
            id = "deep",
            name = "Deep Work",
            config = TimerConfig(focusMinutes = 50, shortBreakMinutes = 10, longBreakMinutes = 20, longBreakInterval = 3),
        )
        val snapshot = TimerPreferencesSnapshot(
            baseConfig = TimerConfig.CLASSIC_DEFAULT,
            presets = listOf(savedPreset),
            activePresetId = "deep",
        )
        val oneSession = TimerConfig(
            focusMinutes = 40,
            shortBreakMinutes = 5,
            longBreakMinutes = 15,
            longBreakInterval = 4,
            customCountdownMinutes = 18,
        )
        val withOverride = snapshot.withOneSessionOverride(
            OneSessionOverride(mode = TimerMode.POMODORO, config = oneSession, stage = OneSessionStage.ARMED)
        )
        assertEquals(40, withOverride.effectiveConfigFor(TimerMode.POMODORO).focusMinutes)
        // Countdown mode is unaffected by a Pomodoro-scoped override!
        assertEquals(30, withOverride.effectiveConfigFor(TimerMode.CUSTOM_COUNTDOWN).customCountdownMinutes)
        assertEquals(true, withOverride.hasOneSessionOverrideFor(TimerMode.POMODORO))
        assertEquals(false, withOverride.hasOneSessionOverrideFor(TimerMode.CUSTOM_COUNTDOWN))
        // Base config and saved preset remain completely untouched
        assertEquals(25, withOverride.baseConfig.focusMinutes)
        assertEquals(50, withOverride.presets.single().config.focusMinutes)
        assertEquals("deep", withOverride.activePresetId)

        // Clearing override restores the saved preset cleanly
        val cleared = withOverride.withOneSessionOverride(null)
        assertEquals(false, cleared.hasOneSessionOverride)
        assertEquals(50, cleared.effectiveConfigFor(TimerMode.POMODORO).focusMinutes)
    }

    @Test
    fun oneSessionOverrideCodecRoundTripsAcrossProcessDeathAndRejectsCorruptValues() {
        val original = OneSessionOverride(
            mode = TimerMode.POMODORO,
            stage = OneSessionStage.FOCUS_RUNNING,
            config = TimerConfig(
                focusMinutes = 50,
                shortBreakMinutes = 10,
                longBreakMinutes = 20,
                longBreakInterval = 3,
                customCountdownMinutes = 30,
                autoStartBreak = true,
                autoStartNextFocus = false,
            ),
        )
        val encoded = OneSessionOverrideCodec.encode(original)
        assertEquals(original, OneSessionOverrideCodec.decode(encoded))
        assertEquals(null, OneSessionOverrideCodec.decode(null))
        assertEquals(null, OneSessionOverrideCodec.decode(""))
        assertEquals(null, OneSessionOverrideCodec.decode("corrupt|data"))
        assertEquals(null, OneSessionOverrideCodec.decode("v1|STOPWATCH|ARMED|25|5|15|4|30|0|0"))
    }
}
