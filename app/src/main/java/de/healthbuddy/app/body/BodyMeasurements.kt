package de.healthbuddy.app.body

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Messstellen am Körper, mit typischen Werten als Platzhalter für den Avatar. */
enum class BodyPart(val label: String, val hint: String, val typicalCm: Double) {
    NECK("Hals", "unterhalb des Kehlkopfs", 40.0),
    CHEST("Brust", "auf Höhe der Brustwarzen, locker ausatmen", 104.0),
    UPPER_ARM("Oberarm", "dickste Stelle, Arm locker hängend", 34.0),
    WAIST("Bauch", "auf Höhe des Bauchnabels, locker ausatmen", 100.0),
    HIPS("Hüfte", "breiteste Stelle über dem Po", 106.0),
    THIGH("Oberschenkel", "dickste Stelle, knapp unter dem Po", 60.0),
    CALF("Wade", "dickste Stelle", 39.0),
}

/** Eine Messung an einem Tag. Nicht jede Stelle muss gemessen sein. */
data class BodyMeasurement(
    val id: Long,
    val date: LocalDate,
    val values: Map<BodyPart, Double>,
) {
    fun valueOrTypical(part: BodyPart): Double = values[part] ?: part.typicalCm
}

/** Speichert Körpermaße lokal auf dem Handy (Health Connect kennt keine Umfänge). */
class BodyStore(context: Context) {
    private val sp = context.getSharedPreferences("healthbuddy_body", Context.MODE_PRIVATE)

    fun all(): List<BodyMeasurement> {
        val arr = runCatching { JSONArray(sp.getString("measurements", "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val v = o.optJSONObject("v") ?: JSONObject()
            BodyMeasurement(
                id = o.optLong("id"),
                date = runCatching { LocalDate.parse(o.optString("d")) }.getOrElse { return@mapNotNull null },
                values = BodyPart.entries.mapNotNull { p ->
                    if (v.has(p.name)) p to v.optDouble(p.name) else null
                }.toMap(),
            )
        }.sortedBy { it.date }
    }

    fun add(date: LocalDate, values: Map<BodyPart, Double>) {
        val list = all().toMutableList()
        list += BodyMeasurement(System.currentTimeMillis(), date, values)
        save(list)
    }

    fun delete(id: Long) = save(all().filterNot { it.id == id })

    private fun save(list: List<BodyMeasurement>) {
        val arr = JSONArray()
        list.forEach { m ->
            val v = JSONObject()
            m.values.forEach { (p, cm) -> v.put(p.name, cm) }
            arr.put(JSONObject().put("id", m.id).put("d", m.date.toString()).put("v", v))
        }
        sp.edit().putString("measurements", arr.toString()).apply()
    }
}
