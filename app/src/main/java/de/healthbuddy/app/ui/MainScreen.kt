package de.healthbuddy.app.ui

import de.healthbuddy.app.food.toTemplate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import de.healthbuddy.app.Analysis
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.goal.planInput

/** Aktionen, die die Oberfläche bei der Activity auslöst. */
class ScreenActions(
    val requestHealthPermissions: () -> Unit,
    val installHealthConnect: () -> Unit,
    val speak: () -> Unit,
    val camera: () -> Unit,
    val gallery: () -> Unit,
    /** Speisekarte fotografieren / aus der Galerie (volle Auflösung). */
    val menuCamera: () -> Unit = {},
    val menuGallery: () -> Unit = {},
    /** Nährwerttabelle fotografieren; mit Barcode, falls einer gescannt wurde. */
    val labelCamera: (String) -> Unit = {},
    /** Kühlschrank oder Vorrat fotografieren. */
    val fridgeCamera: () -> Unit = {},
    /** Rezept fotografieren / aus der Galerie. */
    val recipeCamera: () -> Unit = {},
    val recipeGallery: () -> Unit = {},
    /** Fortschrittsfoto aufnehmen / aus der Galerie. */
    val photoCamera: () -> Unit = {},
    val photoGallery: () -> Unit = {},
)

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Heute", Icons.Default.Today),
    Tab("Verlauf", Icons.Default.Insights),
    Tab("Körper", Icons.Default.Accessibility),
    Tab("Einstellungen", Icons.Default.Settings),
)

@Composable
private fun BackBar(title: String, onBack: () -> Unit) = androidx.compose.foundation.layout.Row(
    Modifier.statusBarsPadding().padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
) {
    androidx.compose.material3.TextButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        Text("Zurück", Modifier.padding(start = 6.dp))
    }
    Text(title, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun MainScreen(vm: MainViewModel, actions: ScreenActions) {
    // Reiter übersteht auch, wenn Android die App im Hintergrund beendet
    var savedTab by rememberSaveable { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (vm.placeId == 0 && savedTab != 0) vm.openTab(savedTab) }
    androidx.compose.runtime.LaunchedEffect(vm.placeId) { if (vm.placeId != 0) savedTab = vm.tab }
    val openWindow = androidx.compose.runtime.remember(vm) { { w: InfoWindow -> if (w is InfoWindow.Session) vm.openDetail(de.healthbuddy.app.ui.design.trainingPage(w.workout)) else vm.window = w } }
    // merkt sich je Ort die Scrollstelle, damit Zurück genau dorthin führt
    val places = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    androidx.activity.compose.BackHandler(enabled = vm.canGoBack) { vm.back() }
    val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }

    // Nach dem Löschen: „Rückgängig“ anbieten
    val undo = vm.undo
    androidx.compose.runtime.LaunchedEffect(undo) {
        if (undo == null) return@LaunchedEffect
        val r = snackbar.showSnackbar(
            message = undo.text, actionLabel = "Rückgängig",
            duration = androidx.compose.material3.SnackbarDuration.Long,
        )
        if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.undoLast() else vm.dismissUndo()
    }

    InfoWindows(vm)
    vm.error?.let { msg -> ErrorDialog(message = msg, onDismiss = { vm.clearError() }) }

    // Schlaf-, Sport- und andere Seiten liegen über allem, Zurück führt dorthin, wo man herkam
    // Die Seiten der Designs („d:…“) und ihr Start teilen sich alle Fenster mit dem bisherigen Startbildschirm
    val designed = AppTheme.design != AppDesign.CLASSIC && (vm.detail?.startsWith("d:") ?: (vm.tab == 0))
    vm.detail?.takeIf { !designed }?.let { which ->
        Box(Modifier.fillMaxSize()) {
            androidx.compose.runtime.CompositionLocalProvider(LocalOpenWindow provides openWindow) {
                places.SaveableStateProvider("seite ${vm.placeId}") { DetailPage(vm, which, actions.requestHealthPermissions, actions.photoCamera, actions.photoGallery) }
            }
            androidx.compose.material3.SnackbarHost(snackbar, Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
        }
        return
    }

    if (designed) Box(Modifier.fillMaxSize()) {
        androidx.compose.runtime.CompositionLocalProvider(LocalOpenWindow provides openWindow) { TodayScreen(vm, actions, places) }
        androidx.compose.material3.SnackbarHost(snackbar, Modifier.align(androidx.compose.ui.Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp))
    } else if (AppTheme.design != AppDesign.CLASSIC) Scaffold(
        // Verlauf, Körper und Einstellungen liegen in den Designs hinter dem Menü
        topBar = { BackBar(tabs[vm.tab].label) { if (vm.canGoBack) vm.back() else vm.openTab(0) } },
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalOpenWindow provides openWindow) {
                places.SaveableStateProvider("reiter ${vm.tab}") {
                    when (vm.tab) {
                        1 -> HistoryScreen(vm)
                        2 -> BodyScreen(vm, actions.photoCamera, actions.photoGallery)
                        else -> SettingsScreen(vm, actions.requestHealthPermissions)
                    }
                }
            }
        }
    } else Scaffold(
        // über der Foto/Scan/Sagen/Sport-Leiste, damit sie nicht verdeckt wird
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar, Modifier.padding(bottom = 64.dp)) },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = vm.tab == i,
                        onClick = { vm.openTab(i) },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { FitText(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalOpenWindow provides openWindow) {
                places.SaveableStateProvider("reiter ${vm.tab}") {
                    when (vm.tab) {
                        0 -> TodayScreen(vm, actions)
                        1 -> HistoryScreen(vm)
                        2 -> BodyScreen(vm, actions.photoCamera, actions.photoGallery)
                        else -> SettingsScreen(vm, actions.requestHealthPermissions)
                    }
                }
            }
        }
    }

    // erst öffnen, wenn das Gewicht aus Health Connect gelesen ist (sonst bleibt das Feld leer)
    if (vm.planWizardOpen && vm.hasPermissions && vm.weightsLoaded) {
        val latest = vm.weights.lastOrNull()?.kg
        PlanWizard(
            initial = vm.prefs.planInput(latest),
            weightFromHealth = latest != null,
            onDone = { input, plan -> vm.savePlan(input, plan) },
            onDismiss = { vm.planWizardOpen = false },
            creditPct = vm.prefs.sportCreditPct,
        )
    }

    when (val a = vm.analysis) {
        Analysis.Idle -> Unit
        is Analysis.Running -> RunningDialog(a.label, a.spoken)
        is Analysis.Result -> AnalysisDialog(
            result = a,
            onSave = { a2, meal, time -> vm.saveAnalysis(a2, meal, time) },
            initialMeal = vm.analysisMeal,
            initialDay = vm.analysisDay,
            onDismiss = { val back = vm.collecting; vm.dismissAnalysis(); if (back) vm.backToBasket() },
            collect = vm.collecting,
            onRefine = a.photo?.let { bmp -> { hint: String -> vm.analyzePhoto(bmp, hint = hint) } },
        )
        is Analysis.Failed -> FailedDialog(a, onDismiss = { val back = vm.collecting; vm.dismissAnalysis(); if (back) vm.backToBasket() })
    }

    var fridgePick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<de.healthbuddy.app.food.FoodTemplate?>(null) }
    // Speisekarte: Lesen, Ergebnis, Fehler
    var menuPick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<de.healthbuddy.app.coach.MenuDish?>(null) }
    when (val m = vm.menu) {
        MainViewModel.MenuState.Idle -> Unit
        MainViewModel.MenuState.Running -> RunningDialog("Ich lese die Speisekarte …")
        is MainViewModel.MenuState.Done -> MenuDialog(
            m.result, vm.prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN,
            onPick = { d -> menuPick = d; vm.menu = MainViewModel.MenuState.Idle },
            onClose = { vm.menu = MainViewModel.MenuState.Idle },
        )
        is MainViewModel.MenuState.Failed -> ErrorDialog(message = m.message, onDismiss = { vm.menu = MainViewModel.MenuState.Idle })
    }
    menuPick?.let { d ->
        val meal = vm.menuMeal ?: de.healthbuddy.app.HealthConnectManager.guessMealType()
        FoodDialog(
            initial = de.healthbuddy.app.FoodEntry("", d.name, d.kcal, java.time.Instant.now(), meal, true, d.proteinG, d.carbsG, d.fatG),
            mealType = meal,
            onDismiss = { menuPick = null },
            onSave = { vm.collect(listOf(it.toTemplate()), meal); menuPick = null },
            collect = "Dazulegen",
        )
    }

    // Kühlschrankfoto: Erkennen, Vorschlag oder „nichts passt“, Fehler
    when (val f = vm.fridge) {
        MainViewModel.FridgeState.Idle -> Unit
        MainViewModel.FridgeState.Running -> RunningDialog("Ich schaue, was da ist …")
        is MainViewModel.FridgeState.Done -> {
            val close = { vm.fridge = MainViewModel.FridgeState.Idle }
            val gain = vm.prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN
            SheetDialog(close) {
                FridgeCard(
                    f.items, de.healthbuddy.app.food.Fridge.judge(f.items, vm.kcalLeft, vm.proteinLeft, gain), f.photo,
                    vm.kcalLeft, vm.proteinLeft, gain, f.source,
                    onAdd = { vm.addTemplate(it, null); close() },
                    onPick = { fridgePick = it; close() },
                    onAnswer = vm::answerFridge,
                    onRetake = { close(); actions.fridgeCamera() },
                    onClose = close,
                )
            }
        }
        is MainViewModel.FridgeState.Failed -> ErrorDialog(message = f.message, onDismiss = { vm.fridge = MainViewModel.FridgeState.Idle })
    }
    fridgePick?.let { t ->
        val meal = de.healthbuddy.app.HealthConnectManager.guessMealType()
        FoodDialog(
            initial = de.healthbuddy.app.FoodEntry("", t.name, t.kcal, java.time.Instant.now(), meal, true, t.proteinG, t.carbsG, t.fatG, t.sugarG),
            mealType = meal,
            onDismiss = { fridgePick = null },
            onSave = { vm.saveFood(it); fridgePick = null },
        )
    }

    vm.spokenSport?.let { sp ->
        WorkoutDialog(
            onDismiss = { vm.spokenSport = null },
            onSave = { sport, minutes, kcal, start ->
                vm.addWorkout(sport.type, minutes, kcal, start)
                vm.prefs.recentSports = de.healthbuddy.app.sport.SportCatalog.remember(vm.prefs.recentSports, sport.key)
                vm.spokenSport = null
            },
            existing = vm.summary.workouts,
            weightKg = vm.weights.lastOrNull()?.kg ?: vm.prefs.startWeightKg.toDouble().takeIf { it > 0 } ?: 80.0,
            recentKeys = vm.prefs.recentSports,
            strengthDone = vm.strengthWeek,
            strengthGoal = vm.prefs.strengthPerWeek,
            initialDay = sp.day ?: java.time.LocalDate.now(),
            initialSport = sp.sport,
            initialMinutes = sp.minutes,
            initialIntensity = sp.intensity,
            initialDetail = sp.detail,
            restKcalPerDay = vm.restKcalPerDay(), onDetail = vm::noteWorkout,
        )
    }
}
