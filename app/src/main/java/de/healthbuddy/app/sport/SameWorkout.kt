package de.healthbuddy.app.sport

import de.healthbuddy.app.WorkoutEntry
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Hat ein Gerät das Training schon aufgezeichnet? Eigene Einträge zählen dabei nicht. */
internal object SameWorkout {
    /** Gemessenes Training zur selben Zeit: dann keine zweiten kcal schreiben. */
    fun overlap(there: List<WorkoutEntry>, start: Instant, end: Instant): WorkoutEntry? =
        there.firstOrNull { !it.ownEntry && it.start.isBefore(end) && it.end.isAfter(start) }

    /**
     * Zwei Aufzeichnungen desselben Trainings (Uhr und zweite App oder Handeintrag): sie decken sich
     * mindestens zur Hälfte. Berühren sich zwei Trainings nur am Rand, sind es zwei.
     */
    fun twice(aStart: Instant, aEnd: Instant, bStart: Instant, bEnd: Instant): Boolean {
        val shared = Duration.between(maxOf(aStart, bStart), minOf(aEnd, bEnd)).seconds
        val shorter = minOf(Duration.between(aStart, aEnd).seconds, Duration.between(bStart, bEnd).seconds)
        return shared > 0 && shared * 2 >= shorter
    }

    /**
     * Freier Beginn für ein weiteres Training: gleich nach dem, das um [start] schon da ist, sonst davor.
     * Auf volle Minuten gerundet; null, wenn zwischen [from] und [until] nichts frei ist.
     */
    fun free(there: List<WorkoutEntry>, start: Instant, minutes: Long, from: Instant, until: Instant): Instant? {
        val len = Duration.ofMinutes(minutes)
        fun up(t: Instant) = t.truncatedTo(ChronoUnit.MINUTES).let { if (it == t) t else it.plusSeconds(60) }
        var s = up(start)
        while (true) { val o = overlap(there, s, s.plus(len)) ?: break; s = up(o.end) }
        if (!s.plus(len).isAfter(until)) return s
        s = start.truncatedTo(ChronoUnit.MINUTES)
        while (true) { val o = overlap(there, s, s.plus(len)) ?: break; s = o.start.minus(len).truncatedTo(ChronoUnit.MINUTES) }
        return s.takeIf { !it.isBefore(from) && !it.plus(len).isAfter(until) }
    }

    /** Gleiche Sportart, sonst gleiche Gruppe („Krafttraining“ und „Gym“) am selben Tag: nachfragen. */
    fun alike(there: List<WorkoutEntry>, sport: Sport): WorkoutEntry? = there.filter { !it.ownEntry }.let { l ->
        l.firstOrNull { it.exerciseType == sport.type } ?: l.firstOrNull { SportCatalog.byType(it.exerciseType)?.group == sport.group }
    }
}
