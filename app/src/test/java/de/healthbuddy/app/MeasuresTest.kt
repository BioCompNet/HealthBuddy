package de.healthbuddy.app

import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Measures
import de.healthbuddy.app.food.Product
import de.healthbuddy.app.food.QuickLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasuresTest {
    private val lays = Product("1", "Lays Chips", "Lay's", emptyList(), 526.0, 6.6, 51.0, 32.0, 0.7, 30.0, 150.0)
    private fun show(base: String, p: Product? = null) = Measures.of(base, p).map { "${it.label(1)} ${it.grams.toInt()}" }

    @Test fun masse_passen_zum_lebensmittel() {
        assertEquals(listOf("Handvoll 25", "Portion 30", "Tüte 150"), show(lays.title, lays))
        assertEquals(listOf("Handvoll 25", "Tüte 175"), show("Chips"))
        assertEquals(listOf("½ Filet 75", "Filet 150"), show("Lachs"))
        assertEquals(listOf("Kartoffel 80", "Faust 150", "Teller 300"), show("Kartoffel"))
        assertEquals(listOf("Esslöffel 15", "Handvoll 30", "Faust 150", "Teller 300"), show("Walnusskerne"))
        assertEquals(listOf("Esslöffel 30", "Schale 150", "Packung 500"), show("Milbona Skyr Natur", Product("2", "Skyr Natur", "Milbona", listOf("Lidl"), 62.0, 11.0, 4.0, 0.2, packG = 500.0)))
        assertEquals(listOf("Stück 75", "ganze Pizza 350"), show("Pizza", Product("3", "Pizza", "", emptyList(), 230.0, 10.0, 30.0, 8.0, packG = 350.0)))
        // ein Kilo-Sack ist keine Menge zum Antippen
        assertTrue(show("Walnusskerne", Product("4", "Walnusskerne", "", emptyList(), 700.0, 15.0, 4.0, 69.0, packG = 2000.0)).none { "Packung" in it })
    }

    /** Nach „Von Hand“ oder einem bekannten Lebensmittel: Womit beginnt das Rad? */
    @Test fun menge_beginnt_wie_beim_letzten_mal() {
        val per = de.healthbuddy.app.ai.NutritionTable.Per100(80.0, 10.0, 5.0, 1.0, 4.0)
        // neu: 100 g, oder was auf der Packung steht
        QuickLine.start("Skyr Vanille", per, emptyList()).let { assertEquals("Skyr Vanille, 100 g", it.name); assertEquals(80.0, it.kcal, 0.01) }
        assertEquals("Skyr Vanille, 150 g", QuickLine.start("Skyr Vanille", per, emptyList(), 150.0).name)
        // schon gegessen: gleiche Menge, aber mit den jetzigen Werten
        QuickLine.start(" Skyr Vanille ", per, listOf(FoodTemplate("skyr vanille, 250 g", 999.0))).let {
            assertEquals("Skyr Vanille, 250 g", it.name); assertEquals(200.0, it.kcal, 0.01); assertEquals(25.0, it.proteinG, 0.01); assertEquals(10.0, it.sugarG, 0.01)
        }
        // „1 Portion“ sagt nichts über Gramm
        assertEquals("Skyr Vanille, 100 g", QuickLine.start("Skyr Vanille", per, listOf(FoodTemplate("Skyr Vanille", 300.0))).name)
    }

    @Test fun noch_mal_tippen_macht_zwei_daraus() {
        val list = Measures.of(lays.title, lays); val hand = list.first(); val bag = list.last()
        var a = Amounts(QuickLine.portion(lays.title, lays.per100, 30.0))
        assertEquals("Portion", Measures.active(list, Measures.grams(a)!!)!!.first.unit.singular)
        repeat(6) { n ->
            a = Amounts(Measures.tap(a, hand, Measures.active(list, Measures.grams(a)!!, hand.takeIf { n > 0 })))
            assertEquals((n + 1) * 25.0, a.count, 0.01); assertEquals((n + 1) * 131.5, a.food.kcal, 0.1)
        }
        // 150 g sind sechs Handvoll oder eine Tüte: Es bleibt, was angetippt wurde
        assertEquals(hand to 6, Measures.active(list, 150.0, hand)); assertEquals(bag to 1, Measures.active(list, 150.0))
        assertEquals("Lay's Chips, 150 g", a.food.name)
        assertNull(Measures.active(list, 41.0))
    }

    @Test fun gezaehltes_bleibt_gezaehlt() {
        val a = Amounts(FoodTemplate("Käse, 1 Scheibe", 90.0, 6.0)); val list = Measures.of(a.base)
        val two = Measures.tap(a, list[0], Measures.active(list, 25.0))
        assertEquals("Käse, 2 Scheiben", two.name); assertEquals(180.0, two.kcal, 0.01)
        val pack = Measures.tap(a, list[1], Measures.active(list, 25.0))
        assertEquals("Käse, 1 Packung", pack.name); assertEquals(540.0, pack.kcal, 0.01)
        assertEquals("Käse, 25 g", Measures.inGrams(a).name)
        val egg = Amounts(FoodTemplate("Ei, 2 Eier", 186.0, 15.0)); val eggs = Measures.of("Ei")
        val half = Measures.tap(egg, eggs[0], Measures.active(eggs, 120.0))
        assertEquals(46.5, half.kcal, 0.01); assertEquals(30.0, Measures.grams(Amounts(half))!!, 0.01)
    }

    @Test fun ohne_gewicht_keine_masse() {
        assertNull(Measures.grams(Amounts(FoodTemplate("Salat, 1 Schale", 105.0, 2.0))))
        assertNull(Measures.grams(Amounts(FoodTemplate("Lachs mit Kartoffeln", 580.0, 38.0))))
        assertNull(Measures.grams(Amounts(FoodTemplate("Reis, 1 Portion", 900.0, 5.0))))
    }
}
