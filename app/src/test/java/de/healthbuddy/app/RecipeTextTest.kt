package de.healthbuddy.app

import de.healthbuddy.app.food.RecipeDraft
import de.healthbuddy.app.food.RecipeText
import de.healthbuddy.app.food.TextRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Rezepte ohne KI aus erkanntem Text lesen, wie ihn die Texterkennung auf dem Handy liefert. */
class RecipeTextTest {
    @Before fun bls() = RecipeSamples.load()

    private fun rows(vararg t: String, height: Int = 34) = t.mapIndexed { i, s -> TextRow(s, 60, 300 + i * 80, 900, 300 + i * 80 + height) }
    private fun values(d: RecipeDraft) = d.copy(items = d.items.map(RecipeSamples::values))

    /** Screenshot einer Webseite: Browserzeile, Logo und Knöpfe liegen über dem Text, keine Überschrift zu sehen. */
    internal val waffles = listOf(
        TextRow("eisladen.example/blog/eis-w...", 240, 210, 850, 250), TextRow("eisladen", 390, 350, 600, 405), TextRow("MENÜ", 60, 380, 145, 402), TextRow("BESTELLEN", 800, 380, 965, 402), TextRow("DE", 55, 480, 90, 502),
        TextRow("Für etwa 3 große Waffeln wie bei uns im Laden (je", 48, 312, 955, 350),
    ) + listOf(
        "Ruhezeit mindestens 2, besser 4 bis 5 Stunden im", "Kühlschrank · Backzeit je Waffel etwa 3 bis 5", "Minuten", "• 140 g Weizenmehl (Type 405)", "• 30 g Speisestärke",
        "15 g Vanillepuddingpulver (1 EL)", "8 g Backpulver (2 TL)", "1 Prise Salz", "2 Eier (Größe M)", "100 g Zucker", "160 ml Milch", "30 g neutrales Öl", "1 TL Vanilleextrakt",
        "Ist der Teig nach dem Ruhen dicker als", "Pfannkuchenteig, gib einen Schuss Milch dazu –", "7",
    ).mapIndexed { i, s -> TextRow(s, 60, 540 + i * 90, 700, 578 + i * 90) }

    @Test fun waffeln_vom_screenshot() {
        val d = values(RecipeText.parse(waffles)!!)
        assertEquals(listOf("Weizenmehl", "Speisestärke", "Vanillepuddingpulver", "Backpulver", "Eier", "Zucker", "Milch", "Öl"), d.items.map { it.food.name })
        assertEquals(listOf(140.0, 30.0, 15.0, 8.0, 120.0, 100.0, 160.0, 30.0), d.items.map { it.food.grams })
        assertTrue("alle aus der Tabelle: ${d.items.filter { !it.known }}", d.items.all { it.known && it.hasAmount })
        assertEquals(3.0, d.portions!!, 0.0)
        assertEquals("für etwa 3 große Waffeln", d.portionsText)
        assertEquals("Waffeln", d.name)
        assertEquals(1581.0, d.recipe(3.0, 1).kcal, 3.0)
    }

    @Test fun doppelte_menge() {
        val d = values(RecipeText.parse(waffles)!!)
        val two = d.times(2.0)
        assertEquals(listOf("280 g Weizenmehl", "60 g Speisestärke", "30 g Vanillepuddingpulver", "16 g Backpulver", "4 Eier"), two.items.take(5).map { it.text })
        assertEquals(d.recipe(3.0, 1).kcal * 2, two.recipe(6.0, 1).kcal, 0.01)
        assertEquals(d.recipe(3.0, 1).kcalPerPortion, two.recipe(6.0, 1).kcalPerPortion, 0.01)
        assertEquals(d.recipe(3.0, 1).sugarG!! * 2, two.recipe(6.0, 1).sugarG!!, 0.01)
        assertEquals(d, d.times(1.0))
        val s = RecipeSamples.draft()
        assertEquals(listOf("150 g Linsen", "200 g Kartoffeln", "1½ Karotten", "½ Zwiebel", "2 Wiener Würstchen", "10 g Öl"), s.times(0.5).items.map { it.text })
        assertEquals(listOf("6 Karotten", "2 Zwiebeln"), s.times(2.0).items.slice(2..3).map { it.text })
        assertEquals("1½ Zwiebeln", s.times(1.5).items[3].text)
        assertTrue(two.items.all { it.sure })
    }

    @Test fun mengen_und_namen() {
        fun g(t: String) = RecipeText.ingredient(t)?.let { it.food.name to it.food.grams }
        assertEquals("Mehl" to 500.0, g("½ kg Mehl"))
        assertEquals("Milch" to 250.0, g("1/4 l Milch"))
        assertEquals("Butter" to 125.0, g("125g Butter, weich"))
        assertEquals("Zwiebeln" to 200.0, g("2-3 Zwiebeln"))
        assertEquals("Karotten" to 240.0, g("- 3 große Karotten"))
        assertEquals("rote Linsen" to 1000.0, g("1.000 g rote Linsen"))
        assertEquals("Olivenöl" to 20.0, g("2 EL Olivenöl"))
        assertEquals("Mais" to 285.0, g("1 Dose Mais"))
        assertEquals("Mais" to 140.0, g("1 Dose Mais (140 g Abtropfgewicht)"))
        assertEquals("Vanillezucker" to 8.0, g("1 Pck. Vanillezucker"))
        assertEquals("Knoblauch" to 6.0, g("2 Zehen Knoblauch"))
        assertEquals("Ei" to 60.0, g("ein Ei"))
        assertFalse(RecipeText.ingredient("Öl zum Anbraten")!!.hasAmount)
        // unbekanntes Stückgewicht: nachfragen statt raten
        assertFalse(RecipeText.ingredient("2 Pastinaken")!!.hasAmount)
        listOf(
            "1 Prise Salz", "Salz und Pfeffer", "1. Mehl sieben", "30 Minuten backen", "4 Personen", "12 Bewertungen", "24 g Fett", "180 °C Ober-/Unterhitze", "3 bis 5 Minuten", "23. Dezember 2026", "500 ml Wasser", "350 kcal",
            "2 bis 3 mal wenden", "100 % kostenlos",
        ).forEach { assertNull(it, RecipeText.ingredient(it)) }
    }

    @Test fun zwei_spalten_und_ueberschrift() {
        // Menge links, Zutat rechts, wie auf vielen Rezeptseiten
        val left = listOf("250 g", "2", "1 EL", "")
        val right = listOf("Mehl", "Eier", "Zucker", "Salz")
        val cols = left.mapIndexedNotNull { i, s -> s.takeIf { it.isNotEmpty() }?.let { TextRow(it, 60, 500 + i * 70, 160, 534 + i * 70) } } + right.mapIndexed { i, s -> TextRow(s, 300, 502 + i * 70, 500, 536 + i * 70) }
        val d = RecipeText.parse(listOf(TextRow("Omas Pfannkuchen", 60, 300, 700, 370), TextRow("Zutaten für 4 Portionen", 60, 400, 500, 434)) + cols)!!
        assertEquals(listOf("Mehl", "Eier", "Zucker"), d.items.map { it.food.name })
        assertEquals("Omas Pfannkuchen", d.name)
        assertEquals(4.0, d.portions!!, 0.0)
        // zwei Zutaten nebeneinander bleiben zwei
        val two = listOf(TextRow("300 g Linsen", 60, 500, 300, 534), TextRow("3 Karotten", 500, 503, 700, 537))
        assertEquals(listOf("300 g Linsen", "3 Karotten"), RecipeText.order(two))
        assertEquals(3, RecipeText.parse(rows("300 g Linsen", "3 Karotten, 1 Zwiebel"))!!.items.size)
    }

    @Test fun verdeckte_und_verlesene_stellen() {
        // ein Knopf liegt über „Waffeln“
        val d = RecipeText.parseLines(listOf("Für etwa 3 große", "MENÜ =", "15g Vanillepuddingpulver (1 EL)", "8g Backpulver (2 TL)"))!!
        assertEquals(3.0, d.portions!!, 0.0)
        assertEquals("", d.name)
        val l = RecipeText.ingredient("11 Gemüsebrühe")!!
        assertEquals("1 l Gemüsebrühe" to 1000.0, l.text to l.food.grams)
        assertFalse(l.sure)
        assertEquals(660.0, RecipeText.ingredient("11 Eier")!!.food.grams, 0.0)
    }

    @Test fun kein_rezept() {
        assertNull(RecipeText.parse(emptyList()))
        assertNull(RecipeText.parse(rows("Nährwerte je 100 g", "Fett 12 g", "Kohlenhydrate 40 g", "250 kcal")))
        assertNull(RecipeText.parse(rows("Speisekarte", "Schnitzel mit Pommes 14,90 €", "Cola 0,3 l 3,20 €")))
        assertNull(RecipeText.parse(rows("Heute 7.412 Schritte", "45 Minuten Radfahren", "320 kcal", "3 von 5 Tagen")))
        assertNull(RecipeText.parseLines(listOf("kein Rezept")))
        assertNotNull(RecipeText.parseLines(listOf("für 4 Personen", "300 g Linsen", "3 Karotten")))
    }
}
