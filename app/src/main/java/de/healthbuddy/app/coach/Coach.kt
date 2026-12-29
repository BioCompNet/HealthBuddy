package de.healthbuddy.app.coach

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/** Eine Nachricht im Coach-Chat. */
data class ChatMessage(
    val fromUser: Boolean, val text: String, val time: Long = System.currentTimeMillis(), val source: String = "",
    /** Gegliederte Antwort; null = nur Text (ältere Nachrichten, Hinweise). */
    val answer: ExpertAnswer? = null,
    /** Name des Fachgebiets ([CoachTopic]) und Ids der benutzten Wissenskarten. */
    val topic: String = "", val cards: List<String> = emptyList(),
) {
    val coachTopic: CoachTopic get() = CoachTopic.entries.firstOrNull { it.name == topic } ?: CoachTopic.GENERAL
    val knowledge: List<KnowledgeCard> get() = cards.mapNotNull(Knowledge::card)
}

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

    /** Beispielfragen je Gebiet; ohne Gebiet eine bunte Auswahl. */
    fun starters(topic: CoachTopic?, gain: Boolean, teen: Boolean): List<String> = when (topic) {
        CoachTopic.NUTRITION -> when {
            teen -> listOf("Wie esse ich mehr Protein?", "Was ist ein gutes Frühstück?", "Was hilft gegen Heißhunger?")
            gain -> listOf("Warum nehme ich nicht zu?", "Wie schaffe ich mehr kcal ohne Völlegefühl?", "Wie esse ich mehr Protein?")
            else -> listOf("Wie esse ich mehr Protein?", "Warum nehme ich diese Woche nicht ab?", "Was hilft gegen Heißhunger?")
        }
        CoachTopic.FITNESS -> listOf("Wie werde ich mit wenig Zeit fitter?", "Gib mir ein kurzes Krafttraining ohne Geräte.", "Wie oft soll ich Kraft trainieren?")
        CoachTopic.SLEEP -> listOf("Ich schlafe schlecht. Was sollte ich vermeiden?", "Wie viel Schlaf brauche ich?", "Stört Sport am Abend den Schlaf?")
        CoachTopic.HEALTH -> listOf("Was hilft gegen hohen Blutdruck?", "Wie senke ich meinen Ruhepuls?", "Was hilft gegen Stress?", "Was tun bei Rückenschmerzen?")
        CoachTopic.ROUTINE -> listOf("Wie kriege ich jetzt noch schnell Routine rein?", "Wie komme ich morgens in Gang?", "Wie bleibe ich dran?")
        else -> listOf("Wie esse ich mehr Protein?", "Wie werde ich mit wenig Zeit fitter?", "Ich schlafe schlecht. Was sollte ich vermeiden?", "Wie war meine Woche?")
    }

    /** Daten für die KI, nur was zu den Gebieten passt (kleine Modelle vertragen wenig Text). Leer = alles. */
    fun context(d: CoachData, facts: ExpertFacts = ExpertFacts(), topics: Set<CoachTopic> = emptySet(), noNumbers: Boolean = false): String = buildString {
        val all = topics.isEmpty()
        val food = all || CoachTopic.NUTRITION in topics
        val f = { v: Double -> String.format(Locale.GERMANY, "%.1f", v) }
        val now = java.time.LocalTime.now()
        appendLine("DATEN (heute ${LocalDate.now()}, ${"%d:%02d".format(now.hour, now.minute)} Uhr):")
        appendLine("Profil: ${d.age} Jahre, ${d.sex}, ${d.heightCm} cm. Ziel: ${d.direction}.")
        if (!noNumbers && (food || CoachTopic.HEALTH in topics)) {
            val w = listOfNotNull(d.weightNow?.let { "Gewicht (geglättet) ${f(it)} kg" }, d.targetKg?.let { "Zielgewicht ${f(it)} kg" })
            if (w.isNotEmpty()) appendLine(w.joinToString(", ") + ".")
        }
        if (food) {
            if (!noNumbers) {
                d.trendPerWeek?.let { appendLine("Trend letzte 4 Wochen: ${String.format(Locale.GERMANY, "%+.2f", it)} kg/Woche, geplant ${String.format(Locale.GERMANY, "%+.2f", d.plannedPerWeek)} kg/Woche.") }
                append("Tagesziel ${d.kcalGoal} kcal (+ Teil der Sport-kcal an Trainingstagen). ")
                d.tdeeMeasured?.let { appendLine("Gemessener Energiebedarf aus Essen und Gewichtstrend: $it kcal/Tag.") }
                d.forecast?.let { appendLine("Prognose Zielgewicht erreicht: $it.") }
            }
            appendLine("Proteinziel ${d.proteinGoal} g am Tag.")
            if (d.todayFoods.isNotEmpty()) appendLine("Heute gegessen: ${(if (noNumbers) d.todayFoods.map { it.substringBeforeLast(" (") } else d.todayFoods).take(12).joinToString("; ")}.")
            facts.protein.forEach(::appendLine)
            facts.meals.forEach(::appendLine)
            d.fastingHours?.let { appendLine("Nutzt Intervallfasten mit Ziel $it h.") }
        }
        val days = if (all) d.days else d.days.takeLast(7)
        if (days.isNotEmpty() && (food || CoachTopic.FITNESS in topics)) {
            if (noNumbers) {
                appendLine("Letzte Tage (Datum: Protein g / Schritte):")
                days.forEach { appendLine("${it.date}: ${it.protein.toInt()} / ${it.steps}") }
            } else {
                appendLine("Letzte Tage (Datum: gegessen kcal / Protein g / Schritte / Sport kcal; 0 kcal = nicht eingetragen):")
                days.forEach { appendLine("${it.date}: ${it.kcal.toInt()} / ${it.protein.toInt()} / ${it.steps} / ${it.sportKcal.toInt()}") }
            }
        }
        if (all || topics.any { it == CoachTopic.FITNESS || it == CoachTopic.HEALTH || it == CoachTopic.ROUTINE }) {
            appendLine("Krafttraining diese Woche: ${d.strengthPerWeek} von ${d.strengthGoal} Einheiten.")
            facts.fitness.forEach(::appendLine)
            d.readiness?.let { appendLine("Erholungswert heute: $it/100.") }
        }
        if (all || CoachTopic.HEALTH in topics) facts.health.filter { it !in facts.fitness }.forEach(::appendLine)
        if (all || CoachTopic.SLEEP in topics) {
            if (facts.sleep.isNotEmpty()) facts.sleep.forEach(::appendLine)
            else d.sleepHoursAvg?.let { appendLine("Schlaf Schnitt letzte Nächte: ${f(it)} h.") }
        }
        facts.mind.forEach(::appendLine)
        if (all || CoachTopic.ROUTINE in topics || CoachTopic.NUTRITION in topics) facts.anchors.forEach(::appendLine)
    }

    /** Frage samt Daten und den letzten Nachrichten. */
    fun user(
        d: CoachData, history: List<ChatMessage>, question: String,
        facts: ExpertFacts = ExpertFacts(), topics: Set<CoachTopic> = emptySet(), noNumbers: Boolean = false,
    ): String = buildString {
        append(context(d, facts, topics, noNumbers))
        val recent = history.takeLast(4)
        if (recent.isNotEmpty()) {
            appendLine()
            appendLine("BISHERIGER CHAT:")
            recent.forEach { appendLine((if (it.fromUser) "Person: " else "Du: ") + it.text.take(300)) }
        }
        appendLine()
        append("FRAGE: ").append(question)
    }

    /** Fertige Nachricht aus der KI-Antwort; ist sie nicht lesbar, springen die geprüften Regeln ein. */
    fun message(aiText: String, source: String, cards: List<KnowledgeCard>): ChatMessage {
        val parsed = Expert.parse(aiText)
        val broken = parsed == null && Expert.looksLikeJson(aiText)
        val answer = parsed ?: if (broken) Expert.offline(cards) else null
        val text = answer?.plain() ?: if (broken) "Die Antwort war unvollständig. Frag mich bitte noch einmal." else clean(aiText)
        return ChatMessage(
            false, text, source = if (broken) "Geprüfte Grundregeln, ohne KI" else source, answer = answer,
            topic = (cards.firstOrNull()?.topic ?: CoachTopic.GENERAL).name, cards = cards.map { it.id },
        )
    }

    fun toJson(list: List<ChatMessage>): String = JSONArray(
        list.takeLast(MAX_STORED).map { JSONObject().put("u", it.fromUser).put("t", it.text).put("at", it.time).put("s", it.source).apply {
            it.answer?.let { a -> put("a", a.toJson()) }
            if (it.topic.isNotEmpty()) put("g", it.topic)
            if (it.cards.isNotEmpty()) put("c", JSONArray(it.cards))
        } },
    ).toString()

    fun fromJson(json: String): List<ChatMessage> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { o ->
                val c = o.optJSONArray("c") ?: JSONArray()
                ChatMessage(
                    o.optBoolean("u"), o.optString("t"), o.optLong("at"), o.optString("s"),
                    o.optJSONObject("a")?.let(ExpertAnswer::fromJson), o.optString("g"), (0 until c.length()).map { c.optString(it) },
                )
            }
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
