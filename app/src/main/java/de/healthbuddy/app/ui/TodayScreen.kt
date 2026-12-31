package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.records.MealType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import de.healthbuddy.app.DaySummary
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.WeightPoint
import de.healthbuddy.app.WorkoutEntry
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.motivation.computeMilestone
import de.healthbuddy.app.motivation.computeStreak
import de.healthbuddy.app.motivation.goalGirths
import de.healthbuddy.app.motivation.greeting
import de.healthbuddy.app.motivation.isWelcomeBack
import de.healthbuddy.app.motivation.stepFor
import java.time.LocalDate
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
private val dayFmt = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

internal enum class Manual { None, Food, Workout, Weight }

@Composable
fun TodayScreen(vm: MainViewModel, actions: ScreenActions, places: androidx.compose.runtime.saveable.SaveableStateHolder? = null) {
    val designed = AppTheme.design != AppDesign.CLASSIC
    var adjustOpen by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(Manual.None) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var review by remember { mutableStateOf(false) }
    var editFood by remember { mutableStateOf<de.healthbuddy.app.FoodEntry?>(null) }
    var manualMeal by remember { mutableStateOf<Int?>(null) }
    var manualName by remember { mutableStateOf("") }
    var pickTemplate by remember { mutableStateOf<de.healthbuddy.app.FoodEntry?>(null) }
    var recipesMeal by remember { mutableStateOf<Int?>(null) }
    var showRecipes by remember { mutableStateOf(false) }
    var editRecipe by remember { mutableStateOf<de.healthbuddy.app.food.Recipe?>(null) }
    var newRecipe by remember { mutableStateOf(false) }
    var showDishes by remember { mutableStateOf<Int?>(null) }
    var editBasket by remember { mutableStateOf<Int?>(null) }
    var pickCollect by remember { mutableStateOf(false) }
    var showOwnFoods by remember { mutableStateOf(false) }
    var editOwnFood by remember { mutableStateOf<de.healthbuddy.app.food.OwnFood?>(null) }
    var newOwnFood by remember { mutableStateOf(false) }
    // gescannter Barcode, dessen Werte gerade abgetippt werden
    var manualCode by remember { mutableStateOf("") }

    // Gescannt oder fotografiert und bekannt: nur noch die Menge fragen
    androidx.compose.runtime.LaunchedEffect(vm.chosenOwn) {
        val f = vm.chosenOwn ?: return@LaunchedEffect
        if (designed) {
            vm.ownToPage(f, vm.pendingMealType)
            vm.pendingMealType = null
            vm.chosenOwn = null
            return@LaunchedEffect
        }
        manualName = f.name; manualMeal = vm.pendingMealType; manualCode = ""; manual = Manual.Food
        vm.pendingMealType = null
        vm.chosenOwn = null
    }

    when {
        vm.health.availability != HealthConnectClient.SDK_AVAILABLE -> SetupBox(
            text = "Health Connect ist nicht installiert oder muss aktualisiert werden.",
            button = "Health Connect öffnen",
            onClick = actions.installHealthConnect,
        )
        !vm.hasPermissions -> SetupBox(
            text = "HealthBuddy braucht Zugriff auf Health Connect, um Schritte, Kalorien, Training und " +
                "Gewicht von deiner Uhr zu lesen und deine Einträge zu speichern.",
            button = "Zugriff erlauben",
            onClick = actions.requestHealthPermissions,
            // ohne die untere Leiste führt sonst kein Weg in die Einstellungen
            onSettings = if (designed) ({ vm.jumpTo(3) }) else null,
        )
        else -> {
            val home = buildHome(vm)
            // Leiste und Galerie gehören zu keiner bestimmten Mahlzeit: alte Auswahl vergessen
            val dayActions = ScreenActions(
                requestHealthPermissions = actions.requestHealthPermissions,
                installHealthConnect = actions.installHealthConnect,
                speak = { vm.forgetMeal(); actions.speak() },
                camera = { vm.forgetMeal(); actions.camera() },
                gallery = { vm.forgetMeal(); actions.gallery() },
            )
            var mealsCollapsed by remember { mutableStateOf(vm.prefs.mealsCollapsed) }
            if (designed) de.healthbuddy.app.ui.design.DesignHost(
                vm, home, actions, places,
                de.healthbuddy.app.ui.design.HostHooks(
                    workout = { manual = Manual.Workout },
                    editFood = { editFood = it },
                    review = { review = true },
                    recipes = { recipesMeal = it; showRecipes = true },
                    ownFoods = { manualMeal = it; showOwnFoods = true },
                    dishes = { showDishes = it },
                    adjust = { adjustOpen = true },
                    manual = { manualName = ""; manualCode = ""; manualMeal = it; manual = Manual.Food },
                ),
            ) else DayContent(
                update = vm.updater.offer,
                mealsCollapsed = mealsCollapsed,
                onMealsCollapsed = { mealsCollapsed = it; vm.prefs.mealsCollapsed = it },
                onOpenSleep = { vm.openDetail("sleep") },
                onOpenSport = { vm.openDetail("sport") },
                home = home,
                summary = vm.summary,
                goal = vm.prefs.dailyKcalGoal,
                stepGoal = vm.effectiveStepGoal,
                activeGoal = vm.prefs.activeGoalKcal,
                sleepGoalH = vm.prefs.sleepGoalHours,
                proteinGoal = vm.prefs.effectiveProteinG,
                sportCreditPct = vm.prefs.sportCreditPct,
                actions = dayActions,
                onManual = { if (it == Manual.Weight) vm.window = InfoWindow.Weight else { manualMeal = null; manualName = ""; manual = it } },
                onDeleteFood = { vm.deleteFood(it) },
                onAcceptAdjust = vm::acceptAdjust,
                onKeepGoal = vm::keepGoal,
                onDeleteWorkout = { vm.deleteWorkout(it) },
                onStepDone = vm::stepDone,
                onOtherStep = vm::otherStep,
                onQuickAdd = { vm.openQuickAdd(it) },
                basket = vm.basket,
                onBasket = { vm.basketOpen = true },
                onEditFood = { editFood = it },
                onCloseAdjust = vm::adjustSeen,
                yesterdayFoods = vm.yesterdayFoods,
                toReview = vm.toReview,
                onReview = { review = true },
                onResync = { vm.resync(actions.requestHealthPermissions) },
                readiness = vm.readiness,
                illness = vm.illness,
                waterMl = vm.waterOwnMl + vm.waterOtherMl,
                waterGoalMl = de.healthbuddy.app.analysis.Hydration.goalMl(
                    vm.prefs.sex, vm.prefs.age,
                    vm.summary.workouts.sumOf { java.time.Duration.between(it.start, it.end).toMinutes() }.toInt(),
                ),
                onWater = vm::addWater,
                week = vm.week?.takeIf { java.time.LocalDate.now().dayOfWeek.value >= 7 || java.time.LocalDate.now().dayOfWeek.value == 1 },
                onOpenWeek = { vm.openDetail("week") },
                onOpenRecovery = { vm.openDetail("recovery") },
                syncing = vm.loading,
                suggest = (vm.kcalLeft to vm.proteinLeft).takeIf {
                    vm.summary.foods.isNotEmpty() && java.time.LocalTime.now().hour >= 16 &&
                        (vm.kcalLeft >= 150 || vm.prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN)
                },
                onSuggest = { vm.suggestOpen = true },
                onOpenCoach = { vm.openDetail("coach") },
                fasting = vm.fastingState(),
                onOpenFasting = { vm.openDetail("fasting") },
                trendTile = trendTileValue(vm.trend),
                onOpenTrend = { vm.openDetail("trend") },
                onOpenProtein = { vm.openDetail("protein") },
                onOpenBody = { vm.jumpTo(2) },
                mind = MindTiles(
                    de.healthbuddy.app.mind.moodWord(vm.mindLog.on(java.time.LocalDate.now()).mood) ?: "",
                    vm.cycle()?.let { c -> with(de.healthbuddy.app.ui.design.CycleWords) { c.day() to c.next() } },
                ) { vm.openDetail(it) },
                onScan = { vm.forgetMeal(); startBarcodeScan(context) { code -> vm.scanned(code) } },
            )
            if (adjustOpen) home.adjustNote?.let { note ->
                SheetDialog({ adjustOpen = false }) {
                    if (home.adjustOfferKcal > 0) AdjustOfferCard(note, home.adjustOfferKcal, home.adjustOldKcal, { vm.acceptAdjust(); adjustOpen = false }, { vm.keepGoal(); adjustOpen = false })
                    else InfoCard("🔄", "Dein Tagesziel wurde angepasst", note, Color(0xFFF3EEFF)) { vm.adjustSeen(); adjustOpen = false }
                }
            }
            val m = home.milestone
            val due = m != null && vm.prefs.planDone && if (m.goalReached) vm.prefs.celebratedKg < de.healthbuddy.app.motivation.GOAL_CELEBRATED
                else m.reachedKg > vm.prefs.celebratedKg
            if (m != null && due && vm.window != InfoWindow.News && vm.window != InfoWindow.Update) {
                MilestoneDialog(home) { vm.celebrated(if (m.goalReached) de.healthbuddy.app.motivation.GOAL_CELEBRATED else m.reachedKg) }
            }
        }
    }

    // Etwas dazulegen oder mit einem zweiten Tipp wieder herausnehmen
    fun toggleDish(t: de.healthbuddy.app.food.FoodTemplate, meal: Int) =
        if (t.key in vm.basket.keys) vm.changeBasket(vm.basket.removeKey(t.key)) else vm.changeBasket(vm.basket.add(listOf(de.healthbuddy.app.food.BasketItem(t)), meal))
    fun pickDish(t: de.healthbuddy.app.food.FoodTemplate, meal: Int) {
        pickTemplate = de.healthbuddy.app.FoodEntry("", t.name, t.kcal, java.time.Instant.now(), meal, true, t.proteinG, t.carbsG, t.fatG, t.sugarG)
        pickCollect = true
    }

    // Die Designs haben statt des Eintragen-Fensters eine eigene Essensseite
    if (designed) androidx.compose.runtime.LaunchedEffect(vm.quickMeal) { vm.quickMeal?.let { de.healthbuddy.app.ui.design.openFoodPage(vm, it) } }
    else vm.quickMeal?.let { meal ->
        QuickAddDialog(
            mealType = meal,
            mealLabel = HealthConnectManager.mealName(meal),
            favorites = vm.favorites,
            recent = remember(vm.favorites, vm.recentFoods, vm.dishes, vm.ownFoods) {
                de.healthbuddy.app.food.Dishes.short(vm.favorites, vm.recentFoods, vm.dishes, own = vm.ownFoods.map { it.key }.toSet())
            },
            yesterday = vm.beforeFoods.filter { it.mealType == meal || (meal == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) },
            onTemplate = { toggleDish(it, meal) },
            onPick = { t -> pickDish(t, meal); vm.quickMeal = null },
            onQuick = { n -> manualName = n; manualMeal = meal; vm.quickMeal = null; manual = Manual.Food },
            onToggleFavorite = { vm.toggleFavorite(it) },
            onCopyYesterday = {
                vm.collect(vm.beforeFoods.filter { it.mealType == meal || (meal == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) }.map { it.asTemplate() }, meal)
            },
            onSpeak = { vm.pendingMealType = meal; vm.quickMeal = null; actions.speak() },
            onPhoto = { vm.pendingMealType = meal; vm.quickMeal = null; actions.camera() },
            onManual = { manualName = ""; manualMeal = meal; vm.quickMeal = null; manual = Manual.Food },
            onDismiss = { vm.quickMeal = null; vm.endEntry() },
            day = vm.entryDay,
            onDay = vm::chooseDay,
            onBarcode = {
                vm.pendingMealType = meal; vm.quickMeal = null
                startBarcodeScan(context) { code -> vm.scanned(code) }
            },
            onOwnFoods = { manualMeal = meal; vm.quickMeal = null; showOwnFoods = true },
            onRecipes = { recipesMeal = meal; vm.quickMeal = null; showRecipes = true },
            onMenu = { vm.menuMeal = meal; vm.quickMeal = null; actions.menuCamera() },
            basket = vm.basket,
            onNext = { vm.quickMeal = null; vm.basketOpen = true },
            dishCount = de.healthbuddy.app.food.Dishes.visible(vm.dishes).size,
            onDishes = { vm.quickMeal = null; showDishes = meal },
        )
    }

    showDishes?.let { meal ->
        SheetDialog({ showDishes = null; vm.quickMeal = meal }) {
            DishesCard(
                meal, vm.dishes, vm.favorites, vm.basket,
                onPick = { t -> showDishes = null; if (designed) vm.collectToPage(t, meal) else pickDish(t, meal) },
                onAdd = { toggleDish(it, meal) },
                onToggleFavorite = { vm.toggleFavorite(it) },
                onForget = { vm.forgetDish(it) },
                onNext = { showDishes = null; vm.basketOpen = true },
                onClose = { showDishes = null; vm.quickMeal = meal },
            )
        }
    }

    if (vm.basketOpen && !vm.basket.isEmpty) {
        SheetDialog({ vm.basketOpen = false }) {
            BasketCard(
                vm.basket,
                onEdit = { editBasket = it },
                onRemove = { vm.changeBasket(vm.basket.removeAt(it)) },
                onMore = { vm.basketOpen = false; vm.quickMeal = vm.basket.meal },
                onWhen = { meal, at -> vm.changeBasket(vm.basket.copy(meal = meal, at = at.toEpochMilli())) },
                onSave = { if (designed) de.healthbuddy.app.ui.design.saveFromDesign(vm) else vm.saveBasket() },
                onDiscard = vm::discardBasket,
                onClose = { vm.basketOpen = false },
            )
        }
    }
    editBasket?.let { i ->
        val f = vm.basket.entries().getOrNull(i)
        if (f != null) FoodDialog(
            initial = f,
            mealType = f.mealType,
            onDismiss = { editBasket = null },
            onSave = { vm.changeBasket(vm.basket.replace(i, it.asTemplate())); editBasket = null },
            collect = "Übernehmen",
        )
    }

    if (showOwnFoods) {
        OwnFoodsDialog(
            vm.ownFoods,
            onPick = { showOwnFoods = false; if (designed) vm.ownToPage(it, manualMeal) else { manualName = it.name; manual = Manual.Food } },
            onEdit = { editOwnFood = it },
            onNew = { newOwnFood = true },
            onClose = { showOwnFoods = false; vm.backToBasket() },
            onPhoto = { vm.pendingMealType = manualMeal; showOwnFoods = false; actions.labelCamera("") },
        )
    }

    when (val l = vm.label) {
        de.healthbuddy.app.LabelState.Idle -> Unit
        is de.healthbuddy.app.LabelState.Missing -> SheetDialog(vm::dismissLabel) {
            LabelMissingCard(
                l,
                onPhoto = { actions.labelCamera(l.code) },
                onType = {
                    manualName = l.item?.name.orEmpty(); manualMeal = vm.pendingMealType; manualCode = l.code
                    vm.dismissLabel(); manual = Manual.Food
                },
                onSpeak = { vm.label = de.healthbuddy.app.LabelState.Idle; actions.speak() },
                onClose = vm::dismissLabel,
                onRetry = { l.retry?.invoke() ?: vm.scanned(l.code) },
                onTake = { l.item?.let { vm.takeProduct(it, l.code) } },
            )
        }
        is de.healthbuddy.app.LabelState.Check -> SheetDialog(vm::dismissLabel) {
            LabelCheckCard(
                l.reading, l.photo, l.code, vm.ownFoods,
                onSave = vm::saveLabel, onRetake = { actions.labelCamera(l.code) }, onClose = vm::dismissLabel,
            )
        }
    }
    if (newOwnFood || editOwnFood != null) {
        OwnFoodEditorDialog(
            editOwnFood, vm.ownFoods,
            onSave = { vm.saveOwnFood(it); newOwnFood = false; editOwnFood = null },
            onDelete = { vm.deleteOwnFood(it); editOwnFood = null },
            onClose = { newOwnFood = false; editOwnFood = null },
        )
    }

    // beim Lesen und Prüfen eines Fotos ist die Liste weg, danach kommt sie wieder
    if ((showRecipes || vm.recipesOpen) && !vm.recipeReading && vm.recipeShot == MainViewModel.RecipeShot.Idle) {
        RecipesDialog(
            vm.recipes,
            onAdd = { r, n -> vm.collect(listOf(r.template(n)), recipesMeal); showRecipes = false; vm.recipesOpen = false },
            onEdit = { editRecipe = it },
            onNew = { newRecipe = true },
            onClose = { showRecipes = false; vm.recipesOpen = false; vm.backToBasket() },
            onPhoto = actions.recipeCamera, onGallery = actions.recipeGallery,
        )
    }
    RecipePhotoFlow(vm, recipesMeal, actions) { showRecipes = false; vm.recipesOpen = false }
    if (newRecipe || editRecipe != null) {
        RecipeEditorDialog(
            editRecipe, calc = vm::calcIngredients,
            onSave = { vm.saveRecipe(it); newRecipe = false; editRecipe = null },
            onDelete = { vm.deleteRecipe(it); editRecipe = null },
            onClose = { newRecipe = false; editRecipe = null },
        )
    }
    if (vm.suggestOpen) {
        SuggestDialog(
            vm.kcalLeft, vm.proteinLeft, vm.prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN,
            vm.suggestions(), vm.aiIdeas, vm.ideasBusy, vm.ideasError,
            onAdd = { vm.addTemplate(it, null); vm.suggestOpen = false },
            onPick = { t ->
                pickTemplate = de.healthbuddy.app.FoodEntry("", t.name, t.kcal, java.time.Instant.now(), HealthConnectManager.guessMealType(), true, t.proteinG, t.carbsG, t.fatG, t.sugarG)
                pickCollect = false
                vm.suggestOpen = false
            },
            onAskAi = vm::askIdeas,
            onClose = { vm.suggestOpen = false },
            onFridge = { vm.suggestOpen = false; actions.fridgeCamera() },
        )
    }

    pickTemplate?.let { f ->
        FoodDialog(
            initial = f,
            mealType = f.mealType,
            onDismiss = { pickTemplate = null; if (pickCollect) vm.quickMeal = f.mealType },
            onSave = { if (pickCollect) vm.collect(listOf(it.asTemplate()), f.mealType) else vm.saveFood(it); pickTemplate = null },
            collect = if (pickCollect) "Dazulegen" else null,
        )
    }

    if (review) {
        val list = vm.toReview
        if (list.isEmpty()) review = false
        else ReviewDialog(list, onOk = { vm.confirmReview(it) }, onEdit = { editFood = it }, onDismiss = { review = false })
    }

    editFood?.let { f ->
        FoodDialog(
            initial = f,
            mealType = f.mealType,
            onDismiss = { editFood = null },
            onSave = { vm.saveFood(it, replaceId = f.id); editFood = null },
        )
    }

    when (manual) {
        Manual.Food -> FoodDialog(
            initial = null,
            mealType = manualMeal,
            onDismiss = { manual = Manual.None; manualName = ""; manualCode = ""; vm.backToBasket() },
            onSave = {
                val t = it.asTemplate()
                when {
                    !designed -> vm.collect(listOf(t), manualMeal)
                    vm.basket.isEmpty -> de.healthbuddy.app.ui.design.enterFromDesign(vm, t, manualMeal)
                    else -> vm.collectToPage(t, manualMeal)
                }
                manual = Manual.None; manualName = ""; manualCode = ""
            },
            later = if (!designed) null else AmountLater(
                first = vm.basket.isEmpty,
                next = { t, p ->
                    p?.let(vm::pickProduct)
                    manual = Manual.None; manualName = ""; manualCode = ""
                    vm.collectToPage(t, manualMeal)
                },
                own = { f ->
                    manual = Manual.None; manualName = ""; manualCode = ""
                    vm.ownToPage(f, manualMeal)
                },
                more = { t ->
                    manual = Manual.None; manualName = ""; manualCode = ""
                    vm.collectToPage(t, manualMeal, more = true)
                },
            ),
            initialName = manualName,
            templates = vm.favorites + de.healthbuddy.app.food.Dishes.find(vm.dishes, "", de.healthbuddy.app.food.Dishes.Sort.OFTEN).map { it.food },
            ownFoods = vm.ownFoods,
            onSaveOwn = { vm.saveOwnFood(if (manualCode.isBlank()) it else it.copy(code = manualCode)) },
            onAskAi = { text ->
                vm.pendingMealType = manualMeal ?: vm.basket.meal.takeIf { !vm.basket.isEmpty }
                manual = Manual.None; manualName = ""; manualCode = ""
                vm.analyzeText(text, fromVoice = false)
            },
            collect = "Dazulegen",
            market = Market(
                vm.market.products,
                online = { q -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { de.healthbuddy.app.ai.OpenFoodFacts.find(q) } },
                onScan = {
                    vm.pendingMealType = manualMeal ?: vm.basket.meal.takeIf { !vm.basket.isEmpty }
                    manual = Manual.None; manualName = ""; manualCode = ""
                    startBarcodeScan(context) { code -> vm.scanned(code) }
                },
            ),
        )
        Manual.Workout -> WorkoutDialog(
            onDismiss = { manual = Manual.None },
            onSave = { sport, minutes, kcal, start ->
                vm.addWorkout(sport.type, minutes, kcal, start)
                vm.prefs.recentSports = de.healthbuddy.app.sport.SportCatalog.remember(vm.prefs.recentSports, sport.key)
                manual = Manual.None
            },
            existing = vm.summary.workouts,
            weightKg = vm.weights.lastOrNull()?.kg ?: vm.prefs.startWeightKg.toDouble().takeIf { it > 0 } ?: 80.0,
            recentKeys = vm.prefs.recentSports,
            strengthDone = vm.strengthWeek,
            strengthGoal = vm.prefs.strengthPerWeek,
            restKcalPerDay = vm.restKcalPerDay(),
        )
        // Gewicht öffnet das gemeinsame Fenster (InfoWindows)
        Manual.Weight, Manual.None -> Unit
    }
}

/** Sammelt die Daten für den motivierenden Startbildschirm. */
@Composable
private fun buildHome(vm: MainViewModel): HomeData {
    @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion  // neu lesen, wenn sich Einstellungen ändern
    val today = LocalDate.now()
    val logged = (vm.loggedDays + vm.history.filter { it.eatenKcal > 0 }.map { it.date }).toMutableSet()
    if (vm.summary.eatenKcal > 0) logged += today
    val body = vm.body
    val latestKg = vm.weights.lastOrNull()?.kg
    val target = vm.prefs.targetWeightKg.toDouble()
    val direction = vm.prefs.direction
    val nights = vm.sleepNights
    return HomeData(
        name = vm.prefs.userName,
        greeting = greeting(java.time.LocalTime.now().hour),
        streak = computeStreak(logged, today),
        milestone = computeMilestone(vm.prefs.startWeightKg.toDouble(), vm.weights, weightTrendPerWeek(vm.weights), direction, target),
        girths = body.lastOrNull()?.values,
        firstGirths = body.firstOrNull()?.values,
        goalGirths = body.lastOrNull()?.values?.let { goalGirths(it, latestKg, target) },
        step = stepFor(today, vm.prefs.stepShift, direction),
        stepDone = vm.prefs.stepDoneDate == today.toString(),
        strengthDone = vm.strengthWeek,
        strengthGoal = vm.prefs.strengthPerWeek,
        enduranceMin = vm.enduranceWeek,
        enduranceGoal = vm.prefs.enduranceMinutesGoal,
        direction = direction,
        welcomeBack = isWelcomeBack(logged, today),
        simple = vm.prefs.simpleMode,
        showPrevious = vm.prefs.showPreviousOutline,
        sleepHint = if (nights.size >= 3 && nights.all { it < 7 * 60 }) {
            if (direction == de.healthbuddy.app.goal.GoalDirection.LOSE)
                "Drei Nächte unter 7 Stunden. Wenig Schlaf kostet im Defizit Muskeln und macht hungrig. Heute lieber früher ins Bett, ein kleineres Defizit ist heute völlig okay."
            else "Drei Nächte unter 7 Stunden. Im Schlaf bauen sich Muskeln auf. Heute lieber früher ins Bett."
        } else null,
        hungerHint = de.healthbuddy.app.analysis.SleepHungerAnalysis.todayHint(
            nights.firstOrNull(), vm.sleepHunger, direction != de.healthbuddy.app.goal.GoalDirection.GAIN,
        ),
        weightHint = de.healthbuddy.app.analysis.Hydration.waterWeightHint(
            vm.weights.map { it.time.atZone(java.time.ZoneId.systemDefault()).toLocalDate() to it.kg },
        ),
        adjustNote = vm.prefs.lastAdjustText.takeIf { !vm.prefs.adjustSeen && it.isNotBlank() },
        adjustOfferKcal = vm.prefs.pendingAdjustKcal,
        adjustOldKcal = vm.prefs.dailyKcalGoal,
    )
}

@Composable
private fun SetupBox(text: String, button: String, onClick: () -> Unit, onSettings: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        SectionCard("Willkommen bei HealthBuddy", Icons.Default.Favorite, Palette.Steps) {
            Text(text)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onClick) { Text(button) }
            onSettings?.let { androidx.compose.material3.TextButton(onClick = it) { Text("Einstellungen") } }
        }
    }
}

@Composable
internal fun DayContent(
    home: HomeData,
    summary: DaySummary,
    goal: Int,
    actions: ScreenActions,
    onManual: (Manual) -> Unit,
    onDeleteFood: (de.healthbuddy.app.FoodEntry) -> Unit,
    onDeleteWorkout: (WorkoutEntry) -> Unit,
    onStepDone: () -> Unit,
    onOtherStep: () -> Unit,
    hour: Int = java.time.LocalTime.now().hour,
    stepGoal: Int = 10000,
    activeGoal: Int = 500,
    sleepGoalH: Float = 8f,
    proteinGoal: Int = 130,
    sportCreditPct: Int = 50,
    onQuickAdd: (Int) -> Unit = {},
    onEditFood: (de.healthbuddy.app.FoodEntry) -> Unit = {},
    onCloseAdjust: () -> Unit = {},
    onAcceptAdjust: () -> Unit = {},
    onKeepGoal: () -> Unit = {},
    yesterdayFoods: List<de.healthbuddy.app.FoodEntry> = emptyList(),
    onOpenSleep: () -> Unit = {},
    onOpenSport: () -> Unit = {},
    onResync: (() -> Unit)? = null,
    syncing: Boolean = false,
    readiness: de.healthbuddy.app.analysis.Readiness? = null,
    onOpenRecovery: () -> Unit = {},
    illness: de.healthbuddy.app.analysis.IllnessWarning? = null,
    waterMl: Int = 0,
    waterGoalMl: Int = 2000,
    onWater: ((Int) -> Unit)? = null,
    week: de.healthbuddy.app.analysis.WeekReport? = null,
    onOpenWeek: () -> Unit = {},
    /** 0 = bisher, 1 = Essen oben + wischbare Zeile, 2 = Essen oben + Raster. */
    layout: Int = 2,
    /** KI-geschätzte Einträge von heute, abends zum kurzen Prüfen. */
    toReview: List<de.healthbuddy.app.FoodEntry> = emptyList(),
    onReview: () -> Unit = {},
    /** Gesammeltes Essen, das noch nicht eingetragen ist. */
    basket: de.healthbuddy.app.food.Basket = de.healthbuddy.app.food.Basket(),
    onBasket: () -> Unit = {},
    /** Mahlzeiten-Karte ganz zugeklappt (nur Kopfzeile mit Summe). */
    mealsCollapsed: Boolean = false,
    onMealsCollapsed: (Boolean) -> Unit = {},
    /** Noch frei (kcal) und fehlendes Eiweiß, wenn abends Ideen angeboten werden. */
    suggest: Pair<Double, Double>? = null,
    onSuggest: () -> Unit = {},
    onOpenCoach: (() -> Unit)? = null,
    fasting: de.healthbuddy.app.analysis.FastingState? = null,
    onOpenFasting: () -> Unit = {},
    trendTile: String? = null,
    onOpenTrend: () -> Unit = {},
    onOpenProtein: () -> Unit = {},
    onOpenBody: () -> Unit = {},
    mind: MindTiles? = null,
    /** Neue App-Version, die auf GitHub bereitliegt. */
    update: de.healthbuddy.app.update.UpdateInfo? = null,
    onScan: () -> Unit = {},
) {
    val openWindow = LocalOpenWindow.current
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val s = summary
    // Erledigter kleiner Schritt: kurz „Geschafft“ zeigen, dann verschwindet die Karte (auch nach dem Neustart)
    var stepCheer by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(stepCheer) {
        if (stepCheer) { kotlinx.coroutines.delay(2500); stepCheer = false }
    }
    val showStep = !home.stepDone || stepCheer
    val stepDone = { stepCheer = true; onStepDone() }
    // Sport zählt nicht im Grundbedarf: an Trainingstagen gibt es einen Teil der gemessenen Sport-kcal dazu
    val credit = s.workoutKcal * sportCreditPct / 100.0
    val budget = goal + credit
    val free = budget - s.eatenKcal
    val gain = home.direction == de.healthbuddy.app.goal.GoalDirection.GAIN
    val rings = dayRings(
        s.eatenKcal, budget, s.activeBurnedKcal, activeGoal, s.steps, stepGoal,
        s.sleepMinutes, sleepGoalH, actions.requestHealthPermissions,
        proteinG = s.proteinG, proteinGoal = proteinGoal, direction = home.direction,
    ).map { r ->
        // Antippen öffnet die Analyse-Seite (Schlaf ohne Recht fragt weiter nach dem Recht)
        when {
            r.label == "Schlaf" && r.onClick == null -> r.copy(onClick = onOpenSleep)
            r.label == "Aktivität" -> r.copy(onClick = onOpenSport)
            r.label == "Eiweiß" -> r.copy(onClick = onOpenProtein)
            r.label == "Schritte" -> r.copy(onClick = { openWindow(InfoWindow.Steps) })
            else -> r
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 96.dp),
        ) {
            item {
                HomeHeader(home, onResync, syncing, onStreak = {
                    // „Diese Woche“ steht ganz unten; im Einfach-Modus gibt es die Karte nicht
                    if (home.simple) openWindow(
                        InfoWindow.Explain("🔥", "Deine Serie", "Jeder Tag mit einem Eintrag zählt. Ein Tag Pause pro Woche ist mit dem Joker okay.",
                            value = "${home.streak.days} ${if (home.streak.days == 1) "Tag" else "Tage"}"),
                    ) else scope.launch { list.animateScrollToItem((list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) }
                })
            }
            update?.let { u -> item { UpdateStrip(u) { openWindow(InfoWindow.Update) } } }
            item {
                HeroRings(
                    home, rings,
                    centerValue = String.format(Locale.GERMANY, "%,.0f", kotlin.math.abs(free)),
                    centerLabel = when {
                        gain && free > 0 -> "kcal bis zum Ziel"
                        gain -> "kcal über dem Ziel 🎉"
                        free >= 0 -> "kcal frei"
                        else -> "kcal über Plan"
                    },
                    onDay = { openWindow(InfoWindow.Today) }, onBody = onOpenBody, onSport = onOpenSport,
                    onWeight = { openWindow(InfoWindow.Weight) }, onMedal = { openWindow(InfoWindow.Medal) },
                )
            }
            if (credit >= 1) item {
                Text(
                    String.format(Locale.GERMANY, "inkl. +%,.0f kcal für dein Training (%d %% der Uhr-Messung)", credit, sportCreditPct),
                    fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable(onClickLabel = "Tagesrechnung ansehen") { openWindow(InfoWindow.Today) }.padding(vertical = 4.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            if (layout == 0) week?.let { w -> item { WeekHomeCard(w, home.direction == de.healthbuddy.app.goal.GoalDirection.GAIN, onOpenWeek) } }
            if (layout == 0) illness?.let { w -> item { IllnessCard(w, onOpenRecovery) } }
            if (home.welcomeBack) item {
                InfoCard("👋", "Schön, dass du wieder da bist", "Pausen gehören dazu. Trag heute einfach eine Mahlzeit ein, das reicht für den Neustart.", Color(0xFFEAF3FF))
            }
            home.adjustNote?.let { note ->
                item {
                    if (home.adjustOfferKcal > 0) AdjustOfferCard(note, home.adjustOfferKcal, home.adjustOldKcal, onAcceptAdjust, onKeepGoal)
                    else InfoCard("🔄", "Dein Tagesziel wurde angepasst", note, Color(0xFFF3EEFF), onCloseAdjust)
                }
            }
            if (layout != 0) {
                if (!basket.isEmpty) item { BasketBanner(basket, onBasket) }
                if (toReview.isNotEmpty() && hour >= 18) item { ReviewBanner(toReview.size, onReview) }
                item {
                    MealsCard(
                        s, budget, hour, onAdd = onQuickAdd, onManual = { onManual(Manual.Food) }, onGallery = actions.gallery,
                        onWeight = { onManual(Manual.Weight) }, onDelete = onDeleteFood, onEdit = onEditFood,
                        collapsed = mealsCollapsed, onCollapsed = onMealsCollapsed, proteinGoal = proteinGoal,
                    )
                }
                suggest?.let { (k, p) -> item { SuggestBanner(k, p, home.simple, onSuggest) } }
                item {
                    val ins = buildInsights(
                        layout, s, rings, readiness, illness, home, week, gain, waterMl, waterGoalMl, onWater,
                        onOpenRecovery, onOpenSleep, onOpenSport, onOpenWeek,
                        fasting, onOpenFasting, trendTile, onOpenTrend, onOpenCoach, openWindow, mind,
                    )
                    if (layout == 1) InsightStrip(ins) else InsightGrid(ins)
                }
                if (layout == 1 && !home.simple) item { RingLegend(rings) }
                home.hungerHint?.let { (t, txt) -> item { InfoCard("🥱", t, txt, Color(0xFFFFF1E0)) } }
                if (home.hungerHint == null) home.sleepHint?.let { hint -> item { InfoCard("🌙", "Mehr Schlaf hilft", hint, Color(0xFFF1EBFD)) } }
                if (yesterdayFoods.isNotEmpty()) item { YesterdayCard(yesterdayFoods, onDeleteFood, onEditFood) }
                if (!home.simple && s.workouts.isNotEmpty()) item {
                    SoftCard {
                        Text("Training heute", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        s.workouts.forEach { w ->
                            val minutes = java.time.Duration.between(w.start, w.end).toMinutes()
                            EntryRow(
                                title = w.title,
                                subtitle = "${timeFmt.format(w.start)} · ${if (w.ownEntry) "eingetragen" else "von der Uhr"}" +
                                    if (w.kcal >= 1) " · ${if (w.kcalEstimated) "≈ " else ""}${w.kcal.roundToInt()} kcal" else "",
                                value = "$minutes min",
                                onDelete = if (w.ownEntry) ({ onDeleteWorkout(w) }) else null,
                            )
                        }
                        androidx.compose.material3.TextButton(onClick = onOpenSport) { Text("Pulszonen und Fortschritt ansehen ›") }
                    }
                }
                if (showStep) item { SmallStepCard(home.step, home.stepDone, stepDone, onOtherStep) }
                if (!home.simple) item { WeekCard(home.streak) { openWindow(InfoWindow.Day(it)) } }
            }
            if (layout == 0) readiness?.let { r -> item { RecoveryHomeCard(r, onOpenRecovery) } }
            if (layout == 0) home.weightHint?.let { (t, txt) -> item { InfoCard("💧", t, txt, Color(0xFFE6F4FD)) } }
            if (layout == 0 && !home.simple) item { RingLegend(rings) }
            if (layout == 0) item {
                MealsCard(
                    s, budget, hour, onAdd = onQuickAdd, onManual = { onManual(Manual.Food) }, onGallery = actions.gallery,
                    onWeight = { onManual(Manual.Weight) }, onDelete = onDeleteFood, onEdit = onEditFood,
                        collapsed = mealsCollapsed, onCollapsed = onMealsCollapsed, proteinGoal = proteinGoal,
                )
            }
            if (layout == 0 && onWater != null) item { WaterCard(waterMl, waterGoalMl, onWater) }
            if (layout == 0 && showStep) item { SmallStepCard(home.step, home.stepDone, stepDone, onOtherStep) }
            if (layout == 0 && !home.simple) item { WeekCard(home.streak) { openWindow(InfoWindow.Day(it)) } }
        }
        ActionPill(
            onPhoto = actions.camera, onScan = onScan, onSpeak = actions.speak, onSport = { onManual(Manual.Workout) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
        )
    }
}

/**
 * Mahlzeit mit Anteil am Tagesziel. Übliche Ernährungsempfehlung: Frühstück 20–25 %, Mittag
 * 30–35 %, Abend 25–30 %, Zwischenmahlzeiten 10–15 %. Mehr am Tag als am späten Abend hilft
 * beim Abnehmen eher (Studien zu Mahlzeiten-Timing).
 */
private data class MealSlot(val type: Int, val label: String, val icon: String, val tint: Color, val share: Double, val bar: Color)

private val mealSlots: List<MealSlot>
    get() {
        val c = AppTheme.colors
        return listOf(
            MealSlot(MealType.MEAL_TYPE_BREAKFAST, "Frühstück", "🥐", c.mealTints[0], 0.25, c.mealBars[0]),
            MealSlot(MealType.MEAL_TYPE_LUNCH, "Mittag", "🍝", c.mealTints[1], 0.35, c.mealBars[1]),
            MealSlot(MealType.MEAL_TYPE_DINNER, "Abendessen", "🍲", c.mealTints[2], 0.30, c.mealBars[2]),
            MealSlot(MealType.MEAL_TYPE_SNACK, "Snacks", "🍎", c.mealTints[3], 0.10, c.mealBars[3]),
        )
    }

/** „520 / 540 kcal“ mit dünnem Balken; drüber wird es bernsteinfarben, nie rot. */
@Composable
private fun MealBudget(eaten: Double, target: Double, color: Color) {
    val over = eaten > target * 1.05
    Column(Modifier.padding(top = 2.dp)) {
        Text(
            String.format(Locale.GERMANY, "%,.0f / %,.0f kcal", eaten, target) + if (over) String.format(Locale.GERMANY, " · +%,.0f", eaten - target) else "",
            fontSize = 11.sp, color = if (over) Color(0xFFB7791F) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.padding(top = 3.dp).fillMaxWidth(0.9f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(color.copy(alpha = 0.15f))) {
            Box(
                Modifier.fillMaxWidth((eaten / target).coerceIn(0.0, 1.0).toFloat()).height(5.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (over) Color(0xFFF2B544) else color),
            )
        }
    }
}

/** Mahlzeiten nach Frühstück, Mittag, Abend und Snacks; fehlende Hauptmahlzeiten mit Plus. */
@Composable
internal fun MealsCard(
    s: DaySummary, budget: Double, hour: Int, onAdd: (Int) -> Unit, onManual: () -> Unit, onGallery: () -> Unit, onWeight: () -> Unit,
    onDelete: (de.healthbuddy.app.FoodEntry) -> Unit, onEdit: (de.healthbuddy.app.FoodEntry) -> Unit,
    openMeal: Int? = null,
    collapsed: Boolean = false,
    onCollapsed: (Boolean) -> Unit = {},
    proteinGoal: Int = 130,
) {
    // Offen ist die Mahlzeit, bei der zuletzt eingetragen wurde (sonst die nach Uhrzeit); der Rest ist zugeklappt
    val slotOf = { t: Int -> if (t == MealType.MEAL_TYPE_UNKNOWN) MealType.MEAL_TYPE_SNACK else t }
    val defaultOpen = openMeal ?: s.foods.maxByOrNull { it.time }?.mealType?.let(slotOf)
        ?: de.healthbuddy.app.HealthConnectManager.guessMealType()
    var open by remember(defaultOpen) { mutableStateOf(setOf(defaultOpen)) }
    SoftCard(accent = AppTheme.colors.kcal) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp))
                .background(AppTheme.colors.kcal.copy(alpha = 0.12f)).padding(start = 10.dp)
                .clickable(onClickLabel = if (collapsed) "Mahlzeiten aufklappen" else "Mahlzeiten zuklappen") { onCollapsed(!collapsed) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🍽️  Mahlzeiten", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(
                String.format(Locale.GERMANY, "  %,.0f / %,.0f kcal", s.eatenKcal, budget), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
            )
            Text(if (collapsed) "▾" else "▴", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp))
        }
        if (collapsed) {
            // zugeklappt: eine Zeile mit den vier Mahlzeiten; leere öffnen die Eingabe, die anderen zeigen ihre Einträge
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                mealSlots.forEach { slot ->
                    val kcal = s.foods.filter { f -> f.mealType == slot.type || (slot.type == MealType.MEAL_TYPE_SNACK && f.mealType == MealType.MEAL_TYPE_UNKNOWN) }.sumOf { it.kcal }
                    Row(
                        Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).background(slot.tint)
                            .clickable(onClickLabel = if (kcal > 0) "${slot.label} ansehen" else "${slot.label} eintragen") {
                                // mit Einträgen: genau diese Mahlzeit aufklappen
                                if (kcal > 0) { open = setOf(slot.type); onCollapsed(false) } else onAdd(slot.type)
                            }.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(slot.icon, fontSize = 13.sp)
                        FitText(
                            if (kcal > 0) " ${kcal.roundToInt()}" else " +", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                            color = if (kcal > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            return@SoftCard
        }
        Text(
            "Empfohlene Aufteilung: Frühstück 25 %, Mittag 35 %, Abend 30 %, Snacks 10 %",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        mealSlots.forEach { slot ->
            val items = s.foods.filter { f ->
                f.mealType == slot.type || (slot.type == MealType.MEAL_TYPE_SNACK && f.mealType == MealType.MEAL_TYPE_UNKNOWN)
            }
            val target = budget * slot.share
            // Snacks haben keinen eigenen Eiweiß-Richtwert
            val proteinTarget = if (slot.type == MealType.MEAL_TYPE_SNACK) null else de.healthbuddy.app.food.Protein.mealTarget(proteinGoal)
            val isOpen = slot.type in open
            // die ganze Zeile zählt, nicht nur Name oder Plus
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).clickable(
                    onClickLabel = when { items.isEmpty() -> "${slot.label} eintragen"; isOpen -> "${slot.label} zuklappen"; else -> "${slot.label} aufklappen" },
                ) {
                    if (items.isEmpty()) onAdd(slot.type) else open = if (isOpen) open - slot.type else open + slot.type
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(slot.tint), contentAlignment = Alignment.Center) {
                    Text(slot.icon, fontSize = 16.sp)
                }
                Spacer(Modifier.width(10.dp))
                if (items.isEmpty()) {
                    Column(Modifier.weight(1f)) {
                        Text(slot.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MealBudget(0.0, target, slot.bar)
                        if (proteinTarget != null) MealProtein(0.0, proteinTarget)
                    }
                    Box(
                        Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) { Text("+", fontWeight = FontWeight.ExtraBold) }
                    }
                } else {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(slot.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    (if (isOpen) "  ▴" else "  ▾ ${items.size} ${if (items.size == 1) "Eintrag" else "Einträge"}"),
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(
                                Modifier.padding(start = 4.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                                    .clickable { onAdd(slot.type) }.padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("+ mehr", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
                        }
                        MealBudget(items.sumOf { it.kcal }, target, slot.bar)
                        MealProtein(items.sumOf { it.proteinG }, proteinTarget)
                        if (isOpen) items.forEach { f ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = if (f.ownEntry) Modifier.clickable { onEdit(f) } else Modifier,
                            ) {
                                Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
                                    Text("${f.name} · ${timeFmt.format(f.time)}", fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (f.proteinG > 0) Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        ProteinPill(f.kcal, f.proteinG)
                                        Text("  ${f.proteinG.roundToInt()} g Eiweiß", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text("${f.kcal.roundToInt()}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (f.ownEntry) {
                                    Box(
                                        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "${f.name} löschen") { onDelete(f) },
                                        contentAlignment = Alignment.Center,
                                    ) { Text("✕", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                            }
                        }
                    }
                    Text("${items.sumOf { it.kcal }.roundToInt()}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onManual, modifier = Modifier.weight(1f)) { FitText("✍️ Von Hand", maxLines = 1) }
            TextButton(onClick = onGallery, modifier = Modifier.weight(1f)) { FitText("🖼️ Galerie", maxLines = 1) }
            TextButton(onClick = onWeight, modifier = Modifier.weight(1f)) { FitText("⚖️ Gewicht", maxLines = 1) }
        }
    }
}

/** Einträge von gestern: zum Korrigieren nachträglicher Einträge (z. B. Snack von 23:45). */
@Composable
internal fun YesterdayCard(
    foods: List<de.healthbuddy.app.FoodEntry>,
    onDelete: (de.healthbuddy.app.FoodEntry) -> Unit, onEdit: (de.healthbuddy.app.FoodEntry) -> Unit,
    initiallyOpen: Boolean = false,
) {
    var open by remember { mutableStateOf(initiallyOpen) }
    SoftCard {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = if (open) "Gestern zuklappen" else "Gestern anzeigen") { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Gestern", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            FitText(
                String.format(Locale.GERMANY, "  · %d Einträge · %,.0f kcal", foods.size, foods.sumOf { it.kcal }),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text(if (open) "Zuklappen" else "Anzeigen", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
        if (open) foods.forEach { f ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().then(if (f.ownEntry) Modifier.clickable { onEdit(f) } else Modifier),
            ) {
                Text(
                    "${f.name} · ${timeFmt.format(f.time)}", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                )
                Text("${f.kcal.roundToInt()}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (f.ownEntry) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "${f.name} löschen") { onDelete(f) },
                        contentAlignment = Alignment.Center,
                    ) { Text("✕", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else Spacer(Modifier.width(12.dp))
            }
        }
    }
}

@Composable
private fun EntryRow(title: String, subtitle: String, value: String, onDelete: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Text(value, fontWeight = FontWeight.SemiBold)
        if (onDelete != null) {
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Löschen") }
        }
    }
}

/** Vorschlag nach 2 Wochen: neues Tagesziel übernehmen oder das alte behalten. */
@Composable
private fun AdjustOfferCard(reason: String, newKcal: Int, oldKcal: Int, onAccept: () -> Unit, onKeep: () -> Unit) {
    val lower = newKcal < oldKcal
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFFF3EEFF)).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔄", fontSize = 22.sp, modifier = Modifier.padding(end = 10.dp))
            Text("Vorschlag für dein Tagesziel", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF2E2850))
        }
        Text(
            String.format(Locale.GERMANY, "%,d kcal  →  %,d kcal", oldKcal, newKcal),
            fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Color(0xFF2E2850), modifier = Modifier.padding(top = 6.dp),
        )
        Text(reason, fontSize = 12.5.sp, lineHeight = 17.sp, color = Color(0xFF4A4468), modifier = Modifier.padding(top = 4.dp))
        if (lower) {
            Text(
                "Kurz prüfen: Hast du in den letzten 3 Wochen alles eingetragen, auch Snacks und Getränke? " +
                    "Fehlende Einträge lassen deinen Bedarf kleiner aussehen, als er ist.",
                fontSize = 12.5.sp, lineHeight = 17.sp, color = Color(0xFF4A4468), modifier = Modifier.padding(top = 6.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onKeep, modifier = Modifier.weight(1f)) { Text("Behalten") }
            Button(onClick = onAccept, modifier = Modifier.weight(1f)) { FitText("Übernehmen", maxLines = 1) }
        }
    }
}


/** Stimmung und Zyklus für die Übersicht: Wort von heute, Zyklustag mit kurzer Zeile. */
internal class MindTiles(val mood: String, val cycle: Pair<String, String>?, val open: (String) -> Unit)

/** Kacheln der reduzierten Übersicht; Warnungen färben ihre Kachel statt eigener großer Karten. */
private fun buildInsights(
    layout: Int, s: de.healthbuddy.app.DaySummary, rings: List<DayRing>,
    readiness: de.healthbuddy.app.analysis.Readiness?, illness: de.healthbuddy.app.analysis.IllnessWarning?,
    home: HomeData, week: de.healthbuddy.app.analysis.WeekReport?, gain: Boolean,
    waterMl: Int, waterGoalMl: Int, onWater: ((Int) -> Unit)?,
    onOpenRecovery: () -> Unit, onOpenSleep: () -> Unit, onOpenSport: () -> Unit, onOpenWeek: () -> Unit,
    fasting: de.healthbuddy.app.analysis.FastingState? = null, onOpenFasting: () -> Unit = {},
    trendTile: String? = null, onOpenTrend: () -> Unit = {}, onOpenCoach: (() -> Unit)? = null,
    openWindow: (InfoWindow) -> Unit = {},
    mind: MindTiles? = null,
): List<Insight> = buildList {
    val red = Color(0xFFD64545); val orange = Color(0xFFE08A1E)
    when {
        illness != null -> add(Insight("🤒", "Schonen", "Krank-Warnung", Color(0xFFFFE3DD), red, onOpenRecovery))
        readiness != null -> add(Insight(readiness.light.emoji, "${readiness.score}", "Erholung", tileTint(RecoveryColors.of(readiness.light), 0.18f), null, onOpenRecovery))
    }
    val sleepRing = rings.firstOrNull { it.label == "Schlaf" }
    add(Insight("🌙", sleepRing?.value?.substringBefore(" /") ?: "–", if (home.hungerHint != null) "Kurz: mehr Hunger" else "Schlaf",
        AppTheme.colors.tileSleep, if (home.hungerHint != null) orange else null, onOpenSleep))
    add(Insight("💧", String.format(java.util.Locale.GERMANY, "%.2f l", waterMl / 1000.0).replace(",00", ",0"),
        String.format(java.util.Locale.GERMANY, "von %.1f l", waterGoalMl / 1000.0), AppTheme.colors.tileWater, null, { openWindow(InfoWindow.Water) },
        onWater?.let { w -> { w(de.healthbuddy.app.analysis.Hydration.GLASS_ML) } }))
    val sportKcal = s.workouts.sumOf { it.kcal }
    add(Insight("🏃", if (s.workouts.isEmpty()) "Noch nix" else "${s.workouts.size}× · ${sportKcal.roundToInt()}", if (s.workouts.isEmpty()) "Sport" else "Sport · kcal",
        AppTheme.colors.tileSport, null, onOpenSport))
    mind?.let { m ->
        add(Insight("🙂", m.mood.ifEmpty { "Wie geht’s?" }, "Stimmung", Color(0xFFDDF6F4), null, { m.open("mood") }))
        m.cycle?.let { add(Insight("🩸", it.first, it.second, Color(0xFFFFE7EA), null, { m.open("cycle") })) }
    }
    week?.let { add(Insight("📊", de.healthbuddy.app.analysis.WeekAnalysis.fatText(it, gain), "Wochenbericht", AppTheme.colors.tileWeek, Color(0xFF6B5BE0), onOpenWeek)) }
    home.weightHint?.let { (title, text) ->
        add(Insight("⚖️", "Wasser", "kein Fett", Color(0xFFE6F4FD), orange, { openWindow(InfoWindow.Explain("💧", title, text)) }))
    }
    fasting?.let { f ->
        add(Insight("⏳", "${f.clock} h", if (f.done) "Fasten geschafft" else "von ${f.goalHours} h fasten", Color(0xFFF1E9FF), if (f.done) Color(0xFF2EB67D) else null, onOpenFasting))
    }
    if (!home.simple) trendTile?.let { add(Insight("🎯", it, "Ziel-Prognose", Color(0xFFE3F0FF), null, onOpenTrend)) }
    onOpenCoach?.let { add(Insight("💬", "Coach", "Frag mich was", Color(0xFFE3F7EF), null, it)) }
    // Eiweiß immer zeigen, es öffnet die eigene Seite
    if (layout == 2) rings.firstOrNull { it.label == "Eiweiß" }?.let {
        add(Insight(it.icon, it.value, it.label, tileTint(AppTheme.colors.protein, 0.16f), null, it.onClick))
    }
    if (layout == 2) {
        rings.filter { it.label != "Eiweiß" && it.label != "Schlaf" && it.label != "Kalorien" && it.label != "kcal" }.forEach { r ->
            if (size % 3 != 0 || size < 6) add(Insight(r.icon, r.value.substringBefore(" /"), r.label, AppTheme.colors.tileOther, null, r.onClick))
        }
    }
}
