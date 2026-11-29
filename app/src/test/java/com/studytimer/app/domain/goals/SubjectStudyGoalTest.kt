package com.studytimer.app.domain.goals

import com.studytimer.app.domain.model.CompletionStatus
import com.studytimer.app.domain.model.StudySession
import com.studytimer.app.domain.model.Subject
import com.studytimer.app.domain.model.TimerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class SubjectStudyGoalTest {

    private val math = Subject(id = "sub-math", name = "Mathematics", colorHex = 0xFFE0A458L, createdAtWallMs = 1_000L)
    private val phys = Subject(id = "sub-phys", name = "Physics", colorHex = 0xFF89BE97L, createdAtWallMs = 2_000L)

    private fun session(
        id: String,
        subjectId: String?,
        endedAtWallMs: Long,
        durationMs: Long,
        status: CompletionStatus = CompletionStatus.COMPLETED,
        isManual: Boolean = false,
    ): StudySession = StudySession(
        id = id,
        mode = TimerMode.STOPWATCH,
        completionStatus = status,
        startedAtWallMs = endedAtWallMs - durationMs,
        endedAtWallMs = endedAtWallMs,
        plannedDurationMs = durationMs,
        durationMs = durationMs,
        subjectId = subjectId,
        topic = null,
        notes = null,
        isManualEntry = isManual,
    )

    @Test
    fun validatorChecksBoundsBlocksDuplicateActiveGoalAndAllowsFreshGoalAfterExpiry() {
        val zone = ZoneOffset.UTC
        val activeNow = LocalDateTime.of(2026, 12, 1, 12, 0).toInstant(zone).toEpochMilli()
        val afterExpiryNow = LocalDateTime.of(2026, 12, 6, 9, 0).toInstant(zone).toEpochMilli()

        val mathGoal = SubjectStudyGoal(
            id = "g1",
            subjectId = math.id,
            targetDurationMinutes = 180,
            startDateIso = "2026-11-29", // Nov 29 .. Dec 5 inclusive
            createdAtWallMs = LocalDateTime.of(2026, 11, 29, 10, 0).toInstant(zone).toEpochMilli(),
        )

        // Valid: 5h 30m -> 330m
        val valid = SubjectStudyGoalValidator.validate(
            subjectId = phys.id,
            hoursText = "5",
            minutesText = "30",
            subjects = listOf(math, phys),
            existingGoals = listOf(mathGoal),
            nowWallMs = activeNow,
            zoneId = zone,
        ) as SubjectStudyGoalValidationResult.Valid
        assertEquals(phys.id, valid.subjectId)
        assertEquals(330, valid.targetDurationMinutes)

        // Valid: blank hours + 45m -> 45m
        val minsOnly = SubjectStudyGoalValidator.validate(
            subjectId = phys.id,
            hoursText = "",
            minutesText = "45",
            subjects = listOf(math, phys),
            existingGoals = emptyList(),
            nowWallMs = activeNow,
            zoneId = zone,
        ) as SubjectStudyGoalValidationResult.Valid
        assertEquals(45, minsOnly.targetDurationMinutes)

        // Editing existing active math goal is allowed
        val editingOwn = SubjectStudyGoalValidator.validate(
            subjectId = math.id,
            hoursText = "4",
            minutesText = "0",
            subjects = listOf(math, phys),
            existingGoals = listOf(mathGoal),
            editingGoalId = "g1",
            nowWallMs = activeNow,
            zoneId = zone,
        ) as SubjectStudyGoalValidationResult.Valid
        assertEquals(240, editingOwn.targetDurationMinutes)

        // Duplicate ACTIVE goal for math while creating new -> rejected
        val dupActive = SubjectStudyGoalValidator.validate(
            subjectId = math.id,
            hoursText = "2",
            minutesText = "0",
            subjects = listOf(math, phys),
            existingGoals = listOf(mathGoal),
            nowWallMs = activeNow,
            zoneId = zone,
        ) as SubjectStudyGoalValidationResult.Invalid
        assertNotNull(dupActive.subjectError)

        // Fresh goal for math AFTER old goal expired (Dec 6) without deleting old goal -> ALLOWED!
        val freshAfterExpiry = SubjectStudyGoalValidator.validate(
            subjectId = math.id,
            hoursText = "3",
            minutesText = "0",
            subjects = listOf(math, phys),
            existingGoals = listOf(mathGoal),
            nowWallMs = afterExpiryNow,
            zoneId = zone,
        ) as SubjectStudyGoalValidationResult.Valid
        assertEquals(math.id, freshAfterExpiry.subjectId)
        assertEquals(180, freshAfterExpiry.targetDurationMinutes)

        // Zero target, minutes >= 60, and > 168 hours -> rejected
        assertNotNull(
            (SubjectStudyGoalValidator.validate(phys.id, "0", "0", listOf(math, phys), emptyList(), nowWallMs = activeNow, zoneId = zone) as SubjectStudyGoalValidationResult.Invalid).durationError
        )
        assertNotNull(
            (SubjectStudyGoalValidator.validate(phys.id, "1", "75", listOf(math, phys), emptyList(), nowWallMs = activeNow, zoneId = zone) as SubjectStudyGoalValidationResult.Invalid).durationError
        )
        assertNotNull(
            (SubjectStudyGoalValidator.validate(phys.id, "169", "0", listOf(math, phys), emptyList(), nowWallMs = activeNow, zoneId = zone) as SubjectStudyGoalValidationResult.Invalid).durationError
        )
    }

    @Test
    fun evaluatorExcludesSameDayPastSessionsBeforeGoalCreationAndPreservesCutoffOnEdit() {
        val zone = ZoneOffset.UTC
        val startDate = LocalDate.of(2026, 11, 29)
        val createdAt = LocalDateTime.of(2026, 11, 29, 14, 0, 0).toInstant(zone).toEpochMilli()
        val nowWall = LocalDateTime.of(2026, 12, 1, 15, 0).toInstant(zone).toEpochMilli()

        val goal = SubjectStudyGoal(
            id = "g-math",
            subjectId = math.id,
            targetDurationMinutes = 120,
            startDateIso = startDate.toString(),
            createdAtWallMs = createdAt,
        )
        val orphanGoal = SubjectStudyGoal(
            id = "g-deleted",
            subjectId = "deleted-subject-id",
            targetDurationMinutes = 60,
            startDateIso = startDate.toString(),
            createdAtWallMs = createdAt,
        )

        val sameDayBeforeCreation = LocalDateTime.of(2026, 11, 29, 9, 30, 0).toInstant(zone).toEpochMilli()
        val oneMsBeforeCreation = createdAt - 1L
        val atExactCreation = createdAt
        val insideManual = LocalDateTime.of(2026, 12, 1, 10, 0).toInstant(zone).toEpochMilli()
        val insideEarly = LocalDateTime.of(2026, 12, 5, 23, 59, 0).toInstant(zone).toEpochMilli()
        val atWindowEndExclusive = LocalDateTime.of(2026, 12, 6, 0, 0, 0).toInstant(zone).toEpochMilli()

        val sessions = listOf(
            session("s-same-day-past", math.id, sameDayBeforeCreation, 45L * 60_000L), // excluded: before creation!
            session("s-1ms-before", math.id, oneMsBeforeCreation, 15L * 60_000L), // excluded: before creation!
            session("s-at-creation", math.id, atExactCreation, 20L * 60_000L), // included: exact creation time
            session("s-manual", math.id, insideManual, 40L * 60_000L, isManual = true), // included: manual
            session("s-early", math.id, insideEarly, 15L * 60_000L + 500L, status = CompletionStatus.FINISHED_EARLY), // included: early exact ms
            session("s-after", math.id, atWindowEndExclusive, 60L * 60_000L), // excluded: half-open end
            session("s-other-sub", phys.id, insideManual, 50L * 60_000L), // excluded: wrong subject
            session("s-no-sub", null, insideManual, 50L * 60_000L), // excluded: unassigned
        )

        val evaluated = SubjectStudyGoalCalculator.evaluate(
            goals = listOf(goal, orphanGoal),
            sessions = sessions,
            subjects = listOf(math, phys),
            nowWallMs = nowWall,
            zoneId = zone,
        )

        // Orphan goal safely omitted; same-day past sessions excluded!
        assertEquals(1, evaluated.size)
        val item = evaluated.single()
        val expectedLoggedMs = (20L + 40L + 15L) * 60_000L + 500L
        val expectedTargetMs = 120L * 60_000L
        assertEquals(expectedLoggedMs, item.loggedDurationMs)
        assertEquals(expectedTargetMs - expectedLoggedMs, item.remainingDurationMs)
        assertEquals(3, item.matchingSessionCount)
        assertEquals(5, item.daysRemaining)
        assertFalse(item.isGoalMet)
        assertFalse(item.isWindowExpired)
        assertEquals(LocalDate.of(2026, 12, 5), item.endDateInclusive)

        // Simulated edit preserves original startDateIso & createdAtWallMs, so same-day past work stays excluded
        val editedGoal = goal.copy(targetDurationMinutes = 90)
        assertEquals(goal.startDateIso, editedGoal.startDateIso)
        assertEquals(goal.createdAtWallMs, editedGoal.createdAtWallMs)
        val editedEval = SubjectStudyGoalCalculator.evaluate(
            goals = listOf(editedGoal),
            sessions = sessions,
            subjects = listOf(math, phys),
            nowWallMs = nowWall,
            zoneId = zone,
        ).single()
        assertEquals(expectedLoggedMs, editedEval.loggedDurationMs)
        assertEquals(90L * 60_000L - expectedLoggedMs, editedEval.remainingDurationMs)
    }

    @Test
    fun evaluatorKeepsExpiredGoalAndFreshReplacementGoalForSameSubjectIndependent() {
        val zone = ZoneOffset.UTC
        val oldCreated = LocalDateTime.of(2026, 11, 29, 10, 0).toInstant(zone).toEpochMilli()
        val oldGoal = SubjectStudyGoal(
            id = "g-old",
            subjectId = math.id,
            targetDurationMinutes = 60,
            startDateIso = "2026-11-29", // Nov 29 .. Dec 5
            createdAtWallMs = oldCreated,
        )
        val newCreated = LocalDateTime.of(2026, 12, 6, 15, 0).toInstant(zone).toEpochMilli()
        val newGoal = SubjectStudyGoal(
            id = "g-new",
            subjectId = math.id,
            targetDurationMinutes = 120,
            startDateIso = "2026-12-06", // Dec 6 .. Dec 12
            createdAtWallMs = newCreated,
        )
        val nowWall = LocalDateTime.of(2026, 12, 6, 18, 0).toInstant(zone).toEpochMilli()

        val sessions = listOf(
            session("s-old", math.id, LocalDateTime.of(2026, 12, 2, 12, 0).toInstant(zone).toEpochMilli(), 60L * 60_000L),
            session("s-dec6-morning", math.id, LocalDateTime.of(2026, 12, 6, 10, 0).toInstant(zone).toEpochMilli(), 30L * 60_000L), // before newGoal creation!
            session("s-dec6-evening", math.id, LocalDateTime.of(2026, 12, 6, 17, 0).toInstant(zone).toEpochMilli(), 25L * 60_000L),
        )

        val evaluated = SubjectStudyGoalCalculator.evaluate(
            goals = listOf(oldGoal, newGoal),
            sessions = sessions,
            subjects = listOf(math),
            nowWallMs = nowWall,
            zoneId = zone,
        )
        assertEquals(2, evaluated.size)
        // Active goal sorts before expired goal
        val activeItem = evaluated[0]
        val expiredItem = evaluated[1]
        assertEquals("g-new", activeItem.goal.id)
        assertFalse(activeItem.isWindowExpired)
        assertEquals(25L * 60_000L, activeItem.loggedDurationMs) // morning Dec 6 session excluded!
        assertEquals(95L * 60_000L, activeItem.remainingDurationMs)

        assertEquals("g-old", expiredItem.goal.id)
        assertTrue(expiredItem.isWindowExpired)
        assertTrue(expiredItem.isGoalMet)
        assertEquals(60L * 60_000L, expiredItem.loggedDurationMs)
    }

    @Test
    fun evaluatorHandlesDstWindowBoundariesGoalMetClampingAndCodecRoundTrip() {
        val zone = ZoneId.of("America/New_York")
        val startDate = LocalDate.of(2026, 3, 6)
        val createdAt = LocalDateTime.of(2026, 3, 6, 8, 0).atZone(zone).toInstant().toEpochMilli()
        val nowWall = LocalDateTime.of(2026, 3, 15, 9, 0).atZone(zone).toInstant().toEpochMilli()

        val goal = SubjectStudyGoal(
            id = "g-dst",
            subjectId = math.id,
            targetDurationMinutes = 60,
            startDateIso = startDate.toString(),
            createdAtWallMs = createdAt,
        )
        val insideDstDay = LocalDateTime.of(2026, 3, 8, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val evaluated = SubjectStudyGoalCalculator.evaluate(
            goals = listOf(goal),
            sessions = listOf(session("s-dst", math.id, insideDstDay, 90L * 60_000L)),
            subjects = listOf(math),
            nowWallMs = nowWall,
            zoneId = zone,
        ).single()

        assertTrue(evaluated.isGoalMet)
        assertEquals(0L, evaluated.remainingDurationMs)
        assertEquals(100, evaluated.percentComplete)
        assertTrue(evaluated.isWindowExpired)
        assertEquals(0, evaluated.daysRemaining)

        // Codec round-trip + corrupt line resilience
        val encoded = SubjectStudyGoalCodec.encode(listOf(goal))
        assertEquals(listOf(goal), SubjectStudyGoalCodec.decode(encoded))
        assertEquals(emptyList<SubjectStudyGoal>(), SubjectStudyGoalCodec.decode("corrupt|line\n"))
        assertEquals(emptyList<SubjectStudyGoal>(), SubjectStudyGoalCodec.decode(null))
    }
}
