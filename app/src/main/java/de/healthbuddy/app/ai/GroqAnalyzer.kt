package de.healthbuddy.app.ai

import de.healthbuddy.app.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Groq (OpenAI-kompatible Schnittstelle), nur für Text: im kostenlosen Tarif gibt es kein Bildmodell.
 * Groq verlangt ein Konto ab 18; bei jüngeren Profilen nur mit dem Schlüssel eines Elternteils.
 */
class GroqAnalyzer(private val prefs: Prefs, private val costs: CostTracker) {
    val isConfigured: Boolean get() = prefs.groqApiKey.isNotBlank()

    suspend fun analyzeText(text: String, own: List<String> = emptyList()): FoodAnalysis {
        if (!isConfigured) throw AiUnavailableException("Kein Groq-Schlüssel eingetragen (Einstellungen).")
        val model = prefs.groqModel
        val request = JSONObject()
            .put("model", model)
            .put("temperature", 0.2)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", FoodPrompt.forText(text, own))))
        if (model.startsWith("openai/gpt-oss")) request.put("reasoning_effort", "low")

        val body = withContext(Dispatchers.IO) {
            val conn = (URL("$BASE/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer ${prefs.groqApiKey}")
            }
            conn.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
            readBody(conn)
        }
        val json = JSONObject(body)
        val usage = json.optJSONObject("usage")
        // kostenloser Tarif: 0 $, aber jede Anfrage wird gezählt (Tageslimit)
        costs.record("groq/$model", "Text", usage?.optInt("prompt_tokens") ?: 0, usage?.optInt("completion_tokens") ?: 0, 0.0, 0.0)
        val content = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            ?: throw IllegalStateException("Groq hat keine Antwort geliefert.")
        return FoodPrompt.parse(content, source = "Groq ($model)", costUsd = 0.0)
    }

    /** Freier Text mit Systemanweisung (Coach, Ideen). */
    suspend fun chat(system: String, user: String, json: Boolean = false, kind: String = "Coach"): String {
        if (!isConfigured) throw AiUnavailableException("Kein Groq-Schlüssel eingetragen (Einstellungen).")
        val model = prefs.groqModel
        val request = JSONObject()
            .put("model", model)
            .put("temperature", 0.5)
            .put(
                "messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user)),
            )
        if (json) request.put("response_format", JSONObject().put("type", "json_object"))
        // Der Coach soll die Daten mit den Regeln abgleichen, dafür darf er etwas länger nachdenken
        if (model.startsWith("openai/gpt-oss")) request.put("reasoning_effort", if (kind == "Coach") "medium" else "low")
        val body = withContext(Dispatchers.IO) {
            val conn = (URL("$BASE/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer ${prefs.groqApiKey}")
            }
            conn.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
            readBody(conn)
        }
        val obj = JSONObject(body)
        val usage = obj.optJSONObject("usage")
        costs.record("groq/$model", kind, usage?.optInt("prompt_tokens") ?: 0, usage?.optInt("completion_tokens") ?: 0, 0.0, 0.0)
        return obj.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Groq hat keine Antwort geliefert.")
    }

    /** Listet die Textmodelle des Schlüssels (für die Einstellungen). */
    suspend fun listModels(key: String = prefs.groqApiKey): List<String> = withContext(Dispatchers.IO) {
        val conn = (URL("$BASE/models").openConnection() as HttpURLConnection).apply {
            setRequestProperty("Authorization", "Bearer $key")
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        val arr = JSONObject(readBody(conn)).optJSONArray("data") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("id") }
            .filter { id -> listOf("whisper", "guard", "orpheus", "tts").none { it in id } }
            .sorted()
    }

    private fun readBody(conn: HttpURLConnection): String {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code == 429) throw AiUnavailableException("Groq: Tageslimit erreicht. Ich nehme die lokale KI.")
        if (code == 401) throw AiUnavailableException("Groq: Schlüssel ungültig (Einstellungen prüfen).")
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(text).optJSONObject("error")?.optString("message") }.getOrNull()
            throw AiUnavailableException("Groq-Fehler $code: ${msg ?: text.take(200)}")
        }
        return text
    }

    companion object {
        private const val BASE = "https://api.groq.com/openai/v1"
        const val DEFAULT_MODEL = "openai/gpt-oss-120b"
    }
}
