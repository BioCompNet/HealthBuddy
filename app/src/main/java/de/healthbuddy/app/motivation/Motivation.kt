package de.healthbuddy.app.motivation

import de.healthbuddy.app.WeightPoint
import de.healthbuddy.app.body.BodyPart
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Motivations-Logik für den Startbildschirm. Bewusst freundlich gebaut:
 * Fortschritt statt Defizit, kleine nahe Ziele, Pausen ohne Strafe.
 */

enum class DayMark { DONE, JOKER, PAUSE, TODAY_OPEN, FUTURE }

data class Streak(
    /** Tage in Folge mit Einträgen (Joker-Tage halten die Serie, zählen aber nicht mit). */
    val days: Int,
    /** Joker, die diese Woche noch übrig sind. */
    val jokersLeft: Int,
    /** Montag bis Sonntag der aktuellen Woche. */
    val week: List<Pair<LocalDate, DayMark>>,
    val jokerUsedThisWeek: LocalDate?,
)

/** Ein Joker pro Kalenderwoche überbrückt einen Tag ohne Einträge. */
const val JOKERS_PER_WEEK = 1

fun computeStreak(logged: Set<LocalDate>, today: LocalDate = LocalDate.now()): Streak {
    val jokerDays = mutableSetOf<LocalDate>()
    val usedPerWeek = mutableMapOf<LocalDate, Int>()
    fun weekOf(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    var days = if (today in logged) 1 else 0
    var d = today.minusDays(1)
    var guard = 0
    while (guard++ < 400) {
        if (d in logged) {
            days++
        } else {
            val w = weekOf(d)
            val used = usedPerWeek[w] ?: 0
            // Joker nur, wenn davor wieder ein Eintrag kommt, sonst endet die Serie hier
            if (used < JOKERS_PER_WEEK && d.minusDays(1) in logged) {
                usedPerWeek[w] = used + 1
                jokerDays += d
            } else {
                break
            }
        }
        d = d.minusDays(1)
    }
    val monday = weekOf(today)
    val week = (0L..6L).map { i ->
        val day = monday.plusDays(i)
        day to when {
            day in logged -> DayMark.DONE
            day == today -> DayMark.TODAY_OPEN
            day.isAfter(today) -> DayMark.FUTURE
            day in jokerDays -> DayMark.JOKER
            else -> DayMark.PAUSE
        }
    }
    val usedThisWeek = usedPerWeek[monday] ?: 0
    return Streak(days, (JOKERS_PER_WEEK - usedThisWeek).coerceAtLeast(0), week, jokerDays.firstOrNull { weekOf(it) == monday })
}

data class Milestone(
    val startKg: Double,
    val currentKg: Double,
    val lostKg: Double,
    /** Nächster Meilenstein in kg Abnahme (5, 10, 15 …). */
    val nextKg: Int,
    /** Zuletzt erreichter Meilenstein (0 = noch keiner). */
    val reachedKg: Int,
    val progress: Float,
    val remainingKg: Double,
    /** Geschätzte Tage bis zum nächsten Meilenstein beim aktuellen Tempo, null = unbekannt. */
    val etaDays: Int?,
)

const val MILESTONE_STEP_KG = 5

fun computeMilestone(startKg: Double, weights: List<WeightPoint>, trendPerWeek: Double?): Milestone? {
    val current = weights.lastOrNull()?.kg ?: return null
    if (startKg <= 0) return null
    val lost = (startKg - current).coerceAtLeast(0.0)
    val reached = (floor(lost / MILESTONE_STEP_KG) * MILESTONE_STEP_KG).toInt()
    val next = reached + MILESTONE_STEP_KG
    val remaining = next - lost
    val perDay = trendPerWeek?.let { -it / 7.0 }
    val eta = if (perDay != null && perDay > 0.01) kotlin.math.ceil(remaining / perDay).toInt() else null
    return Milestone(
        startKg = startKg, currentKg = current, lostKg = lost, nextKg = next, reachedKg = reached,
        progress = ((lost - reached) / MILESTONE_STEP_KG).toFloat().coerceIn(0f, 1f),
        remainingKg = remaining, etaDays = eta,
    )
}

/**
 * Geschätzte Umfänge beim Zielgewicht: bei gleicher Größe wächst der Umfang
 * ungefähr mit der Wurzel der Masse. Der Oberarm ändert sich weniger.
 */
fun goalGirths(current: Map<BodyPart, Double>, currentKg: Double?, targetKg: Double): Map<BodyPart, Double>? {
    if (currentKg == null || currentKg <= 0 || targetKg <= 0 || current.isEmpty()) return null
    val f = sqrt(targetKg / currentKg)
    return current.mapValues { (p, v) ->
        when (p) {
            BodyPart.WAIST -> v * (1 - (1 - f) * 1.6)  // der Bauch schrumpft am meisten
            BodyPart.UPPER_ARM, BodyPart.CALF -> v * (1 - (1 - f) * 0.6)
            else -> v * f
        }
    }
}

/** Kleine, konkrete Vorschläge (Wenn-dann-Pläne), einer pro Tag. */
val SMALL_STEPS = listOf(
    "15 Minuten Spaziergang nach dem Abendessen 🚶",
    "Vor jeder Mahlzeit ein großes Glas Wasser trinken 💧",
    "Heute eine Portion Gemüse mehr auf den Teller 🥦",
    "Treppe statt Aufzug, wann immer es geht 🪜",
    "Nach 20 Uhr nur noch Tee oder Wasser 🍵",
    "Mittags langsam essen, Gabel zwischendurch ablegen 🍽️",
    "10 Kniebeugen, während der Kaffee durchläuft ☕",
    "Süßes heute bewusst genießen, statt nebenbei zu naschen 🍫",
    "Abends 10 Minuten dehnen 🧘",
    "Zum nächsten Termin oder Einkauf zu Fuß gehen 👟",
    "Heute alles eintragen, auch die kleinen Snacks ✍️",
    "Eine Mahlzeit heute mit viel Eiweiß (Quark, Ei, Hähnchen) 💪",
    "Früher ins Bett, 30 Minuten mehr Schlaf 😴",
    "Obst statt Keks als Nachmittags-Snack 🍎",
)

fun stepFor(date: LocalDate, shift: Int): String {
    val n = SMALL_STEPS.size
    val i = ((date.toEpochDay() + shift) % n + n) % n
    return SMALL_STEPS[i.toInt()]
}

fun greeting(hour: Int): String = when (hour) {
    in 5..10 -> "Guten Morgen"
    in 11..17 -> "Hallo"
    else -> "Guten Abend"
}
