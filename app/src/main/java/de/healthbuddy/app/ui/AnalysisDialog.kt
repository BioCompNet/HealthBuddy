package de.healthbuddy.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.Analysis
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import kotlin.math.roundToInt

/** Bearbeitbare Zeile im Bestätigungsdialog. */
private class EditableItem(item: FoodItem) {
    var name by mutableStateOf(item.name)
    var grams by mutableStateOf(item.grams.roundToInt().toString())
        private set
    var kcal by mutableStateOf(item.kcal.roundToInt().toString())
        private set
    private val original = item
    /** Hat man kcal selbst geändert, rechnen Gramm sie nicht mehr um. */
    private var kcalTouched = false

    fun setGramsText(v: String) {
        grams = v
        val g = parsePortionGrams(v)?.takeIf { v.isNotBlank() } ?: return
        if (!kcalTouched && original.grams > 0) kcal = (original.kcal * g / original.grams).roundToInt().toString()
    }

    fun setKcalText(v: String) {
        kcal = v
        kcalTouched = true
    }

    /** Beide Zahlen lesbar (sonst Feld rot und Eintragen gesperrt). */
    val valid: Boolean get() = parseKcal(kcal) != null && parsePortionGrams(grams) != null

    fun toItem(): FoodItem {
        val g = parsePortionGrams(grams) ?: original.grams
        val k = parseKcal(kcal) ?: original.kcal
        // Makros anteilig mitskalieren, wenn die kcal geändert wurden
        val f = if (original.kcal > 0) k / original.kcal else 1.0
        return FoodItem(name.trim(), g, k, original.proteinG * f, original.carbsG * f, original.fatG * f)
    }
}

@Composable
fun AnalysisDialog(
    result: Analysis.Result,
    onSave: (FoodAnalysis, Int, java.time.Instant) -> Unit,
    onDismiss: () -> Unit,
    initialMeal: Int? = null,
) {
    val state = rememberAnalysisState(result.analysis, initialMeal)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnalysisSheet(result, state, { onSave(state.toAnalysis(), state.meal, state.instant()) }, onDismiss, Modifier.padding(horizontal = 12.dp))
    }
}

/** Gleicher Inhalt wie der Dialog (für Vorschaubilder). */
@Composable
internal fun AnalysisCard(result: Analysis.Result, initialMeal: Int? = null) {
    val state = rememberAnalysisState(result.analysis, initialMeal)
    AnalysisSheet(result, state, {}, {}, Modifier.padding(horizontal = 12.dp))
}

/** Breite, luftige Karte statt des schmalen Standard-Dialogs. */
@Composable
private fun AnalysisSheet(result: Analysis.Result, state: AnalysisState, onSave: () -> Unit, onDismiss: () -> Unit, modifier: Modifier) {
    androidx.compose.material3.Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).heightIn(max = 760.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Palette.Food, Color(0xFFFFB38A)))),
                    contentAlignment = Alignment.Center,
                ) { Text(if (result.photo != null) "📷" else "🎙️", fontSize = 21.sp) }
                Spacer(Modifier.width(12.dp))
                Text(dialogTitle(result.analysis), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f, fill = false)) { AnalysisBody(result, state) }
            val total = state.items.filter { it.name.isNotBlank() }.sumOf { it.toItem().kcal }
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
                    .background(
                        if (state.canSave) androidx.compose.ui.graphics.Brush.linearGradient(listOf(Palette.Food, Color(0xFFFFB38A)))
                        else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFC9CDD6), Color(0xFFC9CDD6))),
                    )
                    .clickable(enabled = state.canSave, onClick = onSave),
                contentAlignment = Alignment.Center,
            ) { Text("Eintragen · ${total.roundToInt()} kcal", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp) }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Verwerfen") }
        }
    }
}

private fun dialogTitle(a: FoodAnalysis) = if (a.isFood) "Soll ich das eintragen?" else "Kein Essen erkannt"

private class AnalysisState(val analysis: FoodAnalysis, initialMeal: Int?) {
    var title by mutableStateOf(analysis.title)
    val items = mutableStateListOf<EditableItem>().apply { addAll(analysis.items.map { EditableItem(it) }) }
    var meal by mutableStateOf(initialMeal ?: de.healthbuddy.app.HealthConnectManager.guessMealType())
    var yesterday by mutableStateOf(false)
    var time by mutableStateOf(nowHm())
    val canSave: Boolean get() = items.any { it.name.isNotBlank() } && items.all { it.name.isBlank() || it.valid } &&
        title.isNotBlank() && parseTime(time) != null
    fun instant(): java.time.Instant {
        return mealInstant(yesterday, parseTime(time) ?: java.time.LocalTime.now())
    }
    fun toAnalysis() = analysis.copy(
        isFood = true,
        title = title.trim(),
        items = items.map { it.toItem() }.filter { it.name.isNotBlank() },
    )
}

@Composable
private fun rememberAnalysisState(a: FoodAnalysis, initialMeal: Int? = null) = remember(a) { AnalysisState(a, initialMeal) }

@Composable
private fun AnalysisBody(result: Analysis.Result, state: AnalysisState) {
    val a = result.analysis
    val items = state.items
    // gleiche Rechnung wie beim Speichern, damit "Gesamt" stimmt
    val total = items.filter { it.name.isNotBlank() }.sumOf { it.toItem().kcal }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        result.photo?.let { bmp ->
            Image(
                bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.height(8.dp))
        }
        if (!a.isFood) {
            Text(if (result.photo != null) "Auf dem Foto sehe ich kein Essen. Du kannst trotzdem etwas eintragen." else "Das konnte ich nicht als Essen erkennen. Du kannst es trotzdem eintragen.")
            Spacer(Modifier.height(8.dp))
        } else if (a.items.isNotEmpty() && a.totalKcal <= 0) {
            Text("Die KI konnte die Kalorien nicht schätzen. Trag sie bitte unten bei kcal ein.", color = warnColor())
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(state.title, { state.title = it }, label = { Text("Mahlzeit") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        items.forEachIndexed { i, it ->
            // ein Lebensmittel = eine Karte: Name über die ganze Breite, darunter Gramm und kcal
            Column(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(it.name, { v -> it.name = v }, label = { Text("Was") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { items.removeAt(i) }) { Icon(Icons.Default.Close, contentDescription = "Entfernen") }
                }
                Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(it.grams, { v -> it.setGramsText(v) }, isError = parsePortionGrams(it.grams) == null, label = { Text("Gramm") }, singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(it.kcal, { v -> it.setKcalText(v) }, isError = parseKcal(it.kcal) == null, label = { Text("kcal") }, singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                ItemPortion(it)
            }
        }
        TextButton(onClick = { items.add(EditableItem(FoodItem("", 0.0, 0.0))) }) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text(" Lebensmittel hinzufügen")
        }
        Text("Gesamt: ${total.roundToInt()} kcal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Schätzung, etwa ${(total * 0.8).roundToInt()}–${(total * 1.2).roundToInt()} kcal. Öl, Soße oder Getränk vergessen? Einfach oben ergänzen.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(6.dp))
        MealTimePicker(state.meal, { state.meal = it }, state.yesterday, { state.yesterday = it }, state.time, { state.time = it })
        Spacer(Modifier.height(4.dp))
        Text(
            a.source + if (a.costUsd > 0) " · Kosten: %.4f $".format(a.costUsd) else " · kostenlos",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Unter einer Zeile: "≈ 2 Scheiben" mit − / +, wenn das Lebensmittel eine übliche Portion hat. */
@Composable
private fun ItemPortion(item: EditableItem) {
    if (de.healthbuddy.app.ai.NutritionTable.lookup(item.name) == null) return
    val unit = de.healthbuddy.app.food.Portions.unitsFor(item.name).firstOrNull()?.takeIf { it.grams > 1.0 } ?: return
    val g = parsePortionGrams(item.grams) ?: return
    val count = de.healthbuddy.app.food.Portions.countFor(g, unit)
    val step = if (count < 1.0 || unit.grams >= 100) 0.5 else 1.0
    Row(
        Modifier.padding(top = 6.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFFFF1E8)).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${unit.emoji} ≈ ${de.healthbuddy.app.food.Portions.formatCount(count)} ${unit.label(count)}", fontSize = 13.sp, color = Color(0xFF6B3A1E), modifier = Modifier.padding(horizontal = 6.dp))
        TextButton(enabled = count - step >= 0.5, onClick = { item.setGramsText(((count - step) * unit.grams).roundToInt().toString()) }) { Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        TextButton(onClick = { item.setGramsText(((count + step) * unit.grams).roundToInt().toString()) }) { Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Gewählte Denk-Animation für gesprochenen oder getippten Text. */
val TEXT_THINKING_STYLE = ThinkingStyle.WORDS

@Composable
fun RunningDialog(label: String, spoken: String? = null) {
    androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
        androidx.compose.material3.Surface(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 28.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (spoken != null && TEXT_THINKING_STYLE == ThinkingStyle.WORDS) {
                    ThinkingAnimation(ThinkingStyle.WORDS, spoken, Modifier.fillMaxWidth())
                } else {
                    // Fotos haben keinen Text: dann kreisen die Emojis um die Kugel
                    ThinkingAnimation(if (spoken != null) TEXT_THINKING_STYLE else ThinkingStyle.ORB, spoken.orEmpty(), Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun FailedDialog(failed: Analysis.Failed, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (failed.limitReached) "Kostenlimit erreicht" else "Das hat nicht geklappt") },
        text = {
            Column(Modifier.padding(top = 4.dp)) {
                Text(failed.message)
                if (failed.limitReached) {
                    Spacer(Modifier.height(8.dp))
                    Text("Du kannst das Limit in den Einstellungen erhöhen oder diese eine Anfrage trotzdem senden.")
                }
            }
        },
        confirmButton = {
            if (failed.retry != null) {
                TextButton(onClick = failed.retry) { Text("Trotzdem senden") }
            } else {
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = {
            if (failed.retry != null) TextButton(onClick = onDismiss) { Text("Abbrechen") }
        },
    )
}
