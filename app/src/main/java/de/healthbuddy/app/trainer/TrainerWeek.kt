package de.healthbuddy.app.trainer

import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.WeekPlan
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Verteilt Läufe und Schwimmen auf die Woche. Der Plan steht im gemeinsamen [WeekPlan]; Einträge der Trainer tragen [MARK].
 * Regeln: ein Training am Tag, nie zwei Läufe an Tagen nacheinander, nach Volleyball und anderen Spielen ein freier Tag.
 */
object TrainerWeek {
    const val MARK = "t"
    const val RUN = "laufen"
    const val SWIM = "schwimmen"
    private val COUNTS_AS_RUN = setOf(RUN, "laufband")

    /** [did]: Trainings der letzten Tage je Tag (Schlüssel aus dem SportCatalog); [usual]: Spiele, die fast immer am selben Wochentag sind. */
    class Known(val did: Map<LocalDate, Set<String>> = emptyMap(), val usual: Map<DayOfWeek, String> = emptyMap(), val games: Set<String> = emptySet(), val like: Map<DayOfWeek, String> = emptyMap()) {
        fun game(plan: WeekPlan, d: LocalDate) = did[d].orEmpty().any { it in games } || plan.sport(d)?.sport in games || (d.dayOfWeek in usual && plan.sport(d) == null)
        fun ran(d: LocalDate) = did[d].orEmpty().any { it in COUNTS_AS_RUN }
    }

    fun monday(d: LocalDate): LocalDate = d.minusDays(d.dayOfWeek.value - 1L)

    /** Füllt diese und die nächste Woche auf. [again]: alles Offene der Trainer neu verteilen. */
    fun fill(plan: WeekPlan, s: TrainerState, today: LocalDate, k: Known, runMinutes: (Int) -> Int, swimMinutes: (Int) -> Int, at: Int = 18 * 60, again: Boolean = false): WeekPlan {
        // Verpasstes verschwindet still, Ziele ohne Trainer auch
        var p = plan.copy(items = plan.items.filterNot { it.source == MARK && !it.done && (it.date < today || again || (it.sport == RUN && (s.run == null || s.hurt)) || (it.sport == SWIM && s.swim == null)) })
        val ranOn = s.runs.map { it.date }.toSet(); val swamOn = s.swims.map { it.date }.toSet()
        fun has(d: LocalDate, sport: String) = p.sport(d)?.let { it.sport == sport } == true || (if (sport == RUN) d in ranOn || k.ran(d) else d in swamOn || SWIM in k.did[d].orEmpty())
        fun busy(d: LocalDate) = d in s.off || p.sport(d) != null || !k.did[d].isNullOrEmpty() || d in ranOn || d in swamOn || k.game(p, d)
        for (w in 0L..1L) {
            val mon = monday(today).plusWeeks(w); val days = (0L..6L).map { mon.plusDays(it) }; val free = days.filter { it >= today }
            fun put(sport: String, perWeek: Int) {
                val done = days.count { has(it, sport) }
                repeat((minOf(perWeek, ceil(perWeek * free.size / 7.0).toInt() + done) - done).coerceAtLeast(0)) {
                    val best = free.filter { d -> !busy(d) && !k.game(p, d.minusDays(1)) && (sport != RUN || (!has(d.minusDays(1), RUN) && !has(d.plusDays(1), RUN))) }.minByOrNull { d ->
                        var c = 0.0
                        // Läufe mit zwei Tagen Abstand, Schwimmen gern dazwischen, am Tag vor dem Spiel lieber frei
                        (1L..3L).forEach { n -> if (has(d.minusDays(n), sport) || has(d.plusDays(n), sport)) c += 4.0 - n }
                        if (sport == SWIM && listOf(d.minusDays(1), d.plusDays(1)).any { busy(it) }) c += .8
                        if (k.game(p, d.plusDays(1))) c += 1.5
                        if (k.like[d.dayOfWeek] == sport) c -= 2.5
                        c + abs(d.dayOfWeek.value - (if (sport == RUN) 2 else 4)) * .15
                    } ?: return
                    p = p.put(PlanItem(0, best, PlanKind.SPORT, meal = 0, source = MARK, sport = sport, minutes = 30, at = at))
                }
            }
            if (s.run != null && !s.hurt) put(RUN, s.runWeek)
            if (s.swim != null) put(SWIM, s.swimWeek)
        }
        // Dauer passend zur Stufe, die dann dran ist
        listOf(RUN to runMinutes, SWIM to swimMinutes).forEach { (sport, min) ->
            open(p, sport, today).forEachIndexed { i, x -> val m = min(i); if (x.minutes != m) p = p.copy(items = p.items.map { if (it.id == x.id) it.copy(minutes = m) else it }) }
        }
        return p
    }

    /** Offene Einheiten ab heute, die nächste zuerst. */
    fun open(plan: WeekPlan, sport: String, today: LocalDate) = plan.items.filter { it.kind == PlanKind.SPORT && it.sport == sport && !it.done && it.date >= today }.sortedBy { it.date }

    /** Spiele, die in den letzten acht Wochen mindestens viermal am selben Wochentag waren. */
    fun usual(did: Map<LocalDate, Set<String>>, games: Set<String>, today: LocalDate): Map<DayOfWeek, String> = did.filterKeys { it > today.minusWeeks(8) && it <= today }
        .flatMap { (d, l) -> l.filter { it in games }.map { d.dayOfWeek to it } }.groupingBy { it }.eachCount().filter { it.value >= 4 }.keys.associate { it }

    /** Wochentage, an denen man sonst läuft oder schwimmt. */
    fun like(did: Map<LocalDate, Set<String>>, today: LocalDate): Map<DayOfWeek, String> = did.filterKeys { it > today.minusWeeks(8) && it <= today }
        .flatMap { (d, l) -> l.mapNotNull { x -> if (x == SWIM) SWIM else if (x in COUNTS_AS_RUN) RUN else null }.map { d.dayOfWeek to it } }.groupingBy { it }.eachCount().filter { it.value >= 3 }.keys.associate { it }
}
