package de.healthbuddy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import de.healthbuddy.app.motivation.stepFor
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
private val dayFmt = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

internal enum class Manual { None, Food, Workout, Weight }

@Composable
fun TodayScreen(vm: MainViewModel, actions: ScreenActions) {
    var manual by remember { mutableStateOf(Manual.None) }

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
        )
        else -> {
            val home = buildHome(vm)
            DayContent(
                home = home,
                summary = vm.summary,
                goal = vm.prefs.dailyKcalGoal,
                actions = actions,
                onManual = { manual = it },
                onDeleteFood = { vm.deleteFood(it) },
                onDeleteWorkout = { vm.deleteWorkout(it) },
                onStepDone = vm::stepDone,
                onOtherStep = vm::otherStep,
            )
            val m = home.milestone
            if (m != null && m.reachedKg > vm.prefs.celebratedKg) {
                MilestoneDialog(home) { vm.celebrated(m.reachedKg) }
            }
        }
    }

    when (manual) {
        Manual.Food -> FoodDialog(
            initialName = "",
            onDismiss = { manual = Manual.None },
            onSave = { name, kcal -> vm.addFood(name, kcal); manual = Manual.None },
        )
        Manual.Workout -> WorkoutDialog(
            onDismiss = { manual = Manual.None },
            onSave = { type, minutes, kcal -> vm.addWorkout(type, minutes, kcal); manual = Manual.None },
        )
        Manual.Weight -> WeightDialog(
            onDismiss = { manual = Manual.None },
            onSave = { kg -> vm.addWeight(kg); manual = Manual.None },
        )
        Manual.None -> Unit
    }
}

/** Sammelt die Daten für den motivierenden Startbildschirm. */
@Composable
private fun buildHome(vm: MainViewModel): HomeData {
    @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion  // neu lesen, wenn sich Einstellungen ändern
    val today = LocalDate.now()
    val logged = vm.history.filter { it.eatenKcal > 0 }.map { it.date }.toMutableSet()
    if (vm.summary.eatenKcal > 0) logged += today
    val body = vm.body
    val latestKg = vm.weights.lastOrNull()?.kg
    val target = vm.prefs.targetWeightKg.toDouble()
    return HomeData(
        name = vm.prefs.userName,
        greeting = greeting(java.time.LocalTime.now().hour),
        streak = computeStreak(logged, today),
        milestone = computeMilestone(vm.prefs.startWeightKg.toDouble(), vm.weights, weightTrendPerWeek(vm.weights)),
        girths = body.lastOrNull()?.values,
        firstGirths = body.firstOrNull()?.values,
        goalGirths = body.lastOrNull()?.values?.let { goalGirths(it, latestKg, target) },
        step = stepFor(today, vm.prefs.stepShift),
        stepDone = vm.prefs.stepDoneDate == today.toString(),
    )
}

@Composable
private fun SetupBox(text: String, button: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        SectionCard("Willkommen bei HealthBuddy", Icons.Default.Favorite, Palette.Steps) {
            Text(text)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onClick) { Text(button) }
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
    onDeleteFood: (String) -> Unit,
    onDeleteWorkout: (WorkoutEntry) -> Unit,
    onStepDone: () -> Unit,
    onOtherStep: () -> Unit,
    hour: Int = java.time.LocalTime.now().hour,
) {
    val s = summary
    val budget = goal + s.activeBurnedKcal

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
    ) {
        item { HomeHeader(home) }
        item { HeroCard(home) }
        item { TodayKcalCard(s.eatenKcal, s.activeBurnedKcal, budget, hour) }
        item { SmallStepCard(home.step, home.stepDone, onStepDone, onOtherStep) }
        item { WeekCard(home.streak) }
        item {
            QuickActions(onPhoto = actions.camera, onSpeak = actions.speak, onSport = { onManual(Manual.Workout) })
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onManual(Manual.Food) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Text(" Von Hand", maxLines = 1)
                }
                OutlinedButton(onClick = actions.gallery, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Text(" Galerie", maxLines = 1)
                }
                OutlinedButton(onClick = { onManual(Manual.Weight) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(Icons.Default.MonitorWeight, contentDescription = null)
                    Text(" Gewicht", maxLines = 1)
                }
            }
        }

        item {
            SectionCard("Essen heute", Icons.Default.Restaurant, Palette.Food) {
                if (s.foods.isEmpty()) Text("Noch nichts eingetragen. Sag einfach, was du gegessen hast.")
                s.foods.forEach { f ->
                    EntryRow(
                        title = f.name,
                        subtitle = "${timeFmt.format(f.time)} · ${HealthConnectManager.mealName(f.mealType)}",
                        value = "${f.kcal.roundToInt()} kcal",
                        onDelete = if (f.ownEntry) ({ onDeleteFood(f.id) }) else null,
                    )
                }
            }
        }

        item {
            SectionCard("Training heute", Icons.AutoMirrored.Filled.DirectionsRun, Palette.Sport) {
                if (s.workouts.isEmpty()) Text("Noch kein Training. Trainings deiner Uhr erscheinen automatisch.")
                s.workouts.forEach { w ->
                    val minutes = java.time.Duration.between(w.start, w.end).toMinutes()
                    EntryRow(
                        title = w.title,
                        subtitle = "${timeFmt.format(w.start)} · ${if (w.ownEntry) "eingetragen" else "von der Uhr"}",
                        value = "$minutes min",
                        onDelete = if (w.ownEntry) ({ onDeleteWorkout(w) }) else null,
                    )
                }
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
