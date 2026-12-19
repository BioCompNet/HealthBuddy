package de.healthbuddy.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.Prefs

/** Liest eine Zahl, auch mit deutschem Komma ("72,5"). */
private fun String.toNumber(): Double? = trim().replace(',', '.').toDoubleOrNull()

private val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

@Composable
fun FoodDialog(initialName: String, onDismiss: () -> Unit, onSave: (String, Double) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var kcal by remember { mutableStateOf("") }
    val kcalValue = kcal.toNumber()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Essen eintragen") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Was hast du gegessen?") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("Kalorien (kcal)") },
                    keyboardOptions = numberKeyboard,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Die automatische Kalorien-Schätzung per KI kommt im nächsten Schritt.")
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && kcalValue != null,
                onClick = { onSave(name.trim(), kcalValue ?: 0.0) },
            ) { Text("Eintragen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun WorkoutDialog(onDismiss: () -> Unit, onSave: (Int, Long, Double?) -> Unit) {
    var type by remember { mutableIntStateOf(HealthConnectManager.WORKOUT_TYPES.first()) }
    var minutes by remember { mutableStateOf("30") }
    var kcal by remember { mutableStateOf("") }
    val minutesValue = minutes.trim().toLongOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sport eintragen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                HealthConnectManager.WORKOUT_TYPES.chunked(2).forEach { row ->
                    Row {
                        row.forEach { t ->
                            FilterChip(
                                selected = t == type,
                                onClick = { type = t },
                                label = { Text(HealthConnectManager.exerciseName(t)) },
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it },
                    label = { Text("Dauer (Minuten)") },
                    keyboardOptions = numberKeyboard,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("Verbrannte kcal (optional)") },
                    keyboardOptions = numberKeyboard,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Trainings, die deine Uhr aufzeichnet, erscheinen automatisch. Trag hier nur ein, was die Uhr nicht erfasst hat.")
            }
        },
        confirmButton = {
            TextButton(
                enabled = minutesValue != null && minutesValue > 0,
                onClick = { onSave(type, minutesValue ?: 0, kcal.toNumber()) },
            ) { Text("Eintragen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun WeightDialog(onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var kg by remember { mutableStateOf("") }
    val value = kg.toNumber()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gewicht eintragen") },
        text = {
            OutlinedTextField(
                value = kg,
                onValueChange = { kg = it },
                label = { Text("Gewicht (kg)") },
                keyboardOptions = numberKeyboard,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = value != null && value in 20.0..400.0,
                onClick = { onSave(value ?: 0.0) },
            ) { Text("Eintragen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun SettingsDialog(prefs: Prefs, onDismiss: () -> Unit) {
    var goal by remember { mutableStateOf(prefs.dailyKcalGoal.toString()) }
    var target by remember {
        mutableStateOf(if (prefs.targetWeightKg > 0f) prefs.targetWeightKg.toString().replace('.', ',') else "")
    }
    var listen by remember { mutableStateOf(prefs.listenOnOpen) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Einstellungen") },
        text = {
            Column {
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it },
                    label = { Text("Kalorienbudget pro Tag (kcal)") },
                    keyboardOptions = numberKeyboard,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Zielgewicht (kg)") },
                    keyboardOptions = numberKeyboard,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Beim Öffnen sofort zuhören", Modifier.weight(1f))
                    Switch(checked = listen, onCheckedChange = { listen = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                goal.trim().toIntOrNull()?.takeIf { it in 800..6000 }?.let { prefs.dailyKcalGoal = it }
                prefs.targetWeightKg = target.toNumber()?.toFloat() ?: 0f
                prefs.listenOnOpen = listen
                onDismiss()
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fehler") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}
