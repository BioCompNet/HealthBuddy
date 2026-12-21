package de.healthbuddy.app.food

import de.healthbuddy.app.ai.FoodItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lernen aus Korrekturen: Ändert man im Dialog Sorte, Name, kcal oder Gramm, merkt sich die App das
 * für dieses Lebensmittel. Beim nächsten „mein Müsli“ stimmt es dann gleich.
 */
internal object Learned {
    const val REF = "Gelernt: "

    data class Entry(
        /** Name, wie man ihn zuletzt gespeichert hat („Vollkornbrötchen“). */
        val name: String,
        val kcal100: Double,
        val protein100: Double,
        val carbs100: Double,
        val fat100: Double,
        /** Übliche Menge, nur wenn man sie selbst in Gramm korrigiert hat. */
        val grams: Double?,
    )

    private val map = java.util.concurrent.ConcurrentHashMap<String, Entry>()
    var onChanged: ((String) -> Unit)? = null

    val size: Int get() = map.values.map { it.name }.toSet().size

    fun key(name: String): String = name.lowercase().trim()
        .replace(Regex("^(mein|meine|meinen|meinem|meiner|unser|unsere)\\s+"), "")
        .replace(Regex("\\s+"), " ")

    /**
     * Nach dem Speichern: [before] ist der Vorschlag, [after] das Gespeicherte.
     * [gramsCorrected]: Menge selbst in Gramm geändert, ohne gesagte Menge.
     */
    fun remember(before: FoodItem, after: FoodItem, gramsCorrected: Boolean) {
        if (after.name.isBlank() || after.grams <= 0 || after.kcal <= 0) return
        val b100 = if (before.grams > 0) before.kcal / before.grams * 100 else 0.0
        val a100 = after.kcal / after.grams * 100
        val renamed = key(before.name) != key(after.name)
        val newDensity = b100 <= 0 || kotlin.math.abs(a100 - b100) / b100 > 0.05
        if (!renamed && !newDensity && !gramsCorrected) return
        val e = Entry(
            after.name.trim(), a100, after.proteinG / after.grams * 100, after.carbsG / after.grams * 100,
            after.fatG / after.grams * 100, after.grams.takeIf { gramsCorrected },
        )
        map[key(before.name)] = e
        map[key(after.name)] = e
        onChanged?.invoke(toJson())
    }

    /** Gemerktes anwenden; die gesagte Menge („2 Brötchen“, „200 g“) gewinnt immer. */
    fun apply(item: FoodItem, text: String): FoodItem {
        val e = map[key(item.name)] ?: item.search?.let { map[key(it)] } ?: return item
        val spoken = item.count != null || Portions.nameWords(item.name).any { Portions.spokenAmount(text, it) != null }
        val g = if (!spoken && e.grams != null) e.grams else item.grams
        val f = g / 100
        return item.copy(
            name = e.name, grams = g, kcal = e.kcal100 * f, proteinG = e.protein100 * f,
            carbsG = e.carbs100 * f, fatG = e.fat100 * f, ref = REF + e.name,
        )
    }

    fun forgetAll() { map.clear(); onChanged?.invoke(toJson()) }

    fun toJson(): String = JSONArray(
        map.entries.map { (k, e) ->
            JSONObject().put("k", k).put("n", e.name).put("kcal", e.kcal100).put("p", e.protein100)
                .put("c", e.carbs100).put("f", e.fat100).apply { e.grams?.let { put("g", it) } }
        },
    ).toString()

    fun load(json: String) {
        map.clear()
        runCatching {
            val a = JSONArray(json)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                map[o.getString("k")] = Entry(
                    o.getString("n"), o.getDouble("kcal"), o.optDouble("p", 0.0), o.optDouble("c", 0.0),
                    o.optDouble("f", 0.0), if (o.has("g")) o.getDouble("g") else null,
                )
            }
        }
    }
}
