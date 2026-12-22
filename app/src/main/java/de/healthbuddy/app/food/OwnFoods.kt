package de.healthbuddy.app.food

import de.healthbuddy.app.ai.NutritionTable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Selbst angelegtes Lebensmittel mit den Nährwerten je 100 g (oder 100 ml) von der Packung.
 * Beim Eintragen gibt man danach nur noch die Menge an. 0 bei den Makros heißt „keine Angabe“.
 */
data class OwnFood(
    val id: Long,
    val name: String,
    val kcal: Double,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val sugarG: Double = 0.0,
    val fatG: Double = 0.0,
) {
    val key: String get() = OwnFoods.key(name)
    internal val per100 get() = NutritionTable.Per100(kcal, proteinG, carbsG, fatG, sugarG)
}

object OwnFoods {
    fun key(name: String): String = name.trim().lowercase().replace(Regex("\\s+"), " ")

    fun find(list: List<OwnFood>, name: String): OwnFood? = key(name).let { k -> list.firstOrNull { it.key == k } }

    /** Treffer beim Tippen: der Name oder eines seiner Wörter beginnt mit [query]. */
    fun search(list: List<OwnFood>, query: String, limit: Int = 4): List<OwnFood> {
        val q = key(query)
        if (q.length < 2) return emptyList()
        return list.filter { f -> f.key.startsWith(q) || f.key.split(' ', ',', '-').any { it.startsWith(q) } }.take(limit)
    }

    /** Speichern: gleiche id oder gleicher Name ersetzt den alten Eintrag, sortiert nach Name. */
    fun put(list: List<OwnFood>, f: OwnFood): List<OwnFood> =
        (list.filterNot { it.id == f.id || it.key == f.key } + f.copy(name = f.name.trim())).sortedBy { it.key }

    fun toJson(list: List<OwnFood>): String = JSONArray(
        list.map {
            JSONObject().put("id", it.id).put("name", it.name).put("kcal", it.kcal)
                .put("p", it.proteinG).put("c", it.carbsG).put("s", it.sugarG).put("f", it.fatG)
        },
    ).toString()

    fun fromJson(json: String): List<OwnFood> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            OwnFood(
                o.optLong("id"), o.optString("name"), o.optDouble("kcal", 0.0),
                o.optDouble("p", 0.0), o.optDouble("c", 0.0), o.optDouble("s", 0.0), o.optDouble("f", 0.0),
            ).takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())
}
