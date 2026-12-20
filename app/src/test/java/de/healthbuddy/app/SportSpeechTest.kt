package de.healthbuddy.app

import de.healthbuddy.app.sport.Intensity
import de.healthbuddy.app.sport.SportSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SportSpeechTest {
    private fun key(s: String) = SportSpeech.detect(s)?.sport?.key

    @Test fun erkenntSport() {
        val a = SportSpeech.detect("30 Minuten Schwimmen")!!
        assertEquals("schwimmen", a.sport.key)
        assertEquals(30L, a.minutes)
        assertEquals("volleyball", key("Ich habe eine Stunde Volleyball gespielt, war hart"))
        assertEquals(60L, SportSpeech.detect("eine Stunde Volleyball")!!.minutes)
        assertEquals(Intensity.HARD, SportSpeech.detect("Volleyball war hart")!!.intensity)
        assertEquals("crosstrainer", key("20 min Crosstrainer"))
        assertEquals("gym", key("Gym"))
        assertEquals("gymnastik", key("Gymnastik am Morgen"))
        assertEquals("laufen", key("5 km gejoggt"))
        assertEquals(90L, SportSpeech.detect("anderthalb Stunden Radfahren")!!.minutes)
        assertEquals(30L, SportSpeech.detect("eine halbe Stunde spazieren")!!.minutes)
        assertEquals("sonstiges", key("Training"))
    }

    @Test fun essenBleibtEssen() {
        assertNull(SportSpeech.detect("2 Brötchen mit Salami"))
        assertNull(SportSpeech.detect("Hähnchenbrust mit Reis"))
        assertNull(SportSpeech.detect("ein Sportlerriegel"))
        assertNull(SportSpeech.detect("nach dem Schwimmen ein Eis gegessen"))
        assertNull(SportSpeech.detect("Brötchen mit Mett"))
    }
}

class UnitsTest {
    private fun u(s: String) = de.healthbuddy.app.food.Units.short(s)
    @Test fun fluessigInMl() {
        listOf("Milchshake Vanille", "Kaffee", "Kaffee mit Milch", "Tomatensuppe", "Hühnerbrühe", "Cola", "Orangensaft",
            "Heiße Schokolade", "Latte Macchiato", "Bier", "Grüner Tee", "Vollmilch").forEach { assertEquals(it, "ml", u(it)) }
    }
    @Test fun festInGramm() {
        listOf("Cheeseburger", "Müsli mit Milch", "Milchreis", "Milchschokolade", "Weintrauben", "Wassermelone",
            "Teewurst", "Kaffeekuchen", "Brötchen mit Mett").forEach { assertEquals(it, "g", u(it)) }
    }
}

class PortionFitTest {
    private val P = de.healthbuddy.app.food.Portions
    private fun item(n: String, g: Double, k: Double) = de.healthbuddy.app.ai.FoodItem(n, g, k)

    @Test fun broetchenMitMett() {
        val r = P.fitToSpoken(listOf(item("Mett", 50.0, 125.0), item("Brötchen", 100.0, 270.0), item("Senf", 5.0, 10.0)), "Brötchen mit Mett und Senf")
        assertEquals(60.0, r[1].grams, 0.1)   // 1 Brötchen
        assertEquals(162.0, r[1].kcal, 0.5)
        assertEquals(50.0, r[0].grams, 0.1)   // Mett bleibt in Gramm
        assertEquals(5.0, r[2].grams, 0.1)    // Senf unverändert
    }

    @Test fun zweiBroetchen() {
        val r = P.fitToSpoken(listOf(item("Brötchen", 100.0, 270.0), item("Mett", 60.0, 150.0)), "ich habe zwei Brötchen mit Mett gegessen")
        assertEquals(120.0, r[0].grams, 0.1)
        assertEquals(100.0, r[1].grams, 0.1)  // Standard: 50 g Mett pro Brötchen
        assertEquals(2.0, P.spokenCount("2 große Brötchen", "brötchen")!!, 0.0)
        assertEquals(null, P.spokenCount("Brötchen mit Mett", "mett"))
    }
}

class AmountAndPlausibilityTest {
    private val P = de.healthbuddy.app.food.Portions
    @Test fun gesagteMengen() {
        assertEquals(300.0, P.spokenAmount("300 ml Milch", "milch")!!, 0.0)
        assertEquals(200.0, P.spokenAmount("200g Magerquark mit Beeren", "magerquark")!!, 0.0)
        assertEquals(250.0, P.spokenAmount("250 Milliliter fettarme Milch", "milch")!!, 0.0)
        assertEquals(500.0, P.spokenAmount("einen halben Liter Milch", "milch")!!, 0.0)
        assertEquals(500.0, P.spokenAmount("0,5 l Milch", "milch")!!, 0.0)
        assertEquals(null, P.spokenAmount("Brötchen mit Mett", "mett"))
        val r = P.fitToSpoken(listOf(de.healthbuddy.app.ai.FoodItem("Quark", 250.0, 170.0)), "150 g Quark")
        assertEquals(150.0, r[0].grams, 0.1)
        assertEquals(102.0, r[0].kcal, 0.5)
    }

    @Test fun plausibilitaet() {
        val milch = de.healthbuddy.app.ai.Plausibility.fix(de.healthbuddy.app.ai.FoodItem("Milch", 250.0, 6000.0))
        assertEquals(160.0, milch.kcal, 1.0)
        val kakao = de.healthbuddy.app.ai.Plausibility.fix(de.healthbuddy.app.ai.FoodItem("Eiskaffee Spezial", 300.0, 3000.0))
        assert(kakao.kcal <= 360.0)
        val ok = de.healthbuddy.app.ai.FoodItem("Cheeseburger", 200.0, 500.0)
        assertEquals(ok, de.healthbuddy.app.ai.Plausibility.fix(ok))
    }

    @Test fun sorten() {
        assertEquals(4, de.healthbuddy.app.food.Variants.forName("Quark").size)
        assertEquals(null, de.healthbuddy.app.food.Variants.matching("Quark"))
        assertEquals("Magerquark", de.healthbuddy.app.food.Variants.matching("Magerquark")!!.name)
        assertEquals("Fettarme Milch 1,5 %", de.healthbuddy.app.food.Variants.matching("fettarme Milch")!!.name)
        assertEquals(0, de.healthbuddy.app.food.Variants.forName("Milchreis").size)
        assertEquals(0, de.healthbuddy.app.food.Variants.forName("Erdnussbutter").size)
    }
}

class ToppingTest {
    private val P = de.healthbuddy.app.food.Portions
    private fun item(n: String, g: Double, k: Double) = de.healthbuddy.app.ai.FoodItem(n, g, k)

    @Test fun belag() {
        assertEquals(5.0, P.toppingGrams("Butter", "Toast mit Butter")!!, 0.0)
        assertEquals(20.0, P.toppingGrams("Butter", "zwei Brötchen mit Butter und Käse")!!, 0.0)
        assertEquals(90.0, P.toppingGrams("Käse", "zwei Brötchen mit Butter und Käse")!!, 0.0)
        assertEquals(15.0, P.toppingGrams("Marmelade", "Scheibe Brot mit Marmelade")!!, 0.0)
        assertEquals(null, P.toppingGrams("Toast", "Toast mit Butter"))
        assertEquals(null, P.toppingGrams("Butter", "Nudeln mit Butter"))
        val r = P.fitToSpoken(listOf(item("Toast", 50.0, 132.0), item("Butter", 20.0, 148.0)), "Toast mit Butter")
        assertEquals(25.0, r[0].grams, 0.1)
        assertEquals(5.0, r[1].grams, 0.1)
        assertEquals(37.0, r[1].kcal, 0.5)
    }
}

class EvalFixesTest {
    private val P = de.healthbuddy.app.food.Portions
    private fun item(n: String, g: Double, k: Double) = de.healthbuddy.app.ai.FoodItem(n, g, k)

    @Test fun tafelUndStueck() {
        assertEquals(100.0, P.fitToSpoken(listOf(item("Schokolade", 6.0, 32.0)), "eine Tafel Schokolade")[0].grams, 0.1)
        assertEquals(150.0, P.fitToSpoken(listOf(item("Pizza Salami", 400.0, 1000.0)), "zwei Stück Pizza Salami")[0].grams, 0.1)
    }

    @Test fun ganzeWurstIstKeinBelag() {
        assertEquals(null, P.toppingGrams("Bratwurst", "Bratwurst im Brötchen mit Senf"))
        assertEquals(null, P.toppingGrams("Leberkäse", "Leberkäsbrötchen"))
    }

    @Test fun belagNurAufEinem() {
        val t = "zwei Brötchen, eins mit Käse und eins mit Marmelade"
        assertEquals(45.0, P.toppingGrams("Käse", t)!!, 0.1)
        assertEquals(25.0, P.toppingGrams("Marmelade", t)!!, 0.1)
        assertEquals(50.0, P.toppingGrams("Salami", "2 Brötchen mit Salami")!!, 0.1)
    }

    @Test fun zuNiedrigeDichteWirdKorrigiert() {
        val o = de.healthbuddy.app.ai.Plausibility.fix(item("Orangensaft", 200.0, 36.0))
        assertEquals(90.0, o.kcal, 1.0)
        // Milch darf fettarm sein
        assertEquals(126.0, de.healthbuddy.app.ai.Plausibility.fix(item("Milch", 300.0, 126.0)).kcal, 0.5)
    }
}
