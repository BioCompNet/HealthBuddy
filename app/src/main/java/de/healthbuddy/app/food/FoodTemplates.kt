package de.healthbuddy.app.food

import de.healthbuddy.app.FoodEntry
import org.json.JSONArray
import org.json.JSONObject

/** Ein Essen zum schnellen Wiederholen (Favorit oder zuletzt gegessen). */
data class FoodTemplate(
    val name: String,
    val kcal: Double,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    /** Wie oft in den letzten Wochen gegessen. */
    val count: Int = 1,
    val sugarG: Double = 0.0,
    /** Nur bei Gerichten aus dem Kochbuch. */
    val extra: Extras? = null,
) {
    /** Name ohne Menge: „Brötchen, 2 Stück“ und „Brötchen, 1 Stück“ sind dasselbe Gericht. */
    val key: String get() = AmountEdit.split(name).base.lowercase()
    /** Im Kochbuch-Code stand kein Eiweiß: dann nicht „0 g“ zeigen. */
    val proteinUnknown: Boolean get() = extra?.unknown?.contains(Macro.PROTEIN) == true && proteinG <= 0
    val proteinText: String get() = if (proteinUnknown) "Eiweiß unbekannt" else String.format(java.util.Locale.GERMANY, "%,.0f g Eiweiß", proteinG)
}

fun FoodEntry.toTemplate() = FoodTemplate(name, kcal, proteinG, carbsG, fatG, sugarG = sugarG, extra = extra)

object FoodTemplates {

    fun toJson(list: List<FoodTemplate>): String = JSONArray(
        list.map {
            JSONObject().put("name", it.name).put("kcal", it.kcal).put("p", it.proteinG).put("c", it.carbsG).put("f", it.fatG).put("s", it.sugarG).apply { it.extra?.let { x -> put("x", x.toJson()) } }
        },
    ).toString()

    fun fromJson(json: String): List<FoodTemplate> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            FoodTemplate(o.optString("name"), o.optDouble("kcal", 0.0), o.optDouble("p", 0.0), o.optDouble("c", 0.0), o.optDouble("f", 0.0), sugarG = o.optDouble("s", 0.0), extra = Extras.fromJson(o.optJSONObject("x")))
                .takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    /** Häufigste und jüngste eigene Einträge, ohne Doppelte, neueste Werte gewinnen. */
    fun recent(entries: List<FoodEntry>, limit: Int = 12): List<FoodTemplate> =
        entries.filter { it.ownEntry && it.kcal > 0 }
            .groupBy { it.toTemplate().key }
            .map { (_, list) ->
                val last = list.maxBy { it.time }
                last.toTemplate().copy(count = list.size) to last.time
            }
            .sortedWith(compareByDescending<Pair<FoodTemplate, java.time.Instant>> { it.first.count }.thenByDescending { it.second })
            .map { it.first }
            .take(limit)

    fun toggle(list: List<FoodTemplate>, t: FoodTemplate): List<FoodTemplate> =
        if (list.any { it.key == t.key }) list.filterNot { it.key == t.key } else list + t.copy(count = 1)
}
