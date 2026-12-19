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
class GeminiNanoAnalyzer {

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

    suspend fun analyzeText(text: String): FoodAnalysis {
        ensureReady()
        val response = model.generateContent(
            generateContentRequest(TextPart(FoodPrompt.forText(text))) {
                temperature = 0.2f
                topK = 10
                candidateCount = 1
            }
        )
        return NutritionTable.refine(FoodPrompt.parse((response.candidates.firstOrNull()?.text ?: throw AiUnavailableException("Gemini Nano hat keine Antwort geliefert.")), SOURCE))
    }

    suspend fun analyzePhoto(bitmap: Bitmap, hint: String?): FoodAnalysis {
        ensureReady()
        val scaled = GeminiCloudAnalyzer.scaleDown(bitmap, 768)
        val response = model.generateContent(
            generateContentRequest(ImagePart(scaled), TextPart(FoodPrompt.forPhoto(hint))) {
                temperature = 0.2f
                topK = 10
                candidateCount = 1
            }
        )
        return NutritionTable.refine(FoodPrompt.parse((response.candidates.firstOrNull()?.text ?: throw AiUnavailableException("Gemini Nano hat keine Antwort geliefert.")), SOURCE))
    }

    private suspend fun ensureReady() {
        val s = state()
        if (s != NanoState.AVAILABLE) throw AiUnavailableException("Gemini Nano: ${s.label}")
    }

    companion object {
        const val SOURCE = "Gemini Nano (lokal)"
    }
}
