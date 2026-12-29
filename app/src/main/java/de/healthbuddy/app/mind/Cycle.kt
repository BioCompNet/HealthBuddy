package de.healthbuddy.app.mind

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Eine Periode vom ersten bis zum letzten Tag mit Blutung. */
data class Period(val start: LocalDate, val end: LocalDate) {
    val days: Int get() = ChronoUnit.DAYS.between(start, end).toInt() + 1
}

/** Beschwerden, die in mehreren Zyklen kurz vor der Periode kamen. */
data class BeforePeriod(val what: List<String>, val times: Int, val of: Int)

/** Stand des Zyklus. Vorhersagen sind Schätzungen aus eigenen Einträgen und immer ein Zeitraum. */
data class CycleReport(
    val today: LocalDate,
    val periods: List<Period>,
    /** Längen der letzten abgeschlossenen Zyklen, älteste zuerst. */
    val lengths: List<Int>,
    /** Tag 1 ist der erste Tag der Periode; null = zu lange her oder nichts eingetragen. */
    val day: Int?,
    val next: ClosedRange<LocalDate>?,
    /** Schnitt der eigenen Zyklen, sonst der übliche Wert. */
    val length: Int,
    val periodLength: Int?,
    val before: BeforePeriod?,
    /** Geschätzte fruchtbare Tage, nur wenn ausdrücklich eingeschaltet. */
    val fertile: ClosedRange<LocalDate>? = null,
    val pause: CyclePause? = null,
    /** Alle Blutungstage, eigene und die aus Health Connect. */
    val flow: Map<LocalDate, Flow> = emptyMap(),
) {
    val bleeding: Boolean get() = periods.lastOrNull()?.let { today in it.start..it.end } == true
    /** So viele Tage ist die Periode über den geschätzten Zeitraum hinaus. */
    val lateDays: Int get() = next?.let { ChronoUnit.DAYS.between(it.endInclusive, today).toInt().coerceAtLeast(0) } ?: 0
    /** Die etwa zwei Wochen vor der nächsten Periode: Temperatur, Puls und Hunger liegen dann oft etwas höher. */
    val secondHalf: Boolean get() = !bleeding && next != null && lateDays <= 7 && !today.isBefore(next.start.minusDays(14))
    /** In der Periode hält der Körper oft Wasser: im Schnitt 0,45 kg mehr (Kanellakis 2023, 10.1002/ajhb.23951). */
    val waterDays: Boolean get() = bleeding || (next != null && today in next)
    /** Schnitt der eigenen Zyklen reicht für eine eigene Schätzung. */
    val own: Boolean get() = lengths.isNotEmpty()
    fun periodOn(d: LocalDate) = periods.any { d in it.start..it.end }
}

object CycleAnalysis {
    /** Mittlere Zyklus- und Lutealphasenlänge aus 612.613 Zyklen: Bull 2019, npj Digit Med, 10.1038/s41746-019-0152-7. */
    const val USUAL = 29
    private const val AFTER_OVULATION = 12
    private val PLAUSIBLE = 15..60
    private const val USED = 6

    /** Blutungstage zu Perioden zusammenfassen; ein oder zwei Tage Lücke trennen nicht. */
    fun periods(bleeding: Collection<LocalDate>): List<Period> {
        val out = mutableListOf<Period>()
        bleeding.sorted().forEach { d ->
            val last = out.lastOrNull()
            if (last != null && ChronoUnit.DAYS.between(last.end, d) <= 3) out[out.lastIndex] = last.copy(end = d) else out += Period(d, d)
        }
        return out
    }

    /** [other] sind Blutungstage aus Health Connect; eigene Einträge gehen vor. */
    fun analyze(notes: Collection<DayNote>, today: LocalDate, other: Map<LocalDate, Flow> = emptyMap(), fertile: Boolean = false, pause: CyclePause? = null): CycleReport {
        val flow = other + notes.mapNotNull { n -> n.flow?.let { n.date to it } }
        val periods = periods(flow.filter { (d, f) -> f.period && !d.isAfter(today) }.keys)
        val lengths = periods.zipWithNext { a, b -> ChronoUnit.DAYS.between(a.start, b.start).toInt() }.filter { it in PLAUSIBLE }.takeLast(USED)
        val last = periods.lastOrNull()
        val length = if (lengths.isEmpty()) USUAL else lengths.average().roundToInt()
        val day = last?.let { ChronoUnit.DAYS.between(it.start, today).toInt() + 1 }?.takeIf { it <= 90 && pause == null }
        // Je weniger Zyklen und je stärker sie schwanken, desto breiter der Zeitraum
        val spread = when {
            lengths.size < 2 -> 4
            else -> { val m = lengths.average(); ceil(sqrt(lengths.sumOf { (it - m) * (it - m) } / (lengths.size - 1))).toInt().coerceIn(if (lengths.size < 4) 2 else 1, 7) }
        }
        val next = if (day == null || last == null) null else last.start.plusDays((length - spread).toLong())..last.start.plusDays((length + spread).toLong())
        // Die laufende Periode ist noch nicht fertig und zählt nicht für die Dauer
        val done = periods.filter { ChronoUnit.DAYS.between(it.end, today) > 3 }.takeLast(USED)
        return CycleReport(
            today, periods, lengths, day, next, length, done.takeIf { it.isNotEmpty() }?.map { it.days }?.average()?.roundToInt(), before(notes, periods.takeLast(USED)),
            // Eisprung etwa 12 Tage vor der Periode; davor zählen fünf Tage, danach einer
            if (!fertile || next == null) null else next.start.minusDays(AFTER_OVULATION + 5L)..next.endInclusive.minusDays(AFTER_OVULATION - 1L), pause, flow,
        )
    }

    /** Was in mindestens zwei Zyklen in den fünf Tagen vor der Periode eingetragen war. */
    private fun before(notes: Collection<DayNote>, periods: List<Period>): BeforePeriod? {
        val byDay = notes.associateBy { it.date }
        // Nur Perioden, vor denen überhaupt etwas eingetragen ist
        val sets = periods.mapNotNull { p ->
            val five = (1L..5L).mapNotNull { byDay[p.start.minusDays(it)] }.filter { it.symptoms.isNotEmpty() || it.energy != null || it.mood != null }
            if (five.isEmpty()) null else buildSet<String> {
                five.forEach { n -> addAll(n.symptoms.map { it.label }) }
                if (five.any { (it.energy ?: 5) <= 2 }) add("wenig Energie")
                if (five.any { (it.mood ?: 5) <= 2 }) add("schlechte Stimmung")
            }
        }
        if (sets.size < 2) return null
        val counts = sets.flatten().groupingBy { it }.eachCount().filter { it.value >= 2 && it.value * 2 >= sets.size }
        val max = counts.values.maxOrNull() ?: return null
        return BeforePeriod(counts.entries.sortedByDescending { it.value }.filter { it.value == max }.map { it.key }.take(2), max, sets.size)
    }
}
