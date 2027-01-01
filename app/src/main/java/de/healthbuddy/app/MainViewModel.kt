package de.healthbuddy.app

import de.healthbuddy.app.gym.egymOn
import de.healthbuddy.app.gym.take
import de.healthbuddy.app.gym.tested
import de.healthbuddy.app.gym.time
import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.healthbuddy.app.ai.CostLimitException
import de.healthbuddy.app.ai.CostSummary
import de.healthbuddy.app.ai.FoodAi
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.NanoState
import de.healthbuddy.app.goal.applyPlan
import de.healthbuddy.app.goal.planInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Was gerade mit der KI-Erkennung passiert. */
sealed interface Analysis {
    data object Idle : Analysis
    data class Running(val label: String, val spoken: String? = null) : Analysis
    data class Result(val analysis: FoodAnalysis, val fromVoice: Boolean, val photo: Bitmap?) : Analysis
    data class Failed(val message: String, val limitReached: Boolean, val retry: (() -> Unit)?) : Analysis
}

/** Weg vom Barcode oder Foto der Nährwerttabelle zum eigenen Lebensmittel. */
sealed interface LabelState {
    data object Idle : LabelState

    enum class Why { UNKNOWN, INCOMPLETE, OFFLINE, UNREADABLE, ERROR }

    /** Es fehlen Werte; [code] ist leer, wenn nichts gescannt wurde. */
    data class Missing(
        val why: Why, val code: String, val message: String? = null,
        val item: de.healthbuddy.app.ai.FoodItem? = null, val retry: (() -> Unit)? = null,
    ) : LabelState

    data class Check(val reading: de.healthbuddy.app.food.LabelReading, val photo: Bitmap?, val code: String) : LabelState
}

/** Eine Löschung, die sich zurücknehmen lässt. */
class UndoInfo(val text: String, val restore: suspend () -> Unit)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val health = HealthConnectManager(app)
    val prefs = Prefs(app)
    val ai = FoodAi(app, prefs)
    val updater = de.healthbuddy.app.update.AppUpdater(app, viewModelScope)
    val news = de.healthbuddy.app.update.NewsStore(app)
    val market = de.healthbuddy.app.food.ProductStore(app, viewModelScope)
    private val bodyStore = de.healthbuddy.app.body.BodyStore(app)

    var body by mutableStateOf(bodyStore.all())
        private set

    var hasPermissions by mutableStateOf(false)
        private set
    var summary by mutableStateOf(DaySummary())
        private set
    /** true, sobald der heutige Tag einmal aus Health Connect gelesen wurde. */
    var summaryLoaded by mutableStateOf(false)
        private set
    /** Zuletzt vorgelesenes Ergebnis (gegen doppeltes Vorlesen nach dem Drehen). */
    var spokenFor: Any? = null
    /** Gewichte wurden mindestens einmal gelesen (für den Fragebogen beim ersten Start). */
    var weightsLoaded by mutableStateOf(false)
        private set
    var weights by mutableStateOf<List<WeightPoint>>(emptyList())
        private set
    var history by mutableStateOf<List<DayTotals>>(emptyList())
        private set
    var strengthWeek by mutableStateOf(0)
        private set
    var enduranceWeek by mutableStateOf(0)
        private set
    /** Wo man gerade ist (Reiter und darüber liegende Seite) und der Weg dorthin, für „Zurück“. */
    private var nav by mutableStateOf(de.healthbuddy.app.ui.NavTrail())
    /** Gewählter Reiter: 0 Heute, 1 Verlauf, 2 Körper, 3 Einstellungen. */
    val tab: Int get() = nav.here.tab
    /** Geöffnete Detailseite: "sleep", "sport" oder null. */
    val detail: String? get() = nav.here.detail
    /** Eindeutig je Besuch, damit eine neu geöffnete Seite oben anfängt und Zurück die alte Stelle zeigt. */
    val placeId: Int get() = nav.here.id
    val canGoBack: Boolean get() = nav.canGoBack
    /** Stelle, zu der die Zielseite einmal scrollen soll ("kcal", "target"). */
    var scrollTo by mutableStateOf<String?>(null)
    /** Kleines Fenster nach einem Tipp auf einen Wert. */
    var window by mutableStateOf<de.healthbuddy.app.ui.InfoWindow?>(null)
    /** „Was esse ich noch?“ auf der Startseite öffnen. */
    var suggestOpen by mutableStateOf(false)
    /** Essen zum Ändern (mit id) oder vorausgefüllt zum Eintragen (ohne id), von überall aus. */
    var foodForm by mutableStateOf<FoodEntry?>(null)
    /** Zählt gespeicherte Änderungen, damit offene Fenster neu lesen. */
    var writes by mutableStateOf(0)
        private set

    /** Reiter in der unteren Leiste: ein neuer Anfang, ohne Weg zurück. */
    fun openTab(tab: Int) { nav = nav.start(tab) }
    /** Sprung zu einem Reiter (und dort zu [scroll]); Zurück führt wieder hierher. */
    fun jumpTo(tab: Int, scroll: String? = null) { nav = nav.go(tab, null); scrollTo = scroll }
    fun back() { nav = nav.back() }
    /** Beim Öffnen nach einem Update einmal zeigen, was neu ist (nicht vor dem ersten Fragebogen). */
    fun offerNews() { if (news.pending && prefs.planDone && window == null) window = de.healthbuddy.app.ui.InfoWindow.News }
    /** Ein beliebiger Tag für das Tagesfenster. */
    suspend fun loadDay(date: java.time.LocalDate): DaySummary? = safely(null) { health.readDay(date) }

    /** Angesehene Vortage der neuen Designs; [needDay] liest sie (neu) ein. */
    var dayCache by mutableStateOf<Map<java.time.LocalDate, DaySummary>>(emptyMap())
        private set
    fun needDay(date: java.time.LocalDate) {
        if (!health.isAvailable) return
        viewModelScope.launch { loadDay(date)?.let { dayCache = dayCache + (date to it) } }
    }

    /** Alle Nächte der letzten Wochen, älteste zuerst. */
    var nights by mutableStateOf<List<de.healthbuddy.app.analysis.SleepNight>>(emptyList())
        private set

    var sleepReport by mutableStateOf<de.healthbuddy.app.analysis.SleepReport?>(null)
        private set
    var sportReport by mutableStateOf<de.healthbuddy.app.analysis.SportReport?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var analysisMissingPermissions by mutableStateOf(false)
        private set

    /** Erholungs-Ampel von heute (null = keine Nachtwerte). */
    var readiness by mutableStateOf<de.healthbuddy.app.analysis.Readiness?>(null)
        private set
    private var readinessAt = 0L
    /** Nächte und Ruhepuls der letzten Wochen, einmal gelesen und auch für den Coach benutzt. */
    private var analysisNights: List<de.healthbuddy.app.analysis.SleepNight> = emptyList()
    private var restingSeries: List<de.healthbuddy.app.analysis.DayValue> = emptyList()
    /** Krank-Frühwarnung (null = alles im Normalbereich). */
    /** Selbst eingetragenes Trinken heute (ml) und was andere Apps in Health Connect eintragen. */
    var waterOwnMl by mutableStateOf(0)
    var waterOtherMl by mutableStateOf(0)

    fun addWater(ml: Int) {
        val today = java.time.LocalDate.now()
        val log = de.healthbuddy.app.analysis.Hydration.parse(prefs.waterLog).toMutableMap()
        val v = ((log[today] ?: 0) + ml).coerceAtLeast(0)
        log[today] = v
        prefs.waterLog = de.healthbuddy.app.analysis.Hydration.format(log, today)
        waterOwnMl = v
    }

    var week by mutableStateOf<de.healthbuddy.app.analysis.WeekReport?>(null)
    var illness by mutableStateOf<de.healthbuddy.app.analysis.IllnessWarning?>(null)
        private set
    /** Schlaf & Hunger (null = zu wenig Daten). */
    var sleepHunger by mutableStateOf<de.healthbuddy.app.analysis.SleepHungerReport?>(null)
        private set
    /** Fett oder Muskeln? (null = keine Körperfett-Messungen) */
    var composition by mutableStateOf<de.healthbuddy.app.analysis.CompositionReport?>(null)
        private set

    private suspend fun loadReadiness() {
        val now = System.currentTimeMillis()
        if (now - readinessAt < 10 * 60_000L) return
        readinessAt = now
        val nights = safely(emptyList()) { health.readAnalysisNights(31) }
        val rest = safely(emptyList()) { health.readRestingSeries(35) }
        analysisNights = nights
        restingSeries = rest
        val load = safely(emptyMap()) { health.workoutKcalByDay(30) }
        readiness = de.healthbuddy.app.analysis.ReadinessAnalysis.compute(
            nights, rest, load, prefs.sleepGoalHours.toDouble(), java.time.LocalDate.now(),
        )
        loadOtherFlow()
        val (temp, o2) = safely(emptyList<de.healthbuddy.app.analysis.DayValue>() to emptyList()) { health.readTempAndSpo2(35) }
        illness = de.healthbuddy.app.analysis.IllnessAnalysis.check(nights, rest, temp, o2, secondHalf = cycle()?.secondHalf == true)
        sleepHunger = de.healthbuddy.app.analysis.SleepHungerAnalysis.analyze(
            nights, safely(history) { health.readDailyTotals(31) }.associate { it.date to it.eatenKcal },
        )
        val today = java.time.LocalDate.now()
        val totals = safely(history) { health.readDailyTotals(16) }
        week = de.healthbuddy.app.analysis.WeekAnalysis.build(
            today,
            eaten = totals.associate { it.date to it.eatenKcal },
            protein = totals.associate { it.date to it.proteinG },
            steps = totals.associate { it.date to it.steps },
            sportKcal = load, credit = creditByDay,
            sleepMin = nights.associate { it.date to it.asleepMin },
            weights = weights.map { it.time.atZone(java.time.ZoneId.systemDefault()).toLocalDate() to it.kg },
            water = de.healthbuddy.app.analysis.Hydration.parse(prefs.waterLog),
            kcalGoal = prefs.dailyKcalGoal, proteinGoal = prefs.effectiveProteinG, stepGoal = prefs.stepGoal,
            sleepGoalH = prefs.sleepGoalHours.toDouble(),
            waterGoal = de.healthbuddy.app.analysis.Hydration.goalMl(prefs.sex, prefs.age, 0),
            gain = prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN,
        )
        composition = de.healthbuddy.app.analysis.CompositionAnalysis.analyze(
            safely(emptyList()) { health.readComposition(120) },
            gain = prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN,
        )
    }

    // ---- Stimmung und Zyklus ----
    var mindLog by mutableStateOf(de.healthbuddy.app.mind.MindLog.fromJson(prefs.mindLog))
        private set
    var mindSettings by mutableStateOf(de.healthbuddy.app.mind.MindSettings.fromJson(prefs.mindSettings))
        private set
    /** Schlaf, Sport und Snacks je Tag, zum Vergleich mit der Stimmung. */
    var mindData by mutableStateOf(de.healthbuddy.app.mind.MindData())
        private set
    private var otherFlow by mutableStateOf<Map<java.time.LocalDate, de.healthbuddy.app.mind.Flow>>(emptyMap())
    private var mindAt = 0L

    /** null = der Bereich Zyklus ist aus. */
    fun cycle(): de.healthbuddy.app.mind.CycleReport? {
        if (!mindSettings.showsCycle(prefs.sex == de.healthbuddy.app.goal.Sex.FEMALE)) return null
        return de.healthbuddy.app.mind.CycleAnalysis.analyze(mindLog.days.values, java.time.LocalDate.now(), otherFlow, mindSettings.fertile && !isTeen, mindSettings.pause)
    }

    fun saveMind(n: de.healthbuddy.app.mind.DayNote) = storeMind(mindLog.put(n))
    fun saveCheck(c: de.healthbuddy.app.mind.WellCheck) = storeMind(mindLog.put(c))
    private fun storeMind(l: de.healthbuddy.app.mind.MindLog) { mindLog = l; prefs.mindLog = l.toJson() }

    fun changeMind(s: de.healthbuddy.app.mind.MindSettings) {
        val read = s.healthConnect && !mindSettings.healthConnect
        mindSettings = s
        prefs.mindSettings = s.toJson()
        if (!s.healthConnect) otherFlow = emptyMap()
        if (read) viewModelScope.launch { loadOtherFlow() }
    }

    private suspend fun loadOtherFlow() {
        if (mindSettings.healthConnect && health.isAvailable) otherFlow = safely(otherFlow) { health.readMenstruation() }
    }

    /** Vergleichswerte erst lesen, wenn eine der Seiten offen ist: Das sind viele Abfragen. */
    private fun loadMind() {
        val now = System.currentTimeMillis()
        if (!health.isAvailable || now - mindAt < 5 * 60_000L) return
        mindAt = now
        viewModelScope.launch {
            loadOtherFlow()
            val zone = java.time.ZoneId.systemDefault()
            val nights = safely(emptyList()) { health.readAnalysisNights(60) }
            val sport = safely(emptyList()) { health.readAnalysisWorkouts(60, details = false) }
            val foods = safely(emptyList()) { health.readRecentFoods(60) }.map { Triple(it.mealType, it.time.atZone(zone).toLocalDate(), it.kcal) }
            val (snacks, days) = de.healthbuddy.app.mind.MoodAnalysis.snacks(foods, androidx.health.connect.client.records.MealType.MEAL_TYPE_SNACK)
            mindData = de.healthbuddy.app.mind.MindData(nights.associate { it.date to it.asleepMin }, sport.groupBy { it.start.toLocalDate() }.mapValues { (_, l) -> l.sumOf { it.minutes } }, snacks, days)
        }
    }

    /** Detailseite öffnen und ihre Daten (neu) lesen. */
    fun openDetail(which: String) {
        nav = nav.go(nav.here.tab, which)
        loadDetail(which)
    }

    // ---- Designs ----
    /** Alle Trainings der letzten Wochen und der Puls von heute, für die Designs. */
    var trainings by mutableStateOf<List<de.healthbuddy.app.analysis.Workout>>(emptyList())
        private set
    var dayPulse by mutableStateOf<List<Pair<Int, Int>>>(emptyList())
        private set
    private var designAt = 0L
    private var designWrites = -1
    /** Mahlzeit, für die die Essensseite eines Designs offen ist. */
    var designMeal by mutableStateOf(HealthConnectManager.guessMealType())

    /** Anderes Design wählen: gilt sofort, Daten bleiben unberührt. */
    fun chooseDesign(d: de.healthbuddy.app.ui.AppDesign) {
        if (d == de.healthbuddy.app.ui.AppTheme.design) return
        prefs.designChoice = d.name
        de.healthbuddy.app.ui.AppTheme.design = d
        openTab(0)
        refresh()
    }

    /** Die Designs zeigen Schlaf und Training schon auf dem Start, deshalb gleich mitlesen. */
    private suspend fun loadForDesign() {
        if (de.healthbuddy.app.ui.AppTheme.design == de.healthbuddy.app.ui.AppDesign.CLASSIC) return
        val now = System.currentTimeMillis()
        if (now - designAt < 5 * 60_000L && designWrites == creditWrites) return
        val gen = creditWrites
        dayPulse = safely(dayPulse) { health.readDayPulse() }
        readReports(sleep = true, sport = true)
        designAt = now
        designWrites = gen
    }

    private suspend fun readReports(sleep: Boolean, sport: Boolean) {
        val age = prefs.age.takeIf { it > 0 } ?: 35
        if (sleep) {
            // Klappt das Lesen einmal nicht, bleibt der letzte Stand stehen
            nights = safely(nights) { health.readAnalysisNights(30) }
            val days = safely(emptyList()) { health.readAnalysisWorkouts(30, details = false) }.map { it.start.toLocalDate() }.toSet()
            sleepReport = de.healthbuddy.app.analysis.SleepAnalysis.analyze(nights, age, days)
        }
        if (sport) {
            // erst die Liste, dann Puls, Strecke und kcal: das braucht pro Training mehrere Abfragen
            if (trainings.isEmpty()) trainings = safely(emptyList()) { health.readAnalysisWorkouts(84, details = false) }
            val workouts = safely(trainings) { health.readAnalysisWorkouts(84) }
            val rest = safely(emptyList()) { health.readRestingSeries(90) }
            val vo2 = safely(emptyList()) { health.readVo2(180) }
            trainings = workouts
            sportReport = if (workouts.isEmpty() && rest.isEmpty()) null
                else de.healthbuddy.app.analysis.SportAnalysis.analyze(workouts, rest, vo2, age, java.time.LocalDate.now())
        }
    }

    // ---- Eigene Angaben zu Trainings ----
    var trainingNotes by mutableStateOf(de.healthbuddy.app.analysis.TrainingNotes.fromJson(prefs.trainingNotes))
        private set

    fun noteTraining(n: de.healthbuddy.app.analysis.TrainingNote) { trainingNotes = trainingNotes.put(n); prefs.trainingNotes = trainingNotes.toJson() }

    /** Strecke und Schwimmstil, die man beim Eintragen gesagt oder getippt hat, für die Seite des Trainings merken. */
    fun noteWorkout(sport: de.healthbuddy.app.sport.Sport, start: java.time.Instant, minutes: Long, d: de.healthbuddy.app.sport.SportDetail) {
        val km = d.distanceKm ?: d.speedKmh?.let { it * minutes / 60 }
        val old = trainingNotes.on(start.toEpochMilli(), sport.name)
        val style = d.stroke?.let { s -> de.healthbuddy.app.analysis.SwimStyle.entries.firstOrNull { it.name == s.name } }
        if (km == null && style == null) return
        noteTraining((old ?: de.healthbuddy.app.analysis.TrainingNote(start.toEpochMilli(), sport.name)).let { it.copy(meters = km?.let { k -> (k * 1000).toInt() }?.takeIf { m -> m > 0 } ?: it.meters, style = style ?: it.style) })
    }

    // ---- Planung ----
    var weekPlan by mutableStateOf(de.healthbuddy.app.plan.WeekPlan.fromJson(prefs.weekPlanJson))
        private set

    fun changePlan(p: de.healthbuddy.app.plan.WeekPlan) {
        val timesChanged = p.bedMin != weekPlan.bedMin
        weekPlan = p
        prefs.weekPlanJson = p.toJson()
        if (timesChanged && prefs.bedReminder) de.healthbuddy.app.plan.BedReminder.schedule(getApplication())
    }

    /** „So gegessen“: eintragen und im Plan abhaken. Rückgängig macht beides ungeschehen. */
    fun eatPlanned(item: de.healthbuddy.app.plan.PlanItem) {
        val f = item.food ?: return
        if (weekPlan.items.none { it.id == item.id && !it.done }) return
        changePlan(weekPlan.done(item.id))
        val time = java.time.Instant.now()
        write {
            try {
                health.addFood(f.name, f.kcal, f.proteinG, f.carbsG, f.fatG, item.meal, time, f.sugarG, f.extra)
            } catch (e: Exception) {
                changePlan(weekPlan.done(item.id, false))
                throw e
            }
            undo = UndoInfo("„${f.name}“ eingetragen") {
                changePlan(weekPlan.done(item.id, false))
                health.readDay().foods.firstOrNull { it.ownEntry && it.name == f.name && kotlin.math.abs(it.time.toEpochMilli() - time.toEpochMilli()) < 2000 }
                    ?.let { health.deleteFood(it.id) }
            }
        }
    }

    var boardText by mutableStateOf(prefs.boardText)
        private set
    fun changeBoard(text: String) { boardText = text; prefs.boardText = text }
    var wheelBoards by mutableStateOf(de.healthbuddy.app.ui.design.Boards.load(prefs.wheelBoards))
        private set
    fun changeWheelBoards(text: String) { wheelBoards = text; prefs.wheelBoards = de.healthbuddy.app.ui.design.Boards.store(text) }

    /** Favoriten auf „Starten“, in der Reihenfolge, in der sie dazukamen. */
    var startStars by mutableStateOf(prefs.startStars.split(',').filter { it.isNotEmpty() })
        private set
    fun toggleStar(key: String) { startStars = if (key in startStars) startStars - key else startStars + key; prefs.startStars = startStars.joinToString(",") }

    /** Neue Maße von heute; wer am selben Tag noch einmal misst, ergänzt oder korrigiert die Messung. */
    fun measureToday(values: Map<de.healthbuddy.app.body.BodyPart, Double>) {
        if (values.isEmpty()) return
        val now = body.lastOrNull { it.date == java.time.LocalDate.now() }
        if (now == null) addBody(values) else updateBody(now, now.values + values)
    }

    fun changeBedReminder(on: Boolean) {
        prefs.bedReminder = on
        if (on) de.healthbuddy.app.plan.BedReminder.schedule(getApplication()) else de.healthbuddy.app.plan.BedReminder.cancel(getApplication())
        settingsVersion++
    }

    // ---- Dehnen ----
    var stretch by mutableStateOf(de.healthbuddy.app.stretch.StretchState.fromJson(prefs.stretch))
        private set
    fun changeStretch(s: de.healthbuddy.app.stretch.StretchState) { stretch = s; prefs.stretch = s.toJson() }

    fun changeStretchReminder(on: Boolean, min: Int) {
        prefs.stretchReminder = on; prefs.stretchReminderMin = min
        de.healthbuddy.app.stretch.StretchReminder.schedule(getApplication())
        settingsVersion++
    }

    /** Gedehnt: merken und als Training eintragen. */
    fun stretched(p: de.healthbuddy.app.stretch.Program, ms: Long) {
        changeStretch(stretch.did(p, java.time.LocalDate.now()))
        val end = java.time.Instant.now()
        trained("dehnen", end.minusMillis(ms), end)
    }

    // ---- Gym ----
    var gym by mutableStateOf(de.healthbuddy.app.gym.GymState.fromJson(prefs.gym))
        private set
    fun changeGym(s: de.healthbuddy.app.gym.GymState) { gym = s; prefs.gym = s.toJson() }

    /** Laufendes Training abschließen: merken und eintragen. Ohne einen Satz bleibt nichts übrig. */
    fun finishGym() {
        val done = gym.run?.takeIf { it.sets.isNotEmpty() }?.session()
        changeGym(gym.finish())
        if (done != null) trained("gym", java.time.Instant.ofEpochMilli(done.start), java.time.Instant.ofEpochMilli(done.end))
    }

    /** EGYM: gelesenes Bildschirmfoto, das noch niemand bestätigt hat. */
    var egym by mutableStateOf(de.healthbuddy.app.ui.design.EgymInput())

    /** Bildschirmfoto der EGYM-App lesen; steht schon eines da, kommen die Geräte dazu. */
    fun readEgym(uri: Uri) {
        if (egym.busy) return
        egym = egym.copy(busy = true, error = null)
        viewModelScope.launch {
            val rows = shotText(uri)
            egym = egym.copy(busy = false)
            if (rows == null) egym = egym.copy(error = "Das Bild konnte nicht geladen werden.") else takeEgym(rows)
        }
    }

    private fun takeEgym(rows: List<de.healthbuddy.app.food.TextRow>) {
        val new = de.healthbuddy.app.gym.EgymReader.read(rows, java.time.LocalDate.now())
        egym = if (new == null) egym.copy(error = "Auf dem Bild ist kein EGYM-Gerät zu erkennen. Nimm die Seite, auf der die Geräte mit Gewicht stehen.") else de.healthbuddy.app.ui.design.EgymInput(egym.scan?.plus(new) ?: new)
    }

    /** Geprüfte Werte übernehmen. Antwort: Beginn des Trainings, 0 beim Krafttest. */
    fun saveEgym(): Long {
        val s = egym.scan?.takeIf { it.ready > 0 } ?: return 0L
        egym = de.healthbuddy.app.ui.design.EgymInput()
        if (s.test) { changeGym(gym.tested(s.rows.mapNotNull { r -> r.kg?.let { de.healthbuddy.app.gym.StrengthTest(s.date, r.lift, it) } })); return 0L }
        val there = gym.egymOn(s.date)
        // Hat die Uhr an dem Tag Kraft aufgezeichnet, gelten ihre Zeiten
        val watch = trainings.firstOrNull { it.strength && it.entry?.ownEntry == false && it.start.toLocalDate() == s.date }?.entry
        val (start, end) = watch?.let { it.start.toEpochMilli() to it.end.toEpochMilli() } ?: s.time(System.currentTimeMillis())
        changeGym(gym.take(s, start, end))
        if (there == null) trained("gym", java.time.Instant.ofEpochMilli(start), java.time.Instant.ofEpochMilli(end))
        return there?.start ?: start
    }

    // ---- Lauf- und Schwimmtrainer ----
    var trainer by mutableStateOf(de.healthbuddy.app.trainer.TrainerState.fromJson(prefs.trainer))
        private set
    fun changeTrainer(s: de.healthbuddy.app.trainer.TrainerState, again: Boolean = false) {
        trainer = s; prefs.trainer = s.toJson(); fillTrainerWeek(again)
    }

    /** Diese und nächste Woche auffüllen; [again]: Offenes neu verteilen. */
    fun fillTrainerWeek(again: Boolean = false) {
        val p = de.healthbuddy.app.trainer.planTrainerWeek(weekPlan, trainer, trainings, java.time.LocalDate.now(), again)
        if (p != weekPlan) changePlan(p)
    }

    /** Selbst mitgezähltes Training eintragen, außer die Uhr hat dieselbe Zeit schon aufgezeichnet. */
    private fun trained(sport: String, start: java.time.Instant, end: java.time.Instant) {
        val s = de.healthbuddy.app.sport.SportCatalog.all.first { it.key == sport }
        val minutes = Math.round(java.time.Duration.between(start, end).toMillis() / 60_000.0).coerceAtLeast(1)
        val kg = weights.lastOrNull()?.kg ?: prefs.startWeightKg.toDouble().takeIf { it > 0 }
        val kcal = kg?.let { de.healthbuddy.app.sport.EnergyCost.estimate(s, de.healthbuddy.app.sport.Intensity.EASY, minutes, it, restKcalPerDay = restKcalPerDay())?.activeKcal }
        write {
            val there = health.readDay(start.atZone(java.time.ZoneId.systemDefault()).toLocalDate()).workouts
            // Hat die Uhr dieselbe Zeit schon geschickt, zählt nur ihre Aufzeichnung
            if (there.none { !it.ownEntry && de.healthbuddy.app.sport.SameWorkout.twice(it.start, it.end, start, end) }) try { health.addWorkout(s.type, minutes, kcal, start) } finally { creditWrites++ }
        }
        weekPlan.sport(start.atZone(java.time.ZoneId.systemDefault()).toLocalDate())?.takeIf { it.sport == sport && !it.done }?.let { changePlan(weekPlan.done(it.id)) }
    }

    /** Der geführte Lauf ist vorbei: merken und eintragen. */
    fun ran(r: de.healthbuddy.app.trainer.LiveRun) {
        if (trainer.runs.any { it.start == r.start }) return
        val start = java.time.Instant.ofEpochMilli(r.start)
        trained("laufen", start, start.plusMillis(r.clock.active))
        changeTrainer(trainer.ran(de.healthbuddy.app.trainer.RunLog(r.start, r.goal, r.step, r.clock.ran, r.clock.enough, easy = r.easy)))
    }

    /** Anleitung für die kostenlose KI steht bei diesem Start noch an. */
    var guideDue by mutableStateOf(false)
        private set
    /** Zählt übernommene Groq-Schlüssel, damit offene Einstellungen sie neu lesen. */
    var groqSaved by mutableStateOf(0)
        private set
    /** Je Start ein Fenster: „Das ist neu“ geht vor, dann kommt die Anleitung beim nächsten Start. */
    fun offerGuide() {
        guideDue = !news.pending && de.healthbuddy.app.ui.guideWanted(prefs.guideHidden, prefs.groqApiKey, prefs.groqAllowed, prefs.geminiApiKey)
    }
    fun showGuide(step: de.healthbuddy.app.ui.GuideStep = de.healthbuddy.app.ui.GuideStep.START) {
        guideDue = false
        window = de.healthbuddy.app.ui.InfoWindow.Guide(step)
    }
    fun parentKey(on: Boolean) { prefs.groqParentKey = on; groqSaved++ }
    /** Geprüften Schlüssel übernehmen; ohne die Auswahl „Groq“ bliebe er unbenutzt. */
    fun useGroq(key: String) {
        prefs.groqApiKey = key
        prefs.aiProvider = AiProvider.GROQ
        groqSaved++
        settingsChanged()
    }

    /** Schwimmen ohne Uhr: Strecke und geschätzte Dauer, zu Ende jetzt. */
    fun swamByHand(meters: Int, minutes: Int) {
        val end = java.time.Instant.now(); val start = end.minusSeconds(minutes * 60L)
        trained("schwimmen", start, end)
        noteTraining(de.healthbuddy.app.analysis.TrainingNote(start.toEpochMilli(), de.healthbuddy.app.sport.SportCatalog.all.first { it.key == "schwimmen" }.name, meters = meters, pool = trainer.pool))
    }

    fun chooseAi(p: AiProvider) { prefs.aiProvider = p; settingsVersion++ }

    private fun loadDetail(page: String) {
        if (de.healthbuddy.app.ui.design.isMindPage(page.removePrefix("d:"))) { loadMind(); return }
        // Seiten der Designs („d:sleep“) haben ihre Daten schon
        if (page.startsWith("d:")) return
        val which = page
        if (which == "recovery" || which == "week" || which == "protein" || which == "coach" || which.startsWith("news")) return
        if (!health.isAvailable) return
        viewModelScope.launch {
            detailLoading = true
            try {
                analysisMissingPermissions = safely(false) { health.missingAnalysisPermissions() }
                readReports(sleep = which == "sleep", sport = which != "sleep")
            } finally {
                detailLoading = false
            }
        }
    }

    /** Schlaf der letzten Nächte in Minuten (neueste zuerst). */
    var sleepNights by mutableStateOf<List<Long>>(emptyList())
        private set
    var recentFoods by mutableStateOf<List<de.healthbuddy.app.food.FoodTemplate>>(emptyList())
        private set
    var yesterdayFoods by mutableStateOf<List<FoodEntry>>(emptyList())
        private set
    init {
        de.healthbuddy.app.food.Portions.loadCustom(prefs.customPieces)
        de.healthbuddy.app.food.Portions.onCustomChanged = { prefs.customPieces = it }
        de.healthbuddy.app.food.Learned.load(prefs.learnedFoods)
        de.healthbuddy.app.food.Learned.onChanged = { prefs.learnedFoods = it }
    }

    var favorites by mutableStateOf(de.healthbuddy.app.food.FoodTemplates.fromJson(prefs.favoritesJson))
        private set
    /** Bedarfs-Fragebogen offen (beim ersten Start automatisch). */
    var planWizardOpen by mutableStateOf(!prefs.planDone)
    /** Mahlzeit, zu der das nächste KI-Ergebnis gehört (null = nach Uhrzeit). */
    var pendingMealType by mutableStateOf<Int?>(null)
    var costs by mutableStateOf(ai.costs.summary(prefs.monthlyLimitUsd.toDouble()))
        private set
    var nanoState by mutableStateOf(NanoState.UNKNOWN)
        private set
    var nanoProgress by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var analysis by mutableStateOf<Analysis>(Analysis.Idle)
        private set
    /** Letzte Löschung, die man rückgängig machen kann. */
    var undo by mutableStateOf<UndoInfo?>(null)
        private set
    /** Sport-Gutschrift je Tag (kcal), für Verlauf und Nachjustieren. */
    /** Tage mit Essens-Einträgen im letzten Jahr (Serie, Wiedereinstieg). */
    var loggedDays by mutableStateOf<Set<java.time.LocalDate>>(emptySet())
        private set
    var creditByDay by mutableStateOf<Map<java.time.LocalDate, Double>>(emptyMap())
        private set
    /** Wird erhöht, wenn Einstellungen geändert wurden, damit die Oberfläche neu liest. */
    var settingsVersion by mutableStateOf(0)
        private set
    /** Wird erhöht, wenn der Plan (Fragebogen, Vorschlag, Gewichts-Neuberechnung) Ziele ändert. */
    var planVersion by mutableStateOf(0)
        private set

    private var refreshJob: kotlinx.coroutines.Job? = null
    private var creditLoadedAt = 0L
    /** Zählt Sport-Änderungen; der Cache gilt nur für den Stand, mit dem er geladen wurde. */
    private var creditWrites = 0
    private var creditGenLoaded = -1
    private var creditPctUsed = -1

    /** Übersicht aller Gesundheitsdaten (Einstellungen). */
    var inventory by mutableStateOf<List<DataStat>?>(null)
        private set
    var inventoryLoading by mutableStateOf(false)
        private set
    var missingReads by mutableStateOf(0)
        private set

    fun loadInventory() {
        if (!health.isAvailable || inventoryLoading) return
        viewModelScope.launch {
            inventoryLoading = true
            try {
                missingReads = safely(0) { health.missingReadPermissions() }
                inventory = safely(inventory ?: emptyList()) { health.inventory() }
            } finally {
                inventoryLoading = false
            }
        }
    }

    /** „Neu laden“: fehlende Rechte (Gesamt-kcal, Strecke) einmal anfragen, dann alles neu lesen. */
    fun resync(requestPermissions: () -> Unit) {
        viewModelScope.launch {
            if (health.isAvailable && safely(false) { health.missingWorkoutPermissions() } && !prefs.askedWorkoutPerms) {
                prefs.askedWorkoutPerms = true
                requestPermissions()
            }
            readinessAt = 0L
            designAt = 0L
            refresh()
        }
    }

    fun refresh() {
        refreshCosts()
        viewModelScope.launch { nanoState = ai.nano.state() }
        if (!health.isAvailable) return
        // nur ein Lesedurchlauf gleichzeitig, der neueste gewinnt
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            loading = true
            try {
                hasPermissions = health.hasAllPermissions()
                if (hasPermissions) {
                    continueImport()
                    weights = safely(weights) { health.readWeights() }
                    weightsLoaded = true
                    health.weightKg = weights.lastOrNull()?.kg ?: prefs.startWeightKg.toDouble().takeIf { it > 0 } ?: 75.0
                    health.restKcalPerDay = restKcalPerDay()
                    summary = health.readDay()
                    waterOwnMl = de.healthbuddy.app.analysis.Hydration.parse(prefs.waterLog)[java.time.LocalDate.now()] ?: 0
                    waterOtherMl = safely(0) { health.readHydrationMl() }
                    summaryLoaded = true
                    // Startgewicht für Meilensteine merken, sobald es den ersten Wert gibt
                    if (prefs.planDone && prefs.startWeightKg <= 0f) weights.firstOrNull()?.let { prefs.startWeightKg = it.kg.toFloat() }
                    history = health.readDailyTotals(28)
                    strengthWeek = safely(0) { health.countStrengthThisWeek() }
                    enduranceWeek = safely(0) { health.enduranceMinutesThisWeek() }
                    sleepNights = safely(emptyList()) { health.readSleepNights(3) }
                    loadReadiness()
                    loadDishes()
                    yesterdayFoods = safely(emptyList()) { health.readFoodsOn(java.time.LocalDate.now().minusDays(1)) }
                    loggedDays = safely(history.filter { it.eatenKcal > 0 }.map { it.date }.toSet()) { health.readLoggedDays(400) }
                    // viele Einzelabfragen: nur neu lesen, wenn Sport geändert wurde oder es älter als 10 min ist
                    val now = System.currentTimeMillis()
                    val gen = creditWrites
                    val pct = prefs.sportCreditPct
                    if (gen != creditGenLoaded || now - creditLoadedAt > 10 * 60_000 || creditPctUsed != pct) {
                        val loaded = safely<Map<java.time.LocalDate, Double>?>(null) {
                            health.workoutKcalByDay(28).mapValues { it.value * pct / 100.0 }
                        }
                        kotlinx.coroutines.yield() // abgebrochen? dann keinen halben Stand merken
                        if (loaded != null) {
                            creditByDay = loaded
                            creditLoadedAt = now
                            creditGenLoaded = gen
                            creditPctUsed = pct
                        }
                    }
                    kotlinx.coroutines.yield() // abgebrochen? dann hier aufhören
                    computeTrend()
                    maybeRecalcForWeight()
                    // Vorschlag nur mit gelesener Sport-Gutschrift, sonst wäre er zu hoch
                    if (creditGenLoaded >= 0 && creditPctUsed == prefs.sportCreditPct) maybeAdjustPlan()
                    loadForDesign()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.toString()
            } finally {
                loading = false
            }
        }
    }

    /** Wie runCatching, lässt aber das Abbrechen (CancellationException) durch. */
    private inline fun <T> safely(default: T, block: () -> T): T =
        try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { default }

    fun refreshCosts() {
        costs = ai.costs.summary(prefs.monthlyLimitUsd.toDouble())
    }

    fun settingsChanged() {
        settingsVersion++
        refresh()
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                writes++
                refresh()
            } catch (e: Exception) {
                // Fehler bleibt sichtbar, bis man ihn bestätigt
                error = "Speichern fehlgeschlagen: " + (e.message ?: e.toString())
            }
        }
    }

    fun addFood(name: String, kcal: Double) = write { health.addFood(name, kcal) }

    /** Essen mit allen Angaben speichern; mit [replaceId] wird ein Eintrag ersetzt (Bearbeiten). */
    fun saveFood(e: FoodEntry, replaceId: String? = null) = write {
        // bearbeitet heißt: angeschaut, also aus dem Abend-Rückblick nehmen
        if (replaceId != null) summary.foods.firstOrNull { it.id == replaceId }?.let { confirmReview(it) }
        health.addFood(e.name, e.kcal, e.proteinG, e.carbsG, e.fatG, e.mealType, e.time, e.sugarG, e.extra)
        if (replaceId != null) health.deleteFood(replaceId)
    }

    /** Ein Favorit oder zuletzt gegessenes Essen mit einem Tipp eintragen. */
    fun addTemplate(t: de.healthbuddy.app.food.FoodTemplate, mealType: Int?) = write {
        health.addFood(t.name, t.kcal, t.proteinG, t.carbsG, t.fatG, mealType ?: HealthConnectManager.guessMealType(), sugarG = t.sugarG, extra = t.extra)
    }

    // ---- Für welchen Tag wird eingetragen? ----
    private var chosenDay by mutableStateOf<java.time.LocalDate?>(null)
    /** Tag für alles aus den Eintragen-Fenstern; liegt schon etwas im Korb, gilt dessen Tag. */
    val entryDay: java.time.LocalDate
        get() = if (!basket.isEmpty) de.healthbuddy.app.food.EntryDay.of(basket.at) else chosenDay ?: java.time.LocalDate.now()

    /** Tag wählen, auch für schon Gesammeltes. Kommende Tage gibt es nicht. */
    fun chooseDay(day: java.time.LocalDate) {
        val today = java.time.LocalDate.now()
        val to = minOf(day, today)
        val from = entryDay
        chosenDay = to.takeIf { it != today }
        if (!basket.isEmpty && to != from) {
            val at = when {
                to == today -> java.time.Instant.now()
                from == today -> de.healthbuddy.app.food.EntryDay.usual(to, basket.meal)
                else -> de.healthbuddy.app.food.EntryDay.at(to, java.time.Instant.ofEpochMilli(basket.at).atZone(java.time.ZoneId.systemDefault()).toLocalTime())
            }
            changeBasket(basket.copy(at = at.toEpochMilli()))
        }
        if (to != today) { needDay(to); needDay(to.minusDays(1)) }
    }

    /** Eintragen verlassen: das nächste Fenster beginnt wieder bei heute. */
    fun endEntry() { chosenDay = null }

    /** Sagen, Foto oder Scan ohne offene Mahlzeit: gehört zu heute. */
    fun forgetMeal() { pendingMealType = null; chosenDay = null }

    /** Essen des Tages davor, für „Wie gestern“. */
    val beforeFoods: List<FoodEntry>
        get() = entryDay.let { if (it == java.time.LocalDate.now()) yesterdayFoods else dayCache[it.minusDays(1)]?.foods.orEmpty() }

    /** Tag und Mahlzeit, die im gesprochenen Satz vorkamen. */
    private var saidDay by mutableStateOf<java.time.LocalDate?>(null)
    private var saidMeal: Int? = null
    /** Vorauswahl im Fenster „Soll ich das eintragen?“. */
    val analysisDay: java.time.LocalDate get() = saidDay ?: if (pendingMealType != null) entryDay else java.time.LocalDate.now()
    val analysisMeal: Int? get() = saidMeal ?: pendingMealType

    /** Sport-Fenster für einen bestimmten Tag. */
    var sportDay by mutableStateOf<java.time.LocalDate?>(null)

    // ---- Mehrere Sachen sammeln, am Ende einmal bestätigen ----
    /** Mahlzeit, für die das Eintragen-Fenster offen ist. */
    var quickMeal by mutableStateOf<Int?>(null)
    /** Prüfseite „Passt alles so?“ offen. */
    var basketOpen by mutableStateOf(false)
    /** Gesammelt, aber noch nicht eingetragen. Übersteht auch einen Neustart der App. */
    var basket by mutableStateOf(de.healthbuddy.app.food.Basket.fromJson(prefs.basketJson))
        private set

    fun changeBasket(next: de.healthbuddy.app.food.Basket) {
        val today = java.time.LocalDate.now()
        val day = chosenDay
        val old = entryDay
        // Das Erste für einen vergangenen Tag bekommt die übliche Uhrzeit der Mahlzeit
        val b = if (basket.isEmpty && !next.isEmpty && day != null && de.healthbuddy.app.food.EntryDay.of(next.at) == today)
            next.copy(at = de.healthbuddy.app.food.EntryDay.usual(day, next.meal).toEpochMilli()) else next
        if (b.isEmpty && !basket.isEmpty) chosenDay = old.takeIf { it != today }
        basket = b
        prefs.basketJson = if (b.isEmpty) "" else b.toJson()
        if (b.isEmpty && basketOpen) { basketOpen = false; quickMeal = b.meal.takeIf { it != 0 } }
    }

    /** Eintragen-Fenster öffnen; liegt noch etwas für eine andere Mahlzeit da, zuerst das zeigen. */
    fun openQuickAdd(meal: Int, day: java.time.LocalDate = java.time.LocalDate.now()) {
        if (!basket.isEmpty && (basket.meal != meal || entryDay != day)) basketOpen = true else { chooseDay(day); quickMeal = meal }
    }

    /** Etwas dazulegen und zurück ins Eintragen-Fenster, bereit für das Nächste. */
    fun collect(foods: List<de.healthbuddy.app.food.FoodTemplate>, meal: Int?, guessed: Boolean = false) =
        collectItems(foods.map { de.healthbuddy.app.food.BasketItem(it, guessed) }, meal)

    private fun collectItems(items: List<de.healthbuddy.app.food.BasketItem>, meal: Int?) {
        changeBasket(basket.add(items, meal ?: HealthConnectManager.guessMealType()))
        quickMeal = basket.meal
    }

    /** Zählt, was aus einem Fenster auf die Essensseite kommt; sie zeigt dann dessen Menge oder ([foodMore]) die Auswahl. */
    var foodStep by mutableStateOf(0)
        private set
    var foodMore by mutableStateOf(false)

    /** Essen, das auf der Essensseite gerade von Hand eingetragen wird. */
    internal var hand by mutableStateOf<de.healthbuddy.app.ui.design.HandDraft?>(null)

    /** Auf der Essensseite das zuletzt Dazugelegte zeigen. */
    fun showLast() { foodMore = false; foodStep++ }

    /** Dazulegen und auf der Essensseite die Menge einstellen; mit [more] gleich das Nächste aussuchen. */
    fun collectToPage(food: de.healthbuddy.app.food.FoodTemplate, meal: Int?, more: Boolean = false) {
        hand = null
        collect(listOf(food), meal)
        foodMore = more
        foodStep++
    }

    /** Eigenes Lebensmittel: ohne Zwischenfenster zur Menge, beginnend mit der letzten oder der von der Packung. */
    fun ownToPage(f: de.healthbuddy.app.food.OwnFood, meal: Int?) {
        viewModelScope.launch {
            val usual = f.code.takeIf { it.isNotBlank() }?.let { c -> withContext(Dispatchers.Default) { market.products?.byCode(c)?.usualG } }
            collectToPage(de.healthbuddy.app.food.QuickLine.start(f.name, f.per100, favorites + de.healthbuddy.app.food.Dishes.find(dishes, "", de.healthbuddy.app.food.Dishes.Sort.OFTEN).map { it.food }, usual), meal)
        }
    }

    /** Nach dem Abbrechen: zurück zum Gesammelten, sonst ist es aus dem Blick. */
    fun backToBasket() { if (!basket.isEmpty) quickMeal = basket.meal }

    /** Sagen, Foto und Barcode aus dem Eintragen-Fenster gehören zum Gesammelten. */
    val collecting: Boolean get() = pendingMealType != null && (!basket.isEmpty || detail == "d:food" || detail == "d:other")

    /** Auf einer Essensseite gewählte Supermarkt-Produkte, bis alles eingetragen ist. */
    val pickedProducts = androidx.compose.runtime.mutableStateListOf<de.healthbuddy.app.food.Product>()
    fun pickProduct(p: de.healthbuddy.app.food.Product) { pickedProducts += p }

    fun discardBasket() {
        pickedProducts.clear()
        changeBasket(de.healthbuddy.app.food.Basket())
        chosenDay = null
        basketOpen = false
    }

    /** Alles Gesammelte auf einmal eintragen. */
    fun saveBasket() {
        val b = basket
        if (b.isEmpty) return
        // Produkte aus dem Supermarkt merken: beim nächsten Tippen stehen sie ganz oben
        de.healthbuddy.app.food.OwnFoods.fromPicked(ownFoods, pickedProducts, b.items.map { de.healthbuddy.app.food.OwnFoods.key(it.food.key) }.toSet(), System.currentTimeMillis()).forEach { saveOwnFood(it) }
        discardBasket() // gleich leeren, damit ein zweiter Tipp nichts doppelt einträgt
        write {
            try {
                health.addFoods(b.entries())
            } catch (e: Exception) {
                changeBasket(b.copy(items = b.items + basket.items)) // nichts verlieren
                throw e
            }
            b.entries().forEachIndexed { i, f -> if (b.items[i].guessed) addReview(f.name, f.time) }
        }
    }

    // ---- Meine Gerichte ----
    /** Alle je eingetragenen Gerichte, auch ausgeblendete. */
    var dishes by mutableStateOf(de.healthbuddy.app.food.Dishes.fromJson(prefs.dishesJson))
        private set

    private fun storeDishes(list: List<de.healthbuddy.app.food.Dish>) {
        if (list == dishes) return
        dishes = list
        prefs.dishesJson = de.healthbuddy.app.food.Dishes.toJson(list)
    }

    /** Aus der Liste nehmen; das Tagebuch bleibt, wie es ist. */
    fun forgetDish(t: de.healthbuddy.app.food.FoodTemplate) {
        storeDishes(de.healthbuddy.app.food.Dishes.forget(dishes, t.key))
        if (favorites.any { it.key == t.key }) toggleFavorite(t)
        recentFoods = recentFoods.filterNot { it.key == t.key }
    }

    /** Neue Einträge in „Meine Gerichte“ und „zuletzt gegessen“ übernehmen; beim ersten Mal das ganze Tagebuch. */
    private suspend fun loadDishes() {
        val all = !prefs.dishesScanned
        val foods = safely<List<FoodEntry>?>(null) { health.readRecentFoods(if (all) 730 else 21) } ?: return
        storeDishes(de.healthbuddy.app.food.Dishes.merge(dishes, foods))
        if (all) prefs.dishesScanned = true
        val since = java.time.Instant.now().minus(java.time.Duration.ofDays(21))
        val hidden = dishes.filter { it.hidden }.map { it.key }.toSet()
        recentFoods = de.healthbuddy.app.food.FoodTemplates.recent(foods.filter { it.time.isAfter(since) }).filter { it.key !in hidden }
    }

    fun toggleFavorite(t: de.healthbuddy.app.food.FoodTemplate) {
        favorites = de.healthbuddy.app.food.FoodTemplates.toggle(favorites, t)
        prefs.favoritesJson = de.healthbuddy.app.food.FoodTemplates.toJson(favorites)
    }

    fun addWorkout(type: Int, minutes: Long, kcal: Double?, start: java.time.Instant? = null) = write {
        try {
            if (start != null) health.addWorkout(type, minutes, kcal?.takeUnless { measuredBy(start, minutes) }, start) else health.addWorkout(type, minutes, kcal)
        } finally {
            creditWrites++
        }
    }

    /** Hat an einem vergangenen Tag schon ein Gerät diese Zeit gemessen? Dann keine zweiten kcal schreiben. */
    private suspend fun measuredBy(start: java.time.Instant, minutes: Long): Boolean {
        val day = start.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        if (day == java.time.LocalDate.now()) return false
        val end = start.plusSeconds(minutes * 60)
        return de.healthbuddy.app.sport.SameWorkout.overlap(loadDay(day)?.workouts.orEmpty(), start, end) != null
    }

    /** Eigener Ruheumsatz (Mifflin-St Jeor) für Sport-kcal; null, wenn das Profil fehlt oder unter 18. */
    fun restKcalPerDay(): Double? {
        val kg = weights.lastOrNull()?.kg ?: prefs.startWeightKg.toDouble().takeIf { it > 0 } ?: return null
        if (prefs.age < 18 || prefs.heightCm <= 0) return null
        return de.healthbuddy.app.goal.EnergyCalc.mifflin(prefs.sex, prefs.age, prefs.heightCm.toDouble(), kg)
    }

    // ---- Bedarf ----
    fun savePlan(input: de.healthbuddy.app.goal.PlanInput, plan: de.healthbuddy.app.goal.EnergyPlan) {
        prefs.applyPlan(input, plan)
        planWizardOpen = false
        planVersion++
        settingsChanged()
    }

    fun adjustSeen() { prefs.adjustSeen = true; settingsVersion++ }

    /** Vorgeschlagenes Tagesziel übernehmen. */
    fun acceptAdjust() {
        // nur übernehmen, wenn das Ziel seitdem nicht von Hand geändert wurde; nie unter die Untergrenze
        val p = prefs.pendingAdjustKcal
        if (p > 0 && (prefs.pendingAdjustBase == 0 || prefs.pendingAdjustBase == prefs.dailyKcalGoal)) {
            prefs.dailyKcalGoal = maxOf(p, prefs.planFloorKcal)
        }
        prefs.pendingAdjustKcal = 0
        planVersion++
        prefs.adjustSeen = true
        settingsVersion++
    }

    /** Bisheriges Tagesziel behalten; in 2 Wochen wird wieder geprüft. */
    fun keepGoal() {
        prefs.pendingAdjustKcal = 0
        prefs.adjustSeen = true
        settingsVersion++
    }

    /** Nach 5 kg Veränderung Eiweiß und Untergrenze an das neue Gewicht anpassen. */
    private fun maybeRecalcForWeight() {
        if (!prefs.planDone) return
        val kg = weights.lastOrNull()?.kg ?: return
        val base = prefs.planWeightKg
        if (base <= 0f) { prefs.planWeightKg = kg.toFloat(); return }
        if (kotlin.math.abs(kg - base) < 5.0) return
        val r = de.healthbuddy.app.goal.EnergyCalc.compute(prefs.planInput(kg))
        if (r is de.healthbuddy.app.goal.PlanResult.Ok) {
            prefs.planProteinG = r.plan.proteinG
            prefs.planFloorKcal = r.plan.floorKcal
            if (prefs.dailyKcalGoal < r.plan.floorKcal) prefs.dailyKcalGoal = r.plan.floorKcal
            planVersion++
        }
        prefs.planWeightKg = kg.toFloat()
        settingsVersion++
    }

    /** Alle 2 Wochen den Bedarf mit den echten Daten prüfen und ein neues Ziel vorschlagen. */
    private suspend fun maybeAdjustPlan() {
        if (!prefs.planDone) return
        val last = runCatching { java.time.LocalDate.parse(prefs.lastAdjustDate) }.getOrNull()
        val today = java.time.LocalDate.now()
        if (last != null && last.plusDays(14).isAfter(today)) return
        val intake = history.associate { it.date to it.eatenKcal }
        val w = weights.map { it.time.atZone(java.time.ZoneId.systemDefault()).toLocalDate() to it.kg }
        // Ziel erreicht: kein Defizit/Überschuss mehr einplanen, nur noch halten
        val latest = weights.lastOrNull()?.kg
        val target = prefs.targetWeightKg.toDouble()
        val reached = latest != null && target > 0 && when (prefs.direction) {
            de.healthbuddy.app.goal.GoalDirection.LOSE -> latest <= target
            de.healthbuddy.app.goal.GoalDirection.GAIN -> latest >= target
            de.healthbuddy.app.goal.GoalDirection.HOLD -> false
        }
        val planned = if (reached) 0 else prefs.planAdjustment
        val adj = de.healthbuddy.app.goal.AdaptiveTdee.evaluate(intake, w, prefs.dailyKcalGoal, planned, prefs.planFloorKcal, today, creditByDay)
            ?: return
        prefs.lastAdjustDate = today.toString()
        prefs.lastAdjustText = adj.reason
        prefs.pendingAdjustKcal = adj.newKcal
        prefs.pendingAdjustBase = prefs.dailyKcalGoal
        prefs.adjustSeen = false
        settingsVersion++
    }

    /** Persönliches Schrittziel: eigener 14-Tage-Schnitt + 1.000, gedeckelt nach Alter. */
    val effectiveStepGoal: Int
        get() {
            if (!prefs.stepGoalAuto) return prefs.stepGoal
            val days = history.takeLast(15).dropLast(1).filter { it.steps > 500 }
            if (days.size < 5) return prefs.stepGoal
            val cap = if (prefs.age >= 60) 8000 else 10000
            val avg = days.map { it.steps }.average()
            return (((avg + 1000) / 500).toInt() * 500).coerceIn(3000, cap)
        }
    fun addWeight(kg: Double) = write { health.addWeight(kg) }
    fun deleteFood(f: FoodEntry) = write {
        health.deleteFood(f.id)
        undo = UndoInfo("„${f.name}“ gelöscht") {
            health.addFood(f.name, f.kcal, f.proteinG, f.carbsG, f.fatG, f.mealType, f.time, f.sugarG, f.extra)
        }
    }
    fun deleteWorkout(w: WorkoutEntry) = write {
        val ownKcal = try {
            health.deleteWorkout(w.id, w.clientRecordId, w.start, w.end)
        } finally {
            creditWrites++
        }
        val minutes = java.time.Duration.between(w.start, w.end).toMinutes()
        undo = UndoInfo("„${w.title}“ gelöscht") {
            health.addWorkout(w.exerciseType, minutes, ownKcal, w.start)
        }
        if (detail == "sport") loadDetail("sport")
    }
    fun undoLast() {
        val u = undo ?: return
        undo = null
        write {
            try { u.restore() } finally { creditWrites++ }
            if (detail == "sport") loadDetail("sport")
        }
    }
    fun dismissUndo() { undo = null }
    fun clearError() { error = null }

    /** Kleiner Schritt des Tages und Meilensteine (ändern nur Einstellungen). */
    fun stepDone() { prefs.stepDoneDate = java.time.LocalDate.now().toString(); settingsVersion++ }
    fun otherStep() { prefs.stepShift = prefs.stepShift + 1; prefs.stepDoneDate = ""; settingsVersion++ }
    fun celebrated(kg: Int) { prefs.celebratedKg = kg; settingsVersion++ }

    fun addBody(values: Map<de.healthbuddy.app.body.BodyPart, Double>) {
        bodyStore.add(java.time.LocalDate.now(), values)
        body = bodyStore.all()
    }

    /** Eine Messung korrigieren (gleicher Tag, neue Werte). */
    fun updateBody(m: de.healthbuddy.app.body.BodyMeasurement, values: Map<de.healthbuddy.app.body.BodyPart, Double>) {
        bodyStore.update(m.copy(values = values))
        body = bodyStore.all()
    }

    fun deleteBody(id: Long) {
        val m = body.firstOrNull { it.id == id }
        bodyStore.delete(id)
        body = bodyStore.all()
        if (m != null) undo = UndoInfo("Messung vom ${m.date.dayOfMonth}.${m.date.monthValue}. gelöscht") {
            bodyStore.restore(m)
            body = bodyStore.all()
        }
    }

    /** Speichert eine (ggf. bearbeitete) KI-Erkennung als eine Mahlzeit. */
    fun saveAnalysis(
        a: FoodAnalysis,
        meal: Int = pendingMealType ?: HealthConnectManager.guessMealType(),
        time: java.time.Instant = java.time.Instant.now(),
    ) {
        rememberScan(a)
        val toBasket = collecting
        analysis = Analysis.Idle
        pendingMealType = null
        saidDay = null; saidMeal = null
        if (!toBasket) chosenDay = null
        // Jedes Lebensmittel als eigener Eintrag, damit es später einzeln bearbeitet werden kann.
        val items = a.items.filter { it.name.isNotBlank() }
        if (toBasket) {
            // es liegt schon etwas da: dazulegen, eingetragen wird am Ende alles zusammen
            collectItems(
                if (items.isEmpty()) listOf(de.healthbuddy.app.food.BasketItem(de.healthbuddy.app.food.FoodTemplate(a.title, a.totalKcal, a.totalProtein, a.totalCarbs, a.totalFat, sugarG = a.totalSugar)))
                else items.map {
                    de.healthbuddy.app.food.BasketItem(
                        de.healthbuddy.app.food.FoodTemplate(savedName(it), it.kcal, it.proteinG, it.carbsG, it.fatG, sugarG = it.sugarG), guessed = it.ref == null,
                    )
                },
                meal,
            )
            return
        }
        // reine KI-Schätzungen abends zum Bestätigen anbieten
        items.forEachIndexed { i, it -> if (it.ref == null) addReview(savedName(it), time.plusMillis(i.toLong())) }
        write {
            if (items.isEmpty()) {
                health.addFood(a.title, a.totalKcal, a.totalProtein, a.totalCarbs, a.totalFat, meal, time, a.totalSugar)
            } else {
                items.forEachIndexed { i, it ->
                    health.addFood(
                        name = savedName(it),
                        kcal = it.kcal,
                        proteinG = it.proteinG.takeIf { p -> p > 0 },
                        carbsG = it.carbsG.takeIf { c -> c > 0 },
                        fatG = it.fatG.takeIf { f -> f > 0 },
                        sugarG = it.sugarG,
                        mealType = meal,
                        // 1 ms Abstand hält die Reihenfolge stabil
                        time = time.plusMillis(i.toLong()),
                    )
                }
            }
        }
    }

    /** Menge mit richtiger Einheit im Namen: „Milchshake, 300 ml“, „Cheeseburger, 200 g“. */
    private fun savedName(it: de.healthbuddy.app.ai.FoodItem) = it.name.trim().let { n ->
        if (it.grams >= 1) "$n, ${Math.round(it.grams)} ${de.healthbuddy.app.food.Units.short(n)}" else n
    }

    // ---- Abendlicher Rückblick: KI-geschätzte Einträge kurz bestätigen ----
    private data class ReviewKey(val name: String, val time: Long)
    private var reviewKeys by mutableStateOf(loadReview())

    private fun loadReview(): List<ReviewKey> = runCatching {
        val arr = org.json.JSONArray(prefs.toReview.ifBlank { "[]" })
        val cutoff = System.currentTimeMillis() - 3 * 86_400_000L
        (0 until arr.length()).map { arr.getJSONObject(it) }.map { ReviewKey(it.getString("n"), it.getLong("t")) }.filter { it.time > cutoff }
    }.getOrDefault(emptyList())

    private fun storeReview(list: List<ReviewKey>) {
        reviewKeys = list
        prefs.toReview = org.json.JSONArray(list.map { org.json.JSONObject().put("n", it.name).put("t", it.time) }).toString()
    }

    private fun addReview(name: String, time: java.time.Instant) = storeReview(reviewKeys + ReviewKey(name, time.toEpochMilli()))

    /** Heutige Einträge, die nur die KI geschätzt hat und die noch niemand bestätigt hat. */
    val toReview: List<FoodEntry>
        get() = summary.foods.filter { f -> reviewKeys.any { it.name == f.name && kotlin.math.abs(it.time - f.time.toEpochMilli()) < 2000 } }

    fun confirmReview(f: FoodEntry) =
        storeReview(reviewKeys.filterNot { it.name == f.name && kotlin.math.abs(it.time - f.time.toEpochMilli()) < 2000 })

    fun dismissAnalysis() {
        if (!collecting) chosenDay = null
        analysis = Analysis.Idle; pendingMealType = null; saidDay = null; saidMeal = null
    }

    /** Aus der Spracheingabe erkannter Sport; öffnet den Sport-Dialog vorausgefüllt. */
    var spokenSport by mutableStateOf<de.healthbuddy.app.sport.SpokenSport?>(null)

    fun analyzeText(text: String, fromVoice: Boolean, ignoreLimit: Boolean = false) {
        val said = de.healthbuddy.app.food.EntryDay.said(text)
        saidDay = said
        saidMeal = said?.let { de.healthbuddy.app.food.EntryDay.saidMeal(text) }
        // auf der Essensseite wechselt sie gleich mit; schon Gesammeltes bleibt, wo es ist
        // Sport gehört nicht zum Essen: „gestern 1 Stunde Schwimmen“ lässt die Seite bei ihrem Tag
        if (said != null && collecting && basket.isEmpty && de.healthbuddy.app.sport.SportSpeech.detect(text) == null) chooseDay(said)
        // „Frühstück wie gestern“: ohne KI, zum Bestätigen im gleichen Dialog
        de.healthbuddy.app.food.Yesterday.request(text)?.let { ask ->
            val m = ask.meal ?: pendingMealType ?: HealthConnectManager.guessMealType()
            val a = de.healthbuddy.app.food.Yesterday.analysis(yesterdayFoods, m)
            if (a == null) {
                analysis = Analysis.Failed("Gestern gab es zu dieser Mahlzeit keinen Eintrag. Sag einfach, was du gegessen hast.", false, null)
            } else {
                pendingMealType = m
                analysis = Analysis.Result(a, fromVoice, null)
            }
            return
        }
        // „eine Portion Chili“: eigenes Rezept mit exakten Werten, ohne KI
        de.healthbuddy.app.food.Recipes.match(text, recipes)?.let { (r, n) ->
            val t = r.template(n)
            analysis = Analysis.Result(
                FoodAnalysis(true, t.name, listOf(de.healthbuddy.app.ai.FoodItem(t.name, 0.0, t.kcal, t.proteinG, t.carbsG, t.fatG, ref = de.healthbuddy.app.food.Recipes.REF, sugarG = t.sugarG)), "Dein Rezept „${r.name}“"),
                fromVoice, null,
            )
            return
        }
        // Sport erkennen wir lokal und ohne KI („30 Minuten geschwommen“)
        de.healthbuddy.app.sport.SportSpeech.detect(text)?.let {
            spokenSport = it.copy(day = analysisDay)
            pendingMealType = null
            saidDay = null; saidMeal = null
            return
        }
        analysis = Analysis.Running("Ich schätze „$text“ …", spoken = text)
        viewModelScope.launch {
            analysis = try {
                Analysis.Result(ai.analyzeText(text, ignoreLimit), fromVoice, null)
            } catch (e: Exception) {
                failure(e) { analyzeText(text, fromVoice, ignoreLimit = true) }
            }
            refreshCosts()
        }
    }

    // ---- Rezept aus dem Kochbuch ----
    /** Gelesenes Rezept, das auf die Bestätigung wartet. Gespeichert wird erst mit [saveCook]. */
    var cook by mutableStateOf<de.healthbuddy.app.food.CookDraft?>(null)

    /** Link aus QR-Code, Webseite oder anderer App: nur lesen und zeigen, nie speichern. */
    fun openCook(link: String, meal: Int? = null, day: java.time.LocalDate = java.time.LocalDate.now()) {
        pendingMealType = null
        when (val r = de.healthbuddy.app.food.CookLink.parse(link)) {
            is de.healthbuddy.app.food.CookLink.Result.Bad -> window = de.healthbuddy.app.ui.InfoWindow.Explain("📖", r.title, r.message)
            is de.healthbuddy.app.food.CookLink.Result.Ok -> {
                needDay(day)
                showCook(de.healthbuddy.app.food.CookDraft(r.meal, meal ?: HealthConnectManager.guessMealType(), day))
            }
        }
    }

    private fun showCook(d: de.healthbuddy.app.food.CookDraft) {
        cook = d
        // die Designs haben dafür eine eigene Seite, das bisherige ein Fenster
        if (de.healthbuddy.app.ui.AppTheme.design != de.healthbuddy.app.ui.AppDesign.CLASSIC) openDetail("d:cook")
    }

    /** Abgebrochen: zurück, wo man war; auf der Essensseite gilt wieder der gewählte Tag. */
    fun closeCook() {
        val d = cook
        cook = null
        if (detail == "d:cook") back()
        if (d != null && detail == "d:food" && basket.isEmpty) chooseDay(d.day)
    }

    /** Der Haken: jetzt erst eintragen. */
    fun saveCook() {
        val d = cook ?: return
        val now = java.time.LocalDate.now()
        val time = if (d.day == now) java.time.Instant.now() else de.healthbuddy.app.food.EntryDay.usual(d.day, d.mealType)
        val e = d.meal(de.healthbuddy.app.ui.parseKcal(d.typedKcal)).entry(d.amount, d.mealType, time) ?: return
        cook = null // gleich leeren, damit ein zweiter Tipp nichts doppelt einträgt
        if (detail == "d:cook") back()
        if ((detail == "d:food" || detail == "d:other") && basket.isEmpty) back()
        write {
            try {
                health.addFoods(listOf(e))
            } catch (x: Exception) {
                if (cook == null) showCook(d) // nichts verlieren
                throw x
            }
            undo = UndoInfo("„${e.name}“ eingetragen") {
                health.readDay(d.day).foods.firstOrNull { it.ownEntry && it.name == e.name && kotlin.math.abs(it.time.toEpochMilli() - e.time.toEpochMilli()) < 2000 }
                    ?.let { health.deleteFood(it.id) }
            }
        }
    }

    /** Barcode gescannt: erst die eigenen Lebensmittel, dann Open Food Facts; ohne Schätzung. */
    fun scanned(code: String) {
        if (de.healthbuddy.app.food.CookLink.isLink(code)) {
            val day = if (pendingMealType != null) entryDay else java.time.LocalDate.now()
            openCook(code, pendingMealType, day)
            return
        }
        // Der Scanner liest auch QR-Codes: Nur Ziffern können ein Produkt sein
        if (!code.trim().matches(Regex("[0-9]{6,14}"))) {
            pendingMealType = null
            window = de.healthbuddy.app.ui.InfoWindow.Explain("📷", "Diesen Code kenne ich nicht", "Ich lese Barcodes von Packungen und die Rezept-Codes aus dem Kochbuch. Dieser QR-Code gehört zu keinem von beiden.")
            return
        }
        val own = de.healthbuddy.app.food.OwnFoods.byCode(ownFoods, code)
        if (own != null) { label = LabelState.Idle; chosenOwn = own; return }
        label = LabelState.Idle
        analysis = Analysis.Running("Ich suche den Barcode $code …")
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { de.healthbuddy.app.ai.OpenFoodFacts.byBarcode(code) }
            analysis = Analysis.Idle
            when (r) {
                is de.healthbuddy.app.ai.OpenFoodFacts.Lookup.Found ->
                    if (r.complete) takeProduct(r.item, code)
                    else label = LabelState.Missing(
                        LabelState.Why.INCOMPLETE, code, item = r.item,
                        message = "Die Datenbank kennt das Produkt, aber nicht alle Nährwerte. Fotografiere einmal die Nährwerttabelle, dann stimmt alles.",
                    )
                de.healthbuddy.app.ai.OpenFoodFacts.Lookup.Unknown -> label = LabelState.Missing(LabelState.Why.UNKNOWN, code)
                de.healthbuddy.app.ai.OpenFoodFacts.Lookup.Offline -> label = LabelState.Missing(
                    LabelState.Why.OFFLINE, code,
                    message = "Ich konnte den Barcode gerade nicht nachschlagen. Du kannst trotzdem die Nährwerttabelle fotografieren.",
                )
            }
        }
    }

    /** Gescanntes Produkt, das gerade im Dialog steht. */
    private var scannedProduct: Pair<de.healthbuddy.app.ai.FoodItem, String>? = null

    /** Bestätigtes Produkt zu „Meine Lebensmittel“ legen: steht in der Suche oben und braucht beim nächsten Scan kein Netz. */
    private fun rememberScan(a: FoodAnalysis) {
        val (before, code) = scannedProduct?.takeIf { a.source.startsWith("Barcode ${it.second} ") } ?: return
        scannedProduct = null
        fun per100(i: de.healthbuddy.app.ai.FoodItem) = if (i.grams > 0) i.kcal / i.grams * 100 else 0.0
        val item = a.items.firstOrNull { it.ref == before.ref }
            // umbenannt, aber noch dasselbe Produkt; etwas ganz anderes bekommt den Barcode nicht
            ?: a.items.singleOrNull()?.takeIf { per100(it) in per100(before) * 0.5..per100(before) * 2 } ?: return
        de.healthbuddy.app.food.OwnFoods.fromScan(ownFoods, item, code, System.currentTimeMillis())?.let { saveOwnFood(it) }
    }

    /** Werte aus der Produktdatenbank im gewohnten Dialog zeigen. */
    fun takeProduct(item: de.healthbuddy.app.ai.FoodItem, code: String) {
        label = LabelState.Idle
        scannedProduct = item to code
        analysis = Analysis.Result(FoodAnalysis(true, item.name, listOf(item), "Barcode $code · Open Food Facts"), false, null)
    }

    // ---- Nährwerttabelle fotografieren ----
    var label by mutableStateOf<LabelState>(LabelState.Idle)

    /** Eigenes Lebensmittel, für das jetzt nur noch die Menge fehlt. */
    var chosenOwn by mutableStateOf<de.healthbuddy.app.food.OwnFood?>(null)

    /** Kamera abgebrochen: ohne offenen Dialog auch die gewählte Mahlzeit vergessen. */
    fun labelCancelled() { if (label == LabelState.Idle) pendingMealType = null }

    fun dismissLabel() { label = LabelState.Idle; pendingMealType = null }

    /** Foto der Nährwerttabelle; [file] ist die Aufnahme im Cache und wird danach gelöscht. */
    fun readLabel(uri: Uri, code: String, file: java.io.File) {
        val name = when (val l = label) {
            is LabelState.Missing -> l.item?.name.orEmpty()
            is LabelState.Check -> l.reading.name
            LabelState.Idle -> hand?.name.orEmpty()
        }
        label = LabelState.Idle
        analysis = Analysis.Running("Ich lese die Nährwerttabelle …")
        viewModelScope.launch {
            val bmp = try {
                loadBitmap(uri)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } finally {
                file.delete()
            }
            if (bmp != null) readLabel(bmp, code, name)
            else {
                analysis = Analysis.Idle
                label = LabelState.Missing(LabelState.Why.ERROR, code, message = "Das Foto konnte nicht geladen werden.")
            }
        }
    }

    private fun readLabel(bmp: Bitmap, code: String, name: String, ignoreLimit: Boolean = false) {
        label = LabelState.Idle
        analysis = Analysis.Running("Ich lese die Nährwerttabelle …")
        viewModelScope.launch {
            val next = try {
                val (sys, user) = de.healthbuddy.app.food.LabelScan.prompt()
                val r = ai.ask(sys, user, bmp, json = true, kind = "Nährwerte", ignoreLimit = ignoreLimit, temperature = 0.0)
                val read = de.healthbuddy.app.food.LabelScan.parse(r.text)
                if (read == null) LabelState.Missing(
                    LabelState.Why.UNREADABLE, code,
                    message = "Ich konnte keine Kalorien lesen. Halte das Handy näher an die Tabelle, möglichst gerade und ohne Spiegelung.",
                )
                // auf der Essensseite angefangen: gleich dort in die Felder, wenn alle Zahlen zusammenpassen
                else if (hand != null && de.healthbuddy.app.ui.design.HandDraft.trust(read)) { hand = hand?.read(read); pendingMealType = null; LabelState.Idle }
                else LabelState.Check(if (read.name.isBlank()) read.copy(name = name) else read, bmp, code)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                LabelState.Missing(
                    LabelState.Why.ERROR, code, message = e.message ?: e.toString(),
                    retry = if (e is CostLimitException) ({ readLabel(bmp, code, name, ignoreLimit = true) }) else null,
                )
            }
            analysis = Analysis.Idle
            label = next
            refreshCosts()
        }
    }

    /** Geprüfte Werte speichern und gleich nach der Menge fragen. */
    fun saveLabel(f: de.healthbuddy.app.food.OwnFood) {
        saveOwnFood(f)
        label = LabelState.Idle
        chosenOwn = de.healthbuddy.app.food.OwnFoods.find(ownFoods, f.name) ?: f
    }

    fun analyzePhoto(bitmap: Bitmap, ignoreLimit: Boolean = false, hint: String? = null) {
        analysis = Analysis.Running(if (hint == null) "Ich schaue mir das Foto an …" else "Foto plus „$hint“ …", spoken = hint)
        viewModelScope.launch {
            analysis = try {
                Analysis.Result(ai.analyzePhoto(bitmap, hint, ignoreLimit), false, bitmap)
            } catch (e: Exception) {
                failure(e) { analyzePhoto(bitmap, ignoreLimit = true, hint = hint) }
            }
            refreshCosts()
        }
    }

    fun analyzePhoto(uri: Uri) {
        analysis = Analysis.Running("Foto wird geladen …")
        viewModelScope.launch {
            val bmp = runCatching { loadBitmap(uri) }.getOrNull()
            if (bmp == null) {
                analysis = Analysis.Failed("Das Foto konnte nicht geladen werden.", false, null)
            } else {
                val rows = shotText(uri).orEmpty()
                if (de.healthbuddy.app.gym.EgymScan.fits(rows, java.time.LocalDate.now())) {
                    analysis = Analysis.Idle; pendingMealType = null
                    takeEgym(rows)
                    openDetail(de.healthbuddy.app.ui.pageFor("gym:PHOTO"))
                } else if (isRecipe(rows)) {
                    analysis = Analysis.Idle
                    readRecipe(uri)
                } else analyzePhoto(bmp)
            }
        }
    }

    /** Geteilter oder ausgewählter Screenshot mit Zutatenliste: gehört zu den Rezepten, nicht auf den Teller. */
    private suspend fun isRecipe(rows: List<de.healthbuddy.app.food.TextRow>): Boolean = try {
        withContext(Dispatchers.IO) { de.healthbuddy.app.ai.Bls.load(getApplication<Application>()) }
        val d = de.healthbuddy.app.food.RecipeText.parse(rows)
        d != null && d.items.count { it.hasAmount } >= de.healthbuddy.app.food.RecipeText.SURE
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { false }

    /** Text auf dem Bild, auf dem Handy gelesen; null, wenn es nicht geht. */
    private suspend fun shotText(uri: Uri): List<de.healthbuddy.app.food.TextRow>? = try { de.healthbuddy.app.ai.TextReader.read(loadBitmap(uri, 2560)) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }

    private suspend fun loadBitmap(uri: Uri, maxSide: Int = 1536): Bitmap = withContext(Dispatchers.IO) {
        val src = ImageDecoder.createSource(getApplication<Application>().contentResolver, uri)
        ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > maxSide) {
                val f = maxSide.toFloat() / longest
                decoder.setTargetSize((info.size.width * f).toInt(), (info.size.height * f).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun failure(e: Exception, retryIgnoringLimit: () -> Unit): Analysis.Failed =
        if (e is CostLimitException) {
            Analysis.Failed(e.message ?: "Monatslimit erreicht.", true, retryIgnoringLimit)
        } else {
            Analysis.Failed(e.message ?: e.toString(), false, null)
        }

    /** Ergebnis von "KI testen" in den Einstellungen. */
    var aiTest by mutableStateOf<String?>(null)
        private set

    /** Prüft die lokale KI mit einem kleinen Beispiel und zeigt klar, was passiert. */
    fun testAi() {
        if (prefs.aiProvider == AiProvider.GROQ && prefs.groqAllowed && ai.groq.isConfigured) {
            aiTest = "Ich teste Groq mit „2 Brötchen mit Butter“ …"
            viewModelScope.launch {
                aiTest = try {
                    val t0 = System.currentTimeMillis()
                    val a = ai.groq.analyzeText("2 Brötchen mit Butter")
                    val sec = (System.currentTimeMillis() - t0) / 1000.0
                    "✓ Groq antwortet in " + "%.1f".format(sec) + " s: " + a.items.joinToString { "${it.name} ${it.kcal.toInt()} kcal" }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "✗ Groq: ${e.message}" }
                refreshCosts()
            }
            return
        }
        aiTest = "Ich teste die lokale KI mit „1 Apfel“ …"
        viewModelScope.launch {
            val s = ai.nano.state()
            nanoState = s
            aiTest = if (s != de.healthbuddy.app.ai.NanoState.AVAILABLE) {
                "✗ Lokale KI nicht bereit: ${s.label}." + when (s) {
                    de.healthbuddy.app.ai.NanoState.DOWNLOADABLE -> " Tippe auf „Gemini Nano herunterladen“."
                    de.healthbuddy.app.ai.NanoState.DOWNLOADING -> " Bitte warten, bis der Download fertig ist (WLAN, Ladekabel hilft)."
                    else -> " Im Play Store „AICore“ und „Private Compute Services“ aktualisieren und das Handy neu starten."
                }
            } else try {
                val t0 = System.currentTimeMillis()
                val a = ai.nano.analyzeText("1 Apfel")
                val sec = (System.currentTimeMillis() - t0) / 1000.0
                if (a.items.isEmpty()) "✗ Die lokale KI antwortet, hat aber nichts erkannt. Bitte nochmal testen."
                else "✓ Lokale KI läuft: „${a.title}“ ≈ ${a.totalKcal.toInt()} kcal, in %.1f s.".format(java.util.Locale.GERMANY, sec)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                "✗ Fehler der lokalen KI: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    fun downloadNano() {
        viewModelScope.launch {
            try {
                ai.nano.download { nanoProgress = it }
            } catch (e: Exception) {
                nanoProgress = "Fehlgeschlagen: ${e.message}"
            }
            nanoState = ai.nano.state()
        }
    }

    // ================= Neue Funktionen: Trend, Coach, Speisekarte, Rezepte, Ideen, Fasten, Fotos =================

    /** Gemessener Bedarf und Zielprognose (null = noch kein Gewicht). */
    var trend by mutableStateOf<de.healthbuddy.app.analysis.TrendReport?>(null)
        private set

    private fun computeTrend() {
        trend = de.healthbuddy.app.analysis.TrendAnalysis.build(
            weights.map { it.time.atZone(java.time.ZoneId.systemDefault()).toLocalDate() to it.kg },
            history.associate { it.date to it.eatenKcal }, creditByDay,
            prefs.dailyKcalGoal, prefs.planAdjustment, prefs.targetWeightKg.toDouble(), prefs.direction,
        )
    }

    /** Was heute noch frei ist (kcal inkl. Sport-Gutschrift) und wie viel Eiweiß fehlt. */
    val kcalLeft: Double
        get() = de.healthbuddy.app.goal.dayBudget(prefs.dailyKcalGoal, summary.workoutKcal, prefs.sportCreditPct) - summary.eatenKcal
    val proteinLeft: Double get() = (prefs.effectiveProteinG - summary.proteinG).coerceAtLeast(0.0)
    private val isGain get() = prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN
    private val isTeen get() = prefs.age in 1..17

    // ---- KI-Coach ----
    var coachMessages by mutableStateOf(de.healthbuddy.app.coach.Coach.fromJson(prefs.coachChat))
        private set
    var coachBusy by mutableStateOf(false)
        private set

    private fun coachData(): de.healthbuddy.app.coach.CoachData {
        val t = trend
        val planned = prefs.paceKgPerWeek.toDouble().let { when (prefs.direction) { de.healthbuddy.app.goal.GoalDirection.LOSE -> -it; de.healthbuddy.app.goal.GoalDirection.GAIN -> it; else -> 0.0 } }
        return de.healthbuddy.app.coach.CoachData(
            age = prefs.age, sex = prefs.sex.label, heightCm = prefs.heightCm.toInt(),
            direction = prefs.direction.label,
            weightNow = t?.trendKg ?: weights.lastOrNull()?.kg,
            targetKg = prefs.targetWeightKg.toDouble().takeIf { it > 0 },
            trendPerWeek = t?.perWeek, plannedPerWeek = planned,
            kcalGoal = prefs.dailyKcalGoal, proteinGoal = prefs.effectiveProteinG,
            tdeeMeasured = t?.tdee, forecast = t?.forecast,
            days = history.takeLast(14).map { de.healthbuddy.app.coach.CoachDay(it.date, it.eatenKcal, it.proteinG, it.steps, creditByDay[it.date] ?: 0.0) },
            todayFoods = summary.foods.map { "${it.name} (${it.kcal.toInt()} kcal)" },
            sleepHoursAvg = sleepNights.takeIf { it.isNotEmpty() }?.map { it / 60.0 }?.average(),
            strengthPerWeek = strengthWeek, strengthGoal = prefs.strengthPerWeek, enduranceMin = enduranceWeek,
            readiness = readiness?.score, fastingHours = prefs.fastingHours.takeIf { prefs.fastingEnabled },
        )
    }

    /** Schlafzeiten, Kaffee, Mahlzeiten, Blutdruck und Ruhepuls als kurze Sätze für den Coach. */
    private suspend fun coachFacts(): de.healthbuddy.app.coach.ExpertFacts {
        val today = java.time.LocalDate.now()
        val foods = if (health.isAvailable) safely(emptyList()) { health.readRecentFoods(15) } else emptyList()
        val rest = restingSeries.takeLast(30)
        val start = prefs.startWeightKg.toDouble().takeIf { it > 0 }
        val now = trend?.trendKg ?: weights.lastOrNull()?.kg
        return de.healthbuddy.app.coach.Habits.from(
            foods, analysisNights, today,
            proteinLeft = proteinLeft,
            ideas = suggestions().filter { it.template.proteinG >= 10 }.take(5).map { Triple(it.template.name, it.template.kcal, it.template.proteinG) },
            bloodPressure = if (health.isAvailable) safely(null) { health.readLastBloodPressure() } else null,
            restingHr = rest.lastOrNull()?.takeIf { rest.size >= 5 }?.let { it.value.toInt() to rest.map { r -> r.value }.average().toInt() },
            waterMl = waterOwnMl + waterOtherMl,
            waterGoalMl = de.healthbuddy.app.analysis.Hydration.goalMl(prefs.sex, prefs.age, 0),
            lostKg = if (start != null && now != null) start - now else null,
            enduranceMin = enduranceWeek, enduranceGoal = prefs.enduranceMinutesGoal,
            illness = illness?.signals?.map { "${it.label} ${it.text}" } ?: emptyList(),
            noNumbers = prefs.simpleMode,
        )
    }

    fun askCoach(question: String, ignoreLimit: Boolean = false) {
        val q = question.trim()
        if (q.isEmpty() || coachBusy) return
        val before = coachMessages
        if (!ignoreLimit) storeCoach(before + de.healthbuddy.app.coach.ChatMessage(true, q))
        // Mögliche Notfälle sofort beantworten, ohne auf eine KI zu warten
        de.healthbuddy.app.coach.Expert.urgent(q)?.let { a ->
            storeCoach(coachMessages + de.healthbuddy.app.coach.ChatMessage(false, a.plain(), source = "Wichtiger Hinweis", answer = a, topic = de.healthbuddy.app.coach.CoachTopic.HEALTH.name))
            return
        }
        // Das kleine Modell auf dem Handy bekommt nur die beste Karte
        val small = !(prefs.aiProvider == AiProvider.GROQ && prefs.groqAllowed && ai.groq.isConfigured) && prefs.aiProvider != AiProvider.CLOUD
        val cards = de.healthbuddy.app.coach.Knowledge.pick(q, before.lastOrNull { !it.fromUser }?.cards ?: emptyList(), isTeen, if (small) 1 else 2)
        val review = de.healthbuddy.app.coach.Knowledge.isReview(q)
        coachBusy = true
        viewModelScope.launch {
            val answer = try {
                val data = coachData(); val facts = coachFacts(); val topics = cards.map { it.topic }.toSet()
                fun mind(cloud: Boolean) = de.healthbuddy.app.mind.MindFacts.lines(mindLog, cycle(), mindSettings, java.time.LocalDate.now(), cloud)
                // Antworten der KI auf dem Handy können Stimmung und Zyklus erwähnen: ohne volle Erlaubnis gehen sie nicht ins Internet
                val open = mindLog.days.isEmpty() || (mindSettings.coachCloudMood && mindSettings.coachCloudCycle)
                val shared = if (open) before else before.filter { it.fromUser || it.source != de.healthbuddy.app.ai.GeminiNanoAnalyzer.SOURCE }
                val r = ai.ask(
                    de.healthbuddy.app.coach.Expert.system(cards, isTeen, prefs.simpleMode, review),
                    de.healthbuddy.app.coach.Coach.user(data, before, q, facts.copy(mind = mind(false)), topics, prefs.simpleMode),
                    cloudUser = de.healthbuddy.app.coach.Coach.user(data, shared, q, facts.copy(mind = mind(true)), topics, prefs.simpleMode),
                    json = true, kind = "Coach", ignoreLimit = ignoreLimit,
                )
                de.healthbuddy.app.coach.Coach.message(r.text, r.source, cards)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val why = if (e is CostLimitException) "Das Monatslimit für Gemini ist erreicht. In den Einstellungen kannst du es erhöhen oder Groq bzw. die lokale KI wählen."
                    else "Ich konnte gerade keine KI erreichen: ${e.message ?: e.javaClass.simpleName}"
                // Mit passender Karte trotzdem helfen: geprüfte Regeln ohne persönliche Auswertung
                val basic = de.healthbuddy.app.coach.Expert.offline(cards)
                if (basic == null) de.healthbuddy.app.coach.ChatMessage(false, why, source = "Hinweis")
                else de.healthbuddy.app.coach.ChatMessage(
                    false, basic.plain(), source = "Geprüfte Grundregeln, ohne KI. $why", answer = basic,
                    topic = cards.first().topic.name, cards = cards.map { it.id },
                )
            }
            storeCoach(coachMessages + answer)
            coachBusy = false
            refreshCosts()
        }
    }

    private fun storeCoach(list: List<de.healthbuddy.app.coach.ChatMessage>) {
        coachMessages = list.takeLast(de.healthbuddy.app.coach.Coach.MAX_STORED)
        prefs.coachChat = de.healthbuddy.app.coach.Coach.toJson(coachMessages)
    }

    fun clearCoach() = storeCoach(emptyList())

    // ---- Speisekarte ----
    sealed interface MenuState {
        data object Idle : MenuState
        data object Running : MenuState
        data class Done(val result: de.healthbuddy.app.coach.MenuResult) : MenuState
        data class Failed(val message: String) : MenuState
    }
    /** Mahlzeit, aus der die Speisekarte geöffnet wurde. */
    var menuMeal: Int? = null
    var menu by mutableStateOf<MenuState>(MenuState.Idle)

    fun analyzeMenu(uri: Uri) {
        menu = MenuState.Running
        viewModelScope.launch {
            menu = try {
                val bmp = loadBitmap(uri)
                val left = kcalLeft.toInt().coerceAtLeast(0)
                val pLeft = proteinLeft.toInt()
                val (sys, user) = de.healthbuddy.app.coach.Menu.prompt(left, pLeft, isGain, isTeen)
                val r = ai.ask(sys, user, bmp, json = true, kind = "Speisekarte")
                val dishes = de.healthbuddy.app.coach.Menu.parse(r.text)
                if (dishes.isEmpty()) MenuState.Failed("Auf dem Foto habe ich keine Gerichte gefunden. Fotografiere die Karte möglichst gerade und hell.")
                else MenuState.Done(de.healthbuddy.app.coach.MenuResult(de.healthbuddy.app.coach.Menu.sorted(dishes), left, pLeft, r.source, r.costUsd))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                MenuState.Failed(e.message ?: e.toString())
            }
            refreshCosts()
        }
    }

    // ---- Meine Lebensmittel (Werte je 100 g) ----
    var ownFoods by mutableStateOf(de.healthbuddy.app.food.OwnFoods.fromJson(prefs.ownFoodsJson))
        private set

    fun saveOwnFood(f: de.healthbuddy.app.food.OwnFood) = storeOwnFoods(de.healthbuddy.app.food.OwnFoods.put(ownFoods, f))

    fun deleteOwnFood(f: de.healthbuddy.app.food.OwnFood) {
        storeOwnFoods(ownFoods.filterNot { it.id == f.id })
        undo = UndoInfo("„${f.name}“ gelöscht") { saveOwnFood(f) }
    }

    private fun storeOwnFoods(list: List<de.healthbuddy.app.food.OwnFood>) {
        ownFoods = list
        prefs.ownFoodsJson = de.healthbuddy.app.food.OwnFoods.toJson(list)
    }

    // ---- Rezepte ----
    var recipes by mutableStateOf(de.healthbuddy.app.food.Recipes.fromJson(prefs.recipesJson))
        private set

    fun saveRecipe(r: de.healthbuddy.app.food.Recipe) {
        recipes = (recipes.filterNot { it.id == r.id } + r).sortedBy { it.name.lowercase() }
        prefs.recipesJson = de.healthbuddy.app.food.Recipes.toJson(recipes)
    }

    fun deleteRecipe(r: de.healthbuddy.app.food.Recipe) {
        recipes = recipes.filterNot { it.id == r.id }
        prefs.recipesJson = de.healthbuddy.app.food.Recipes.toJson(recipes)
        undo = UndoInfo("Rezept „${r.name}“ gelöscht") { saveRecipe(r) }
    }

    /** Zutaten-Text mit der Essens-KI und BLS berechnen. */
    suspend fun calcIngredients(text: String): List<de.healthbuddy.app.food.RecipeItem> {
        val a = ai.analyzeText(text)
        refreshCosts()
        return a.items.filter { it.name.isNotBlank() }.map {
            // im Rezept sind Nudeln, Reis und Linsen trocken gemeint
            val raw = if (de.healthbuddy.app.food.OwnFoods.isOwn(it.ref)) null else de.healthbuddy.app.food.RecipeScan.raw(it, lineOf(text, it.name))
            de.healthbuddy.app.food.RecipeScan.details(de.healthbuddy.app.food.Ingredient(raw ?: it, it.name)).asRecipeItem()
        }
    }

    /** Der Teil des Zutaten-Texts, in dem [name] steht („1 Dose Linsen“). */
    private fun lineOf(text: String, name: String): String =
        text.split(',', '\n', ';').firstOrNull { it.contains(name.substringBefore(" ("), ignoreCase = true) }.orEmpty()

    // ---- Rezept fotografieren ----
    sealed interface RecipeShot {
        data object Idle : RecipeShot
        /** Gelesene Zutaten prüfen, dann Portionen festlegen. */
        data class Check(val draft: de.healthbuddy.app.food.RecipeDraft, val photos: List<Bitmap>) : RecipeShot
        data class Saved(val recipe: de.healthbuddy.app.food.Recipe) : RecipeShot
        /** [before]: Stand vor der missglückten zweiten Seite, damit nichts verloren geht. */
        data class Failed(val message: String, val retry: (() -> Unit)?, val before: RecipeShot) : RecipeShot
    }
    var recipeShot by mutableStateOf<RecipeShot>(RecipeShot.Idle)
    /** „Meine Rezepte“ von außen öffnen (Neuerungen). */
    var recipesOpen by mutableStateOf(false)
    var recipeReading by mutableStateOf(false)
        private set

    /** [file] ist die Aufnahme im Cache und wird danach gelöscht; aus der Galerie null. */
    fun readRecipe(uri: Uri, file: java.io.File? = null) {
        recipeReading = true
        viewModelScope.launch {
            val bmp = try {
                loadBitmap(uri, 2560)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } finally {
                file?.delete()
            }
            if (bmp != null) readRecipe(bmp)
            else {
                recipeReading = false
                recipeShot = RecipeShot.Failed("Das Foto konnte nicht geladen werden.", null, recipeShot)
            }
        }
    }

    private fun readRecipe(bmp: Bitmap, ignoreLimit: Boolean = false) {
        recipeReading = true
        viewModelScope.launch {
            val next = try {
                val read = ai.readRecipe(bmp, ignoreLimit)?.let { d ->
                    d.copy(items = d.items.map { de.healthbuddy.app.food.RecipeScan.preselect(estimated(ai.ingredient(it, ownFoods))) })
                }
                val old = recipeShot as? RecipeShot.Check
                when {
                    read == null -> RecipeShot.Failed("Auf dem Foto habe ich keine Zutaten gefunden. Am besten ist die Zutatenliste ganz zu sehen, gerade und hell.", null, recipeShot)
                    old != null -> RecipeShot.Check(old.draft + read, old.photos + bmp)
                    else -> RecipeShot.Check(read, listOf(bmp))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                RecipeShot.Failed(e.message ?: e.toString(), if (e is CostLimitException) ({ readRecipe(bmp, ignoreLimit = true) }) else null, recipeShot)
            }
            recipeReading = false
            recipeShot = next
            refreshCosts()
        }
    }

    /** Steht eine Zutat in keiner Tabelle und hat die Texterkennung sie gelesen, schätzt die KI ihre Werte. */
    private suspend fun estimated(i: de.healthbuddy.app.food.Ingredient): de.healthbuddy.app.food.Ingredient {
        if (i.known || i.food.grams <= 0 || i.food.kcal > 0) return i
        val e = try {
            ingredientByHand(i.food.name, i.food.grams)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }
        return if (e == null || e.food.kcal <= 0) i.copy(sure = false) else i.copy(food = e.food, sugarG = e.sugarG, fiberG = e.fiberG)
    }

    fun changeRecipeDraft(d: de.healthbuddy.app.food.RecipeDraft) {
        (recipeShot as? RecipeShot.Check)?.let { recipeShot = it.copy(draft = d) }
    }

    /** Eine Zutat von Hand: erst die Tabelle, sonst schätzt die KI. null, wenn nichts herauskam. */
    suspend fun ingredientByHand(name: String, grams: Double): de.healthbuddy.app.food.Ingredient? {
        val text = "${Math.round(grams)} ${de.healthbuddy.app.food.Units.short(name)} $name"
        val plain = de.healthbuddy.app.food.Ingredient(de.healthbuddy.app.ai.FoodItem(name, grams, 0.0), text)
        ai.ingredient(plain, ownFoods).takeIf { it.known }?.let { return it }
        val i = calcIngredients(text).takeIf { it.isNotEmpty() } ?: return null
        val food = de.healthbuddy.app.ai.FoodItem(name, grams, i.sumOf { it.kcal }, i.sumOf { it.proteinG }, i.sumOf { it.carbsG }, i.sumOf { it.fatG })
        return plain.copy(food = food)
    }

    /** [times]: 2.0 = doppelte Menge gemacht; [portions] gilt für die ganze gemachte Menge. */
    fun saveRecipeDraft(d: de.healthbuddy.app.food.RecipeDraft, portions: Double, times: Double = 1.0) {
        val r = d.times(times).recipe(portions)
        saveRecipe(r)
        recipeShot = RecipeShot.Saved(r)
    }

    /** Gleich etwas vom gespeicherten Rezept eintragen; liegt schon Essen bereit, kommt es dazu. */
    fun eatRecipe(r: de.healthbuddy.app.food.Recipe, n: Double, meal: Int, day: java.time.LocalDate) {
        recipeShot = RecipeShot.Idle
        val t = r.template(n)
        if (!basket.isEmpty) { collect(listOf(t), meal); return }
        val now = java.time.Instant.now()
        val at = if (day == java.time.LocalDate.now()) now else de.healthbuddy.app.food.EntryDay.usual(day, meal)
        saveFood(FoodEntry("", t.name, t.kcal, at, meal, true, t.proteinG, t.carbsG, t.fatG, t.sugarG, t.extra))
        if (detail?.startsWith("d:") != true) endEntry()
    }

    // ---- Was esse ich noch? ----
    fun suggestions(): List<de.healthbuddy.app.food.Suggestion> = de.healthbuddy.app.food.Suggest.suggest(
        kcalLeft, proteinLeft, favorites + recentFoods, recipes, isGain,
    )
    var aiIdeas by mutableStateOf<List<de.healthbuddy.app.food.Suggestion>>(emptyList())
        private set
    var ideasBusy by mutableStateOf(false)
        private set
    var ideasError by mutableStateOf<String?>(null)
        private set

    fun askIdeas() {
        if (ideasBusy) return
        ideasBusy = true
        ideasError = null
        viewModelScope.launch {
            try {
                val (sys, user) = de.healthbuddy.app.coach.IdeaPrompt.prompt(
                    kcalLeft.toInt().coerceAtLeast(0), proteinLeft.toInt(),
                    (favorites + recentFoods).map { it.name }, isGain, java.time.LocalTime.now().hour,
                )
                val r = ai.ask(sys, user, json = true, kind = "Ideen")
                aiIdeas = de.healthbuddy.app.coach.IdeaPrompt.parse(r.text)
                if (aiIdeas.isEmpty()) ideasError = "Die KI hat keine brauchbaren Ideen geliefert. Nochmal versuchen?"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                ideasError = e.message ?: e.toString()
            } finally {
                ideasBusy = false
                refreshCosts()
            }
        }
    }

    // ---- Kühlschrankfoto ----
    sealed interface FridgeState {
        data object Idle : FridgeState
        data object Running : FridgeState
        data class Done(
            val items: List<de.healthbuddy.app.food.FridgeItem>, val photo: androidx.compose.ui.graphics.ImageBitmap, val source: String,
        ) : FridgeState
        data class Failed(val message: String) : FridgeState
    }
    var fridge by mutableStateOf<FridgeState>(FridgeState.Idle)

    /** [file] ist die Aufnahme im Cache und wird nach dem Laden gelöscht. */
    fun analyzeFridge(uri: Uri, file: java.io.File) {
        fridge = FridgeState.Running
        viewModelScope.launch {
            fridge = try {
                val bmp = try { loadBitmap(uri) } finally { file.delete() }
                val (sys, user) = de.healthbuddy.app.food.Fridge.prompt()
                val r = ai.ask(sys, user, bmp, json = true, kind = "Kühlschrank")
                val items = de.healthbuddy.app.food.Fridge.parse(r.text).map { it.copy(food = ai.bestValues(it.food, ownFoods)) }
                if (items.isEmpty()) FridgeState.Failed("Auf dem Foto habe ich keine Lebensmittel erkannt. Geh etwas näher ran und mach das Licht an.")
                else FridgeState.Done(items, bmp.asImageBitmap(), r.source)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                FridgeState.Failed(e.message ?: e.toString())
            }
            refreshCosts()
        }
    }

    /** Antwort auf „Ist das Thunfisch?“: Ja macht es sicher, Nein nimmt es heraus. */
    fun answerFridge(item: de.healthbuddy.app.food.FridgeItem, yes: Boolean) {
        val s = fridge as? FridgeState.Done ?: return
        fridge = s.copy(items = if (yes) s.items.map { if (it == item) it.copy(sure = true) else it } else s.items - item)
    }

    // ---- Fasten ----
    fun fastingState(now: java.time.Instant = java.time.Instant.now()): de.healthbuddy.app.analysis.FastingState? =
        if (!prefs.fastingEnabled || isTeen) null
        else de.healthbuddy.app.analysis.Fasting.state((summary.foods + yesterdayFoods).map { it.time }, prefs.fastingHours, now)

    fun setFasting(enabled: Boolean, hours: Int = prefs.fastingHours) {
        prefs.fastingEnabled = enabled
        prefs.fastingHours = hours
        settingsVersion++
    }

    // ---- Fortschrittsfotos ----
    val progressPhotos = de.healthbuddy.app.photos.ProgressPhotos(app)
    var photos by mutableStateOf(progressPhotos.all())
        private set

    fun addProgressPhoto(uri: Uri, deleteAfter: java.io.File? = null) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { progressPhotos.add(uri) }
                photos = progressPhotos.all()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Foto konnte nicht gespeichert werden: ${e.message ?: e}"
            } finally {
                deleteAfter?.delete()
            }
        }
    }

    fun deleteProgressPhoto(p: de.healthbuddy.app.photos.ProgressPhoto) {
        progressPhotos.delete(p)
        photos = progressPhotos.all()
    }

    fun costSummary(): CostSummary = costs

    // ---- Daten sichern und einlesen ----
    /** Ergebnis unter „Meine Daten sichern“; hier gemerkt, weil die Oberfläche nach dem Einlesen neu startet. */
    var backupNote by mutableStateOf<String?>(null)
        private set
    var backupBusy by mutableStateOf(false)
        private set
    /** Nach dem Einlesen: Oberfläche einmal neu aufbauen (Farbschema, Felder in den Einstellungen). */
    var restartUi by mutableStateOf(false)
    /** Zum Einlesen fehlt noch der Zugriff auf Health Connect: einmal danach fragen. */
    var askHealthAccess by mutableStateOf(false)
    /** Essen, Sport und Gewicht aus der Datei, die auf diesen Zugriff warten. */
    private var pendingHealth: HealthData? = null
    private var importHint = ""

    fun exportBackup(uri: Uri) {
        if (backupBusy) return
        backupBusy = true
        backupNote = null
        viewModelScope.launch {
            backupNote = try {
                val data = if (health.isAvailable && health.hasAllPermissions()) health.exportOwn() else null
                val photoCount = withContext(Dispatchers.IO) { DataBackup.write(getApplication(), uri, data) }
                if (data != null) "Gesichert ✓ " + BackupText.counts(data, body.size, photoCount) + " Bewahre die Datei gut auf."
                else "Achtung: Essen, Sport und Gewicht fehlen in dieser Datei, weil der Zugriff auf Health Connect fehlt. Erlaube ihn auf der Startseite und sichere noch einmal."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                "Sichern hat nicht geklappt, bitte noch einmal versuchen: ${e.message ?: e}"
            } finally {
                backupBusy = false
            }
        }
    }

    fun importBackup(uri: Uri) {
        if (backupBusy) return
        backupBusy = true
        backupNote = null
        viewModelScope.launch {
            try {
                val bodyBefore = body.size
                val (content, newPhotos) = try {
                    withContext(Dispatchers.IO) { DataBackup.read(getApplication(), uri) }
                } finally {
                    reloadStored() // auch wenn erst bei den Fotos etwas schiefging
                }
                importHint = BackupText.hint(
                    body.size - bodyBefore, newPhotos,
                    keysMissing = content.hadKeys && prefs.geminiApiKey.isBlank() && prefs.groqApiKey.isBlank(),
                    withoutHealth = content.health == null,
                )
                pendingHealth = content.health?.takeIf { it.size > 0 }
                backupNote = "Eingelesen ✓ $importHint".trim()
                if (pendingHealth != null && !(health.isAvailable && health.hasAllPermissions())) {
                    backupNote = "Fast fertig: Für Essen, Sport und Gewicht braucht die App noch Zugriff auf Health Connect. Sobald du ihn erlaubst, geht es hier weiter."
                    askHealthAccess = health.isAvailable
                }
                restartUi = true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                backupNote = "Einlesen hat nicht geklappt: ${e.message ?: e}"
            } finally {
                backupBusy = false
            }
            settingsChanged() // liest neu und trägt Essen, Sport und Gewicht nach
        }
    }

    /** Eigener Ablauf, damit ein neues Laden das Schreiben nicht mittendrin abbricht. */
    private fun continueImport() {
        val data = pendingHealth ?: return
        if (backupBusy) return
        backupBusy = true
        pendingHealth = null
        viewModelScope.launch {
            try {
                val new = health.importOwn(data)
                prefs.dishesScanned = false
                backupNote = "Eingelesen ✓ " + BackupText.imported(new, data.size - new.size) + " " + importHint
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                backupNote = "Essen, Sport und Gewicht konnten nicht ganz übernommen werden. Lies die Datei bitte noch einmal ein, doppelt wird nichts. (${e.message ?: e})"
            } finally {
                backupBusy = false
            }
            creditWrites++
            readinessAt = 0L
            writes++
            refresh()
        }
    }

    /** Alles neu lesen, was dieses ViewModel nur beim Start aus dem Speicher holt. Sonst bliebe Eingelesenes unsichtbar und würde überschrieben. */
    private fun reloadStored() {
        body = bodyStore.all()
        favorites = de.healthbuddy.app.food.FoodTemplates.fromJson(prefs.favoritesJson)
        ownFoods = de.healthbuddy.app.food.OwnFoods.fromJson(prefs.ownFoodsJson)
        dishes = de.healthbuddy.app.food.Dishes.fromJson(prefs.dishesJson)
        prefs.dishesScanned = false // eingelesenes Tagebuch noch einmal ganz durchsehen
        recipes = de.healthbuddy.app.food.Recipes.fromJson(prefs.recipesJson)
        coachMessages = de.healthbuddy.app.coach.Coach.fromJson(prefs.coachChat)
        reviewKeys = loadReview()
        weekPlan = de.healthbuddy.app.plan.WeekPlan.fromJson(prefs.weekPlanJson)
        mindLog = de.healthbuddy.app.mind.MindLog.fromJson(prefs.mindLog)
        trainingNotes = de.healthbuddy.app.analysis.TrainingNotes.fromJson(prefs.trainingNotes)
        mindSettings = de.healthbuddy.app.mind.MindSettings.fromJson(prefs.mindSettings)
        stretch = de.healthbuddy.app.stretch.StretchState.fromJson(prefs.stretch)
        gym = de.healthbuddy.app.gym.GymState.fromJson(prefs.gym)
        trainer = de.healthbuddy.app.trainer.TrainerState.fromJson(prefs.trainer)
        boardText = prefs.boardText
        wheelBoards = de.healthbuddy.app.ui.design.Boards.load(prefs.wheelBoards)
        startStars = prefs.startStars.split(',').filter { it.isNotEmpty() }
        de.healthbuddy.app.ui.AppTheme.design = de.healthbuddy.app.ui.AppDesign.of(prefs.designChoice)
        photos = progressPhotos.all()
        de.healthbuddy.app.food.Portions.loadCustom(prefs.customPieces)
        de.healthbuddy.app.food.Learned.load(prefs.learnedFoods)
        if (prefs.planDone) planWizardOpen = false
        planVersion++
    }
}
