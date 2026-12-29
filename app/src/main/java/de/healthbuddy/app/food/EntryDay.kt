package de.healthbuddy.app.food

import androidx.health.connect.client.records.MealType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Regeln fürs Nachtragen: Tag im Satz erkennen und übliche Uhrzeit einer Mahlzeit. */
internal object EntryDay {
    /** Uhrzeit, wenn man eine Mahlzeit für einen vergangenen Tag nachträgt; lässt sich im Fenster ändern. */
    fun usualTime(meal: Int): LocalTime = when (meal) {
        MealType.MEAL_TYPE_BREAKFAST -> LocalTime.of(8, 0)
        MealType.MEAL_TYPE_LUNCH -> LocalTime.of(12, 30)
        MealType.MEAL_TYPE_DINNER -> LocalTime.of(19, 0)
        else -> LocalTime.of(16, 0)
    }

    fun usual(day: LocalDate, meal: Int): Instant = at(day, usualTime(meal))
    fun at(day: LocalDate, time: LocalTime): Instant = day.atTime(time).atZone(ZoneId.systemDefault()).toInstant()
    fun of(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

    private val WEEKDAYS = listOf(
        "montag" to DayOfWeek.MONDAY, "dienstag" to DayOfWeek.TUESDAY, "mittwoch" to DayOfWeek.WEDNESDAY, "donnerstag" to DayOfWeek.THURSDAY,
        "freitag" to DayOfWeek.FRIDAY, "samstag" to DayOfWeek.SATURDAY, "sonnabend" to DayOfWeek.SATURDAY, "sonntag" to DayOfWeek.SUNDAY,
    )
    private val PART = "(?:morgen|früh|mittag|nachmittag|abend|nacht)?"

    /**
     * „Gestern Abend Pizza“, „vorgestern 30 Minuten gelaufen“, „am Sonntag Volleyball“. Reste „von gestern“ und
     * „wie gestern“ meinen heute. Ohne Tag im Satz null.
     */
    fun said(text: String, today: LocalDate = LocalDate.now()): LocalDate? {
        val t = text.lowercase()
        if (Regex("(?<![a-zäöüß])vorgestern(?![a-zäöüß])").containsMatchIn(t)) return today.minusDays(2)
        if (Regex("(?<!von )(?<!vom )(?<!wie )(?<![a-zäöüß])gestern(?![a-zäöüß])").containsMatchIn(t)) return today.minusDays(1)
        for ((name, day) in WEEKDAYS) {
            if (!Regex("(?:\\bam|\\bletzten|\\bletzter|\\bvergangenen) $name$PART(?![a-zäöüß])").containsMatchIn(t)) continue
            // der letzte solche Tag; heute selbst ist damit nicht gemeint
            return generateSequence(today.minusDays(1)) { it.minusDays(1) }.first { it.dayOfWeek == day }
        }
        return null
    }

    /** Mahlzeit aus demselben Satz, nur zusammen mit einem genannten Tag gebraucht. */
    fun saidMeal(text: String): Int? = text.lowercase().let { t ->
        when {
            "frühstück" in t || Regex("(?:gestern|tag) (?:früh|morgen)(?![a-zäöüß])|tagmorgen").containsMatchIn(t) -> MealType.MEAL_TYPE_BREAKFAST
            "nachmittag" in t || "snack" in t || "zwischendurch" in t -> MealType.MEAL_TYPE_SNACK
            "mittag" in t -> MealType.MEAL_TYPE_LUNCH
            // „Sonnabend“ ist ein Tag, keine Mahlzeit
            "abend" in t.replace("sonnabend", "") -> MealType.MEAL_TYPE_DINNER
            else -> null
        }
    }
}
