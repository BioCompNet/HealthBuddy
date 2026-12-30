package de.healthbuddy.app.food

import org.json.JSONArray
import org.json.JSONObject

/** Eine Zutat eines Rezepts mit ihren Nährwerten für die ganze Menge. */
data class RecipeItem(
    val name: String,
    val grams: Double,
    val kcal: Double,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    /** null = nicht bekannt (ältere und eingetippte Rezepte). */
    val sugarG: Double? = null,
    val fiberG: Double? = null,
)

/** Eigenes Rezept: einmal alle Zutaten, danach „eine Portion Chili“ mit exakten Werten. */
data class Recipe(
    val id: Long,
    val name: String,
    val portions: Double,
    val items: List<RecipeItem>,
    val emoji: String = "🍲",
) {
    val kcal get() = items.sumOf { it.kcal }
    val proteinG get() = items.sumOf { it.proteinG }
    val carbsG get() = items.sumOf { it.carbsG }
    val fatG get() = items.sumOf { it.fatG }
    /** Nur, wenn es für jede Zutat bekannt ist, sonst wäre die Summe zu klein. */
    val sugarG: Double? get() = sumAll { it.sugarG }
    val fiberG: Double? get() = sumAll { it.fiberG }
    private fun sumAll(v: (RecipeItem) -> Double?): Double? = items.map(v).takeIf { l -> l.isNotEmpty() && l.all { it != null } }?.sumOf { it ?: 0.0 }
    private val p get() = portions.coerceAtLeast(0.5)
    val kcalPerPortion get() = kcal / p
    val proteinPerPortion get() = proteinG / p

    /** Eintrag für [n] Portionen, z. B. „Chili con Carne (1½ Portionen)“. */
    fun template(n: Double): FoodTemplate = FoodTemplate(
        "$name (${Recipes.portionText(n)})", kcal / p * n, proteinG / p * n, carbsG / p * n, fatG / p * n,
        sugarG = (sugarG ?: 0.0) / p * n,
    )
}

object Recipes {
    /** Herkunft der Werte: eigenes Rezept. */
    const val REF = "Rezept"

    fun toJson(list: List<Recipe>): String = JSONArray(
        list.map { r ->
            JSONObject().put("id", r.id).put("name", r.name).put("portions", r.portions).put("emoji", r.emoji).put(
                "items",
                JSONArray(r.items.map { JSONObject().put("n", it.name).put("g", it.grams).put("k", it.kcal).put("p", it.proteinG).put("c", it.carbsG).put("f", it.fatG)
                    .apply { it.sugarG?.let { v -> put("s", v) }; it.fiberG?.let { v -> put("b", v) } } }),
            )
        },
    ).toString()

    fun fromJson(json: String): List<Recipe> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val items = o.optJSONArray("items") ?: JSONArray()
            Recipe(
                o.optLong("id"), o.optString("name"), o.optDouble("portions", 1.0),
                (0 until items.length()).mapNotNull { j ->
                    val it = items.optJSONObject(j) ?: return@mapNotNull null
                    RecipeItem(it.optString("n"), it.optDouble("g", 0.0), it.optDouble("k", 0.0), it.optDouble("p", 0.0), it.optDouble("c", 0.0), it.optDouble("f", 0.0),
                        if (it.has("s")) it.optDouble("s", 0.0) else null, if (it.has("b")) it.optDouble("b", 0.0) else null)
                },
                o.optString("emoji", "🍲"),
            ).takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun portionText(n: Double): String {
        val whole = n.toInt()
        val half = n - whole >= 0.5
        val num = when {
            whole == 0 && half -> "½"
            half -> "$whole½"
            else -> "$whole"
        }
        return "$num ${if (n > 1.0) "Portionen" else "Portion"}"
    }

    private val NUMBERS = mapOf(
        "eine" to 1.0, "ein" to 1.0, "einen" to 1.0, "1" to 1.0, "zwei" to 2.0, "2" to 2.0, "drei" to 3.0, "3" to 3.0,
        "halbe" to 0.5, "eine halbe" to 0.5, "½" to 0.5, "anderthalb" to 1.5, "eineinhalb" to 1.5, "1,5" to 1.5, "1.5" to 1.5,
    )

    /** Passendes Emoji zum Rezeptnamen. */
    fun emojiFor(name: String): String {
        val n = name.lowercase()
        return when {
            listOf("chili", "eintopf", "suppe", "curry", "gulasch").any { it in n } -> "🍲"
            listOf("nudel", "pasta", "spaghetti", "lasagne", "bolognese").any { it in n } -> "🍝"
            listOf("salat", "bowl").any { it in n } -> "🥗"
            listOf("pizza", "flammkuchen").any { it in n } -> "🍕"
            listOf("auflauf", "gratin").any { it in n } -> "🥘"
            listOf("kuchen", "muffin", "torte").any { it in n } -> "🍰"
            listOf("müsli", "porridge", "overnight").any { it in n } -> "🥣"
            listOf("burger", "wrap", "taco").any { it in n } -> "🌯"
            listOf("reis", "risotto").any { it in n } -> "🍛"
            listOf("shake", "smoothie").any { it in n } -> "🥤"
            else -> "🍲"
        }
    }

    /**
     * Gesagtes einem Rezept zuordnen: „eine Portion Chili“, „anderthalb Portionen Lasagne“,
     * „Chili“ oder „zwei Teller Chili“. Gibt Rezept und Portionen zurück, sonst null.
     * „Chili mit Reis“ passt absichtlich nicht: das geht wie gewohnt an die KI.
     */
    fun match(text: String, recipes: List<Recipe>): Pair<Recipe, Double>? {
        val t = text.lowercase().trim().trimEnd('.', '!').replace(Regex("\\s+"), " ")
        val amounts = NUMBERS.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        for (r in recipes) {
            val full = r.name.lowercase().trim()
            val first = full.split(" ").first().takeIf { it.length >= 4 && it != full }
            for (name in listOfNotNull(full, first)) {
                val m = Regex("^(?:($amounts) )?(?:(?:portion(?:en)?|teller|schüssel(?:n)?) )?(?:(?:von|vom|meinem|meinen|meine|mein) )?${Regex.escape(name)}$").find(t)
                    ?: continue
                return r to (NUMBERS[m.groupValues[1]] ?: 1.0)
            }
        }
        return null
    }
}
