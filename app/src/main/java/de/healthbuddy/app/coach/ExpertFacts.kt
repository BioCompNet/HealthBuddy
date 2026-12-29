package de.healthbuddy.app.coach

import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.analysis.SleepNight
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Zusätzliche Daten für die Fachgebiete, als fertige kurze Sätze je Gebiet. */
data class ExpertFacts(
    val sleep: List<String> = emptyList(),
    val meals: List<String> = emptyList(),
    val protein: List<String> = emptyList(),
    val health: List<String> = emptyList(),
    val fitness: List<String> = emptyList(),
    /** Verlässlicher Moment am Tag, an den man eine Gewohnheit hängen kann. */
    val anchors: List<String> = emptyList(),
    /** Stimmung und Zyklus, schon auf das Erlaubte gekürzt (mind/MindFacts). */
    val mind: List<String> = emptyList(),
)

object Habits {
    private val CAFFEINE = Regex("kaffee(?!kuchen|sahne|weißer)|espresso|cappuccino|\\blatte|\\bcola\\b|energy|\\bmate\\b|schwarztee|schwarzer tee|grüner tee|grüntee|flat white")
    private val DECAF = Regex("koffeinfrei|entkoffein|decaf|malzkaffee|getreidekaffee")
    private val ALCOHOL = Regex("\\b(rot|weiß|weiss|glüh)?wein\\b|\\b\\w*bier\\b|\\bweizen\\b|\\bpils\\b|sekt\\b|prosecco|aperol|whisky|wodka|\\bgin\\b|\\brum\\b|cocktail|likör|schnaps")

    fun hasCaffeine(name: String) = name.lowercase().let { CAFFEINE.containsMatchIn(it) && !DECAF.containsMatchIn(it) }
    fun hasAlcohol(name: String) = name.lowercase().let { ALCOHOL.containsMatchIn(it) && "alkoholfrei" !in it && "0,0" !in it }

    private fun clock(min: Int) = "%d:%02d Uhr".format(Math.floorMod(min, 1440) / 60, Math.floorMod(min, 1440) % 60)
    private fun median(xs: List<Int>) = xs.sorted()[xs.size / 2]
    private fun dayName(d: LocalDate, today: LocalDate) = when (d) {
        today -> "heute"
        today.minusDays(1) -> "gestern"
        else -> "vor ${ChronoUnit.DAYS.between(d, today)} Tagen"
    }

    /** Kaffee und Co. nach dem Mittagessen (ab 14 Uhr) in den letzten 7 Tagen, neueste zuerst. */
    fun lateCaffeine(foods: List<FoodEntry>, today: LocalDate, zone: ZoneId): List<String> = foods
        .map { it to it.time.atZone(zone) }
        .filter { (f, t) -> hasCaffeine(f.name) && t.toLocalTime() >= LocalTime.of(14, 0) && t.toLocalDate() > today.minusDays(7) && t.toLocalDate() <= today }
        .sortedByDescending { it.second }
        .map { (f, t) -> "${dayName(t.toLocalDate(), today)} ${clock(t.hour * 60 + t.minute)} (${f.name.take(30)})" }

    /** Übliche Uhrzeit einer Mahlzeit, wenn sie an mindestens 4 Tagen eingetragen und einigermaßen regelmäßig ist. */
    fun usualTime(foods: List<FoodEntry>, mealType: Int, today: LocalDate, zone: ZoneId): Pair<Int, Int>? {
        val mins = foods.filter { it.mealType == mealType }.map { it.time.atZone(zone) }.filter { it.toLocalDate() < today }
            .groupBy { it.toLocalDate() }.map { (_, l) -> l.minOf { it.hour * 60 + it.minute } }
        if (mins.size < 4) return null
        val m = median(mins)
        val spread = median(mins.map { abs(it - m) })
        return if (spread <= 60) m to spread else null
    }

    fun from(
        foods: List<FoodEntry>,
        nights: List<SleepNight>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        proteinLeft: Double = 0.0,
        /** Passende Lebensmittel mit geprüften Werten: Name, kcal, Eiweiß. */
        ideas: List<Triple<String, Double, Double>> = emptyList(),
        bloodPressure: Triple<LocalDate, Int, Int>? = null,
        restingHr: Pair<Int, Int>? = null,
        waterMl: Int = 0, waterGoalMl: Int = 0,
        lostKg: Double? = null,
        enduranceMin: Int = 0, enduranceGoal: Int = 150,
        illness: List<String> = emptyList(),
        noNumbers: Boolean = false,
    ): ExpertFacts {
        val f1 = { v: Double -> String.format(Locale.GERMANY, "%.1f", v) }
        val recent = nights.sortedBy { it.date }.takeLast(14)

        val coffee = lateCaffeine(foods, today, zone)
        val coffeeLines = if (coffee.isEmpty()) emptyList() else listOf("Koffein nach 14 Uhr in den letzten 7 Tagen: ${coffee.size}-mal, zuletzt ${coffee.first()}.")
        val alcoholDays = foods.filter { hasAlcohol(it.name) }.map { it.time.atZone(zone).toLocalDate() }.filter { it > today.minusDays(7) }.distinct().size
        val alcoholLines = if (alcoholDays == 0) emptyList() else listOf("Alkohol eingetragen an $alcoholDays der letzten 7 Tage.")

        // Letztes größeres Essen des Tages
        val lastMeals = foods.filter { it.kcal >= 150 }.map { it.time.atZone(zone) }.filter { it.toLocalDate() < today }
            .groupBy { it.toLocalDate() }.map { (_, l) -> l.maxOf { it.hour * 60 + it.minute } }
        val lastMealLine = if (lastMeals.size >= 4) listOf("Letztes größeres Essen meist gegen ${clock(median(lastMeals))}.") else emptyList()

        val sleep = buildList {
            if (recent.size >= 3) {
                add("Schlafdauer im Schnitt ${f1(recent.map { it.asleepMin }.average() / 60)} h (${recent.size} Nächte).")
                val starts = recent.map { ChronoUnit.MINUTES.between(it.date.minusDays(1).atStartOfDay(), it.start).toInt() }
                val ends = recent.map { it.end.hour * 60 + it.end.minute }
                add("Im Bett meist ab ${clock(median(starts))}, auf gegen ${clock(median(ends))}.")
                val mids = recent.map { it.midpointMin.toDouble() }
                val mean = mids.average()
                val sd = sqrt(mids.sumOf { (it - mean) * (it - mean) } / (mids.size - 1)).roundToInt()
                add("Schlafzeiten schwanken um ±$sd min" + if (sd > 45) " (unregelmäßig)." else " (regelmäßig).")
                val staged = recent.filter { it.hasStages }
                if (staged.size >= 3) add("Einschlafen dauert im Schnitt ${staged.map { it.latencyMin }.average().roundToInt()} min, nachts wach ${staged.map { it.wasoMin }.average().roundToInt()} min.")
            } else add("Zu wenige Schlafdaten in Health Connect.")
            addAll(coffeeLines); addAll(alcoholLines); addAll(lastMealLine)
        }

        val names = listOf(1 to "Frühstück", 2 to "Mittagessen", 3 to "Abendessen")
        val protein = buildList {
            if (proteinLeft >= 1) add("Heute fehlen noch ${proteinLeft.roundToInt()} g Protein.")
            val past = foods.filter { val d = it.time.atZone(zone).toLocalDate(); d < today && d >= today.minusDays(14) }
            val per = names.mapNotNull { (type, name) ->
                val days = past.filter { it.mealType == type }.groupBy { it.time.atZone(zone).toLocalDate() }
                if (days.size < 3) null else "$name ${days.values.map { l -> l.sumOf { it.proteinG } }.average().roundToInt()} g"
            }
            if (per.isNotEmpty()) add("Protein je Mahlzeit im Schnitt: ${per.joinToString(", ")}.")
            if (ideas.isNotEmpty()) {
                add("Passt heute noch (geprüfte Werte, nur diese Mengenangaben verwenden): " + ideas.joinToString("; ") { (n, k, p) ->
                    if (noNumbers) "$n = ${p.roundToInt()} g Protein" else "$n = ${k.roundToInt()} kcal, ${p.roundToInt()} g Protein"
                } + ".")
            }
        }

        val anchors = names.mapNotNull { (type, name) ->
            usualTime(foods, type, today, zone)?.let { (m, s) -> Triple(name, m, s) }
        }.minByOrNull { it.third }?.let { (n, m, _) -> listOf("Verlässlichster Moment am Tag: $n meist gegen ${clock(m)}.") } ?: emptyList()

        val pulse = restingHr?.let { (now, avg) -> listOf("Ruhepuls zuletzt $now, Schnitt der letzten Wochen $avg pro Minute.") } ?: emptyList()
        val health = buildList {
            add(bloodPressure?.let { (d, sys, dia) -> "Letzter Blutdruck: $sys zu $dia (${dayName(d, today)})." } ?: "Keine Blutdruckwerte vorhanden.")
            addAll(pulse)
            if (waterGoalMl > 0) add("Heute getrunken: ${f1(waterMl / 1000.0)} von ${f1(waterGoalMl / 1000.0)} l.")
            if (!noNumbers && lostKg != null && lostKg >= 0.5) add("Seit dem Start ${f1(lostKg)} kg abgenommen.")
            addAll(alcoholLines)
            if (illness.isNotEmpty()) add("Heute auffällig: ${illness.joinToString("; ")}.")
        }
        return ExpertFacts(
            sleep = sleep, meals = lastMealLine, protein = protein, health = health,
            fitness = listOf("Ausdauer diese Woche: $enduranceMin von $enduranceGoal min.") + pulse, anchors = anchors,
        )
    }
}
