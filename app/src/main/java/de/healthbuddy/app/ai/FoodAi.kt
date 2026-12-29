package de.healthbuddy.app.ai

import android.content.Context
import android.graphics.Bitmap
import de.healthbuddy.app.AiProvider
import de.healthbuddy.app.Prefs
import de.healthbuddy.app.food.Dishes
import de.healthbuddy.app.food.FoodTemplates
import de.healthbuddy.app.food.OwnFoods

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

    /** Selbst angelegte Lebensmittel, jedes Mal frisch gelesen (auch für die App-Funktionen). */
    private fun ownFoods() = OwnFoods.fromJson(prefs.ownFoodsJson)

    /** „Meine Gerichte“ und Favoriten mit der gesagten Menge. */
    private fun dishesFor(text: String, own: List<de.healthbuddy.app.food.OwnFood>) =
        Dishes.forSpeech(FoodTemplates.fromJson(prefs.favoritesJson), Dishes.fromJson(prefs.dishesJson), own, text)

    suspend fun analyzeText(text: String, ignoreLimit: Boolean = false): FoodAnalysis {
        ensureBls()
        val own = ownFoods()
        val dishes = dishesFor(text, own)
        // eigene Lebensmittel und Gerichte werden gleich gesucht, nur die Werte kommen später getrennt dazu
        val known = own + Dishes.asOwn(dishes)
        val names = OwnFoods.relevantNames(known, text)
        return try {
            val viaGroq = if (useGroq) try { groq.analyzeText(text, names) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null } else null
            viaGroq ?: run(
                local = { nano.analyzeText(text, names) },
                remote = { cloud.analyzeText(text, ignoreLimit, names) },
            )
        } catch (e: IllegalStateException) {
            // Antwort unlesbar: nicht abbrechen, sondern den Text zum Selbst-Ausfüllen anbieten
            FoodAnalysis(isFood = true, title = text, items = emptyList(), source = "Ohne KI-Schätzung (${e.message})")
        }.let { a ->
            // Gesagtes ist immer Essen; erkennt die KI nichts, bleibt der Text als Eintrag zum Ausfüllen
            val items = a.items.ifEmpty { OwnFoods.fromText(text, known) }
            if (items.isNotEmpty()) Dishes.values(finish(a.copy(isFood = true, items = brands(OwnFoods.recognize(items, text, known))), text, own), dishes)
            else a.copy(isFood = true, title = text, items = listOf(FoodItem(text, 0.0, 0.0)))
        }
    }

    suspend fun analyzePhoto(bitmap: Bitmap, hint: String? = null, ignoreLimit: Boolean = false): FoodAnalysis {
        ensureBls()
        val own = ownFoods()
        // Auf dem Foto kann alles sein: alle Namen mitgeben, höchstens 30
        val names = own.map { it.name }.take(30)
        return run(
            local = { nano.analyzePhoto(bitmap, hint, names) },
            remote = { cloud.analyzePhoto(bitmap, hint, ignoreLimit, names) },
        ).let { a ->
            // Foto + Satz: der Satz sagt, was es ist und wie viel gesagt wurde, das Foto zeigt den Rest
            if (!hint.isNullOrBlank() && a.items.isNotEmpty()) {
                val dishes = dishesFor(hint, own)
                Dishes.values(finish(a.copy(isFood = true, items = brands(OwnFoods.recognize(a.items, hint, own + Dishes.asOwn(dishes)))), hint, own), dishes)
            }
            else Plausibility.fix(a.copy(items = OwnFoods.recognize(a.items, null, own).map { OwnFoods.values(Bls.apply(it), own) }))
        }
    }

    /**
     * Freie Anfrage (Coach, Speisekarte, Ideen) an die eingestellte KI, mit Rückfall wie beim Essen.
     * Fotos gehen bevorzugt an Gemini Cloud (liest Schrift viel besser), sonst an Nano.
     */
    suspend fun ask(system: String, user: String, image: Bitmap? = null, json: Boolean = false, kind: String = "Coach", ignoreLimit: Boolean = false, temperature: Double = 0.5,
        /** Fassung für KIs im Internet, ohne Privates, das auf dem Handy bleiben soll. */
        cloudUser: String = user,
    ): AiReply {
        val prompt = system + "\n\n" + user
        if (image != null) {
            val cloudFirst = prefs.aiProvider != AiProvider.NANO && cloud.isConfigured
            if (cloudFirst) {
                val (t, c) = cloud.generate(prompt, image, json, kind, ignoreLimit, temperature)
                return AiReply(t, "Gemini Cloud", c)
            }
            return AiReply(nano.generate(prompt, image, temperature.toFloat()), GeminiNanoAnalyzer.SOURCE)
        }
        if (useGroq) {
            try {
                return AiReply(groq.chat(system, cloudUser, json, kind), "Groq")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
        }
        suspend fun viaCloud(): AiReply { val (t, c) = cloud.generate(system + "\n\n" + cloudUser, null, json, kind, ignoreLimit); return AiReply(t, "Gemini Cloud", c) }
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

    /**
     * Beste bekannte Nährwerte für ein erkanntes Lebensmittel: eigenes Lebensmittel, Marke, Tabelle, sonst KI.
     * Protein-Produkte bekommen nie die Werte ihrer normalen Variante aus der Tabelle.
     */
    suspend fun bestValues(item: FoodItem, own: List<de.healthbuddy.app.food.OwnFood>): FoodItem {
        val known = OwnFoods.recognize(listOf(item), null, own).first()
        if (OwnFoods.isOwn(known.ref)) return OwnFoods.values(known, own)
        val brand = brands(listOf(item)).first()
        return if (brand.ref != null || de.healthbuddy.app.food.Fridge.isProteinProduct(item.name)) brand else Plausibility.fix(Bls.apply(brand))
    }

    /**
     * Rezept vom Foto oder Screenshot. Mit Gemini-Schlüssel liest die Cloud das Bild; sonst liest das Handy den Text
     * und Groq oder die eigene Zutatenliste ([RecipeText]) versteht ihn. Handschrift ohne Schlüssel: Gemini Nano schreibt ab.
     */
    suspend fun readRecipe(bmp: Bitmap, ignoreLimit: Boolean = false): de.healthbuddy.app.food.RecipeDraft? {
        ensureBls()
        val scan = de.healthbuddy.app.food.RecipeScan
        var problem: Exception? = null
        suspend fun <T> attempt(block: suspend () -> T?): T? = try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: CostLimitException) { throw e } catch (e: Exception) { problem = problem ?: e; null }

        if (prefs.aiProvider != AiProvider.NANO && cloud.isConfigured) {
            val (sys, user) = scan.prompt()
            attempt { scan.parse(cloud.generate(sys + "\n\n" + user, bmp, json = true, kind = "Rezept", ignoreLimit = ignoreLimit, temperature = 0.0).first) }?.let { return it }
        }
        val rows = attempt { TextReader.read(bmp) }.orEmpty()
        val listed = de.healthbuddy.app.food.RecipeText.parse(rows)
        val text = de.healthbuddy.app.food.RecipeText.order(rows).joinToString("\n")
        if (useGroq && text.length >= 20) {
            val (sys, user) = scan.promptText(text)
            attempt { scan.parse(groq.chat(sys, user, json = true, kind = "Rezept")) }?.takeIf { it.items.size * 2 >= (listed?.items?.size ?: 0) }?.let { d ->
                return if (d.portions == null && listed?.portions != null) d.copy(portions = listed.portions, portionsText = listed.portionsText) else d
            }
        }
        if (listed != null && listed.items.size >= de.healthbuddy.app.food.RecipeText.SURE) return listed
        val copied = attempt { de.healthbuddy.app.food.RecipeText.parseLines(nano.generate(scan.COPY, bmp, 0f).lines()) }
        val best = listOfNotNull(listed, copied).maxByOrNull { it.items.size }
        // nichts gelesen und unterwegs ist etwas schiefgegangen: das sagen, statt das Foto zu bemängeln
        if (best == null && text.length < 20) problem?.let { throw it }
        return best
    }

    /** Zutat eines Rezepts: eigenes Lebensmittel, Marke, dann die Tabelle für rohe Zutaten, sonst KI. */
    suspend fun ingredient(i: de.healthbuddy.app.food.Ingredient, own: List<de.healthbuddy.app.food.OwnFood>): de.healthbuddy.app.food.Ingredient {
        ensureBls()
        val known = OwnFoods.recognize(listOf(i.food), null, own).first()
        val food = when {
            i.food.grams <= 0 -> i.food
            OwnFoods.isOwn(known.ref) -> OwnFoods.values(known, own)
            else -> brands(listOf(i.food)).first().let { b ->
                if (b.ref != null) b else de.healthbuddy.app.food.RecipeScan.raw(i.food, i.text) ?: Plausibility.fix(Bls.apply(i.food))
            }
        }
        return de.healthbuddy.app.food.RecipeScan.details(i.copy(food = food))
    }

    /** Markenprodukte bei Open Food Facts nachschlagen (nur mit Netz, sonst bleibt alles). */
    private suspend fun brands(items: List<FoodItem>): List<FoodItem> =
        if (items.none { it.brand != null }) items
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { items.map { OpenFoodFacts.apply(it) } }

    companion object {
        /**
         * Gemeinsamer Abschluss (auch für den KI-Test): Mengen nach dem Gesagten, BLS-Nährwerte, Gelerntes, Plausibilität.
         * Eigene Lebensmittel haben Vorrang, auch wenn erst das Gelernte zu ihrem Namen führt.
         */
        fun finish(a: FoodAnalysis, text: String, own: List<de.healthbuddy.app.food.OwnFood> = emptyList()): FoodAnalysis =
            Plausibility.fix(a.copy(items = de.healthbuddy.app.food.Portions.fitToSpoken(a.items, text).map { Bls.apply(it) }
                .map { if (OwnFoods.isOwn(it.ref)) it else de.healthbuddy.app.food.Learned.apply(it, text) }
                .map { OwnFoods.values(it, own) }))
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
