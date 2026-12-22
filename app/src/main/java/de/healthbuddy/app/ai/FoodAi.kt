package de.healthbuddy.app.ai

import android.content.Context
import android.graphics.Bitmap
import de.healthbuddy.app.AiProvider
import de.healthbuddy.app.Prefs

/**
 * Einstiegspunkt für die Essens-Erkennung. Wählt je nach Einstellung
 * Gemini Nano (lokal) oder Gemini Cloud und fällt bei "Automatisch" auf die Cloud zurück.
 */
/** Antwort einer freien KI-Anfrage. */
data class AiReply(val text: String, val source: String, val costUsd: Double = 0.0)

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

    /**
     * Freie Anfrage (Coach, Speisekarte, Ideen) an die eingestellte KI, mit Rückfall wie beim Essen.
     * Fotos gehen bevorzugt an Gemini Cloud (liest Schrift viel besser), sonst an Nano.
     */
    suspend fun ask(system: String, user: String, image: Bitmap? = null, json: Boolean = false, kind: String = "Coach", ignoreLimit: Boolean = false): AiReply {
        val prompt = system + "\n\n" + user
        if (image != null) {
            val cloudFirst = prefs.aiProvider != AiProvider.NANO && cloud.isConfigured
            if (cloudFirst) {
                val (t, c) = cloud.generate(prompt, image, json, kind, ignoreLimit)
                return AiReply(t, "Gemini Cloud", c)
            }
            return AiReply(nano.generate(prompt, image), GeminiNanoAnalyzer.SOURCE)
        }
        if (useGroq) {
            try {
                return AiReply(groq.chat(system, user, json, kind), "Groq")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
        }
        suspend fun viaCloud(): AiReply { val (t, c) = cloud.generate(prompt, null, json, kind, ignoreLimit); return AiReply(t, "Gemini Cloud", c) }
        return when (prefs.aiProvider) {
            AiProvider.CLOUD -> viaCloud()
            AiProvider.NANO -> AiReply(nano.generate(prompt), GeminiNanoAnalyzer.SOURCE)
            else -> try {
                AiReply(nano.generate(prompt), GeminiNanoAnalyzer.SOURCE)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                if (cloud.isConfigured) viaCloud()
                else throw AiUnavailableException("Lokale KI nicht nutzbar (${e.message}). Mit einem Gemini- oder Groq-Schlüssel (Einstellungen) geht es trotzdem.")
            }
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
