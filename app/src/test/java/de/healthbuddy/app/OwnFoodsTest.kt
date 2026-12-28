package de.healthbuddy.app

import de.healthbuddy.app.food.AmountEdit
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.FoodTemplates
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.ui.LabelValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OwnFoodsTest {
    private val skyr = OwnFood(1, "Skyr Vanille", 78.0, 9.4, 9.6, 9.1, 0.2)
    private val bread = OwnFood(2, "Brot vom Bäcker", 236.0)

    @Test fun jsonKeepsAllValues() = assertEquals(listOf(bread, skyr), OwnFoods.fromJson(OwnFoods.toJson(listOf(bread, skyr))))

    @Test fun brokenJsonIsEmpty() = assertEquals(emptyList<OwnFood>(), OwnFoods.fromJson("kaputt"))

    @Test fun sameNameReplaces() {
        val list = OwnFoods.put(listOf(bread, skyr), OwnFood(9, " skyr  vanille ", 80.0))
        assertEquals(2, list.size)
        assertEquals(80.0, OwnFoods.find(list, "Skyr Vanille")!!.kcal, 0.0)
    }

    @Test fun renamingKeepsOneEntry() {
        val list = OwnFoods.put(listOf(bread, skyr), skyr.copy(name = "Skyr Vanille Rewe"))
        assertEquals(listOf("Brot vom Bäcker", "Skyr Vanille Rewe"), list.map { it.name })
    }

    @Test fun searchFindsWordStarts() {
        val all = listOf(bread, skyr)
        assertEquals(listOf(skyr), OwnFoods.search(all, "van"))
        assertEquals(listOf(skyr), OwnFoods.search(all, "Sky"))
        assertEquals(emptyList<OwnFood>(), OwnFoods.search(all, "s"))
        assertEquals(emptyList<OwnFood>(), OwnFoods.search(all, "kyr"))
    }

    @Test fun labelNeedsOnlyCalories() {
        val p = LabelValues(kcal = "78", protein = "9,4").parsed()!!
        assertEquals(78.0, p.kcal, 0.0)
        assertEquals(9.4, p.protein, 0.0)
        assertEquals(0.0, p.sugar, 0.0)
        assertNull(LabelValues(protein = "9").parsed())
    }

    @Test fun labelRejectsImpossibleValues() {
        assertNull(LabelValues(kcal = "2100").parsed()) // kJ statt kcal
        assertNull(LabelValues(kcal = "300", protein = "120").parsed())
        assertNull(LabelValues(kcal = "300", fat = "abc").parsed())
        assertFalse(LabelValues(kcal = "300", carbs = "10", sugar = "20").sugarOk)
        assertNotNull(LabelValues(kcal = "300", sugar = "20").parsed()) // Kohlenhydrate nicht angegeben
    }

    @Test fun labelRoundTrip() = assertEquals(skyr.per100, LabelValues.of(skyr.per100).parsed())

    /** Eingetragen als „Skyr Vanille, 180 g“: beim Ändern der Menge rechnet auch der Zucker mit. */
    @Test fun sugarScalesWhenEditing() {
        val f = 1.8
        val a = AmountEdit.forEntry("Skyr Vanille, 180 g", 78 * f, 9.4 * f, 9.6 * f, 0.2 * f, sugar = 9.1 * f)
        assertEquals("Skyr Vanille", a.base)
        assertEquals(9.1, a.per.sugar, 1e-9)
        assertEquals(78.0, a.per.kcal, 1e-9)
    }

    @Test fun favoritesKeepSugar() {
        val t = FoodTemplate("Skyr Vanille, 180 g", 140.0, 17.0, 17.0, 0.4, sugarG = 16.4)
        assertEquals(16.4, FoodTemplates.fromJson(FoodTemplates.toJson(listOf(t))).single().sugarG, 0.0)
    }

    // ---- Gescannte Produkte ----

    private fun scan(list: List<OwnFood>, name: String, kcal: Double, code: String, id: Long) =
        OwnFoods.put(list, OwnFoods.fromScan(list, de.healthbuddy.app.ai.FoodItem(name, 40.0, kcal * 0.4, 10.0, 0.0, 12.0), code, id)!!)

    @Test fun scannedProductIsKeptPer100() {
        val f = scan(emptyList(), "Milbona Gouda jung", 350.0, "4000000000011", 5).single()
        assertEquals(350.0, f.kcal, 0.01)
        assertEquals(25.0, f.proteinG, 0.01)
        assertEquals(f, OwnFoods.byCode(listOf(f), "4000000000011"))
    }

    @Test fun scannedGoudasComeFirstMostEatenOnTop() {
        var l = scan(listOf(bread, skyr), "Milbona Gouda jung", 350.0, "4000000000011", 5)
        l = scan(l, "Schnittgouda", 340.0, "4000000000022", 6)
        l = scan(l, "Bio Gouda alt", 400.0, "4000000000033", 7)
        val often = mapOf("milbona gouda jung" to 3, "bio gouda alt" to 1)
        assertEquals(listOf("Milbona Gouda jung", "Bio Gouda alt", "Schnittgouda"), OwnFoods.search(l, "Gouda") { often[it.key] ?: 0 }.map { it.name })
    }

    @Test fun secondProductWithSameNameDoesNotReplace() {
        val mine = OwnFood(3, "Gouda", 360.0)
        var l = scan(listOf(mine), "Gouda", 340.0, "4000000000022", 6)
        assertEquals(setOf("Gouda", "Gouda (0022)"), l.map { it.name }.toSet())
        // dasselbe Produkt noch einmal: kein dritter Eintrag
        l = scan(l, "Gouda", 341.0, "4000000000022", 9)
        assertEquals(2, l.size)
        assertEquals(360.0, OwnFoods.find(l, "Gouda")!!.kcal, 0.0)
    }
}
