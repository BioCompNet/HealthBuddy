package de.healthbuddy.app.mind

import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

val MOODS = listOf("schlecht", "mäßig", "geht so", "gut", "super")
fun moodWord(m: Int?): String? = m?.let { MOODS.getOrNull(it - 1) }
fun stressWord(s: Int?): String? = s?.let { if (it <= 2) "niedrig" else if (it == 3) "mittel" else "hoch" }

/** Messwerte je Tag, mit denen die Stimmung verglichen wird. */
data class MindData(val sleepMin: Map<LocalDate, Int> = emptyMap(), val sportMin: Map<LocalDate, Int> = emptyMap(), val snackKcal: Map<LocalDate, Double> = emptyMap(), /** Tage mit irgendeinem Essen: nur dort sagt „keine Snacks“ etwas aus. */ val foodDays: Set<LocalDate> = emptySet())

enum class EffectKind { SLEEP, SPORT, SNACKS }

/** Vergleich zweier Gruppen von Tagen. */
data class Effect(val kind: EffectKind, val high: Double, val low: Double, val highDays: Int, val lowDays: Int) {
    val diff get() = high - low
    /** Unterschied groß genug, um etwas dazu zu sagen. */
    val clear: Boolean get() = if (kind == EffectKind.SNACKS) abs(diff) >= 80 else abs(diff) >= .4
}

data class MoodReport(
    /** Tage mit eingetragener Stimmung. */
    val days: Int,
    val effects: List<Effect>,
    /** Stärkster klarer Zusammenhang mit Schlaf oder Sport. */
    val best: Effect?,
) {
    val ready get() = days >= MoodAnalysis.MIN_DAYS
    val missing get() = (MoodAnalysis.MIN_DAYS - days).coerceAtLeast(0)
}

/** Sucht Muster in den eigenen Einträgen. Ein Muster ist kein Beweis, und eine Diagnose ist es nie. */
object MoodAnalysis {
    const val MIN_DAYS = 14
    /** So viele Tage braucht jede Gruppe mindestens. */
    private const val GROUP = 4

    fun report(notes: Collection<DayNote>, data: MindData): MoodReport {
        val mood = notes.filter { it.mood != null }
        if (mood.size < MIN_DAYS) return MoodReport(mood.size, emptyList(), null)
        fun compare(kind: EffectKind, a: List<Double>, b: List<Double>) = if (a.size < GROUP || b.size < GROUP) null else Effect(kind, a.average(), b.average(), a.size, b.size)
        fun moods(l: List<DayNote>) = l.map { it.mood!!.toDouble() }
        val slept = mood.filter { it.date in data.sleepMin }
        // Ohne einen einzigen Sporttag sagt „ohne Sport“ nichts aus; das fängt GROUP ab
        val stress = notes.filter { it.stress != null && it.date in data.foodDays }
        fun snacks(l: List<DayNote>) = l.map { data.snackKcal[it.date] ?: 0.0 }
        val effects = listOfNotNull(
            compare(EffectKind.SLEEP, moods(slept.filter { data.sleepMin.getValue(it.date) >= 420 }), moods(slept.filter { data.sleepMin.getValue(it.date) < 360 }))
                // Wer selten unter 6 Stunden schläft, bekommt den Vergleich an der 7-Stunden-Grenze
                ?: compare(EffectKind.SLEEP, moods(slept.filter { data.sleepMin.getValue(it.date) >= 420 }), moods(slept.filter { data.sleepMin.getValue(it.date) < 420 })),
            compare(EffectKind.SPORT, moods(mood.filter { (data.sportMin[it.date] ?: 0) >= 15 }), moods(mood.filter { (data.sportMin[it.date] ?: 0) < 15 })),
            compare(EffectKind.SNACKS, snacks(stress.filter { it.stress!! >= 4 }), snacks(stress.filter { it.stress!! <= 2 })),
        )
        return MoodReport(mood.size, effects, effects.filter { it.kind != EffectKind.SNACKS && it.clear && it.diff > 0 }.maxByOrNull { it.diff })
    }

    /** Untere Gruppe beim Schlaf: „unter 6 Std.“ oder, wenn das zu selten vorkommt, „unter 7 Std.“ */
    fun sleepLimit(notes: Collection<DayNote>, data: MindData): Int = if (notes.count { it.mood != null && (data.sleepMin[it.date] ?: 999) < 360 } >= GROUP) 6 else 7

    /** Kernsatz für die Kachel. */
    fun headline(r: MoodReport): String = when {
        !r.ready -> if (r.missing == 1) "Noch 1 Tag bis zur ersten Auswertung" else "Noch ${r.missing} Tage bis zur ersten Auswertung"
        r.best?.kind == EffectKind.SLEEP -> "Nach 7 Stunden Schlaf bist du meist besser drauf"
        r.best?.kind == EffectKind.SPORT -> "An Tagen mit Sport bist du meist besser drauf"
        r.effects.isEmpty() -> "Noch zu wenige Tage zum Vergleichen"
        else -> "Noch kein klares Muster"
    }

    /** Was man daraus machen kann. [bed] ist die geplante Schlafenszeit, „22:10“. */
    fun advice(r: MoodReport, bed: String): String = when {
        !r.ready -> "Trag jeden Tag kurz ein, wie es dir geht. Nach ${MIN_DAYS} Tagen vergleiche ich deine Stimmung mit Schlaf, Sport und Snacks."
        r.best?.kind == EffectKind.SLEEP -> "Schlaf macht bei dir den größten Unterschied. Heute um $bed ins Bett wäre ein guter Anfang."
        r.best?.kind == EffectKind.SPORT -> "Bewegung macht bei dir den größten Unterschied. Schon ein kurzer Spaziergang zählt."
        r.effects.any { it.kind == EffectKind.SNACKS && it.clear && it.diff > 0 } -> "An stressigen Tagen isst du mehr nebenbei. Drei Minuten durchatmen vor dem Griff zum Snack ist einen Versuch wert."
        else -> "Bei dir hängt gerade nichts klar zusammen. Das ist in Ordnung. Mit mehr Tagen wird das Bild genauer."
    }

    /**
     * Die Stimmung ist seit zwei Wochen meist unten (Schnitt höchstens 2,2 bei mindestens 7 Einträgen).
     * Dann bietet die App Übungen und Hilfe an, ohne etwas zu diagnostizieren.
     */
    fun lowForLong(notes: Collection<DayNote>, today: LocalDate): Boolean {
        val m = notes.filter { it.mood != null && !it.date.isAfter(today) && it.date.isAfter(today.minusDays(14)) }.map { it.mood!! }
        return m.size >= 7 && m.average() <= 2.2
    }

    /** Snacks je Tag und Tage mit Essen aus dem Tagebuch: Mahlzeit, Tag, kcal. */
    fun snacks(foods: List<Triple<Int, LocalDate, Double>>, snackMeal: Int): Pair<Map<LocalDate, Double>, Set<LocalDate>> =
        foods.filter { it.first == snackMeal }.groupBy { it.second }.mapValues { (_, l) -> l.sumOf { it.third } } to foods.map { it.second }.toSet()
}

/** Kurze Sätze für den Coach. Notizen und „Gedanken loswerden“ sind nie dabei. */
object MindFacts {
    private fun f(v: Double) = String.format(Locale.GERMANY, "%.1f", v)

    /** [cloud]: die KI läuft im Internet. Dann nur Erlaubtes, beim Zyklus nur der Tag. */
    fun lines(log: MindLog, cycle: CycleReport?, s: MindSettings, today: LocalDate, cloud: Boolean): List<String> = buildList {
        if (if (cloud) s.coachCloudMood else s.coachLocal) {
            val week = log.days.values.filter { it.date.isAfter(today.minusDays(7)) && !it.date.isAfter(today) }
            val mood = week.mapNotNull { it.mood }
            if (mood.isNotEmpty()) add("Stimmung letzte 7 Tage (1 bis 5) im Schnitt ${f(mood.average())}" + (log.on(today).mood?.let { ", heute $it" } ?: "") + ".")
            week.mapNotNull { it.energy }.takeIf { it.isNotEmpty() }?.let { add("Energie im Schnitt ${f(it.average())} von 5.") }
            week.mapNotNull { it.stress }.takeIf { it.isNotEmpty() }?.let { add("Stress im Schnitt ${f(it.average())} von 5.") }
            if (!cloud) log.on(today).feelings.takeIf { it.isNotEmpty() }?.let { l -> add("Heute: ${l.joinToString(", ") { it.label }}.") }
        }
        if (cycle?.day != null && (if (cloud) s.coachCloudCycle else s.coachLocal)) {
            add("Zyklustag ${cycle.day}.")
            if (!cloud) {
                if (cycle.bleeding) add("Hat gerade die Periode.") else if (cycle.secondHalf) add("Zweite Zyklushälfte: mehr Hunger und etwas mehr Gewicht durch Wasser sind jetzt normal.")
                log.on(today).symptoms.takeIf { it.isNotEmpty() }?.let { l -> add("Beschwerden heute: ${l.joinToString(", ") { it.label }}.") }
            }
        }
    }
}
