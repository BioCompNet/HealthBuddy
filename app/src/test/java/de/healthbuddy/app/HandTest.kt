package de.healthbuddy.app

import de.healthbuddy.app.ai.NutritionTable
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.LabelReading
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.ui.LabelValues
import de.healthbuddy.app.ui.design.HandDraft
import de.healthbuddy.app.ui.design.sameAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Essen von Hand auf der Essensseite: Ziffern, Prüfungen und was dabei herauskommt. */
class HandTest {
    private fun HandDraft.type(t: String) = t.fold(this) { h, k -> h.key(k) }

    @Test fun ziffern() {
        val h = HandDraft("Skyr").type("78").select(1).type("9,4")
        assertEquals(LabelValues("78", "9,4"), h.per)
        assertEquals("9,", h.key('<').per.protein)
        assertEquals("ein Komma genügt", "9,4", h.key(',').per.protein)
        assertEquals("0,5", HandDraft("Skyr").type(",5").per.kcal)
        assertEquals("5", HandDraft("Skyr").type("05").per.kcal)
        assertEquals("höchstens vier Stellen", "1234", HandDraft("Skyr").type("12345").per.kcal)
        // neu gewähltes Feld: die erste Ziffer ersetzt, Löschen und Komma ändern
        assertEquals("65", h.select(0).type("65").per.kcal)
        assertEquals("7", h.select(0).key('<').per.kcal)
        assertEquals("78,5", h.select(0).type(",5").per.kcal)
    }

    @Test fun pruefen() {
        assertNotNull(HandDraft("Skyr").wrong(0))
        assertNotNull("kJ statt kcal", HandDraft("Skyr", per = LabelValues("1200")).wrong(0))
        val sweet = HandDraft("Skyr", per = LabelValues("78", carbs = "9,6", sugar = "19"))
        assertEquals(4, sweet.firstWrong); assertNull(sweet.per100)
        assertFalse("ohne Name", HandDraft("", per = LabelValues("78")).done)
        val ok = HandDraft("Skyr", per = LabelValues("78", "9,4"))
        assertEquals(9.4, ok.per100!!.protein, 0.001); assertNull(ok.meal)
    }

    @Test fun gesamte_menge_bleibt_getrennt() {
        val h = HandDraft("Pizza", per = LabelValues("230")).copy(whole = true).type("850").select(1).type("32")
        assertEquals("230", h.per.kcal)
        assertNull(h.per100)
        h.meal!!.let { assertEquals("Pizza", it.name); assertEquals(850.0, it.kcal, 0.01); assertEquals(32.0, it.proteinG, 0.01) }
    }

    @Test fun gemerktes_bringt_werte_mit() {
        val own = listOf(OwnFood(7, "Skyr Vanille", 78.0, 9.4, code = "42"))
        HandDraft.of("skyr vanille", own).let { assertEquals("Skyr Vanille", it.name); assertEquals("9,4", it.per.protein); assertEquals(7L, it.id); assertEquals("42", it.code); assertFalse(it.naming) }
        HandDraft.of("quarkkuchen", own).let { assertEquals("Quarkkuchen", it.name); assertNull(it.id); assertEquals(LabelValues(), it.per) }
        assertTrue(HandDraft.of("", own).naming)
    }

    @Test fun werte_aendern_laesst_die_menge() {
        val a = Amounts(FoodTemplate("Skyr Vanille, 150 g", 117.0, 14.1))
        val h = HandDraft.edit(0, a, 150.0, emptyList())
        assertEquals("78", h.per.kcal); assertEquals("9,4", h.per.protein)
        sameAmount(a, 150.0, "Skyr Vanille", NutritionTable.Per100(80.0, 10.0, 0.0, 0.0, 0.0)).let { assertEquals("Skyr Vanille, 150 g", it.name); assertEquals(120.0, it.kcal, 0.01); assertEquals(15.0, it.proteinG, 0.01) }
    }

    @Test fun foto_fuellt_die_felder_nur_wenn_es_passt() {
        val r = LabelReading("Skyr Vanille", 78.0, 330.0, 9.4, 0.2, 9.6, 9.1)
        assertTrue(HandDraft.trust(r))
        assertFalse(HandDraft.trust(r.copy(per100 = false))); assertFalse(HandDraft.trust(r.copy(fatG = null))); assertFalse(HandDraft.trust(r.copy(kcal = 178.0)))
        HandDraft().read(r).let { assertEquals("Skyr Vanille", it.name); assertFalse(it.naming); assertEquals(LabelValues("78", "9,4", "0,2", "9,6", "9,1"), it.per) }
        assertEquals("Mein Skyr", HandDraft("Mein Skyr").read(r).name)
    }
}
