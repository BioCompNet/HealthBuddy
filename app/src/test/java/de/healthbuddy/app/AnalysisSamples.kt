package de.healthbuddy.app

import de.healthbuddy.app.analysis.DayValue
import de.healthbuddy.app.analysis.SleepNight
import de.healthbuddy.app.analysis.SleepStage
import de.healthbuddy.app.analysis.StageSpan
import de.healthbuddy.app.analysis.Workout
import java.time.LocalDate
import kotlin.math.sin

/** Realistische Beispieldaten für Vorschaubilder und Tests. */
object AnalysisSamples {
    val today: LocalDate = LocalDate.of(2026, 12, 20)

    /** Eine Nacht mit 5 Zyklen: Tiefschlaf früh, REM später. */
    fun stages(seed: Int, total: Int): List<StageSpan> {
        val out = mutableListOf<StageSpan>()
        var t = 0
        fun add(m: Int, s: SleepStage) { if (m > 0) { out += StageSpan(t, t + m, s); t += m } }
        add(9 + seed % 7, SleepStage.AWAKE)
        val cycles = 5
        for (c in 0 until cycles) {
            add(14 + (seed + c) % 6, SleepStage.LIGHT)
            add((30 - c * 7 + seed % 5).coerceAtLeast(3), SleepStage.DEEP)
            add(10 + (c + seed) % 5, SleepStage.LIGHT)
            add(10 + c * 7, SleepStage.REM)
            if (c == 2 || c == 4) add(3 + seed % 4, SleepStage.AWAKE)
        }
        if (t < total) add(total - t - 4, SleepStage.LIGHT)
        if (t < total) add(total - t, SleepStage.AWAKE)
        return out
    }

    fun nights(): List<SleepNight> = (29 downTo 0).map { k ->
        val d = today.minusDays(k.toLong())
        val weekend = d.dayOfWeek.value >= 6
        val bed = d.minusDays(1).atTime(if (weekend) 0 else 23, 0).plusMinutes(((k * 37) % 50).toLong()).let { if (weekend) it.plusDays(1) else it }
        val dur = (if (weekend) 480 else 435) + ((k * 23) % 40) - 20
        val stg = stages(k, dur)
        SleepNight(d, bed, bed.plusMinutes(stg.last().toMin.toLong()), stg, restingHr = 55 + (k % 5) - (if (k == 0) 2 else 0),
            hrvMs = 46.0 + 5 * sin(k.toDouble()) + (if (k == 0) 4 else 0), breathsPerMin = 14.2 + (k % 3) * 0.3)
    }

    val workoutDays: Set<LocalDate> get() = workouts().map { it.start.toLocalDate() }.toSet()

    private fun hr(minutes: Int, base: Int, peak: Int, intervals: Boolean = false) = (0 until minutes).map { m ->
        val warm = (m.coerceAtMost(8) / 8.0)
        val v = base + (peak - base) * warm + (if (intervals && (m / 3) % 2 == 1) 18 else 0) + 3 * sin(m / 2.0)
        v.toInt()
    }

    fun workouts(): List<Workout> {
        val list = mutableListOf<Workout>()
        // 12 Wochen: Crosstrainer wird ruhiger (Ø-Puls sinkt), Schwimmen, Volleyball, Gym
        for (w in 0 until 12) {
            val weekStart = today.minusDays(6L + 7 * (11 - w))
            val calm = w * 1.1
            list += Workout("Crosstrainer", "🏃", weekStart.plusDays(0).atTime(18, 0), 35, 330, hr(35, 105, (150 - calm).toInt()), recoveryDrop1Min = 18 + w / 3)
            list += Workout("Schwimmen", "🏊", weekStart.plusDays(2).atTime(7, 0), 40, 380, hr(40, 100, (142 - calm / 2).toInt()))
            if (w % 2 == 0 || w >= 10) list += Workout("Volleyball", "🏐", weekStart.plusDays(4).atTime(19, 30), 90, 520, hr(90, 100, 150, intervals = true))
            list += Workout("Gym", "🏋️", weekStart.plusDays(5).atTime(10, 0), 50, 260, hr(50, 95, 118), strength = true)
            // Laufband: bei ähnlichem Puls jede Woche etwas schneller
            val kmh = 8.4 + w * 0.11
            list += Workout("Laufband", "🏃‍♀️", weekStart.plusDays(1).atTime(19, 0), 30, 310, hr(30, 108, 151 - w / 3), distanceKm = kmh * 0.5)
            if (w >= 9) list += Workout("Crosstrainer", "🏃", weekStart.plusDays(3).atTime(18, 0), 30, 290, hr(30, 105, (146 - calm).toInt()), recoveryDrop1Min = 22)
        }
        return list.filter { !it.start.toLocalDate().isAfter(today) }
    }

    fun resting(): List<DayValue> = (89 downTo 0).map { k ->
        DayValue(today.minusDays(k.toLong()), 61.0 - (89 - k) * 0.06 + 1.6 * sin(k * 1.7))
    }
}
