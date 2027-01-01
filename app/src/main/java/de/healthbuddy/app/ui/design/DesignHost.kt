package de.healthbuddy.app.ui.design

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import de.healthbuddy.app.AiProvider
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.analysis.Hydration
import de.healthbuddy.app.coach.Coach
import de.healthbuddy.app.food.Dishes
import de.healthbuddy.app.food.QuickLine
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.goal.dayBudget
import de.healthbuddy.app.ui.HomeData
import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.sport.SpokenSport
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.AppTheme
import de.healthbuddy.app.ui.InfoWindow
import de.healthbuddy.app.ui.ScreenActions
import de.healthbuddy.app.ui.asTemplate
import de.healthbuddy.app.ui.SheetDialog
import de.healthbuddy.app.ui.startBarcodeScan
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Ein Design mit einer seiner Seiten zeichnen. Ohne ViewModel, damit sich alles als Bild prüfen lässt. */
@Composable
internal fun DesignPage(design: AppDesign, page: String, d: Dash, acts: Acts) = if (page == "cook") CookPage(design, d, acts) else if (isTrainingPage(page)) TrainingPage(design, page, d, acts) else if (isMindPageIn(design, page)) MindPage(design, page, d, acts) else if (isPastPage(page) && !(page.startsWith("day") && (design == AppDesign.DREHRAD || design == AppDesign.KACHELRAD))) PastPage(design, page, d, acts) else when (design) {
    AppDesign.COCKPIT -> Cockpit(page, d, acts)
    AppDesign.DREHRAD -> Drehrad(page, d, acts)
    AppDesign.BAUSTEINE -> Bausteine(page, d, acts)
    AppDesign.KACHELRAD -> Kachelrad(page, d, acts)
    AppDesign.CLASSIC -> Unit
}

/** Fenster, die der Startbildschirm für alle Designs bereithält. */
internal class HostHooks(
    val workout: () -> Unit, val editFood: (FoodEntry) -> Unit, val review: () -> Unit, val recipes: (Int) -> Unit, val ownFoods: (Int) -> Unit,
    val dishes: (Int) -> Unit, val adjust: () -> Unit,
)

private fun onFoodPage(vm: MainViewModel) = vm.detail == "d:food" || vm.detail == "d:other"

/** Gesammeltes ist eingetragen: die Essensseite schließen; bei „Doch anders“ fällt das Geplante weg. */
internal fun saveFromDesign(vm: MainViewModel) {
    if (vm.detail == "d:other") vm.weekPlan.dinner(LocalDate.now())?.takeIf { !it.done }?.let { vm.changePlan(vm.weekPlan.remove(it.id)) }
    vm.saveBasket()
    if (onFoodPage(vm)) vm.back()
}

/** Werte fürs ganze Essen: Die Menge steht fest, also ohne Umweg eintragen. */
internal fun enterFromDesign(vm: MainViewModel, food: de.healthbuddy.app.food.FoodTemplate, meal: Int?) {
    vm.changeBasket(vm.basket.add(listOf(de.healthbuddy.app.food.BasketItem(food)), meal ?: HealthConnectManager.guessMealType()))
    saveFromDesign(vm)
}

/** Eintragen-Fenster des bisherigen Designs auf die Essensseite umleiten. */
internal fun openFoodPage(vm: MainViewModel, meal: Int) {
    vm.designMeal = meal
    vm.quickMeal = null
    if (!onFoodPage(vm)) { vm.foodMore = false; vm.openDetail("d:food") }
}

@Composable
internal fun DesignHost(vm: MainViewModel, home: HomeData, actions: ScreenActions, places: SaveableStateHolder?, hooks: HostHooks) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.changeBedReminder(true) }
    val page = vm.detail?.takeIf { it.startsWith("d:") }?.removePrefix("d:") ?: ""
    val ideas = remember(vm.summary, vm.recipes, vm.favorites, vm.recentFoods) { vm.suggestions() }
    val build = remember { Regex("Build \\d+").find(de.healthbuddy.app.ui.appVersionText(context))?.value ?: "" }
    val d = dashOf(vm, home, ideas, hooks, build)
    // Essensseite verlassen: das nächste Mal wieder für heute
    LaunchedEffect(page) { if (!onFoodPage(vm) && vm.quickMeal == null) { vm.endEntry(); vm.hand = null } }
    // Sagen, Foto und Scan gehören auf der Essensseite zur offenen Mahlzeit, sonst zu keiner
    val meal = { if (onFoodPage(vm)) vm.pendingMealType = d.meal else vm.forgetMeal() }
    val acts = Acts(
        open = { p -> if (p == "food") { vm.endEntry(); openFoodPage(vm, HealthConnectManager.guessMealType()) } else { if (p == "other") vm.designMeal = androidx.health.connect.client.records.MealType.MEAL_TYPE_DINNER; vm.openDetail("d:$p") } },
        back = { if (vm.canGoBack) vm.back() else vm.openTab(0) },
        classic = { vm.openDetail(it) },
        tab = { t, s -> vm.jumpTo(t, s) },
        menu = { menu = true },
        eat = { vm.openQuickAdd(it) },
        eatOn = { m, day -> vm.openQuickAdd(m, day) },
        sportOn = { vm.sportDay = it },
        chooseDay = vm::chooseDay,
        speak = { meal(); actions.speak() },
        camera = { meal(); actions.camera() },
        scan = { meal(); startBarcodeScan(context) { code -> vm.scanned(code) } },
        search = { line ->
            val parts = QuickLine.split(line)
            val known = parts.map { it to QuickLine.resolve(it, vm.ownFoods, Dishes.visible(vm.dishes).map { x -> x.food }) }
            known.mapNotNull { it.second }.takeIf { it.isNotEmpty() }?.let { vm.collect(it, d.meal); if (vm.hand != null) vm.showLast() }
            vm.hand = null
            // was die Tabelle nicht kennt, schätzt die KI
            known.filter { it.second == null }.map { it.first }.takeIf { it.isNotEmpty() }?.let { rest ->
                vm.pendingMealType = d.meal
                vm.analyzeText(rest.joinToString(", ") { p -> listOfNotNull(p.amount?.let { a -> n1(a).removeSuffix(",0") }, p.unit ?: p.amount?.let { a -> if (a > 12) "g" else null }, p.name).joinToString(" ") }, fromVoice = false)
            }
        },
        product = vm::pickProduct,
        recipes = { hooks.recipes(d.meal) },
        allDishes = { hooks.dishes(d.meal) },
        fridge = actions.fridgeCamera,
        basket = { vm.changeBasket(it) },
        saveBasket = { saveFromDesign(vm) },
        basketDetails = {
            if (!vm.basket.isEmpty) vm.basketOpen = true
            // noch nichts gesammelt: Mahlzeit durchschalten
            else vm.designMeal = MEALS[(MEALS.indexOf(vm.designMeal) + 1) % MEALS.size]
        },
        editFood = hooks.editFood,
        deleteFood = { vm.deleteFood(it) },
        needDay = { vm.needDay(it) },
        likeYesterday = { vm.collect(vm.beforeFoods.filter { it.mealType == d.meal || (d.meal == 4 && it.mealType == 0) }.map { it.asTemplate() }, d.meal) },
        manualFood = { vm.hand = HandDraft() },
        hand = { vm.hand = it },
        cook = { if (it == null) vm.closeCook() else vm.cook = it },
        cookSave = vm::saveCook,
        toAmount = { vm.collectToPage(it, d.meal) },
        handEat = { if (vm.basket.isEmpty) enterFromDesign(vm, it, d.meal) else vm.collectToPage(it, d.meal) },
        handMore = { vm.collectToPage(it, d.meal, more = true) },
        saveOwn = vm::saveOwnFood,
        labelPhoto = { vm.pendingMealType = d.meal; actions.labelCamera(vm.hand?.code.orEmpty()) },
        ownFoods = { hooks.ownFoods(d.meal) },
        menuPhoto = { vm.menuMeal = d.meal; actions.menuCamera() },
        gallery = { meal(); actions.gallery() },
        ideas = { vm.suggestOpen = true },
        streakInfo = {
            vm.window = InfoWindow.Explain("🔥", "Deine Serie", "Jeder Tag mit einem Eintrag zählt. Ein Tag Pause pro Woche ist mit dem Joker okay.", value = if (d.streak == 1) "1 Tag" else "${d.streak} Tage")
        },
        medalInfo = { vm.window = InfoWindow.Medal },
        stepDone = vm::stepDone,
        otherStep = vm::otherStep,
        water = { vm.addWater(it) },
        waterInfo = { vm.window = InfoWindow.Water },
        stepsInfo = { vm.window = InfoWindow.Steps },
        dayInfo = { vm.openDetail("d:day:$it") },
        todayInfo = { vm.window = InfoWindow.Today },
        weightInfo = { vm.window = InfoWindow.Weight },
        addWeight = { vm.addWeight(it) },
        addSport = { s, min -> if (s == null) hooks.workout() else vm.spokenSport = SpokenSport(s, min?.toLong(), null) },
        session = { w -> vm.openDetail("d:${trainingPage(w)}") },
        noteTraining = vm::noteTraining,
        deleteTraining = { vm.deleteWorkout(it) },
        ask = { vm.askCoach(it) },
        askVoice = de.healthbuddy.app.ui.rememberCoachVoice(vm),
        provider = { p ->
            val ready = when (p) { AiProvider.GROQ -> vm.prefs.groqApiKey.isNotBlank() && vm.prefs.groqAllowed; AiProvider.CLOUD -> vm.prefs.geminiApiKey.isNotBlank(); else -> true }
            if (ready) vm.chooseAi(p) else vm.jumpTo(3, "ai")
        },
        plan = { vm.changePlan(it) },
        eatPlanned = { vm.eatPlanned(it) },
        board = { vm.changeBoard(it) },
        boards = { vm.changeWheelBoards(it) }, star = vm::toggleStar,
        measure = { vm.measureToday(it) },
        explain = { e, t, x -> vm.window = InfoWindow.Explain(e, t, x) },
        bedReminder = { on ->
            if (on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
            else vm.changeBedReminder(on)
        },
        update = { if (vm.updater.offer != null) vm.window = InfoWindow.Update else vm.jumpTo(3, "update") },
        mind = de.healthbuddy.app.ui.rememberMindActs(vm),
        stretch = de.healthbuddy.app.ui.rememberStretchActs(vm, page),
        gym = de.healthbuddy.app.ui.rememberGymActs(vm, page),
        trainer = de.healthbuddy.app.ui.rememberTrainerActs(vm),
        share = { de.healthbuddy.app.ui.shareText(context, it) },
    )
    if (places != null) places.SaveableStateProvider("design ${vm.placeId}") { DesignPage(AppTheme.design, page, d, acts) } else DesignPage(AppTheme.design, page, d, acts)
    if (menu) SheetDialog({ menu = false }) {
        MenuCard(d.teen, cycle = d.cycle != null, onClose = { menu = false }, onDesign = { menu = false; vm.chooseDesign(it) }, onPick = { menu = false
            when (it) {
                "history" -> vm.jumpTo(1); "body" -> if (AppTheme.design == AppDesign.KACHELRAD || AppTheme.design == AppDesign.DREHRAD) vm.openDetail("d:body") else vm.jumpTo(2); "settings" -> vm.jumpTo(3); "own" -> hooks.ownFoods(HealthConnectManager.guessMealType()); "recipes" -> hooks.recipes(HealthConnectManager.guessMealType())
                "ideas" -> vm.suggestOpen = true; "fridge" -> actions.fridgeCamera(); "gallery" -> { vm.forgetMeal(); actions.gallery() }
                "days" -> vm.openDetail("d:day:${LocalDate.now().minusDays(1)}"); "trainings" -> vm.openDetail("d:trainings"); "nights" -> vm.openDetail("d:nights")
                "mood", "cycle", "stretch", "gym", "run", "swim", "start" -> vm.openDetail("d:$it")
                "refresh" -> vm.resync(actions.requestHealthPermissions)
                else -> vm.openDetail(it)
            }
        })
    }
}

private val MEALS = listOf(1, 2, 3, 4)

private fun dashOf(vm: MainViewModel, home: HomeData, ideas: List<de.healthbuddy.app.food.Suggestion>, hooks: HostHooks, build: String): Dash {
    @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion
    val p = vm.prefs
    val s = vm.summary
    val today = LocalDate.now()
    val gain = p.direction == GoalDirection.GAIN
    val teen = p.age in 1..17
    val explain = { e: String, t: String, x: String -> vm.window = InfoWindow.Explain(e, t, x) }
    val notices = buildList {
        de.healthbuddy.app.trainer.RunLive.run?.let { add(Notice(if (it.over) "Wie war dein Lauf?" else "Dein Lauf läuft gerade") { vm.openDetail("d:runlive") }) }
        vm.updater.offer?.let { add(Notice("Neue Version ist da") { vm.window = InfoWindow.Update }) }
        if (!vm.basket.isEmpty) add(Notice("${vm.basket.countText} gesammelt, noch nicht eingetragen") { openFoodPage(vm, vm.basket.meal) })
        vm.illness?.let { add(Notice(it.title) { vm.openDetail("recovery") }) }
        if (home.adjustNote != null) add(Notice(if (home.adjustOfferKcal > 0) "Vorschlag für dein Tagesziel ansehen" else "Dein Tagesziel wurde angepasst") { hooks.adjust() })
        if (vm.toReview.isNotEmpty() && LocalTime.now().hour >= 18) add(Notice(if (vm.toReview.size == 1) "1 Schätzung von heute prüfen" else "${vm.toReview.size} Schätzungen von heute prüfen", hooks.review))
        if (home.welcomeBack) add(Notice("Schön, dass du wieder da bist") { explain("👋", "Schön, dass du wieder da bist", "Pausen gehören dazu. Trag heute einfach eine Mahlzeit ein, das reicht für den Neustart.") })
        val sleepy = home.hungerHint ?: home.sleepHint?.let { "Mehr Schlaf hilft" to it }
        sleepy?.let { (t, x) -> add(Notice(t) { explain("🌙", t, x) }) }
        home.weightHint?.let { (t, x) -> add(Notice(t) { explain("💧", t, x) }) }
        if (de.healthbuddy.app.mind.MoodAnalysis.lowForLong(vm.mindLog.days.values, today)) add(Notice("Etwas, das dir guttun kann") { vm.openDetail("d:good") })
        if (s.foods.isNotEmpty() && LocalTime.now().hour >= 16 && (vm.kcalLeft >= 150 || gain)) add(Notice("Was passt heute noch?") { vm.suggestOpen = true })
        if (vm.week != null && today.dayOfWeek.value in listOf(1, 7)) add(Notice("Dein Wochenbericht ist da") { vm.openDetail("week") })
    }
    return Dash(
        today = today, now = LocalTime.now(), direction = p.direction, simple = p.simpleMode, teen = teen,
        budget = dayBudget(p.dailyKcalGoal, s.workoutKcal, p.sportCreditPct), kcalGoal = p.dailyKcalGoal, eaten = s.eatenKcal, protein = s.proteinG, proteinGoal = p.effectiveProteinG,
        foods = s.foods, workouts = s.workouts, steps = s.steps, stepGoal = vm.effectiveStepGoal, sleepMin = (vm.nights.lastOrNull { it.date == today }?.asleepMin?.toLong() ?: s.sleepMinutes)?.takeIf { it > 0 }, sleepGoalH = p.sleepGoalHours,
        waterMl = vm.waterOwnMl + vm.waterOtherMl, waterGoal = Hydration.goalMl(p.sex, p.age, s.workouts.sumOf { it.minutes }),
        weights = vm.weights.groupBy { it.time.atZone(ZoneId.systemDefault()).toLocalDate() }.map { (day, l) -> day to l.last().kg }.sortedBy { it.first },
        startKg = p.startWeightKg.toDouble(), targetKg = p.targetWeightKg.toDouble(), trend = vm.trend, readiness = vm.readiness, illness = vm.illness,
        sleep = vm.sleepReport?.takeIf { s.sleepMinutes == null || it.night.date == today }, sport = vm.sportReport, trainings = vm.trainings.noted(vm.trainingNotes), notes = vm.trainingNotes, pulse = vm.dayPulse, history = vm.history, credit = vm.creditByDay, week = vm.week, streak = home.streak.days, jokers = home.streak.jokersLeft,
        medal = home.milestone?.let { m -> if (m.goalReached) "Ziel erreicht" to "ab jetzt halten" else "noch ${n1(m.remainingKg)} kg" to "bis zur Medaille" }, step = home.step, stepDone = home.stepDone,
        activeKcal = s.activeBurnedKcal, activeGoal = p.activeGoalKcal, nights = vm.nights, days = vm.dayCache, yesterday = vm.yesterdayFoods, entryDay = vm.entryDay, before = vm.beforeFoods, writes = vm.writes,
        strengthDone = vm.strengthWeek, strengthGoal = p.strengthPerWeek, enduranceMin = vm.enduranceWeek, enduranceGoal = p.enduranceMinutesGoal,
        often = Dishes.short(vm.favorites, vm.recentFoods, vm.dishes, 12, vm.ownFoods.map { it.key }.toSet()), dishes = Dishes.visible(vm.dishes).map { it.food }, ownFoods = vm.ownFoods, recipes = vm.recipes,
        foodStep = vm.foodStep, foodMore = vm.foodMore, hand = vm.hand, cook = vm.cook,
        basket = vm.basket, meal = if (vm.basket.isEmpty) vm.designMeal else vm.basket.meal, ideas = ideas, body = vm.body, coach = vm.coachMessages, coachBusy = vm.coachBusy, starters = Coach.starters(null, gain, teen),
        costs = vm.costs, provider = p.aiProvider, fasting = vm.fastingState(), fastingOn = p.fastingEnabled, photos = vm.photos.size, watchPhotos = p.watchPhotos, bedReminder = p.bedReminder, stretch = vm.stretch, gym = vm.gym, egym = vm.egym, trainer = vm.trainer, stars = vm.startStars, stretchReminder = p.stretchReminder, stretchReminderMin = p.stretchReminderMin, plan = vm.weekPlan, board = vm.boardText, boards = vm.wheelBoards, heightCm = p.heightCm.toDouble(), sex = p.sex, scale = vm.composition?.points.orEmpty(), comp = vm.composition,
        mind = vm.mindLog, cycle = vm.cycle(), mindSet = vm.mindSettings, mindData = vm.mindData,
        recentSports = SportCatalog.quick(p.recentSports, 4), notices = notices, version = build, updateReady = vm.updater.offer != null, syncing = vm.loading,
        picked = vm.pickedProducts.toList(),
        market = de.healthbuddy.app.ui.Market(vm.market.products, online = { q -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { de.healthbuddy.app.ai.OpenFoodFacts.find(q) } }),
    )
}

/** Menü mit allem, was auf dem Start eines Designs keinen eigenen Platz hat. */
@Composable
internal fun MenuCard(teen: Boolean, onClose: () -> Unit, onDesign: (AppDesign) -> Unit, onPick: (String) -> Unit, cycle: Boolean = true) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface).verticalScroll(rememberScrollState()).padding(16.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Alles in der App", Modifier.weight(1f), fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text("Schließen", Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClose).padding(10.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    }
    val entries = listOf(
        "mood" to "🙂 Stimmung", "cycle" to "🩸 Zyklus", "days" to "📅 Vortage", "trainings" to "🏅 Alle Trainings", "start" to "▶️ Training starten", "gym" to "🏋️ Gym", "stretch" to "🙆 Dehnen", "run" to "🎽 Lauftrainer", "swim" to "🏊 Schwimmtrainer", "nights" to "🛏️ Alle Nächte", "history" to "📈 Verlauf", "body" to "📏 Körper", "photos" to "📷 Fotos", "trend" to "🎯 Prognose", "protein" to "🥚 Eiweiß", "recovery" to "💚 Erholung", "sleep" to "🌙 Schlaf", "sport" to "🏃 Sport", "week" to "🗓️ Woche",
        "coach" to "💬 Coach", "ideas" to "🍽️ Was esse ich?", "fridge" to "🧊 Kühlschrank", "gallery" to "🖼️ Foto wählen", "recipes" to "🍲 Rezepte", "own" to "📦 Lebensmittel", "fasting" to "⏳ Fasten", "news" to "✨ Neues", "refresh" to "🔄 Neu laden", "settings" to "⚙️ Einstellungen",
    ).filter { !(teen && it.first == "fasting") && (cycle || it.first != "cycle") }
    entries.chunked(2).forEach { two ->
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            two.forEach { (k, t) -> Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button) { onPick(k) }.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) { de.healthbuddy.app.ui.FitText(t, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, color = MaterialTheme.colorScheme.onSurface) } }
            if (two.size == 1) Box(Modifier.weight(1f))
        }
    }
    Text("Design", Modifier.padding(top = 16.dp), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
    DesignPicker(AppTheme.design, onDesign)
}

/** Die fünf Designs mit ihren Farben; wirkt sofort. */
@Composable
internal fun DesignPicker(selected: AppDesign, onPick: (AppDesign) -> Unit) = Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
    AppDesign.entries.forEach { t ->
        val sel = t == selected
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (sel) 1f else .5f))
                .then(if (sel) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                .clickable(onClickLabel = "Design ${t.label}") { onPick(t) }.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) { t.swatches.forEach { c -> Box(Modifier.size(24.dp).clip(CircleShape).background(c).border(1.5.dp, Color.White, CircleShape)) } }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(t.label + if (sel) " ✓" else "", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(t.hint, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
            }
        }
    }
}
