package com.studytimer.app.domain.stats

import com.studytimer.app.domain.model.StudySession
import com.studytimer.app.domain.model.TimerMode

enum class HistoryModeFilter(val label: String) {
    ALL("All"),
    FOCUS("Focus"),
    POMODORO("Pomodoro"),
    COUNTDOWN("Countdown"),
    MANUAL("Manual"),
}

/**
 * Pure Kotlin session source/mode badge labeling and history filtering.
 * Keeps manual entries distinct from timed Countdown sessions.
 */
object HistorySessionFilter {

    fun badgeLabelFor(session: StudySession): String = when {
        session.isManualEntry -> "Manual"
        session.mode == TimerMode.STOPWATCH -> "Focus"
        session.mode == TimerMode.POMODORO -> "Pomodoro"
        session.mode == TimerMode.CUSTOM_COUNTDOWN -> "Countdown"
        else -> "Focus"
    }

    fun filter(
        sessions: List<StudySession>,
        modeFilter: HistoryModeFilter,
    ): List<StudySession> = when (modeFilter) {
        HistoryModeFilter.ALL -> sessions
        HistoryModeFilter.FOCUS -> sessions.filter { !it.isManualEntry && it.mode == TimerMode.STOPWATCH }
        HistoryModeFilter.POMODORO -> sessions.filter { !it.isManualEntry && it.mode == TimerMode.POMODORO }
        HistoryModeFilter.COUNTDOWN -> sessions.filter { !it.isManualEntry && it.mode == TimerMode.CUSTOM_COUNTDOWN }
        HistoryModeFilter.MANUAL -> sessions.filter { it.isManualEntry }
    }
}
