package de.healthbuddy.app.ai

import android.graphics.Bitmap
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest

/** Zustand des lokalen Modells auf dem Handy. */
enum class NanoState(val label: String) {
    UNKNOWN("Wird geprüft …"),
    AVAILABLE("Bereit"),
    DOWNLOADABLE("Kann heruntergeladen werden"),
    DOWNLOADING("Wird heruntergeladen …"),
    UNAVAILABLE("Auf diesem Gerät nicht verfügbar"),
}

/**
 * Gemini Nano läuft direkt auf dem Handy (Pixel 9 / 10 / 11) über den Systemdienst AICore.
 * Kostenlos, offline, aber nur im Vordergrund nutzbar.
 */
class GeminiNanoAnalyzer(private val costs: CostTracker? = null) {

    private val model by lazy { Generation.getClient() }

    suspend fun state(): NanoState = runCatching {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> NanoState.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> NanoState.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> NanoState.DOWNLOADING
            else -> NanoState.UNAVAILABLE
        }
    }.getOrDefault(NanoState.UNAVAILABLE)

    /** Lädt das Modell über AICore herunter. [onProgress] bekommt Bytes oder null bei Ende. */
    suspend fun download(onProgress: (String) -> Unit) {
        model.download().collect { status ->
            when (status) {
                is DownloadStatus.DownloadStarted -> onProgress("Download gestartet …")
                is DownloadStatus.DownloadProgress ->
                    onProgress("%.0f MB geladen …".format(status.totalBytesDownloaded / 1_000_000.0))
                DownloadStatus.DownloadCompleted -> onProgress("Fertig")
                is DownloadStatus.DownloadFailed -> onProgress("Fehlgeschlagen: ${status.e.message}")
                else -> Unit
            }
        }
    }

    suspend fun analyzeText(text: String, own: List<String> = emptyList()): FoodAnalysis {
        ensureReady()
        val first = ask(FoodPrompt.forText(text, own))
        val parsed = runCatching { FoodPrompt.parse(first, SOURCE) }
        // Kleines Modell hat kein JSON geliefert: einmal mit einfachem Zeilenformat nachfragen
        val a = parsed.getOrNull()?.takeIf { it.items.isNotEmpty() }
            ?: runCatching { FoodPrompt.parse(ask(FoodPrompt.forTextSimple(text)), SOURCE) }.getOrNull()?.takeIf { it.items.isNotEmpty() }
            ?: throw (parsed.exceptionOrNull() ?: IllegalStateException("Die KI hat nichts erkannt."))
        return NutritionTable.refine(a)
    }

    /** Freier Text für Coach und Ideen (kleines Modell, kurze Antworten). */
    suspend fun generate(prompt: String, image: Bitmap? = null, temperature: Float = 0.5f): String {
        ensureReady()
        return ask(prompt, image?.let { ImagePart(GeminiCloudAnalyzer.scaleDown(it, 1024)) }, temperature = temperature)
    }

    private suspend fun ask(prompt: String, image: ImagePart? = null, temperature: Float = 0.2f): String {
        val text = TextPart(prompt)
        val config: com.google.mlkit.genai.prompt.GenerateContentRequest.Builder.() -> Unit = {
            this.temperature = temperature
            topK = 10
            candidateCount = 1
            maxOutputTokens = 600
        }
        val response = model.generateContent(
            if (image != null) generateContentRequest(image, text, config) else generateContentRequest(text, config),
        )
        val out = response.candidates.firstOrNull()?.text ?: throw AiUnavailableException("Gemini Nano hat keine Antwort geliefert.")
        // Nano nennt keine Tokenzahlen: grob 4 Zeichen pro Token, ein Bild etwa 260 Tokens
        costs?.record("nano", if (image != null) "Foto" else "Text", prompt.length / 4 + (if (image != null) 260 else 0), out.length / 4, 0.0, 0.0)
        return out
    }

    suspend fun analyzePhoto(bitmap: Bitmap, hint: String?, own: List<String> = emptyList()): FoodAnalysis {
        ensureReady()
        val scaled = GeminiCloudAnalyzer.scaleDown(bitmap, 768)
        return NutritionTable.refine(FoodPrompt.parse(ask(FoodPrompt.forPhoto(hint, own), ImagePart(scaled)), SOURCE))
    }

    private suspend fun ensureReady() {
        val s = state()
        if (s != NanoState.AVAILABLE) throw AiUnavailableException("Gemini Nano: ${s.label}")
    }

    companion object {
        const val SOURCE = "Gemini Nano (lokal)"
    }
}
