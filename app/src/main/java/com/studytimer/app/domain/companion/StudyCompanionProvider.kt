package com.studytimer.app.domain.companion

import com.studytimer.app.domain.model.StudySession
import com.studytimer.app.domain.model.Subject
import com.studytimer.app.domain.model.TimerConfig
import com.studytimer.app.domain.stats.StatsRange
import com.studytimer.app.domain.stats.StudyStatisticsCalculator
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class PlanBlockKind {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK,
}

data class StudyPlanBlock(
    val index: Int,
    val kind: PlanBlockKind,
    val durationMinutes: Int,
    val label: String,
    val sectionAssignment: String? = null,
)

data class StudyPlanRequest(
    val availableMinutesText: String,
    val subjectName: String? = null,
    val sectionCountText: String = "",
    val preferredConfig: TimerConfig = TimerConfig.CLASSIC_DEFAULT,
)

data class StudyPlan(
    val totalMinutes: Int,
    val totalFocusMinutes: Int,
    val totalBreakMinutes: Int,
    val focusBlockCount: Int,
    val subjectName: String?,
    val sectionCount: Int?,
    val blocks: List<StudyPlanBlock>,
    val advisoryNote: String?,
)

sealed interface StudyPlanResult {
    data class Valid(val plan: StudyPlan) : StudyPlanResult
    data class Invalid(
        val minutesError: String? = null,
        val sectionsError: String? = null,
    ) : StudyPlanResult
}

enum class CompanionGuidanceKind {
    EMPTY_HISTORY,
    RECENT_GAP,
    ACTIVE_WEEK,
}

data class CompanionSummaryRequest(
    val sessions: List<StudySession>,
    val subjects: List<Subject>,
    val nowWallMs: Long,
    val zoneId: ZoneId,
)

data class CompanionSummary(
    val guidanceKind: CompanionGuidanceKind,
    val headline: String,
    val guidanceText: String,
    val todayDurationMs: Long,
    val thisWeekDurationMs: Long,
    val thisWeekActualMinutes: Int,
    val thisWeekSessionCount: Int,
    val activeDaysThisWeek: Int,
    val averageWeekSessionMs: Long,
    val topSubjectName: String?,
    val daysSinceLastSession: Long?,
)

/**
 * Optional provider contract for Study Companion planning and history summaries.
 * Ships with [LocalStudyCompanionProvider] (100% offline, deterministic, zero network/API keys).
 */
interface StudyCompanionProvider {
    val providerName: String
    val isLocalOnly: Boolean

    fun buildStudyPlan(request: StudyPlanRequest): StudyPlanResult
    fun summarizeHistory(request: CompanionSummaryRequest): CompanionSummary
}

class LocalStudyCompanionProvider : StudyCompanionProvider {

    override val providerName: String = "Local Study Planner"
    override val isLocalOnly: Boolean = true

    override fun buildStudyPlan(request: StudyPlanRequest): StudyPlanResult {
        val minutesTrimmed = request.availableMinutesText.trim()
        val parsedMinutes = minutesTrimmed.toIntOrNull()
        val minutesError = when {
            minutesTrimmed.isEmpty() -> "Enter available study time in minutes."
            parsedMinutes == null -> "Available time must be a whole number of minutes."
            parsedMinutes < MIN_AVAILABLE_MINUTES -> "Enter at least $MIN_AVAILABLE_MINUTES minute."
            parsedMinutes > MAX_AVAILABLE_MINUTES -> "Keep a single plan to $MAX_AVAILABLE_MINUTES minutes (8 hours) or less."
            else -> null
        }

        val sectionsTrimmed = request.sectionCountText.trim()
        val parsedSections: Int? = if (sectionsTrimmed.isEmpty()) null else sectionsTrimmed.toIntOrNull()
        val sectionsError = when {
            sectionsTrimmed.isEmpty() -> null
            parsedSections == null -> "Chapters/sections must be a whole number."
            parsedSections < MIN_SECTIONS -> "Enter at least $MIN_SECTIONS section, or leave blank."
            parsedSections > MAX_SECTIONS -> "Enter $MAX_SECTIONS sections or fewer."
            else -> null
        }

        if (minutesError != null || sectionsError != null || parsedMinutes == null) {
            return StudyPlanResult.Invalid(
                minutesError = minutesError,
                sectionsError = sectionsError,
            )
        }

        val cleanSubject = request.subjectName?.trim()?.takeIf { it.isNotEmpty() }
        val cfg = request.preferredConfig
        val rawBlocks = allocateBlocks(
            availableMinutes = parsedMinutes,
            preferredFocus = cfg.focusMinutes.coerceIn(1, 90),
            preferredShortBreak = cfg.shortBreakMinutes.coerceIn(1, 30),
            preferredLongBreak = cfg.longBreakMinutes.coerceIn(1, 45),
            longBreakInterval = cfg.longBreakInterval.coerceIn(2, 10),
        )

        val focusIndices = rawBlocks.mapIndexedNotNull { idx, pair ->
            if (pair.first == PlanBlockKind.FOCUS) idx else null
        }
        val sectionAssignments = distributeSections(
            sectionCount = parsedSections,
            focusBlockCount = focusIndices.size,
        )

        var focusCounter = 0
        val labeledBlocks = rawBlocks.mapIndexed { idx, (kind, mins) ->
            when (kind) {
                PlanBlockKind.FOCUS -> {
                    val assignment = sectionAssignments.getOrNull(focusCounter)
                    focusCounter += 1
                    val baseLabel = if (cleanSubject != null) {
                        "$cleanSubject • Focus $focusCounter"
                    } else {
                        "Focus $focusCounter"
                    }
                    StudyPlanBlock(
                        index = idx + 1,
                        kind = PlanBlockKind.FOCUS,
                        durationMinutes = mins,
                        label = baseLabel,
                        sectionAssignment = assignment,
                    )
                }

                PlanBlockKind.SHORT_BREAK -> StudyPlanBlock(
                    index = idx + 1,
                    kind = PlanBlockKind.SHORT_BREAK,
                    durationMinutes = mins,
                    label = "Short Break",
                )

                PlanBlockKind.LONG_BREAK -> StudyPlanBlock(
                    index = idx + 1,
                    kind = PlanBlockKind.LONG_BREAK,
                    durationMinutes = mins,
                    label = "Long Break",
                )
            }
        }

        val totalFocus = labeledBlocks.filter { it.kind == PlanBlockKind.FOCUS }.sumOf { it.durationMinutes }
        val totalBreak = labeledBlocks.filter { it.kind != PlanBlockKind.FOCUS }.sumOf { it.durationMinutes }
        val advisory = when {
            parsedMinutes < 10 ->
                "Short sprint: one uninterrupted focus block fits this window best."
            parsedMinutes >= 180 ->
                "Long session: scheduled breaks help keep focus steady across the block."
            parsedSections != null && parsedSections > focusCounter * 3 ->
                "High chapter count for this window—consider reviewing key summaries first."
            else -> null
        }

        return StudyPlanResult.Valid(
            StudyPlan(
                totalMinutes = totalFocus + totalBreak,
                totalFocusMinutes = totalFocus,
                totalBreakMinutes = totalBreak,
                focusBlockCount = focusCounter,
                subjectName = cleanSubject,
                sectionCount = parsedSections,
                blocks = labeledBlocks,
                advisoryNote = advisory,
            )
        )
    }

    override fun summarizeHistory(request: CompanionSummaryRequest): CompanionSummary {
        val todayStats = StudyStatisticsCalculator.calculate(
            sessions = request.sessions,
            subjects = request.subjects,
            range = StatsRange.TODAY,
            nowWallMs = request.nowWallMs,
            zoneId = request.zoneId,
        )
        val weekStats = StudyStatisticsCalculator.calculate(
            sessions = request.sessions,
            subjects = request.subjects,
            range = StatsRange.THIS_WEEK,
            nowWallMs = request.nowWallMs,
            zoneId = request.zoneId,
        )

        val todayDate = Instant.ofEpochMilli(request.nowWallMs).atZone(request.zoneId).toLocalDate()
        val latestSession = request.sessions.maxByOrNull { it.endedAtWallMs }
        val daysSinceLast: Long? = latestSession?.let { latest ->
            val latestDate = Instant.ofEpochMilli(latest.endedAtWallMs).atZone(request.zoneId).toLocalDate()
            ChronoUnit.DAYS.between(latestDate, todayDate).coerceAtLeast(0L)
        }
        val activeDaysThisWeek = weekStats.dailyBuckets.count { it.totalDurationMs > 0L }
        val topSubjectName = weekStats.subjectBreakdown.firstOrNull()?.subjectName

        val (kind, headline, guidance) = when {
            request.sessions.isEmpty() -> Triple(
                CompanionGuidanceKind.EMPTY_HISTORY,
                "No study sessions recorded yet",
                "Start a single 25-minute block on Focus or build a shorter local plan below to establish your baseline.",
            )

            daysSinceLast != null && daysSinceLast >= GAP_THRESHOLD_DAYS -> Triple(
                CompanionGuidanceKind.RECENT_GAP,
                "Welcome back after a $daysSinceLast-day break",
                "Restart with one manageable 15–25 minute block to rebuild momentum without overcommitting.",
            )

            weekStats.savedSessionCount == 0 -> Triple(
                CompanionGuidanceKind.RECENT_GAP,
                "Fresh week ahead",
                "You have past sessions saved, but none logged this week yet. One short focus block gets the week underway.",
            )

            else -> {
                val weekLabel = formatMinutesReadable(weekStats.thisWeekActualMinutes, weekStats.totalDurationMs)
                val dayWord = if (activeDaysThisWeek == 1) "day" else "days"
                val head = "$weekLabel logged across $activeDaysThisWeek $dayWord this week"
                val tip = buildString {
                    if (topSubjectName != null && topSubjectName != StudyStatisticsCalculator.UNASSIGNED_SUBJECT_NAME) {
                        append("Most time this week went to $topSubjectName. ")
                    }
                    if (todayStats.savedSessionCount == 0) {
                        append("Nothing logged today yet—plan a focused block below or tap Focus to begin.")
                    } else {
                        val avgMin = (weekStats.averageSessionDurationMs / 60_000L).toInt()
                        if (avgMin > 0) {
                            append("Your weekly average is ${avgMin}m per saved session. Keep breaks consistent between blocks.")
                        } else {
                            append("You have already logged study time today—keep your pace sustainable.")
                        }
                    }
                }
                Triple(CompanionGuidanceKind.ACTIVE_WEEK, head, tip)
            }
        }

        return CompanionSummary(
            guidanceKind = kind,
            headline = headline,
            guidanceText = guidance,
            todayDurationMs = todayStats.totalDurationMs,
            thisWeekDurationMs = weekStats.totalDurationMs,
            thisWeekActualMinutes = weekStats.thisWeekActualMinutes,
            thisWeekSessionCount = weekStats.savedSessionCount,
            activeDaysThisWeek = activeDaysThisWeek,
            averageWeekSessionMs = weekStats.averageSessionDurationMs,
            topSubjectName = topSubjectName,
            daysSinceLastSession = daysSinceLast,
        )
    }

    /**
     * Allocates alternating focus and break blocks whose durations sum strictly to [availableMinutes]
     * and that always begin and end with a [PlanBlockKind.FOCUS] block.
     */
    private fun allocateBlocks(
        availableMinutes: Int,
        preferredFocus: Int,
        preferredShortBreak: Int,
        preferredLongBreak: Int,
        longBreakInterval: Int,
    ): List<Pair<PlanBlockKind, Int>> {
        val minFollowUpFocus = minOf(10, preferredFocus).coerceAtLeast(if (preferredFocus >= 5) 5 else 1)

        // Single uninterrupted block when budget is too small to split sensibly.
        if (availableMinutes <= preferredFocus || availableMinutes < preferredFocus + preferredShortBreak + minFollowUpFocus) {
            return listOf(PlanBlockKind.FOCUS to availableMinutes)
        }

        val blocks = mutableListOf<Pair<PlanBlockKind, Int>>()
        var remaining = availableMinutes
        var completedFocusBlocks = 0

        while (remaining > 0) {
            val focusDuration = minOf(preferredFocus, remaining)
            blocks += PlanBlockKind.FOCUS to focusDuration
            remaining -= focusDuration
            completedFocusBlocks += 1

            if (remaining <= 0) break

            val wantLongBreak = completedFocusBlocks % longBreakInterval == 0
            val candidateBreakKind = if (wantLongBreak) PlanBlockKind.LONG_BREAK else PlanBlockKind.SHORT_BREAK
            val candidateBreakDuration = if (wantLongBreak) preferredLongBreak else preferredShortBreak

            val (breakKind, breakDuration) = when {
                remaining >= candidateBreakDuration + minFollowUpFocus ->
                    candidateBreakKind to candidateBreakDuration
                wantLongBreak && remaining >= preferredShortBreak + minFollowUpFocus ->
                    PlanBlockKind.SHORT_BREAK to preferredShortBreak
                else -> {
                    // Remaining time cannot accommodate a break plus a meaningful final focus block:
                    // absorb the small remainder into the last focus block so total == availableMinutes.
                    val last = blocks.removeAt(blocks.lastIndex)
                    blocks += last.first to (last.second + remaining)
                    remaining = 0
                    break
                }
            }

            blocks += breakKind to breakDuration
            remaining -= breakDuration
        }

        return blocks
    }

    private fun distributeSections(
        sectionCount: Int?,
        focusBlockCount: Int,
    ): List<String> {
        if (sectionCount == null || sectionCount <= 0 || focusBlockCount <= 0) return emptyList()

        if (sectionCount >= focusBlockCount) {
            // Distribute sections evenly across focus blocks (earlier blocks get at most +1 section).
            val base = sectionCount / focusBlockCount
            val extra = sectionCount % focusBlockCount
            val assignments = mutableListOf<String>()
            var current = 1
            for (i in 0 until focusBlockCount) {
                val countForBlock = base + if (i < extra) 1 else 0
                val end = current + countForBlock - 1
                assignments += if (current == end) {
                    "Section $current"
                } else {
                    "Sections $current–$end"
                }
                current = end + 1
            }
            return assignments
        } else {
            // Fewer sections than focus blocks: spread each section across consecutive blocks.
            val baseBlocks = focusBlockCount / sectionCount
            val extraBlocks = focusBlockCount % sectionCount
            val assignments = mutableListOf<String>()
            for (section in 1..sectionCount) {
                val parts = baseBlocks + if (section <= extraBlocks) 1 else 0
                for (part in 1..parts) {
                    assignments += if (parts == 1) {
                        "Section $section"
                    } else {
                        "Section $section (Part $part/$parts)"
                    }
                }
            }
            return assignments
        }
    }

    private fun formatMinutesReadable(wholeMinutes: Int, totalDurationMs: Long): String {
        if (wholeMinutes <= 0 && totalDurationMs > 0L) {
            return "${(totalDurationMs / 1000L).coerceAtLeast(1L)}s"
        }
        val hours = wholeMinutes / 60
        val mins = wholeMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    companion object {
        const val MIN_AVAILABLE_MINUTES = 1
        const val MAX_AVAILABLE_MINUTES = 480
        const val MIN_SECTIONS = 1
        const val MAX_SECTIONS = 50
        const val GAP_THRESHOLD_DAYS = 3L
    }
}
