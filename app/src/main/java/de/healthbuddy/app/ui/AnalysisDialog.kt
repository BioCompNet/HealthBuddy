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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
    /** Quelle der Werte (BLS-Name, Sorte, Gelerntes), solange man den Namen nicht von Hand ändert. */
    private var bls = item.ref
    private var refName = item.name
    val ref: String? get() = bls?.takeIf { name == refName }
    /** Rückfrage-Knöpfe, wenn der Name zu allgemein ist („Brötchen“). */
    val clarify: List<String> get() = de.healthbuddy.app.food.Clarify.options(name)
    /** Rückfrage zur Plausibilität mit „Ja, stimmt“ bestätigt. */
    var warnOk by mutableStateOf(false)
    /** Menge selbst in Gramm korrigiert (zum Lernen). */
    var gramsEdited = false
        private set
    /** Es gibt Sorten zum Wählen (Milch, Quark …). */
    val hasVariants: Boolean get() = de.healthbuddy.app.food.Variants.forName(name).isNotEmpty()
    var grams by mutableStateOf(item.grams.roundToInt().toString())
        private set
    var kcal by mutableStateOf(item.kcal.roundToInt().toString())
        private set
    val original = item

    /** Zählbare Einheit: bekannt (Brötchen, Macaron …) oder „Stück“ mit geschätztem Gewicht. */
    private val knownUnit = de.healthbuddy.app.food.Portions.countUnit(item.name)
    var pieceG by mutableStateOf(
        (knownUnit?.grams ?: item.count?.takeIf { it > 0 && item.grams > 0 }?.let { item.grams / it } ?: item.grams.takeIf { it > 0 } ?: 30.0)
            .roundToInt().coerceAtLeast(1).toString(),
    )
        private set
    /** Stück statt Gramm, wenn das Essen zählbar ist oder eine Stückzahl gesagt wurde. */
    var countMode by mutableStateOf((knownUnit != null || item.count != null) && item.ref?.startsWith(YESTERDAY_REF) != true)
    val unit: de.healthbuddy.app.food.PortionUnit get() {
        val g = parsePortionGrams(pieceG)?.takeIf { it >= 0.5 } ?: knownUnit?.grams ?: 30.0
        return (knownUnit ?: de.healthbuddy.app.food.PortionUnit("Stück", "Stück", g)).copy(grams = g)
    }

    /** Stückgewicht ändern: Stückzahl bleibt, Gramm und kcal rechnen sich neu; die App merkt es sich. */
    fun setPieceText(v: String) {
        val old = unit.grams
        val count = (parsePortionGrams(grams) ?: old) / old
        pieceG = v
        val g = parsePortionGrams(v)?.takeIf { it >= 0.5 } ?: return
        setGramsText((count * g).roundToInt().coerceAtLeast(1).toString())
        if (name.isNotBlank()) de.healthbuddy.app.food.Portions.setCustomPiece(name.trim(), g)
    }

    /** Hat man kcal selbst geändert, rechnen Gramm sie nicht mehr um. */
    private var kcalTouched = false

    /** Gewählte Sorte (z. B. Magerquark): dann rechnen wir mit ihren Nährwerten. */
    private var per: de.healthbuddy.app.ai.NutritionTable.Per100? = null

    fun setGramsText(v: String) {
        grams = v
        val g = parsePortionGrams(v)?.takeIf { v.isNotBlank() } ?: return
        val p = per
        if (kcalTouched) return
        if (p != null) kcal = (p.kcal * g / 100).roundToInt().toString()
        else if (original.grams > 0) kcal = (original.kcal * g / original.grams).roundToInt().toString()
    }

    /** Antwort auf die Rückfrage: genaue Sorte mit Werten aus der Tabelle. */
    fun applyFood(label: String) {
        val f = de.healthbuddy.app.ai.Bls.lookup(label) ?: return
        name = label
        refName = label
        bls = f.name
        per = f.per100
        kcalTouched = false
        setGramsText(grams)
    }

    fun userGrams(v: String) {
        if (original.count == null) gramsEdited = true
        setGramsText(v)
    }

    fun applyVariant(v: de.healthbuddy.app.food.Variant) {
        name = v.name
        refName = v.name
        bls = de.healthbuddy.app.ai.Bls.TABLE + v.name
        per = v.per100
        kcalTouched = false
        setGramsText(grams)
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
        val p = per
        if (p != null && !kcalTouched) return FoodItem(name.trim(), g, k, p.protein * g / 100, p.carbs * g / 100, p.fat * g / 100, ref = ref, sugarG = p.sugar * g / 100)
        // Makros anteilig mitskalieren, wenn die kcal geändert wurden
        val f = if (original.kcal > 0) k / original.kcal else 1.0
        // selbst geänderte kcal gelten als geprüft
        return FoodItem(name.trim(), g, k, original.proteinG * f, original.carbsG * f, original.fatG * f, ref = ref ?: if (kcalTouched) "Selbst eingetragen" else null, sugarG = original.sugarG * f)
    }
}

@Composable
fun AnalysisDialog(
    result: Analysis.Result,
    onSave: (FoodAnalysis, Int, java.time.Instant) -> Unit,
    onDismiss: () -> Unit,
    initialMeal: Int? = null,
    /** Foto + Satz: mit Hinweis neu schätzen. */
    onRefine: ((String) -> Unit)? = null,
    /** Zu schon Gesammeltem dazulegen; Mahlzeit und Uhrzeit stehen dann auf der Prüfseite. */
    collect: Boolean = false,
    initialDay: java.time.LocalDate = java.time.LocalDate.now(),
) {
    val state = rememberAnalysisState(result.analysis, initialMeal, initialDay)
    state.onRefine = onRefine
    state.collect = collect
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnalysisSheet(result, state, { state.learn(); onSave(state.toAnalysis(), state.meal, state.instant()) }, onDismiss, Modifier.padding(horizontal = 12.dp))
    }
}

/** Gleicher Inhalt wie der Dialog (für Vorschaubilder). */
@Composable
internal fun AnalysisCard(result: Analysis.Result, initialMeal: Int? = null, initialDay: java.time.LocalDate = java.time.LocalDate.now()) {
    val state = rememberAnalysisState(result.analysis, initialMeal, initialDay)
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
            ) { Text("${if (state.collect) "Dazulegen" else forDay(state.day, "Eintragen")} · ${total.roundToInt()} kcal", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp) }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Verwerfen") }
        }
    }
}

/** Quelle für „wie gestern“ (nichts lernen, eigenes Schild). */
internal const val YESTERDAY_SOURCE = "Von gestern übernommen"
internal const val YESTERDAY_REF = "Gestern: "

private fun dialogTitle(a: FoodAnalysis) = if (a.isFood) "Soll ich das eintragen?" else "Kein Essen erkannt"

private class AnalysisState(val analysis: FoodAnalysis, initialMeal: Int?, initialDay: java.time.LocalDate) {
    var title by mutableStateOf(analysis.title)
    val items = mutableStateListOf<EditableItem>().apply { addAll(analysis.items.map { EditableItem(it) }) }
    var meal by mutableStateOf(initialMeal ?: de.healthbuddy.app.HealthConnectManager.guessMealType())
    var onRefine: ((String) -> Unit)? = null
    var collect = false
    var hint by mutableStateOf("")
    var day by mutableStateOf(initialDay)
        private set
    var time by mutableStateOf(usual(initialDay, meal))
    /** Vergangene Tage schlagen die übliche Uhrzeit der Mahlzeit vor, bis man selbst eine tippt. */
    private var suggested = time
    private fun usual(d: java.time.LocalDate, m: Int) = if (d == java.time.LocalDate.now()) nowHm() else de.healthbuddy.app.food.EntryDay.usualTime(m).format(hm)
    fun pick(d: java.time.LocalDate, m: Int) {
        val untouched = time == suggested
        day = d; meal = m
        if (untouched) { suggested = usual(d, m); time = suggested }
    }
    val canSave: Boolean get() = items.any { it.name.isNotBlank() } && items.all { it.name.isBlank() || it.valid } &&
        title.isNotBlank() && parseTime(time) != null
    fun instant(): java.time.Instant {
        return mealInstant(day, parseTime(time) ?: java.time.LocalTime.now())
    }
    /** Korrekturen merken, damit es beim nächsten Mal gleich stimmt. */
    fun learn() {
        if (analysis.source == YESTERDAY_SOURCE) return
        items.filter { it.name.isNotBlank() && it.original.name.isNotBlank() && it.valid }
            .forEach { de.healthbuddy.app.food.Learned.remember(it.original, it.toItem(), it.gramsEdited) }
    }

    fun toAnalysis() = analysis.copy(
        isFood = true,
        title = title.trim(),
        items = items.map { it.toItem() }.filter { it.name.isNotBlank() },
    )
}

@Composable
private fun rememberAnalysisState(a: FoodAnalysis, initialMeal: Int? = null, initialDay: java.time.LocalDate = java.time.LocalDate.now()) = remember(a) { AnalysisState(a, initialMeal, initialDay) }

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
            PhotoHint(state)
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
                val dish = de.healthbuddy.app.food.Dishes.isDish(it.ref)
                val ownFood = de.healthbuddy.app.food.OwnFoods.isOwn(it.ref) || dish
                // Gericht ohne bekanntes Gewicht: die Portion steht im Namen, zu ändern sind nur die kcal
                val portionOnly = dish && it.original.grams <= 0
                // Eigene Lebensmittel sind eindeutig: keine Sorte wählen, nicht mit der Tabelle vergleichen
                if (!ownFood) {
                    VariantPicker(it)
                    ClarifyChips(it)
                }
                // Woher die Zahlen kommen: geprüfte Tabelle oder Schätzung der KI
                SourceLine(it.ref, it.hasVariants)
                // Jedes Lebensmittel: in Stück oder in Gramm, wie man mag
                val unit = it.unit
                val gramMode = !it.countMode
                if (!portionOnly) {
                    val g = parsePortionGrams(it.grams)?.roundToInt() ?: 0
                    AmountToggle(
                        unit.plural, "${de.healthbuddy.app.food.Units.long(it.name)} · ≈ $g ${de.healthbuddy.app.food.Units.short(it.name)}",
                        gramMode, { m -> it.countMode = !m }, Modifier.padding(top = 6.dp, end = 6.dp),
                    )
                }
                Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (portionOnly) Unit
                    else if (!gramMode) {
                        CountField(it, unit, Modifier.weight(1.25f))
                    } else {
                        OutlinedTextField(it.grams, { v -> it.userGrams(v) }, isError = parsePortionGrams(it.grams) == null, label = { Text(de.healthbuddy.app.food.Units.long(it.name)) }, singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    }
                    if (!portionOnly) Spacer(Modifier.width(8.dp))
                    OutlinedTextField(it.kcal, { v -> it.setKcalText(v) }, isError = parseKcal(it.kcal) == null, label = { Text("kcal") }, singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                val now = it.toItem()
                if (now.proteinG > 0) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProteinPill(now.kcal, now.proteinG)
                    Text("  🥚 ${now.proteinG.roundToInt()} g Eiweiß", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (portionOnly) Unit else if (!gramMode) PieceWeightRow(it) else HandPortions(it)
                // sanfte Rückfrage statt rotem Fehler; „Ja, stimmt“ blendet sie aus
                val typical = remember(it.name, ownFood) { if (it.name.length >= 3 && !ownFood) de.healthbuddy.app.ai.Bls.lookup(it.name)?.kcal else null }
                de.healthbuddy.app.ai.Plausibility.warning(it.name, parsePortionGrams(it.grams), parseKcal(it.kcal), typical)
                    ?.takeIf { _ -> !it.warnOk }?.let { w -> GentleQuestion(w) { it.warnOk = true } }
            }
        }
        TextButton(onClick = { items.add(EditableItem(FoodItem("", 0.0, 0.0))) }) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text(" Lebensmittel hinzufügen")
        }
        Text("Gesamt: ${total.roundToInt()} kcal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val totalProtein = items.filter { it.name.isNotBlank() }.sumOf { it.toItem().proteinG }
        if (totalProtein > 0) Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            ProteinPill(total, totalProtein)
            Text("  🥚 ${totalProtein.roundToInt()} g Eiweiß", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        var mealOk by remember { mutableStateOf(false) }
        de.healthbuddy.app.ai.Plausibility.mealWarning(total)?.takeIf { !mealOk }?.let { w -> GentleQuestion(w) { mealOk = true } }
        Text(
            "Schätzung, etwa ${(total * 0.8).roundToInt()}–${(total * 1.2).roundToInt()} kcal. Öl, Soße oder Getränk vergessen? Einfach oben ergänzen.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(6.dp))
        if (!state.collect) MealTimePicker(state.meal, { state.pick(state.day, it) }, state.day, { state.pick(it, state.meal) }, state.time, { state.time = it })
        Spacer(Modifier.height(4.dp))
        Text(
            a.source + if (a.costUsd > 0) " · Kosten: %.4f $".format(a.costUsd) else " · kostenlos",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Sorte wählen (Magerquark, Vollmilch …), wenn es das Lebensmittel in mehreren Stufen gibt. */
@Composable
private fun VariantPicker(item: EditableItem) {
    val variants = remember(item.name) { de.healthbuddy.app.food.Variants.forName(item.name) }
    if (variants.isEmpty()) return
    // eindeutig genannt („Magerquark“) oder schon aus dem Suchnamen der KI erkannt („Vollmilch“)
    val chosen = remember(item.name, item.ref) {
        de.healthbuddy.app.food.Variants.matching(item.name)
            ?: variants.firstOrNull { item.ref == de.healthbuddy.app.ai.Bls.TABLE + it.name }
    }
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(top = 8.dp, end = 6.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                .background(if (chosen == null) Color(0xFFFFE9DC) else MaterialTheme.colorScheme.surface)
                .clickable { open = true }.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sorte", fontSize = 11.sp, lineHeight = 14.sp, color = Color(0xFF8A5A3C))
                Text(chosen?.name ?: "Welche genau? Bitte wählen", fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
            }
            Text("▾", fontSize = 18.sp, color = Color(0xFF8A5A3C))
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            variants.forEach { v ->
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Column {
                            Text(v.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${v.per100.kcal.roundToInt()} kcal · ${"%.1f".format(java.util.Locale.GERMANY, v.per100.protein)} g Eiweiß pro 100 ${de.healthbuddy.app.food.Units.short(v.name)}",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = { item.applyVariant(v); open = false },
                )
            }
        }
    }
}

/** Foto + Sprache: ein Satz dazu macht die Schätzung genauer („Linsensuppe mit Würstchen“). */
@Composable
private fun PhotoHint(state: AnalysisState) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFEAF2FF)).padding(10.dp),
    ) {
        Text("🎙️ Sag oder schreib dazu, was es ist. Das Foto zeigt die Menge.", fontSize = 12.5.sp, color = Color(0xFF2E5C9A), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                state.hint, { state.hint = it }, singleLine = true, placeholder = { Text("z. B. Linsensuppe mit 2 Würstchen") },
                shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (state.hint.isNotBlank() && state.onRefine != null) Color(0xFF2E6FB8) else Color(0xFFB9C7DA))
                    .clickable(enabled = state.hint.isNotBlank() && state.onRefine != null, onClickLabel = "Neu schätzen") { state.onRefine?.invoke(state.hint.trim()) },
                contentAlignment = Alignment.Center,
            ) { Text("🔄", fontSize = 20.sp) }
        }
    }
}

/** Mengen-Hilfe: Alltagsmaße zum Antippen statt in Gramm zu denken. */
private val SOLID_MEASURES = listOf(Triple("🥄", "1 Esslöffel", 15), Triple("🤏", "Handvoll", 30), Triple("✊", "Faust", 150), Triple("🍽️", "Teller", 300))
private val LIQUID_MEASURES = listOf(Triple("🥄", "1 Esslöffel", 15), Triple("☕", "Tasse", 200), Triple("🥛", "Glas", 250), Triple("🍶", "Flasche", 500))

@Composable
private fun HandPortions(item: EditableItem) {
    val liquid = de.healthbuddy.app.food.Units.isLiquid(item.name)
    val u = de.healthbuddy.app.food.Units.short(item.name)
    val current = parsePortionGrams(item.grams)?.roundToInt()
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, end = 6.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
    ) {
        (if (liquid) LIQUID_MEASURES else SOLID_MEASURES).forEach { (icon, label, g) ->
            val sel = current == g
            Column(
                Modifier.widthIn(min = 74.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) Palette.Food else Color(0xFFFFE9DC))
                    .clickable(onClickLabel = label) { item.userGrams(g.toString()) }
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(icon, fontSize = 20.sp)
                Text(label, fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) Color.White else Color(0xFF8A5A3C), maxLines = 1)
                Text("$g $u", fontSize = 10.sp, lineHeight = 13.sp, color = if (sel) Color.White else Color(0xFF8A5A3C))
            }
        }
    }
}

/** Freundliche Nachfrage („… stimmt das?“) mit „Ja, stimmt“. */
@Composable
private fun GentleQuestion(text: String, onOk: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, end = 6.dp).clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFFF4D6)).padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🧐", fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 12.5.sp, lineHeight = 16.sp, color = Color(0xFF7A5A00), modifier = Modifier.weight(1f))
        TextButton(onClick = onOk) { Text("Ja, stimmt", fontSize = 12.5.sp) }
    }
}

/** Rückfrage statt Raten: „Welches genau?“ mit 2–4 Knöpfen. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ClarifyChips(item: EditableItem) {
    val opts = item.clarify
    if (opts.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, end = 6.dp).clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFFF3E0)).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text("🤔  Welches genau?", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF8A5A3C))
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            opts.forEach { o ->
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White)
                        .clickable(onClickLabel = o) { item.applyFood(o) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) { Text(o, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Food) }
            }
        }
    }
}

/** „1 Zimtstern wiegt [12] g“: Stückgewicht selbst festlegen. */
@Composable
private fun PieceWeightRow(item: EditableItem) {
    val u = de.healthbuddy.app.food.Units.short(item.name)
    Row(Modifier.padding(top = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("⚖️  1 ${item.unit.singular} wiegt", fontSize = 13.sp, color = Color(0xFF8A5A3C), modifier = Modifier.weight(1f))
        OutlinedTextField(
            item.pieceG, { v -> item.setPieceText(v) }, singleLine = true, keyboardOptions = numberKeyboard,
            isError = parsePortionGrams(item.pieceG)?.let { it < 0.5 } ?: true,
            suffix = { Text(u) }, modifier = Modifier.width(110.dp),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
        )
    }
}

/** Umschalter „Stück | Gramm“: Menge zählen oder genau wiegen. */
@Composable
internal fun AmountToggle(countLabel: String, gramLabel: String, gramMode: Boolean, onMode: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFFFE9DC)).padding(3.dp)) {
        listOf(false to countLabel, true to gramLabel).forEach { (m, label) ->
            val sel = gramMode == m
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (sel) Palette.Food else Color.Transparent)
                    .clickable(onClickLabel = label) { onMode(m) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    color = if (sel) Color.White else Color(0xFF8A5A3C), maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Menge als Anzahl (−  1 Stück  +), gleich hoch wie ein Textfeld. */
@Composable
private fun CountField(item: EditableItem, unit: de.healthbuddy.app.food.PortionUnit, modifier: Modifier) {
    val g = parsePortionGrams(item.grams) ?: unit.grams
    val count = de.healthbuddy.app.food.Portions.countFor(g, unit).coerceAtLeast(0.5)
    val step = if (count < 1.0 || unit.grams >= 100) 0.5 else 1.0
    fun set(c: Double) = item.setGramsText((c * unit.grams).roundToInt().toString())
    Row(
        modifier.padding(top = 8.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFFFE9DC)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(enabled = count - step >= 0.5, onClick = { set(count - step) }, modifier = Modifier.width(40.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("−", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                de.healthbuddy.app.food.Portions.formatCount(count),
                fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3B2418), maxLines = 1,
            )
            Text(unit.label(count), fontSize = 11.sp, lineHeight = 14.sp, color = Color(0xFF8A5A3C), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        TextButton(onClick = { set(count + step) }, modifier = Modifier.width(40.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Gewählte Denk-Animation für gesprochenen oder getippten Text. */
val TEXT_THINKING_STYLE = ThinkingStyle.CAULDRON

@Composable
fun RunningDialog(label: String, spoken: String? = null) {
    androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
        androidx.compose.material3.Surface(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 28.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ThinkingAnimation(TEXT_THINKING_STYLE, spoken.orEmpty(), Modifier.fillMaxWidth())
                if (spoken == null) {
                    Spacer(Modifier.height(4.dp))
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


/** Herkunft der Nährwerte als kleine farbige Zeile, damit man weiß, was geprüft ist und was geschätzt. */
@Composable
private fun SourceLine(ref: String?, hasVariants: Boolean) {
    val (icon, text, color) = when {
        ref == null && hasVariants -> Triple("🥛", "Sorte oben wählen, dann stimmen die Werte genau", Color(0xFF8A6D00))
        ref == null -> Triple("🤖", "Von der KI geschätzt, kurz prüfen", Color(0xFFB86E00))
        ref.startsWith(de.healthbuddy.app.food.Learned.REF) -> Triple("🧠", "So wie du es zuletzt korrigiert hast", Color(0xFF6A4BC4))
        de.healthbuddy.app.food.OwnFoods.isOwn(ref) -> Triple("🥫", "Dein Lebensmittel · genau deine Werte", Color(0xFF1F6F6A))
        de.healthbuddy.app.food.Dishes.isDish(ref) -> Triple("🍽️", "Dein Gericht · deine eigenen Werte", Color(0xFF9A4A12))
        ref.startsWith(YESTERDAY_REF) -> Triple("📅", "Wie gestern eingetragen", Color(0xFF2E6FB8))
        ref.startsWith("Open Food Facts") -> Triple("🏷️", ref.removePrefix("Open Food Facts: ") + ", laut Packung", Color(0xFF2E7D4F))
        ref.startsWith(de.healthbuddy.app.ai.Bls.TABLE) -> Triple("✅", ref.removePrefix(de.healthbuddy.app.ai.Bls.TABLE) + " · Werte aus der Tabelle", Color(0xFF2E7D4F))
        else -> Triple("✅", "$ref · Bundeslebensmittelschlüssel", Color(0xFF2E7D4F))
    }
    Row(
        Modifier.padding(end = 6.dp, top = 8.dp, bottom = 2.dp).clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.10f)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 11.5.sp, lineHeight = 14.sp, color = color, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
