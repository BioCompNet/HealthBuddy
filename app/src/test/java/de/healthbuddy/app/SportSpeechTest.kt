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
