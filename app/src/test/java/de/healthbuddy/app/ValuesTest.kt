package de.healthbuddy.app

import androidx.health.connect.client.records.SleepSessionRecord
import de.healthbuddy.app.food.AmountEdit
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.Recipe
import de.healthbuddy.app.food.RecipeItem
import de.healthbuddy.app.sport.SameWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Werte, die im Test auf dem Gerät doppelt, zu klein oder verschwunden waren. */
class ValuesTest {
    private val soup = Recipe(1, "Linsensuppe", 4.0, listOf(RecipeItem("Linsen", 400.0, 1200.0, 96.0, 200.0, 8.0), RecipeItem("Wurst", 200.0, 400.0, 24.0, 4.0, 32.0)))

    @Test fun rezept_portionen_zaehlen_genau_einmal() {
        val a = Amounts(soup.template(1.5))
        assertEquals("Linsensuppe", a.base); assertEquals(1.5, a.count, 0.0); assertEquals(600.0, a.food.kcal, 0.01)
        assertEquals(400.0, a.with(1.0).kcal, 0.01); assertEquals("Linsensuppe", a.with(1.0).name)
        val two = Amounts(a.with(2.0)); assertEquals(800.0, two.food.kcal, 0.01); assertEquals("2 Portionen", two.text)
        listOf(0.5, 1.0, 2.0, 2.5).forEach { n -> assertEquals(n, Amounts(soup.template(n)).count, 0.0) }
    }

    @Test fun andere_klammern_bleiben_im_namen() {
        assertEquals("Eintopf (scharf)", AmountEdit.split("Eintopf (scharf)").base)
        assertNull(AmountEdit.split("Eintopf (Portion)").number)
    }

    private fun at(min: Long) = Instant.parse("2026-12-28T17:00:00Z").plusSeconds(min * 60)
    private fun run(a: Long, b: Long) = WorkoutEntry("r", "Laufen", 56, at(a), at(b), ownEntry = false)

    @Test fun kurze_ueberschneidung_sind_zwei_trainings() {
        assertFalse(SameWorkout.twice(at(0), at(45), at(40), at(100)))
        assertFalse(SameWorkout.twice(at(0), at(45), at(45), at(100)))
        assertTrue(SameWorkout.twice(at(0), at(45), at(2), at(50)))
        assertTrue("kurzes in langem", SameWorkout.twice(at(0), at(60), at(10), at(30)))
    }

    @Test fun weiteres_training_kommt_neben_das_andere() {
        val there = listOf(run(0, 45), run(50, 80))
        assertEquals("nach dem letzten", at(80), SameWorkout.free(there, at(10), 60, at(-600), at(600)))
        assertEquals("passt in die Lücke", at(45), SameWorkout.free(there, at(10), 5, at(-600), at(600)))
        assertEquals("davor, wenn danach kein Platz ist", at(-60), SameWorkout.free(there, at(10), 60, at(-600), at(90)))
        assertNull(SameWorkout.free(there, at(10), 60, at(0), at(90)))
    }

    @Test fun schlaf_ohne_wachzeiten() {
        val s = listOf(Triple(at(0), at(20), SleepSessionRecord.STAGE_TYPE_AWAKE), Triple(at(20), at(300), SleepSessionRecord.STAGE_TYPE_LIGHT), Triple(at(300), at(310), SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED), Triple(at(310), at(400), SleepSessionRecord.STAGE_TYPE_DEEP))
        assertEquals(370L, asleepMinutes(at(0), at(400), s)); assertEquals(400L, asleepMinutes(at(0), at(400), emptyList()))
    }
}
