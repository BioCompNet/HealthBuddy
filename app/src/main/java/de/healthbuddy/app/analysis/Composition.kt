package de.healthbuddy.app.analysis

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Eine Waagen-Messung: Gewicht mit Körperfett (%) und/oder Magermasse (kg). */
data class CompPoint(val date: LocalDate, val weightKg: Double, val fatPct: Double? = null, val leanKg: Double? = null) {
    val fatKg: Double? get() = fatPct?.let { weightKg * it / 100 } ?: leanKg?.let { weightKg - it }
    val leanMass: Double? get() = leanKg ?: fatKg?.let { weightKg - it }
}

data class CompositionReport(
    val points: List<CompPoint>,
    val days: Int,
    val weightChange: Double,
    val fatChange: Double,
    val leanChange: Double,
    /** Anteil Fett an der Veränderung (0–1), null wenn das Gewicht kaum ändert. */
    val fatShare: Double?,
    val good: Boolean?,
    val title: String,
    val advice: String,
)

/**
 * Fett oder Muskeln? Trend (lineare Regression) von Fett- und Magermasse aus der Waage.
 * Bezug: Beim Abnehmen sind ~75 % Fett und ~25 % fettfreie Masse üblich (Forbes-Regel, Hall 2007);
 * mit Krafttraining und 1,6–2,2 g Eiweiß je kg bleibt mehr Muskel (Morton 2018, Helms 2014).
 * Körperfettwaagen (BIA) schwanken stark von Tag zu Tag, deshalb nur Trends über mindestens 2 Wochen.
 */
object CompositionAnalysis {

    private fun slope(xs: List<Double>, ys: List<Double>): Double {
        val mx = xs.average(); val my = ys.average()
        val den = xs.sumOf { (it - mx) * (it - mx) }
        return if (den == 0.0) 0.0 else xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / den
    }

    fun analyze(points: List<CompPoint>, gain: Boolean, today: LocalDate = LocalDate.now(), windowDays: Long = 90): CompositionReport? {
        val p = points.filter { it.fatKg != null && !it.date.isBefore(today.minusDays(windowDays)) }.sortedBy { it.date }
        if (p.size < 4) return null
        val first = p.first().date
        val span = ChronoUnit.DAYS.between(first, p.last().date).toInt()
        if (span < 14) return null
        val xs = p.map { ChronoUnit.DAYS.between(first, it.date).toDouble() }
        val fat = slope(xs, p.map { it.fatKg!! }) * span
        val lean = slope(xs, p.map { it.leanMass!! }) * span
        val w = fat + lean
        val share = if (abs(w) < 0.5) null else (fat / w).coerceIn(-1.0, 2.0)
        val (good, title, advice) = when {
            share == null -> Triple(null, "Gewicht stabil",
                if (fat < -0.3 && lean > 0.2) "Weniger Fett, mehr Muskeln bei gleichem Gewicht: Rekomposition, sehr gut!"
                else "Dein Gewicht bewegt sich kaum. Für eine Aussage braucht es ein paar Wochen Veränderung.")
            !gain && w < 0 -> when {
                share >= 0.8 -> Triple(true, "Fast nur Fett verloren", "Genau so soll es sein. Eiweiß und Krafttraining schützen deine Muskeln, mach weiter so.")
                share >= 0.6 -> Triple(true, "Vor allem Fett verloren", "Gut. Mit mehr Eiweiß (1,6–2 g je kg) und 2× Kraft pro Woche bleibt noch mehr Muskel.")
                else -> Triple(false, "Auch Muskeln verloren", "Mehr Eiweiß, 2–3× Krafttraining pro Woche und ein etwas kleineres Defizit helfen. In den ersten Wochen ist ein Teil auch Wasser.")
            }
            gain && w > 0 -> when {
                share <= 0.5 -> Triple(true, "Vor allem Muskeln aufgebaut", "Super: dein Überschuss geht in die Muskeln. Weiter so mit Krafttraining und Eiweiß.")
                share <= 0.7 -> Triple(true, "Muskeln und etwas Fett", "Okay. Ein etwas kleinerer Überschuss (+250 kcal) bringt mehr Muskeln pro Kilo.")
                else -> Triple(false, "Vor allem Fett zugelegt", "Überschuss etwas kleiner machen und Krafttraining steigern, dann wird mehr daraus Muskel.")
            }
            else -> Triple(null, if (w > 0) "Etwas zugenommen" else "Etwas abgenommen", "Der Trend geht gerade entgegen deinem Ziel. Schau auf die nächsten Wochen.")
        }
        return CompositionReport(p, span, w, fat, lean, share, good, title, advice)
    }
}
