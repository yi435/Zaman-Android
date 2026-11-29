package com.studytimer.app.domain.model

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System");

    fun resolvesToDark(isSystemInDarkTheme: Boolean): Boolean = when (this) {
        DARK -> true
        LIGHT -> false
        SYSTEM -> isSystemInDarkTheme
    }

    companion object {
        fun fromStored(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DARK
    }
}

enum class AccentPalette(val label: String) {
    INDIGO("Indigo"),
    EMERALD("Emerald"),
    AMBER("Amber"),
    ROSE("Rose");

    companion object {
        fun fromStored(raw: String?): AccentPalette =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INDIGO
    }
}

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.INDIGO,
    val keepScreenOnWhileRunning: Boolean = false,
)

/**
 * Pure decision rule for Activity `FLAG_KEEP_SCREEN_ON`.
 * Keeps the screen awake strictly while enabled, actively running, and foregrounded.
 */
fun shouldKeepScreenOn(
    keepScreenOnEnabled: Boolean,
    timerStatus: TimerStatus,
    isUiForegrounded: Boolean,
): Boolean = keepScreenOnEnabled && timerStatus == TimerStatus.RUNNING && isUiForegrounded
