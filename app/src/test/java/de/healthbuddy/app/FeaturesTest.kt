package de.healthbuddy.app

import de.healthbuddy.app.analysis.Fasting
import de.healthbuddy.app.analysis.FastingPhase
import de.healthbuddy.app.analysis.TrendAnalysis
import de.healthbuddy.app.coach.Menu
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Recipe
import de.healthbuddy.app.food.RecipeItem
import de.healthbuddy.app.food.Recipes
import de.healthbuddy.app.food.Suggest
import de.healthbuddy.app.goal.GoalDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class FeaturesTest {
    private val today = LocalDate.of(2026, 12, 21)

    @Test fun bedarf_und_prognose() {
        // 0,5 kg pro Woche weniger bei 2.200 kcal Essen → Bedarf ≈ 2.200 + 0,0714 × 7.700 ≈ 2.750
        val w = (0..40).map { today.minusDays((40 - it).toLong()) to 95.0 - it * 0.5 / 7 + if (it % 2 == 0) 0.4 else -0.4 }
        val intake = (1..28).associate { today.minusDays(it.toLong()) to 2200.0 }
        val r = TrendAnalysis.build(w, intake, emptyMap(), 2200, -500, 85.0, GoalDirection.LOSE, today)!!
        assertEquals(-0.5, r.perWeek!!, 0.08)
        assertEquals(2750.0, r.tdee!!.toDouble(), 120.0)
        assertNotNull(r.forecast)
        assertTrue(r.earliest!! <= r.forecast!! && r.forecast!! <= r.latest!!)
        // geglättet schwankt die Linie viel weniger als die Waage
        val trend = r.points.map { it.trend }.zipWithNext { a, b -> kotlin.math.abs(a - b) }.max()
        assertTrue(trend < 0.4)
        assertEquals(today, r.points.last().date)
    }

    @Test fun prognose_ohne_tempo() {
        val w = (0..20).map { today.minusDays((20 - it).toLong()) to 90.0 + if (it % 2 == 0) 0.3 else -0.3 }
        val r = TrendAnalysis.build(w, emptyMap(), emptyMap(), 2000, -500, 85.0, GoalDirection.LOSE, today)!!
        assertNull(r.forecast)
        assertTrue(r.stalled)
        assertNull(r.tdee)
    }

    private val chili = Recipe(1, "Chili con Carne", 4.0, listOf(RecipeItem("Hack", 500.0, 1200.0, 100.0), RecipeItem("Bohnen", 250.0, 400.0, 20.0)))

    @Test fun rezepte() {
        assertEquals(400.0, chili.kcalPerPortion, 0.01)
        assertEquals("Chili con Carne (1½ Portionen)", chili.template(1.5).name)
        assertEquals(600.0, chili.template(1.5).kcal, 0.01)
        assertEquals(1.0, Recipes.match("eine Portion Chili", listOf(chili))!!.second, 0.0)
        assertEquals(1.5, Recipes.match("Anderthalb Portionen Chili con Carne", listOf(chili))!!.second, 0.0)
        assertEquals(2.0, Recipes.match("zwei Teller Chili", listOf(chili))!!.second, 0.0)
        assertEquals(0.5, Recipes.match("eine halbe Portion Chili.", listOf(chili))!!.second, 0.0)
        assertNotNull(Recipes.match("Chili con Carne", listOf(chili)))
        assertNull(Recipes.match("Chili mit Reis und Salat", listOf(chili)))
        assertNull(Recipes.match("2 Brötchen mit Salami", listOf(chili)))
        val back = Recipes.fromJson(Recipes.toJson(listOf(chili)))
        assertEquals(chili, back.first().copy(emoji = chili.emoji))
    }

    @Test fun was_esse_ich_noch() {
        val own = listOf(FoodTemplate("Pizza Salami", 900.0, 35.0), FoodTemplate("Skyr", 130.0, 22.0))
        val s = Suggest.suggest(500.0, 40.0, own, listOf(chili), gain = false)
        assertTrue(s.isNotEmpty())
        assertTrue(s.all { it.template.kcal <= 500 * 1.05 + 20 })
        assertFalse(s.any { it.template.name == "Pizza Salami" })
        assertEquals("deine", s.first().from)
    }

    @Test fun fasten() {
        val now = Instant.parse("2026-12-21T12:00:00Z")
        val st = Fasting.state(listOf(now.minus(Duration.ofHours(20)), now.minus(Duration.ofMinutes(13 * 60 + 5))), 16, now)!!
        assertEquals("13:05", st.clock)
        assertEquals(FastingPhase.FAT, st.phase)
        assertFalse(st.done)
        assertNull(Fasting.state(listOf(now.minus(Duration.ofHours(50))), 16, now))
    }

    @Test fun speisekarte_lesen() {
        val json = """Hier: ```json
            {"dishes":[{"name":"Hähnchen mit Gemüse","kcal":520,"protein":48,"fit":2,"tip":"Soße extra"},
            {"name":"Carbonara","kcal":980,"protein":32,"fit":0,"tip":"teilen"},{"name":"","kcal":0}]}```"""
        val d = Menu.sorted(Menu.parse(json))
        assertEquals(2, d.size)
        assertEquals("Hähnchen mit Gemüse", d.first().name)
    }
}
