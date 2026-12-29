package de.healthbuddy.app

import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.food.EntryDay
import de.healthbuddy.app.sport.SameWorkout
import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.ui.dayText
import de.healthbuddy.app.ui.firstMissingMeal
import de.healthbuddy.app.ui.forDay
import de.healthbuddy.app.ui.mealInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Nachtragen für vergangene Tage. */
class EntryDayTest {
    private val today = LocalDate.of(2026, 12, 29) // Dienstag

    @Test fun tag_im_satz() {
        mapOf(
            "Gestern Abend zwei Stück Pizza" to 1L, "vorgestern 30 Minuten gelaufen" to 2L, "am Sonntag Volleyball" to 2L, "am Sonntagabend Lachs" to 2L,
            "letzten Dienstag Gym" to 7L, "Am Montag 40 Minuten Gym" to 1L,
        ).forEach { (t, n) -> assertEquals(t, today.minusDays(n), EntryDay.said(t, today)) }
        listOf("Reste von gestern", "Frühstück wie gestern", "Suppe von gestern", "Pizza Margherita", "Sonntagsbrötchen", "ein Eis am Stiel", "heute Mittag Nudeln").forEach { assertNull(it, EntryDay.said(it, today)) }
    }

    @Test fun mahlzeit_im_satz() {
        mapOf(
            "Gestern Abend Pizza" to MealType.MEAL_TYPE_DINNER, "gestern Mittag Nudeln" to MealType.MEAL_TYPE_LUNCH, "gestern früh Müsli" to MealType.MEAL_TYPE_BREAKFAST,
            "gestern Morgen Müsli" to MealType.MEAL_TYPE_BREAKFAST, "am Sonntagmorgen Ei" to MealType.MEAL_TYPE_BREAKFAST, "gestern Nachmittag Kuchen" to MealType.MEAL_TYPE_SNACK,
        ).forEach { (t, m) -> assertEquals(t, m, EntryDay.saidMeal(t)) }
        assertNull(EntryDay.saidMeal("am Sonnabend Pizza"))
    }

    @Test fun landet_beim_richtigen_tag() {
        val day = LocalDate.now().minusDays(9)
        listOf(LocalTime.of(0, 5), LocalTime.of(8, 0), LocalTime.of(23, 59)).forEach { t ->
            val at = mealInstant(day, t).atZone(ZoneId.systemDefault())
            assertEquals(day, at.toLocalDate()); assertEquals(t, at.toLocalTime())
        }
        (1..4).forEach { m -> assertEquals(day, EntryDay.of(EntryDay.usual(day, m).toEpochMilli())) }
    }

    @Test fun worte() {
        assertEquals("Heute", dayText(today, today)); assertEquals("Gestern", dayText(today.minusDays(1), today)); assertEquals("So, 27.12.", dayText(LocalDate.of(2026, 12, 27), today))
        assertEquals("Eintragen", forDay(today, "Eintragen", today)); assertEquals("Für gestern eintragen", forDay(today.minusDays(1), "Eintragen", today)); assertEquals("Für So, 27.12. eintragen", forDay(today.minusDays(2), "Eintragen", today))
    }

    @Test fun erste_fehlende_mahlzeit() {
        fun f(m: Int) = FoodEntry("", "x", 1.0, Instant.EPOCH, m, true)
        assertEquals(MealType.MEAL_TYPE_BREAKFAST, firstMissingMeal(emptyList()))
        assertEquals(MealType.MEAL_TYPE_LUNCH, firstMissingMeal(listOf(f(1), f(3))))
        assertEquals(MealType.MEAL_TYPE_SNACK, firstMissingMeal(listOf(f(1), f(2), f(3))))
    }

    /** Uhr und Handeintrag am selben Tag: überlappt es, gibt es keine zweiten kcal; sonst fragt die App bei gleicher Art nach. */
    @Test fun training_nicht_doppelt() {
        val day = LocalDate.now().minusDays(3)
        val gym = SportCatalog.byKey("gym")!!; val swim = SportCatalog.byKey("schwimmen")!!
        fun at(h: Int, m: Int) = EntryDay.at(day, LocalTime.of(h, m))
        val watch = WorkoutEntry("u", "Gym", gym.type, at(11, 10), at(11, 50), false, kcal = 240.0)
        assertEquals(watch, SameWorkout.overlap(listOf(watch), at(11, 0), at(11, 45)))
        assertNull(SameWorkout.overlap(listOf(watch), at(18, 0), at(18, 45)))
        assertNull(SameWorkout.overlap(listOf(watch), at(11, 50), at(12, 30)))
        assertNull("eigener Eintrag", SameWorkout.overlap(listOf(watch.copy(ownEntry = true)), at(11, 0), at(11, 45)))
        assertEquals(watch, SameWorkout.alike(listOf(watch), gym)); assertNull(SameWorkout.alike(listOf(watch), swim))
    }
}
