package de.healthbuddy.app.analysis

import de.healthbuddy.app.body.BodyMeasurement
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.goal.Sex
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/** Vorhergesagter Wert mit Spanne. */
data class Outlook(val mid: Double, val low: Double, val high: Double)

/** Verlauf einer Körperstelle: Ausgleichsgerade durch die letzten Messungen. */
data class PartTrend(val part: BodyPart, val now: Double, val perWeek: Double, private val error: Double) {
    /** Wert in [days] Tagen, wenn es so weitergeht. Die Spanne wächst mit der Zeit. */
    fun inDays(days: Long): Outlook {
        val weeks = days / 7.0; val mid = now + perWeek * weeks
        val off = 0.5 + maxOf(error, abs(perWeek) * .15) * weeks
        return Outlook(mid, mid - off, mid + off)
    }
}

/** Unterschied einer Stelle zwischen erster und letzter Messung in cm. */
data class PartChange(val part: BodyPart, val first: Double, val last: Double, val since: LocalDate) { val diff get() = last - first }

/** Körperfett in Prozent; [measured]: von der Waage, sonst aus den Umfängen geschätzt. */
data class FatValue(val pct: Double, val measured: Boolean)

/** Statistiken und Vorhersagen zu Körpermaßen und Gewicht. Reine Rechnung, ohne Handy prüfbar. */
object BodyStats {
    /** So viele Messungen einer Stelle braucht eine Vorhersage, verteilt auf mindestens drei Wochen. */
    const val MIN_POINTS = 4
    private const val MIN_SPAN = 21L
    private const val WINDOW = 120L
    /** Weiter als zwölf Wochen in die Zukunft trägt der jetzige Verlauf nicht. */
    const val HORIZON = 84L

    /** Unter 0,5 gilt bei Erwachsenen als gesunder Bereich, ab 0,6 ist das Risiko deutlich höher (NICE NG246). */
    const val HEALTHY = 0.5
    const val HIGH = 0.6

    fun latest(body: List<BodyMeasurement>, part: BodyPart): Double? = body.lastOrNull { part in it.values }?.values?.get(part)

    fun waistToHeight(waistCm: Double?, heightCm: Double): Double? = if (waistCm == null || heightCm !in 100.0..230.0) null else waistCm / heightCm

    /** Schätzung nach der Formel der US Navy (Hodgdon und Beckett 1984) aus Umfängen und Größe, alles in cm. */
    fun navyFat(sex: Sex, heightCm: Double, neck: Double?, waist: Double?, hips: Double?): Double? {
        if (neck == null || waist == null || heightCm !in 100.0..230.0) return null
        val pct = if (sex == Sex.MALE) {
            if (waist - neck < 10) return null
            495 / (1.0324 - 0.19077 * log10(waist - neck) + 0.15456 * log10(heightCm)) - 450
        } else {
            if (hips == null || waist + hips - neck < 40) return null
            495 / (1.29579 - 0.35004 * log10(waist + hips - neck) + 0.22100 * log10(heightCm)) - 450
        }
        return pct.takeIf { it in 3.0..65.0 }
    }

    /** Ein Wert der Waage aus den letzten 30 Tagen geht vor, sonst die Schätzung aus den Umfängen. */
    fun fat(sex: Sex, heightCm: Double, body: List<BodyMeasurement>, scale: List<CompPoint>, today: LocalDate): FatValue? {
        scale.lastOrNull { it.fatKg != null && it.weightKg > 0 && !it.date.isBefore(today.minusDays(30)) }?.let { return FatValue(it.fatKg!! / it.weightKg * 100, true) }
        return navyFat(sex, heightCm, latest(body, BodyPart.NECK), latest(body, BodyPart.WAIST), latest(body, BodyPart.HIPS))?.let { FatValue(it, false) }
    }

    /** Jede Stelle, die an mindestens zwei Tagen gemessen wurde, größte Veränderung zuerst. */
    fun changes(body: List<BodyMeasurement>): List<PartChange> = BodyPart.entries.mapNotNull { p ->
        val l = body.filter { p in it.values }
        if (l.size < 2 || l.first().date == l.last().date) null else PartChange(p, l.first().values.getValue(p), l.last().values.getValue(p), l.first().date)
    }.sortedByDescending { abs(it.diff) }

    /** Letzter Wert je Tag, damit Korrekturen am selben Tag nicht doppelt zählen. */
    private fun series(body: List<BodyMeasurement>, part: BodyPart, today: LocalDate): List<Pair<LocalDate, Double>> =
        body.filter { part in it.values && !it.date.isBefore(today.minusDays(WINDOW)) }.associate { it.date to it.values.getValue(part) }.toList().sortedBy { it.first }

    fun count(body: List<BodyMeasurement>, part: BodyPart, today: LocalDate): Int = series(body, part, today).size

    /** null, solange es zu wenige Messungen gibt. */
    fun trend(body: List<BodyMeasurement>, part: BodyPart, today: LocalDate): PartTrend? {
        val s = series(body, part, today)
        if (s.size < MIN_POINTS || ChronoUnit.DAYS.between(s.first().first, s.last().first) < MIN_SPAN) return null
        val xs = s.map { ChronoUnit.DAYS.between(today, it.first) / 7.0 }; val ys = s.map { it.second }
        val mx = xs.average(); val my = ys.average()
        val sxx = xs.sumOf { (it - mx) * (it - mx) }
        val b = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / sxx
        val sse = xs.indices.sumOf { val r = ys[it] - (my + b * (xs[it] - mx)); r * r }
        return PartTrend(part, my - b * mx, b, sqrt(sse / (s.size - 2) / sxx))
    }

    /** Gewicht an einem Tag, wenn das Tempo der letzten vier Wochen bleibt; am Ziel ist Schluss. null ohne klares Tempo. */
    fun weightOn(t: TrendReport, today: LocalDate, day: LocalDate): Outlook? {
        val pace = t.perWeek ?: return null
        val weeks = ChronoUnit.DAYS.between(today, day) / 7.0
        val rel = relativeError(t, today)
        val stop = t.target?.takeIf { t.forecast != null }
        fun at(p: Double) = (t.trendKg + p * weeks).let { v -> if (stop == null) v else if (stop < t.trendKg) maxOf(v, stop) else minOf(v, stop) }
        val a = at(pace * (1 - rel)); val b = at(pace * (1 + rel))
        val off = if (weeks <= 0) 0.0 else 0.2
        return Outlook(at(pace), minOf(a, b) - off, maxOf(a, b) + off)
    }

    /** Unsicherheit des Tempos, passend zur Spanne des Zieldatums. */
    fun relativeError(t: TrendReport, today: LocalDate): Double {
        val f = t.forecast ?: return .25; val e = t.earliest ?: return .25
        val days = ChronoUnit.DAYS.between(today, e).coerceAtLeast(1)
        return (ChronoUnit.DAYS.between(today, f).toDouble() / days - 1).coerceIn(.15, .6)
    }

    /** Tage für die Vorhersage: heute, dann alle zwei Wochen, höchstens zwölf Wochen weit, dazu der Tag am Ziel. */
    fun forecastDays(today: LocalDate, goal: LocalDate?): List<LocalDate> {
        val steps = (14L..HORIZON step 14).map { today.plusDays(it) }.filter { goal == null || it.isBefore(goal.minusDays(4)) }
        return listOf(today) + steps + listOfNotNull(goal?.takeIf { it.isAfter(today) })
    }

    /** So viele Päckchen Butter zu 250 g wiegt das. */
    fun butter(kg: Double): Int = (kg / 0.25).toInt()
}
