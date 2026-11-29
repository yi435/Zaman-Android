package com.studytimer.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceModelsTest {

    @Test
    fun defaultsPreserveDarkFirstAndKeepScreenOnDisabled() {
        val defaults = AppearanceSettings()
        assertEquals(ThemeMode.DARK, defaults.themeMode)
        assertEquals(AccentPalette.AMBER, defaults.accentPalette)
        assertFalse(defaults.keepScreenOnWhileRunning)
    }

    @Test
    fun themeModeResolvesDarkLightAndLiveSystemAccurately() {
        assertTrue(ThemeMode.DARK.resolvesToDark(isSystemInDarkTheme = false))
        assertTrue(ThemeMode.DARK.resolvesToDark(isSystemInDarkTheme = true))

        assertFalse(ThemeMode.LIGHT.resolvesToDark(isSystemInDarkTheme = false))
        assertFalse(ThemeMode.LIGHT.resolvesToDark(isSystemInDarkTheme = true))

        assertFalse(ThemeMode.SYSTEM.resolvesToDark(isSystemInDarkTheme = false))
        assertTrue(ThemeMode.SYSTEM.resolvesToDark(isSystemInDarkTheme = true))
    }

    @Test
    fun storedPreferenceParsingFallsBackCleanlyOnUnknownOrNullValues() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStored("light"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("SYSTEM"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStored("sepia"))

        assertEquals(AccentPalette.EMERALD, AccentPalette.fromStored("emerald"))
        assertEquals(AccentPalette.ROSE, AccentPalette.fromStored("ROSE"))
        assertEquals(AccentPalette.INDIGO, AccentPalette.fromStored("INDIGO"))
        assertEquals(AccentPalette.AMBER, AccentPalette.fromStored(null))
        assertEquals(AccentPalette.AMBER, AccentPalette.fromStored("unknown"))
    }

    @Test
    fun keepScreenOnAppliesStrictlyWhileEnabledRunningAndForegrounded() {
        // Active only when all three conditions hold
        assertTrue(
            shouldKeepScreenOn(
                keepScreenOnEnabled = true,
                timerStatus = TimerStatus.RUNNING,
                isUiForegrounded = true,
            )
        )

        // Resets on PAUSED
        assertFalse(
            shouldKeepScreenOn(
                keepScreenOnEnabled = true,
                timerStatus = TimerStatus.PAUSED,
                isUiForegrounded = true,
            )
        )

        // Resets on IDLE
        assertFalse(
            shouldKeepScreenOn(
                keepScreenOnEnabled = true,
                timerStatus = TimerStatus.IDLE,
                isUiForegrounded = true,
            )
        )

        // Resets on backgrounding
        assertFalse(
            shouldKeepScreenOn(
                keepScreenOnEnabled = true,
                timerStatus = TimerStatus.RUNNING,
                isUiForegrounded = false,
            )
        )

        // Resets when setting is disabled
        assertFalse(
            shouldKeepScreenOn(
                keepScreenOnEnabled = false,
                timerStatus = TimerStatus.RUNNING,
                isUiForegrounded = true,
            )
        )
    }
}
