package de.healthbuddy.app

import de.healthbuddy.app.ai.NutritionTable
import de.healthbuddy.app.goal.AdaptiveTdee
import de.healthbuddy.app.goal.DailyActivity
import de.healthbuddy.app.goal.EnergyCalc
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.goal.PlanInput
import de.healthbuddy.app.goal.PlanResult
import de.healthbuddy.app.goal.Sex
import de.healthbuddy.app.goal.trendPerWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EnergyPlanTest {
    private val base = PlanInput(
        sex = Sex.MALE, age = 45, heightCm = 182.0, weightKg = 98.0,
        activity = DailyActivity.SITTING, direction = GoalDirection.LOSE, targetKg = 85.0, paceKgPerWeek = 0.5,
    )

    private fun ok(i: PlanInput) = (EnergyCalc.compute(i) as PlanResult.Ok).plan

    @Test
    fun jederProzentsatzZaehlt() {
        assertEquals(2155.4, de.healthbuddy.app.goal.dayBudget(2000, 420.0, 37), 0.001)
        assertEquals(2000.0, de.healthbuddy.app.goal.dayBudget(2000, 420.0, 0), 0.001)
        assertEquals(2420.0, de.healthbuddy.app.goal.dayBudget(2000, 420.0, 100), 0.001)
        listOf("37" to 37, " 37 % " to 37, "0" to 0, "100" to 100, "101" to null, "-5" to null, "" to null, "abc" to null)
            .forEach { (t, v) -> assertEquals(t, v, de.healthbuddy.app.goal.parseCreditPct(t)) }
    }

    @Test
    fun mifflinMatchesHandCalculation() {
        // 10*98 + 6,25*182 - 5*45 + 5 = 1897,5
        assertEquals(1898, ok(base).bmr)
        assertEquals(2750, ok(base).dailyNoSport) // 1897,5 * 1,45
    }

    @Test
    fun loseHalfKiloIs550Deficit() {
        val p = ok(base)
        assertEquals(-550, p.adjustment)
        assertEquals(2200, p.targetKcal)
        assertEquals(26, p.weeksToGoal)
        assertEquals(149, p.proteinG) // 1,8 g je kg, Basis höchstens Gewicht bei BMI 25 (82,8 kg)
    }

    @Test
    fun neverBelowFloor() {
        val small = base.copy(sex = Sex.FEMALE, heightCm = 160.0, weightKg = 70.0, targetKg = 60.0, activity = DailyActivity.LOW, paceKgPerWeek = 1.0)
        val p = ok(small)
        assertTrue(p.targetKcal >= p.floorKcal - 5)
        assertTrue(p.floorKcal >= 1200)
        assertTrue(p.paceKgPerWeek <= 0.7)
    }

    @Test
    fun paceCappedAtOnePercent() {
        val p = ok(base.copy(weightKg = 60.0, heightCm = 170.0, targetKg = 56.0, paceKgPerWeek = 1.0))
        assertTrue(p.paceKgPerWeek <= 0.6 + 1e-9)
    }

    @Test
    fun targetBelowHealthyBmiIsBlocked() {
        val r = EnergyCalc.compute(base.copy(weightKg = 60.0, heightCm = 175.0, targetKg = 55.0))
        assertTrue(r is PlanResult.Blocked)
    }

    @Test
    fun gainIsSmallSurplus() {
        val p = ok(base.copy(weightKg = 62.0, heightCm = 180.0, age = 25, direction = GoalDirection.GAIN, targetKg = 70.0, paceKgPerWeek = 0.25))
        assertEquals(280, p.adjustment)
        assertTrue(p.weeksToGoal!! in 30..34)
    }

    @Test
    fun teenager() {
        // 13-jähriger Junge, 160 cm, 50 kg, wenig aktiv: NASEM 2023 ≈ 2480 kcal
        val boy = ok(base.copy(sex = Sex.MALE, age = 13, heightCm = 160.0, weightKg = 50.0, direction = GoalDirection.LOSE, targetKg = 45.0, activity = DailyActivity.SITTING))
        assertEquals(2490, boy.targetKcal)
        assertEquals(GoalDirection.HOLD, boy.direction)  // kein Defizit im Wachstum
        val girl = ok(base.copy(sex = Sex.FEMALE, age = 13, heightCm = 158.0, weightKg = 48.0, direction = GoalDirection.GAIN, targetKg = 52.0, activity = DailyActivity.SITTING))
        assertTrue(girl.dailyNoSport in 2150..2190)
        assertTrue(girl.adjustment in 200..250)
    }

    @Test
    fun safetyBlocks() {
        assertTrue(EnergyCalc.compute(base.copy(age = 8)) is PlanResult.Blocked)
        assertTrue(EnergyCalc.compute(base.copy(weightKg = 55.0, heightCm = 180.0, targetKg = 50.0)) is PlanResult.Blocked)
        assertEquals(GoalDirection.HOLD, ok(base.copy(medicalCaution = true)).direction)
    }

    @Test
    fun katchUsedWithBodyFat() {
        val p = ok(base.copy(bodyFatPct = 30.0))
        assertTrue(p.usedKatch)
        assertEquals(1852, p.bmr) // 370 + 21,6 * 68,6
    }

    @Test
    fun adaptiveAdjustsWithinLimit() {
        val today = LocalDate.of(2026, 12, 19)
        // isst 2.200, nimmt aber nur 0,25 kg pro Woche ab -> Bedarf niedriger als gedacht
        val intake = (1..21).associate { today.minusDays(it.toLong()) to 2200.0 }
        val weights = (0..34).map { i -> today.minusDays((34 - i).toLong()) to 98.0 - i * 0.25 / 7 }
        val adj = AdaptiveTdee.evaluate(intake, weights, 2200, -550, 1900, today)
        assertNotNull(adj)
        assertEquals(2050, adj!!.newKcal) // höchstens -150 je Schritt
    }

    @Test
    fun adaptiveLeavesOnPlanUserAlone() {
        val today = LocalDate.of(2026, 12, 19)
        // isst genau das Ziel und nimmt genau 0,5 kg/Woche ab, gewogen erst ab Fensterbeginn
        val intake = (1..21).associate { today.minusDays(it.toLong()) to 2200.0 }
        val weights = (0..21).map { i -> today.minusDays((21 - i).toLong()) to 98.0 - i * 0.5 / 7 }
        assertNull(AdaptiveTdee.evaluate(intake, weights, 2200, -550, 1900, today))
    }

    @Test
    fun noDeficitWhenNeedIsAtFloor() {
        val p = ok(base.copy(sex = Sex.FEMALE, age = 80, heightCm = 150.0, weightKg = 50.0, targetKg = 46.0, activity = DailyActivity.LOW))
        assertEquals(GoalDirection.HOLD, p.direction)
        assertEquals(0, p.adjustment)
        assertTrue(p.paceKgPerWeek >= 0.0)
    }

    @Test
    fun adaptiveNeedsEnoughData() {
        val today = LocalDate.of(2026, 12, 19)
        val intake = (1..10).associate { today.minusDays(it.toLong()) to 2200.0 }
        val weights = (0..30).map { i -> today.minusDays((30 - i).toLong()) to 98.0 }
        assertNull(AdaptiveTdee.evaluate(intake, weights, 2200, -550, 1900, today))
    }

    @Test
    fun trendIsSmoothed() {
        val today = LocalDate.of(2026, 12, 19)
        val pts = (0..28).map { i -> today.minusDays((28 - i).toLong()) to 90.0 - i * 0.1 + if (i % 2 == 0) 0.6 else -0.6 }
        val t = trendPerWeek(pts, 28, today)!!
        assertTrue(t < 0)
    }

    @Test
    fun nutritionLookupPrefersLongestMatch() {
        val frisch = NutritionTable.lookup("Frischkäse")
        val kaese = NutritionTable.lookup("Käse")
        assertTrue(frisch != kaese)
        val nudel = NutritionTable.lookup("Nudelsalat")
        val salat = NutritionTable.lookup("Salat")
        assertTrue(nudel != salat)
        assertNull(NutritionTable.lookup("Reis mit Curry")?.takeIf { it == NutritionTable.lookup("Ei") })
        // Gericht aus zwei Tabellenwörtern: Modell schätzen lassen, nicht Salami-Werte nehmen
        assertNull(NutritionTable.lookup("Pizza Salami"))
        assertTrue(NutritionTable.lookup("Hüttenkäse")!!.kcal < 150)
        assertTrue(NutritionTable.lookup("Körniger Frischkäse")!!.kcal < 150)
        assertTrue(NutritionTable.lookup("Erdbeereis") != NutritionTable.lookup("Reis"))
        assertTrue(NutritionTable.lookup("Pfannkuchen") != NutritionTable.lookup("Kuchen"))
        assertEquals(NutritionTable.lookup("Reis"), NutritionTable.lookup("Basmatireis"))
        assertTrue(NutritionTable.lookup("Heiße Schokolade")!!.kcal < 150)
        assertNull(NutritionTable.lookup("Grillplatte"))
        assertNull(NutritionTable.lookup("Chicken Nuggets"))
        assertNull(NutritionTable.lookup("Griechischer Joghurt"))
        assertEquals(NutritionTable.lookup("Apfel"), NutritionTable.lookup("1 großer Apfel"))
        assertEquals(NutritionTable.lookup("Chips"), NutritionTable.lookup("Kartoffelchips"))
    }
}
