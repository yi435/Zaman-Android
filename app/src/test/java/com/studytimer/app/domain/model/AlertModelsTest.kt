package com.studytimer.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertModelsTest {

    @Test
    fun defaultsPreserveSlice1DefaultChannelIdAndBehavior() {
        val defaults = AlertSettings()
        assertEquals(CompletionSound.SYSTEM_DEFAULT, defaults.completionSound)
        assertTrue(defaults.vibrationEnabled)

        val spec = AlertChannelResolver.resolve(defaults)
        assertEquals("timer_completions", spec.channelId)
        assertEquals(CompletionSound.SYSTEM_DEFAULT, spec.sound)
        assertTrue(spec.vibrationEnabled)
        assertTrue(spec.highPriority)
    }

    @Test
    fun allSoundAndVibrationCombinationsMapToUniqueStableChannelIds() {
        val seenIds = mutableSetOf<String>()
        for (sound in CompletionSound.entries) {
            for (vib in listOf(true, false)) {
                val spec = AlertChannelResolver.resolve(AlertSettings(sound, vib))
                assertTrue("Duplicate channelId: ${spec.channelId}", seenIds.add(spec.channelId))
                assertEquals(sound, spec.sound)
                assertEquals(vib, spec.vibrationEnabled)
                val expectedHigh = sound != CompletionSound.SILENT || vib
                assertEquals(expectedHigh, spec.highPriority)
            }
        }
        assertEquals(CompletionSound.entries.size * 2, seenIds.size)
    }

    @Test
    fun silentWithoutVibrationStaysVisualAndSilentWhileSilentWithVibrationRemainsHighPriority() {
        val visualSilent = AlertChannelResolver.resolve(
            AlertSettings(completionSound = CompletionSound.SILENT, vibrationEnabled = false)
        )
        assertFalse(visualSilent.highPriority)
        assertFalse(visualSilent.vibrationEnabled)
        assertEquals(CompletionSound.SILENT, visualSilent.sound)

        val silentVibrate = AlertChannelResolver.resolve(
            AlertSettings(completionSound = CompletionSound.SILENT, vibrationEnabled = true)
        )
        assertTrue(silentVibrate.highPriority)
        assertTrue(silentVibrate.vibrationEnabled)
        assertEquals(CompletionSound.SILENT, silentVibrate.sound)
    }

    @Test
    fun storedSoundParsingFallsBackSafelyToSystemDefault() {
        assertEquals(CompletionSound.GENTLE_CHIME, CompletionSound.fromStored("gentle_chime"))
        assertEquals(CompletionSound.SOFT_BELL, CompletionSound.fromStored("SOFT_BELL"))
        assertEquals(CompletionSound.SILENT, CompletionSound.fromStored("silent"))
        assertEquals(CompletionSound.SYSTEM_DEFAULT, CompletionSound.fromStored(null))
        assertEquals(CompletionSound.SYSTEM_DEFAULT, CompletionSound.fromStored("unknown_tone"))
    }

    @Test
    fun bundledSoundUrisUseStableResourceNamesNotNumericIds() {
        val pkg = "com.studytimer.app"
        assertEquals(
            "android.resource://com.studytimer.app/raw/chime_gentle",
            AlertChannelResolver.bundledSoundUriString(pkg, CompletionSound.GENTLE_CHIME),
        )
        assertEquals(
            "android.resource://com.studytimer.app/raw/bell_soft",
            AlertChannelResolver.bundledSoundUriString(pkg, CompletionSound.SOFT_BELL),
        )
        assertEquals(null, AlertChannelResolver.bundledSoundUriString(pkg, CompletionSound.SYSTEM_DEFAULT))
        assertEquals(null, AlertChannelResolver.bundledSoundUriString(pkg, CompletionSound.SILENT))
    }
}
