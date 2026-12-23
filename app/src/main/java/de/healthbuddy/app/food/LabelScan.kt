package de.healthbuddy.app.food

import de.healthbuddy.app.ai.NutritionTable
import de.healthbuddy.app.coach.Coach
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Von einem Foto gelesene Nährwerttabelle je 100 g/ml. null = nicht lesbar oder nicht angegeben. */
data class LabelReading(
    val name: String,
    val kcal: Double?,
    val kj: Double?,
    val proteinG: Double?,
    val fatG: Double?,
    val carbsG: Double?,
    val sugarG: Double?,
    /** false: Auf dem Foto stand keine Spalte je 100 g/ml. */
    val per100: Boolean = true,
    /** Lage der Tabelle im Bild: links, oben, rechts, unten als Anteil 0..1. */
    val box: List<Float>? = null,
) {
    /** Was nicht zu lesen war, zum Nachtragen. */
    val missing: List<String>
        get() = listOfNotNull(
            "Eiweiß".takeIf { proteinG == null }, "Fett".takeIf { fatG == null },
            "Kohlenhydrate".takeIf { carbsG == null }, "Zucker".takeIf { sugarG == null },
        )
}

/** Nährwerttabelle fotografieren: Anfrage an die KI, Antwort lesen, Zahlen gegenrechnen. */
object LabelScan {
    const val KJ_PER_KCAL = 4.184

    enum class Field { KCAL, PROTEIN, FAT, CARBS }

    /** Auffälliger Wert; [field] ist null, wenn nicht klar ist, welche Zahl falsch ist. */
    data class Issue(val field: Field?, val text: String)

    fun prompt(): Pair<String, String> {
        val system = "Du liest Nährwerttabellen von Lebensmittelpackungen exakt ab. Du schätzt nie. Antworte nur mit JSON."
        val user = """
Lies die Nährwerttabelle auf dem Foto. Nimm nur die Spalte je 100 g oder 100 ml, nicht die Spalte je Portion.
Übernimm jede Zahl genau so, wie sie gedruckt ist, und achte auf das Komma (9,4 ist 9.4 und nicht 94).
kj und kcal stehen meist nebeneinander: verwechsle sie nicht. Bei "<0,5 g" schreibe 0.5.
Was nicht zu sehen oder nicht sicher lesbar ist, bleibt null. Rechne und rate nichts dazu.
per100: false, wenn es keine Spalte je 100 g oder 100 ml gibt.
name: Marke und Produktname, nur wenn sie auf dem Foto stehen, sonst "".
box: Lage der Tabelle als [oben, links, unten, rechts] von 0 bis 1000, sonst null.
Format: {"per100":true,"kj":null,"kcal":null,"fat":null,"carbs":null,"sugar":null,"protein":null,"name":"","box":null}
Ist keine Nährwerttabelle zu sehen, bleiben alle Werte null.
""".trim()
        return system to user
    }

    /** null, wenn keine Energieangabe zu lesen war (dann lieber neu fotografieren). */
    fun parse(text: String): LabelReading? {
        val o = Coach.jsonObject(text) ?: return null
        var kj = number(o, "kj", thousands = true)
        var kcal = number(o, "kcal", thousands = true)
        // Mehr als reines Fett (900 kcal) geht nicht: das war die kJ-Zahl
        if (kcal != null && kcal > 950) { kj = kj ?: kcal; kcal = null }
        kcal = kcal ?: kj?.let { (it / KJ_PER_KCAL).roundToInt().toDouble() }
        if (kcal == null || kcal > 950) return null
        fun g(key: String) = number(o, key)?.takeIf { it <= 100 }
        return LabelReading(
            o.optString("name").trim().takeIf { it != "null" }.orEmpty(), kcal, kj, g("protein"), g("fat"), g("carbs"), g("sugar"),
            o.optBoolean("per100", true), box(o),
        )
    }

    private fun number(o: JSONObject, key: String, thousands: Boolean = false): Double? {
        val v = o.opt(key)
        val d = when (v) {
            is Number -> v.toDouble()
            is String -> {
                // „1.046 kJ“: Punkt als Tausendertrennung
                val t = if (thousands) v.replace(Regex("(\\d)[.\\s](\\d{3})(?!\\d)"), "$1$2") else v
                Regex("\\d+(?:[.,]\\d+)?").find(t)?.value?.replace(',', '.')?.toDoubleOrNull()
            }
            else -> null
        }
        return d?.takeIf { it.isFinite() && it >= 0 }
    }

    private fun box(o: JSONObject): List<Float>? {
        val a = o.optJSONArray("box")?.takeIf { it.length() == 4 } ?: return null
        val v = (0 until 4).map { (a.optDouble(it, Double.NaN) / 1000).toFloat() }
        if (v.any { it.isNaN() || it < 0f || it > 1f }) return null
        val (top, left, bottom, right) = v
        if (right - left < 0.1f || bottom - top < 0.05f) return null
        val m = 0.03f
        return listOf((left - m).coerceAtLeast(0f), (top - m).coerceAtLeast(0f), (right + m).coerceAtMost(1f), (bottom + m).coerceAtMost(1f))
    }

    /** Energie aus den Makros (EU-Faktoren 4/4/9). Ballaststoffe, Alkohol und Süßungsmittel fehlen darin. */
    private fun energy(p: NutritionTable.Per100) = 4 * p.protein + 4 * p.carbs + 9 * p.fat

    /**
     * Passen die Zahlen zusammen? Ein verrutschtes Komma fällt so fast immer auf.
     * Nur sinnvoll, wenn Eiweiß, Fett und Kohlenhydrate alle angegeben sind.
     */
    internal fun check(p: NutritionTable.Per100, kj: Double? = null): Issue? {
        fun fits(q: NutritionTable.Per100): Boolean {
            val e = energy(q)
            return abs(q.kcal - e) <= maxOf(15.0, 0.2 * maxOf(q.kcal, e)) && q.protein + q.carbs + q.fat <= 101
        }
        val kjFits = kj == null || abs(kj / KJ_PER_KCAL - p.kcal) <= maxOf(4.0, 0.05 * p.kcal)
        if (fits(p)) return if (kjFits) null else kjIssue(p, kj)
        // Welche einzelne Zahl würde mit verschobenem Komma passen?
        val found = buildList {
            for (x in listOf(0.1, 10.0)) {
                if (p.protein * x <= 100 && fits(p.copy(protein = p.protein * x))) add(Field.PROTEIN to x)
                if (p.fat * x <= 100 && fits(p.copy(fat = p.fat * x))) add(Field.FAT to x)
                if (p.carbs * x <= 100 && fits(p.copy(carbs = p.carbs * x))) add(Field.CARBS to x)
                // kcal und kJ bestätigen sich gegenseitig: dann liegt es nicht an den Kalorien
                if ((kj == null || !kjFits) && p.kcal * x <= 950 && fits(p.copy(kcal = p.kcal * x))) add(Field.KCAL to x)
            }
        }.distinctBy { it.first }
        val one = found.singleOrNull()
        if (one != null) {
            val ask = if (one.second < 1) "Fehlt ein Komma?" else "Ist ein Komma zu viel?"
            val what = when (one.first) {
                Field.KCAL -> return Issue(Field.KCAL, "${num(p.kcal)} kcal passen nicht zu den anderen Werten. $ask")
                Field.PROTEIN -> "${num(p.protein)} g Eiweiß"
                Field.FAT -> "${num(p.fat)} g Fett"
                Field.CARBS -> "${num(p.carbs)} g Kohlenhydrate"
            }
            return Issue(one.first, "$what passen nicht zu ${num(p.kcal)} kcal. $ask")
        }
        if (!kjFits) return kjIssue(p, kj)
        return Issue(null, "Die Werte ergeben zusammen etwa ${energy(p).roundToInt()} kcal, nicht ${num(p.kcal)}. Bitte vergleiche alle Zahlen mit dem Foto.")
    }

    private fun kjIssue(p: NutritionTable.Per100, kj: Double?) =
        Issue(Field.KCAL, "${num(p.kcal)} kcal passen nicht zu den ${num(kj ?: 0.0)} kJ auf der Packung.")

    private fun num(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.GERMANY, "%.1f", v)
}
