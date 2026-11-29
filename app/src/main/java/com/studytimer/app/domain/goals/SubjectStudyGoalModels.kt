package com.studytimer.app.domain.goals

import com.studytimer.app.domain.model.StudySession
import com.studytimer.app.domain.model.Subject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class SubjectStudyGoal(
    val id: String,
    val subjectId: String,
    val targetDurationMinutes: Int,
    val startDateIso: String,
    val createdAtWallMs: Long,
)

data class SubjectStudyGoalProgress(
    val goal: SubjectStudyGoal,
    val subject: Subject,
    val startDate: LocalDate,
    val endDateInclusive: LocalDate,
    val windowLabel: String,
    val startedTimeLabel: String,
    val targetDurationMs: Long,
    val loggedDurationMs: Long,
    val remainingDurationMs: Long,
    val matchingSessionCount: Int,
    val progressFraction: Float,
    val percentComplete: Int,
    val isGoalMet: Boolean,
    val daysRemaining: Int,
    val isWindowExpired: Boolean,
)

sealed interface SubjectStudyGoalValidationResult {
    data class Valid(
        val subjectId: String,
        val targetDurationMinutes: Int,
    ) : SubjectStudyGoalValidationResult

    data class Invalid(
        val subjectError: String? = null,
        val durationError: String? = null,
    ) : SubjectStudyGoalValidationResult
}

object SubjectStudyGoalValidator {
    const val WINDOW_DAYS = 7L
    const val MIN_TARGET_MINUTES = 1
    const val MAX_TARGET_HOURS = 168
    const val MAX_TARGET_MINUTES = MAX_TARGET_HOURS * 60 // 7 full days = 10,080 minutes

    fun isGoalExpired(goal: SubjectStudyGoal, today: LocalDate): Boolean {
        val startDate = runCatching { LocalDate.parse(goal.startDateIso) }.getOrNull() ?: return true
        val endDateInclusive = startDate.plusDays(WINDOW_DAYS - 1L)
        return today.isAfter(endDateInclusive)
    }

    fun validate(
        subjectId: String?,
        hoursText: String,
        minutesText: String,
        subjects: List<Subject>,
        existingGoals: List<SubjectStudyGoal>,
        editingGoalId: String? = null,
        nowWallMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): SubjectStudyGoalValidationResult {
        val today = Instant.ofEpochMilli(nowWallMs).atZone(zoneId).toLocalDate()
        val chosenSubject = subjectId?.let { id -> subjects.firstOrNull { it.id == id } }
        val hasActiveDuplicate = chosenSubject != null && existingGoals.any { existing ->
            existing.subjectId == chosenSubject.id &&
                existing.id != editingGoalId &&
                !isGoalExpired(existing, today)
        }
        val subjectError = when {
            chosenSubject == null -> "Choose a subject for this goal."
            hasActiveDuplicate ->
                "An active 7-day goal for ${chosenSubject.name} already exists."
            else -> null
        }

        val hoursTrimmed = hoursText.trim()
        val minutesTrimmed = minutesText.trim()
        val parsedHours = if (hoursTrimmed.isEmpty()) 0 else hoursTrimmed.toIntOrNull()
        val parsedMinutes = if (minutesTrimmed.isEmpty()) 0 else minutesTrimmed.toIntOrNull()

        val durationError = when {
            parsedHours == null || parsedMinutes == null ->
                "Enter whole numbers for hours and minutes."
            parsedHours < 0 || parsedMinutes < 0 ->
                "Hours and minutes cannot be negative."
            parsedMinutes >= 60 ->
                "Minutes must be between 0 and 59."
            parsedHours > MAX_TARGET_HOURS ->
                "Keep a 7-day target within $MAX_TARGET_HOURS hours."
            else -> {
                val total = parsedHours * 60 + parsedMinutes
                when {
                    total < MIN_TARGET_MINUTES -> "Enter at least 1 minute."
                    total > MAX_TARGET_MINUTES -> "Keep a 7-day target within $MAX_TARGET_HOURS hours."
                    else -> null
                }
            }
        }

        if (subjectError != null || durationError != null || chosenSubject == null || parsedHours == null || parsedMinutes == null) {
            return SubjectStudyGoalValidationResult.Invalid(
                subjectError = subjectError,
                durationError = durationError,
            )
        }

        return SubjectStudyGoalValidationResult.Valid(
            subjectId = chosenSubject.id,
            targetDurationMinutes = parsedHours * 60 + parsedMinutes,
        )
    }
}

/**
 * Evaluates seven-day subject study goals against actual saved [StudySession] records using
 * local half-open calendar boundaries `[max(startDate 00:00, createdAtWallMs), startDate + 7 days)`
 * and completion-time attribution (`endedAtWallMs`), matching
 * [com.studytimer.app.domain.stats.StudyStatisticsCalculator].
 *
 * - Sessions completed before `goal.createdAtWallMs` are excluded so a fresh goal starts forward-looking.
 * - Unsaved completion drafts are never passed to or counted by this calculator.
 */
object SubjectStudyGoalCalculator {

    private val WINDOW_DATE_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.US)

    private val START_TIME_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun evaluate(
        goals: List<SubjectStudyGoal>,
        sessions: List<StudySession>,
        subjects: List<Subject>,
        nowWallMs: Long,
        zoneId: ZoneId,
    ): List<SubjectStudyGoalProgress> {
        if (goals.isEmpty()) return emptyList()
        val subjectsById = subjects.associateBy { it.id }
        val today = Instant.ofEpochMilli(nowWallMs).atZone(zoneId).toLocalDate()

        return goals.mapNotNull { goal ->
            val subject = subjectsById[goal.subjectId] ?: return@mapNotNull null
            val startDate = runCatching { LocalDate.parse(goal.startDateIso) }.getOrNull()
                ?: return@mapNotNull null
            val endDateExclusive = startDate.plusDays(SubjectStudyGoalValidator.WINDOW_DAYS)
            val endDateInclusive = endDateExclusive.minusDays(1L)

            val windowStartWallMs = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val effectiveStartWallMs = maxOf(windowStartWallMs, goal.createdAtWallMs)
            val windowEndExclusiveWallMs = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli()

            var loggedMs = 0L
            var matchCount = 0
            for (session in sessions) {
                if (
                    session.subjectId == goal.subjectId &&
                    session.endedAtWallMs >= effectiveStartWallMs &&
                    session.endedAtWallMs < windowEndExclusiveWallMs
                ) {
                    loggedMs += session.durationMs.coerceAtLeast(0L)
                    matchCount += 1
                }
            }

            val targetMs = goal.targetDurationMinutes.coerceAtLeast(1).toLong() * 60_000L
            val remainingMs = (targetMs - loggedMs).coerceAtLeast(0L)
            val fraction = (loggedMs.toDouble() / targetMs.toDouble()).toFloat().coerceIn(0f, 1f)
            val percent = ((loggedMs.toDouble() / targetMs.toDouble()) * 100.0).toInt().coerceIn(0, 100)
            val isGoalMet = loggedMs >= targetMs
            val isExpired = today.isAfter(endDateInclusive)
            val daysRemaining = if (isExpired) {
                0
            } else {
                (ChronoUnit.DAYS.between(today, endDateInclusive).coerceAtLeast(0L) + 1L)
                    .toInt()
                    .coerceAtMost(SubjectStudyGoalValidator.WINDOW_DAYS.toInt())
            }
            val windowLabel = "${startDate.format(WINDOW_DATE_FORMAT)} – ${endDateInclusive.format(WINDOW_DATE_FORMAT)}"
            val startedTimeLabel = Instant.ofEpochMilli(goal.createdAtWallMs)
                .atZone(zoneId)
                .format(START_TIME_FORMAT)

            SubjectStudyGoalProgress(
                goal = goal,
                subject = subject,
                startDate = startDate,
                endDateInclusive = endDateInclusive,
                windowLabel = windowLabel,
                startedTimeLabel = startedTimeLabel,
                targetDurationMs = targetMs,
                loggedDurationMs = loggedMs,
                remainingDurationMs = remainingMs,
                matchingSessionCount = matchCount,
                progressFraction = fraction,
                percentComplete = percent,
                isGoalMet = isGoalMet,
                daysRemaining = daysRemaining,
                isWindowExpired = isExpired,
            )
        }.sortedWith(
            compareBy<SubjectStudyGoalProgress> { it.isWindowExpired }
                .thenBy { it.isGoalMet }
                .thenByDescending { it.goal.createdAtWallMs }
        )
    }
}

/**
 * Compact pure-Kotlin serializer for persisting [SubjectStudyGoal] records in Preferences DataStore.
 */
object SubjectStudyGoalCodec {
    private const val FIELD_DELIM = "|"
    private const val ROW_DELIM = "\n"

    fun encode(goals: List<SubjectStudyGoal>): String =
        goals.joinToString(ROW_DELIM) { g ->
            listOf(
                "v1",
                g.id.replace(FIELD_DELIM, "").replace(ROW_DELIM, ""),
                g.subjectId.replace(FIELD_DELIM, "").replace(ROW_DELIM, ""),
                g.targetDurationMinutes.toString(),
                g.startDateIso,
                g.createdAtWallMs.toString(),
            ).joinToString(FIELD_DELIM)
        }

    fun decode(raw: String?): List<SubjectStudyGoal> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split(FIELD_DELIM)
            if (parts.size != 6 || parts[0] != "v1") return@mapNotNull null
            val id = parts[1].takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val subjectId = parts[2].takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val minutes = parts[3].toIntOrNull()?.takeIf {
                it in SubjectStudyGoalValidator.MIN_TARGET_MINUTES..SubjectStudyGoalValidator.MAX_TARGET_MINUTES
            } ?: return@mapNotNull null
            val startIso = parts[4].takeIf {
                runCatching { LocalDate.parse(it) }.isSuccess
            } ?: return@mapNotNull null
            val createdAt = parts[5].toLongOrNull() ?: return@mapNotNull null
            SubjectStudyGoal(
                id = id,
                subjectId = subjectId,
                targetDurationMinutes = minutes,
                startDateIso = startIso,
                createdAtWallMs = createdAt,
            )
        }.toList()
    }
}
