package de.healthbuddy.app.analysis

import de.healthbuddy.app.goal.Sex
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Trinken: Tagesziel nach EFSA 2010 (angemessene Gesamtwasserzufuhr Männer 2,5 l, Frauen 2,0 l,
 * Kinder 9–13 J. 2,1/1,9 l). Etwa 20 % kommen aus dem Essen, also ~80 % als Getränke.
 * Pro Stunde Sport kommen ca. 0,5 l dazu (ACSM 2007: 0,4–0,8 l/h).
 */
object Hydration {
    const val GLASS_ML = 250

    fun goalMl(sex: Sex, age: Int, sportMin: Int): Int {
        val total = when {
            age in 4..13 -> if (sex == Sex.MALE) 2100 else 1900
            else -> if (sex == Sex.MALE) 2500 else 2000
        }
        val drinks = total * 0.8 + sportMin / 60.0 * 500
        return ((drinks / 50).roundToInt() * 50)
    }

    /** Gespeichertes Format: "2026-12-20=750;2026-12-19=1500" (nur die letzten 60 Tage). */
    fun parse(s: String): Map<LocalDate, Int> = s.split(';').mapNotNull { p ->
        val (d, v) = p.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
        runCatching { LocalDate.parse(d) to v.toInt() }.getOrNull()
    }.toMap()

    fun format(m: Map<LocalDate, Int>, today: LocalDate = LocalDate.now()): String =
        m.filter { it.value > 0 && !it.key.isBefore(today.minusDays(60)) }.entries.sortedByDescending { it.key }
            .joinToString(";") { "${it.key}=${it.value}" }

    /**
     * Gewicht gestern zu heute deutlich hoch: fast immer Wasser, kein Fett. 1 kg Fett entspricht
     * rund 7 000 kcal Überschuss; Salz, Kohlenhydrate (Glykogen bindet ~3 g Wasser je g) und
     * Muskelkater nach Training halten Wasser für 1–3 Tage.
     */
    fun waterWeightHint(weights: List<Pair<LocalDate, Double>>, today: LocalDate = LocalDate.now()): Pair<String, String>? {
        val byDay = weights.groupBy { it.first }.mapValues { (_, l) -> l.first().second }.toSortedMap()
        val now = byDay[today] ?: return null
        val prev = byDay.headMap(today).entries.lastOrNull()?.takeIf { ChronoUnit.DAYS.between(it.key, today) <= 4 } ?: return null
        val d = now - prev.value
        if (d < 0.6) return null
        val kg = String.format(Locale.GERMANY, "%.1f", d)
        return "+$kg kg? Das ist Wasser, kein Fett" to
            "Für 1 kg Fett müsstest du rund 7 000 kcal zu viel essen. Salz, Kohlenhydrate oder Training halten Wasser, das ist in 1 bis 3 Tagen wieder weg."
    }
}
