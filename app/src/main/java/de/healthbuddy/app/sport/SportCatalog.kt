package de.healthbuddy.app.sport

import androidx.health.connect.client.records.ExerciseSessionRecord as E

/** Wie anstrengend ein Training war. */
enum class Intensity(val label: String, val emoji: String) {
    EASY("Locker", "😌"),
    MEDIUM("Mittel", "🙂"),
    HARD("Hart", "🔥"),
}

/** Gruppen für die Übersicht. */
enum class SportGroup(val label: String) {
    GYM("Fitnessstudio"),
    CARDIO("Ausdauer"),
    BALL("Ballsport & Schläger"),
    WATER("Wasser & Winter"),
    MIND("Körper & Geist"),
    OTHER("Sonstiges"),
}

/**
 * Eine Sportart: Health-Connect-Typ, Anzeige und MET-Werte (locker, mittel, hart) nach dem
 * Compendium of Physical Activities (Herrmann et al. 2024, gerundet).
 */
data class Sport(
    val key: String,
    val type: Int,
    val name: String,
    val emoji: String,
    val group: SportGroup,
    val met: Triple<Double, Double, Double>,
    val strength: Boolean = false,
    val words: List<String> = emptyList(),
) {
    fun met(i: Intensity) = when (i) {
        Intensity.EASY -> met.first
        Intensity.MEDIUM -> met.second
        Intensity.HARD -> met.third
    }
}

object SportCatalog {

    val all: List<Sport> = listOf(
        // Fitnessstudio
        Sport("gym", E.EXERCISE_TYPE_STRENGTH_TRAINING, "Gym", "🏋️", SportGroup.GYM, Triple(3.5, 5.0, 6.0), strength = true, words = listOf("kraft", "fitness", "studio", "geräte")),
        Sport("crosstrainer", E.EXERCISE_TYPE_ELLIPTICAL, "Crosstrainer", "⛷️", SportGroup.GYM, Triple(4.6, 5.8, 7.5), words = listOf("ellipse", "elliptical")),
        Sport("hanteln", E.EXERCISE_TYPE_WEIGHTLIFTING, "Hanteln", "💪", SportGroup.GYM, Triple(3.5, 5.0, 6.0), strength = true, words = listOf("gewichte", "langhantel", "kurzhantel")),
        Sport("laufband", E.EXERCISE_TYPE_RUNNING_TREADMILL, "Laufband", "🏃", SportGroup.GYM, Triple(6.0, 8.5, 10.5), words = listOf("treadmill")),
        Sport("ergometer", E.EXERCISE_TYPE_BIKING_STATIONARY, "Ergometer", "🚲", SportGroup.GYM, Triple(4.0, 6.8, 8.8), words = listOf("spinning", "indoor", "heimtrainer")),
        Sport("rudergeraet", E.EXERCISE_TYPE_ROWING_MACHINE, "Rudergerät", "🚣", SportGroup.GYM, Triple(4.8, 7.0, 8.5)),
        Sport("stepper", E.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE, "Stepper", "🪜", SportGroup.GYM, Triple(5.0, 7.0, 9.0), words = listOf("treppe")),
        Sport("hiit", E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING, "HIIT", "⚡", SportGroup.GYM, Triple(5.0, 7.0, 8.5), words = listOf("intervall", "tabata", "zirkel")),
        Sport("calisthenics", E.EXERCISE_TYPE_CALISTHENICS, "Eigengewicht", "🤸", SportGroup.GYM, Triple(3.5, 4.5, 8.0), strength = true, words = listOf("calisthenics", "liegestütze", "klimmzüge")),
        // Ausdauer
        Sport("gehen", E.EXERCISE_TYPE_WALKING, "Spazieren", "🚶", SportGroup.CARDIO, Triple(2.8, 3.5, 4.8), words = listOf("gehen", "walking", "nordic")),
        Sport("laufen", E.EXERCISE_TYPE_RUNNING, "Joggen", "🏃‍♂️", SportGroup.CARDIO, Triple(7.0, 9.0, 11.0), words = listOf("laufen", "rennen", "running")),
        Sport("rad", E.EXERCISE_TYPE_BIKING, "Radfahren", "🚴", SportGroup.CARDIO, Triple(4.0, 6.8, 9.5), words = listOf("fahrrad", "bike", "mtb")),
        Sport("wandern", E.EXERCISE_TYPE_HIKING, "Wandern", "🥾", SportGroup.CARDIO, Triple(4.5, 6.0, 7.8)),
        Sport("tanzen", E.EXERCISE_TYPE_DANCING, "Tanzen", "💃", SportGroup.CARDIO, Triple(3.5, 5.0, 7.3), words = listOf("zumba")),
        Sport("boxen", E.EXERCISE_TYPE_BOXING, "Boxen", "🥊", SportGroup.CARDIO, Triple(5.5, 7.8, 12.0), words = listOf("sandsack")),
        Sport("kampfsport", E.EXERCISE_TYPE_MARTIAL_ARTS, "Kampfsport", "🥋", SportGroup.CARDIO, Triple(5.3, 7.0, 10.3), words = listOf("karate", "judo", "taekwondo")),
        Sport("klettern", E.EXERCISE_TYPE_ROCK_CLIMBING, "Klettern", "🧗", SportGroup.CARDIO, Triple(5.0, 7.3, 8.0), words = listOf("bouldern")),
        // Ballsport
        Sport("volleyball", E.EXERCISE_TYPE_VOLLEYBALL, "Volleyball", "🏐", SportGroup.BALL, Triple(3.0, 4.0, 6.0), words = listOf("beach")),
        Sport("fussball", E.EXERCISE_TYPE_SOCCER, "Fußball", "⚽", SportGroup.BALL, Triple(5.0, 7.0, 9.5), words = listOf("fussball", "kicken")),
        Sport("basketball", E.EXERCISE_TYPE_BASKETBALL, "Basketball", "🏀", SportGroup.BALL, Triple(4.5, 6.5, 8.0)),
        Sport("handball", E.EXERCISE_TYPE_HANDBALL, "Handball", "🤾", SportGroup.BALL, Triple(5.0, 8.0, 12.0)),
        Sport("tennis", E.EXERCISE_TYPE_TENNIS, "Tennis", "🎾", SportGroup.BALL, Triple(5.0, 7.0, 8.0)),
        Sport("badminton", E.EXERCISE_TYPE_BADMINTON, "Badminton", "🏸", SportGroup.BALL, Triple(4.5, 5.5, 7.0), words = listOf("federball")),
        Sport("tischtennis", E.EXERCISE_TYPE_TABLE_TENNIS, "Tischtennis", "🏓", SportGroup.BALL, Triple(3.0, 4.0, 5.5), words = listOf("ping", "pong")),
        Sport("squash", E.EXERCISE_TYPE_SQUASH, "Squash", "🎱", SportGroup.BALL, Triple(7.0, 9.0, 12.0)),
        Sport("golf", E.EXERCISE_TYPE_GOLF, "Golf", "⛳", SportGroup.BALL, Triple(3.5, 4.3, 5.3)),
        // Wasser & Winter
        Sport("schwimmen", E.EXERCISE_TYPE_SWIMMING_POOL, "Schwimmen", "🏊", SportGroup.WATER, Triple(5.8, 8.3, 10.0), words = listOf("bahnen", "kraul", "brust", "hallenbad")),
        Sport("freiwasser", E.EXERCISE_TYPE_SWIMMING_OPEN_WATER, "Freiwasser", "🌊", SportGroup.WATER, Triple(6.0, 8.3, 10.0), words = listOf("see", "meer")),
        Sport("wasserball", E.EXERCISE_TYPE_WATER_POLO, "Wasserball", "🤽", SportGroup.WATER, Triple(7.0, 10.0, 10.0), words = listOf("aquafitness", "aqua")),
        Sport("rudern", E.EXERCISE_TYPE_ROWING, "Rudern", "🛶", SportGroup.WATER, Triple(4.8, 7.0, 12.0), words = listOf("kanu", "kajak", "sup", "paddeln")),
        Sport("ski", E.EXERCISE_TYPE_SKIING, "Ski", "🎿", SportGroup.WATER, Triple(4.3, 5.3, 8.0), words = listOf("langlauf", "skifahren")),
        Sport("snowboard", E.EXERCISE_TYPE_SNOWBOARDING, "Snowboard", "🏂", SportGroup.WATER, Triple(4.3, 5.3, 8.0)),
        Sport("eislaufen", E.EXERCISE_TYPE_ICE_SKATING, "Eislaufen", "⛸️", SportGroup.WATER, Triple(5.5, 7.0, 9.0), words = listOf("schlittschuh")),
        // Körper & Geist
        Sport("yoga", E.EXERCISE_TYPE_YOGA, "Yoga", "🧘", SportGroup.MIND, Triple(2.5, 3.0, 4.0)),
        Sport("pilates", E.EXERCISE_TYPE_PILATES, "Pilates", "🤍", SportGroup.MIND, Triple(2.8, 3.0, 4.0)),
        Sport("dehnen", E.EXERCISE_TYPE_STRETCHING, "Dehnen", "🙆", SportGroup.MIND, Triple(2.3, 2.3, 2.8), words = listOf("stretching", "mobility")),
        Sport("gymnastik", E.EXERCISE_TYPE_GYMNASTICS, "Gymnastik", "🤾‍♀️", SportGroup.MIND, Triple(3.0, 3.8, 5.0), words = listOf("rücken", "reha")),
        // Sonstiges
        Sport("sonstiges", E.EXERCISE_TYPE_OTHER_WORKOUT, "Training", "✨", SportGroup.OTHER, Triple(3.5, 5.0, 7.0), words = listOf("andere", "sonstiges", "garten")),
    )

    /** Schnellwahl, bis man selbst andere Sportarten häufiger nutzt. */
    val defaultQuick = listOf("schwimmen", "volleyball", "gym", "crosstrainer")

    fun byKey(key: String) = all.firstOrNull { it.key == key }

    fun byType(type: Int) = all.firstOrNull { it.type == type }

    /** Deutscher Name für Trainings, auch für die von der Uhr. */
    fun name(type: Int) = byType(type)?.name ?: "Training"

    fun search(q: String): List<Sport> {
        val s = q.trim().lowercase()
        if (s.isEmpty()) return all
        return all.filter { sp -> sp.name.lowercase().contains(s) || sp.words.any { it.contains(s) } || sp.key.contains(s) }
    }

    /** Schnellwahl: zuletzt genutzte zuerst, aufgefüllt mit den Standard-Sportarten. */
    fun quick(recentKeys: List<String>, size: Int = 4): List<Sport> =
        (recentKeys + defaultQuick).distinct().mapNotNull { byKey(it) }.take(size)

    /**
     * Aktive kcal (über dem Ruheumsatz): (MET − 1) × kg × Stunden. Ruheumsatz zählt schon im
     * Tagesbedarf, deshalb wird 1 MET abgezogen.
     */
    fun activeKcal(sport: Sport, intensity: Intensity, minutes: Long, weightKg: Double): Double =
        ((sport.met(intensity) - 1.0).coerceAtLeast(0.0) * weightKg * minutes / 60.0)

    /** Zuletzt genutzte Sportart vorne einreihen (höchstens 8 merken). */
    fun remember(recentKeys: List<String>, key: String): List<String> = (listOf(key) + recentKeys.filter { it != key }).take(8)
}
