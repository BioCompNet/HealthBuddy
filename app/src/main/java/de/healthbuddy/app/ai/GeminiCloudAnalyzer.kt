package de.healthbuddy.app.ai

import android.graphics.Bitmap
import android.util.Base64
import de.healthbuddy.app.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

class CostLimitException(val monthUsd: Double, val limitUsd: Double) :
    Exception("Das Monatslimit für Gemini ist erreicht (%.2f $ von %.2f $).".format(monthUsd, limitUsd))

/** Gemini über die Cloud-API (Google AI Studio Schlüssel). */
class GeminiCloudAnalyzer(
    private val prefs: Prefs,
    private val costs: CostTracker,
) {
    val isConfigured: Boolean get() = prefs.geminiApiKey.isNotBlank()

    suspend fun analyzeText(text: String, ignoreLimit: Boolean = false, own: List<String> = emptyList()): FoodAnalysis =
        call(
            model = prefs.textModel,
            kind = "Text",
            parts = JSONArray().put(JSONObject().put("text", FoodPrompt.forText(text, own))),
            priceIn = prefs.textPriceIn.toDouble(),
            priceOut = prefs.textPriceOut.toDouble(),
            ignoreLimit = ignoreLimit,
        )

    suspend fun analyzePhoto(bitmap: Bitmap, hint: String?, ignoreLimit: Boolean = false, own: List<String> = emptyList()): FoodAnalysis {
        val jpeg = withContext(Dispatchers.Default) {
            val scaled = scaleDown(bitmap, 1024)
            ByteArrayOutputStream().use {
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, it)
                Base64.encodeToString(it.toByteArray(), Base64.NO_WRAP)
            }
        }
        val parts = JSONArray()
            .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", jpeg)))
            .put(JSONObject().put("text", FoodPrompt.forPhoto(hint, own)))
        return call(
            model = prefs.photoModel,
            kind = "Foto",
            parts = parts,
            priceIn = prefs.photoPriceIn.toDouble(),
            priceOut = prefs.photoPriceOut.toDouble(),
            ignoreLimit = ignoreLimit,
        )
    }

    /**
     * Freier Text (Coach, Speisekarte, Ideen): gibt Antworttext und Kosten zurück.
     * Mit [image] wird das Fotomodell genommen, sonst das Textmodell.
     */
    suspend fun generate(prompt: String, image: Bitmap? = null, json: Boolean = false, kind: String = "Coach", ignoreLimit: Boolean = false, temperature: Double = 0.5): Pair<String, Double> {
        if (!isConfigured) throw AiUnavailableException("Kein Gemini-API-Schlüssel eingetragen (Einstellungen).")
        val limit = prefs.monthlyLimitUsd.toDouble()
        val spent = costs.monthUsd()
        if (!ignoreLimit && limit >= 0 && spent >= limit) throw CostLimitException(spent, limit)
        val parts = JSONArray()
        if (image != null) {
            val jpeg = withContext(Dispatchers.Default) {
                ByteArrayOutputStream().use {
                    scaleDown(image, 1600).compress(Bitmap.CompressFormat.JPEG, 85, it)
                    Base64.encodeToString(it.toByteArray(), Base64.NO_WRAP)
                }
            }
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", jpeg)))
        }
        parts.put(JSONObject().put("text", prompt))
        val model = if (image != null) prefs.photoModel else prefs.textModel
        val config = JSONObject().put("temperature", temperature)
        if (json) config.put("responseMimeType", "application/json")
        val request = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("generationConfig", config)
        val body = withContext(Dispatchers.IO) {
            val conn = (URL("$BASE/models/$model:generateContent").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 90_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", prefs.geminiApiKey)
            }
            conn.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
            readBody(conn)
        }
        val obj = JSONObject(body)
        val usage = obj.optJSONObject("usageMetadata")
        val inTokens = usage?.optInt("promptTokenCount") ?: 0
        val outTokens = (usage?.optInt("candidatesTokenCount") ?: 0) + (usage?.optInt("thoughtsTokenCount") ?: 0)
        val cost = if (image != null) costs.record(model, kind, inTokens, outTokens, prefs.photoPriceIn.toDouble(), prefs.photoPriceOut.toDouble())
            else costs.record(model, kind, inTokens, outTokens, prefs.textPriceIn.toDouble(), prefs.textPriceOut.toDouble())
        val text = obj.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?.let { p -> (0 until p.length()).joinToString("") { p.optJSONObject(it)?.optString("text") ?: "" } }
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Gemini hat keine Antwort geliefert.")
        return text to cost
    }

    /** Listet die Modelle, die der Schlüssel nutzen darf (für die Einstellungen). */
    suspend fun listModels(): List<String> = withContext(Dispatchers.IO) {
        val conn = (URL("$BASE/models?pageSize=200").openConnection() as HttpURLConnection).apply {
            setRequestProperty("x-goog-api-key", prefs.geminiApiKey)
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        val body = readBody(conn)
        val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
        (0 until arr.length()).mapNotNull { i ->
            val m = arr.optJSONObject(i) ?: return@mapNotNull null
            val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
            if ("generateContent" in methods) m.optString("name").removePrefix("models/") else null
        }.filter { it.startsWith("gemini") }.sorted()
    }

    private suspend fun call(
        model: String,
        kind: String,
        parts: JSONArray,
        priceIn: Double,
        priceOut: Double,
        ignoreLimit: Boolean,
    ): FoodAnalysis {
        if (!isConfigured) throw AiUnavailableException("Kein Gemini-API-Schlüssel eingetragen (Einstellungen).")
        val limit = prefs.monthlyLimitUsd.toDouble()
        val spent = costs.monthUsd()
        if (!ignoreLimit && limit >= 0 && spent >= limit) throw CostLimitException(spent, limit)

        val request = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put(
                "generationConfig", JSONObject()
                    .put("temperature", 0.2)
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", FoodPrompt.responseSchema())
            )

        val body = withContext(Dispatchers.IO) {
            val conn = (URL("$BASE/models/$model:generateContent").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", prefs.geminiApiKey)
            }
            conn.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
            readBody(conn)
        }

        val json = JSONObject(body)
        val usage = json.optJSONObject("usageMetadata")
        val inTokens = usage?.optInt("promptTokenCount") ?: 0
        // Denk-Tokens werden wie Ausgabe-Tokens abgerechnet
        val outTokens = (usage?.optInt("candidatesTokenCount") ?: 0) + (usage?.optInt("thoughtsTokenCount") ?: 0)
        val cost = costs.record(model, kind, inTokens, outTokens, priceIn, priceOut)

        val text = json.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.let { p -> (0 until p.length()).joinToString("") { p.optJSONObject(it)?.optString("text") ?: "" } }
            ?: throw IllegalStateException("Gemini hat keine Antwort geliefert.")
        return FoodPrompt.parse(text, source = "Gemini Cloud ($model)", costUsd = cost)
    }

    private fun readBody(conn: HttpURLConnection): String {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(text).optJSONObject("error")?.optString("message") }.getOrNull()
            throw IllegalStateException("Gemini-Fehler $code: ${msg ?: text.take(200)}")
        }
        return text
    }

    companion object {
        private const val BASE = "https://generativelanguage.googleapis.com/v1beta"

        fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
            val longest = maxOf(bitmap.width, bitmap.height)
            if (longest <= maxSide) return bitmap
            val f = maxSide.toFloat() / longest
            return Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).toInt(), (bitmap.height * f).toInt(), true)
        }
    }
}
