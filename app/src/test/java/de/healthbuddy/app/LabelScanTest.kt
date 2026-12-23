package de.healthbuddy.app

import de.healthbuddy.app.ai.NutritionTable.Per100
import de.healthbuddy.app.ai.OpenFoodFacts
import de.healthbuddy.app.food.LabelScan
import de.healthbuddy.app.food.LabelScan.Field
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.OwnFoods
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nährwerttabelle vom Foto: Antwort der KI lesen, Zahlen gegenrechnen, Barcode merken. */
class LabelScanTest {
    private val skyr = Per100(78.0, 9.4, 9.6, 0.2, 9.1)

    @Test fun readsPlainAnswer() {
        val r = LabelScan.parse("""{"per100":true,"kj":331,"kcal":78,"fat":0.2,"carbs":9.6,"sugar":9.1,"protein":9.4,"name":"Skyr","box":[100,200,700,900]}""")!!
        assertEquals(78.0, r.kcal!!, 0.0); assertEquals(9.4, r.proteinG!!, 0.0); assertEquals("Skyr", r.name)
        assertEquals(0.17f, r.box!![0], 0.001f); assertEquals(0.07f, r.box!![1], 0.001f)
        assertTrue(r.missing.isEmpty())
    }

    @Test fun readsGermanTextNumbersAndGaps() {
        val r = LabelScan.parse("```json\n{\"kj\":\"1.523 kJ\",\"kcal\":\"364 kcal\",\"fat\":\"<0,5 g\",\"carbs\":\"30,5\",\"sugar\":null,\"protein\":33,\"name\":null}\n```")!!
        assertEquals(1523.0, r.kj!!, 0.0); assertEquals(0.5, r.fatG!!, 0.0); assertEquals(30.5, r.carbsG!!, 0.0)
        assertEquals("", r.name); assertEquals(listOf("Zucker"), r.missing)
    }

    @Test fun kilojouleIsNeverTakenAsCalories() {
        val r = LabelScan.parse("""{"kcal":2215,"kj":null,"fat":30,"carbs":57,"protein":6}""")!!
        assertEquals(529.0, r.kcal!!, 0.0); assertEquals(2215.0, r.kj!!, 0.0)
        assertEquals(79.0, LabelScan.parse("""{"kj":331}""")!!.kcal!!, 0.0)
    }

    @Test fun nothingReadable() {
        assertNull(LabelScan.parse("""{"kj":null,"kcal":null,"protein":9.4}"""))
        assertNull(LabelScan.parse("Ich sehe keine Tabelle."))
    }

    @Test fun realLabelsPass() {
        assertNull(LabelScan.check(skyr, 331.0))
        assertNull(LabelScan.check(Per100(884.0, 0.0, 0.0, 100.0), 3700.0))  // Öl
        assertNull(LabelScan.check(Per100(372.0, 13.5, 58.7, 7.0), 1567.0))  // Haferflocken mit Ballaststoffen
        assertNull(LabelScan.check(Per100(0.0, 0.0, 0.0, 0.0), 0.0))         // Wasser
    }

    @Test fun lostCommaIsFound() {
        assertEquals(Field.PROTEIN, LabelScan.check(skyr.copy(protein = 94.0), 331.0)!!.field)
        assertTrue(LabelScan.check(skyr.copy(protein = 94.0))!!.text.contains("Fehlt ein Komma"))
        assertEquals(Field.CARBS, LabelScan.check(skyr.copy(carbs = 96.0), 331.0)!!.field)
        assertEquals(Field.FAT, LabelScan.check(Per100(529.0, 6.0, 57.0, 3.0), 2215.0)!!.field)
    }

    @Test fun kilojouleMismatchPointsToCalories() = assertEquals(Field.KCAL, LabelScan.check(skyr.copy(kcal = 73.0), 331.0)!!.field)

    @Test fun codeSurvivesEditingAndIsUnique() {
        val a = OwnFood(1, "Skyr Vanille", 78.0, code = "4012345678901")
        val edited = OwnFoods.put(listOf(a), OwnFood(1, "Skyr Vanille", 80.0))
        assertEquals("4012345678901", edited.single().code)
        assertEquals(edited, OwnFoods.fromJson(OwnFoods.toJson(edited)))
        val moved = OwnFoods.put(edited, OwnFood(2, "Skyr Erdbeere", 75.0, code = "4012345678901"))
        assertEquals("Skyr Erdbeere", OwnFoods.byCode(moved, "4012345678901")!!.name)
        assertEquals("", OwnFoods.find(moved, "Skyr Vanille")!!.code)
        assertNull(OwnFoods.byCode(listOf(OwnFood(3, "Brot", 236.0)), ""))
        assertNotNull(OwnFoods.byCode(listOf(OwnFood(4, "Cola", 42.0, code = "012345678905")), "0012345678905"))
    }

    @Test fun databaseGapsAreNoticed() {
        fun product(n: String) = JSONObject("""{"status":1,"product":{"product_name":"X","nutriments":{$n}}}""")
        val full = product(""""energy-kcal_100g":78,"proteins_100g":9.4,"carbohydrates_100g":9.6,"fat_100g":0.2,"sugars_100g":9.1""")
        assertTrue(OpenFoodFacts.isComplete(full))
        assertEquals(9.1, OpenFoodFacts.parseProduct(full)!!.sugarG, 1e-9)
        assertFalse(OpenFoodFacts.isComplete(product(""""energy-kcal_100g":78,"proteins_100g":9.4""")))
    }
}
