package de.healthbuddy.app.analysis

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** Schwimmstil, so wie man ihn im Alltag nennt. */
enum class SwimStyle(val label: String) { CRAWL("Kraul"), BREAST("Brust"), BACK("Rücken"), FLY("Delfin"), MIXED("Gemischt") }

/** „Wie war es?“ */
enum class Feel(val label: String) { EASY("leicht"), GOOD("gut"), HARD("hart") }

/** Was man selbst zu einem Training angibt. Alles optional; [meters] geht vor der Messung der Uhr. */
data class TrainingNote(
    /** Beginn des Trainings in Millisekunden. */
    val start: Long, val type: String,
    val meters: Int? = null, val style: SwimStyle? = null, val feel: Feel? = null, val pool: Int? = null,
) {
    val isEmpty get() = meters == null && style == null && feel == null
}

/** Alle Angaben, neueste zuletzt. Schickt die Uhr dasselbe Training später mit etwas anderem Beginn, passt die Angabe trotzdem. */
data class TrainingNotes(val list: List<TrainingNote> = emptyList()) {
    fun on(start: Long, type: String): TrainingNote? =
        list.firstOrNull { it.start == start && it.type == type } ?: list.filter { it.type == type && abs(it.start - start) <= NEAR }.minByOrNull { abs(it.start - start) }

    fun put(n: TrainingNote): TrainingNotes {
        val old = on(n.start, n.type)
        return TrainingNotes(((list - setOfNotNull(old)) + listOf(n).filter { !it.isEmpty }).sortedBy { it.start })
    }

    fun toJson(): String = JSONArray(list.map { n ->
        JSONObject().put("t", n.start).put("s", n.type).apply {
            n.meters?.let { put("m", it) }; n.style?.let { put("y", it.name) }; n.feel?.let { put("f", it.name) }; n.pool?.let { put("p", it) }
        }
    }).toString()

    companion object {
        private const val NEAR = 20 * 60_000L

        fun fromJson(s: String): TrainingNotes {
            val a = runCatching { JSONArray(s) }.getOrNull() ?: return TrainingNotes()
            return TrainingNotes((0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                TrainingNote(
                    o.optLong("t").takeIf { it > 0 } ?: return@mapNotNull null, o.optString("s"), o.optInt("m").takeIf { it > 0 },
                    SwimStyle.entries.firstOrNull { it.name == o.optString("y") }, Feel.entries.firstOrNull { it.name == o.optString("f") }, o.optInt("p").takeIf { it > 0 },
                ).takeIf { !it.isEmpty }
            })
        }

        /** Beim Einlesen einer Sicherung: Was auf diesem Handy steht, bleibt; Fehlendes kommt dazu. */
        fun merge(here: TrainingNotes, file: TrainingNotes) = TrainingNotes((here.list + file.list.filter { here.on(it.start, it.type) == null }).sortedBy { it.start })
    }
}
