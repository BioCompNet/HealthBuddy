package de.healthbuddy.app.trainer

import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.plan.WeekPlan
import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.sport.SportGroup
import java.time.LocalDate

/** Verbindet die Trainer mit den aufgezeichneten Trainings. */
private val GAMES = SportCatalog.all.filter { it.group == SportGroup.BALL }.map { it.key }.toSet()

fun knownDays(trainings: List<Workout>, today: LocalDate): TrainerWeek.Known {
    // Dehnen und Spazieren sind kein Grund, an dem Tag nicht zu laufen
    val did = trainings.mapNotNull { w -> SportCatalog.all.firstOrNull { it.name == w.type }?.takeIf { it.group != SportGroup.MIND && it.key != "dehnen" && it.key != "gehen" }?.let { w.start.toLocalDate() to it.key } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    return TrainerWeek.Known(did, TrainerWeek.usual(did, GAMES, today), GAMES, TrainerWeek.like(did, today))
}

private fun swims(trainings: List<Workout>) = trainings.filter { it.type == "Schwimmen" && (it.distanceKm ?: 0.0) >= .1 && it.minutes >= 5 }.sortedBy { it.start }.takeLast(5)
/** Sekunden je 100 m mit Pausen aus den letzten Malen; null ohne Strecke. */
fun swimPace(trainings: List<Workout>): Double? = swims(trainings).takeIf { it.isNotEmpty() }?.map { it.minutes * 60 / (it.distanceKm!! * 10) }?.average()
fun swimMeters(trainings: List<Workout>): Double? = swims(trainings).takeIf { it.isNotEmpty() }?.map { it.distanceKm!! * 1000 }?.average()

fun planTrainerWeek(plan: WeekPlan, s: TrainerState, trainings: List<Workout>, today: LocalDate, again: Boolean = false): WeekPlan {
    val runs = s.runAhead(today, 8); val swims = s.swimAhead(today, 5); val pace = swimPace(trainings)
    // zur Uhrzeit, zu der man meistens trainiert
    val at = trainings.sortedBy { it.start }.takeLast(12).map { it.start.hour * 60 + it.start.minute }.sorted().let { if (it.isEmpty()) 18 * 60 else it[it.size / 2] / 15 * 15 }
    return TrainerWeek.fill(plan, s, today, knownDays(trainings, today), { i -> runs.getOrNull(i)?.let { RunPlan(it).minutes } ?: 30 }, { i -> swims.getOrNull(i)?.minutes(pace) ?: 40 }, at, again)
}
