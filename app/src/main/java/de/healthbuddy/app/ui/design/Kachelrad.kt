package de.healthbuddy.app.ui.design

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.coach.Coach
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ink = Color(0xFF1A1530)
/** Kleine Schrift auf weißen Kacheln. */
private val Dim = Color(0xFF5D5775)

@Composable
internal fun Kachelrad(page: String, d: Dash, acts: Acts) = DesignText(Outfit, Ink) {
    CompositionLocalProvider(LocalRad provides RAD_STYLE) {
        when {
            page == "food" || page == "other" -> KrFood(d, acts, page == "other")
            page == "measure" || page.startsWith("measure:") -> MeasurePage(d, acts, BodyPart.entries.firstOrNull { it.name == page.substringAfter(':', "") })
            page == "forecast" -> ForecastPage(d, acts)
            page in PLAN_PAGES -> PlanPage(page, d, acts)
            page.startsWith("day") -> AreaDays(d, acts, areaIn(page), dateIn(page) ?: d.today) { KrDay(it, d, acts) }
            else -> KrHome(page, d, acts)
        }
    }
}
private val PLAN_PAGES = setOf("plan", "plansport", "shop", "bed")

private fun Area.value(d: Dash): String = when (this) {
    Area.FOOD -> if (d.simple) "" else n0(d.eaten)
    Area.SPORT -> d.minutesOn(d.today).let { if (it > 0) "$it min" else "" }
    Area.SLEEP -> d.sleepMin?.let { hm(it.toInt()) } ?: ""
    Area.BODY -> d.kg?.let { n1(it) } ?: ""
    Area.MOOD -> d.moodToday
    Area.CYCLE -> d.cycle?.dayText?.takeIf { d.cycle.day != null } ?: ""
    else -> ""
}

// ---------- Bereiche ----------

@Composable
private fun KrHome(page: String, d: Dash, acts: Acts) {
    val start = when (page.removePrefix("edit:")) { "eat", "week" -> Area.FOOD; "sport" -> Area.SPORT; "sleep" -> Area.SLEEP; "weight", "body" -> Area.BODY; "mood" -> Area.MOOD; "cycle" -> Area.CYCLE.takeIf { d.cycle != null } ?: Area.MOOD; "coach" -> Area.COACH; "stats" -> Area.STATS; else -> Area.ALL }
    var pick by rememberSaveable { mutableStateOf(start) }
    val turns = Area.wheel(d)
    val at = if (pick == Area.STATS || pick in turns) pick else Area.ALL // Der Zyklus kann inzwischen ausgeblendet sein
    var edit by rememberSaveable { mutableStateOf(page.startsWith("edit")) }
    val boards = remember(d.boards) { Boards.fromText(d.boards) }
    val board = boards.of(at); val shown = Board(board.tiles.filter { it.kind.fits(d) })
    val save = { b: Board<Brick>? -> acts.boards(boards.with(at, b).toText()) }
    var chosen by rememberSaveable { mutableStateOf<Brick?>(null) }
    var before by rememberSaveable { mutableStateOf(if (edit) board.toText() else "") }
    val begin = { k: Brick? -> if (!edit || before.isEmpty()) before = board.toText(); edit = true; chosen = k }
    val done = { edit = false; chosen = null; before = "" }
    val old = before.ifEmpty { board.toText() }
    BackHandler(enabled = at != start || edit) { if (chosen != null) chosen = null else if (edit) done() else pick = if (at == Area.STATS) Area.BODY else start }
    val tape = at == Area.BODY || at == Area.STATS
    val sel = turns.indexOf(if (at == Area.STATS) Area.BODY else at).coerceAtLeast(0)
    val port = rememberPort(); val scope = rememberCoroutineScope()
    // Von jeder Kachel aus gefragt: zur Antwort im Bereich Coach springen
    val asked = d.coach.lastOrNull { it.fromUser }?.time ?: 0L
    var seen by remember { mutableLongStateOf(asked) }
    LaunchedEffect(asked) { if (asked > seen) { pick = Area.COACH; port.scroll.animateScrollTo(0) }; seen = asked }
    val rest = Brick.entries.filter { k -> k.fits(d) && board.tiles.none { it.kind == k } }.sortedBy { k -> if (at.start.tiles.any { it.kind == k }) 0 else 1 }
    val picked = shown.tiles.firstOrNull { it.kind == chosen }
    RadFrame(at.tint, at, port = port, head = {
        if (edit) Column(Modifier.weight(1f).padding(start = 6.dp)) { T("Umbauen", 21, weight = FontWeight.Bold, lines = 1, line = 24); T(if (picked != null) "Größe am Rad drehen" else "Halten und ziehen", 14.5, weight = FontWeight.Medium, lines = 1, line = 18) } else HeadTitle(at.label)
        if (edit) {
            if (board.toText() != old) HeadPill(Icons.Rounded.RestartAlt, "Zurück") { chosen = null; save(Board.parse(old, at.start, Brick.entries, 3)) }
            else if (board != at.start) HeadPill(Icons.Rounded.RestartAlt, "Anfang") { chosen = null; save(null) }
            HeadPill(null, "Fertig", dark = true, onClick = done)
        } else {
            if (at != Area.STATS) HeadButton(Icons.Rounded.CalendarMonth, "Vortage") { acts.open(daysOf(at, d.today)) }
            HeadButton(Icons.Rounded.DashboardCustomize, "Umbauen") { begin(null) }
            if (at == Area.STATS) HeadButton(Icons.Rounded.Close, "Schließen") { if (start == Area.STATS) acts.back() else pick = Area.BODY } else HeadButton(Icons.Rounded.Menu, "Menü", acts.menu)
        }
    }, wheel = if (edit && picked == null && rest.isEmpty()) null else { bg ->
        if (edit && picked != null) SizeWheel(picked, picked.kind.maxH, picked.kind.label, bg, { w, h -> save(board.size(picked.kind, w, h)) }, { save(board.remove(picked.kind)); chosen = null }, { chosen = null }, done)
        else if (edit) PickWheel(rest, bg) { k -> save(board.put(at.start.tiles.firstOrNull { it.kind == k } ?: Tile(k))); scope.launch { delay(120); port.scroll.animateScrollTo(port.scroll.maxValue) } }
        else Wheel(
            turns.map { Spoke(it.label, it.icon, it.color, value = it.value(d)) }, sel, { pick = turns[it] },
            if (tape) Icons.Rounded.Straighten else if (at == Area.SPORT) Icons.Rounded.PlayArrow else Icons.Rounded.Add, when { tape -> "Messen"; at == Area.SPORT -> "Training starten"; at == Area.MOOD -> "Stimmung eintragen"; at == Area.CYCLE -> "Zyklus eintragen"; else -> "Essen eintragen" },
            { when { tape -> acts.open("measure"); at == Area.SPORT -> acts.open("start"); at == Area.MOOD -> acts.open("moodadd"); at == Area.CYCLE -> acts.open("cycleadd"); else -> acts.eat(HealthConnectManager.guessMealType(d.now.hour)) } },
            onLong = { acts.open(daysOf(turns[it], d.today)) }, look = RAD_WHEEL, ground = bg,
        )
    }) {
        NoticeStrip(d, Color.White, Ink, 22)
        if (at == Area.COACH) Answer(d, acts)
        if (at == Area.MOOD && !edit) LowHint(d, acts)
        if (shown.tiles.isEmpty()) Box(Modifier.fillMaxWidth().height(cell().dp)) { Kachel(Color.White, Icons.Rounded.DashboardCustomize, "Noch keine Kacheln", sub = if (edit) "Mit dem Plus holst du dir welche vom Rad." else "Tippe hier und hol dir welche vom Rad.", subLines = 2, onClick = { begin(null) }) }
        TileBoard(shown, edit, chosen, port, cell(), Ink, RAD_STYLE.radius, RAD_WHEEL.height - 20, onHold = { begin(it) }, onChoose = { chosen = it }, onMove = { save(board.like(it)) }, name = { it.label }) { BrickBody(it, at, d, acts) { a -> pick = a } }
        if (edit) T(if (picked != null) "Dreh am Rad für die Größe. Je größer die Kachel, desto mehr zeigt sie." else if (rest.isEmpty()) "Tippe eine Kachel an für die Größe, halte sie zum Verschieben." else "Tippe eine Kachel an für die Größe, halte sie zum Verschieben. Mit Plus holst du die Kachel vom Rad dazu.", 15, weight = FontWeight.Medium, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp))
    }
}

/** Neue Kacheln vom Rad holen. */
@Composable
private fun PickWheel(rest: List<Brick>, ground: Color, onAdd: (Brick) -> Unit) {
    var sel by rememberSaveable { mutableIntStateOf(0) }
    val i = sel.coerceIn(rest.indices)
    Wheel(rest.map { Spoke(it.short, it.icon, if (it.color == Color.White) WHITE_TURN[it.ordinal % WHITE_TURN.size] else it.color) }, i, { sel = it }, Icons.Rounded.Add, "${rest[i].label} dazuholen", { onAdd(rest[i]) }, loop = rest.size > 4, look = RAD_WHEEL, ground = ground)
}

/** Kacheln, die für diese Person keinen Sinn ergeben, bleiben weg. */
internal fun Brick.fits(d: Dash): Boolean = when (this) {
    Brick.FASTING -> !d.teen
    // Formeln und Grenzwerte gelten nur für Erwachsene
    Brick.FAT, Brick.RATIO -> !d.teen
    Brick.BUTTER, Brick.LOST -> !d.teen && d.direction == GoalDirection.LOSE
    else -> mindFits(d)
}

/** Kacheln im zweispaltigen Raster. */
@Composable
internal fun BrickGrid(board: Board<Brick>, tile: @Composable (Tile<Brick>) -> Unit) {
    val unit = cell()
    BoxWithConstraints(Modifier.fillMaxWidth().height((board.rows * (unit + SPACE)).dp)) {
        val col = (maxWidth - SPACE.dp) / 2
        board.spots().forEach { s -> key(s.tile.kind) {
            Box(Modifier.offset((col + SPACE.dp) * s.col, ((unit + SPACE) * s.row).dp).size(if (s.tile.w == 2) maxWidth else col, (unit * s.tile.h + SPACE * (s.tile.h - 1)).dp)) { tile(s.tile) }
        } }
    }
}

/** Letzte Frage und Antwort, solange man im Bereich Coach ist. */
@Composable
private fun Answer(d: Dash, acts: Acts) {
    val a = d.lastAnswer()
    if (d.coachBusy) Column(Modifier.fillMaxWidth().tile(Color.White, 26).padding(horizontal = 16.dp, vertical = 14.dp)) {
        d.coach.lastOrNull { it.fromUser }?.let { T(it.text, 15.5, Dim, FontWeight.Medium) }; T("Ich überlege …", 25, weight = FontWeight.Bold)
    } else if (a != null) Column(Modifier.fillMaxWidth().tile(Color.White, 26, "Ganze Antwort mit Quellen") { acts.classic("coach") }.padding(horizontal = 16.dp, vertical = 14.dp)) {
        val v = remember(a.second) { CoachView(a.second) }
        a.first?.let { T(it, 15.5, Dim, FontWeight.Medium, lines = 2) }
        if (v.head.isNotEmpty()) T(v.head, 23, weight = FontWeight.Bold, line = 27, modifier = Modifier.padding(top = 3.dp))
        if (v.body.isNotEmpty()) T(v.body, 16.5, weight = FontWeight.Medium, line = 22.5, lines = 6, modifier = Modifier.padding(top = 4.dp))
        T("Alles mit Quellen ›", 15.5, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Weiße Kacheln bekommen auf dem Rad eine Farbe, sonst wäre die Hälfte des Rads weiß. */
private val WHITE_TURN = listOf(Sky, Sun, Rose, Mint, Lavender, Apricot, Aqua)
private val Brick.short: String get() = when (this) {
    Brick.IDEAS -> "Ideen"; Brick.PLANNED -> "Geplant"; Brick.TRAININGS -> "Trainings"; Brick.RATIO -> "Verhältnis"; Brick.LOST -> "Fett weg"; Brick.BUTTER -> "Butter"; Brick.CURVE -> "Kurve"; Brick.ASK -> "Fragen"; Brick.STEP -> "Schritt"
    Brick.KNOW -> "Antworten"; Brick.DAYS -> "Tage"; Brick.SPORTWEEK -> "7 Tage"; Brick.NIGHTS -> "Nächte"; Brick.FIGURE -> "Figur"; Brick.SIZES -> "Maße"; Brick.PRODUCTS -> "Produkte"; Brick.MOODWEEK -> "Woche"; Brick.GOODFOR -> "Tut gut"; Brick.HELP -> "Übungen"; Brick.CHECK -> "Check"; Brick.PRIVACY -> "Daten"; Brick.CYCWEIGHT -> "Wasser"; Brick.CYCLEN -> "Länge"; Brick.BEFORE -> "Davor"; else -> label
}

// ---------- Vortage ----------

/** Ein ganzer Tag auf einen Blick. */
@Composable
private fun KrDay(day: LocalDate, d: Dash, acts: Acts) {
    val sleep = d.sleepOn(day); val kg = d.kgOn(day); val s = d.stepsOn(day)
    Workouts(d, acts, day)
    SkinAdd(RAD_SKIN, "Sport", d, day) { acts.sportOn(day) }
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(Lavender, Icons.Rounded.Bedtime, "Schlaf", sleep?.let { "${hm(it)} h" } ?: "–", d.night(day)?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "nichts gemessen", onClick = { acts.open("nights:$day") }) }
        Box(Modifier.weight(1f)) { Kachel(if (kg != null) Rose else Color.White, Icons.Rounded.MonitorWeight, "Gewicht", kg?.let { "${n1(it)} kg" } ?: "–", if (kg == null) "nicht gewogen" else "an diesem Tag", onClick = { acts.open(if (kg != null) daysOf(Area.BODY, day) else "body") }) }
    }
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.AutoMirrored.Rounded.DirectionsWalk, "Schritte", if (s > 0) n0(s.toDouble()) else "–", "von ${n0(d.stepGoal.toDouble())}", onClick = { tellSteps(d, acts, day) }) }
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.CalendarMonth, "Verlauf", "Alle Tage", "auch ältere", big = 25, onClick = { acts.tab(1, null) }) }
    }
    FoodDay(d, acts, day)
}

// ---------- Essen eintragen, „Doch anders“ ----------

private val WAYS = listOf(
    Spoke("Tippen", Icons.Rounded.Keyboard, Sky), Spoke("Foto", Icons.Rounded.PhotoCamera, Sun), Spoke("Sagen", Icons.Rounded.Mic, Apricot),
    Spoke("Scan", Icons.Rounded.QrCodeScanner, Rose), Spoke("Rezept", Icons.AutoMirrored.Rounded.MenuBook, Mint),
)
private val FOOD_DIAL = DialLook(Apricot, Ink, Ink, 296, 282, 256, 72, 182)

@Composable
private fun KrFood(d: Dash, acts: Acts, instead: Boolean) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var sel by rememberSaveable { mutableIntStateOf(0) }
    val items = d.basket.items
    OnFoodStep(d) { more -> sel = items.lastIndex; adding = more }
    d.hand?.let { HandPage(it, d, acts); return }
    val planned = if (instead) d.plan.dinner(d.today)?.takeIf { !it.done } else null
    BackHandler(enabled = adding && items.isNotEmpty()) { adding = false }
    if (adding || items.isEmpty()) { KrPick(d, acts, planned, { adding = false; sel = items.size }) { if (items.isEmpty()) acts.back() else adding = false }; return }
    val i = sel.coerceIn(0, items.size - 1); val a = remember(items[i]) { Amounts(items[i].food) }; val m = rememberMeasures(d, i, a)
    val save = { if (planned != null) acts.plan(d.plan.remove(planned.id)); acts.saveBasket() }
    RadFrame(Area.FOOD.tint, "menge", below = FOOD_DIAL.height, head = {
        MealTitle(d, HealthConnectManager.mealName(d.basket.meal), 29, Ink, Ink.copy(alpha = .75f), Modifier.weight(1f).tile(Color.Transparent, 10, "Mahlzeit und Uhrzeit ändern", acts.basketDetails))
        HeadPill(Icons.Rounded.Check, "Eintragen", dark = true, onClick = save); HeadButton(Icons.Rounded.Close, "Schließen", acts.back)
    }, wheel = { Dial(a.count, a.step, i, { n -> acts.basket(d.basket.replace(i, a.with(n))) }, save, FOOD_DIAL) }) {
        if (d.forDay != d.today) EntryDayRow(RAD_SKIN, d, acts)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEachIndexed { n, it ->
                val x = remember(it) { Amounts(it.food) }
                Column(Modifier.size(108.dp, 112.dp).tile(if (n == i) Apricot else Color.White, 26, x.base) { sel = n }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Dish(it.food.name, 60); T(x.text, 15, weight = FontWeight.Bold, lines = 1) }
            }
            Column(Modifier.size(84.dp, 112.dp).border(2.5.dp, Ink, RoundedCornerShape(26.dp)).tile(Color.Transparent, 26, "Noch etwas dazu") { adding = true }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(Icons.Rounded.Add, 30); T("mehr", 15.5) }
        }
        Column(Modifier.fillMaxWidth().tile(Color.White, 26).padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { T(a.base, 20, weight = FontWeight.Bold, lines = 2, modifier = Modifier.weight(1f)); editValues(d, acts, i, a, m)?.let { IconBox(Icons.Rounded.Edit, "Werte ändern", 40, 20, Ink.copy(alpha = .07f), Ink, 20, onClick = it); Box(Modifier.size(8.dp)) }; IconBox(Icons.Rounded.Close, "${a.base} entfernen", 40, 20, Ink.copy(alpha = .07f), Ink, 21) { acts.basket(d.basket.removeAt(i)) } }
            Row(verticalAlignment = Alignment.Bottom) { val u = a.text.substringAfter(' '); Big(a.text.substringBefore(' '), 74, weight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false), tight = -0.05); T(u, if (u.length > 3) 24 else 32, weight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)) }
            listOf(m.hint, if (d.simple) "" else "${n0(items[i].food.kcal)} kcal, ${n0(items[i].food.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }?.let { T(it.joinToString(", "), 17, weight = FontWeight.Medium, align = TextAlign.Center) }
        }
        MeasureRow(RAD_SKIN, m) { acts.basket(d.basket.replace(i, it)) }
        if (!d.simple) T("Zusammen ${n0(d.basket.kcal)}, ${d.afterText}", 16.5, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().tile(Color.White, 22).padding(vertical = 12.dp, horizontal = 10.dp))
    }
}

@Composable
private fun KrPick(d: Dash, acts: Acts, planned: PlanItem?, onDone: () -> Unit, onClose: () -> Unit) {
    var way by rememberSaveable { mutableIntStateOf(2) }
    var q by rememberSaveable { mutableStateOf(d.typed ?: "") }
    val focus = remember { FocusRequester() }; val keys = LocalFocusManager.current
    var swap by rememberSaveable { mutableLongStateOf(0L) }
    val run = { n: Int -> when (n) { 0 -> { focus.requestFocus(); Unit }; 1 -> acts.camera(); 2 -> acts.speak(); 3 -> acts.scan(); else -> acts.recipes() } }
    val pick = { t: FoodTemplate -> acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); q = ""; keys.clearFocus(); onDone() }
    val send = { if (q.isNotBlank()) { acts.search(q); q = ""; keys.clearFocus(); onDone() } }
    RadFrame(Area.FOOD.tint, "wahl", head = { MealTitle(d, if (planned != null) "Doch anders" else HealthConnectManager.mealName(d.meal), 29, Ink, Ink.copy(alpha = .75f), Modifier.weight(1f)); HeadButton(Icons.Rounded.Close, "Schließen", onClose) }, wheel = if (q.isNotBlank()) null else ({ bg ->
        Wheel(WAYS, way, { way = it }, WAYS[way].icon, WAYS[way].label, { run(way) }, onTap = { way = it; run(it) }, look = RAD_WHEEL, ground = bg)
    })) {
        val food = planned?.food
        if (planned == null && q.isBlank()) EntryDayRow(RAD_SKIN, d, acts)
        FindField(RAD_SKIN, q, { q = it }, focus, send)
        if (q.isNotBlank()) { FindHits(RAD_SKIN, q, d, acts, { q = "" }, send, pick); return@RadFrame }
        if (planned != null && food != null) {
            T("Geplant war ${food.name}${if (d.simple) "" else " mit ${n0(food.kcal)} kcal"}. Was gab es stattdessen?", 17, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
            val others = d.plan.items.filter { it.kind == PlanKind.MEAL && it.date > d.today && !it.done && it.food != null }.take(2)
            if (others.isNotEmpty()) {
                T("Mit einem anderen Tag tauschen", 16.5, weight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
                Pair2 { others.forEach { o -> val f = o.food!!; Box(Modifier.weight(1f).then(if (swap == o.id) Modifier.border(3.dp, Ink, RoundedCornerShape(26.dp)) else Modifier)) {
                    Kachel(Color.White, null, dayName(o.date, d.today), onClick = { swap = if (swap == o.id) 0 else o.id }, end = { Dish(f.name, 46, Modifier.align(Alignment.TopEnd).padding(6.dp)) }) { T(f.name, 15.5, weight = FontWeight.Bold, lines = 2, line = 18, modifier = Modifier.padding(top = 10.dp)) }
                } }; if (others.size == 1) Box(Modifier.weight(1f)) }
                others.firstOrNull { it.id == swap }?.let { o -> WideButton("Tauschen und eintragen", 54, 26, Ink, Color.White, icon = Icons.Rounded.SwapHoriz, size = 18, weight = FontWeight.Bold) { val p = d.plan.move(planned.id, o.date); acts.plan(p); p.items.firstOrNull { it.id == o.id }?.let(acts.eatPlanned); acts.back() } }
            }
        }
        val list = d.often.take(12)
        if (list.isEmpty()) Pair2 { Kachel(Color.White, Icons.Rounded.Restaurant, "Deine Gerichte", "Noch keine", "Was du einträgst, steht beim nächsten Mal hier.", subLines = 2, big = 25) }
        DishRows(list.take(4), d, pick)
        Pair2 {
            val y = d.before.filter { it.mealType == d.meal || (d.meal == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) }
            Box(Modifier.weight(1f)) { if (y.isEmpty()) Kachel(Color.White, Icons.Rounded.Inventory2, "Lebensmittel", "Meine", "gemerkte Produkte", big = 25, onClick = acts.ownFoods) else Kachel(Color.White, Icons.Rounded.Replay, d.likeBefore, if (d.simple) "${y.size} Einträge" else "${n0(y.sumOf { it.kcal })} kcal", y.first().name, big = 27, onClick = acts.likeYesterday) }
            Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Edit, "Von Hand", "Neues Essen", "Werte selbst tippen", big = 25, onClick = acts.manualFood) }
        }
        DishRows(list.drop(4), d, pick)
        if (list.isNotEmpty()) WideButton("Alle Gerichte", 50, 25, Color.White, Ink, size = 16, weight = FontWeight.Bold, onClick = acts.allDishes)
        MoreWays(RAD_SKIN, d, acts)
    }
}

@Composable
private fun DishRows(list: List<FoodTemplate>, d: Dash, pick: (FoodTemplate) -> Unit) = list.chunked(2).forEach { two ->
    Row(Modifier.fillMaxWidth().height((cell() * 1.55f).dp), horizontalArrangement = Arrangement.spacedBy(SPACE.dp)) {
        two.forEach { t -> val on = t.key in d.basket.keys
            Box(Modifier.weight(1f).fillMaxHeight().tile(if (on) Sun else Color.White, 26, "${t.name} dazulegen") { pick(t) }) {
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Dish(t.name, 66); T(t.name.replace(Regex(" (g|ml)$"), "\u00A0$1"), 16.5, weight = FontWeight.Bold, lines = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) 3 else 2, line = 19, align = TextAlign.Center, modifier = Modifier.padding(top = 5.dp)); if (!d.simple) T(d.kcal(t.kcal), 14.5, Dim, FontWeight.Medium, lines = 1)
                }
                Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(32.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(if (on) Icons.Rounded.Check else Icons.Rounded.Add, 21, Color.White) }
            }
        }
        if (two.size == 1) Box(Modifier.weight(1f))
    }
}
