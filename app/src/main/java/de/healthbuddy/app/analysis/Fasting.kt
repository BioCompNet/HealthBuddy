package de.healthbuddy.app.analysis

import java.time.Duration
import java.time.Instant

/** Stand des Fastenfensters: Zeit seit der letzten Mahlzeit gegen das Ziel. */
data class FastingState(
    val lastMeal: Instant,
    val elapsed: Duration,
    val goalHours: Int,
) {
    val progress: Float get() = (elapsed.toMinutes() / (goalHours * 60f)).coerceIn(0f, 1f)
    val done: Boolean get() = elapsed.toMinutes() >= goalHours * 60L
    val goalAt: Instant get() = lastMeal.plus(Duration.ofHours(goalHours.toLong()))
    /** „13:20“ (Stunden:Minuten). */
    val clock: String get() = String.format("%d:%02d", elapsed.toHours(), elapsed.toMinutes() % 60)
    val phase: FastingPhase get() = FastingPhase.of(elapsed.toMinutes() / 60.0)
}

/** Grobe, vorsichtig formulierte Phasen (Stoffwechsel stellt sich schrittweise um, keine harten Grenzen). */
enum class FastingPhase(val fromH: Int, val emoji: String, val title: String, val text: String) {
    DIGEST(0, "🍽️", "Verdauung", "Dein Körper verarbeitet noch die letzte Mahlzeit."),
    SWITCH(4, "🔄", "Umstellen", "Der Blutzucker ist wieder im Ruhebereich, Insulin sinkt."),
    FAT(12, "🔥", "Mehr Fett als Brennstoff", "Die Zuckerspeicher der Leber werden kleiner, der Körper nutzt mehr Fett."),
    DEEP(16, "✨", "Ziel der meisten Fastenpläne", "Gut gemacht. Länger bringt fürs Abnehmen kaum mehr, entscheidend bleibt die Tagesbilanz.");

    companion object {
        fun of(h: Double) = entries.last { h >= it.fromH }
    }
}

object Fasting {
    val CHOICES = listOf(12, 14, 16, 18)

    /** null, wenn noch nie etwas eingetragen wurde oder die letzte Mahlzeit über 2 Tage her ist. */
    fun state(mealTimes: List<Instant>, goalHours: Int, now: Instant = Instant.now()): FastingState? {
        val last = mealTimes.filter { !it.isAfter(now) }.maxOrNull() ?: return null
        val elapsed = Duration.between(last, now)
        if (elapsed.toHours() >= 48) return null
        return FastingState(last, elapsed, goalHours)
    }
}
