package de.healthbuddy.app.ai

import android.content.Context
import android.graphics.Bitmap
import de.healthbuddy.app.AiProvider
import de.healthbuddy.app.Prefs

/**
 * Einstiegspunkt für die Essens-Erkennung. Wählt je nach Einstellung
 * Gemini Nano (lokal) oder Gemini Cloud und fällt bei "Automatisch" auf die Cloud zurück.
 */
class FoodAi(context: Context, private val prefs: Prefs) {
    private val appContext = context.applicationContext
    val costs = CostTracker(context)
    val nano = GeminiNanoAnalyzer(costs)
    val cloud = GeminiCloudAnalyzer(prefs, costs)
    val groq = GroqAnalyzer(prefs, costs)

    /** Groq für Text, wenn gewählt, erlaubt und eingerichtet; bei Fehlern weiter wie „Automatisch“. */
    private val useGroq get() = prefs.aiProvider == AiProvider.GROQ && prefs.groqAllowed && groq.isConfigured

    /** Lädt die Nährwerttabelle (BLS) einmalig im Hintergrund. */
    private suspend fun ensureBls() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Bls.load(appContext) }

    suspend fun analyzeText(text: String, ignoreLimit: Boolean = false): FoodAnalysis {
        ensureBls()
        return try {
            val viaGroq = if (useGroq) try { groq.analyzeText(text) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null } else null
            viaGroq ?: run(
                local = { nano.analyzeText(text) },
                remote = { cloud.analyzeText(text, ignoreLimit) },
            )
        } catch (e: IllegalStateException) {
            // Antwort unlesbar: nicht abbrechen, sondern den Text zum Selbst-Ausfüllen anbieten
            FoodAnalysis(isFood = true, title = text, items = emptyList(), source = "Ohne KI-Schätzung (${e.message})")
        }.let { a ->
            // Gesagtes ist immer Essen; erkennt die KI nichts, bleibt der Text als Eintrag zum Ausfüllen
            if (a.items.isNotEmpty()) finish(a.copy(isFood = true, items = brands(a.items)), text)
            else a.copy(isFood = true, title = text, items = listOf(FoodItem(text, 0.0, 0.0)))
        }
    }

    suspend fun analyzePhoto(bitmap: Bitmap, hint: String? = null, ignoreLimit: Boolean = false): FoodAnalysis {
        ensureBls()
        return run(
            local = { nano.analyzePhoto(bitmap, hint) },
            remote = { cloud.analyzePhoto(bitmap, hint, ignoreLimit) },
        ).let { a ->
            // Foto + Satz: der Satz sagt, was es ist und wie viel gesagt wurde, das Foto zeigt den Rest
            if (!hint.isNullOrBlank() && a.items.isNotEmpty()) finish(a.copy(isFood = true, items = brands(a.items)), hint)
            else Plausibility.fix(a.copy(items = a.items.map { Bls.apply(it) }))
        }
    }

    /** Markenprodukte bei Open Food Facts nachschlagen (nur mit Netz, sonst bleibt alles). */
    private suspend fun brands(items: List<FoodItem>): List<FoodItem> =
        if (items.none { it.brand != null }) items
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { items.map { OpenFoodFacts.apply(it) } }

    companion object {
        /** Gemeinsamer Abschluss (auch für den KI-Test): Mengen nach dem Gesagten, BLS-Nährwerte, Plausibilität. */
        fun finish(a: FoodAnalysis, text: String): FoodAnalysis =
            Plausibility.fix(a.copy(items = de.healthbuddy.app.food.Portions.fitToSpoken(a.items, text).map { Bls.apply(it) }
                .map { de.healthbuddy.app.food.Learned.apply(it, text) }))
    }

    private suspend fun run(
        local: suspend () -> FoodAnalysis,
        remote: suspend () -> FoodAnalysis,
    ): FoodAnalysis = when (prefs.aiProvider) {
        AiProvider.NANO -> local()
        AiProvider.CLOUD -> remote()
        AiProvider.AUTO, AiProvider.GROQ -> try {
            local()
        } catch (e: Exception) {
            if (cloud.isConfigured) remote()
            else if (e is IllegalStateException) throw e // Antwort unlesbar: Aufrufer bietet Selbst-Ausfüllen an
            else throw AiUnavailableException(
                "Lokale KI nicht nutzbar (${e.message}). Trag in den Einstellungen einen Gemini-API-Schlüssel ein, " +
                    "dann nutze ich die Cloud als Ersatz."
            )
        }
    }
}
