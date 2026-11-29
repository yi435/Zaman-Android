package com.studytimer.app.domain.model

enum class CompletionSound(val label: String) {
    SYSTEM_DEFAULT("Default"),
    GENTLE_CHIME("Chime"),
    SOFT_BELL("Soft Bell"),
    SILENT("Silent");

    companion object {
        fun fromStored(raw: String?): CompletionSound =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM_DEFAULT
    }
}

data class AlertSettings(
    val completionSound: CompletionSound = CompletionSound.SYSTEM_DEFAULT,
    val vibrationEnabled: Boolean = true,
)

data class NotificationChannelSpec(
    val channelId: String,
    val name: String,
    val description: String,
    val sound: CompletionSound,
    val vibrationEnabled: Boolean,
    val highPriority: Boolean,
)

/**
 * Maps each (sound, vibration) pair to an immutable, stable Android NotificationChannel ID.
 * Preserves the Slice 1 `"timer_completions"` channel ID for the default `(SYSTEM_DEFAULT, true)`
 * configuration so upgrades retain prior channel settings and user overrides.
 */
object AlertChannelResolver {
    const val DEFAULT_CHANNEL_ID = "timer_completions"

    fun resolve(settings: AlertSettings): NotificationChannelSpec {
        val vib = settings.vibrationEnabled
        val channelId = when (settings.completionSound) {
            CompletionSound.SYSTEM_DEFAULT -> if (vib) DEFAULT_CHANNEL_ID else "timer_completions_default_novib"
            CompletionSound.GENTLE_CHIME -> if (vib) "timer_completions_chime_vib" else "timer_completions_chime_novib"
            CompletionSound.SOFT_BELL -> if (vib) "timer_completions_bell_vib" else "timer_completions_bell_novib"
            CompletionSound.SILENT -> if (vib) "timer_completions_silent_vib" else "timer_completions_silent_novib"
        }
        val name = when {
            settings.completionSound == CompletionSound.SYSTEM_DEFAULT && vib ->
                "Timer Completions"
            settings.completionSound == CompletionSound.SILENT && !vib ->
                "Timer Completions (Silent)"
            else -> {
                val vibLabel = if (vib) "Vibrate" else "No Vibrate"
                "Timer Completions (${settings.completionSound.label}, $vibLabel)"
            }
        }
        val description = when {
            settings.completionSound == CompletionSound.SILENT && !vib ->
                "Visual completion alerts without sound or vibration."
            settings.completionSound == CompletionSound.SILENT ->
                "Silent completion alerts with vibration."
            vib ->
                "Completion alerts with ${settings.completionSound.label.lowercase()} sound and vibration."
            else ->
                "Completion alerts with ${settings.completionSound.label.lowercase()} sound without vibration."
        }
        val highPriority = settings.completionSound != CompletionSound.SILENT || vib
        return NotificationChannelSpec(
            channelId = channelId,
            name = name,
            description = description,
            sound = settings.completionSound,
            vibrationEnabled = vib,
            highPriority = highPriority,
        )
    }

    /**
     * Returns a stable named `android.resource://<pkg>/raw/<name>` URI string for bundled tones
     * (never numeric `R.raw.*` IDs, which AAPT can reassign across APK updates).
     */
    fun bundledSoundUriString(packageName: String, sound: CompletionSound): String? = when (sound) {
        CompletionSound.GENTLE_CHIME -> "android.resource://$packageName/raw/chime_gentle"
        CompletionSound.SOFT_BELL -> "android.resource://$packageName/raw/bell_soft"
        CompletionSound.SYSTEM_DEFAULT, CompletionSound.SILENT -> null
    }
}
