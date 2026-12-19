package de.healthbuddy.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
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

/** Liest eine Zahl, auch mit deutschem Komma ("72,5"). */
internal fun String.toNumber(): Double? = trim().replace(',', '.').toDoubleOrNull()

internal val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

private val hm = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

/** kcal lesen, auch mit Tausenderpunkt ("1.500") und Komma; nur 0..10.000 und endliche Werte. */
internal fun parseKcal(t: String): Double? {
    val s = t.trim().removeSuffix("kcal").trim()
    val v = if (Regex("""^\d{1,3}(\.\d{3})+$""").matches(s)) s.replace(".", "").toDoubleOrNull() else s.toNumber()
    return v?.takeIf { it.isFinite() && it in 0.0..10000.0 }
}

/** Portionsgewicht lesen (auch 1,5-l-Flasche oder Familienpizza): leer = 0, sonst 0..5000. */
internal fun parsePortionGrams(t: String): Double? {
    val s = t.trim()
    if (s.isEmpty()) return 0.0
    // "1.500" ist im Deutschen 1500 g, nicht 1,5 g
    val v = if (Regex("""^\d{1,3}(\.\d{3})+$""").matches(s)) s.replace(".", "").toDoubleOrNull() else s.toNumber()
    return v?.takeIf { it.isFinite() && it in 0.0..5000.0 }
}

/** Gramm (Eiweiß, Fett, KH) lesen: leer = 0, sonst 0..1000. */
internal fun parseGrams(t: String): Double? =
    if (t.isBlank()) 0.0 else t.toNumber()?.takeIf { it.isFinite() && it in 0.0..1000.0 }

/**
 * Bei "Heute" meint eine spätere Uhrzeit nur kurz nach Mitternacht den Vorabend: z. B. um 0:20 den
 * Snack von 23:45 nachtragen. Tagsüber bleibt eine spätere Zeit heute (um 12:00 das Abendessen für 19:00).
 */
internal fun mealMeansYesterday(time: java.time.LocalTime, now: java.time.LocalTime = java.time.LocalTime.now()): Boolean =
    now.hour < 5 && time.hour >= 18

/** Zeitpunkt aus Heute/Gestern und Uhrzeit (siehe [mealMeansYesterday]). */
internal fun mealInstant(yesterday: Boolean, time: java.time.LocalTime, today: java.time.LocalDate = java.time.LocalDate.now()): java.time.Instant {
    val zone = java.time.ZoneId.systemDefault()
    val day = if (yesterday || (today == java.time.LocalDate.now() && mealMeansYesterday(time))) today.minusDays(1) else today
    return day.atTime(time).atZone(zone).toInstant()
}

/** Liest "7", "7:30" oder "07.30" als Uhrzeit. */
internal fun parseTime(t: String): java.time.LocalTime? {
    val parts = t.trim().replace('.', ':').split(':').map { it.trim() }
    if (parts.size > 2) return null
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
    // unlesbare Minuten ("7:3o") sind ein Fehler, nicht still ":00"
    val m = parts.getOrNull(1)?.let { if (it.isEmpty()) 0 else it.toIntOrNull() ?: return null } ?: 0
    return if (h in 0..23 && m in 0..59) java.time.LocalTime.of(h, m) else null
}

private val mealChoices = listOf(
    androidx.health.connect.client.records.MealType.MEAL_TYPE_BREAKFAST to "Frühstück",
    androidx.health.connect.client.records.MealType.MEAL_TYPE_LUNCH to "Mittag",
    androidx.health.connect.client.records.MealType.MEAL_TYPE_DINNER to "Abend",
    androidx.health.connect.client.records.MealType.MEAL_TYPE_SNACK to "Snack",
)

/** Mahlzeit, Heute/Gestern und Uhrzeit (gemeinsam für Hand-Eintrag und KI-Ergebnis). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun MealTimePicker(
    meal: Int, onMeal: (Int) -> Unit,
    yesterday: Boolean, onYesterday: (Boolean) -> Unit,
    time: String, onTime: (String) -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
        mealChoices.forEach { (t, l) -> FilterChip(selected = meal == t, onClick = { onMeal(t) }, label = { Text(l) }) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilterChip(selected = !yesterday, onClick = { onYesterday(false) }, label = { Text("Heute") })
        Spacer(Modifier.width(6.dp))
        FilterChip(selected = yesterday, onClick = { onYesterday(true) }, label = { Text("Gestern") })
        Spacer(Modifier.width(8.dp))
        val t = parseTime(time)
        OutlinedTextField(
            time, onTime, singleLine = true, isError = t == null,
            label = { Text(if (!yesterday && t != null && mealMeansYesterday(t)) "Uhrzeit (gestern)" else "Uhrzeit") },
            modifier = Modifier.width(100.dp),
        )
    }
}

/** Uhrzeit von "jetzt" im Format HH:mm. */
internal fun nowHm(): String = java.time.LocalTime.now().format(hm)

/** Essen von Hand eintragen oder bearbeiten: mit Eiweiß, Mahlzeit, Tag und Uhrzeit. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FoodDialog(
    initial: de.healthbuddy.app.FoodEntry?,
    mealType: Int?,
    onDismiss: () -> Unit,
    onSave: (de.healthbuddy.app.FoodEntry) -> Unit,
    initialName: String = "",
) {
    val zone = java.time.ZoneId.systemDefault()
    val startTime = initial?.time?.atZone(zone)
    val today = remember { java.time.LocalDate.now() }
    var name by remember { mutableStateOf(initial?.name ?: initialName) }
    var kcal by remember { mutableStateOf(initial?.kcal?.let { "%.0f".format(it) } ?: "") }
    var protein by remember { mutableStateOf(initial?.proteinG?.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: "") }
    var carbs by remember { mutableStateOf(initial?.carbsG?.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: "") }
    var fat by remember { mutableStateOf(initial?.fatG?.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: "") }
    var meal by remember {
        mutableIntStateOf(
            initial?.mealType?.takeIf { it != androidx.health.connect.client.records.MealType.MEAL_TYPE_UNKNOWN }
                ?: mealType ?: HealthConnectManager.guessMealType(),
        )
    }
    var yesterday by remember { mutableStateOf(startTime?.toLocalDate()?.isBefore(today) == true) }
    var time by remember { mutableStateOf((startTime?.toLocalTime() ?: java.time.LocalTime.now()).format(hm)) }
    var more by remember { mutableStateOf(carbs.isNotEmpty() || fat.isNotEmpty()) }
    val kcalValue = parseKcal(kcal)
    val gramsOk = parseGrams(protein) != null && parseGrams(carbs) != null && parseGrams(fat) != null
    val parsedTime = parseTime(time)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Essen eintragen" else "Essen bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Was hast du gegessen?") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row {
                    OutlinedTextField(kcal, { kcal = it }, label = { Text("kcal") }, isError = kcal.isNotBlank() && kcalValue == null, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(protein, { protein = it }, label = { Text("Eiweiß g") }, isError = parseGrams(protein) == null, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                if (more) {
                    Row {
                        OutlinedTextField(carbs, { carbs = it }, label = { Text("Kohlenh. g") }, isError = parseGrams(carbs) == null, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(fat, { fat = it }, label = { Text("Fett g") }, isError = parseGrams(fat) == null, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    }
                } else {
                    TextButton(onClick = { more = true }) { Text("+ Kohlenhydrate und Fett") }
                }
                MealTimePicker(meal, { meal = it }, yesterday, { yesterday = it }, time, { time = it })
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && kcalValue != null && gramsOk && parsedTime != null,
                onClick = {
                    // Bearbeiten: ursprünglicher Tag bleibt, solange Heute/Gestern nicht umgestellt wurde
                    // (nur bei Einträgen von gestern; bei heutigen gilt dieselbe Regel wie beim Neu-Eintragen)
                    val keepDay = startTime != null && startTime.toLocalDate() != today && yesterday == (startTime.toLocalDate().isBefore(today))
                    val at = if (keepDay) startTime!!.toLocalDate().atTime(parsedTime ?: java.time.LocalTime.now()).atZone(zone).toInstant()
                    else mealInstant(yesterday, parsedTime ?: java.time.LocalTime.now(), today)
                    onSave(
                        de.healthbuddy.app.FoodEntry(
                            id = initial?.id ?: "",
                            name = name.trim(),
                            kcal = kcalValue ?: 0.0,
                            time = at,
                            mealType = meal,
                            ownEntry = true,
                            proteinG = parseGrams(protein) ?: 0.0,
                            carbsG = parseGrams(carbs) ?: 0.0,
                            fatG = parseGrams(fat) ?: 0.0,
                        ),
                    )
                },
            ) { Text(if (initial == null) "Eintragen" else "Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun WorkoutDialog(
    onDismiss: () -> Unit,
    onSave: (Int, Long, Double?, java.time.Instant) -> Unit,
    existing: List<de.healthbuddy.app.WorkoutEntry> = emptyList(),
) {
    var type by remember { mutableIntStateOf(HealthConnectManager.WORKOUT_TYPES.first()) }
    var minutes by remember { mutableStateOf("30") }
    var kcal by remember { mutableStateOf("") }
    val minutesValue = minutes.trim().toLongOrNull()?.takeIf { it in 1..600 }
    var startText by remember { mutableStateOf(java.time.LocalTime.now().minusMinutes(30).format(hm)) }
    // Beginn folgt der Dauer ("gerade fertig"), bis man ihn selbst ändert
    var startEdited by remember { mutableStateOf(false) }
    val zone = java.time.ZoneId.systemDefault()
    val startInstant = parseTime(startText)?.let {
        val t = java.time.LocalDate.now().atTime(it).atZone(zone).toInstant()
        // nach Mitternacht: eine Uhrzeit "später als jetzt" meint gestern
        if (t.isAfter(java.time.Instant.now())) t.minus(java.time.Duration.ofDays(1)) else t
    }
    val endInstant = startInstant?.plusSeconds((minutesValue ?: 0) * 60)
    val endsInFuture = endInstant != null && endInstant.isAfter(java.time.Instant.now().plusSeconds(60))
    val movedToYesterday = startInstant != null && startInstant.atZone(zone).toLocalDate().isBefore(java.time.LocalDate.now())
    val kcalValue = if (kcal.isBlank()) null else parseKcal(kcal)
    // Training, das die Uhr zur selben Zeit schon aufgezeichnet hat
    val overlap = if (startInstant != null && endInstant != null) existing.firstOrNull {
        !it.ownEntry && it.start.isBefore(endInstant) && it.end.isAfter(startInstant)
    } else null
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
                Row {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it; startEdited = true },
                        label = { Text(if (movedToYesterday) "Beginn (gestern)" else "Beginn") },
                        isError = startInstant == null,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = minutes,
                        onValueChange = {
                            minutes = it
                            val m = it.trim().toLongOrNull()
                            if (!startEdited && m != null && m in 1..600) startText = java.time.LocalTime.now().minusMinutes(m).format(hm)
                        },
                        label = { Text("Minuten") },
                        isError = minutes.isNotBlank() && minutesValue == null,
                        keyboardOptions = numberKeyboard,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (endsInFuture) {
                    Text(
                        "Das Training würde in der Zukunft enden. Bitte Beginn oder Dauer anpassen.",
                        color = warnColor(),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (overlap != null) {
                    Text(
                        "⚠️ Deine Uhr hat um diese Zeit schon „${overlap.title}“ aufgezeichnet. Doppelt eintragen zählt die Kalorien doppelt.",
                        color = warnColor(),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("Verbrannte kcal (optional)") },
                    isError = kcal.isNotBlank() && kcalValue == null,
                    keyboardOptions = numberKeyboard,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Trainings, die deine Uhr aufzeichnet, erscheinen automatisch. Trag hier nur ein, was die Uhr nicht erfasst hat.")
            }
        },
        confirmButton = {
            TextButton(
                enabled = minutesValue != null && startInstant != null && !endsInFuture && (kcal.isBlank() || kcalValue != null),
                onClick = { onSave(type, minutesValue ?: 0, kcalValue, startInstant ?: java.time.Instant.now()) },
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
fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fehler") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}
