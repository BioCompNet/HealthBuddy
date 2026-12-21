package de.healthbuddy.app.coach

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/** Eine Nachricht im Coach-Chat. */
data class ChatMessage(val fromUser: Boolean, val text: String, val time: Long = System.currentTimeMillis(), val source: String = "")

/** Alles, was der Coach über die letzten Wochen wissen darf (nur Zahlen, keine Namen). */
data class CoachData(
    val age: Int,
    val sex: String,
    val heightCm: Int,
    val direction: String,
    val weightNow: Double?,
    val targetKg: Double?,
    val trendPerWeek: Double?,
    val plannedPerWeek: Double,
    val kcalGoal: Int,
    val proteinGoal: Int,
    val tdeeMeasured: Int?,
    val forecast: LocalDate?,
    /** Letzte Tage: Datum, gegessen, Eiweiß, Schritte. */
    val days: List<CoachDay>,
    val todayFoods: List<String>,
    val sleepHoursAvg: Double?,
    val strengthPerWeek: Int,
    val strengthGoal: Int,
    val enduranceMin: Int,
    val readiness: Int?,
    val fastingHours: Int?,
)

data class CoachDay(val date: LocalDate, val kcal: Double, val protein: Double, val steps: Long, val sportKcal: Double)

object Coach {
    const val MAX_STORED = 40

    val STARTERS = listOf(
        "Warum nehme ich diese Woche nicht ab?",
        "Wie war meine Woche?",
        "Was soll ich heute Abend noch essen?",
        "Wie bekomme ich mehr Eiweiß?",
        "Bin ich auf Kurs zu meinem Ziel?",
    )
    val STARTERS_GAIN = listOf(
        "Warum nehme ich nicht zu?",
        "Wie war meine Woche?",
        "Wie schaffe ich mehr kcal ohne Völlegefühl?",
        "Bin ich auf Kurs zu meinem Ziel?",
    )

    fun system(teen: Boolean): String = buildString {
        append("Du bist der freundliche Ernährungs- und Fitness-Coach in der App HealthBuddy. Antworte auf Deutsch, per du, ")
        append("kurz (höchstens 120 Wörter), konkret und mit den Zahlen aus den Daten unten. ")
        append("Motiviere positiv, ohne Schuld oder Scham, nach Erkenntnissen der Verhaltenspsychologie. ")
        append("Erkläre Wasser-Schwankungen, wenn das Gewicht nicht zum Essen passt. Gib höchstens 2 klare Tipps. ")
        append("Keine Diagnosen und keine Medikamenten-Ratschläge; bei Beschwerden zur Ärztin oder zum Arzt raten. ")
        append("Erfinde keine Daten: fehlt etwas, sag es. Kein Markdown außer kurzen Spiegelstrichen.")
        if (teen) append(" Die Person ist jugendlich: keine Diäten, kein Kalorienzählen-Druck, Fokus auf genug Essen, Bewegung, Schlaf.")
    }

    fun context(d: CoachData): String = buildString {
        val f = { v: Double -> String.format(Locale.GERMANY, "%.1f", v) }
        appendLine("DATEN (heute ${LocalDate.now()}):")
        appendLine("Profil: ${d.age} Jahre, ${d.sex}, ${d.heightCm} cm. Ziel: ${d.direction}.")
        d.weightNow?.let { append("Gewicht (geglättet): ${f(it)} kg") }
        d.targetKg?.let { append(", Zielgewicht ${f(it)} kg") }
        appendLine(".")
        d.trendPerWeek?.let { appendLine("Trend letzte 4 Wochen: ${String.format(Locale.GERMANY, "%+.2f", it)} kg/Woche, geplant ${String.format(Locale.GERMANY, "%+.2f", d.plannedPerWeek)} kg/Woche.") }
        appendLine("Tagesziel ${d.kcalGoal} kcal (+ Teil der Sport-kcal an Trainingstagen), Eiweißziel ${d.proteinGoal} g.")
        d.tdeeMeasured?.let { appendLine("Gemessener Energiebedarf aus Essen und Gewichtstrend: $it kcal/Tag.") }
        d.forecast?.let { appendLine("Prognose Zielgewicht erreicht: $it.") }
        if (d.days.isNotEmpty()) {
            appendLine("Letzte Tage (Datum: gegessen kcal / Eiweiß g / Schritte / Sport kcal; 0 kcal = nicht eingetragen):")
            d.days.forEach { appendLine("${it.date}: ${it.kcal.toInt()} / ${it.protein.toInt()} / ${it.steps} / ${it.sportKcal.toInt()}") }
        }
        if (d.todayFoods.isNotEmpty()) appendLine("Heute gegessen: ${d.todayFoods.joinToString("; ")}.")
        d.sleepHoursAvg?.let { appendLine("Schlaf Schnitt letzte Nächte: ${f(it)} h.") }
        appendLine("Krafttraining diese Woche: ${d.strengthPerWeek} von ${d.strengthGoal}, Ausdauer ${d.enduranceMin} min.")
        d.readiness?.let { appendLine("Erholungswert heute: $it/100.") }
        d.fastingHours?.let { appendLine("Nutzt Intervallfasten mit Ziel $it h.") }
    }

    /** Frage samt Daten und den letzten Nachrichten. */
    fun user(d: CoachData, history: List<ChatMessage>, question: String): String = buildString {
        append(context(d))
        val recent = history.takeLast(6)
        if (recent.isNotEmpty()) {
            appendLine()
            appendLine("BISHERIGER CHAT:")
            recent.forEach { appendLine((if (it.fromUser) "Du: " else "Coach: ") + it.text.take(500)) }
        }
        appendLine()
        append("FRAGE: ").append(question)
    }

    fun toJson(list: List<ChatMessage>): String = JSONArray(
        list.takeLast(MAX_STORED).map { JSONObject().put("u", it.fromUser).put("t", it.text).put("at", it.time).put("s", it.source) },
    ).toString()

    fun fromJson(json: String): List<ChatMessage> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { ChatMessage(it.optBoolean("u"), it.optString("t"), it.optLong("at"), it.optString("s")) }
        }
    }.getOrDefault(emptyList())

    /** Erstes JSON-Objekt aus einer KI-Antwort (auch wenn Text oder ```json drumherum steht). */
    fun jsonObject(text: String): JSONObject? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull()
    }

    /** Markdown-Reste entfernen (**fett**, # Überschriften), Spiegelstriche behalten. */
    fun clean(text: String): String = text.replace("**", "").replace(Regex("(?m)^#+\\s*"), "").replace(Regex("(?m)^\\s*\\*\\s+"), "• ").trim()
}
