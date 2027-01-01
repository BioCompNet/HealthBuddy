package de.healthbuddy.app.ui.design

import de.healthbuddy.app.AiProvider
import de.healthbuddy.app.DaySummary
import de.healthbuddy.app.DayTotals
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.WorkoutEntry
import de.healthbuddy.app.ai.CostSummary
import de.healthbuddy.app.analysis.CompPoint
import de.healthbuddy.app.analysis.CompositionReport
import de.healthbuddy.app.analysis.FastingState
import de.healthbuddy.app.analysis.IllnessWarning
import de.healthbuddy.app.analysis.Light
import de.healthbuddy.app.analysis.Readiness
import de.healthbuddy.app.analysis.SleepNight
import de.healthbuddy.app.analysis.SleepReport
import de.healthbuddy.app.analysis.SportReport
import de.healthbuddy.app.analysis.TrendReport
import de.healthbuddy.app.analysis.WeekReport
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.body.BodyMeasurement
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.coach.ChatMessage
import de.healthbuddy.app.food.Basket
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.Recipe
import de.healthbuddy.app.food.Suggestion
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.goal.Sex
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.WeekPlan
import de.healthbuddy.app.sport.Sport
import de.healthbuddy.app.ui.FeelZone
import de.healthbuddy.app.ui.feelPace
import de.healthbuddy.app.ui.feelZone
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ein Hinweis, den jedes Design oben als schmalen Streifen zeigt (Update, Vorschlag, gesammeltes Essen …). */
class Notice(val text: String, val onClick: () -> Unit)

/** Alles, was die Designs anzeigen. Eine Momentaufnahme, damit sich jede Seite ohne Handy zeichnen lässt. */
data class Dash(
    val today: LocalDate = LocalDate.now(),
    val now: LocalTime = LocalTime.now(),
    val direction: GoalDirection = GoalDirection.LOSE,
    /** Modus ohne Zahlen: Kalorien und Eiweiß erscheinen als Worte. */
    val simple: Boolean = false,
    val teen: Boolean = false,
    val budget: Double = 2000.0,
    val kcalGoal: Int = 2000,
    val eaten: Double = 0.0,
    val protein: Double = 0.0,
    val proteinGoal: Int = 130,
    val foods: List<FoodEntry> = emptyList(),
    val workouts: List<WorkoutEntry> = emptyList(),
    val steps: Long = 0,
    val stepGoal: Int = 10000,
    val sleepMin: Long? = null,
    val sleepGoalH: Float = 8f,
    val waterMl: Int = 0,
    val waterGoal: Int = 2000,
    val weights: List<Pair<LocalDate, Double>> = emptyList(),
    val startKg: Double = 0.0,
    val targetKg: Double = 0.0,
    val trend: TrendReport? = null,
    val readiness: Readiness? = null,
    val illness: IllnessWarning? = null,
    val sleep: SleepReport? = null,
    val sport: SportReport? = null,
    val trainings: List<Workout> = emptyList(),
    /** Eigene Angaben zu Trainings: Strecke, Schwimmstil, „Wie war es?“ */
    val notes: de.healthbuddy.app.analysis.TrainingNotes = de.healthbuddy.app.analysis.TrainingNotes(),
    val pulse: List<Pair<Int, Int>> = emptyList(),
    val history: List<DayTotals> = emptyList(),
    val credit: Map<LocalDate, Double> = emptyMap(),
    val week: WeekReport? = null,
    val streak: Int = 0,
    val jokers: Int = 0,
    /** Nächste Medaille: Wert und kurze Erklärung. */
    val medal: Pair<String, String>? = null,
    /** Kleiner Schritt für heute. */
    val step: String = "",
    val stepDone: Boolean = false,
    val activeKcal: Double = 0.0,
    val activeGoal: Int = 500,
    /** Alle gemessenen Nächte, älteste zuerst; unabhängig davon, ob letzte Nacht schon da ist. */
    val nights: List<SleepNight> = emptyList(),
    /** Nachgeladene Vortage mit Essen und Sport. */
    val days: Map<LocalDate, DaySummary> = emptyMap(),
    val yesterday: List<FoodEntry> = emptyList(),
    /** Tag, für den die Essensseite einträgt; null = heute. [before]: Essen des Tages davor. */
    val entryDay: LocalDate? = null,
    val before: List<FoodEntry> = yesterday,
    /** Zählt Änderungen, damit offene Vortage neu gelesen werden. */
    val writes: Int = 0,
    val strengthDone: Int = 0,
    val strengthGoal: Int = 2,
    val enduranceMin: Int = 0,
    val enduranceGoal: Int = 150,
    /** Favoriten zuerst, dann was man oft isst. */
    val often: List<FoodTemplate> = emptyList(),
    val dishes: List<FoodTemplate> = emptyList(),
    val ownFoods: List<OwnFood> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
    val basket: Basket = Basket(),
    /** Zählt hoch, wenn ein Fenster etwas dazugelegt hat ([OnFoodStep]). */
    val foodStep: Int = 0,
    val foodMore: Boolean = false,
    /** Essen wird gerade von Hand eingetragen ([HandPage]). */
    val hand: HandDraft? = null,
    /** Rezept aus dem Kochbuch, das auf die Bestätigung wartet ([CookPage]). */
    val cook: de.healthbuddy.app.food.CookDraft? = null,
    /** Mahlzeit der offenen Essensseite. */
    val meal: Int = 0,
    val ideas: List<Suggestion> = emptyList(),
    val body: List<BodyMeasurement> = emptyList(),
    val coach: List<ChatMessage> = emptyList(),
    val coachBusy: Boolean = false,
    val starters: List<String> = emptyList(),
    val costs: CostSummary? = null,
    val provider: AiProvider = AiProvider.AUTO,
    val fasting: FastingState? = null,
    val fastingOn: Boolean = false,
    val photos: Int = 0,
    val watchPhotos: Boolean = false,
    val bedReminder: Boolean = false,
    val stretch: de.healthbuddy.app.stretch.StretchState = de.healthbuddy.app.stretch.StretchState(),
    val gym: de.healthbuddy.app.gym.GymState = de.healthbuddy.app.gym.GymState(),
    val egym: EgymInput = EgymInput(),
    val trainer: de.healthbuddy.app.trainer.TrainerState = de.healthbuddy.app.trainer.TrainerState(),
    /** Favoriten auf „Starten“ ([Offer.key]). */
    val stars: List<String> = emptyList(),
    val stretchReminder: Boolean = false,
    val stretchReminderMin: Int = 7 * 60,
    val plan: WeekPlan = WeekPlan(),
    val board: String = "",
    /** Kacheln je Bereich des Kachelrads ([Boards]). */
    val boards: String = "",
    val heightCm: Double = 0.0,
    val sex: Sex = Sex.MALE,
    /** Werte einer Körperfettwaage und ihre Auswertung. */
    val scale: List<CompPoint> = emptyList(),
    val comp: CompositionReport? = null,
    val recentSports: List<Sport> = emptyList(),
    /** Stimmung und Zyklus; [cycle] ist null, wenn der Bereich aus ist. */
    val mind: de.healthbuddy.app.mind.MindLog = de.healthbuddy.app.mind.MindLog(),
    val cycle: de.healthbuddy.app.mind.CycleReport? = null,
    val mindSet: de.healthbuddy.app.mind.MindSettings = de.healthbuddy.app.mind.MindSettings(),
    val mindData: de.healthbuddy.app.mind.MindData = de.healthbuddy.app.mind.MindData(),
    val notices: List<Notice> = emptyList(),
    val version: String = "",
    val updateReady: Boolean = false,
    val syncing: Boolean = false,
    /** Supermarkt-Produkte für die Suche beim Tippen. */
    val market: de.healthbuddy.app.ui.Market? = null,
    /** Gerade gewählte Supermarkt-Produkte, für Portion und Packung beim Einstellen der Menge. */
    val picked: List<de.healthbuddy.app.food.Product> = emptyList(),
    /** Vorbelegter Suchtext, nur für Vorschaubilder. */
    val typed: String? = null,
) {
    val gain get() = direction == GoalDirection.GAIN
    val left get() = budget - eaten
    val proteinLeft get() = (proteinGoal - protein).coerceAtLeast(0.0)
    val eatenShare get() = if (budget <= 0) 0f else (eaten / budget).toFloat().coerceIn(0f, 1f)
    val proteinShare get() = if (proteinGoal <= 0) 0f else (protein / proteinGoal).toFloat().coerceIn(0f, 1f)

    /** Große Zahl der Startseite; im Modus ohne Zahlen ein Wort. */
    val leftBig: String get() = if (!simple) n0(abs(left)) else feelPace(eaten, budget, now.hour + now.minute / 60.0).let { p ->
        when (feelZone(p, direction)) {
            FeelZone.GREEN -> "passt"
            else -> if (gain || p < 1) "iss ruhig" else "viel"
        }
    }
    val leftWord: String get() = when {
        simple -> "so läuft dein Tag"
        gain && left > 0 -> "kcal bis zum Ziel"
        gain -> "kcal über dem Ziel"
        left >= 0 -> "kcal frei"
        else -> "kcal über Plan"
    }
    /** „520 kcal“, im Modus ohne Zahlen leer. */
    fun kcal(v: Double) = if (simple) "" else "${n0(v)} kcal"
    fun num(v: Double) = if (simple) "" else n0(v)
    /** „1.240 von 2.240 kcal“: gegessen vom Ziel dieses Tages, im Modus ohne Zahlen leer. */
    fun eatenOf(day: LocalDate = today) = if (simple) "" else "${n0(eatenOn(day))} von ${n0(budgetOn(day))} kcal"
    fun gram(v: Double) = if (simple) "" else "${n0(v)} g"
    val forDay: LocalDate get() = entryDay ?: today
    /** Rest des Tages, für den eingetragen wird, nach dem Gesammelten. */
    val afterLeft: Double get() = (if (forDay == today) left else budgetOn(forDay) - eatenOn(forDay)) - basket.kcal
    /** Was nach dem Gesammelten noch frei ist: „danach 420 kcal frei“. */
    val afterText: String get() = if (simple) "" else afterLeft.let { l -> if (l >= 0) "danach ${n0(l)} kcal frei" else "danach ${n0(-l)} kcal über Plan" }

    val kg get() = weights.lastOrNull()?.second
    val start get() = startKg.takeIf { it > 0 } ?: weights.firstOrNull()?.second
    /** Geschafft in Zielrichtung, sonst null. */
    val achieved: Double? get() {
        val k = kg ?: return null; val s = start ?: return null
        return (if (gain) k - s else s - k).takeIf { it >= 0.05 && direction != GoalDirection.HOLD }
    }
    val remaining: Double? get() = kg?.let { k -> if (targetKg <= 0 || direction == GoalDirection.HOLD) null else (if (gain) targetKg - k else k - targetKg).takeIf { it >= 0.05 } }

    val last7: List<LocalDate> get() = (6L downTo 0L).map { today.minusDays(it) }
    fun totals(d: LocalDate) = history.firstOrNull { it.date == d }
    fun eatenOn(d: LocalDate): Double = if (d == today) eaten else days[d]?.eatenKcal ?: totals(d)?.eatenKcal ?: 0.0
    fun proteinOn(d: LocalDate): Double = if (d == today) protein else days[d]?.proteinG ?: totals(d)?.proteinG ?: 0.0
    fun budgetOn(d: LocalDate): Double = if (d == today) budget else kcalGoal + (credit[d] ?: 0.0)
    fun night(d: LocalDate): SleepNight? = nights.lastOrNull { it.date == d }
    fun sleepOn(d: LocalDate): Int? = if (d == today && sleepMin != null) sleepMin.toInt() else night(d)?.asleepMin ?: days[d]?.sleepMinutes?.toInt()?.takeIf { it > 0 }
    fun minutesOn(d: LocalDate): Int = sportOn(d).sumOf { it.minutes }
    fun kgOn(d: LocalDate): Double? = weights.lastOrNull { it.first == d }?.second
    /** Schnitt der letzten zwei Wochen gegen letzte Nacht: „41 min unter deinem Schnitt“. */
    val sleepVs: Pair<String, Boolean>? get() {
        val n = sleepMin?.toInt() ?: return null; val avg = sleep?.avgSleepMin14 ?: return null
        val diff = n - avg
        return when { abs(diff) < 10 -> "wie sonst" to true; diff < 0 -> "${-diff} min unter deinem Schnitt" to false; else -> "$diff min über deinem Schnitt" to true }
    }
    val lastTraining: Workout? get() = allSport.firstOrNull()
    val recovery: String? get() = readiness?.light?.let { when (it) { Light.GREEN -> "gut"; Light.YELLOW -> "mittel"; Light.RED -> "niedrig" } }
    val recoveryHint: String? get() = readiness?.light?.let { when (it) { Light.GREEN -> "bereit für Sport"; Light.YELLOW -> "heute locker"; Light.RED -> "heute ausruhen" } }

    /** Umfänge im Vergleich zur ersten Messung: Name und Änderung in cm. */
    val girths: List<Pair<String, Double>> get() {
        if (body.size < 2) return emptyList()
        val a = body.first().values; val b = body.last().values
        return listOf(BodyPart.CHEST, BodyPart.WAIST, BodyPart.HIPS).mapNotNull { p -> a[p]?.let { x -> b[p]?.let { y -> p.label to y - x } } }
    }
}

/** Alles, was die Designs auslösen können. */
data class Acts(
    /** Seite des Designs: "food", "weight", "sleep", "sport", "coach", "week", "edit", "plan", "other", "trainings", "nights:Datum", "day:Datum". */
    val open: (String) -> Unit = {},
    val back: () -> Unit = {},
    /** Bisherige Seite: "protein", "trend", "recovery", "fasting", "photos", "news", "coach", "sleep", "sport", "week". */
    val classic: (String) -> Unit = {},
    /** Reiter der bisherigen App: 1 Verlauf, 2 Körper, 3 Einstellungen; dort zu einer Stelle springen. */
    val tab: (Int, String?) -> Unit = { _, _ -> },
    val menu: () -> Unit = {},
    /** Essen für eine Mahlzeit eintragen. */
    val eat: (Int) -> Unit = {},
    /** Essen und Sport für einen vergangenen Tag nachtragen. */
    val eatOn: (Int, LocalDate) -> Unit = { _, _ -> },
    val sportOn: (LocalDate) -> Unit = {},
    /** Tag der offenen Essensseite ändern. */
    val chooseDay: (LocalDate) -> Unit = {},
    val speak: () -> Unit = {},
    val camera: () -> Unit = {},
    val scan: () -> Unit = {},
    val search: (String) -> Unit = {},
    /** Gewähltes Supermarkt-Produkt vormerken; beim Eintragen kommt es zu den eigenen Lebensmitteln. */
    val product: (de.healthbuddy.app.food.Product) -> Unit = {},
    val recipes: () -> Unit = {},
    val allDishes: () -> Unit = {},
    val fridge: () -> Unit = {},
    val askAi: (String) -> Unit = {},
    val basket: (Basket) -> Unit = {},
    /** Gesammeltes eintragen und zurück zum Start. */
    val saveBasket: () -> Unit = {},
    val basketDetails: () -> Unit = {},
    val editFood: (FoodEntry) -> Unit = {},
    val deleteFood: (FoodEntry) -> Unit = {},
    /** Einen Vortag mit Essen und Sport nachladen. */
    val needDay: (LocalDate) -> Unit = {},
    val likeYesterday: () -> Unit = {},
    val manualFood: () -> Unit = {},
    /** Von Hand eintragen: Stand ändern, null = beendet. */
    val hand: (HandDraft?) -> Unit = {},
    /** Rezept aus dem Kochbuch: Stand ändern, null = abgebrochen; [cookSave] trägt ein. */
    val cook: (de.healthbuddy.app.food.CookDraft?) -> Unit = {},
    val cookSave: () -> Unit = {},
    /** Dazulegen und die Menge einstellen. */
    val toAmount: (FoodTemplate) -> Unit = {},
    /** Werte fürs ganze Essen: eintragen oder, wenn schon etwas gesammelt ist, dazulegen; [handMore] sucht gleich das Nächste aus. */
    val handEat: (FoodTemplate) -> Unit = {},
    val handMore: (FoodTemplate) -> Unit = {},
    val saveOwn: (OwnFood) -> Unit = {},
    val labelPhoto: () -> Unit = {},
    val ownFoods: () -> Unit = {},
    val menuPhoto: () -> Unit = {},
    val gallery: () -> Unit = {},
    val ideas: () -> Unit = {},
    val streakInfo: () -> Unit = {},
    val medalInfo: () -> Unit = {},
    val stepDone: () -> Unit = {},
    val otherStep: () -> Unit = {},
    val water: (Int) -> Unit = {},
    val waterInfo: () -> Unit = {},
    val stepsInfo: () -> Unit = {},
    val dayInfo: (LocalDate) -> Unit = {},
    val todayInfo: () -> Unit = {},
    val weightInfo: () -> Unit = {},
    val addWeight: (Double) -> Unit = {},
    val addSport: (Sport?, Int?) -> Unit = { _, _ -> },
    /** Seite eines Trainings öffnen ([TrainingPage]). */
    val session: (Workout) -> Unit = {},
    val noteTraining: (de.healthbuddy.app.analysis.TrainingNote) -> Unit = {},
    val deleteTraining: (WorkoutEntry) -> Unit = {},
    val ask: (String) -> Unit = {},
    /** Frage an den Coach sprechen; sie geht direkt los. */
    val askVoice: () -> Unit = {},
    val clearCoach: () -> Unit = {},
    val provider: (AiProvider) -> Unit = {},
    val plan: (WeekPlan) -> Unit = {},
    val eatPlanned: (PlanItem) -> Unit = {},
    val board: (String) -> Unit = {},
    val boards: (String) -> Unit = {},
    /** Umfänge von heute speichern. */
    val measure: (Map<BodyPart, Double>) -> Unit = {},
    /** Kurze Erklärung in einem Fenster: Zeichen, Titel, Text. */
    val explain: (String, String, String) -> Unit = { _, _, _ -> },
    val bedReminder: (Boolean) -> Unit = {},
    val update: () -> Unit = {},
    val share: (String) -> Unit = {},
    val mind: MindActs = MindActs(),
    /** Stern auf „Starten“ setzen oder wegnehmen. */
    val star: (String) -> Unit = {},
    val stretch: StretchActs = StretchActs(),
    val gym: GymActs = GymActs(),
    val trainer: TrainerActs = TrainerActs(),
)

val WorkoutEntry.minutes: Int get() = Duration.between(start, end).toMinutes().toInt()

private val zone: ZoneId get() = ZoneId.systemDefault()
private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)
private val LONG = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

internal fun n0(v: Double): String = String.format(Locale.GERMANY, "%,.0f", v)
internal fun n1(v: Double): String = String.format(Locale.GERMANY, "%.1f", v)
internal fun kgText(v: Double): String = n1(v).removeSuffix(",0")
/** Mit echtem Minuszeichen: „−0,45“ */
internal fun signed(v: Double, digits: Int = 1): String = (if (v < 0) "−" else "+") + String.format(Locale.GERMANY, "%.${digits}f", abs(v))
/** 410 → „6:50“ */
internal fun hm(min: Int): String = "%d:%02d".format(min / 60, min % 60)
internal fun clock(minOfDay: Int): String = "%02d:%02d".format(((minOfDay % 1440) + 1440) % 1440 / 60, ((minOfDay % 1440) + 1440) % 1440 % 60)
internal fun clock(t: LocalTime): String = t.format(HM)
internal fun clock(i: java.time.Instant): String = i.atZone(zone).toLocalTime().format(HM)
internal fun dayMonth(d: LocalDate): String = d.format(DAY)
internal fun longDay(d: LocalDate): String = d.format(LONG)
internal fun shortDay(d: LocalDate): String = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")[d.dayOfWeek.value - 1]
internal fun dayName(d: LocalDate, today: LocalDate): String = when (d) {
    today -> "Heute"; today.plusDays(1) -> "Morgen"; today.minusDays(1) -> "Gestern"
    else -> d.format(DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN))
}
internal fun liters(ml: Int): String = String.format(Locale.GERMANY, "%.2f", ml / 1000.0).trimEnd('0').trimEnd(',') + " l"
internal fun paceText(perWeek: Double?): String = perWeek?.let { signed(it, 2) } ?: "–"
internal fun Double.r() = roundToInt()
