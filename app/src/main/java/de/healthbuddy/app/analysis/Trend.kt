package de.healthbuddy.app.analysis

import de.healthbuddy.app.goal.EnergyCalc
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.goal.ewmaTrend
import de.healthbuddy.app.goal.slopePerDay
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Ein Tag der Gewichtskurve: Waagenwert (falls gewogen) und geglätteter Trend. */
data class TrendPoint(val date: LocalDate, val raw: Double?, val trend: Double)

/**
 * Gemessener Energiebedarf und Zielprognose.
 * [tdee] = gegessene kcal minus Gewichtsänderung × 7.700 (wie MacroFactor), null bei zu wenig Daten.
 */
data class TrendReport(
    val points: List<TrendPoint>,
    val trendKg: Double,
    /** Tempo in kg pro Woche (Ausgleichsgerade der letzten 4 Wochen). */
    val perWeek: Double?,
    val tdee: Int?,
    val tdeeDays: Int,
    val avgIntake: Int?,
    /** Bedarf laut Fragebogen-Formel (Tagesziel minus geplantes Defizit). */
    val plannedTdee: Int?,
    val target: Double?,
    val forecast: LocalDate?,
    val earliest: LocalDate?,
    val latest: LocalDate?,
    val reached: Boolean,
    /** true: Gewicht bewegt sich gerade nicht Richtung Ziel. */
    val stalled: Boolean,
)

object TrendAnalysis {
    const val WINDOW = 28L
    private const val MIN_DAYS = 10
    private const val MIN_WEIGHINGS = 6

    /** Tageskurve vom ersten Wiegen bis heute: Trend läuft an Tagen ohne Waage einfach weiter. */
    fun curve(weights: List<Pair<LocalDate, Double>>, today: LocalDate, days: Long = 90): List<TrendPoint> {
        if (weights.isEmpty()) return emptyList()
        val daily = weights.groupBy { it.first }.mapValues { (_, l) -> l.map { it.second }.average() }
        val trend = ewmaTrend(weights).toMap()
        val start = maxOf(daily.keys.min(), today.minusDays(days))
        var last = ewmaTrend(weights).lastOrNull { !it.first.isAfter(start) }?.second ?: daily.getValue(daily.keys.min())
        val out = mutableListOf<TrendPoint>()
        var d = start
        while (!d.isAfter(today)) {
            trend[d]?.let { last = it }
            out += TrendPoint(d, daily[d], last)
            d = d.plusDays(1)
        }
        return out
    }

    fun build(
        weights: List<Pair<LocalDate, Double>>,
        intakeByDay: Map<LocalDate, Double>,
        creditByDay: Map<LocalDate, Double>,
        kcalGoal: Int,
        plannedAdjustment: Int,
        target: Double?,
        direction: GoalDirection,
        today: LocalDate = LocalDate.now(),
    ): TrendReport? {
        val points = curve(weights, today)
        if (points.isEmpty()) return null
        val from = today.minusDays(WINDOW)
        val daily = weights.groupBy { it.first }.map { (d, l) -> d to l.map { it.second }.average() }.sortedBy { it.first }
        val window = daily.filter { !it.first.isBefore(from) && it.first.isBefore(today.plusDays(1)) }
        val slope = if (window.size >= 3) slopePerDay(window) else null
        val perWeek = slope?.times(7)

        // Bedarf: nur abgeschlossene, vollständig eingetragene Tage (wie das Nachjustieren)
        val days = (1..WINDOW).map { today.minusDays(it) }
        val complete = days.filter { (intakeByDay[it] ?: 0.0) >= kcalGoal * 0.6 }
        val tdee = if (slope != null && complete.size >= MIN_DAYS && window.size >= MIN_WEIGHINGS) {
            val avg = complete.map { intakeByDay.getValue(it) }.average()
            // Sport-Gutschrift steckt im Gegessenen; als Bedarf zählt der ganze Tag inkl. Sport
            (avg - slope * EnergyCalc.KCAL_PER_KG).takeIf { it in 1000.0..6000.0 }
        } else null
        val avgIntake = complete.takeIf { it.isNotEmpty() }?.map { intakeByDay.getValue(it) }?.average()

        val now = points.last().trend
        val gain = direction == GoalDirection.GAIN
        val tgt = target?.takeIf { it > 0 }
        val reached = tgt != null && direction != GoalDirection.HOLD && (if (gain) now >= tgt else now <= tgt)
        val towards = perWeek != null && (if (gain) perWeek >= 0.05 else perWeek <= -0.05)
        var forecast: LocalDate? = null
        var earliest: LocalDate? = null
        var latest: LocalDate? = null
        if (tgt != null && !reached && direction != GoalDirection.HOLD && towards && slope != null) {
            val rest = abs(now - tgt)
            val rate = abs(slope)
            forecast = today.plusDays((rest / rate).roundToInt().toLong())
            // Spanne aus der Unsicherheit der Steigung (mind. ±15 %)
            val rel = (slopeError(window)?.div(rate) ?: 0.25).coerceIn(0.15, 0.6)
            earliest = today.plusDays((rest / (rate * (1 + rel))).roundToInt().toLong())
            latest = today.plusDays((rest / (rate * (1 - rel))).roundToInt().toLong())
            // über 3 Jahre ist keine seriöse Prognose: dann wie „kein klares Tempo“ behandeln
            if (forecast.isAfter(today.plusYears(3))) { forecast = null; earliest = null; latest = null }
        }
        return TrendReport(
            points = points, trendKg = now, perWeek = perWeek,
            tdee = tdee?.roundToInt(), tdeeDays = complete.size, avgIntake = avgIntake?.roundToInt(),
            plannedTdee = (kcalGoal - plannedAdjustment).takeIf { kcalGoal > 0 },
            target = tgt, forecast = forecast, earliest = earliest, latest = latest,
            reached = reached, stalled = tgt != null && !reached && direction != GoalDirection.HOLD && perWeek != null && (!towards || forecast == null),
        )
    }

    /** Standardfehler der Steigung (kg/Tag). */
    private fun slopeError(points: List<Pair<LocalDate, Double>>): Double? {
        if (points.size < 5) return null
        val x0 = points.first().first
        val xs = points.map { ChronoUnit.DAYS.between(x0, it.first).toDouble() }
        val ys = points.map { it.second }
        val mx = xs.average(); val my = ys.average()
        val sxx = xs.sumOf { (it - mx) * (it - mx) }
        if (sxx < 1e-9) return null
        val b = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / sxx
        val a = my - b * mx
        val sse = xs.indices.sumOf { val r = ys[it] - (a + b * xs[it]); r * r }
        return sqrt(sse / (points.size - 2) / sxx)
    }
}
