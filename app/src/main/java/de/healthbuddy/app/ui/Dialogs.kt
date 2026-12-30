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

/** Zeitpunkt aus Tag und Uhrzeit; bei heute gilt [mealMeansYesterday]. */
internal fun mealInstant(day: java.time.LocalDate, time: java.time.LocalTime): java.time.Instant {
    val real = if (day == java.time.LocalDate.now() && mealMeansYesterday(time)) day.minusDays(1) else day
    return real.atTime(time).atZone(java.time.ZoneId.systemDefault()).toInstant()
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

/** Mahlzeit, Tag und Uhrzeit (gemeinsam für Hand-Eintrag und KI-Ergebnis). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun MealTimePicker(
    meal: Int, onMeal: (Int) -> Unit,
    day: java.time.LocalDate, onDay: (java.time.LocalDate) -> Unit,
    time: String, onTime: (String) -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 10.dp),
    ) {
        mealChoices.forEach { (t, l) -> Pill(l, selected = meal == t, color = Palette.Food) { onMeal(t) } }
    }
    DayPills(day, Palette.Food, Modifier.padding(top = 8.dp), onDay = onDay)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        val t = parseTime(time)
        OutlinedTextField(
            time, onTime, singleLine = true, isError = t == null,
            label = { Text(if (day == java.time.LocalDate.now() && t != null && mealMeansYesterday(t)) "Uhrzeit (gestern)" else "Uhrzeit") },
            modifier = Modifier.width(150.dp),
        )
    }
}

/** Uhrzeit von "jetzt" im Format HH:mm. */
internal fun nowHm(): String = java.time.LocalTime.now().format(hm)

/** In den Designs stellt die Essensseite die Menge ein (Rad, Plus oder Zahlen); das Fenster fragt dann nicht danach. */
internal class AmountLater(
    /** Noch nichts gesammelt: „Gesamte Menge“ lässt sich gleich eintragen. */
    val first: Boolean,
    /** Weiter zur Menge; das Produkt nur, wenn es aus dem Supermarkt kommt. */
    val next: (de.healthbuddy.app.food.FoodTemplate, de.healthbuddy.app.food.Product?) -> Unit,
    /** Eigenes Lebensmittel angetippt. */
    val own: (de.healthbuddy.app.food.OwnFood) -> Unit,
    /** Gesamte Menge dazulegen und das Nächste aussuchen. */
    val more: (de.healthbuddy.app.food.FoodTemplate) -> Unit,
)

/** Essen von Hand eintragen oder bearbeiten: mit smarter Portion, Eiweiß, Mahlzeit, Tag und Uhrzeit. */
@Composable
internal fun FoodDialog(
    initial: de.healthbuddy.app.FoodEntry?,
    mealType: Int?,
    onDismiss: () -> Unit,
    onSave: (de.healthbuddy.app.FoodEntry) -> Unit,
    initialName: String = "",
    templates: List<de.healthbuddy.app.food.FoodTemplate> = emptyList(),
    onAskAi: ((String) -> Unit)? = null,
    ownFoods: List<de.healthbuddy.app.food.OwnFood> = emptyList(),
    onSaveOwn: ((de.healthbuddy.app.food.OwnFood) -> Unit)? = null,
    collect: String? = null,
    /** Supermarkt-Produkte in der Suche. */
    market: Market? = null,
    later: AmountLater? = null,
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        FoodSheet(initial, mealType, onDismiss, onSave, initialName, Modifier.padding(horizontal = 14.dp), templates = templates, onAskAi = onAskAi, ownFoods = ownFoods, onSaveOwn = onSaveOwn, collect = collect, market = market, later = later)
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
    ownFoods: List<de.healthbuddy.app.food.OwnFood> = emptyList(),
    onSaveOwn: ((de.healthbuddy.app.food.OwnFood) -> Unit)? = null,
    initialLabel: LabelValues? = null,
    /** Knopftext beim Sammeln („Dazulegen“); Mahlzeit und Uhrzeit kommen dann erst auf der Prüfseite. */
    collect: String? = null,
    market: Market? = null,
    initialProduct: de.healthbuddy.app.food.Product? = null,
    later: AmountLater? = null,
    per100: Boolean = true,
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
    var day by remember { mutableStateOf(startTime?.toLocalDate() ?: today) }
    var time by remember { mutableStateOf((startTime?.toLocalTime() ?: java.time.LocalTime.now()).format(hm)) }
    var sugar by remember { mutableStateOf(initial?.sugarG?.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: "") }
    var more by remember { mutableStateOf(carbs.isNotEmpty() || fat.isNotEmpty() || sugar.isNotEmpty()) }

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
    fun amountOf(n: String, k: Double, p: Double, c: Double, f: Double, s: Double) =
        de.healthbuddy.app.food.AmountEdit.forEntry(n, k, p, c, f, de.healthbuddy.app.ai.NutritionTable.lookup(de.healthbuddy.app.food.AmountEdit.split(n).base), s)
    var amount by remember { mutableStateOf(initial?.takeIf { later == null }?.let { amountOf(it.name, it.kcal, it.proteinG, it.carbsG, it.fatG, it.sugarG) }) }
    // Aus der Vorschlagsliste gewählt (BLS-Eintrag mit Nährwerten)
    var picked by remember { mutableStateOf(initialProduct?.let { it.title to it.per100 }) }
    // Aus dem Supermarkt gewählt, oder ein gemerktes Lebensmittel, dessen Packung wir kennen
    var pickedProduct by remember { mutableStateOf(initialProduct) }
    // Vorschläge nur, solange man selbst tippt
    var typing by remember { mutableStateOf(searchPreview) }
    // Smarte Portion: bekannte Lebensmittel in Scheiben, Stück, Bechern … statt Gramm
    val tablePer = remember(name, amount) { if (amount == null) de.healthbuddy.app.ai.NutritionTable.lookup(name) else null }
    val blsPer by androidx.compose.runtime.produceState<de.healthbuddy.app.ai.NutritionTable.Per100?>(null, name, blsReady) {
        value = if (amount == null && tablePer == null && blsReady && name.trim().length >= 3)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { de.healthbuddy.app.ai.Bls.lookup(name.trim())?.per100 } else null
    }
    val saved = remember(name, ownFoods) { de.healthbuddy.app.food.OwnFoods.find(ownFoods, name) }
    val knownPer = picked?.takeIf { it.first == name }?.second ?: saved?.per100 ?: tablePer ?: blsPer

    // Neues Essen: Werte je 100 g plus gegessene Menge, oder gleich die Werte der gesamten Menge
    var per100Mode by remember { mutableStateOf(per100) }
    var label by remember { mutableStateOf(initialLabel ?: LabelValues()) }
    var editLabel by remember { mutableStateOf(initialLabel != null) }
    var keepFood by remember { mutableStateOf(true) }
    val byPortion = isNew && amount == null && per100Mode
    // Packungswerte abfragen, wenn das Lebensmittel unbekannt ist oder man sie selbst ändern will
    val labelOpen = byPortion && (editLabel || knownPer == null)
    val per = amount?.per ?: if (!byPortion) null else if (labelOpen) label.parsed() else knownPer
    val showPortion = amount != null || labelOpen || per != null
    val savedProduct by androidx.compose.runtime.produceState<de.healthbuddy.app.food.Product?>(null, saved?.code, market?.products) {
        value = saved?.code?.takeIf { it.isNotBlank() }?.let { c -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { market?.products?.byCode(c) } }
    }
    val product = (pickedProduct?.takeIf { it.title == name } ?: savedProduct).takeIf { !labelOpen }
    val units = remember(name, amount, labelOpen, showPortion, product) {
        val gram = de.healthbuddy.app.food.Portions.gramUnit(name)
        // selbst festgelegtes Stückgewicht geht vor der Packungsangabe
        amount?.units ?: if (product != null && de.healthbuddy.app.food.Portions.customPiece(name) == null) product.units() else if (showPortion) de.healthbuddy.app.food.Portions.unitsFor(name)
            .ifEmpty { listOf(gram, de.healthbuddy.app.food.AmountEdit.PIECE) }
            .let { l -> if (l.any { it.grams <= 1.0 }) l else l + gram } else emptyList()
    }
    // Eigenes Lebensmittel: die zuletzt gegessene Menge vorschlagen („Gouda, 40 g“)
    val usual = remember(saved, templates, labelOpen) {
        if (saved == null || labelOpen) null else templates.filter { it.key == saved.key }.firstNotNullOfOrNull { t ->
            // „40 g“ genau übernehmen, nicht auf 1,5 Scheiben runden
            val s = de.healthbuddy.app.food.AmountEdit.split(t.name)
            s.number?.takeIf { it > 0 && s.unitWord?.lowercase() in setOf("g", "ml") } ?: amountOf(t.name, t.kcal, t.proteinG, t.carbsG, t.fatG, t.sugarG).takeIf { it.realGrams }?.let { it.count * it.units[it.unitIndex].grams }
        }
    }
    // Selbst gewählte Menge in Gramm: bleibt erhalten, wenn sich beim Tippen des Namens die Einheiten ändern
    var chosenGrams by remember { mutableStateOf<Double?>(null) }
    var unitIndex by remember(units) {
        mutableIntStateOf(amount?.unitIndex ?: if (labelOpen || (usual != null && !countable(usual, units))) units.indexOfFirst { it.grams <= 1.0 }.coerceAtLeast(0) else 0)
    }
    // selbst geändertes Stückgewicht („1 Zimtschnecke wiegt 95 g“)
    val overrides = remember(units) { androidx.compose.runtime.mutableStateMapOf<Int, Double>() }
    val effUnits = units.mapIndexed { i, u -> overrides[i]?.let { u.copy(grams = it) } ?: u }
    val unit = effUnits.getOrNull(unitIndex)
    var count by remember(units) {
        mutableStateOf(
            amount?.count ?: if (labelOpen) chosenGrams ?: initialCount ?: 100.0
            else initialCount ?: usual?.let { it / units[unitIndex].grams } ?: if ((units.firstOrNull()?.grams ?: 2.0) <= 1.0) 100.0 else 1.0,
        )
    }
    var portionUsed by remember { mutableStateOf(false) }
    fun applyPortion(c: Double, u: de.healthbuddy.app.food.PortionUnit) {
        chosenGrams = c * u.grams
        if (amount == null) return  // neues Essen rechnet direkt aus Menge und Werten je 100 g
        val p = per ?: return
        val g = c * u.grams
        kcal = (p.kcal * g / 100).roundToInt().toString()
        protein = (p.protein * g / 100).roundToInt().toString()
        carbs = (p.carbs * g / 100).roundToInt().toString()
        fat = (p.fat * g / 100).roundToInt().toString()
        sugar = (p.sugar * g / 100).roundToInt().toString()
        portionUsed = true
    }
    val eaten = if (per != null && unit != null) count * unit.grams / 100 else null

    val kcalValue = if (byPortion) eaten?.let { per!!.kcal * it }?.takeIf { it <= 10000.0 } else parseKcal(kcal)
    val proteinValue = if (byPortion) eaten?.let { per!!.protein * it } else parseGrams(protein)
    val carbsValue = if (byPortion) eaten?.let { per!!.carbs * it } else parseGrams(carbs)
    val fatValue = if (byPortion) eaten?.let { per!!.fat * it } else parseGrams(fat)
    val sugarValue = if (byPortion) eaten?.let { per!!.sugar * it } else parseGrams(sugar)
    val gramsOk = proteinValue != null && carbsValue != null && fatValue != null && sugarValue != null
    val parsedTime = parseTime(time)
    val ok = name.isNotBlank() && kcalValue != null && gramsOk && parsedTime != null && (unit == null || count > 0)

    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp).heightIn(max = 720.dp)) {
            // Der Knopf zum Eintragen bleibt unten stehen, nur der Rest scrollt
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(46.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Palette.Food, Color(0xFFFFB38A)))),
                    contentAlignment = Alignment.Center,
                ) { Text("🍽️", fontSize = 22.sp) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(if (isNew) "Essen eintragen" else "Essen bearbeiten", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (later != null && !per100Mode) "Zum Beispiel im Restaurant" else if (later != null && typing && name.trim().length >= 2) "Antippen, dann gleich zur Menge" else if (amount != null) "Menge anpassen, ich rechne alles um." else if (labelOpen) "Werte von der Packung abtippen" else "Kurz eintippen, den Rest rechne ich aus.", fontSize = 12.5.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                name, { name = it; typing = true; if (amount != null && isNew) amount = null },
                label = { Text("Was hast du gegessen?") }, singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
            if (isNew && typing) {
                val q = name.trim()
                // Gescanntes und selbst Angelegtes zuerst, dann schon Gegessenes, dann die Tabelle
                val mine = remember(q, ownFoods, templates) {
                    val often = templates.groupBy { it.key }.mapValues { (_, l) -> l.maxOf { it.count } }
                    de.healthbuddy.app.food.OwnFoods.search(ownFoods, q) { often[it.key] ?: 0 }
                }
                val own = remember(q, templates, mine) {
                    if (q.length < 2) emptyList() else templates.distinctBy { it.key }.filter { t -> mine.none { it.key == t.key } }
                        .filter { t -> t.name.lowercase().split(' ', ',', '-').any { it.startsWith(q.lowercase()) } || t.name.lowercase().startsWith(q.lowercase()) }.take(3)
                }
                val found by androidx.compose.runtime.produceState(
                    if (searchPreview) de.healthbuddy.app.ai.Bls.suggest(q, if (market?.products != null) (4 - mine.size - own.size).coerceIn(2, 4) else 5) else emptyList(), q, blsReady, mine.size + own.size,
                ) {
                    kotlinx.coroutines.delay(120)
                    // mit Supermarkt-Produkten darunter reichen weniger allgemeine Treffer
                    val room = if (market?.products != null) 4 else 6
                    value = if (q.length < 2 || !blsReady) emptyList()
                        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { de.healthbuddy.app.ai.Bls.suggest(q, (room - mine.size - own.size).coerceIn(2, 6)) }
                }
                FoodSuggestions(
                    q, own, found, onAskAi, mine,
                    market = if (market == null) null else { {
                        MarketSection(q, market, ownFoods, mine.size + own.size + found.size, preview = searchPreview) pick@{ p ->
                            if (later != null) { later.next(de.healthbuddy.app.food.QuickLine.start(p.title, p.per100, templates, de.healthbuddy.app.food.QuickLine.usual(p)), p); return@pick }
                            pickedProduct = p
                            picked = p.title to p.per100
                            name = p.title
                            per100Mode = true; editLabel = false; chosenGrams = null; typing = false
                        }
                    } },
                    onMine = mine@{ f ->
                        if (later != null) { later.own(f); return@mine }
                        picked = null
                        name = f.name
                        per100Mode = true; editLabel = false; chosenGrams = null; typing = false
                    },
                    onTemplate = eaten@{ t ->
                        if (later != null) { later.next(t, null); return@eaten }
                        amount = amountOf(t.name, t.kcal, t.proteinG, t.carbsG, t.fatG, t.sugarG)
                        name = t.name
                        kcal = "%.0f".format(t.kcal)
                        protein = t.proteinG.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
                        carbs = t.carbsG.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
                        fat = t.fatG.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
                        sugar = t.sugarG.takeIf { it > 0 }?.let { "%.0f".format(it) } ?: ""
                        portionUsed = false; typing = false
                    },
                    onFood = food@{ f ->
                        if (later != null) { later.next(de.healthbuddy.app.food.QuickLine.start(f.name, f.per100, templates), null); return@food }
                        picked = f.name to f.per100
                        name = f.name
                        per100Mode = true; editLabel = false; chosenGrams = null; typing = false
                    },
                )
            }
            val g100 = de.healthbuddy.app.food.Units.short(name)
            if (isNew && amount == null) {
                val known = byPortion && !labelOpen && knownPer != null
                // in den Designs bleibt „Gesamte Menge“ auch bei Bekanntem wählbar („Pizza beim Italiener“)
                if (known && knownPer != null) {
                    // Bekanntes Lebensmittel: nur noch die Menge; die Werte je 100 g lassen sich ändern
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val mine = saved != null && knownPer == saved.per100
                        Text(
                            "${knownPer.kcal.roundToInt()} kcal je 100 $g100 · " + if (mine) "mein Lebensmittel" else if (product != null) de.healthbuddy.app.food.Products.SOURCE else "aus der Tabelle",
                            fontSize = 12.5.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { label = LabelValues.of(knownPer); editLabel = true; typing = false }) { Text("Werte ändern", fontSize = 13.sp) }
                    }
                }
                if (!known || later != null) {
                    ModeSwitch(
                        "Pro 100 $g100", "Gesamte Menge", first = per100Mode,
                        onFirst = { per100Mode = true },
                        onSecond = {
                            // schon Berechnetes mitnehmen
                            if (byPortion && kcalValue != null && (later == null || labelOpen)) {
                                fun t(v: Double?) = v?.takeIf { it > 0 }?.roundToInt()?.toString() ?: ""
                                kcal = kcalValue.roundToInt().toString()
                                protein = t(proteinValue); carbs = t(carbsValue); fat = t(fatValue); sugar = t(sugarValue)
                                more = carbs.isNotEmpty() || fat.isNotEmpty() || sugar.isNotEmpty()
                            }
                            per100Mode = false; typing = false
                        },
                    )
                }
                if (labelOpen) LabelFields(label, { label = it; editLabel = true; typing = false })
            }
            // in den Designs kommt die Menge erst auf der Essensseite
            val asksLater = later != null && byPortion
            if (unit != null && showPortion && !asksLater) {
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
                    kcalPer100 = per?.kcal ?: 0.0,
                    detail = if (!byPortion) null else if (kcalValue == null) "Trag oben die Kalorien ein" else listOfNotNull(
                        "${kcalValue.roundToInt()} kcal",
                        proteinValue?.takeIf { it > 0 }?.let { "${it.roundToInt()} g Eiweiß" },
                        fatValue?.takeIf { it > 0 }?.let { "${it.roundToInt()} g Fett" },
                        sugarValue?.takeIf { it > 0 }?.let { "${it.roundToInt()} g Zucker" },
                    ).joinToString(" · "),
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
            if (!byPortion) Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                OutlinedTextField(kcal, { kcal = it }, label = { Text("kcal") }, isError = kcal.isNotBlank() && kcalValue == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(protein, { protein = it }, label = { Text("🥚 Eiweiß g") }, isError = parseGrams(protein) == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
            }
            if (!asksLater) ProteinPill(kcalValue ?: 0.0, if (kcalValue != null) proteinValue ?: 0.0 else 0.0, Modifier.padding(top = 6.dp).align(Alignment.End))
            if (byPortion) Unit
            else if (more) {
                Row(Modifier.padding(top = 4.dp)) {
                    OutlinedTextField(carbs, { carbs = it }, label = { Text("🍞 Kohlenh. g") }, isError = parseGrams(carbs) == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(fat, { fat = it }, label = { Text("🧈 Fett g") }, isError = parseGrams(fat) == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(sugar, { sugar = it }, label = { Text("🍬 Zucker g") }, isError = parseGrams(sugar) == null, keyboardOptions = numberKeyboard, singleLine = true, modifier = Modifier.padding(top = 4.dp).fillMaxWidth(0.5f))
            } else {
                TextButton(onClick = { more = true }) { Text("+ Kohlenhydrate, Fett und Zucker") }
            }
            var timeOpen by remember { mutableStateOf(!isNew) }
            if (collect != null) Unit
            else if (!timeOpen) Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Mahlzeit und Zeit ändern") { timeOpen = true }.heightIn(min = 44.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val m = mealChoices.firstOrNull { it.first == meal }?.second ?: "🍽️ Essen"
                Text("$m · ${dayText(day, today)} · $time", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                Text("Ändern", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
            } else MealTimePicker(
                meal, { meal = it }, day, { day = it }, time, { time = it },
            )
            if (labelOpen && onSaveOwn != null) Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clickable { keepFood = !keepFood }, verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("Für nächstes Mal merken", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    Text(
                        if (saved != null) "ersetzt deine gespeicherten Werte" else "unter „Meine Lebensmittel“",
                        fontSize = 11.5.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.material3.Switch(keepFood, { keepFood = it })
            }
            }
            val asksLater = later != null && byPortion
            val buttonLabel = if (asksLater) "Weiter zur Menge" else buildString {
                append(if (later?.first == true) "Eintragen" else collect ?: if (isNew) forDay(day, "Eintragen", today) else "Speichern")
                kcalValue?.let { append(" · ${it.roundToInt()} kcal") }
            }
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 54.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(
                        if (ok) androidx.compose.ui.graphics.Brush.linearGradient(listOf(Palette.Food, Color(0xFFFFB38A)))
                        else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFC9CDD6), Color(0xFFC9CDD6))),
                    )
                    .clickable(enabled = ok) {
                        if (later != null && asksLater && per != null) {
                            if (labelOpen && keepFood) onSaveOwn?.invoke(ownFood(name, per, saved?.id))
                            val shop = pickedProduct?.takeIf { it.title == name && !labelOpen }
                            later.next(de.healthbuddy.app.food.QuickLine.start(name, per, templates, product?.usualG), shop)
                            return@clickable
                        }
                        val at = mealInstant(day, parsedTime ?: java.time.LocalTime.now())
                        // Portion im Namen merken ("Käse, 2 Scheiben"), damit man es im Tagebuch sieht
                        val finalName = when {
                            byPortion && unit != null -> de.healthbuddy.app.food.AmountEdit.label(name.trim(), count, unit)
                            !portionUsed || unit == null -> name.trim()
                            else -> de.healthbuddy.app.food.AmountEdit.label(de.healthbuddy.app.food.AmountEdit.split(name).base, count, unit)
                        }
                        if (labelOpen && keepFood && per != null) onSaveOwn?.invoke(ownFood(name, per, saved?.id))
                        // Produkt aus dem Supermarkt merken: beim nächsten Tippen steht es ganz oben
                        else if (byPortion && saved == null) pickedProduct?.takeIf { it.title == name }?.let { onSaveOwn?.invoke(it.toOwn(System.currentTimeMillis())) }
                        onSave(
                            de.healthbuddy.app.FoodEntry(
                                id = if (isNew) "" else initial!!.id,
                                name = finalName,
                                kcal = kcalValue ?: 0.0,
                                time = at,
                                mealType = meal,
                                ownEntry = true,
                                proteinG = proteinValue ?: 0.0,
                                carbsG = carbsValue ?: 0.0,
                                fatG = fatValue ?: 0.0,
                                sugarG = sugarValue ?: 0.0,
                            ),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { Text(buttonLabel, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp) }
            if (later != null && !asksLater && later.first) androidx.compose.material3.OutlinedButton(
                onClick = { later.more(de.healthbuddy.app.food.FoodTemplate(name.trim(), kcalValue ?: 0.0, proteinValue ?: 0.0, carbsValue ?: 0.0, fatValue ?: 0.0, sugarG = sugarValue ?: 0.0)) },
                enabled = ok, shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
            ) { Text("Noch etwas dazu", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Abbrechen") }
        }
    }
}

/** Geht die Menge in der ersten Einheit glatt auf (halbe zählen mit)? Sonst lieber Gramm. */
private fun countable(grams: Double, units: List<de.healthbuddy.app.food.PortionUnit>): Boolean {
    val u = units.firstOrNull()?.grams ?: return false
    val n = grams / u * 2
    return n >= 1 && kotlin.math.abs(n - n.roundToInt()) < 0.01
}

/** Vorschläge beim Tippen: eigenes Essen, Lebensmittel aus dem BLS, oder die KI fragen. */
@Composable
private fun FoodSuggestions(
    query: String,
    own: List<de.healthbuddy.app.food.FoodTemplate>,
    found: List<de.healthbuddy.app.ai.Bls.Food>,
    onAskAi: ((String) -> Unit)?,
    mine: List<de.healthbuddy.app.food.OwnFood>,
    onMine: (de.healthbuddy.app.food.OwnFood) -> Unit,
    onTemplate: (de.healthbuddy.app.food.FoodTemplate) -> Unit,
    onFood: (de.healthbuddy.app.ai.Bls.Food) -> Unit,
    /** Abschnitt mit Supermarkt-Produkten, immer unter den allgemeinen Treffern. */
    market: (@Composable () -> Unit)? = null,
) {
    if (query.length < 2 || (market == null && mine.isEmpty() && own.isEmpty() && found.isEmpty() && onAskAi == null)) return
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
                    FitText(title, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1)
                    FitText(sub, fontSize = 11.5.sp, color = Color(0xFF8A5A3C), maxLines = 1)
                }
                // Eiweiß der üblichen Portion mit Ampel, damit man schon beim Aussuchen sieht, was viel bringt
                if (protein > 0) Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                    ProteinPill(kcal, protein, dark = false)
                    FitText("🥚 ${protein.roundToInt()} g$per", fontSize = 11.sp, color = Color(0xFF8A5A3C), maxLines = 1)
                }
            }
        }
        mine.forEach { f ->
            val g = de.healthbuddy.app.food.Protein.usualGrams(f.name)
            val u = de.healthbuddy.app.food.Units.short(f.name)
            row("🥫", f.name, "Meins · ${f.kcal.roundToInt()} kcal je 100 $u", f.kcal * g / 100, f.proteinG * g / 100, " je ${g.roundToInt()} $u") { onMine(f) }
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
        market?.invoke()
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
    /** Ersetzt die kcal-Angabe unter der Menge. */
    detail: String? = null,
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
                if (isGram) GramField(count, g1, onCount) else Text(
                    "${de.healthbuddy.app.food.Portions.formatCount(count)} ${unit.label(count)}",
                    fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3B2418),
                )
                val g = count * unit.grams
                if (detail == null) Text(
                    (if (isGram || !showGrams) "" else "${g.roundToInt()} $g1 · ") + "${(kcalPer100 * g / 100).roundToInt()} kcal",
                    fontSize = 12.5.sp, color = Color(0xFF8A5A3C), modifier = Modifier.padding(top = 3.dp),
                )
            }
            StepButton("+", enabled = count + step <= (if (isGram) 3000.0 else 50.0)) { onCount(count + step) }
        }
        // Mehrere Werte brauchen die ganze Breite, sonst brechen sie zwischen den Knöpfen um
        if (detail != null) Text(
            (if (isGram) "" else "${(count * unit.grams).roundToInt()} $g1 · ") + detail,
            fontSize = 12.5.sp, color = Color(0xFF8A5A3C), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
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

/** Gramm oder ml direkt eintippen, zum Beispiel vom Etikett oder von der Waage. */
@Composable
private fun GramField(count: Double, unit: String, onCount: (Double) -> Unit) {
    var text by remember { mutableStateOf(count.roundToInt().toString()) }
    // Von außen geändert (− / +): neue Zahl zeigen; ein leeres Feld bleibt leer
    val shown = if ((text.toIntOrNull() ?: 0) == count.roundToInt()) text else count.roundToInt().toString()
    // Breite wirklich messen: große Schrift wächst nicht gleichmäßig, geschätzt verschwand die Zahl
    val style = androidx.compose.ui.text.TextStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3B2418), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val width = with(androidx.compose.ui.platform.LocalDensity.current) { measurer.measure("0".repeat(shown.length.coerceAtLeast(1)), style).size.width.toDp() + 4.dp }
    androidx.compose.foundation.text.BasicTextField(
        shown,
        { v ->
            val digits = v.filter { it.isDigit() }.take(4)
            if ((digits.toIntOrNull() ?: 0) <= 5000) {
                text = digits
                onCount((digits.toIntOrNull() ?: 0).toDouble())
            }
        },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = style,
        decorationBox = { inner ->
            Row(
                Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.layout.Box(Modifier.width(width)) { inner() }
                Text(" $unit", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3B2418))
            }
        },
    )
}

/** Umschalter aus zwei gleich breiten Hälften. */
@Composable
private fun ModeSwitch(a: String, b: String, first: Boolean, onFirst: () -> Unit, onSecond: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(Color(0xFFFFE6D9)),
    ) {
        listOf(Triple(a, first, onFirst), Triple(b, !first, onSecond)).forEach { (t, on, click) ->
            androidx.compose.foundation.layout.Box(
                Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(if (on) Palette.Food else Color.Transparent)
                    .clickable(enabled = !on, onClick = click).heightIn(min = 44.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = if (on) Color.White else Color(0xFF6B3A1E)) }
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
fun ErrorDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fehler") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}
