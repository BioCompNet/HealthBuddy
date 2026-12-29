package de.healthbuddy.app.sport

import de.healthbuddy.app.WorkoutEntry
import java.time.Instant

/** Hat ein Gerät das Training schon aufgezeichnet? Eigene Einträge zählen dabei nicht. */
internal object SameWorkout {
    /** Gemessenes Training zur selben Zeit: dann keine zweiten kcal schreiben. */
    fun overlap(there: List<WorkoutEntry>, start: Instant, end: Instant): WorkoutEntry? =
        there.firstOrNull { !it.ownEntry && it.start.isBefore(end) && it.end.isAfter(start) }

    /** Gleiche Sportart, sonst gleiche Gruppe („Krafttraining“ und „Gym“) am selben Tag: nachfragen. */
    fun alike(there: List<WorkoutEntry>, sport: Sport): WorkoutEntry? = there.filter { !it.ownEntry }.let { l ->
        l.firstOrNull { it.exerciseType == sport.type } ?: l.firstOrNull { SportCatalog.byType(it.exerciseType)?.group == sport.group }
    }
}
