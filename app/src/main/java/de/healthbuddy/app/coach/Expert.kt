package de.healthbuddy.app.coach

import org.json.JSONArray
import org.json.JSONObject

/** Ein Schritt der Antwort: kurzer Titel und Erklärung. */
data class ExpertStep(val title: String, val text: String)

/** Gegliederte Antwort. Eigene Zahlen stehen zwischen ** und werden hervorgehoben. */
data class ExpertAnswer(
    val lead: String,
    val boxTitle: String = "",
    val box: List<String> = emptyList(),
    val steps: List<ExpertStep> = emptyList(),
) {
    /** Als Fließtext, für den Verlauf an die KI. */
    fun plain(): String = buildString {
        append(lead)
        if (box.isNotEmpty()) append("\n").append(if (boxTitle.isBlank()) "" else "$boxTitle: ").append(box.joinToString("; "))
        steps.forEach { append("\n• ").append(it.title).append(": ").append(it.text) }
    }.replace("**", "")

    fun toJson(): JSONObject = JSONObject().put("k", lead).put("bt", boxTitle).put("b", JSONArray(box))
        .put("s", JSONArray(steps.map { JSONObject().put("t", it.title).put("x", it.text) }))

    companion object {
        fun fromJson(o: JSONObject): ExpertAnswer? {
            val lead = o.optString("k").takeIf { it.isNotBlank() } ?: return null
            val b = o.optJSONArray("b") ?: JSONArray()
            val s = o.optJSONArray("s") ?: JSONArray()
            return ExpertAnswer(
                lead, o.optString("bt"), (0 until b.length()).map { b.optString(it) },
                (0 until s.length()).mapNotNull { i -> s.optJSONObject(i)?.let { ExpertStep(it.optString("t"), it.optString("x")) } },
            )
        }
    }
}

object Expert {
    /** Systemanweisung mit nur den passenden Regeln, damit sie auch in das kleine Modell auf dem Handy passt. */
    fun system(cards: List<KnowledgeCard>, teen: Boolean, noNumbers: Boolean, review: Boolean = false): String = buildString {
        val who = cards.firstOrNull()?.topic?.takeIf { it != CoachTopic.GENERAL }?.label
        append("Du bist ein erfahrener Fachmann")
        append(if (who != null) " für $who" else " für Ernährung, Fitness, Schlaf und Gesundheit")
        append(" in der App HealthBuddy. Antworte auf Deutsch, per du, in kurzen, einfachen Sätzen. ")
        append("Beantworte genau die gestellte Frage, konkret und sofort umsetzbar. ")
        append("Sei positiv, ohne Schuld oder Scham. Keine Diagnosen, keine Medikamente. ")
        if (cards.isNotEmpty()) {
            append("Stütze jeden fachlichen Rat auf die GEPRÜFTEN REGELN unten und widersprich ihnen nicht. ")
            append("Wähle die Regeln, die zur Frage und zu den Daten passen, und zähle nicht einfach alle auf. ")
        } else if (!review) append("Zu dieser Frage gibt es keine geprüften Regeln: bleib vorsichtig und sag, wenn du etwas nicht sicher weißt. ")
        append("Schau zuerst in die DATEN: Was fällt zur Frage auf? Nenne im Kernsatz den wichtigsten eigenen Wert, wenn einer passt, und begründe die Schritte mit weiteren. ")
        append("Ein auffälliger eigener Wert ist ein Problem, kein Ziel: Empfiehl ihn nicht als Vorgabe. ")
        append("Nenne nur Zahlen, die in den DATEN oder REGELN stehen, und erfinde nichts dazu. Nenne nie Dosierungen von Medikamenten oder Nahrungsergänzung. ")
        if (review) append("Vergleiche die Woche ehrlich mit den Zielen: erst, was gut lief, dann, was fehlt. Weniger Protein als das Ziel ist kein Erfolg, und Tage mit 0 kcal sind nur nicht eingetragen. ")
        if (teen) append("Die Person ist jugendlich: keine Diäten, kein Kalorienzählen, Fokus auf genug Essen, Bewegung und Schlaf. ")
        if (noNumbers) append("Nenne keine Kalorien- und keine Gewichtszahlen. ")
        appendLine()
        if (cards.isNotEmpty()) {
            appendLine("GEPRÜFTE REGELN:")
            cards.forEach { c -> c.rules.forEach { appendLine("- ${it.title}: ${it.text}") } }
        }
        appendLine("Antworte nur mit einem JSON-Objekt in dieser Form:")
        appendLine("""{"kern":"Antwort in einem Satz","titel":"kurze Überschrift oder leer","liste":["höchstens 4 kurze Punkte"],"schritte":[{"titel":"2 bis 4 Wörter","text":"höchstens 25 Wörter"}]}""")
        append("Höchstens 3 Schritte. Die Liste ist für konkrete Dinge wie Lebensmittel, Übungen oder Dinge zum Vermeiden, sonst leer. ")
        appendLine("Schreib ganze Sätze mit Punkt am Ende, ohne Abkürzungen. Setze Werte aus den DATEN zwischen zwei Sterne.")
        append("Beispiel für den Ton (Werte erfunden): Kern: Dir fehlen heute noch **40 g** Protein, das schaffst du mit einem Snack. Schritt: Beim Mittagessen ansetzen: Dort sind es im Schnitt nur **12 g**.")
    }

    /** Liest die KI-Antwort. null, wenn sie nicht als gegliederte Antwort lesbar ist. */
    fun parse(text: String): ExpertAnswer? {
        val o = Coach.jsonObject(text) ?: return null
        val lead = tidy(o.optString("kern")).takeIf { it.isNotBlank() } ?: return null
        val list = o.optJSONArray("liste") ?: JSONArray()
        val steps = o.optJSONArray("schritte") ?: JSONArray()
        return withoutDoses(ExpertAnswer(
            lead, tidy(o.optString("titel")),
            (0 until list.length()).map { tidy(list.optString(it)) }.filter { it.isNotBlank() }.take(5),
            (0 until steps.length()).mapNotNull { i ->
                val s = steps.optJSONObject(i)
                val t = tidy(s?.optString("titel") ?: "").trimEnd(':', '.')
                val x = tidy(s?.optString("text") ?: if (s == null) steps.optString(i) else "")
                if (t.isBlank() && x.isBlank()) null else ExpertStep(t, x)
            }.take(4),
        ))
    }

    private val DOSE = Regex("\\d\\s*(mg|µg|μg|mcg|milligramm|mikrogramm|i\\.?\\s?e\\.?)\\b", RegexOption.IGNORE_CASE)

    /** Mengenangaben für Mittel und Präparate gehören nicht in diese App: solche Zeilen fallen weg. */
    private fun withoutDoses(a: ExpertAnswer): ExpertAnswer {
        val clean = a.copy(box = a.box.filterNot(DOSE::containsMatchIn), steps = a.steps.filterNot { DOSE.containsMatchIn(it.title) || DOSE.containsMatchIn(it.text) })
        val lead = if (DOSE.containsMatchIn(a.lead)) "Dazu habe ich keine geprüfte Empfehlung." else a.lead
        return if (clean == a && lead == a.lead) a
        else clean.copy(lead = lead, steps = clean.steps + ExpertStep("Menge abklären", "Welche Menge für dich passt, sagt dir die Arztpraxis oder Apotheke."))
    }

    private val SINGLE_STAR = Regex("(?<!\\*)\\*(?![*\\s])([^*]+?)(?<!\\s)\\*(?!\\*)")

    /** Glättet Leerzeichen; die KI setzt manchmal nur einen Stern statt zwei, das soll nicht roh erscheinen. */
    private fun tidy(s: String) = s.replace(Regex("\\s+"), " ").trim().removePrefix("- ").removePrefix("• ").replace(SINGLE_STAR, "**$1**")

    /** Antwort ohne KI: die wichtigsten geprüften Regeln der Karte. */
    fun offline(cards: List<KnowledgeCard>): ExpertAnswer? = cards.firstOrNull()?.let { c ->
        ExpertAnswer(c.lead, steps = c.rules.take(4).map { ExpertStep(it.title, it.text) })
    }

    /** Sieht der Text nach abgebrochenem JSON aus? Dann nicht roh anzeigen. */
    fun looksLikeJson(text: String) = text.trimStart().let { it.startsWith("{") || it.startsWith("```") } || "\"kern\"" in text

    // ---- Warnzeichen: sofort und ohne KI antworten ----
    private val EMERGENCY = Regex(
        "brustschmerz|schmerz\\w* in der brust|(druck|enge|engegefühl) (auf|in) (der|meiner) brust|atemnot|keine luft|" +
            "bewusstlos|ohnmächtig|gelähmt|lähmung|gesicht hängt|kann nicht mehr sprechen",
    )
    private val CRISIS = Regex("suizid|selbstmord|mich umbringen|nicht mehr leben|leben nehmen|mich selbst verletz|mir etwas antun|mir was antun")

    /** Feste Antwort bei möglichem Notfall oder seelischer Krise, sonst null. */
    fun urgent(question: String): ExpertAnswer? {
        val q = question.lowercase()
        return when {
            CRISIS.containsMatchIn(q) -> ExpertAnswer(
                "Es ist gut, dass du das schreibst. Bitte sprich jetzt mit einem Menschen darüber.",
                steps = listOf(
                    ExpertStep("Telefonseelsorge", "116 123, kostenlos, Tag und Nacht."),
                    ExpertStep("In akuter Gefahr", "Ruf 112 an oder geh in die nächste Notaufnahme."),
                    ExpertStep("Nicht allein bleiben", "Ruf jemanden an, dem du vertraust."),
                ),
            )
            EMERGENCY.containsMatchIn(q) -> ExpertAnswer(
                "Das kann ein Notfall sein. Wenn es gerade so ist, ruf sofort 112 an.",
                steps = listOf(
                    ExpertStep("Jetzt oder gerade erst", "112 anrufen und nicht selbst fahren."),
                    ExpertStep("War es früher und ist vorbei", "Lass es noch heute ärztlich abklären. Außerhalb der Sprechzeiten hilft 116 117."),
                ),
            )
            else -> null
        }
    }
}
