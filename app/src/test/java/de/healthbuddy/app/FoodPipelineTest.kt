package de.healthbuddy.app

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.ai.Plausibility
import de.healthbuddy.app.food.Portions
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Prüft ohne KI, was die App nach der KI macht: gesagte Mengen übernehmen und den richtigen
 * Eintrag in der Nährwerttabelle finden. Die KI-Antworten sind typische Antworten als Vorlage.
 * Fälle: src/test/resources/food-eval/ (Satz || KI-Name; bls; Gramm; kcal => erwartete Gramm; Teilwort des Treffers).
 */
class FoodPipelineTest {
    companion object {
        @BeforeClass @JvmStatic fun load() {
            Bls.load(File("src/main/assets/bls.tsv").readLines().asSequence())
        }
    }

    private fun lines(name: String) = javaClass.classLoader!!.getResource("food-eval/$name")!!.readText()
        .lines().filter { it.isNotBlank() && !it.startsWith("#") }

    @Test fun tabelleFindetAlltagswoerter() {
        val bad = lines("lookup.txt").mapNotNull { l ->
            val p = l.split("|").map { it.trim() }
            val r = Bls.lookup(p[0], p.getOrNull(1)?.takeIf { it.isNotEmpty() })
            val exp = p.getOrNull(2).orEmpty()
            val ok = when { exp.isEmpty() -> true; exp == "-" -> r == null; else -> r != null && exp.split("&").all { r.name.lowercase().contains(it.lowercase()) } }
            if (ok) null else "${p[0]} -> ${r?.name}"
        }
        assertTrue("Falsche Treffer:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    private fun run(file: String) {
        val bad = mutableListOf<String>()
        for (l in lines(file)) {
            val parts = l.split("||").map { it.trim() }
            val text = parts[0]
            val specs = parts.drop(1).map { s ->
                val (ai, exp) = s.split("=>").map { it.trim() }
                val a = ai.split(";").map { it.trim() }
                FoodItem(a[0], a[2].toDouble(), a[3].toDouble(), search = a[1].ifEmpty { null }) to exp.split(";").map { it.trim() }
            }
            val out = Plausibility.fix(FoodAnalysis(true, text, Portions.fitToSpoken(specs.map { it.first }, text).map { Bls.apply(it) }, "t")).items
            out.forEachIndexed { i, it ->
                val exp = specs[i].second
                val eg = exp[0].toDoubleOrNull()
                val ref = exp.getOrNull(1).orEmpty()
                val gOk = eg == null || abs(it.grams - eg) <= eg * 0.12 + 1
                val rOk = when { ref.isEmpty() -> true; ref == "-" -> it.ref == null; else -> it.ref?.lowercase()?.contains(ref.lowercase()) == true }
                if (!gOk || !rOk) bad += "„$text“: ${it.name} ${it.grams.roundToInt()} g (erwartet ${exp[0]}) [${it.ref ?: "KI"}] (erwartet $ref)"
            }
        }
        assertTrue("Abweichungen:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    /** Jede Antwort der Rückfrage-Knöpfe muss sicher in der Tabelle stehen. */
    @Test fun rueckfrageKnoepfeHabenWerte() {
        val missing = de.healthbuddy.app.food.Clarify.allOptions().filter { Bls.lookup(it) == null }
        assertTrue("ohne Tabellenwert: $missing", missing.isEmpty())
        assertTrue(de.healthbuddy.app.food.Clarify.options("2 Brötchen").size >= 2)
        assertTrue(de.healthbuddy.app.food.Clarify.options("Vollkornbrötchen").isEmpty())
    }

    /** Gelerntes wird angewandt, gesagte Mengen gewinnen trotzdem. */
    @Test fun lerntAusKorrekturen() {
        val L = de.healthbuddy.app.food.Learned
        L.forgetAll()
        L.remember(FoodItem("Müsli", 60.0, 226.0), FoodItem("Knuspermüsli", 80.0, 333.0), gramsCorrected = true)
        val a = L.apply(FoodItem("Müsli", 60.0, 220.0), "mein Müsli")
        assertTrue(a.toString(), a.name == "Knuspermüsli" && a.grams == 80.0 && abs(a.kcal - 333.0) < 1)
        val b = L.apply(FoodItem("Müsli", 100.0, 370.0), "100 g Müsli")
        assertTrue(b.toString(), b.grams == 100.0 && abs(b.kcal - 416.25) < 1)
        // nur Stückzahl geändert: nichts lernen
        L.remember(FoodItem("Apfel", 150.0, 80.0), FoodItem("Apfel", 300.0, 160.0), gramsCorrected = false)
        assertTrue(L.apply(FoodItem("Apfel", 150.0, 80.0), "ein Apfel").ref == null)
        L.forgetAll()
    }

    @Test fun mengenEinfach() = run("mengen1.txt")
    @Test fun mengenSchwierig() = run("mengen2.txt")
    @Test fun gerichteMitZutaten() = run("gerichte.txt")
}
