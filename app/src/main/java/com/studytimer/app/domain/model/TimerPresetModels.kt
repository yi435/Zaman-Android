package com.studytimer.app.domain.model

/**
 * Editable timer timing and transition configuration shared by Base Settings, named presets,
 * and bounded one-session overrides.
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

enum class OneSessionStage {
    /** Armed while IDLE or queued ahead of the next segment; not started yet. */
    ARMED,

    /** The one-session Pomodoro focus or Countdown segment is currently running or paused. */
    FOCUS_RUNNING,

    /** The one-session Pomodoro focus finished; its immediate break uses the override, then clears. */
    BREAK_QUEUED,
}

/**
 * Mode-scoped temporary timing override that applies strictly to one Countdown session or
 * one Pomodoro focus plus its immediate break, without mutating saved defaults or presets.
 */
data class OneSessionOverride(
    val mode: TimerMode,
    val config: TimerConfig,
    val stage: OneSessionStage = OneSessionStage.ARMED,
) {
    init {
        require(mode == TimerMode.POMODORO || mode == TimerMode.CUSTOM_COUNTDOWN) {
            "OneSessionOverride only supports POMODORO or CUSTOM_COUNTDOWN, got $mode"
        }
    }
}

data class TimerPreferencesSnapshot(
    val baseConfig: TimerConfig = TimerConfig.CLASSIC_DEFAULT,
    val presets: List<TimerPreset> = emptyList(),
    val activePresetId: String? = null,
    val oneSessionOverride: OneSessionOverride? = null,
    val globalAutoStartBreak: Boolean? = null,
    val globalAutoStartNextFocus: Boolean? = null,
) {
    val activePreset: TimerPreset?
        get() = activePresetId?.let { id -> presets.firstOrNull { it.id == id } }

    /** Saved persistent config (active preset or base default), ignoring any temporary override. */
    val savedConfig: TimerConfig
        get() = activePreset?.config ?: baseConfig

    /**
     * Global transition switches apply across all presets once explicitly set.
     * When null (existing upgraded users prior to touching the global switch), preserves the
     * active preset's or base config's stored flag seamlessly.
     */
    val effectiveAutoStartBreak: Boolean
        get() = globalAutoStartBreak ?: savedConfig.autoStartBreak

    val effectiveAutoStartNextFocus: Boolean
        get() = globalAutoStartNextFocus ?: savedConfig.autoStartNextFocus

    val savedPolicy: TimerPolicy
        get() = savedConfig.toPolicy().copy(
            autoStartBreak = effectiveAutoStartBreak,
            autoStartNextFocus = effectiveAutoStartNextFocus,
        )

    val hasOneSessionOverride: Boolean
        get() = oneSessionOverride != null

    fun hasOneSessionOverrideFor(mode: TimerMode): Boolean =
        oneSessionOverride?.mode == mode

    fun effectiveConfigFor(mode: TimerMode): TimerConfig {
        val raw = if (oneSessionOverride != null && oneSessionOverride.mode == mode) {
            oneSessionOverride.config
        } else {
            savedConfig
        }
        return raw.copy(
            autoStartBreak = effectiveAutoStartBreak,
            autoStartNextFocus = effectiveAutoStartNextFocus,
        )
    }

    fun effectivePolicyFor(mode: TimerMode): TimerPolicy =
        effectiveConfigFor(mode).toPolicy()

    val effectiveConfig: TimerConfig
        get() = (oneSessionOverride?.config ?: savedConfig).copy(
            autoStartBreak = effectiveAutoStartBreak,
            autoStartNextFocus = effectiveAutoStartNextFocus,
        )

    val effectivePolicy: TimerPolicy
        get() = effectiveConfig.toPolicy()

    fun withOneSessionOverride(override: OneSessionOverride?): TimerPreferencesSnapshot =
        copy(oneSessionOverride = override)
}
