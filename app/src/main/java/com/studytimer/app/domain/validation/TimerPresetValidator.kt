package com.studytimer.app.domain.validation

import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.model.OneSessionOverride
import com.studytimer.app.domain.model.OneSessionStage
import com.studytimer.app.domain.model.TimerMode
import com.studytimer.app.domain.model.TimerPreset

sealed interface TimerConfigValidationResult {
    data class Valid(val config: TimerConfig) : TimerConfigValidationResult

    data class Invalid(
        val focusError: String? = null,
        val shortBreakError: String? = null,
        val longBreakError: String? = null,
        val intervalError: String? = null,
        val countdownError: String? = null,
    ) : TimerConfigValidationResult
}

sealed interface TimerPresetValidationResult {
    data class Valid(
        val normalizedName: String,
        val config: TimerConfig,
    ) : TimerPresetValidationResult

    data class Invalid(
        val nameError: String? = null,
        val focusError: String? = null,
        val shortBreakError: String? = null,
        val longBreakError: String? = null,
        val intervalError: String? = null,
        val countdownError: String? = null,
    ) : TimerPresetValidationResult
}

object TimerPresetValidator {
    const val MAX_PRESET_NAME_LENGTH = 40
    const val RESERVED_DEFAULT_NAME = "Default"

    const val MIN_FOCUS_MINUTES = 1
    const val MAX_FOCUS_MINUTES = 180
    const val MIN_SHORT_BREAK_MINUTES = 1
    const val MAX_SHORT_BREAK_MINUTES = 60
    const val MIN_LONG_BREAK_MINUTES = 1
    const val MAX_LONG_BREAK_MINUTES = 90
    const val MIN_LONG_BREAK_INTERVAL = 2
    const val MAX_LONG_BREAK_INTERVAL = 10
    const val MIN_COUNTDOWN_MINUTES = 1
    const val MAX_COUNTDOWN_MINUTES = 240

    fun validateConfig(
        focusMinutesText: String,
        shortBreakMinutesText: String,
        longBreakMinutesText: String,
        longBreakIntervalText: String,
        customCountdownMinutesText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
    ): TimerConfigValidationResult {
        val (focus, focusErr) = parseBoundedInt(
            focusMinutesText,
            MIN_FOCUS_MINUTES,
            MAX_FOCUS_MINUTES,
            "Focus duration",
            "min",
        )
        val (shortBreak, shortBreakErr) = parseBoundedInt(
            shortBreakMinutesText,
            MIN_SHORT_BREAK_MINUTES,
            MAX_SHORT_BREAK_MINUTES,
            "Short break",
            "min",
        )
        val (longBreak, longBreakErr) = parseBoundedInt(
            longBreakMinutesText,
            MIN_LONG_BREAK_MINUTES,
            MAX_LONG_BREAK_MINUTES,
            "Long break",
            "min",
        )
        val (interval, intervalErr) = parseBoundedInt(
            longBreakIntervalText,
            MIN_LONG_BREAK_INTERVAL,
            MAX_LONG_BREAK_INTERVAL,
            "Long-break interval",
            "sessions",
        )
        val (countdown, countdownErr) = parseBoundedInt(
            customCountdownMinutesText,
            MIN_COUNTDOWN_MINUTES,
            MAX_COUNTDOWN_MINUTES,
            "Countdown default",
            "min",
        )

        if (
            focusErr != null ||
            shortBreakErr != null ||
            longBreakErr != null ||
            intervalErr != null ||
            countdownErr != null ||
            focus == null ||
            shortBreak == null ||
            longBreak == null ||
            interval == null ||
            countdown == null
        ) {
            return TimerConfigValidationResult.Invalid(
                focusError = focusErr,
                shortBreakError = shortBreakErr,
                longBreakError = longBreakErr,
                intervalError = intervalErr,
                countdownError = countdownErr,
            )
        }

        return TimerConfigValidationResult.Valid(
            TimerConfig(
                focusMinutes = focus,
                shortBreakMinutes = shortBreak,
                longBreakMinutes = longBreak,
                longBreakInterval = interval,
                customCountdownMinutes = countdown,
                autoStartBreak = autoStartBreak,
                autoStartNextFocus = autoStartNextFocus,
            )
        )
    }

    fun validatePreset(
        rawName: String,
        focusMinutesText: String,
        shortBreakMinutesText: String,
        longBreakMinutesText: String,
        longBreakIntervalText: String,
        customCountdownMinutesText: String,
        autoStartBreak: Boolean,
        autoStartNextFocus: Boolean,
        existingPresets: List<TimerPreset>,
        excludePresetId: String? = null,
    ): TimerPresetValidationResult {
        val trimmedName = rawName.trim()
        val nameError = when {
            trimmedName.isEmpty() -> "Preset name cannot be empty."
            trimmedName.length > MAX_PRESET_NAME_LENGTH ->
                "Preset name must be $MAX_PRESET_NAME_LENGTH characters or fewer."
            trimmedName.equals(RESERVED_DEFAULT_NAME, ignoreCase = true) ->
                "\"$RESERVED_DEFAULT_NAME\" is reserved for base settings."
            existingPresets.any {
                it.id != excludePresetId && it.name.trim().equals(trimmedName, ignoreCase = true)
            } -> "A preset named \"$trimmedName\" already exists."
            else -> null
        }

        val configResult = validateConfig(
            focusMinutesText = focusMinutesText,
            shortBreakMinutesText = shortBreakMinutesText,
            longBreakMinutesText = longBreakMinutesText,
            longBreakIntervalText = longBreakIntervalText,
            customCountdownMinutesText = customCountdownMinutesText,
            autoStartBreak = autoStartBreak,
            autoStartNextFocus = autoStartNextFocus,
        )

        if (nameError != null || configResult is TimerConfigValidationResult.Invalid) {
            val inv = configResult as? TimerConfigValidationResult.Invalid
            return TimerPresetValidationResult.Invalid(
                nameError = nameError,
                focusError = inv?.focusError,
                shortBreakError = inv?.shortBreakError,
                longBreakError = inv?.longBreakError,
                intervalError = inv?.intervalError,
                countdownError = inv?.countdownError,
            )
        }

        val validConfig = (configResult as TimerConfigValidationResult.Valid).config
        return TimerPresetValidationResult.Valid(
            normalizedName = trimmedName,
            config = validConfig,
        )
    }

    private fun parseBoundedInt(
        raw: String,
        min: Int,
        max: Int,
        label: String,
        unit: String,
    ): Pair<Int?, String?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null to "Enter $label ($min–$max $unit)."
        val value = trimmed.toIntOrNull()
            ?: return null to "$label must be a whole number."
        if (value < min || value > max) {
            return null to "$label must be between $min and $max $unit."
        }
        return value to null
    }
}

/**
 * Pure Kotlin, dependency-free codec for storing [TimerPreset] lists in DataStore.
 */
object TimerPresetCodec {
    private const val VERSION_HEADER = "v1"

    fun encode(presets: List<TimerPreset>): String {
        if (presets.isEmpty()) return ""
        val sb = StringBuilder()
        sb.append(VERSION_HEADER).append('\n')
        presets.forEach { preset ->
            val c = preset.config
            sb.append(escape(preset.id)).append('\t')
                .append(escape(preset.name)).append('\t')
                .append(c.focusMinutes).append('\t')
                .append(c.shortBreakMinutes).append('\t')
                .append(c.longBreakMinutes).append('\t')
                .append(c.longBreakInterval).append('\t')
                .append(c.customCountdownMinutes).append('\t')
                .append(if (c.autoStartBreak) "1" else "0").append('\t')
                .append(if (c.autoStartNextFocus) "1" else "0")
                .append('\n')
        }
        return sb.toString()
    }

    fun decode(raw: String?): List<TimerPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        val lines = raw.lineSequence().filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty() || lines.first() != VERSION_HEADER) return emptyList()
        val result = mutableListOf<TimerPreset>()
        val seenIds = HashSet<String>()
        for (line in lines.drop(1)) {
            val parts = line.split('\t')
            if (parts.size < 9) continue
            val id = unescape(parts[0]).takeIf { it.isNotBlank() } ?: continue
            if (!seenIds.add(id)) continue
            val name = unescape(parts[1]).trim().takeIf { it.isNotEmpty() } ?: continue
            val focus = parts[2].toIntOrNull()?.coerceIn(
                TimerPresetValidator.MIN_FOCUS_MINUTES,
                TimerPresetValidator.MAX_FOCUS_MINUTES,
            ) ?: continue
            val shortBreak = parts[3].toIntOrNull()?.coerceIn(
                TimerPresetValidator.MIN_SHORT_BREAK_MINUTES,
                TimerPresetValidator.MAX_SHORT_BREAK_MINUTES,
            ) ?: continue
            val longBreak = parts[4].toIntOrNull()?.coerceIn(
                TimerPresetValidator.MIN_LONG_BREAK_MINUTES,
                TimerPresetValidator.MAX_LONG_BREAK_MINUTES,
            ) ?: continue
            val interval = parts[5].toIntOrNull()?.coerceIn(
                TimerPresetValidator.MIN_LONG_BREAK_INTERVAL,
                TimerPresetValidator.MAX_LONG_BREAK_INTERVAL,
            ) ?: continue
            val countdown = parts[6].toIntOrNull()?.coerceIn(
                TimerPresetValidator.MIN_COUNTDOWN_MINUTES,
                TimerPresetValidator.MAX_COUNTDOWN_MINUTES,
            ) ?: continue
            val autoBreak = parts[7] == "1"
            val autoFocus = parts[8] == "1"
            result += TimerPreset(
                id = id,
                name = name,
                config = TimerConfig(
                    focusMinutes = focus,
                    shortBreakMinutes = shortBreak,
                    longBreakMinutes = longBreak,
                    longBreakInterval = interval,
                    customCountdownMinutes = countdown,
                    autoStartBreak = autoBreak,
                    autoStartNextFocus = autoFocus,
                ),
            )
        }
        return result
    }

    private fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String = buildString(value.length) {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    '\\' -> append('\\')
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> append(value[i + 1])
                }
                i += 2
            } else {
                append(ch)
                i += 1
            }
        }
    }
}


/**
 * Compact pure-Kotlin serializer for persisting an active [OneSessionOverride] in Preferences
 * DataStore so a started one-session Pomodoro focus preserves its matching immediate break across
 * background process death or reboot without requiring a Room schema migration.
 */
object OneSessionOverrideCodec {
    private const val DELIM = "|"

    fun encode(override: OneSessionOverride): String {
        val c = override.config
        return listOf(
            "v1",
            override.mode.name,
            override.stage.name,
            c.focusMinutes.toString(),
            c.shortBreakMinutes.toString(),
            c.longBreakMinutes.toString(),
            c.longBreakInterval.toString(),
            c.customCountdownMinutes.toString(),
            if (c.autoStartBreak) "1" else "0",
            if (c.autoStartNextFocus) "1" else "0",
        ).joinToString(DELIM)
    }

    fun decode(raw: String?): OneSessionOverride? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(DELIM)
        if (parts.size != 10 || parts[0] != "v1") return null
        val mode = runCatching { TimerMode.valueOf(parts[1]) }.getOrNull() ?: return null
        if (mode != TimerMode.POMODORO && mode != TimerMode.CUSTOM_COUNTDOWN) return null
        val stage = runCatching { OneSessionStage.valueOf(parts[2]) }.getOrNull() ?: return null

        val focus = parts[3].toIntOrNull()?.coerceIn(
            TimerPresetValidator.MIN_FOCUS_MINUTES,
            TimerPresetValidator.MAX_FOCUS_MINUTES,
        ) ?: return null
        val shortBreak = parts[4].toIntOrNull()?.coerceIn(
            TimerPresetValidator.MIN_SHORT_BREAK_MINUTES,
            TimerPresetValidator.MAX_SHORT_BREAK_MINUTES,
        ) ?: return null
        val longBreak = parts[5].toIntOrNull()?.coerceIn(
            TimerPresetValidator.MIN_LONG_BREAK_MINUTES,
            TimerPresetValidator.MAX_LONG_BREAK_MINUTES,
        ) ?: return null
        val interval = parts[6].toIntOrNull()?.coerceIn(
            TimerPresetValidator.MIN_LONG_BREAK_INTERVAL,
            TimerPresetValidator.MAX_LONG_BREAK_INTERVAL,
        ) ?: return null
        val countdown = parts[7].toIntOrNull()?.coerceIn(
            TimerPresetValidator.MIN_COUNTDOWN_MINUTES,
            TimerPresetValidator.MAX_COUNTDOWN_MINUTES,
        ) ?: return null
        val autoBreak = parts[8] == "1"
        val autoNextFocus = parts[9] == "1"

        return OneSessionOverride(
            mode = mode,
            stage = stage,
            config = TimerConfig(
                focusMinutes = focus,
                shortBreakMinutes = shortBreak,
                longBreakMinutes = longBreak,
                longBreakInterval = interval,
                customCountdownMinutes = countdown,
                autoStartBreak = autoBreak,
                autoStartNextFocus = autoNextFocus,
            ),
        )
    }
}
