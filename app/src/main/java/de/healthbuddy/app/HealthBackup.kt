package de.healthbuddy.app

import org.json.JSONArray
import org.json.JSONObject

/** Zeitpunkte in Millisekunden, [offset] ist die Zeitzone in Sekunden zu UTC. */
data class SavedFood(
    val time: Long, val offset: Int, val name: String, val kcal: Double, val mealType: Int,
    val proteinG: Double = 0.0, val carbsG: Double = 0.0, val fatG: Double = 0.0, val sugarG: Double = 0.0,
    /** Nur bei Einträgen aus dem Kochbuch. */
    val extra: de.healthbuddy.app.food.Extras? = null,
)

data class SavedWorkout(
    val start: Long, val end: Long, val offset: Int, val type: Int, val title: String,
    /** Selbst eingetragene kcal, null = keine. */
    val kcal: Double? = null,
    val clientId: String? = null,
)

data class SavedWeight(val time: Long, val offset: Int, val kg: Double)

/** Eigene Einträge aus Health Connect, wie sie in der Sicherung stehen. */
data class HealthData(
    val foods: List<SavedFood> = emptyList(),
    val workouts: List<SavedWorkout> = emptyList(),
    val weights: List<SavedWeight> = emptyList(),
) {
    val size: Int get() = foods.size + workouts.size + weights.size
}

/**
 * Essen, Sport und Gewicht für die Sicherung. Health Connect speichert nur auf dem jeweiligen Handy,
 * beim Umzug müssen die Einträge deshalb mit in die Datei.
 */
object HealthBackup {
    fun toJson(d: HealthData): JSONObject = JSONObject()
        .put("foods", JSONArray(d.foods.map {
            JSONObject().put("t", it.time).put("o", it.offset).put("n", it.name).put("kcal", it.kcal).put("m", it.mealType)
                .put("p", it.proteinG).put("c", it.carbsG).put("f", it.fatG).put("s", it.sugarG).apply { it.extra?.let { x -> put("x", x.toJson()) } }
        }))
        .put("workouts", JSONArray(d.workouts.map { w ->
            JSONObject().put("a", w.start).put("b", w.end).put("o", w.offset).put("type", w.type).put("n", w.title).apply {
                w.kcal?.let { put("kcal", it) }
                w.clientId?.let { put("id", it) }
            }
        }))
        .put("weights", JSONArray(d.weights.map { JSONObject().put("t", it.time).put("o", it.offset).put("kg", it.kg) }))

    /** Unbrauchbare Einträge werden ausgelassen, damit einer nicht das ganze Einlesen verhindert. */
    fun fromJson(o: JSONObject): HealthData = HealthData(
        foods = o.list("foods") {
            SavedFood(
                it.getLong("t"), it.offset(), it.optString("n").ifBlank { "Essen" }, it.getDouble("kcal"), it.optInt("m"),
                it.optDouble("p", 0.0), it.optDouble("c", 0.0), it.optDouble("f", 0.0), it.optDouble("s", 0.0), de.healthbuddy.app.food.Extras.fromJson(it.optJSONObject("x")),
            ).takeIf { f -> f.time > 0 && f.kcal in 0.0..100_000.0 && listOf(f.proteinG, f.carbsG, f.fatG, f.sugarG).all { g -> g in 0.0..100_000.0 } }
        },
        workouts = o.list("workouts") {
            SavedWorkout(
                it.getLong("a"), it.getLong("b"), it.offset(), it.getInt("type"), it.optString("n"),
                if (it.has("kcal")) it.getDouble("kcal") else null, it.optString("id").ifBlank { null },
            ).takeIf { w -> w.start > 0 && w.end > w.start && (w.kcal == null || w.kcal in 0.0..100_000.0) }
        },
        weights = o.list("weights") {
            SavedWeight(it.getLong("t"), it.offset(), it.getDouble("kg")).takeIf { w -> w.time > 0 && w.kg in 1.0..900.0 }
        },
    )

    private fun JSONObject.offset() = optInt("o", 0).coerceIn(-18 * 3600, 18 * 3600)

    private fun <T> JSONObject.list(key: String, read: (JSONObject) -> T?): List<T> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { runCatching { read(it) }.getOrNull() } }
    }

    private val AMOUNT = Regex(",\\s*[\\d.,]+\\s*(g|ml)$")

    /** Auf die Minute und ohne Menge im Namen: ein hier korrigierter Eintrag gilt als derselbe (Bearbeiten verwirft die Sekunden). */
    private fun foodKey(f: SavedFood) = f.time / 60_000 to f.name.trim().lowercase().replace(AMOUNT, "")

    /**
     * Was aus [saved] auf diesem Handy noch fehlt. So kann man dieselbe Datei mehrmals einlesen,
     * ohne Doppelte zu bekommen, und hier Geändertes bleibt, wie es ist.
     */
    fun missing(saved: HealthData, here: HealthData): HealthData {
        val ids = here.workouts.mapNotNull { it.clientId }.toSet()
        return HealthData(
            foods = without(saved.foods, here.foods, ::foodKey),
            workouts = without(saved.workouts.filterNot { it.clientId in ids }, here.workouts.filterNot { h -> h.clientId != null && saved.workouts.any { it.clientId == h.clientId } }) {
                Triple(it.start, it.end, it.type)
            },
            weights = without(saved.weights, here.weights) { it.time to Math.round(it.kg * 10) },
        )
    }

    /** Zählt mit: zweimal dasselbe zur selben Zeit in der Datei bleibt zweimal. */
    private fun <T, K> without(saved: List<T>, here: List<T>, key: (T) -> K): List<T> {
        val left = here.groupingBy(key).eachCount().toMutableMap()
        return saved.filter { s ->
            val k = key(s)
            val n = left[k] ?: 0
            if (n > 0) left[k] = n - 1
            n == 0
        }
    }
}

/** Kurze Rückmeldungen nach dem Sichern und Einlesen, mit Zahlen zum Nachprüfen. */
internal object BackupText {
    private fun n(count: Int, one: String, many: String) = "$count ${if (count == 1) one else many}"

    private fun health(d: HealthData) =
        listOf(n(d.foods.size, "Essens-Eintrag", "Essens-Einträge"), n(d.workouts.size, "Training", "Trainings"), n(d.weights.size, "Gewicht", "Gewichte"))

    fun counts(d: HealthData, body: Int, photos: Int): String =
        (health(d) + n(body, "Körpermessung", "Körpermessungen") + n(photos, "Foto", "Fotos")).joinToString(", ") + "."

    fun imported(new: HealthData, alreadyHere: Int): String = when {
        new.size == 0 -> "Essen, Sport und Gewicht waren schon vollständig da."
        else -> "Neu: " + health(new).joinToString(", ") + "." + if (alreadyHere > 0) " $alreadyHere waren schon da." else ""
    }

    fun hint(body: Int, photos: Int, keysMissing: Boolean, withoutHealth: Boolean = false): String = listOfNotNull(
        "Neu: ${n(body, "Körpermessung", "Körpermessungen")}.".takeIf { body > 0 },
        "Neu: ${n(photos, "Foto", "Fotos")}.".takeIf { photos > 0 },
        "In dieser Datei stehen kein Essen, kein Sport und kein Gewicht. Sichere sie auf dem alten Handy mit der neuesten Version noch einmal.".takeIf { withoutHealth },
        "Deinen KI-Schlüssel bitte hier in den Einstellungen neu eingeben.".takeIf { keysMissing },
    ).joinToString(" ")
}
