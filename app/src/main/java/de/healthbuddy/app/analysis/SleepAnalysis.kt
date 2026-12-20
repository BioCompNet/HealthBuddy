package de.healthbuddy.app.analysis

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Schlafphase, wie sie Health Connect liefert (SleepSessionRecord.Stage). */
enum class SleepStage(val label: String) { AWAKE("Wach"), REM("REM"), LIGHT("Leicht"), DEEP("Tief"), UNKNOWN("Schlaf") }

/** Abschnitt einer Nacht, Minuten ab Zubettgehen. */
data class StageSpan(val fromMin: Int, val toMin: Int, val stage: SleepStage) {
    val minutes get() = toMin - fromMin
}

/** Eine Nacht mit optionalen Körperwerten (Ruhepuls und HRV in der Nacht). */
data class SleepNight(
    val date: LocalDate,               // Tag des Aufwachens
    val start: LocalDateTime,
    val end: LocalDateTime,
    val stages: List<StageSpan> = emptyList(),
    val restingHr: Int? = null,
    val hrvMs: Double? = null,
    val breathsPerMin: Double? = null,
) {
    val inBedMin: Int get() = ChronoUnit.MINUTES.between(start, end).toInt()
    val hasStages: Boolean get() = stages.any { it.stage != SleepStage.UNKNOWN && it.stage != SleepStage.AWAKE }
    fun minutesIn(s: SleepStage) = stages.filter { it.stage == s }.sumOf { it.minutes }
    val asleepMin: Int get() = if (stages.isEmpty()) inBedMin else stages.filter { it.stage != SleepStage.AWAKE }.sumOf { it.minutes }
    /** Minuten bis zum ersten Schlaf (Einschlaflatenz). */
    val latencyMin: Int get() = stages.sortedBy { it.fromMin }.firstOrNull { it.stage != SleepStage.AWAKE }?.fromMin ?: 0
    /** Wachzeit nach dem Einschlafen (WASO). */
    val wasoMin: Int get() = stages.filter { it.stage == SleepStage.AWAKE && it.fromMin >= latencyMin }.sumOf { it.minutes }
    /** Schlafmitte in Minuten ab Mitternacht des Vortags (z. B. 27*60 = 03:00). */
    val midpointMin: Int get() {
        val base = date.minusDays(1).atStartOfDay()
        return ChronoUnit.MINUTES.between(base, start).toInt() + inBedMin / 2
    }
}

/** Ein Bewertungsbereich mit typischem Bereich für gesunde Erwachsene. */
data class Range(val low: Double, val high: Double) {
    operator fun contains(v: Double) = v in low..high
}

enum class Verdict(val word: String) { GREAT("sehr gut"), GOOD("gut"), OK("okay"), LOW("ausbaufähig") }

data class SleepReport(
    val night: SleepNight,
    val score: Int,
    val verdict: Verdict,
    val scoreParts: List<Pair<String, Int>>,       // Name to erreichte Punkte
    val durationGoal: Range,                        // Stunden
    val efficiency: Double,                         // 0..1
    val deepShare: Double, val remShare: Double, val lightShare: Double,
    val deepRange: Range, val remRange: Range, val lightRange: Range,
    val midpointSdMin: Int?,                        // Regelmäßigkeit
    val socialJetlagMin: Int?,                      // Wochenende vs. Werktage
    val hrBaseline: Double?, val hrvBaseline: Double?, val hrvSd: Double?,
    val avgSleepMin14: Int?,
    val history: List<SleepNight>,                  // älteste zuerst
    val insights: List<String>,
)

/**
 * Schlafanalyse nach gängigen Schlafmedizin-Kennzahlen:
 * Dauer nach AASM/SRS- und NSF-Empfehlung (Erwachsene 7–9 h, 14–17 J. 8–10 h, ab 65 J. 7–8 h),
 * Schlafeffizienz (≥ 85 % gilt als gut), Einschlaflatenz (≤ 30 min), WASO,
 * Phasenanteile (typische Bereiche nach Ohayon 2004 für Erwachsene),
 * Regelmäßigkeit als Streuung der Schlafmitte und sozialer Jetlag (Wittmann 2006).
 */
object SleepAnalysis {
    val DEEP = Range(0.13, 0.23)
    val REM = Range(0.18, 0.25)
    val LIGHT = Range(0.45, 0.60)

    fun durationGoal(age: Int): Range = when {
        age < 13 -> Range(9.0, 12.0)
        age < 18 -> Range(8.0, 10.0)
        age >= 65 -> Range(7.0, 8.0)
        else -> Range(7.0, 9.0)
    }

    private fun mean(xs: List<Double>) = if (xs.isEmpty()) null else xs.average()
    private fun sd(xs: List<Double>): Double? {
        if (xs.size < 3) return null
        val m = xs.average()
        return sqrt(xs.sumOf { (it - m) * (it - m) } / (xs.size - 1))
    }

    /** Punkte 0..max, linear zwischen schlecht und gut. */
    private fun pts(v: Double, bad: Double, good: Double, max: Int): Int {
        val f = ((v - bad) / (good - bad)).coerceIn(0.0, 1.0)
        return (f * max).roundToInt()
    }

    fun analyze(nights: List<SleepNight>, age: Int, workoutDays: Set<LocalDate> = emptySet()): SleepReport? {
        val sorted = nights.sortedBy { it.date }
        val n = sorted.lastOrNull() ?: return null
        val goal = durationGoal(age)
        val hours = n.asleepMin / 60.0
        val eff = if (n.inBedMin > 0) n.asleepMin.toDouble() / n.inBedMin else 0.0
        val asleep = n.asleepMin.coerceAtLeast(1).toDouble()
        val deep = n.minutesIn(SleepStage.DEEP) / asleep
        val rem = n.minutesIn(SleepStage.REM) / asleep
        val light = n.minutesIn(SleepStage.LIGHT) / asleep

        val last14 = sorted.takeLast(14)
        val mids = last14.map { it.midpointMin.toDouble() }
        val midSd = sd(mids)?.roundToInt()
        val weekend = last14.filter { it.date.dayOfWeek == DayOfWeek.SATURDAY || it.date.dayOfWeek == DayOfWeek.SUNDAY }.map { it.midpointMin.toDouble() }
        val week = last14.filter { it.date.dayOfWeek != DayOfWeek.SATURDAY && it.date.dayOfWeek != DayOfWeek.SUNDAY }.map { it.midpointMin.toDouble() }
        val jetlag = if (weekend.size >= 2 && week.size >= 3) abs(weekend.average() - week.average()).roundToInt() else null

        val before = sorted.dropLast(1).takeLast(30)
        val hrBase = mean(before.mapNotNull { it.restingHr?.toDouble() })
        val hrvVals = before.mapNotNull { it.hrvMs }
        val hrvBase = mean(hrvVals)

        // Schlafwert: Dauer 35, Effizienz 20, Tief+REM 20, Regelmäßigkeit 15, Einschlafen+Wachphasen 10
        val durPts = when {
            hours in goal.low..goal.high -> 35
            hours < goal.low -> pts(hours, goal.low - 2.5, goal.low, 35)
            else -> pts(-hours, -(goal.high + 2.5), -goal.high, 35)
        }
        val effPts = pts(eff, 0.70, 0.90, 20)
        val stagePts = if (n.hasStages) (pts(deep, 0.05, DEEP.low, 10) + pts(rem, 0.08, REM.low, 10)) else 14
        val regPts = midSd?.let { pts(-it.toDouble(), -90.0, -30.0, 15) } ?: 10
        val restPts = (pts(-n.latencyMin.toDouble(), -45.0, -15.0, 5) + pts(-n.wasoMin.toDouble(), -60.0, -20.0, 5))
        val score = durPts + effPts + stagePts + regPts + restPts
        val verdict = when { score >= 85 -> Verdict.GREAT; score >= 70 -> Verdict.GOOD; score >= 55 -> Verdict.OK; else -> Verdict.LOW }

        val insights = buildList {
            if (hours < goal.low) add("Etwa ${fmtH(goal.low * 60 - n.asleepMin)} unter deinem Ziel. Schon 30 Minuten früher ins Bett bringen viel.")
            if (eff < 0.85) add("Du liegst viel wach. Erst ins Bett, wenn du müde bist, und das Bett nur zum Schlafen nutzen (Stimulus-Kontrolle) hebt die Effizienz.")
            midSd?.let { if (it > 45) add("Deine Schlafzeiten schwanken um ±$it min. Feste Aufstehzeiten, auch am Wochenende, stabilisieren die innere Uhr.") }
            jetlag?.let { if (it >= 60) add("Am Wochenende schläfst du ${fmtH(it.toDouble())} später: das ist wie ein kleiner Jetlag jede Woche.") }
            if (n.restingHr != null && hrBase != null && n.restingHr - hrBase >= 5)
                add("Dein Puls in der Nacht war ${(n.restingHr - hrBase).roundToInt()} Schläge höher als sonst. Das kommt nach spätem Essen, Alkohol, Stress oder einem beginnenden Infekt vor.")
            // Sport-Effekt: nur mit genug Nächten auf beiden Seiten
            if (workoutDays.isNotEmpty() && sorted.all { it.hasStages }) {
                val withSport = sorted.filter { it.date.minusDays(1) in workoutDays }.map { it.minutesIn(SleepStage.DEEP).toDouble() }
                val without = sorted.filter { it.date.minusDays(1) !in workoutDays }.map { it.minutesIn(SleepStage.DEEP).toDouble() }
                if (withSport.size >= 4 && without.size >= 4) {
                    val d = (withSport.average() - without.average()).roundToInt()
                    if (d >= 5) add("Nach Tagen mit Sport hast du im Schnitt $d Minuten mehr Tiefschlaf.")
                }
            }
            if (isEmpty()) add("Eine richtig gute Nacht. Weiter so mit deinem Rhythmus.")
        }

        return SleepReport(
            night = n, score = score, verdict = verdict,
            scoreParts = listOf("Dauer" to durPts, "Effizienz" to effPts, "Tief & REM" to stagePts, "Regelmäßigkeit" to regPts, "Ruhe" to restPts),
            durationGoal = goal, efficiency = eff,
            deepShare = deep, remShare = rem, lightShare = light,
            deepRange = DEEP, remRange = REM, lightRange = LIGHT,
            midpointSdMin = midSd, socialJetlagMin = jetlag,
            hrBaseline = hrBase, hrvBaseline = hrvBase, hrvSd = sd(hrvVals),
            avgSleepMin14 = if (last14.size >= 3) last14.map { it.asleepMin }.average().roundToInt() else null,
            history = sorted.takeLast(30),
            insights = insights,
        )
    }

    fun fmtH(min: Double): String {
        val m = min.roundToInt().coerceAtLeast(0)
        return if (m >= 60) "${m / 60} h ${"%02d".format(m % 60)} min" else "$m min"
    }
}
