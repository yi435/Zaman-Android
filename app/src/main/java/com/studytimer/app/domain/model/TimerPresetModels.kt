package com.studytimer.app.domain.model

/**
 * Editable timer timing and transition configuration shared by Base Settings, named presets,
 * and optional in-memory one-session overrides.
 */
data class TimerConfig(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val longBreakInterval: Int = 4,
    val customCountdownMinutes: Int = 30,
    val autoStartBreak: Boolean = false,
    val autoStartNextFocus: Boolean = false,
) {
    fun toPolicy(): TimerPolicy = TimerPolicy(
        focusDurationMs = focusMinutes * 60_000L,
        shortBreakDurationMs = shortBreakMinutes * 60_000L,
        longBreakDurationMs = longBreakMinutes * 60_000L,
        longBreakInterval = longBreakInterval,
        customCountdownDurationMs = customCountdownMinutes * 60_000L,
        autoStartBreak = autoStartBreak,
        autoStartNextFocus = autoStartNextFocus,
    )

    fun summaryText(): String =
        "$focusMinutes/$shortBreakMinutes/$longBreakMinutes min • every $longBreakInterval • ${customCountdownMinutes}m countdown"

    companion object {
        val CLASSIC_DEFAULT = TimerConfig()
    }
}

data class TimerPreset(
    val id: String,
    val name: String,
    val config: TimerConfig,
)

data class TimerPreferencesSnapshot(
    val baseConfig: TimerConfig = TimerConfig.CLASSIC_DEFAULT,
    val presets: List<TimerPreset> = emptyList(),
    val activePresetId: String? = null,
    val oneSessionOverride: TimerConfig? = null,
) {
    val activePreset: TimerPreset?
        get() = activePresetId?.let { id -> presets.firstOrNull { it.id == id } }

    val hasOneSessionOverride: Boolean
        get() = oneSessionOverride != null

    val effectiveConfig: TimerConfig
        get() = oneSessionOverride ?: activePreset?.config ?: baseConfig

    val effectivePolicy: TimerPolicy
        get() = effectiveConfig.toPolicy()

    fun withOneSessionOverride(override: TimerConfig?): TimerPreferencesSnapshot =
        copy(oneSessionOverride = override)
}
