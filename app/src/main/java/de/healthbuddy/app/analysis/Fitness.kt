package de.healthbuddy.app.analysis

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ein Fitness-Messwert früher und jetzt. better = null: keine klare Änderung. */
data class FitnessMetric(
    val emoji: String, val label: String,
    val before: String, val now: String, val change: String,
    val better: Boolean?, val note: String,
)

data class FitnessReport(val weeks: Int, val improved: Int, val headline: String, val metrics: List<FitnessMetric>)

/**
 * Fitness-Fortschritt: vergleicht das erste mit dem letzten Drittel der Daten (mind. 2 Werte je Seite).
 * - VO₂max (gemessen oder nach Uth 2004 geschätzt), +1 ml/kg/min ≈ deutlich messbar
 * - Ruhepuls-Trend (Regression), sinkt mit Ausdauertraining
 * - Tempo bei gleichem Puls: km/h auf 60 % Herzfrequenzreserve umgerechnet (Karvonen),
 *   klassischer „Efficiency Factor“ aus der Trainingssteuerung
 * - Gleiche Einheit, weniger Puls (Ø-Puls je Sportart)
 * - Erholungspuls: Abfall in der 1. Minute nach dem Training (Cole 1999), steigt mit Fitness
 */
object FitnessAnalysis {
    private fun de1(v: Double) = String.format(Locale.GERMANY, "%.1f", v)

    private fun <T> halves(xs: List<T>): Pair<List<T>, List<T>>? {
        if (xs.size < 4) return null
        val k = (xs.size / 3).coerceAtLeast(2)
        return xs.take(k) to xs.takeLast(k)
    }

    /** Tempo in km/h, umgerechnet auf 60 % der Herzfrequenzreserve; null wenn nicht sinnvoll. */
    fun normalizedSpeed(w: Workout, hrRest: Int, hrMax: Int): Double? {
        val km = w.distanceKm ?: return null
        val avg = w.avgHr ?: return null
        if (w.strength || km < 0.3 || w.minutes < 10) return null
        val f = (avg - hrRest).toDouble() / (hrMax - hrRest).coerceAtLeast(20)
        if (f !in 0.35..0.9) return null
        return km / (w.minutes / 60.0) * 0.6 / f
    }

    fun analyze(r: SportReport, workouts: List<Workout>, today: LocalDate): FitnessReport? {
        val metrics = mutableListOf<FitnessMetric>()
        val first = workouts.minOfOrNull { it.start.toLocalDate() } ?: r.restingTrend.firstOrNull()?.date
        val weeks = first?.let { (ChronoUnit.DAYS.between(it, today) / 7).toInt() } ?: 0

        // Tempo bei gleichem Puls
        val refHr = (r.hrRest + 0.6 * (r.hrMax - r.hrRest)).roundToInt()
        workouts.sortedBy { it.start }.mapNotNull { w -> normalizedSpeed(w, r.hrRest, r.hrMax)?.let { w to it } }
            .groupBy { it.first.type }.mapNotNull { (type, l) ->
                halves(l)?.let { (a, b) -> Triple(type to l.first().first.emoji, a.map { it.second }.average(), b.map { it.second }.average()) }
            }.maxByOrNull { abs(it.third - it.second) }?.let { (t, a, b) ->
                val d = b - a
                metrics += FitnessMetric(
                    t.second, "Tempo bei Puls $refHr", "${de1(a)} km/h", "${de1(b)} km/h",
                    (if (d >= 0) "+" else "−") + de1(abs(d)) + " km/h",
                    if (abs(d) < 0.2) null else d > 0,
                    "${t.first}: bei gleicher Anstrengung schneller unterwegs heißt, Herz und Muskeln arbeiten sparsamer.",
                )
            }
        // VO2max
        r.vo2Change?.let { d ->
            metrics += FitnessMetric(
                "🫁", if (r.vo2Estimated) "VO₂max (geschätzt)" else "VO₂max",
                de1(r.vo2.first().value), de1(r.vo2.last().value),
                (if (d >= 0) "+" else "−") + de1(abs(d)),
                if (abs(d) < 0.5) null else d > 0,
                "Wie viel Sauerstoff dein Körper pro Minute verwerten kann. Der wichtigste einzelne Messwert für Ausdauer und Gesundheit.",
            )
        }
        // Ruhepuls
        r.restingChange?.let { d ->
            val now = r.hrRest
            metrics += FitnessMetric(
                "💓", "Ruhepuls", "${(now - d).roundToInt()} bpm", "$now bpm",
                (if (d <= 0) "−" else "+") + "${abs(d).roundToInt()}",
                if (abs(d) < 1) null else d < 0,
                "Ein ruhigeres Herz pumpt pro Schlag mehr Blut.",
            )
        }
        // Gleiche Einheit, weniger Puls
        r.progress.maxByOrNull { it.firstAvgHr - it.lastAvgHr }?.let { p ->
            val d = p.firstAvgHr - p.lastAvgHr
            metrics += FitnessMetric(
                p.emoji, "Puls beim ${p.type}", "Ø ${p.firstAvgHr}", "Ø ${p.lastAvgHr}",
                if (d >= 0) "−$d" else "+${-d}",
                if (abs(d) < 2) null else d > 0,
                "Gleiche Einheit, weniger Puls: dieselbe Arbeit fällt dir leichter.",
            )
        }
        // Erholungspuls
        halves(workouts.sortedBy { it.start }.mapNotNull { it.recoveryDrop1Min })?.let { (a, b) ->
            val x = a.average(); val y = b.average(); val d = y - x
            metrics += FitnessMetric(
                "⏱️", "Erholung nach 1 Minute", "−${x.roundToInt()} bpm", "−${y.roundToInt()} bpm",
                (if (d >= 0) "+" else "−") + "${abs(d).roundToInt()}",
                if (abs(d) < 2) null else d > 0,
                "Je schneller der Puls nach dem Training fällt, desto besser erholt sich dein Herz.",
            )
        }
        if (metrics.isEmpty()) return null
        val up = metrics.count { it.better == true }
        val down = metrics.count { it.better == false }
        val headline = when {
            up >= 2 && up > down -> "Du bist fitter geworden 💪"
            up > down -> "Es geht voran"
            down > up -> "Gerade etwas weniger fit, das ist normal nach Pausen oder Stress"
            else -> "Stabil: deine Fitness hält sich"
        }
        return FitnessReport(weeks, up, headline, metrics.sortedBy { if (it.better == true) 0 else if (it.better == null) 1 else 2 })
    }
}
