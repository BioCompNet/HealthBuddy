package de.healthbuddy.app

import de.healthbuddy.app.motivation.DayMark
import de.healthbuddy.app.motivation.computeMilestone
import de.healthbuddy.app.motivation.computeStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class MotivationTest {
    private val today = LocalDate.of(2026, 12, 19) // Samstag

    @Test
    fun jokerBridgesOnePause() {
        val logged = (0L..9L).map { today.minusDays(it) }.filter { it != today.minusDays(3) }.toSet()
        val s = computeStreak(logged, today)
        assertEquals(9, s.days)
        assertEquals(0, s.jokersLeft)
        assertEquals(DayMark.JOKER, s.week.first { it.first == today.minusDays(3) }.second)
    }

    @Test
    fun twoPausesInOneWeekEndStreak() {
        val logged = setOf(today, today.minusDays(1), today.minusDays(3), today.minusDays(5))
        assertEquals(3, computeStreak(logged, today).days)
    }

    @Test
    fun openTodayDoesNotBreakStreak() {
        val logged = setOf(today.minusDays(1), today.minusDays(2))
        val s = computeStreak(logged, today)
        assertEquals(2, s.days)
        assertEquals(DayMark.TODAY_OPEN, s.week.first { it.first == today }.second)
    }

    @Test
    fun milestoneProgress() {
        val w = listOf(WeightPoint(Instant.now(), 86.6))
        val m = computeMilestone(96.0, w, -0.84)!!
        assertEquals(10, m.nextKg)
        assertEquals(8, m.reachedKg)
        assertEquals(0.6, m.remainingKg, 1e-9)
        assertEquals(5, m.etaDays)
        assertNull(computeMilestone(0.0, w, null))
    }

    @Test
    fun gainMilestoneCountsUp() {
        val w = listOf(WeightPoint(Instant.now(), 64.5))
        val m = computeMilestone(62.0, w, 0.2, de.healthbuddy.app.goal.GoalDirection.GAIN)!!
        assertEquals(2, m.reachedKg)
        assertEquals(3, m.nextKg)
        assertEquals("+", m.sign)
        assertNull(computeMilestone(62.0, w, 0.2, de.healthbuddy.app.goal.GoalDirection.HOLD))
    }

    @Test
    fun welcomeBackAfterPause() {
        assertEquals(true, de.healthbuddy.app.motivation.isWelcomeBack(setOf(today.minusDays(4)), today))
        assertEquals(false, de.healthbuddy.app.motivation.isWelcomeBack(setOf(today.minusDays(1)), today))
    }
}
