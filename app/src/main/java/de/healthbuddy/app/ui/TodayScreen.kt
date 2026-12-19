package de.healthbuddy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.MainViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

private enum class OpenDialog { None, Food, Workout, Weight, Settings }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    vm: MainViewModel,
    healthConnectStatus: Int,
    onRequestPermissions: () -> Unit,
    onInstallHealthConnect: () -> Unit,
    onSpeak: () -> Unit,
    recognizedFood: String?,
    onRecognizedHandled: () -> Unit,
) {
    var dialog by remember { mutableStateOf(OpenDialog.None) }
    var foodPrefill by remember { mutableStateOf("") }

    LaunchedEffect(recognizedFood) {
        if (recognizedFood != null) {
            foodPrefill = recognizedFood
            dialog = OpenDialog.Food
            onRecognizedHandled()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("HealthBuddy") },
                actions = {
                    IconButton(onClick = { dialog = OpenDialog.Settings }) {
                        Icon(Icons.Default.Settings, contentDescription = "Einstellungen")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                healthConnectStatus != HealthConnectClient.SDK_AVAILABLE -> SetupCard(
                    text = "Health Connect ist nicht installiert oder muss aktualisiert werden.",
                    button = "Health Connect öffnen",
                    onClick = onInstallHealthConnect,
                )
                !vm.hasPermissions -> SetupCard(
                    text = "HealthBuddy braucht Zugriff auf Health Connect, um Schritte, Kalorien, " +
                        "Training und Gewicht von deinem Tracker zu lesen und deine Einträge zu speichern.",
                    button = "Zugriff erlauben",
                    onClick = onRequestPermissions,
                )
                else -> DayContent(
                    vm = vm,
                    onFood = { foodPrefill = ""; dialog = OpenDialog.Food },
                    onSpeak = onSpeak,
                    onWorkout = { dialog = OpenDialog.Workout },
                    onWeight = { dialog = OpenDialog.Weight },
                )
            }
        }
    }

    vm.error?.let { msg ->
        ErrorDialog(message = msg, onDismiss = { vm.clearError() })
    }

    when (dialog) {
        OpenDialog.Food -> FoodDialog(
            initialName = foodPrefill,
            onDismiss = { dialog = OpenDialog.None },
            onSave = { name, kcal -> vm.addFood(name, kcal); dialog = OpenDialog.None },
        )
        OpenDialog.Workout -> WorkoutDialog(
            onDismiss = { dialog = OpenDialog.None },
            onSave = { type, minutes, kcal -> vm.addWorkout(type, minutes, kcal); dialog = OpenDialog.None },
        )
        OpenDialog.Weight -> WeightDialog(
            onDismiss = { dialog = OpenDialog.None },
            onSave = { kg -> vm.addWeight(kg); dialog = OpenDialog.None },
        )
        OpenDialog.Settings -> SettingsDialog(
            prefs = vm.prefs,
            onDismiss = { dialog = OpenDialog.None; vm.refresh() },
        )
        OpenDialog.None -> Unit
    }
}

@Composable
private fun SetupCard(text: String, button: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(text)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onClick) { Text(button) }
        }
    }
}

@Composable
private fun DayContent(
    vm: MainViewModel,
    onFood: () -> Unit,
    onSpeak: () -> Unit,
    onWorkout: () -> Unit,
    onWeight: () -> Unit,
) {
    val s = vm.summary
    val goal = vm.prefs.dailyKcalGoal
    val remaining = goal - s.eatenKcal + s.activeBurnedKcal

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Heute", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Noch ${remaining.roundToInt()} kcal übrig",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (s.eatenKcal / (goal + s.activeBurnedKcal).coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Gegessen: ${s.eatenKcal.roundToInt()} kcal  ·  Budget: $goal kcal")
                    Text("Aktiv verbrannt: ${s.activeBurnedKcal.roundToInt()} kcal  ·  Gesamt verbrannt: ${s.totalBurnedKcal.roundToInt()} kcal")
                    Text("Schritte: ${s.steps}")
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSpeak, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Text(" Sprechen")
                }
                FilledTonalButton(onClick = onFood, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Restaurant, contentDescription = null)
                    Text(" Essen")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onWorkout, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.DirectionsRun, contentDescription = null)
                    Text(" Sport")
                }
                FilledTonalButton(onClick = onWeight, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.MonitorWeight, contentDescription = null)
                    Text(" Gewicht")
                }
            }
        }

        item { WeightCard(vm) }

        item { Text("Essen heute", style = MaterialTheme.typography.titleMedium) }
        if (s.foods.isEmpty()) item { Text("Noch nichts eingetragen.") }
        items(s.foods, key = { "f" + it.id }) { f ->
            EntryRow(
                title = f.name,
                subtitle = "${timeFmt.format(f.time)} · ${HealthConnectManager.mealName(f.mealType)}",
                value = "${f.kcal.roundToInt()} kcal",
                onDelete = if (f.ownEntry) ({ vm.deleteFood(f.id) }) else null,
            )
        }

        item { Text("Training heute", style = MaterialTheme.typography.titleMedium) }
        if (s.workouts.isEmpty()) item { Text("Noch kein Training.") }
        items(s.workouts, key = { "w" + it.id }) { w ->
            val minutes = java.time.Duration.between(w.start, w.end).toMinutes()
            EntryRow(
                title = w.title,
                subtitle = "${timeFmt.format(w.start)} · ${if (w.ownEntry) "eingetragen" else "vom Tracker"}",
                value = "$minutes min",
                onDelete = if (w.ownEntry) ({ vm.deleteWorkout(w.id) }) else null,
            )
        }
    }
}

@Composable
private fun WeightCard(vm: MainViewModel) {
    val weights = vm.weights
    val target = vm.prefs.targetWeightKg
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Gewicht (30 Tage)", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (weights.isEmpty()) {
                Text("Noch keine Werte. Trag dein Gewicht ein oder synchronisiere deine Waage.")
            } else {
                val latest = weights.last().kg
                val diff = latest - weights.first().kg
                Text("Aktuell: %.1f kg".format(latest), style = MaterialTheme.typography.headlineSmall)
                Text("Veränderung: %+.1f kg".format(diff))
                if (target > 0f) Text("Bis zum Ziel (%.1f kg): %.1f kg".format(target, latest - target))
            }
        }
    }
}

@Composable
private fun EntryRow(title: String, subtitle: String, value: String, onDelete: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Text(value)
        if (onDelete != null) {
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Löschen") }
        }
    }
}
