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
        else -> DayContent(
            summary = vm.summary,
            goal = vm.prefs.dailyKcalGoal,
            weights = vm.weights,
            targetKg = vm.prefs.targetWeightKg,
            actions = actions,
            onManual = { manual = it },
            onDeleteFood = { vm.deleteFood(it) },
            onDeleteWorkout = { vm.deleteWorkout(it) },
        )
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
    summary: DaySummary,
    goal: Int,
    weights: List<WeightPoint>,
    targetKg: Float,
    actions: ScreenActions,
    onManual: (Manual) -> Unit,
    onDeleteFood: (String) -> Unit,
    onDeleteWorkout: (WorkoutEntry) -> Unit,
) {
    val s = summary
    val budget = goal + s.activeBurnedKcal
    val remaining = budget - s.eatenKcal

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item {
            Text(LocalDate.now().format(dayFmt), style = MaterialTheme.typography.titleMedium)
            Text("Hallo! 👋", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                CalorieRing(eaten = s.eatenKcal, budget = budget, remaining = remaining)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("gegessen", "${s.eatenKcal.roundToInt()}", Palette.Food)
                    Stat("Sport", "+${s.activeBurnedKcal.roundToInt()}", Palette.Sport)
                    Stat("Budget", "$goal", Palette.Steps)
                    Stat("Schritte", String.format(Locale.GERMANY, "%,d", s.steps), Palette.StepsDark)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ColorTile("Sprechen", Icons.Default.Mic, Palette.Voice, Palette.VoiceDark, Modifier.weight(1f), actions.speak)
                ColorTile("Foto", Icons.Default.CameraAlt, Palette.Food, Palette.FoodDark, Modifier.weight(1f), actions.camera)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ColorTile("Sport", Icons.AutoMirrored.Filled.DirectionsRun, Palette.Sport, Palette.SportDark, Modifier.weight(1f)) {
                    onManual(Manual.Workout)
                }
                ColorTile("Gewicht", Icons.Default.MonitorWeight, Palette.Weight, Palette.WeightDark, Modifier.weight(1f)) {
                    onManual(Manual.Weight)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onManual(Manual.Food) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Text(" Von Hand")
                }
                OutlinedButton(onClick = actions.gallery, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Text(" Aus Galerie")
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

        item { WeightCard(weights, targetKg) }
    }
}

@Composable
private fun WeightCard(weights: List<WeightPoint>, target: Float) {
    SectionCard("Gewicht", Icons.Default.MonitorWeight, Palette.Weight) {
        if (weights.isEmpty()) {
            Text("Noch keine Werte. Trag dein Gewicht ein oder synchronisiere deine Waage.")
        } else {
            val latest = weights.last().kg
            val monthAgo = weights.firstOrNull {
                it.time.isAfter(java.time.Instant.now().minus(java.time.Duration.ofDays(30)))
            }?.kg ?: weights.first().kg
            Text("%.1f kg".format(latest), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Seit 30 Tagen: %+.1f kg".format(latest - monthAgo))
            if (target > 0f) Text("Noch %.1f kg bis zum Ziel (%.1f kg)".format(latest - target, target))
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
