package de.healthbuddy.app

import de.healthbuddy.app.ai.FoodAi
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.food.Basket
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.Dish
import de.healthbuddy.app.food.Dishes
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.FoodTemplates
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.OwnFoods
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** „Meine Gerichte“, Sammeln und Erkennen beim Sagen. Alle Werte sind erfunden. */
class DishesTest {
    private val day = 86_400_000L
    private val t0 = 1_700_000_000_000L
    private fun eaten(name: String, kcal: Double, at: Long) = FoodEntry("x", name, kcal, Instant.ofEpochMilli(at), 1, true, 10.0)

    @Test fun nichts_faellt_heraus() {
        val old = Dishes.merge(emptyList(), listOf(eaten("Linsensuppe", 390.0, t0)))
        val many = (1..60).map { eaten("Gericht $it", 100.0 + it, t0 + it * day) }
        val all = Dishes.merge(old, many)
        assertEquals(61, all.size)
        assertEquals("Linsensuppe", Dishes.find(all, "lins", Dishes.Sort.NAME).single().food.name)
        assertEquals("vor 8 Wo.", Dishes.ago(t0, t0 + 59 * day))
        assertNull(Dishes.ago(t0, t0 + 3 * day))
    }

    @Test fun mehrfaches_einlesen_zaehlt_nicht_doppelt() {
        val e = listOf(eaten("Käsebrot, 1 Stück", 280.0, t0), eaten("Käsebrot, 2 Stück", 560.0, t0 + day))
        val once = Dishes.merge(emptyList(), e)
        assertEquals(once, Dishes.merge(once, e))
        assertEquals(2, once.single().food.count)
        assertEquals("Käsebrot, 2 Stück", once.single().food.name)
        assertEquals(3, Dishes.merge(once, e + eaten("Käsebrot", 280.0, t0 + 2 * day)).single().food.count)
    }

    @Test fun entferntes_kommt_erst_beim_naechsten_essen_wieder() {
        val e = listOf(eaten("Tippfehlr", 100.0, t0))
        val gone = Dishes.forget(Dishes.merge(emptyList(), e), "tippfehlr")
        assertTrue(Dishes.visible(Dishes.merge(gone, e)).isEmpty())
        assertEquals(1, Dishes.visible(Dishes.merge(gone, e + eaten("Tippfehlr", 100.0, t0 + day))).size)
        assertEquals(gone, Dishes.fromJson(Dishes.toJson(gone)))
    }

    @Test fun kurze_liste_favoriten_zuerst_ohne_doppelte() {
        val fav = FoodTemplate("Skyr mit Beeren", 210.0)
        val all = listOf(Dish(fav, t0), Dish(FoodTemplate("Suppe", 300.0, count = 5), t0), Dish(FoodTemplate("Toast", 90.0), t0))
        assertEquals(listOf("Skyr mit Beeren", "Toast", "Suppe"), Dishes.short(listOf(fav), listOf(FoodTemplate("Toast", 90.0)), all).map { it.name })
    }

    @Test fun gescanntes_kommt_schnell_in_die_kurze_liste() {
        val now = t0 + 2 * day
        val all = listOf(Dish(FoodTemplate("Bio Gouda, 40 g", 140.0), t0), Dish(FoodTemplate("Alter Käse, 40 g", 160.0), t0 - 60 * day)) + (1..8).map { Dish(FoodTemplate("Oft $it", 100.0, count = 9), t0) }
        val r = Dishes.short(emptyList(), all.drop(2).map { it.food }, all, own = setOf("bio gouda", "alter käse"), now = now).map { it.name }
        assertEquals(listOf("Bio Gouda, 40 g", "Oft 1", "Oft 2", "Oft 3", "Oft 4"), r)
    }

    @Test fun sicherung_fuehrt_gerichte_zusammen() {
        val here = Dishes.toJson(listOf(Dish(FoodTemplate("Suppe, 2 Teller", 600.0), t0)))
        val file = Dishes.toJson(listOf(Dish(FoodTemplate("suppe", 300.0), t0), Dish(FoodTemplate("Auflauf", 620.0), t0)))
        val saved = DataBackup.parse(DataBackup.toJson(mapOf("healthbuddy" to mapOf("dishes" to file, "basket" to "x", "dishes_scanned" to true)), null)).prefs.getJSONObject("healthbuddy")
        val merged = DataBackup.mergePrefs(mapOf("dishes" to here), saved)
        assertEquals(setOf("dishes"), merged.keys)
        assertEquals(listOf("Suppe, 2 Teller", "Auflauf"), JSONArray(merged["dishes"] as String).let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("name") } })
    }

    // ---- Sammeln ----

    @Test fun sammeln_und_am_ende_eintragen() {
        val b = Basket().add(listOf(BasketItem(FoodTemplate("Brötchen, 2 Stück", 270.0))), 1, t0)
            .add(listOf(BasketItem(FoodTemplate("Cappuccino", 90.0, 5.0), guessed = true)), 2, t0 + 5000)
        assertEquals(360.0, b.kcal, 0.0)
        assertTrue("brötchen" in b.keys)
        assertEquals(listOf(1, 1), b.entries().map { it.mealType })
        assertEquals(listOf(t0, t0 + 1), b.entries().map { it.time.toEpochMilli() })
        assertEquals(b, Basket.fromJson(b.toJson()))
        assertTrue(Basket.fromJson("").isEmpty)
        assertEquals(1, b.removeKey("brötchen").items.size)
        assertFalse(b.replace(1, FoodTemplate("Cappuccino", 120.0)).items[1].guessed)
    }

    // ---- Sagen ----

    private val auflauf = Dish(FoodTemplate("Nudelauflauf", 620.0, 25.0), t0)

    /** Wie in FoodAi.analyzeText, nur mit fester KI-Antwort. */
    private fun say(text: String, ai: List<FoodItem>, dishes: List<Dish> = listOf(auflauf), fav: List<FoodTemplate> = emptyList(), own: List<OwnFood> = emptyList()): List<FoodItem> {
        val d = Dishes.forSpeech(fav, dishes, own, text)
        val items = OwnFoods.recognize(ai, text, own + Dishes.asOwn(d))
        return Dishes.values(FoodAi.finish(FoodAnalysis(true, text, items, "Test"), text, own), d).items
    }

    @Test fun gericht_bekommt_eigene_werte() {
        val r = say("Nudelauflauf und ein Apfel", listOf(FoodItem("Nudelauflauf", 350.0, 480.0), FoodItem("Apfel", 150.0, 80.0)))
        assertEquals(620.0, r[0].kcal, 0.01)
        assertTrue(Dishes.isDish(r[0].ref))
        assertFalse(Dishes.isDish(r[1].ref))
    }

    @Test fun zwei_portionen_zaehlen_doppelt() {
        val r = say("zwei Portionen Nudelauflauf", listOf(FoodItem("Nudelauflauf", 700.0, 960.0))).single()
        assertEquals(1240.0, r.kcal, 0.01)
        assertEquals("Nudelauflauf, 2 Portionen", r.name)
    }

    @Test fun unklare_menge_bleibt_bei_der_schaetzung() {
        assertFalse(Dishes.isDish(say("300 g Nudelauflauf", listOf(FoodItem("Nudelauflauf", 300.0, 420.0))).single().ref))
        val rolls = Dish(FoodTemplate("Brötchen", 270.0), t0)
        assertFalse(Dishes.isDish(say("zwei Brötchen", listOf(FoodItem("Brötchen", 120.0, 320.0)), listOf(rolls)).single().ref))
    }

    @Test fun nur_favoriten_mit_gramm_zaehlen() {
        val skyr = FoodTemplate("Skyr mit Beeren, 250 g", 210.0, 24.0)
        val ai = listOf(FoodItem("Skyr mit Beeren", 200.0, 150.0))
        assertFalse(Dishes.isDish(say("Skyr mit Beeren", ai, listOf(Dish(skyr, t0))).single().ref))
        val r = say("Skyr mit Beeren", ai, fav = listOf(skyr)).single()
        assertEquals(250.0, r.grams, 0.01)
        assertEquals(210.0, r.kcal, 0.01)
    }

    @Test fun eigenes_lebensmittel_geht_vor() {
        val own = OwnFood(1, "Nudelauflauf", 150.0)
        val r = say("Nudelauflauf", listOf(FoodItem("Nudelauflauf", 400.0, 500.0)), own = listOf(own)).single()
        assertTrue(OwnFoods.isOwn(r.ref))
        assertEquals(600.0, r.kcal, 0.01)
    }

    @Test fun stern_gilt_fuer_das_gericht_nicht_die_menge() =
        assertTrue(FoodTemplates.toggle(listOf(FoodTemplate("Toast, 1 Scheibe", 90.0)), FoodTemplate("Toast, 2 Scheiben", 180.0)).isEmpty())
}
