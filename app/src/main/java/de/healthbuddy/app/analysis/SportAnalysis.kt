package de.healthbuddy.app.analysis

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Eine Trainingseinheit mit Pulsverlauf (Schläge pro Minute, ein Wert je Minute). */
data class Workout(
    val type: String,           // Anzeigename, z. B. „Crosstrainer“
    val emoji: String,
    val start: LocalDateTime,
    val minutes: Int,
    val kcal: Int? = null,
    val hrPerMin: List<Int> = emptyList(),
    val recoveryDrop1Min: Int? = null,   // Pulsabfall in der ersten Minute nach dem Ende
    val strength: Boolean = false,
    val distanceKm: Double? = null,
    /** Zugehöriger Eintrag in Health Connect (zum Löschen eigener Einträge), null in Beispieldaten. */
    val entry: de.healthbuddy.app.WorkoutEntry? = null,
    /** kcal nicht gemessen, sondern aus Sportart, Dauer und Strecke geschätzt. */
    val kcalEstimated: Boolean = false,
    /** Runden oder Bahnen und der Schwimmstil, wenn die Uhr sie schickt. */
    val laps: List<Lap> = emptyList(),
    val style: SwimStyle? = null,
) {
    val avgHr: Int? get() = hrPerMin.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
    val maxHr: Int? get() = hrPerMin.maxOrNull()
}

data class DayValue(val date: LocalDate, val value: Double)

data class Zone(val number: Int, val name: String, val fromBpm: Int, val toBpm: Int)

data class TypeProgress(val type: String, val emoji: String, val firstAvgHr: Int, val lastAvgHr: Int, val sessions: Int, val points: List<Int>)

data class SportReport(
    val hrMax: Int, val hrRest: Int,
    val zones: List<Zone>,
    val weekZoneMin: List<Int>,                 // Minuten je Zone 1..5, letzte 7 Tage
    val belowThresholdShare: Double,            // Anteil Zone 1–3
    val intensityMin: Int,                      // WHO: moderat + 2 × intensiv
    val intensityGoal: Int,
    val strengthDays: Int,
    val acute: Double, val chronic: Double, val acwr: Double?,
    val weeklyLoad: List<Double>,               // letzte 6 Wochen, älteste zuerst
    val restingTrend: List<DayValue>,
    val restingChange: Double?,                 // Schläge, Anfang zu Ende der Trendlinie
    val vo2: List<DayValue>,                    // gemessen oder geschätzt
    val vo2Estimated: Boolean,
    val vo2Change: Double?,
    val progress: List<TypeProgress>,
    val recovery: Int?,
    val recent: List<Workout>,
    val insights: List<String>,
    val fitness: FitnessReport? = null,
)

/**
 * Sportanalyse:
 * Maximalpuls nach Tanaka (208 − 0,7 × Alter) oder höchster gemessener Wert,
 * Zonen nach Herzfrequenzreserve (Karvonen) 50/60/70/80/90 %,
 * WHO-Empfehlung 150–300 Intensitätsminuten pro Woche (intensiv zählt doppelt) plus 2 Krafttage,
 * Trainingslast als Edwards-TRIMP (Minuten × Zonennummer), Verhältnis akut 7 Tage zu chronisch 28 Tage
 * (Bereich 0,8–1,3 nach Gabbett 2016), polarisiertes Training ~80/20 (Seiler),
 * Ruhepuls-Trend als lineare Regression, VO₂max-Schätzung nach Uth et al. 2004 (15,3 × HFmax/HFruhe),
 * Erholungspuls: Abfall > 12 Schläge in 1 Minute gilt als normal (Cole et al. 1999).
 */
object SportAnalysis {
    fun hrMaxFor(age: Int, observed: Int?): Int = maxOf((208 - 0.7 * age).roundToInt(), observed ?: 0)

    fun zones(hrMax: Int, hrRest: Int): List<Zone> {
        val r = hrMax - hrRest
        fun at(p: Double) = (hrRest + p * r).roundToInt()
        val names = listOf("Locker", "Grundlage", "Tempo", "Schwelle", "Maximal")
        return (0 until 5).map { i -> Zone(i + 1, names[i], at(0.5 + 0.1 * i), if (i == 4) hrMax else at(0.6 + 0.1 * i) - 1) }
    }

    fun zoneOf(bpm: Int, zones: List<Zone>): Int = zones.lastOrNull { bpm >= it.fromBpm }?.number ?: 0

    fun trimp(w: Workout, zones: List<Zone>): Double =
        if (w.hrPerMin.isEmpty()) w.minutes * (if (w.strength) 2.0 else 1.5)
        else w.hrPerMin.sumOf { zoneOf(it, zones).toDouble() }

    /** Steigung pro Tag einer einfachen linearen Regression. */
    fun slope(points: List<DayValue>): Double? {
        if (points.size < 5) return null
        val x0 = points.first().date
        val xs = points.map { ChronoUnit.DAYS.between(x0, it.date).toDouble() }
        val ys = points.map { it.value }
        val mx = xs.average(); val my = ys.average()
        val den = xs.sumOf { (it - mx) * (it - mx) }
        if (den == 0.0) return null
        return xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / den
    }

    fun analyze(
        workouts: List<Workout>, restingHr: List<DayValue>, vo2Measured: List<DayValue>,
        age: Int, today: LocalDate,
    ): SportReport {
        val rest = restingHr.sortedBy { it.date }
        val hrRest = rest.takeLast(7).map { it.value }.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: 60
        val hrMax = hrMaxFor(age, workouts.mapNotNull { it.maxHr }.maxOrNull())
        val zones = zones(hrMax, hrRest)

        val weekStart = today.minusDays(6)
        val week = workouts.filter { !it.start.toLocalDate().isBefore(weekStart) }
        val zoneMin = IntArray(5)
        week.forEach { w -> w.hrPerMin.forEach { b -> zoneOf(b, zones).takeIf { it > 0 }?.let { zoneMin[it - 1]++ } } }
        val totalZ = zoneMin.sum().coerceAtLeast(1)
        val below = (zoneMin[0] + zoneMin[1] + zoneMin[2]).toDouble() / totalZ
        val withoutHr = week.filter { it.hrPerMin.isEmpty() && !it.strength }.sumOf { it.minutes }
        val intensity = zoneMin[1] + zoneMin[2] + 2 * (zoneMin[3] + zoneMin[4]) + withoutHr
        val strengthDays = week.filter { it.strength }.map { it.start.toLocalDate() }.distinct().size

        fun loadBetween(from: LocalDate, to: LocalDate) = workouts.filter { val d = it.start.toLocalDate(); !d.isBefore(from) && !d.isAfter(to) }.sumOf { trimp(it, zones) }
        val acute = loadBetween(today.minusDays(6), today)
        val chronic = loadBetween(today.minusDays(27), today) / 4.0
        val acwr = if (chronic > 0) acute / chronic else null
        val weekly = (5 downTo 0).map { k -> loadBetween(today.minusDays(6L + 7 * k), today.minusDays(7L * k)) }

        val restSlope = slope(rest)
        val restChange = restSlope?.let { s -> s * ChronoUnit.DAYS.between(rest.first().date, rest.last().date) }

        val vo2Est = vo2Measured.isEmpty()
        val vo2 = if (!vo2Est) vo2Measured.sortedBy { it.date }
            else rest.windowed(7, 7).map { w -> DayValue(w.last().date, 15.3 * hrMax / w.map { it.value }.average()) }
        val vo2Change = if (vo2.size >= 2) vo2.last().value - vo2.first().value else null

        val progress = workouts.filter { it.avgHr != null && !it.strength }.groupBy { it.type }.mapNotNull { (type, ws) ->
            val s = ws.sortedBy { it.start }
            if (s.size < 4) return@mapNotNull null
            val k = (s.size / 3).coerceAtLeast(2)
            val first = s.take(k).mapNotNull { it.avgHr }.average().roundToInt()
            val last = s.takeLast(k).mapNotNull { it.avgHr }.average().roundToInt()
            TypeProgress(type, s.first().emoji, first, last, s.size, s.mapNotNull { it.avgHr })
        }.sortedByDescending { it.sessions }

        val recovery = workouts.sortedBy { it.start }.mapNotNull { it.recoveryDrop1Min }.takeLast(5).takeIf { it.isNotEmpty() }?.average()?.roundToInt()

        val insights = buildList {
            restChange?.let { if (it <= -2) add("Dein Ruhepuls ist um ${(-it).roundToInt()} Schläge gesunken. Dein Herz pumpt pro Schlag mehr Blut, ein klassisches Zeichen besserer Ausdauer.") }
            progress.firstOrNull { it.firstAvgHr - it.lastAvgHr >= 3 }?.let { add("${it.emoji} ${it.type}: gleiche Einheit, im Schnitt ${it.firstAvgHr - it.lastAvgHr} Schläge ruhiger als am Anfang.") }
            if (totalZ > 60 && below < 0.7) add("Viel Zeit über der Schwelle. Mehr lockere Grundlagen-Einheiten (Zone 2) bringen Ausdauer bei weniger Erschöpfung, etwa 80 % locker, 20 % hart.")
            acwr?.let { if (it > 1.5) add("Diese Woche deutlich mehr Belastung als gewohnt. Steigere lieber in kleinen Schritten, so sinkt das Verletzungsrisiko.") }
            if (intensity >= 150) add("WHO-Empfehlung für diese Woche geschafft: $intensity von 150 Intensitätsminuten.")
            if (strengthDays < 2) add("Noch ${2 - strengthDays}× Kraft diese Woche, dann ist auch die Muskel-Empfehlung erfüllt.")
        }

        return SportReport(
            hrMax = hrMax, hrRest = hrRest, zones = zones, weekZoneMin = zoneMin.toList(),
            belowThresholdShare = below, intensityMin = intensity, intensityGoal = 150, strengthDays = strengthDays,
            acute = acute, chronic = chronic, acwr = acwr, weeklyLoad = weekly,
            restingTrend = rest.takeLast(90), restingChange = restChange,
            vo2 = vo2, vo2Estimated = vo2Est, vo2Change = vo2Change,
            progress = progress, recovery = recovery,
            recent = workouts.sortedByDescending { it.start }.take(6),
            insights = insights,
        ).let { it.copy(fitness = FitnessAnalysis.analyze(it, workouts, today)) }
    }
}
