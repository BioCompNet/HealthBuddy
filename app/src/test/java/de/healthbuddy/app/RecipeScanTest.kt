package de.healthbuddy.app

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.food.Ingredient
import de.healthbuddy.app.food.Recipe
import de.healthbuddy.app.food.RecipeDraft
import de.healthbuddy.app.food.RecipeItem
import de.healthbuddy.app.food.RecipeScan
import de.healthbuddy.app.food.Recipes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** Antwort der KI auf ein erfundenes Rezept; die kcal der KI sind absichtlich etwas daneben. */
object RecipeSamples {
    val ANSWER = """
```json
{"name":"Linsensuppe","portionen":4,"portionen_text":"für 4 Personen","zutaten":[
{"text":"300 g Linsen","name":"Linsen","marke":"","bls":"Linse reif","gramm":300,"menge":true,"sicher":true,"kcal":1000,"protein":70,"carbs":150,"fat":5,"zucker":6,"ballaststoffe":50,"emoji":"🫘"},
{"text":"400 g Kartoffeln","name":"Kartoffeln","bls":"Kartoffel geschält, roh","gramm":"400 g","menge":true,"sicher":true,"kcal":300,"protein":8,"carbs":60,"fat":0,"zucker":3,"ballaststoffe":8,"emoji":"🥔"},
{"text":"3 Karotten","name":"Karotten","bls":"Karotte/Möhre, roh","gramm":240,"menge":true,"sicher":true,"kcal":95,"protein":2,"carbs":18,"fat":0,"zucker":12,"ballaststoffe":7,"emoji":"🥕"},
{"text":"1 Zwiebel","name":"Zwiebel","bls":"Speisezwiebel roh","gramm":80,"menge":true,"sicher":true,"kcal":32,"protein":1,"carbs":7,"fat":0,"zucker":4,"ballaststoffe":1,"emoji":"🧅"},
{"text":"4 Wiener Würstchen","name":"Wiener Würstchen","bls":"Wiener Würstchen","gramm":280,"menge":true,"sicher":true,"kcal":800,"protein":35,"carbs":2,"fat":74,"zucker":1,"ballaststoffe":0,"emoji":"🌭"},
{"text":"Öl zum Anbraten","name":"Öl","bls":"Rapsöl/Rüböl","gramm":18,"menge":false,"sicher":true,"kcal":160,"protein":0,"carbs":0,"fat":18,"zucker":0,"ballaststoffe":0,"emoji":"🫒"}]}
```"""

    fun load() = Bls.load(File("src/main/assets/bls.tsv").readLines().asSequence())

    /** Wie FoodAi.ingredient, nur ohne Netz und eigene Lebensmittel. */
    fun values(i: Ingredient) = RecipeScan.details(i.copy(food = RecipeScan.raw(i.food, i.text) ?: Bls.apply(i.food)))

    fun draft(): RecipeDraft {
        load()
        val d = RecipeScan.parse(ANSWER)!!
        return d.copy(items = d.items.map { RecipeScan.preselect(values(it)) })
    }
}

class RecipeScanTest {
    @Before fun bls() = RecipeSamples.load()

    private fun per100(name: String, text: String = "", grams: Double = 200.0, search: String? = null, kcal: Double = 0.0) =
        RecipeSamples.values(Ingredient(FoodItem(name, grams, kcal, search = search), text)).food.let { it.kcal / it.grams * 100 }

    @Test fun ganzes_rezept() {
        val d = RecipeSamples.draft()
        assertEquals("Linsensuppe", d.name)
        assertEquals(4.0, d.portions!!, 0.0)
        assertEquals("für 4 Personen", d.portionsText)
        assertEquals(6, d.items.size)
        assertTrue("alle aus der Tabelle: ${d.items.filter { !it.known }}", d.items.all { it.known })
        val r = d.recipe(4.0, 1)
        assertEquals(2413.0, r.kcal, 3.0)
        assertEquals(603.0, r.kcalPerPortion, 1.0)
        assertEquals(29.2, r.proteinPerPortion, 0.3)
        assertEquals(28.0, r.sugarG!!, 0.5)
        assertEquals(66.5, r.fiberG!!, 0.5)
        // andere Portionszahl: gleicher Topf, kleinere Teller
        assertEquals(r.kcal / 6, d.recipe(6.0, 1).kcalPerPortion, 0.01)
    }

    @Test fun trocken_statt_gekocht() {
        assertEquals(346.0, per100("Nudeln", "500 g Nudeln"), 1.0)
        assertEquals(351.0, per100("Reis", "250 g Reis"), 1.0)
        assertEquals(346.0, per100("Spaghetti", "500 g Spaghetti", search = "Teigwaren eifrei, gekocht", kcal = 300.0), 1.0)
        assertEquals(323.0, per100("Linsen", "300 g Linsen"), 1.0)
        assertEquals(119.0, per100("Linsen", "1 Dose Linsen"), 1.0)
        assertEquals(151.0, per100("Kichererbsen", "1 Dose Kichererbsen (Abtropfgewicht 240 g)"), 1.0)
        assertTrue(per100("Nudeln", "200 g gekochte Nudeln vom Vortag") < 200)
        // „gemischtes Hack“: Mittelwert aus Rind und Schwein
        assertEquals(247.5, per100("Hackfleisch", "500 g Hackfleisch"), 1.0)
        assertEquals(135.0, per100("Eier", "3 Eier"), 1.0)
    }

    @Test fun alle_tabellennamen_gibt_es() {
        listOf("vollkornnudeln", "bandnudeln", "naturreis", "rote linsen", "couscous", "bulgur", "quinoa", "karotten", "lauch", "knoblauchzehen", "tomaten",
            "champignons", "spinat", "brokkoli", "passierte tomaten", "gehackte tomaten", "eigelb", "eiklar", "mehl", "dinkelmehl", "öl", "olivenöl",
            "sonnenblumenöl", "rinderhack", "schweinehack", "hähnchenbrust", "lachs", "schmand", "saure sahne", "crème fraîche",
        ).forEach { assertNotNull(it, RecipeScan.raw(FoodItem(it, 100.0, 0.0))) }
        listOf("Kidneybohnen", "Mais", "Tomaten").forEach { assertNotNull(it, RecipeScan.raw(FoodItem(it, 100.0, 0.0), "1 Dose $it")) }
    }

    @Test fun fehlende_menge_wird_gefragt() {
        val d = RecipeSamples.draft()
        assertEquals(listOf(5), RecipeScan.toAsk(d))
        val oil = d.items[5]
        // 18 g der KI liegen am nächsten an 2 EL
        assertEquals(20.0, oil.food.grams, 0.0)
        assertEquals("Öl zum Anbraten", oil.text)
        assertEquals(listOf("1 EL", "2 EL", "3 EL"), RecipeScan.choices(oil).map { it.first })
        assertEquals(oil.food.kcal * 1.5, oil.withGrams(30.0).food.kcal, 0.01)
        // Petersilie ohne Menge ist keine Frage wert
        val herb = Ingredient(FoodItem("Petersilie", 10.0, 5.0), "Petersilie", hasAmount = false)
        assertTrue(RecipeScan.toAsk(d.copy(items = listOf(herb))).isEmpty())
    }

    @Test fun zweite_seite_kommt_dazu() {
        val a = RecipeSamples.draft().copy(portions = null, portionsText = "")
        val b = RecipeDraft("Zubereitung", 6.0, "6 Portionen", listOf(a.items[0], Ingredient(FoodItem("Senf", 10.0, 10.0), "1 TL Senf")))
        val both = a + b
        assertEquals("Linsensuppe", both.name)
        assertEquals(6.0, both.portions!!, 0.0)
        assertEquals(7, both.items.size)
    }

    @Test fun unlesbares_foto() {
        assertNull(RecipeScan.parse("""{"zutaten":[]}"""))
        assertNull(RecipeScan.parse("Ich sehe kein Rezept."))
        val d = RecipeScan.parse("""{"name":null,"portionen":"4 Personen","zutaten":[{"text":"Butter","name":"Butter","gramm":null,"sicher":false},{"name":""}]}""")!!
        assertEquals("", d.name)
        assertEquals(4.0, d.portions!!, 0.0)
        assertEquals(1, d.items.size)
        assertFalse(d.items[0].hasAmount)
        assertFalse(d.items[0].sure)
        assertEquals(listOf(0), RecipeScan.toAsk(d))
        assertNull(RecipeScan.parse("""{"portionen":0,"zutaten":[{"name":"Mehl","gramm":500}]}""")!!.portions)
    }

    @Test fun speichern_und_lesen_mit_zucker_und_ballaststoffen() {
        val r = RecipeSamples.draft().recipe(4.0, 7)
        assertEquals(r, Recipes.fromJson(Recipes.toJson(listOf(r))).single())
        assertEquals(r.sugarG!! / 4, r.template(1.0).sugarG, 0.001)
        // ältere Rezepte ohne diese Angaben: lieber nichts zeigen als eine zu kleine Summe
        val old = Recipe(1, "Chili", 4.0, listOf(RecipeItem("Hack", 500.0, 1200.0), RecipeItem("Mais", 100.0, 80.0, sugarG = 3.0)))
        assertNull(old.sugarG)
        assertEquals(old, Recipes.fromJson(Recipes.toJson(listOf(old))).single())
        assertNotNull(Recipes.match("eine Portion Linsensuppe", listOf(r)))
    }
}
