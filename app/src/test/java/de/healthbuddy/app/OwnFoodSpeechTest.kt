package de.healthbuddy.app

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.ai.FoodAi
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.ai.FoodPrompt
import de.healthbuddy.app.food.Learned
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.OwnFoods
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Eigene Lebensmittel in Sprache und Foto. Die KI-Antworten sind typische Antworten als Vorlage. */
class OwnFoodSpeechTest {
    companion object {
        @BeforeClass @JvmStatic fun load() { Bls.load(File("src/main/assets/bls.tsv").readLines().asSequence()) }
    }

    @Before @After fun forget() = Learned.forgetAll()

    private val skyr = OwnFood(1, "Skyr Vanille", 78.0, 9.4, 9.6, 9.1, 0.2)
    private val light = OwnFood(2, "Skyr Vanille Light", 60.0, 10.0)
    private val bread = OwnFood(3, "Brot vom Bäcker", 236.0)
    private val bar = OwnFood(4, "Proteinriegel Nuss", 364.0, 33.0)
    private val own = listOf(skyr, light, bread, bar)

    private fun ai(name: String, g: Double, kcal: Double, brand: String? = null) = FoodItem(name, g, kcal, search = name, brand = brand)

    private fun said(text: String, vararg items: FoodItem, list: List<OwnFood> = own) =
        FoodAi.finish(FoodAnalysis(true, text, OwnFoods.recognize(items.toList(), text, list), "t"), text, list).items

    private fun check(i: FoodItem, f: OwnFood, grams: Double) {
        assertEquals(f.name, i.name)
        assertEquals(grams, i.grams, 0.5)
        assertEquals(f.kcal * grams / 100, i.kcal, 1.0)
        assertTrue(OwnFoods.isOwn(i.ref))
    }

    @Test fun exactNameUsesOwnValues() {
        val i = said("200 Gramm Skyr Vanille", ai("Skyr Vanille", 200.0, 160.0)).single()
        check(i, skyr, 200.0)
        assertEquals(18.2, i.sugarG, 0.01)
    }

    @Test fun shortenedOrSwappedAiName() {
        check(said("200 Gramm Skyr Vanille", ai("Skyr", 150.0, 95.0)).single(), skyr, 200.0)
        check(said("200 g Skyr Vanille", ai("Vanille Skyr", 200.0, 150.0)).single(), skyr, 200.0)
        check(said("100 g Brot vom Bäcker", ai("Brot", 100.0, 250.0)).single(), bread, 100.0)
    }

    @Test fun splitNameIsOneEntry() = check(said("150 g Skyr Vanille", ai("Skyr", 150.0, 95.0), ai("Vanille", 5.0, 10.0)).single(), skyr, 150.0)

    @Test fun longerNameWins() = check(said("150 g Skyr Vanille Light", ai("Skyr", 150.0, 95.0)).single(), light, 150.0)

    @Test fun otherFoodsStayUntouched() {
        val out = said("200 g Skyr Vanille und eine Banane", ai("Skyr", 200.0, 125.0), ai("Banane", 120.0, 105.0))
        assertEquals(2, out.size)
        check(out[0], skyr, 200.0)
        assertEquals("Banane", out[1].name)
        assertFalse(OwnFoods.isOwn(out[1].ref))
    }

    @Test fun similarFoodIsNotTaken() {
        assertFalse(OwnFoods.isOwn(said("200 g Skyr", ai("Skyr", 200.0, 125.0)).single().ref))
        assertFalse(OwnFoods.isOwn(said("eine Scheibe Brot", ai("Brot", 45.0, 110.0)).single().ref))
        val cheeseBread = OwnFood(9, "Käse Brot", 300.0)
        assertTrue(said("Brot mit Käse", ai("Brot", 45.0, 110.0), ai("Käse", 25.0, 90.0), list = listOf(cheeseBread)).none { OwnFoods.isOwn(it.ref) })
    }

    @Test fun plainAndOwnInOneSentence() {
        val out = said("100 g Skyr und 200 g Skyr Vanille", ai("Skyr", 100.0, 63.0), ai("Skyr Vanille", 200.0, 160.0))
        assertEquals(listOf("Skyr", "Skyr Vanille"), out.map { it.name })
        assertFalse(OwnFoods.isOwn(out[0].ref))
    }

    @Test fun brandBelongsToTheName() {
        val f = OwnFood(7, "Ehrmann High Protein Vanille", 76.0)
        check(said("ein Becher Pudding", ai("High Protein Vanille", 200.0, 160.0, "Ehrmann"), list = listOf(f)).single(), f, 200.0)
    }

    @Test fun photoWithoutSentence() {
        val out = OwnFoods.recognize(listOf(ai("Proteinriegel Nuss", 45.0, 170.0), ai("Skyr", 150.0, 95.0)), null, own).map { OwnFoods.values(it, own) }
        check(out[0], bar, 45.0)
        assertFalse(OwnFoods.isOwn(out[1].ref))
    }

    /** Hat die KI gar nichts geliefert, reicht der genannte Name. */
    @Test fun worksWithoutAiItems() {
        val text = "200 g Skyr Vanille und ein Proteinriegel Nuss"
        val raw = OwnFoods.fromText(text, own)
        assertEquals(listOf("Skyr Vanille", "Proteinriegel Nuss"), raw.map { it.name })
        check(said(text, *raw.toTypedArray())[0], skyr, 200.0)
    }

    /** Einmal „Skyr“ zu „Skyr Vanille“ korrigiert: danach gelten die eigenen Werte. */
    @Test fun learnedNameLeadsToOwnFood() {
        Learned.remember(ai("Skyr", 150.0, 95.0), ai("Skyr Vanille", 150.0, 95.0), gramsCorrected = false)
        check(said("mein Skyr", ai("Skyr", 150.0, 95.0)).single(), skyr, 150.0)
    }

    @Test fun ownValuesBeatLearned() {
        Learned.remember(ai("Skyr Vanille", 100.0, 100.0), ai("Skyr Vanille", 100.0, 150.0), gramsCorrected = false)
        check(said("200 g Skyr Vanille", ai("Skyr Vanille", 200.0, 160.0)).single(), skyr, 200.0)
    }

    @Test fun promptOnlyNamesFittingFoods() {
        assertEquals(listOf("Skyr Vanille", "Skyr Vanille Light"), OwnFoods.relevantNames(own, "200 g Skyr Vanille"))
        assertTrue(OwnFoods.relevantNames(own, "ein Apfel").isEmpty())
        assertTrue("\"Skyr Vanille\"" in FoodPrompt.forText("Skyr", listOf("Skyr Vanille")))
        assertFalse("eigene Lebensmittel" in FoodPrompt.forText("Apfel"))
    }
}
