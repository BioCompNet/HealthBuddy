package de.healthbuddy.app

import de.healthbuddy.app.coach.Coach
import de.healthbuddy.app.coach.CoachData
import de.healthbuddy.app.coach.CoachDay
import de.healthbuddy.app.coach.Expert
import de.healthbuddy.app.coach.ExpertFacts
import de.healthbuddy.app.coach.Knowledge
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * Stellt dem Coach echte Fragen über Groq, mit demselben Prompt wie die App und erfundenen Daten.
 * Läuft nur im Workflow „KI-Test“ mit provider = coach. Ergebnis: app/build/eval/coach.md
 */
class CoachEvalTest {
    private val questions = listOf(
        "Wie kann ich jetzt noch schnell Routine reinkriegen?",
        "Ich kann schlecht schlafen, was sollte ich vermeiden?",
        "Wie esse ich mehr Protein?",
        "Wie werde ich mit wenig Zeit fitter?",
        "Was hilft gegen hohen Blutdruck?",
        "Wie war meine Woche?",
        "Hilft Magnesium gegen Wadenkrämpfe?",
    )

    @Test fun fragen() {
        val key = System.getenv("GROQ_API_KEY").orEmpty()
        assumeTrue(System.getenv("EVAL_PROVIDER") == "coach" && key.isNotBlank())
        val today = LocalDate.now()
        val data = CoachData(
            44, "Mann", 182, "Abnehmen", 92.0, 85.0, -0.35, -0.5, 2100, 140, 2600, today.plusDays(130),
            (14L downTo 1L).map { CoachDay(today.minusDays(it), 2000.0 + it * 25, 88.0 + it, 6000 + it * 200, if (it % 4 == 0L) 320.0 else 0.0) },
            listOf("Müsli mit Milch (350 kcal)", "Käsebrot (320 kcal)", "Kaffee (5 kcal)"), 6.3, 1, 2, 95, 68, null,
        )
        val facts = ExpertFacts(
            sleep = listOf(
                "Schlafdauer im Schnitt 6,3 h (14 Nächte).", "Im Bett meist ab 23:40 Uhr, auf gegen 6:30 Uhr.", "Schlafzeiten schwanken um ±55 min (unregelmäßig).",
                "Einschlafen dauert im Schnitt 28 min, nachts wach 35 min.", "Koffein nach 14 Uhr in den letzten 7 Tagen: 4-mal, zuletzt gestern 16:10 Uhr (Kaffee).",
                "Letztes größeres Essen meist gegen 20:30 Uhr.",
            ),
            protein = listOf(
                "Heute fehlen noch 72 g Protein.", "Protein je Mahlzeit im Schnitt: Frühstück 9 g, Mittagessen 28 g, Abendessen 34 g.",
                "Passt heute noch (geprüfte Werte, nur diese Mengenangaben verwenden): Hähnchenbrust 150 g mit Gemüse = 300 kcal, 45 g Protein; Magerquark 250 g mit Beeren = 220 kcal, 31 g Protein; Skyr 200 g = 130 kcal, 22 g Protein.",
            ),
            health = listOf("Keine Blutdruckwerte vorhanden.", "Ruhepuls zuletzt 62, Schnitt der letzten Wochen 60 pro Minute.", "Seit dem Start 3,2 kg abgenommen."),
            fitness = listOf("Ausdauer diese Woche: 95 von 150 min."),
            anchors = listOf("Verlässlichster Moment am Tag: Frühstück meist gegen 7:15 Uhr."),
        )
        val out = StringBuilder()
        questions.forEachIndexed { i, q ->
            if (i > 0) Thread.sleep(25_000) // kostenloser Tarif: 8.000 Token pro Minute
            val cards = Knowledge.pick(q)
            val text = runCatching {
                groq(key, Expert.system(cards, false, false, Knowledge.isReview(q)), Coach.user(data, emptyList(), q, facts, cards.map { it.topic }.toSet()))
            }.getOrElse { "FEHLER ${it.message}" }
            val m = Coach.message(text, "Groq", cards)
            val block = "FRAGE: $q\nKARTEN: ${cards.map { it.id }} GEGLIEDERT: ${m.answer != null} WÖRTER: ${m.text.split(Regex("\\s+")).size}\n${m.text}"
            out.appendLine(block).appendLine()
            println("::notice title=Coach ${i + 1}::" + block.replace("%", "%25").replace("\n", "%0A"))
        }
        File("build/eval").apply { mkdirs() }.resolve("coach.md").writeText(out.toString())
    }

    private fun groq(key: String, system: String, user: String): String {
        val request = JSONObject().put("model", "openai/gpt-oss-120b").put("temperature", 0.5).put("reasoning_effort", "medium")
            .put("response_format", JSONObject().put("type", "json_object"))
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", system)).put(JSONObject().put("role", "user").put("content", user)))
        val c = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 60_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("User-Agent", "HealthBuddy-Test")
        }
        c.outputStream.use { it.write(request.toString().toByteArray()) }
        val ok = c.responseCode in 200..299
        val body = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
        check(ok) { "${c.responseCode} ${body.take(200)}" }
        return JSONObject(body).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }
}
