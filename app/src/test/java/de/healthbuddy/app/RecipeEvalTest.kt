package de.healthbuddy.app

import de.healthbuddy.app.food.RecipeScan
import de.healthbuddy.app.food.RecipeText
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

/** Schickt erkannten Rezepttext wie die App an Groq. Läuft nur im Workflow „KI-Test“ mit provider = rezept. */
class RecipeEvalTest {
    @Test fun waffeln() {
        val key = System.getenv("GROQ_API_KEY").orEmpty()
        assumeTrue(System.getenv("EVAL_PROVIDER") == "rezept" && key.isNotBlank())
        RecipeSamples.load()
        val (system, user) = RecipeScan.promptText(RecipeText.order(RecipeTextTest().waffles).joinToString("\n"))
        val request = JSONObject().put("model", "openai/gpt-oss-120b").put("temperature", 0.5).put("reasoning_effort", "low").put("response_format", JSONObject().put("type", "json_object"))
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", system)).put(JSONObject().put("role", "user").put("content", user)))
        val c = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 60_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8"); setRequestProperty("Authorization", "Bearer $key"); setRequestProperty("User-Agent", "HealthBuddy-Test")
        }
        c.outputStream.use { it.write(request.toString().toByteArray()) }
        check(c.responseCode in 200..299) { "${c.responseCode} ${c.errorStream?.bufferedReader()?.readText()?.take(200)}" }
        val d = RecipeScan.parse(JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content"))!!
        val v = d.items.map(RecipeSamples::values)
        val out = "${d.name} | ${d.portions} | ${d.portionsText}\n" + v.joinToString("\n") { "${it.text} | ${it.food.name} ${it.food.grams} g ${it.food.kcal.toInt()} kcal | ${it.food.ref}" } + "\nSumme ${v.sumOf { it.food.kcal }.toInt()} kcal"
        println("::notice title=Rezept::" + out.replace("%", "%25").replace("\n", "%0A"))
    }
}
