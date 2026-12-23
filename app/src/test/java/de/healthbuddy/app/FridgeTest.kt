package de.healthbuddy.app

import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.food.Fridge
import de.healthbuddy.app.food.FridgeItem
import de.healthbuddy.app.food.FridgeItem.Use
import de.healthbuddy.app.food.FridgeVerdict.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

object FridgeSamples {
    private fun item(name: String, g: Double, kcal: Double, p: Double, use: Use, emoji: String, count: Int = 1, sure: Boolean = true, one: String = "", many: String = "") =
        FridgeItem(FoodItem(name, g, kcal, p), count, sure, use, emoji, one, many)

    val BUTTER = item("Butter", 10.0, 74.0, 0.1, Use.PART, "🧈")
    val CUCUMBER = item("Gurke", 100.0, 12.0, 0.6, Use.SOLO, "🥒", one = "eine Gurke")
    val COLA = item("Cola", 330.0, 139.0, 0.0, Use.SOLO, "🥤", one = "eine Cola")
    val CHOCOLATE = item("Schokolade", 25.0, 134.0, 2.0, Use.SOLO, "🍫")
    val PUDDINGS = item("Protein-Pudding", 200.0, 150.0, 20.0, Use.SOLO, "🍮", count = 2, one = "einen Pudding", many = "Puddings")
    val TUNA = item("Thunfisch", 150.0, 165.0, 37.0, Use.SOLO, "🥫", sure = false, one = "eine Dose Thunfisch", many = "Dosen Thunfisch")

    val NOTHING = listOf(BUTTER, CUCUMBER, COLA, CHOCOLATE)
    val PUDDING = listOf(PUDDINGS, TUNA) + NOTHING
}

class FridgeTest {
    private val s = FridgeSamples

    @Test fun beide_puddings() {
        val v = Fridge.judge(s.PUDDING, 640.0, 42.0, false)
        assertEquals("Iss doch die 2 Puddings.", v.best!!.sentence)
        assertEquals(300.0, v.best!!.kcal, 0.1)
        assertEquals("Protein-Pudding, 400 g", v.best!!.template().name)
        assertNull(v.why)
    }

    @Test fun nur_so_viel_wie_noetig_und_moeglich() {
        assertEquals(1, Fridge.judge(s.PUDDING, 640.0, 20.0, false).best!!.n)
        assertEquals("Iss doch einen Pudding.", Fridge.judge(s.PUDDING, 200.0, 42.0, false).best!!.sentence)
    }

    @Test fun nichts_erzwingen() {
        val v = Fridge.judge(s.NOTHING, 210.0, 42.0, false)
        assertNull(v.best); assertNull(v.ask); assertTrue(v.also.isEmpty())
        assertEquals(Why.NO_PROTEIN, v.why)
        assertEquals(Why.TOO_MUCH, Fridge.judge(s.PUDDING, 100.0, 42.0, false).why)
        assertEquals(Why.BUDGET, Fridge.judge(s.PUDDING, -80.0, 42.0, false).why)
        assertEquals(Why.PROTEIN_DONE, Fridge.judge(s.PUDDING, 200.0, 0.0, false).why)
    }

    @Test fun unsicheres_erst_nach_ja() {
        val items = s.NOTHING + s.TUNA
        val v = Fridge.judge(items, 640.0, 42.0, false)
        assertNull(v.best)
        assertEquals(s.TUNA, v.ask)
        val yes = Fridge.judge(items.map { it.copy(sure = true) }, 640.0, 42.0, false)
        assertEquals("Iss doch eine Dose Thunfisch.", yes.best!!.sentence)
    }

    @Test fun zutaten_nie_allein() {
        val powder = s.PUDDINGS.copy(use = Use.PART)
        assertNull(Fridge.judge(listOf(powder), 640.0, 42.0, false).best)
    }

    @Test fun ki_antwort_lesen() {
        val list = Fridge.parse(
            """```json
            {"items":[{"name":"Skyr","marke":"Milram","sicher":true,"anzahl":2,"gramm":200,"kcal":126,"protein":22,"art":"direkt","eins":"einen Skyr","viele":"Skyrs","emoji":"🥛"},
            {"name":"Dose","gramm":100,"kcal":40,"protein":90,"eins":"Dose"},{"name":""}]}```""",
        )
        assertEquals(2, list.size)
        assertEquals("Milram", list[0].food.brand)
        assertEquals(Use.SOLO, list[0].use)
        // fehlende Angaben: vorsichtig lesen
        assertFalse(list[1].sure)
        assertEquals(Use.PART, list[1].use)
        assertEquals(10.0, list[1].food.proteinG, 0.01)
        assertEquals("", list[1].one)
        assertTrue(Fridge.parse("kein JSON").isEmpty())
    }

    @Test fun protein_produkt() {
        assertTrue(Fridge.isProteinProduct("High-Protein-Pudding"))
        assertFalse(Fridge.isProteinProduct("Schokopudding"))
    }
}
