package de.healthbuddy.app

import de.healthbuddy.app.ai.FoodPrompt
import de.healthbuddy.app.ai.Plausibility
import de.healthbuddy.app.food.Portions
import de.healthbuddy.app.food.Units
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Prüft die Kalorien-Schätzung mit Alltagssätzen gegen Groq, genau wie die App:
 * gleicher Prompt, danach Mengen nach dem Gesagten (fitToSpoken) und Plausibilitätscheck.
 * Läuft nur, wenn GROQ_API_KEY gesetzt ist (GitHub-Secret im Workflow „KI-Test“), sonst übersprungen.
 * Ergebnis: app/build/eval/report.md
 */
class FoodEvalTest {
    /** Satz und erwarteter Bereich der Gesamt-kcal (großzügig, typische deutsche Portionen). */
    private val cases = listOf(
        "2 Brötchen mit Salami" to 420..750,
        "ein Toast mit Butter und Marmelade" to 120..270,
        "Müsli mit Milch" to 250..520,
        "eine Banane" to 80..130,
        "ein Apfel" to 50..110,
        "Kaffee mit Milch" to 5..60,
        "ein Cappuccino" to 50..140,
        "Latte Macchiato mit Hafermilch" to 80..220,
        "200 g Magerquark mit Beeren" to 150..260,
        "300 ml Milch" to 120..210,
        "einen halben Liter Cola" to 190..230,
        "Spaghetti Bolognese" to 550..950,
        "eine Portion Pommes mit Ketchup" to 380..650,
        "Currywurst mit Pommes" to 700..1150,
        "ein Döner" to 600..950,
        "eine Pizza Margherita" to 700..1150,
        "zwei Stück Pizza Salami" to 350..700,
        "Schnitzel mit Pommes und Salat" to 850..1400,
        "Hähnchenbrust mit Reis und Brokkoli" to 450..800,
        "ein Big Mac" to 470..580,
        "kleine Pommes bei McDonalds" to 200..280,
        "Leberkäsbrötchen" to 380..650,
        "eine Brezel mit Butter" to 250..420,
        "zwei Spiegeleier mit Speck" to 300..550,
        "Rührei aus 3 Eiern" to 230..420,
        "Haferflocken mit Banane und Milch" to 350..620,
        "ein Joghurt mit Honig" to 120..320,
        "eine Handvoll Nüsse" to 150..260,
        "ein Snickers" to 220..300,
        "eine Tafel Schokolade" to 500..560,
        "ein Stück Käsekuchen" to 220..450,
        "ein Stück Apfelkuchen mit Sahne" to 300..560,
        "zwei Kugeln Eis" to 140..300,
        "ein Glas Rotwein" to 110..180,
        "zwei Bier" to 280..480,
        "ein Weizen" to 180..270,
        "eine Gemüsesuppe" to 90..260,
        "Linsensuppe mit Würstchen" to 400..750,
        "Kartoffelsalat mit zwei Würstchen" to 600..950,
        "Lachs mit Kartoffeln" to 480..800,
        "Salat mit Thunfisch" to 220..520,
        "Caesar Salad" to 350..650,
        "8 Stück Sushi" to 280..450,
        "Gyros mit Pommes und Tzatziki" to 900..1450,
        "Bratwurst im Brötchen mit Senf" to 400..620,
        "ein Wurstbrot" to 170..330,
        "zwei Käsebrote" to 420..720,
        "ein Nutellabrot" to 200..360,
        "Mettbrötchen" to 250..420,
        "Matt Brötchen" to 250..420,
        "Avocado-Toast" to 230..480,
        "ein Smoothie" to 120..260,
        "ein Glas Orangensaft" to 80..110,
        "Proteinshake mit Wasser" to 100..160,
        "Proteinshake mit Milch" to 200..340,
        "eine Handvoll Gummibärchen" to 70..180,
        "eine halbe Tüte Chips" to 300..550,
        "Lasagne" to 600..950,
        "Käsespätzle" to 700..1150,
        "Schweinebraten mit Knödel und Soße" to 800..1250,
        "Frikadelle mit Kartoffelpüree" to 480..800,
        "zum Frühstück zwei Brötchen, eins mit Käse und eins mit Marmelade, und einen Kaffee mit Milch" to 500..820,
        "ne Laugenstange" to 190..310,
        "Bowl mit Reis, Lachs, Avocado und Edamame" to 600..950,
        "Wrap mit Hähnchen" to 380..680,
        // zusammengesetzte Gerichte: ein Gericht, in echte Zutaten zerlegt
        "Hamburger Bowl" to 550..950,
        "ein Snickers" to 220..270,
        "eine Packung Haribo Goldbären 200 g" to 620..720,
        "ein Müller Milchreis Klassik" to 170..280,
        "Burrito Bowl" to 600..1000,
        "Poke Bowl mit Lachs" to 500..850,
        "Chili con Carne" to 450..800,
        "Hähnchen-Curry mit Reis" to 600..950,
        "Toast Hawaii" to 250..450,
        "ein Flammkuchen" to 600..1000,
        "Kaiserschmarrn" to 600..1000,
        "Strammer Max" to 450..750,
        "Ofenkartoffel mit Kräuterquark" to 300..600,
        "Cheeseburger mit Pommes" to 700..1100,
        "Gulasch mit Nudeln" to 600..1000,
        "Fischstäbchen mit Kartoffelpüree" to 500..800,
        "zwei Pfannkuchen mit Apfelmus" to 400..750,
        "Milchreis mit Zimt und Zucker" to 300..550,
        "Tomate Mozzarella" to 250..500,
        "9 Chicken Nuggets" to 380..480,
        "Nudelsalat" to 400..750,
        "Bauernfrühstück" to 550..900,
        "Wiener Schnitzel mit Bratkartoffeln" to 900..1400,
    )

    /** Diese Einträge dürfen nicht entstehen (Gerichtname falsch zerlegt). */
    private val forbidden = mapOf(
        "Hamburger Bowl" to listOf("hamburger", "bowl"),
        "Burrito Bowl" to listOf("burrito", "bowl"),
        "Poke Bowl mit Lachs" to listOf("poke", "bowl"),
        "Toast Hawaii" to listOf("hawaii"),
        "Strammer Max" to listOf("max", "strammer max"),
        "Tomate Mozzarella" to listOf("tomate mozzarella"),
    )

    private fun ask(key: String, model: String, text: String): Pair<String, Long> {
        val req = JSONObject()
            .put("model", model)
            .put("temperature", 0.2)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", FoodPrompt.forText(text))))
        if (model.startsWith("openai/gpt-oss")) req.put("reasoning_effort", "low")
        var wait = 4000L
        repeat(5) {
            val t0 = System.currentTimeMillis()
            val c = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 60000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $key")
            }
            c.outputStream.use { it.write(req.toString().toByteArray()) }
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            val ms = System.currentTimeMillis() - t0
            if (code == 429) {
                // kurzes Minutenlimit: warten; Tageslimit (lange Wartezeit): abbrechen statt ewig zu hängen
                val after = c.getHeaderField("retry-after")?.toDoubleOrNull() ?: 0.0
                if (after > 30 || body.contains("per day", ignoreCase = true)) throw DailyLimit(body.take(200))
                Thread.sleep(maxOf(wait, (after * 1000).toLong())); wait *= 2; return@repeat
            }
            check(code in 200..299) { "Groq $code: ${body.take(300)}" }
            return JSONObject(body).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content") to ms
        }
        error("Groq: Rate-Limit")
    }

    private class DailyLimit(msg: String) : Exception(msg)

    /** Gemini wie in der App: gleicher Prompt, JSON-Schema. */
    private fun askGemini(key: String, model: String, text: String): Pair<String, Long> {
        val req = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", FoodPrompt.forText(text))))))
            .put("generationConfig", JSONObject().put("temperature", 0.2).put("responseMimeType", "application/json").put("responseSchema", FoodPrompt.responseSchema()))
        var wait = 5000L
        repeat(5) {
            val t0 = System.currentTimeMillis()
            val c = (URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 60000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", key)
            }
            c.outputStream.use { it.write(req.toString().toByteArray()) }
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            val ms = System.currentTimeMillis() - t0
            if (code == 429) {
                if (body.contains("PerDay", ignoreCase = true) || body.contains("per day", ignoreCase = true)) throw DailyLimit(body.take(200))
                Thread.sleep(wait); wait *= 2; return@repeat
            }
            check(code in 200..299) { "Gemini $code: ${body.take(300)}" }
            val parts = JSONObject(body).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            return (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") } to ms
        }
        error("Gemini: Rate-Limit")
    }

    @Test fun eval() {
        // EVAL_PROVIDER: groq (Standard) oder gemini
        val gemini = System.getenv("EVAL_PROVIDER").orEmpty().equals("gemini", ignoreCase = true)
        val key = System.getenv(if (gemini) "GEMINI_API_KEY" else "GROQ_API_KEY").orEmpty()
        assumeTrue("Schlüssel fehlt, Test übersprungen", key.isNotBlank())
        val model = System.getenv("EVAL_MODEL")?.takeIf { it.isNotBlank() }
            ?: if (gemini) "gemini-flash-lite-latest" else (System.getenv("GROQ_MODEL")?.takeIf { it.isNotBlank() } ?: "openai/gpt-oss-120b")
        val only = System.getenv("EVAL_FILTER")?.takeIf { it.isNotBlank() }
        val limit = System.getenv("EVAL_LIMIT")?.toIntOrNull() ?: Int.MAX_VALUE
        val out = StringBuilder("# KI-Test mit $model\n\n| | Gesagt | Erkannt | kcal | erwartet | ms |\n|---|---|---|---|---|---|\n")
        var ok = 0; var n = 0
        for ((text, range) in cases) {
            if (only != null && only.split('|').none { text.contains(it.trim(), ignoreCase = true) }) continue
            if (n >= limit) break
            n++
            val line = try {
                val (raw, ms) = if (gemini) askGemini(key, model, text) else ask(key, model, text)
                val a = FoodPrompt.parse(raw, "Groq")
                de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
                val fixed = if (a.items.isNotEmpty()) de.healthbuddy.app.ai.FoodAi.finish(a.copy(items = a.items.map { de.healthbuddy.app.ai.OpenFoodFacts.apply(it) }), text) else a
                val total = fixed.totalKcal.roundToInt()
                val bad = forbidden[text].orEmpty().filter { f -> fixed.items.any { it.name.lowercase().trim() == f } }
                val good = total in range && bad.isEmpty()
                if (good) ok++
                val items = fixed.items.joinToString("; ") { "${it.name}${it.ref?.let { r -> " [BLS: $r]" } ?: ""} ${it.grams.roundToInt()} ${if (Units.isLiquid(it.name)) "ml" else "g"} ${it.kcal.roundToInt()}" }
                "| ${if (good) "✓" else "✗"} | $text | $items${if (bad.isNotEmpty()) " ⛔ falsch zerlegt: $bad" else ""} | $total | ${range.first}–${range.last} | $ms |"
            } catch (e: DailyLimit) {
                println("ABBRUCH Groq-Tageslimit: ${e.message}")
                out.append("\n**Abbruch: Groq-Tageslimit erreicht** (${e.message})\n")
                break
            } catch (e: Exception) {
                "| ⚠ | $text | Fehler: ${e.message?.take(120)} | – | ${range.first}–${range.last} | – |"
            }
            out.append(line).append('\n')
            println(line)
            Thread.sleep(2200) // Gratis-Tarif: max. 30 Anfragen pro Minute
        }
        out.append("\n**$ok von $n im erwarteten Bereich**\n")
        println("ERGEBNIS: $ok von $n im erwarteten Bereich")
        File("build/eval").mkdirs()
        File("build/eval/report.md").writeText(out.toString())
    }
}
