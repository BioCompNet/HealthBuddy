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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.roundToInt
import de.healthbuddy.app.HealthConnectManager

/** Liest eine Zahl, auch mit deutschem Komma ("72,5"). */
internal fun String.toNumber(): Double? = trim().replace(',', '.').toDoubleOrNull()

internal val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)

internal val hm = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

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
    androidx.health.connect.client.records.MealType.MEAL_TYPE_BREAKFAST to "🥐 Frühstück",
    androidx.health.connect.client.records.MealType.MEAL_TYPE_LUNCH to "🍝 Mittag",
    androidx.health.connect.client.records.MealType.MEAL_TYPE_DINNER to "🍲 Abend",
    androidx.health.connect.client.records.MealType.MEAL_TYPE_SNACK to "🍎 Snack",
)

/** Mahlzeit, Heute/Gestern und Uhrzeit (gemeinsam für Hand-Eintrag und KI-Ergebnis). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun MealTimePicker(
    meal: Int, onMeal: (Int) -> Unit,
    yesterday: Boolean, onYesterday: (Boolean) -> Unit,
    time: String, onTime: (String) -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 10.dp),
    ) {
        mealChoices.forEach { (t, l) -> Pill(l, selected = meal == t, color = Palette.Food) { onMeal(t) } }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Pill("Heute", selected = !yesterday, color = Palette.Food) { onYesterday(false) }
        Spacer(Modifier.width(6.dp))
        Pill("Gestern", selected = yesterday, color = Palette.Food) { onYesterday(true) }
        Spacer(Modifier.width(8.dp))
        val t = parseTime(time)
        OutlinedTextField(
            time, onTime, singleLine = true, isError = t == null,
            label = { Text(if (!yesterday && t != null && mealMeansYesterday(t)) "Uhrzeit (gestern)" else "Uhrzeit") },
            modifier = Modifier.width(110.dp),
        )
    }
}

/** Uhrzeit von "jetzt" im Format HH:mm. */
internal fun nowHm(): String = java.time.LocalTime.now().format(hm)

/** Essen von Hand eintragen oder bearbeiten: mit smarter Portion, Eiweiß, Mahlzeit, Tag und Uhrzeit. */
@Composable
fun FoodDialog(
    initial: de.healthbuddy.app.FoodEntry?,
    mealType: Int?,
    onDismiss: () -> Unit,
    onSave: (de.healthbuddy.app.FoodEntry) -> Unit,
    initialName: String = "",
    templates: List<de.healthbuddy.app.food.FoodTemplate> = emptyList(),
    onAskAi: ((String) -> Unit)? = null,
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        FoodSheet(initial, mealType, onDismiss, onSave, initialName, Modifier.padding(horizontal = 14.dp), templates = templates, onAskAi = onAskAi)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun FoodSheet(
    initial: de.healthbuddy.app.FoodEntry?,
    mealType: Int?,
    onDismiss: () -> Unit,
    onSave: (de.healthbuddy.app.FoodEntry) -> Unit,
    initialName: String = "",
    modifier: Modifier = Modifier,
    initialCount: Double? = null,
    templates: List<de.healthbuddy.app.food.FoodTemplate> = emptyList(),
    onAskAi: ((String) -> Unit)? = null,
    searchPreview: Boolean = false,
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

    // Neu eintragen oder ein gespeichertes Essen (bzw. Favorit) mit fester Menge?
    val isNew = initial == null || initial.id.isEmpty()
    // Gespeicherter Eintrag: Menge aus dem Namen lesen und anteilig umrechnen
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var blsReady by remember { mutableStateOf(de.healthbuddy.app.ai.Bls.isLoaded) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!blsReady) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { de.healthbuddy.app.ai.Bls.load(ctx) } }
            blsReady = de.healthbuddy.app.ai.Bls.isLoaded
        }
    }
    fun amountOf(n: String, k: Double, p: Double, c: Double, f: Double) =
        de.healthbuddy.app.food.AmountEdit.forEntry(n, k, p, c, f, de.healthbuddy.app.ai.NutritionTable.lookup(de.healthbuddy.app.food.AmountEdit.split(n).base))
    var amount by remember { mutableStateOf(initial?.let { amountOf(it.name, it.kcal, it.proteinG, it.carbsG, it.fatG) }) }
    // Aus der Vorschlagsliste gewählt (BLS-Eintrag mit Nährwerten)
    var picked by remember { mutableStateOf<Pair<String, de.healthbuddy.app.ai.NutritionTable.Per100>?>(null) }
    // Vorschläge nur, solange man selbst tippt
    var typing by remember { mutableStateOf(searchPreview) }
    // Smarte Portion: bekannte Lebensmittel in Scheiben, Stück, Bechern … statt Gramm
    val tablePer = remember(name, amount) { if (amount == null) de.healthbuddy.app.ai.NutritionTable.lookup(name) else null }
    val blsPer by androidx.compose.runtime.produceState<de.healthbuddy.app.ai.NutritionTable.Per100?>(null, name, blsReady) {
        value = if (amount == null && tablePer == null && blsReady && name.trim().length >= 3)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { de.healthbuddy.app.ai.Bls.lookup(name.trim())?.per100 } else null
    }
    val per = amount?.per ?: picked?.takeIf { it.first == name }?.second ?: tablePer ?: blsPer
    val units = remember(name, per, amount) {
        amount?.units ?: if (per != null) de.healthbuddy.app.food.Portions.unitsFor(name)
            .ifEmpty { listOf(de.healthbuddy.app.food.Portions.gramUnit(name), de.healthbuddy.app.food.AmountEdit.PIECE) } else emptyList()
    }
    var unitIndex by remember(units) { mutableIntStateOf(amount?.unitIndex ?: 0) }
    // selbst geändertes Stückgewicht („1 Zimtschnecke wiegt 95 g“)
    val overrides = remember(units) { androidx.compose.runtime.mutableStateMapOf<Int, Double>() }
    val effUnits = units.mapIndexed { i, u -> overrides[i]?.let { u.copy(grams = it) } ?: u }
    val unit = effUnits.getOrNull(unitIndex)
    var count by remember(units) {
        mutableStateOf(amount?.count ?: initialCount ?: if ((units.firstOrNull()?.grams ?: 2.0) <= 1.0) 100.0 else 1.0)
    }
    var portionUsed by remember { mutableStateOf(false) }
    fun applyPortion(c: Double, u: de.healthbuddy.app.food.PortionUnit) {
        val p = per ?: return
        val g = c * u.grams
        kcal = (p.kcal * g / 100).roundToInt().toString()
        protein = (p.protein * g / 100).roundToInt().toString()
        carbs = (p.carbs * g / 100).roundToInt().toString()
        fat = (p.fat * g / 100).roundToInt().toString()
        portionUsed = true
    }
    // Neues Essen mit bekannter Portion: gleich ausfüllen, solange man keine kcal getippt hat
    remember { if (initial == null && unit != null && kcal.isBlank()) applyPortion(count, unit); 0 }
    androidx.compose.runtime.LaunchedEffect(units) {
        if (initial == null && unit != null && (kcal.isBlank() || portionUsed)) applyPortion(count, unit)
    }

    val kcalValue = parseKcal(kcal)
    val gramsOk = parseGrams(protein) != null && parseGrams(carbs) != null && parseGrams(fat) != null
    val parsedTime = parseTime(time)
    val ok = name.isNotBlank() && kcalValue != null && gramsOk && parsedTime != null

    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp).heightIn(max = 720.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(46.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Palette.Food, Color(0xFFFFB38A)))),
                    contentAlignment = Alignment.Center,
                ) { Text("🍽️", fontSize = 22.sp) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(if (isNew) "Essen eintragen" else "Essen bearbeiten", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (amount != null) "Menge anpassen, ich rechne alles um." else "Kurz eintippen, den Rest rechne ich aus.", fontSize = 12.5.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                name, { name = it; typing = true; if (amount != null && isNew) amount = null },
                label = { Text(if (isNew) "Was hast du gegessen? Tippen, ich schlage vor" else "Was hast du gegessen?") }, singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
            if (isNew && typing) {
                val q = name.trim()
                val own = remember(q, templates) {
                    if (q.length < 2) emptyList() else templates.distinctBy { it.key }
                        .filter { t -> t.name.lowercase().split(' ', ',', '-').any { it.startsWith(q.lowercase()) } || t.name.lowercase().startsWith(q.lowercase()) }.take(3)
                }
                val found by androidx.compose.runtime.produceState(
                    if (searchPreview) de.healthbuddy.app.ai.Bls.suggest(q, 5) else emptyList(), q, blsReady,
                ) {
                    kotlinx.coroutines.delay(120)
                    value = if (q.length < 2 || !blsReady) emptyList()
                        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { de.healthbuddy.app.ai.Bls.suggest(q, 6 - own.size.coerceAtMost(2)) }
                }
                FoodSuggestions(
                    q, own, found, onAskAi,
                    onTemplate = { t ->
                        amount = amountOf(t.name, t.kcal, t.proteinG, t.carbsG, t.fatG)
                        name = t.name
                        kcal = "%.0f".format(t.kcal)
                        protein = t.proteinG.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
                        carbs = t.carbsG.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
                        fat = t.fatG.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
                        portionUsed = false; typing = false
                    },
                    onFood = { f ->
                        picked = f.name to f.per100
                        name = f.name
                        kcal = ""; portionUsed = true; typing = false
                    },
                )
            }
            if (unit != null && per != null) {
                PortionPicker(
                    effUnits, unitIndex, count,
                    onUnit = { i ->
                        val u = effUnits[i]
                        // gleiche Menge behalten, in der neuen Einheit gezählt
                        val grams = (unit.grams * count)
                        val c = if (u.grams <= 1.0) (Math.round(grams / 10.0) * 10.0).coerceAtLeast(10.0)
                            else de.healthbuddy.app.food.Portions.countFor(grams, u).coerceAtLeast(0.5)
                        unitIndex = i; count = c; applyPortion(c, u)
                    },
                    onCount = { c -> count = c; applyPortion(c, unit) },
                    kcalPer100 = per.kcal,
                    foodName = amount?.base ?: name,
                    showGrams = amount?.realGrams ?: true,
                    onPieceGrams = { g ->
                        overrides[unitIndex] = g
                        applyPortion(count, effUnits[unitIndex].copy(grams = g))
                        de.healthbuddy.app.food.Portions.setCustomPiece(amount?.base ?: name.trim(), g)
                    },
                )
            }
            // Ergebnis groß, Felder darunter zum Korrigieren
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                OutlinedTextField(kcal, { kcal = it }, label = { Text("kcal") }, isError = kcal.isNotBlank() && kcalValue == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(protein, { protein = it }, label = { Text("🥚 Eiweiß g") }, isError = parseGrams(protein) == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
            }
            ProteinPill(kcalValue ?: 0.0, if (kcalValue != null) parseGrams(protein) ?: 0.0 else 0.0, Modifier.padding(top = 6.dp).align(Alignment.End))
            if (more) {
                Row(Modifier.padding(top = 4.dp)) {
                    OutlinedTextField(carbs, { carbs = it }, label = { Text("🍞 Kohlenh. g") }, isError = parseGrams(carbs) == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(fat, { fat = it }, label = { Text("🧈 Fett g") }, isError = parseGrams(fat) == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
                }
            } else {
                TextButton(onClick = { more = true }) { Text("+ Kohlenhydrate und Fett") }
            }
            MealTimePicker(meal, { meal = it }, yesterday, { yesterday = it }, time, { time = it })
            val label = buildString {
                append(if (isNew) "Eintragen" else "Speichern")
                kcalValue?.let { append(" · ${it.roundToInt()} kcal") }
            }
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 54.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(
                        if (ok) androidx.compose.ui.graphics.Brush.linearGradient(listOf(Palette.Food, Color(0xFFFFB38A)))
                        else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFC9CDD6), Color(0xFFC9CDD6))),
                    )
                    .clickable(enabled = ok) {
                        // Bearbeiten: ursprünglicher Tag bleibt, solange Heute/Gestern nicht umgestellt wurde
                        // (nur bei Einträgen von gestern; bei heutigen gilt dieselbe Regel wie beim Neu-Eintragen)
                        val keepDay = startTime != null && startTime.toLocalDate() != today && yesterday == (startTime.toLocalDate().isBefore(today))
                        val at = if (keepDay) startTime!!.toLocalDate().atTime(parsedTime ?: java.time.LocalTime.now()).atZone(zone).toInstant()
                        else mealInstant(yesterday, parsedTime ?: java.time.LocalTime.now(), today)
                        // Portion im Namen merken ("Käse, 2 Scheiben"), damit man es im Tagebuch sieht
                        val finalName = when {
                            !portionUsed || unit == null -> name.trim()
                            amount != null -> de.healthbuddy.app.food.AmountEdit.label(de.healthbuddy.app.food.AmountEdit.split(name).base, count, unit)
                            else -> de.healthbuddy.app.food.AmountEdit.label(name.trim(), count, unit)
                        }
                        onSave(
                            de.healthbuddy.app.FoodEntry(
                                id = if (isNew) "" else initial!!.id,
                                name = finalName,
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
                contentAlignment = Alignment.Center,
            ) { Text(label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp) }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Abbrechen") }
        }
    }
}

/** Vorschläge beim Tippen: eigenes Essen, Lebensmittel aus dem BLS, oder die KI fragen. */
@Composable
private fun FoodSuggestions(
    query: String,
    own: List<de.healthbuddy.app.food.FoodTemplate>,
    found: List<de.healthbuddy.app.ai.Bls.Food>,
    onAskAi: ((String) -> Unit)?,
    onTemplate: (de.healthbuddy.app.food.FoodTemplate) -> Unit,
    onFood: (de.healthbuddy.app.ai.Bls.Food) -> Unit,
) {
    if (query.length < 2 || (own.isEmpty() && found.isEmpty() && onAskAi == null)) return
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            .background(Color(0xFFFFF6F0)).padding(vertical = 4.dp),
    ) {
        @Composable
        fun row(icon: String, title: String, sub: String, kcal: Double = 0.0, protein: Double = 0.0, per: String = "", onClick: () -> Unit) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFFFFE6D6)),
                    contentAlignment = Alignment.Center,
                ) { Text(icon, fontSize = 17.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(sub, fontSize = 11.5.sp, color = Color(0xFF8A5A3C), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                // Eiweiß der üblichen Portion mit Ampel, damit man schon beim Aussuchen sieht, was viel bringt
                if (protein > 0) Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                    ProteinPill(kcal, protein, dark = false)
                    Text("🥚 ${protein.roundToInt()} g$per", fontSize = 11.sp, color = Color(0xFF8A5A3C), maxLines = 1)
                }
            }
        }
        own.forEach { t ->
            row("★", t.name, "${t.kcal.roundToInt()} kcal · schon mal gegessen", t.kcal, t.proteinG) { onTemplate(t) }
        }
        found.forEach { f ->
            val emoji = de.healthbuddy.app.food.Portions.unitsFor(f.name).firstOrNull()?.emoji?.takeIf { it.isNotBlank() } ?: "🍽️"
            val g = remember(f.code) { de.healthbuddy.app.food.Protein.usualGrams(f.name) }
            val u = de.healthbuddy.app.food.Units.short(f.name)
            row(emoji, f.name, "${f.kcal.roundToInt()} kcal je 100 $u · BLS", f.kcal * g / 100, f.protein * g / 100, " je ${g.roundToInt()} $u") { onFood(f) }
        }
        if (onAskAi != null) {
            row("✨", "„$query“ von der KI ausrechnen", "Gerichte, Marken, mehrere Sachen auf einmal") { onAskAi(query) }
        }
    }
}

/** Einheit wählen (Scheibe, Packung, Gramm) und mit − / + zählen. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun PortionPicker(
    units: List<de.healthbuddy.app.food.PortionUnit>,
    unitIndex: Int,
    count: Double,
    onUnit: (Int) -> Unit,
    onCount: (Double) -> Unit,
    kcalPer100: Double,
    foodName: String = "",
    showGrams: Boolean = true,
    onPieceGrams: ((Double) -> Unit)? = null,
) {
    val unit = units[unitIndex]
    val g1 = de.healthbuddy.app.food.Units.short(foodName)
    val isGram = unit.grams <= 1.0
    val step = if (isGram) 10.0 else if (count < 1.0 || unit.grams >= 100) 0.5 else 1.0
    Column(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(Color(0xFFFFF1E8)).padding(12.dp),
    ) {
        Text(
            if (showGrams) "Wie viel?" else "Wie viel? 1 Portion = so wie eingetragen",
            fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF6B3A1E),
        )
        if (units.size > 1) androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            units.forEachIndexed { i, u ->
                val text = if (u.grams <= 1.0) u.singular else "${u.singular} · ${u.grams.roundToInt()} $g1"
                Pill(text.trim(), selected = i == unitIndex, color = Palette.Food) { onUnit(i) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton("−", enabled = count - step >= (if (isGram) 10.0 else 0.5)) { onCount(count - step) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (isGram) "${count.roundToInt()} $g1" else "${de.healthbuddy.app.food.Portions.formatCount(count)} ${unit.label(count)}",
                    fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3B2418),
                )
                val g = count * unit.grams
                Text(
                    (if (isGram || !showGrams) "" else "${g.roundToInt()} $g1 · ") + "${(kcalPer100 * g / 100).roundToInt()} kcal",
                    fontSize = 12.5.sp, color = Color(0xFF8A5A3C),
                )
            }
            StepButton("+", enabled = count + step <= (if (isGram) 3000.0 else 50.0)) { onCount(count + step) }
        }
        if (!isGram && showGrams && onPieceGrams != null) {
            var text by remember(unitIndex) { mutableStateOf(unit.grams.roundToInt().toString()) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⚖️  1 ${unit.singular} wiegt", fontSize = 13.sp, color = Color(0xFF8A5A3C), modifier = Modifier.weight(1f))
                OutlinedTextField(
                    text, { v -> text = v; v.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.5..5000.0 }?.let(onPieceGrams) },
                    singleLine = true, keyboardOptions = numberKeyboard,
                    isError = text.replace(',', '.').toDoubleOrNull()?.let { it !in 0.5..5000.0 } ?: true,
                    suffix = { Text(g1) }, modifier = Modifier.width(110.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun StepButton(t: String, enabled: Boolean, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(52.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .background(if (enabled) Palette.Food else Color(0xFFE3D6CE))
            .clickable(enabled = enabled, onClickLabel = if (t == "+") "Mehr" else "Weniger", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(t, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }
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
