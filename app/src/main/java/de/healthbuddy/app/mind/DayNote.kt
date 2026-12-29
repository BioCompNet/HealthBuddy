package de.healthbuddy.app.mind

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Gefühle zum Antippen, immer freiwillig. */
enum class Feeling(val label: String) {
    CALM("ruhig"), CONTENT("zufrieden"), PROUD("stolz"), TIRED("müde"), IRRITATED("gereizt"), NERVOUS("nervös"), SAD("traurig"), LONELY("einsam"), IN_LOVE("verliebt"), STRESSED("gestresst")
}

/** Stärke der Blutung. Schmierblutung zählt nicht als Periode. */
enum class Flow(val label: String, val short: String) {
    NONE("keine", "keine"), SPOT("Schmierblutung", "Schmierbl."), LIGHT("leicht", "leicht"), MEDIUM("mittel", "mittel"), HEAVY("stark", "stark");
    val period get() = this >= LIGHT
}

enum class Symptom(val label: String) {
    CRAMPS("Krämpfe"), HEADACHE("Kopfweh"), BACK("Rückenweh"), BLOATED("Blähbauch"), BREASTS("Brustspannen"), CRAVINGS("Heißhunger"), PIMPLES("Pickel"), NAUSEA("Übelkeit"), BAD_SLEEP("schlecht geschlafen")
}

/** Alles, was man an einem Tag zu Stimmung und Zyklus eingetragen hat. Nichts davon ist Pflicht. */
data class DayNote(
    val date: LocalDate,
    /** 1 schlecht bis 5 super */
    val mood: Int? = null,
    val feelings: Set<Feeling> = emptySet(),
    val energy: Int? = null,
    val stress: Int? = null,
    val note: String = "",
    /** „Drei gute Dinge“ */
    val good: List<String> = emptyList(),
    /** „Gedanken loswerden“: verlässt nie das Handy, auch der Coach liest das nicht. */
    val worry: String = "",
    val flow: Flow? = null,
    val symptoms: Set<Symptom> = emptySet(),
    val pain: Int? = null,
    val pill: Boolean = false,
    val sex: Boolean = false,
) {
    val isEmpty: Boolean get() = this == DayNote(date)
    val hasMood: Boolean get() = mood != null || feelings.isNotEmpty() || energy != null || stress != null
    val hasCycle: Boolean get() = flow != null || symptoms.isNotEmpty() || pain != null || pill || sex
}

/** Fünf Fragen zu den letzten zwei Wochen, je 0 bis 4 Punkte. */
data class WellCheck(val date: LocalDate, val answers: List<Int>) {
    /** 0 bis 100, mehr ist besser. */
    val score: Int get() = if (answers.isEmpty()) 0 else answers.sum() * 100 / (answers.size * 4)

    companion object {
        /** Eigene Fragen, kein medizinischer Test. */
        val QUESTIONS = listOf(
            "Ich hatte Freude an Dingen, die ich mag.", "Ich konnte gut abschalten.", "Ich hatte genug Kraft für den Tag.",
            "Ich habe mich mit anderen wohlgefühlt.", "Ich war mit mir zufrieden.",
        )
        val ANSWERS = listOf("nie", "selten", "manchmal", "oft", "fast immer")
    }
}

/** Warum es gerade keine Vorhersage geben soll. */
enum class CyclePause(val label: String) { PREGNANT("schwanger"), NURSING("stillend"), NO_PERIOD("keine Periode") }

/** Was gezeigt wird und wer es nutzen darf. Ins Internet geht ohne ausdrückliche Erlaubnis nichts. */
data class MindSettings(
    /** null = noch nicht gewählt: an bei „weiblich“, sonst aus. */
    val cycleArea: Boolean? = null,
    val coachLocal: Boolean = true,
    val coachCloudMood: Boolean = false,
    val coachCloudCycle: Boolean = false,
    val healthConnect: Boolean = false,
    val fertile: Boolean = false,
    val pause: CyclePause? = null,
) {
    fun showsCycle(female: Boolean) = cycleArea ?: female

    fun toJson(): String = JSONObject().apply {
        cycleArea?.let { put("area", it) }
        put("local", coachLocal).put("cloudMood", coachCloudMood).put("cloudCycle", coachCloudCycle).put("hc", healthConnect).put("fertile", fertile)
        pause?.let { put("pause", it.name) }
    }.toString()

    companion object {
        fun fromJson(s: String): MindSettings {
            val o = runCatching { JSONObject(s) }.getOrNull() ?: return MindSettings()
            return MindSettings(
                if (o.has("area")) o.optBoolean("area") else null, o.optBoolean("local", true), o.optBoolean("cloudMood"), o.optBoolean("cloudCycle"), o.optBoolean("hc"), o.optBoolean("fertile"),
                CyclePause.entries.firstOrNull { it.name == o.optString("pause") },
            )
        }
    }
}

/** Tagebuch zu Stimmung und Zyklus samt Monats-Checks. */
data class MindLog(val days: Map<LocalDate, DayNote> = emptyMap(), val checks: List<WellCheck> = emptyList()) {
    fun on(d: LocalDate): DayNote = days[d] ?: DayNote(d)
    val lastCheck: WellCheck? get() = checks.maxByOrNull { it.date }

    fun put(n: DayNote): MindLog = copy(days = if (n.isEmpty) days - n.date else days + (n.date to n))
    fun put(c: WellCheck): MindLog = copy(checks = (checks.filterNot { it.date == c.date } + c).sortedBy { it.date })

    fun toJson(): String {
        val d = JSONArray()
        days.values.sortedBy { it.date }.forEach { n ->
            d.put(JSONObject().put("d", n.date.toString()).apply {
                n.mood?.let { put("m", it) }; n.energy?.let { put("e", it) }; n.stress?.let { put("s", it) }
                if (n.feelings.isNotEmpty()) put("f", JSONArray(n.feelings.map { it.name }))
                if (n.note.isNotBlank()) put("n", n.note)
                if (n.good.isNotEmpty()) put("g", JSONArray(n.good))
                if (n.worry.isNotBlank()) put("w", n.worry)
                n.flow?.let { put("b", it.name) }; n.pain?.let { put("p", it) }
                if (n.symptoms.isNotEmpty()) put("y", JSONArray(n.symptoms.map { it.name }))
                if (n.pill) put("t", true)
                if (n.sex) put("x", true)
            })
        }
        val c = JSONArray()
        checks.forEach { c.put(JSONObject().put("d", it.date.toString()).put("a", JSONArray(it.answers))) }
        return JSONObject().put("days", d).put("checks", c).toString()
    }

    companion object {
        fun fromJson(s: String): MindLog {
            val o = runCatching { JSONObject(s) }.getOrNull() ?: return MindLog()
            fun JSONObject.level(k: String) = optInt(k).takeIf { it in 1..5 }
            fun JSONObject.texts(k: String): List<String> = optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
            fun date(x: JSONObject) = runCatching { LocalDate.parse(x.optString("d")) }.getOrNull()
            val days = objects(o.optJSONArray("days")).mapNotNull { x ->
                DayNote(
                    date(x) ?: return@mapNotNull null, x.level("m"), x.texts("f").mapNotNull { n -> Feeling.entries.firstOrNull { it.name == n } }.toSet(), x.level("e"), x.level("s"),
                    x.optString("n"), x.texts("g").filter { it.isNotBlank() }, x.optString("w"), Flow.entries.firstOrNull { it.name == x.optString("b") },
                    x.texts("y").mapNotNull { n -> Symptom.entries.firstOrNull { it.name == n } }.toSet(), x.level("p"), x.optBoolean("t"), x.optBoolean("x"),
                )
            }.associateBy { it.date }
            val checks = objects(o.optJSONArray("checks")).mapNotNull { x ->
                val a = x.optJSONArray("a") ?: return@mapNotNull null
                WellCheck(date(x) ?: return@mapNotNull null, (0 until a.length()).map { a.optInt(it).coerceIn(0, 4) }).takeIf { it.answers.isNotEmpty() }
            }.sortedBy { it.date }
            return MindLog(days, checks)
        }

        private fun objects(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }

        /** Beim Umzug: Tage beider Seiten zusammen; wo beide etwas haben, gilt dieses Handy, Lücken füllt die Datei. */
        fun merge(here: MindLog, file: MindLog): MindLog {
            val days = (file.days.keys + here.days.keys).associateWith { d ->
                val a = here.days[d]; val b = file.days[d]
                if (a == null) b!! else if (b == null) a else DayNote(
                    d, a.mood ?: b.mood, a.feelings.ifEmpty { b.feelings }, a.energy ?: b.energy, a.stress ?: b.stress, a.note.ifBlank { b.note }, a.good.ifEmpty { b.good }, a.worry.ifBlank { b.worry },
                    a.flow ?: b.flow, a.symptoms.ifEmpty { b.symptoms }, a.pain ?: b.pain, a.pill || b.pill, a.sex || b.sex,
                )
            }
            val mine = here.checks.map { it.date }.toSet()
            return MindLog(days, (here.checks + file.checks.filter { it.date !in mine }).sortedBy { it.date })
        }
    }
}
