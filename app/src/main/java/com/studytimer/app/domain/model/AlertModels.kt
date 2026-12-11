package com.studytimer.app.domain.model

enum class CompletionSound(val label: String) {
    SYSTEM_DEFAULT("Phone default"),
    GENTLE_CHIME("Chime"),
    SOFT_BELL("Soft Bell"),
    CUSTOM("Custom"),
    SILENT("Silent");

    companion object {
        fun fromStored(raw: String?): CompletionSound =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM_DEFAULT
    }
}

fun shouldPlayForegroundCue(
    sound: CompletionSound,
    notificationsEnabled: Boolean,
    appInForeground: Boolean,
    phoneAllowsSound: Boolean,
): Boolean = !notificationsEnabled && appInForeground && phoneAllowsSound && sound != CompletionSound.SILENT

enum class BreakSound(val label: String) {
    DEFAULT("Same as study ends"),
    SILENT("Silent"),
    CHIME("Chime"),
    BELL("Soft bell");

    fun completionSound(default: CompletionSound): CompletionSound = when (this) {
        DEFAULT -> default
        SILENT -> CompletionSound.SILENT
        CHIME -> CompletionSound.GENTLE_CHIME
        BELL -> CompletionSound.SOFT_BELL
    }

    companion object {
        fun fromStored(value: String?, default: BreakSound): BreakSound =
            entries.firstOrNull { it.name == value } ?: default
    }
}

fun TimerPhase.isBreak(): Boolean = this == TimerPhase.SHORT_BREAK || this == TimerPhase.LONG_BREAK

fun didStartBreak(previous: ActiveTimerState, next: ActiveTimerState): Boolean =
    next.phase.isBreak() && next.status == TimerStatus.RUNNING &&
        (next.phase != previous.phase || previous.status == TimerStatus.IDLE)

data class StudyAudioSettings(
    val trackId: String? = null,
    val trackName: String? = null,
    val enabled: Boolean = false,
    val volumePercent: Int = 30,
)

data class AlertSettings(
    val completionSound: CompletionSound = CompletionSound.SYSTEM_DEFAULT,
    val vibrationEnabled: Boolean = true,
    val customSoundFileName: String? = null,
    val customSoundDisplayName: String? = null,
    val customSoundRevision: Long = 0L,
    val breakStartSound: BreakSound = BreakSound.SILENT,
    val breakEndSound: BreakSound = BreakSound.DEFAULT,
    val studyAudio: StudyAudioSettings = StudyAudioSettings(),
) {
    val hasCustomSound: Boolean
        get() = !customSoundFileName.isNullOrBlank() && customSoundRevision > 0L
}

data class NotificationChannelSpec(
    val channelId: String,
    val name: String,
    val description: String,
    val sound: CompletionSound,
    val vibrationEnabled: Boolean,
    val highPriority: Boolean,
    val customSoundFileName: String? = null,
)

/**
 * Maps each (sound, vibration) pair to an immutable, stable Android NotificationChannel ID.
 * - Preserves the Slice 1 `"timer_completions"` and all built-in channel IDs untouched so upgrades
 *   retain prior channel settings and user overrides.
 * - Uses revisioned channel IDs (`timer_completions_custom_v{rev}_vib|_novib`) for user-imported
 *   local sounds because Android NotificationChannel sounds are immutable once created.
 * - Falls back safely to `SYSTEM_DEFAULT` if `CUSTOM` is selected without an imported file so
 *   visual completion notifications never fail.
 */
object AlertChannelResolver {
    const val DEFAULT_CHANNEL_ID = "timer_completions"
    const val ONGOING_TIMER_CHANNEL_ID = "timer_ongoing_status"

    fun customChannelId(revision: Long, vibrationEnabled: Boolean): String =
        if (vibrationEnabled) {
            "timer_completions_custom_v${revision}_vib"
        } else {
            "timer_completions_custom_v${revision}_novib"
        }

    fun resolve(settings: AlertSettings): NotificationChannelSpec {
        val vib = settings.vibrationEnabled
        val effectiveSound = if (settings.completionSound == CompletionSound.CUSTOM && !settings.hasCustomSound) {
            CompletionSound.SYSTEM_DEFAULT
        } else {
            settings.completionSound
        }
        val channelId = when (effectiveSound) {
            CompletionSound.SYSTEM_DEFAULT -> if (vib) DEFAULT_CHANNEL_ID else "timer_completions_default_novib"
            CompletionSound.GENTLE_CHIME -> if (vib) "timer_completions_chime_vib" else "timer_completions_chime_novib"
            CompletionSound.SOFT_BELL -> if (vib) "timer_completions_bell_vib" else "timer_completions_bell_novib"
            CompletionSound.CUSTOM -> customChannelId(settings.customSoundRevision, vib)
            CompletionSound.SILENT -> if (vib) "timer_completions_silent_vib" else "timer_completions_silent_novib"
        }
        val customLabel = settings.customSoundDisplayName?.takeIf { it.isNotBlank() } ?: "Custom"
        val name = when {
            effectiveSound == CompletionSound.SYSTEM_DEFAULT && vib ->
                "Timer Completions"
            effectiveSound == CompletionSound.SILENT && !vib ->
                "Timer Completions (Silent)"
            effectiveSound == CompletionSound.CUSTOM -> {
                val vibLabel = if (vib) "Vibrate" else "No Vibrate"
                "Timer Completions ($customLabel, $vibLabel)"
            }
            else -> {
                val vibLabel = if (vib) "Vibrate" else "No Vibrate"
                "Timer Completions (${effectiveSound.label}, $vibLabel)"
            }
        }
        val description = when {
            effectiveSound == CompletionSound.SILENT && !vib ->
                "Visual completion alerts without sound or vibration."
            effectiveSound == CompletionSound.SILENT ->
                "Silent completion alerts with vibration."
            effectiveSound == CompletionSound.CUSTOM && vib ->
                "Completion alerts with custom sound ($customLabel) and vibration."
            effectiveSound == CompletionSound.CUSTOM ->
                "Completion alerts with custom sound ($customLabel) without vibration."
            vib ->
                "Completion alerts with ${effectiveSound.label.lowercase()} sound and vibration."
            else ->
                "Completion alerts with ${effectiveSound.label.lowercase()} sound without vibration."
        }
        val highPriority = effectiveSound != CompletionSound.SILENT || vib
        return NotificationChannelSpec(
            channelId = channelId,
            name = name,
            description = description,
            sound = effectiveSound,
            vibrationEnabled = vib,
            highPriority = highPriority,
            customSoundFileName = if (effectiveSound == CompletionSound.CUSTOM) settings.customSoundFileName else null,
        )
    }

    /**
     * Returns a stable named `android.resource://<pkg>/raw/<name>` URI string for bundled tones
     * (never numeric `R.raw.*` IDs, which AAPT can reassign across APK updates).
     */
    fun bundledSoundUriString(packageName: String, sound: CompletionSound): String? = when (sound) {
        CompletionSound.GENTLE_CHIME -> "android.resource://$packageName/raw/chime_gentle"
        CompletionSound.SOFT_BELL -> "android.resource://$packageName/raw/bell_soft"
        CompletionSound.SYSTEM_DEFAULT, CompletionSound.CUSTOM, CompletionSound.SILENT -> null
    }
}
