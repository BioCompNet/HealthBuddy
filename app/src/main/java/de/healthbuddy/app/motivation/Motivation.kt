package de.healthbuddy.app.motivation

import de.healthbuddy.app.WeightPoint
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.goal.GoalDirection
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
    /** Geschaffte kg in Zielrichtung (ab- oder zugenommen). */
    val doneKg: Double,
    /** Nächster Meilenstein in kg (2, 4, 6 … beim Abnehmen, 1, 2, 3 … beim Zunehmen). */
    val nextKg: Int,
    /** Zuletzt erreichter Meilenstein (0 = noch keiner). */
    val reachedKg: Int,
    val progress: Float,
    val remainingKg: Double,
    /** Geschätzte Tage bis zum nächsten Meilenstein beim aktuellen Tempo, null = unbekannt. */
    val etaDays: Int?,
    val direction: GoalDirection = GoalDirection.LOSE,
    /** Zielgewicht erreicht: keine weiteren Etappen, ab jetzt halten. */
    val goalReached: Boolean = false,
    /** Genauer nächster Meilenstein, wenn er am Zielgewicht endet (z. B. 4,3 kg). */
    val nextExactKg: Double? = null,
) {
    /** Nächster Meilenstein zum Anzeigen ("10" oder "4,3"). */
    val nextText: String
        get() = nextExactKg?.takeIf { kotlin.math.abs(it - kotlin.math.round(it)) > 0.05 }
            ?.let { String.format(java.util.Locale.GERMANY, "%.1f", it) } ?: nextKg.toString()

    /** "−" beim Abnehmen, "+" beim Zunehmen. */
    val sign: String get() = if (direction == GoalDirection.GAIN) "+" else "−"
}

/** Wert für "Ziel erreicht wurde schon gefeiert" (größer als jede kg-Etappe). */
const val GOAL_CELEBRATED = 1000

/**
 * Schon geschaffte Etappe (in kg) für Start und aktuelles Gewicht. Wird als "gefeiert" gesetzt,
 * wenn sich Start oder Ziel ändern, damit alte Meilensteine nicht noch einmal aufpoppen.
 */
fun reachedMilestone(startKg: Double, currentKg: Double?, direction: GoalDirection): Int {
    if (currentKg == null || startKg <= 0 || direction == GoalDirection.HOLD) return 0
    val sign = if (direction == GoalDirection.GAIN) 1.0 else -1.0
    val done = ((currentKg - startKg) * sign).coerceAtLeast(0.0)
    val step = milestoneStep(direction)
    return (floor(done / step) * step).toInt()
}

/** Kleine, nahe Etappen statt großer Sprünge. */
fun milestoneStep(direction: GoalDirection) = if (direction == GoalDirection.GAIN) 1 else 2

fun computeMilestone(
    startKg: Double,
    weights: List<WeightPoint>,
    trendPerWeek: Double?,
    direction: GoalDirection = GoalDirection.LOSE,
    targetKg: Double = 0.0,
): Milestone? {
    val current = weights.lastOrNull()?.kg ?: return null
    if (startKg <= 0 || direction == GoalDirection.HOLD) return null
    val stepKg = milestoneStep(direction)
    val sign = if (direction == GoalDirection.GAIN) 1.0 else -1.0
    val done = ((current - startKg) * sign).coerceAtLeast(0.0)
    // Etappen enden am Zielgewicht, danach wird nicht weiter angefeuert
    val total = if (targetKg > 0) ((targetKg - startKg) * sign).takeIf { it > 0 } else null
    if (total != null && done >= total - 0.05) {
        val r = floor(total).toInt()
        return Milestone(startKg, current, done, r, r, 1f, 0.0, null, direction, goalReached = true)
    }
    val reached = (floor(done / stepKg) * stepKg).toInt()
    // Etappe endet höchstens am Ziel (z. B. 4,3 kg statt 6)
    val nextExact = total?.let { minOf((reached + stepKg).toDouble(), it) } ?: (reached + stepKg).toDouble()
    val next = kotlin.math.ceil(nextExact - 1e-9).toInt()
    val remaining = nextExact - done
    val perDay = trendPerWeek?.let { it * sign / 7.0 }
    val eta = if (perDay != null && perDay > 0.005) kotlin.math.ceil(remaining / perDay).toInt() else null
    return Milestone(
        startKg = startKg, currentKg = current, doneKg = done, nextKg = next, reachedKg = reached,
        progress = ((done - reached) / (nextExact - reached).coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f),
        remainingKg = remaining, etaDays = eta, direction = direction,
        nextExactKg = nextExact.takeIf { total != null && it < reached + stepKg },
    )
}

/** Wieder da nach mindestens 3 Tagen ohne Eintrag (und heute noch nichts). */
fun isWelcomeBack(logged: Set<LocalDate>, today: LocalDate = LocalDate.now()): Boolean {
    if (today in logged || logged.isEmpty()) return false
    val last = logged.filter { it.isBefore(today) }.maxOrNull() ?: return false
    return java.time.temporal.ChronoUnit.DAYS.between(last, today) >= 3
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

/** Kleine, konkrete Vorschläge (Wenn-dann-Pläne), einer pro Tag. Für alle Ziele: */
val COMMON_STEPS = listOf(
    "15 Minuten Spaziergang nach dem Abendessen 🚶",
    "Treppe statt Aufzug, wann immer es geht 🪜",
    "10 Kniebeugen, während der Kaffee durchläuft ☕",
    "Abends 10 Minuten dehnen 🧘",
    "Zum nächsten Termin oder Einkauf zu Fuß gehen 👟",
    "Heute alles eintragen, auch die kleinen Snacks ✍️",
    "Eine Mahlzeit heute mit viel Eiweiß (Quark, Ei, Hähnchen) 💪",
    "Früher ins Bett, 30 Minuten mehr Schlaf 😴",
)

/** Nur beim Abnehmen oder Halten: sättigen, bewusst essen. */
val LOSE_STEPS = listOf(
    "Vor jeder Mahlzeit ein großes Glas Wasser trinken 💧",
    "Heute eine Portion Gemüse mehr auf den Teller 🥦",
    "Nach 20 Uhr nur noch Tee oder Wasser 🍵",
    "Mittags langsam essen, Gabel zwischendurch ablegen 🍽️",
    "Süßes heute bewusst genießen, statt nebenbei zu naschen 🍫",
    "Obst statt Keks als Nachmittags-Snack 🍎",
)

/** Nur beim Zunehmen: mehr Energie ohne Völlegefühl. */
val GAIN_STEPS = listOf(
    "Eine Handvoll Nüsse als Snack einplanen 🥜",
    "Heute einen Shake mit Milch, Banane und Haferflocken 🥤",
    "Erst essen, dann trinken, damit mehr reinpasst 🍽️",
    "Eine feste Zwischenmahlzeit am Nachmittag einplanen ⏰",
    "Einen Löffel Olivenöl oder Nussmus extra ins Essen 🫒",
    "Nach dem Krafttraining innerhalb von 2 Stunden essen 🏋️",
)

/** Alle Vorschläge für ein Ziel (für Tests und Beispiele). */
fun stepsFor(direction: GoalDirection): List<String> =
    COMMON_STEPS + if (direction == GoalDirection.GAIN) GAIN_STEPS else LOSE_STEPS

/** Für Beispielbilder und ältere Aufrufe. */
val SMALL_STEPS: List<String> get() = stepsFor(GoalDirection.LOSE)

fun stepFor(date: LocalDate, shift: Int, direction: GoalDirection = GoalDirection.LOSE): String {
    val list = stepsFor(direction)
    val n = list.size
    val i = ((date.toEpochDay() + shift) % n + n) % n
    return list[i.toInt()]
}

fun greeting(hour: Int): String = when (hour) {
    in 5..10 -> "Guten Morgen"
    in 11..17 -> "Hallo"
    else -> "Guten Abend"
}
