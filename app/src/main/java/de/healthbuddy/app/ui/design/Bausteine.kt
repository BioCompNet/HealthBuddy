package de.healthbuddy.app.ui.design

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Bg = Color(0xFFECE8F6)
private val Ink = Color(0xFF15131F)
private val Orange = Color(0xFFFF7A4D)
private val Yellow = Color(0xFFFFD23F)
private val Water = Color(0xFF4BA6FF)
private val Blue = Color(0xFF9CCBFF)
private val Lilac = Color(0xFFB9A4FF)
private val Green = Color(0xFF7BE0A8)
private val Pink = Color(0xFFFFB3D1)

private val TileKind.color: Color get() = when (this) {
    TileKind.KCAL, TileKind.WEEK -> Orange; TileKind.PROTEIN, TileKind.GOAL -> Yellow; TileKind.WATER -> Color(0xFFCBE6FF); TileKind.SLEEP -> Lilac
    TileKind.STEPS, TileKind.SPORT, TileKind.COACH, TileKind.TRAININGS -> Green; TileKind.MEALS -> Color(0xFFFFD9C9); TileKind.WEIGHT, TileKind.PHOTOS, TileKind.RECOVERY -> Pink; TileKind.FASTING -> Color(0xFFFFD9C9)
    TileKind.COSTS -> Color(0xFFD9D3EA); TileKind.FRIDGE -> Color(0xFFCBEBDD); TileKind.MOOD -> Teal; TileKind.CYCLE -> Coral
}
private val TileKind.icon: ImageVector get() = when (this) {
    TileKind.KCAL -> Icons.Rounded.Restaurant; TileKind.PROTEIN -> Icons.Rounded.EggAlt; TileKind.WATER -> Icons.Rounded.WaterDrop; TileKind.SLEEP -> Icons.Rounded.Bedtime
    TileKind.STEPS -> Icons.AutoMirrored.Rounded.DirectionsWalk; TileKind.WEIGHT -> Icons.Rounded.MonitorWeight; TileKind.SPORT -> Icons.AutoMirrored.Rounded.DirectionsRun; TileKind.RECOVERY -> Icons.Rounded.Favorite
    TileKind.FASTING -> Icons.Rounded.Timer; TileKind.GOAL -> Icons.Rounded.Flag; TileKind.COACH -> Icons.AutoMirrored.Rounded.Chat; TileKind.COSTS -> Icons.Rounded.Payments
    TileKind.PHOTOS -> Icons.Rounded.PhotoLibrary; TileKind.FRIDGE -> Icons.Rounded.Kitchen; TileKind.WEEK -> Icons.Rounded.CalendarViewWeek
    TileKind.MEALS -> Icons.Rounded.Restaurant; TileKind.TRAININGS -> Icons.Rounded.FitnessCenter; TileKind.MOOD -> Icons.Rounded.Mood; TileKind.CYCLE -> Icons.Rounded.WaterDrop
}

@Composable
internal fun Bausteine(page: String, d: Dash, acts: Acts) = DesignText(Outfit, Ink) {
    when (page) {
        "food" -> BsFood(d, acts)
        "edit" -> BsHome(d, acts, true)
        "weight" -> BsWeight(d, acts)
        "sleep" -> BsSleep(d, acts)
        "sport" -> BsSport(d, acts)
        "coach" -> BsCoach(d, acts)
        "week" -> BsWeek(d, acts)
        else -> BsHome(d, acts)
    }
}

@Composable
private fun C(color: Color, modifier: Modifier = Modifier, label: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().tile(color, 30, label, onClick).padding(horizontal = 17.dp, vertical = 15.dp), content = content)

@Composable
private fun G(icon: ImageVector, text: String, fg: Color = Ink) = Row(verticalAlignment = Alignment.CenterVertically) { Ic(icon, 21, fg); T(text, 16.5, fg, lines = 1, modifier = Modifier.padding(start = 6.dp)) }

@Composable
private fun V(value: String, sub: String = "", size: Int = 34) { Big(value, size, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp)); if (sub.isNotEmpty()) T(sub, 15.5, weight = FontWeight.Medium, lines = 1) }

@Composable
private fun RowScope.Stat(color: Color, icon: ImageVector, title: String, value: String, sub: String, onClick: (() -> Unit)? = null) = C(color, Modifier.weight(1f).fillMaxHeight(), title, onClick) { G(icon, title); V(value, sub, 31) }

@Composable
private fun Hd(title: String, onClose: () -> Unit) = Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    T(title, 29, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Close, "Schließen", 46, 23, Color.White, Ink, 27, onClick = onClose)
}

@Composable
private fun Main(text: String, icon: ImageVector? = null, onClick: () -> Unit) = WideButton(text, 70, 32, Ink, Color.White, icon = icon, size = 21, weight = FontWeight.Bold, onClick = onClick)

/** Große Zahl links, zwei Zeilen rechts. */
@Composable
private fun Hero(value: String, unit: String, right: String) = Row(verticalAlignment = Alignment.Bottom) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) { Big(value, 78, weight = FontWeight.Bold, tight = -0.05); if (unit.isNotEmpty()) T(unit, 32, weight = FontWeight.Bold, modifier = Modifier.padding(start = 7.dp, bottom = 9.dp)) }
    T(right, 17, align = TextAlign.End, modifier = Modifier.padding(bottom = 11.dp).widthIn(max = 170.dp))
}

// ---------- Brett ----------

private val TILE_SKIN get() = skinOf(de.healthbuddy.app.ui.AppDesign.BAUSTEINE)

/** Farben und Ecken der Bausteine für die Kacheln, die sie sich mit dem Kachelrad teilen. */
private val STYLE = RadStyle(Outfit, Ink, RAD_WHEEL, null, radius = 30, planner = false)

@Composable
private fun BsHome(d: Dash, acts: Acts, start: Boolean = false) {
    val board = remember(d.board) { Board.fromText(d.board) }
    var edit by rememberSaveable { mutableStateOf(start) }
    var chosen by rememberSaveable { mutableStateOf<TileKind?>(null) }
    var before by rememberSaveable { mutableStateOf(if (start) board.toText() else "") }
    val old = before.ifEmpty { board.toText() }
    val begin = { k: TileKind? -> if (!edit || before.isEmpty()) before = board.toText(); edit = true; chosen = k }
    val done = { edit = false; chosen = null; before = ""; if (start) acts.back() }
    BackHandler(enabled = edit) { if (chosen != null) chosen = null else done() }
    val port = rememberPort(); val scope = rememberCoroutineScope()
    // Der Zyklus bleibt auf dem Brett gemerkt, auch wenn der Bereich gerade aus ist
    val shown = if (d.cycle == null) board.remove(TileKind.CYCLE) else board
    val picked = shown.tiles.firstOrNull { it.kind == chosen }
    Page(Bg, pad = 12, gap = 10, port = port, bottom = {
        if (edit) BsTools(d, board, picked, onSize = { w, h -> acts.board(board.size(picked!!.kind, w, h).toText()) }, onRemove = { acts.board(board.remove(picked!!.kind).toText()); chosen = null }, onNew = { chosen = null }, onReset = { chosen = null; acts.board("") }) { k -> acts.board(board.add(k).toText()); chosen = k; scope.launch { delay(120); port.scroll.animateScrollTo(port.scroll.maxValue) } }
        else Row(Modifier.fillMaxWidth().height(82.dp).tile(Ink, 32), verticalAlignment = Alignment.CenterVertically) {
            listOf(Triple(Icons.Rounded.Mic, "Sagen", acts.speak), Triple(Icons.Rounded.PhotoCamera, "Foto", acts.camera), Triple(Icons.Rounded.QrCodeScanner, "Scan", acts.scan), Triple(Icons.AutoMirrored.Rounded.Chat, "Coach", { acts.open("coach") })).forEach { (ic, t, a) ->
                Column(Modifier.weight(1f).fillMaxHeight().tile(Color.Transparent, 30, t, a), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(ic, 29, Color.White); T(t, 14.5, Color.White, lines = 1) }
            }
        }
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (edit) {
                T("Umbauen", 28, weight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 6.dp), lines = 1)
                if (board.toText() != old) Box(Modifier.padding(end = 8.dp).heightIn(min = 46.dp).tile(Color.White, 23, "Zurück") { chosen = null; acts.board(old) }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { T("Zurück", 16.5) }
                Box(Modifier.heightIn(min = 46.dp).tile(Ink, 23, "Fertig", done).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { T("Fertig", 17, Color.White) }
            } else {
                IconBox(Icons.Rounded.Menu, "Menü", 46, 23, Color.White, Ink, onClick = acts.menu)
                T("Dein Brett", 28, weight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp), lines = 1)
                Row(Modifier.heightIn(min = 46.dp).tile(Color.White, 23, "Umbauen") { begin(null) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.DashboardCustomize, 22); T("Umbauen", 16.5, modifier = Modifier.padding(start = 6.dp)) }
            }
        }
        NoticeStrip(d, Color.White, Ink, 22)
        DayStrip(TILE_SKIN, d) { acts.open("day:$it") }
        if (shown.tiles.isEmpty()) C(Color.White) { T(if (edit) "Hol dir unten eine Kachel dazu." else "Dein Brett ist leer. Tippe auf Umbauen und hol dir Kacheln.", 17) }
        CompositionLocalProvider(LocalRad provides STYLE) {
            TileBoard(shown, edit, chosen, port, cell(), Ink, STYLE.radius, onHold = { begin(it) }, onChoose = { chosen = it }, onMove = { acts.board(board.like(it).toText()) }, name = { it.label }) { TileBody(it, d, acts) }
        }
        if (!edit) Extras(TILE_SKIN, d, acts)
    }
}

/** Unten beim Umbauen: Größen der gewählten Kachel oder neue Kacheln. */
@Composable
private fun BsTools(d: Dash, board: Board<TileKind>, picked: Tile<TileKind>?, onSize: (Int, Int) -> Unit, onRemove: () -> Unit, onNew: () -> Unit, onReset: () -> Unit, onAdd: (TileKind) -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (picked != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(picked.kind.label, 19, weight = FontWeight.Bold, lines = 1, modifier = Modifier.weight(1f).padding(start = 4.dp))
            T("Neue Kachel", 15.5, modifier = Modifier.tile(Bg, 18, "Neue Kachel holen", onNew).padding(horizontal = 14.dp, vertical = 9.dp), lines = 1)
        }
        RowOf(7) {
            SIZES.forEach { s -> val on = s.w == picked.w && s.h == picked.h
                Column(Modifier.weight(1f).heightIn(min = 70.dp).tile(if (on) Ink else Bg, 22, "${picked.kind.label}: ${s.label}") { onSize(s.w, s.h) }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(s.icon, 27, if (on) Color.White else Ink); T(s.label, 14.5, if (on) Color.White else Ink, lines = 1) }
            }
            Column(Modifier.weight(1f).heightIn(min = 70.dp).tile(Orange, 22, "${picked.kind.label} wegnehmen", onRemove), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(Icons.Rounded.Delete, 27); T("Weg", 14.5, lines = 1) }
        }
    } else {
        val rest = TileKind.entries.filter { k -> board.tiles.none { it.kind == k } && !(d.teen && k == TileKind.FASTING) && !(d.cycle == null && k == TileKind.CYCLE) }
        T("Tippe eine Kachel an für die Größe, halte sie zum Verschieben.", 15, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 4.dp))
        if (rest.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rest.forEach { k -> Row(Modifier.heightIn(min = 56.dp).tile(k.color, 22, "${k.label} dazuholen") { onAdd(k) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { Ic(k.icon, 24); T(k.label, 16.5, modifier = Modifier.padding(horizontal = 8.dp), lines = 1); Ic(Icons.Rounded.AddCircle, 24) } }
        }
        if (board != Board.DEFAULT) T("Grundstellung", 15.5, modifier = Modifier.tile(Bg, 18, "Grundstellung", onReset).padding(horizontal = 16.dp, vertical = 10.dp))
    }
}

internal fun openTile(k: TileKind, d: Dash, acts: Acts) = when (k) {
    TileKind.KCAL -> acts.todayInfo(); TileKind.WEEK -> acts.open("week"); TileKind.PROTEIN -> acts.classic("protein"); TileKind.WATER -> acts.waterInfo(); TileKind.SLEEP -> acts.open("sleep")
    TileKind.STEPS -> acts.stepsInfo(); TileKind.WEIGHT -> acts.open("weight"); TileKind.SPORT -> acts.open("sport"); TileKind.RECOVERY -> acts.classic("recovery"); TileKind.FASTING -> acts.classic("fasting")
    TileKind.GOAL -> acts.classic("trend"); TileKind.COACH -> acts.open("coach"); TileKind.COSTS -> acts.tab(3, "costs"); TileKind.PHOTOS -> acts.classic("photos"); TileKind.FRIDGE -> acts.fridge()
    TileKind.MEALS -> acts.open(daysOf(Area.FOOD, d.today)); TileKind.TRAININGS -> acts.open("trainings"); TileKind.MOOD -> acts.open("mood"); TileKind.CYCLE -> acts.open("cycle")
}

private fun head(k: TileKind, d: Dash): Pair<String, String> = when (k) {
    TileKind.KCAL -> d.leftBig to d.leftWord
    TileKind.PROTEIN -> if (d.simple) (if (d.proteinShare >= .95f) "genug" else "noch offen") to "" else "${n0(d.protein)} g" to "von ${d.proteinGoal} g"
    TileKind.WATER -> liters(d.waterMl) to "von ${liters(d.waterGoal)}"
    TileKind.SLEEP -> (d.sleepMin?.let { "${hm(it.toInt())} h" } ?: "–") to (d.sleepVs?.first ?: "letzte Nacht")
    TileKind.STEPS -> n0(d.steps.toDouble()) to "von ${n0(d.stepGoal.toDouble())}"
    TileKind.WEIGHT -> (d.kg?.let { "${n1(it)} kg" } ?: "–") to (if (d.targetKg > 0) "Ziel ${kgText(d.targetKg)} kg" else "")
    TileKind.SPORT -> "${n0(d.sportWeek().sum())} min" to "in 7 Tagen"
    TileKind.RECOVERY -> (d.recovery ?: "–") to (d.recoveryHint ?: "braucht Schlafdaten")
    TileKind.FASTING -> (d.fasting?.clock?.let { "$it h" } ?: "Timer") to (d.fasting?.let { "von ${it.goalHours} h" } ?: "ansehen")
    TileKind.GOAL -> (d.trend?.forecast?.let { dayMonth(it) } ?: "offen") to (d.remaining?.let { "noch ${kgText(it)} kg" } ?: "Prognose")
    TileKind.COACH -> "Frag mich" to "kennt deine Werte"
    TileKind.COSTS -> (d.costs?.let { String.format(java.util.Locale.GERMANY, "%.2f $", it.monthUsd) } ?: "–") to "diesen Monat"
    TileKind.PHOTOS -> "${d.photos}" to (if (d.photos == 1) "Foto" else "Fotos")
    TileKind.FRIDGE -> "Was geht?" to "Foto vom Kühlschrank"
    TileKind.MEALS -> (if (d.simple) "${d.foods.size} Einträge" else n0(d.eaten)) to (if (d.simple) "heute" else "kcal gegessen")
    TileKind.TRAININGS -> "${d.allSport.size}" to "in 12 Wochen"
    TileKind.MOOD -> d.moodToday.ifEmpty { "offen" } to d.moodSub
    TileKind.CYCLE -> (d.cycle?.dayText ?: "aus") to (d.cycle?.nextText ?: "")
    TileKind.WEEK -> (if (d.simple) "Woche" else d.avgOf { d.eatenOn(it) }?.let { n0(it) } ?: "–") to (if (d.simple) "ansehen" else "kcal im Schnitt")
}

/** Klein zeigt nur das Wichtigste; größer sind es dieselben Inhalte wie im Kachelrad. */
private val TileKind.brick: Brick get() = when (this) {
    TileKind.KCAL -> Brick.FREE; TileKind.PROTEIN -> Brick.PROTEIN; TileKind.WATER -> Brick.WATER; TileKind.SLEEP -> Brick.SLEEP; TileKind.STEPS -> Brick.STEPS; TileKind.WEIGHT -> Brick.WEIGHT; TileKind.SPORT -> Brick.SPORTWEEK
    TileKind.RECOVERY -> Brick.RECOVERY; TileKind.FASTING -> Brick.FASTING; TileKind.GOAL -> Brick.FORECAST; TileKind.COACH -> Brick.DAY; TileKind.COSTS -> Brick.COSTS; TileKind.PHOTOS -> Brick.PHOTOS; TileKind.FRIDGE -> Brick.FRIDGE
    TileKind.WEEK -> Brick.WEEK; TileKind.MEALS -> Brick.MEALS; TileKind.TRAININGS -> Brick.TRAININGS; TileKind.MOOD -> Brick.MOOD; TileKind.CYCLE -> Brick.CYCLE
}

@Composable
private fun TileBody(t: Tile<TileKind>, d: Dash, acts: Acts) {
    val k = t.kind
    if (t.w * t.h > 1) {
        // Seiten, die hier anders heißen als im Kachelrad
        val own = remember(acts) { acts.copy(
            open = { p -> if (p == "forecast") acts.classic("trend") else acts.open(p) },
            classic = { p -> when (p) { "coach", "sport", "sleep", "week" -> acts.open(p); else -> acts.classic(p) } },
        ) }
        BrickBody(Tile(k.brick, t.w, t.h), Area.ALL, d, own, k.color) { a -> acts.open(when (a) { Area.SLEEP -> "sleep"; Area.SPORT -> "sport"; else -> "weight" }) }
        return
    }
    val value = head(k, d).first
    Box(Modifier.fillMaxSize().tile(k.color, 30, k.label) { openTile(k, d, acts) }) {
        if (k == TileKind.WATER) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight((d.waterMl / d.waterGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)).background(Water))
        val sub = when (k) { TileKind.KCAL -> d.eatenOf(); TileKind.MEALS -> if (d.simple) "" else "von ${n0(d.budget)} kcal"; else -> "" }; val low = sub.isNotEmpty() || k == TileKind.SPORT
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (low) 9.dp else 12.dp)) {
            G(k.icon, if (k == TileKind.KCAL && !d.simple) d.leftWord.removePrefix("kcal ").replaceFirstChar { it.uppercase() }.let { if (it == "Frei") "Noch frei" else it } else if (k == TileKind.KCAL) "Dein Tag" else if (k == TileKind.SPORT) "Sport, 7 Tage" else k.label)
            Big(value, if (low) 31 else 33, weight = FontWeight.Bold, tight = -0.05)
            if (sub.isNotEmpty()) T(sub, 14.5, weight = FontWeight.Medium, lines = 1, line = 18)
            if (k == TileKind.SPORT) StepsMark(d.steps)
        }
        if (k == TileKind.WATER) Box(Modifier.align(Alignment.BottomEnd).padding(10.dp)) { IconBox(Icons.Rounded.Add, "250 ml Wasser dazu", 40, 20, Ink, Color.White) { acts.water(250) } }
    }
}

// ---------- Essen ----------

@Composable
private fun BsFood(d: Dash, acts: Acts) {
    var q by rememberSaveable { mutableStateOf(d.typed ?: "") }
    val focus = remember { FocusRequester() }; val keys = LocalFocusManager.current
    var sel by rememberSaveable { mutableIntStateOf(-1) }
    val items = d.basket.items
    val port = rememberPort()
    OnFoodStep(d, port) { sel = items.lastIndex; q = "" }
    d.hand?.let { HandPage(it, d, acts); return }
    val send = { if (q.isNotBlank()) { acts.search(q); q = ""; keys.clearFocus() } }
    Page(Bg, pad = 12, gap = 10, port = port, bottom = { if (items.isNotEmpty() && q.isBlank()) Main("Eintragen", onClick = acts.saveBasket) }) {
        if (q.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) { MealTitle(d, HealthConnectManager.mealName(d.meal), 25, Ink, Ink.copy(alpha = .75f), Modifier.padding(start = 6.dp).weight(1f)); IconBox(Icons.Rounded.Close, "Schließen", 44, 22, Color.White, Ink, 24, onClick = acts.back) }
        else C(Orange) {
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f).tile(Color.Transparent, 12, "Mahlzeit und Uhrzeit ändern", acts.basketDetails).padding(vertical = 6.dp)) { Column { G(Icons.Rounded.Restaurant, HealthConnectManager.mealName(d.meal)); if (!d.simple) T("${dayShort(d.forDay, d.today)} ${d.eatenOf(d.forDay)}", 15, weight = FontWeight.Medium, lines = 1, line = 19) } }; IconBox(Icons.Rounded.Close, "Schließen", 40, 20, Color.Transparent, Ink, 28, onClick = acts.back) }
            if (d.simple) Hero(if (items.isEmpty()) "leer" else "${items.size}", "", if (items.isEmpty()) "tippe an, was es gab" else d.basket.countText)
            else Hero(n0(d.basket.kcal), "", "${n0(d.basket.proteinG)} g Eiweiß\n" + d.afterLeft.let { if (it >= 0) "${n0(it)} kcal bleiben" else "${n0(-it)} kcal über Plan" })
        }
        if (q.isBlank()) EntryDayRow(TILE_SKIN, d, acts)
        FindField(TILE_SKIN, q, { q = it }, focus, send)
        if (q.isNotBlank()) { FindHits(TILE_SKIN, q, d, acts, { q = "" }, send, { t -> acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); sel = items.size; q = ""; keys.clearFocus() }); return@Page }
        val i = if (sel in items.indices) sel else items.lastIndex
        if (i >= 0) {
            val a = remember(items[i]) { Amounts(items[i].food) }; val m = rememberMeasures(d, i, a)
            Row(Modifier.fillMaxWidth().tile(Color.White, 30).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBox(Icons.Rounded.Remove, "Weniger", 48, 24, Ink, Color.White) { if (a.count - a.step > 0) acts.basket(d.basket.replace(i, a.with(a.count - a.step))) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { T(a.base, 16.5, lines = 1); T(a.text, 22, weight = FontWeight.Bold, lines = 1); if (m.hint.isNotEmpty()) T(m.hint, 14.5, weight = FontWeight.Medium, lines = 1) }
                IconBox(Icons.Rounded.Add, "Mehr", 48, 24, Ink, Color.White) { acts.basket(d.basket.replace(i, a.with(a.count + a.step))) }
            }
            MeasureRow(TILE_SKIN, m) { acts.basket(d.basket.replace(i, it)) }
            EditValues(TILE_SKIN, d, acts, i, a, m, Modifier.fillMaxWidth())
        }
        val pool = d.often
        val cells: List<Pair<Int, FoodTemplate>> = items.mapIndexed { n, it -> n to it.food } + pool.filter { it.key !in d.basket.keys }.take(if (items.size > 4) 6 else 11 - items.size).map { -1 to it }
        val rows = buildList { if (cells.isNotEmpty()) { add(cells.take(2)); addAll(cells.drop(2).chunked(3)) } }
        rows.forEachIndexed { r, row -> RowOf {
            row.forEachIndexed { c, (n, t) ->
                val on = n >= 0; val wide = r == 0 && c == 0
                Box(Modifier.weight(if (wide) 2.07f else 1f).height((66 + 56 * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp).tile(if (on) Yellow else Color.White, 28, if (on) "${t.name}: Menge ändern" else "${t.name} dazulegen") { if (on) sel = n else { acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); sel = items.size } }.then(if (on && n == i) Modifier.border(3.dp, Ink, RoundedCornerShape(28.dp)) else Modifier)) {
                    val x = remember(t) { Amounts(t) }
                    val label = @Composable { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) { T(x.base, 15.5, lines = 2, align = TextAlign.Center, line = 18); T(if (on || d.simple) x.text else d.kcal(t.kcal), 14, weight = FontWeight.Medium, lines = 1) } }
                    if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) { Dish(t.name, 92); Box(Modifier.weight(1f, false)) { label() } }
                    else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Dish(t.name, 60); label() }
                    if (on) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(34.dp).tile(Ink, 17, "${x.base} entfernen") { acts.basket(d.basket.removeAt(n)); sel = -1 }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Check, 20, Color.White, label = "gewählt, tippen zum Entfernen") }
                }
            }
            val empty = if (r == 0) 2 - row.size else 3 - row.size
            repeat(empty) { Box(Modifier.weight(1f)) }
        } }
        RowOf(8) {
            listOf(Triple(Icons.Rounded.Mic, "Sagen", acts.speak) to Lilac, Triple(Icons.Rounded.PhotoCamera, "Foto", acts.camera) to Green, Triple(Icons.Rounded.QrCodeScanner, "Scan", acts.scan) to Blue, Triple(Icons.Rounded.Search, "Suchen", { focus.requestFocus(); Unit }) to Pink).forEach { (x, c) ->
                Column(Modifier.weight(1f).heightIn(min = 72.dp).tile(c, 26, x.second, x.third), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(x.first, 27); T(x.second, 14.5, lines = 1) }
            }
        }
        RowOf(8) { listOf("Rezepte" to acts.recipes, "Alle Gerichte" to acts.allDishes).forEach { (t, a) -> Box(Modifier.weight(1f).heightIn(min = 46.dp).tile(Color.White, 23, t, a), contentAlignment = Alignment.Center) { T(t, 15.5, lines = 1) } } }
        MoreWays(TILE_SKIN, d, acts)
    }
}

// ---------- Gewicht ----------

@Composable
private fun BsWeight(d: Dash, acts: Acts) {
    val last = d.kg
    var kg by rememberSaveable(last) { mutableDoubleStateOf(last ?: d.startKg.takeIf { it > 0 } ?: 80.0) }
    fun step(by: Double) { kg = ((kg + by) * 10).roundToInt() / 10.0 }
    Page(Bg, pad = 12, gap = 10, bottom = { Main("Eintragen") { acts.addWeight(kg); acts.back() } }) {
        Hd("Gewicht", acts.back)
        Row(Modifier.fillMaxWidth().tile(Pink, 30).padding(horizontal = 15.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBox(Icons.Rounded.Remove, "100 g weniger", 62, 31, Ink, Color.White, 34) { step(-0.1) }
            Column(Modifier.weight(1f).tile(Color.Transparent, 20, "Zahl eintippen", acts.weightInfo), horizontalAlignment = Alignment.CenterHorizontally) { Big(n1(kg), 76, weight = FontWeight.Bold, tight = -0.05, align = TextAlign.Center); T(last?.let { "kg, zuletzt ${n1(it)}" } ?: "kg, noch nie gewogen", 17, lines = 1) }
            IconBox(Icons.Rounded.Add, "100 g mehr", 62, 31, Ink, Color.White, 34) { step(0.1) }
        }
        if (d.weights.size > 1) C(Color.White, label = "Trend ansehen", onClick = { acts.classic("trend") }) {
            G(if (d.gain) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown, "Seit ${dayMonth(d.weights.first().first)}")
            WeightPath(d, Ink, Pink, Color(0xFF8A84A0), Orange, Modifier.padding(top = 8.dp).fillMaxWidth().height(170.dp), 5.dp)
        }
        RowOf {
            Stat(Yellow, Icons.Rounded.Flag, if (d.targetKg > 0) "Ziel ${kgText(d.targetKg)} kg" else "Ziel", d.trend?.forecast?.let { dayMonth(it) } ?: "offen", d.remaining?.let { "noch ${kgText(it)} kg" } ?: "keine Prognose") { acts.classic("trend") }
            Stat(Green, Icons.Rounded.Celebration, "Geschafft", d.achieved?.let { "${kgText(it)} kg" } ?: "–", if (d.achieved != null && d.remaining != null) "von ${kgText(d.achieved!! + d.remaining!!)} kg" else "seit dem Start") { acts.classic("trend") }
        }
        if (d.girths.isNotEmpty()) RowOf { d.girths.forEach { (t, v) -> Column(Modifier.weight(1f).tile(Lilac, 26, "Umfang") { acts.tab(2, null) }.padding(horizontal = 14.dp, vertical = 12.dp)) { T(t, 15.5); Big("${signed(v).removeSuffix(",0")} cm", 25, weight = FontWeight.Bold) } } }
        else C(Lilac, label = "Körper und Fotos", onClick = { acts.tab(2, null) }) { T("Umfang messen und Fotos ansehen", 16.5) }
    }
}

// ---------- Schlaf ----------

@Composable
private fun BsSleep(d: Dash, acts: Acts) {
    val n = d.sleep?.night
    Page(Bg, pad = 12, gap = 10, bottom = { Main(if (d.bedReminder) "Erinnerung um ${d.reminderAt} ist an" else "Erinnere mich um ${d.reminderAt}", Icons.Rounded.Alarm) { acts.bedReminder(!d.bedReminder) } }) {
        Hd("Schlaf", acts.back)
        C(Lilac, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) { G(Icons.Rounded.Bedtime, "Letzte Nacht"); Hero(d.sleepMin?.let { hm(it.toInt()) } ?: "–", "", listOfNotNull(n?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" }, d.sleepVs?.first?.replace("deinem ", "")).joinToString("\n")) }
        if (n != null && n.hasStages) C(Color.White, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) {
            val cols = listOf(Orange, Water, Color(0xFFD9CFFA), Color(0xFF5B3FD6))
            Hypno(n.stages, cols, Modifier.fillMaxWidth().height(108.dp))
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { StageSum.of(n).forEachIndexed { i, (t, m) -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(cols[listOf(3, 1, 2)[i]])); T("$t ${hm(m)}", 15.5, modifier = Modifier.padding(start = 6.dp)) } } }
        }
        C(Blue, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) {
            G(Icons.Rounded.CalendarViewWeek, "7 Nächte, Ziel ${kgText(d.sleepGoalH.toDouble())} h"); Box(Modifier.height(10.dp))
            Bars(d.last7.map { d.sleepOn(it)?.div(60.0) }, d.last7.map { it.short }, 104, Ink.copy(alpha = .19f), Ink, 6, radius = 12, goal = d.sleepGoalH.toDouble(), goalColor = Ink, labelSize = 14)
        }
        RowOf {
            Stat(Yellow, Icons.Rounded.Favorite, "Erholung", d.recovery ?: "–", d.recoveryHint ?: "braucht Schlafdaten") { acts.classic("recovery") }
            Stat(Green, Icons.Rounded.MonitorHeart, "Ruhepuls", n?.restingHr?.toString() ?: "–", n?.restingHr?.let { r -> d.sleep?.hrBaseline?.let { b -> if (kotlin.math.abs(r - b) < 2.5) "wie sonst" else "sonst ${n0(b)}" } } ?: "in der Nacht") { acts.classic("sleep") }
        }
        RecentNights(TILE_SKIN, d, acts)
    }
}

// ---------- Sport ----------

@Composable
private fun BsSport(d: Dash, acts: Acts) = Page(Bg, pad = 12, gap = 10, bottom = { Main("Training eintragen") { acts.addSport(null, null) } }) {
    val w = d.lastTraining; val wk = d.sportWeek()
    Hd("Sport", acts.back)
    C(Green, label = "Training im Einzelnen", onClick = w?.let { { acts.session(it) } }) {
        G(w?.let { workoutIcon(it.type) } ?: Icons.AutoMirrored.Rounded.DirectionsRun, w?.let { "${it.type}, ${d.trainingWhen()}" } ?: "Noch kein Training")
        Hero("${w?.minutes ?: 0}", "min", listOfNotNull(w?.distanceKm?.let { "${n1(it)} km" }, w?.kcal?.let { "$it kcal" }).joinToString("\n"))
    }
    val z = w?.let { d.zoneMinutes(it) }.orEmpty()
    if (w != null && z.isNotEmpty()) C(Color.White, label = "Training im Einzelnen", onClick = { acts.session(w) }) {
        G(Icons.Rounded.MonitorHeart, "So hart war es")
        Row(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(16.dp)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(Color(0xFFD8F5E4), Color(0xFFA9E8C4), Yellow, Orange, Color(0xFFD92F4B)).forEachIndexed { i, c -> if (z[i] > 0) Box(Modifier.weight(z[i].toFloat()).fillMaxHeight().background(c)) }
        }
        Row(Modifier.fillMaxWidth()) { listOf("locker" to z[0] + z[1], "zügig" to z[2], "hart" to z[3] + z[4]).forEach { (t, m) -> T("$t\n$m min", 15.5, modifier = Modifier.weight(1f), align = TextAlign.Center) } }
    }
    C(Blue, label = "Sportanalyse", onClick = { acts.classic("sport") }) {
        G(Icons.Rounded.CalendarViewWeek, "${n0(wk.sum())} min in 7 Tagen"); Box(Modifier.height(4.dp))
        Bars(wk, d.last7.map { it.short }, 78, Ink.copy(alpha = .19f), Ink, 6, radius = 12, top = wk.map { if (it > 0) n0(it) else "" }, labelSize = 15)
    }
    d.nextSport()?.let { C(Color.White) { G(Icons.Rounded.Event, it) } }
    GymStrip(TILE_SKIN, d, acts)
    TrainerStrips(TILE_SKIN, d, acts)
    StretchStrip(TILE_SKIN, d, acts)
    RecentSport(TILE_SKIN, d, acts, skipLast = true)
    T("Schnell eintragen", 17, modifier = Modifier.padding(start = 6.dp))
    RowOf(8) { d.recentSports.take(4).forEachIndexed { i, s ->
        Column(Modifier.weight(1f).tile(listOf(Yellow, Blue, Pink, Lilac)[i], 26, "${s.name} eintragen") { acts.addSport(s, null) }.padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Ic(sportIcon(s.key), 34); T(s.name, 14, lines = 1) }
    } }
}

// ---------- Coach ----------

@Composable
private fun BsCoach(d: Dash, acts: Acts) {
    var q by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank() && !d.coachBusy) { acts.ask(q); q = "" } }
    val a = d.lastAnswer(); val tip = d.planTip()
    Page(Bg, pad = 12, gap = 10, bottom = {
        Row(Modifier.fillMaxWidth().height(70.dp).tile(Ink, 32).padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, "Frag etwas", Color.White, Color.White.copy(alpha = .75f), 18, Modifier.weight(1f), onDone = send); AskButton(q, d.coachBusy, acts, 50, 25, Yellow, Ink, 27, send)
        }
    }) {
        Hd("Coach", acts.back)
        val question = if (d.coachBusy) d.coach.lastOrNull { it.fromUser }?.text else a?.first
        question?.let { T(it, 18, Color.White, FontWeight.Medium, Modifier.align(Alignment.End).widthIn(max = 300.dp).tile(Ink, 28).padding(horizontal = 18.dp, vertical = 14.dp)) }
        if (d.coachBusy) C(Yellow) { T("Ich überlege …", 30, weight = FontWeight.Bold) }
        else if (a != null) C(Yellow, label = "Ganze Antwort mit Quellen", onClick = { acts.classic("coach") }) {
            val v = remember(a.second) { CoachView(a.second) }
            if (v.head.isNotEmpty()) T(v.head, if (v.head.length <= 18) 44 else 27, weight = FontWeight.Bold, line = if (v.head.length <= 18) 46 else 31)
            if (v.body.isNotEmpty()) T(v.body, 18, weight = FontWeight.Medium, line = 24.5, modifier = Modifier.padding(top = 7.dp))
            v.lines.forEach { T("· $it", 16.5, weight = FontWeight.Medium, line = 22.5, modifier = Modifier.padding(top = 6.dp)) }
        } else {
            C(Yellow) { T("Was willst du wissen?", 38, weight = FontWeight.Bold, line = 40) }
            d.starters.take(4).forEach { s -> C(Color.White, label = s, onClick = { acts.ask(s) }) { T(s, 17.5) } }
        }
        T("Dein Stand heute", 17, modifier = Modifier.padding(start = 6.dp))
        RowOf {
            listOf(Triple(Icons.Rounded.Bedtime, d.sleepMin?.let { "${hm(it.toInt())} h" } ?: "–", "Schlaf") to Lilac, Triple(Icons.Rounded.MonitorHeart, d.recovery ?: "–", "Erholung") to Pink, Triple(Icons.AutoMirrored.Rounded.DirectionsRun, "${d.minutesOn(d.today)} min", "Sport") to Green).forEachIndexed { i, (x, c) ->
                Column(Modifier.weight(1f).tile(c, 28, x.third) { if (i == 1) acts.classic("recovery") else acts.open(if (i == 0) "sleep" else "sport") }.padding(horizontal = 14.dp, vertical = 13.dp)) { Ic(x.first, 27); Big(x.second, 25, weight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp)); T(x.third, 15.5, weight = FontWeight.Medium) }
            }
        }
        if (tip != null) Offer(Icons.Rounded.Event, "${dayName(tip.to, d.today)}, ${clock(tip.plan.sport(tip.to)?.at ?: 0)}", "Krafttraining", tip.why, "Einplanen") { acts.plan(tip.plan) }
        else d.nextSport()?.let { C(Color.White) { G(Icons.Rounded.Event, it) } }
        d.ideas.firstOrNull()?.let { s -> Offer(Icons.Rounded.Restaurant, "Passt heute noch", s.template.name, listOf(d.kcal(s.template.kcal), if (d.simple) "" else "${n0(s.template.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.joinToString(", "), "Dazulegen") { val m = HealthConnectManager.guessMealType(d.now.hour); acts.basket(d.basket.add(listOf(BasketItem(s.template)), m)); acts.eat(m) } }
    }
}

@Composable
private fun Offer(icon: ImageVector, top: String, title: String, sub: String, label: String, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().tile(Color.White, 30).padding(horizontal = 17.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { G(icon, top); T(title, 25, weight = FontWeight.Bold, lines = 2); T(sub, 15.5, weight = FontWeight.Medium) }
    IconBox(Icons.Rounded.Add, label, 60, 30, Ink, Color.White, 34, onClick = onClick)
}

// ---------- Woche ----------

@Composable
private fun BsWeek(d: Dash, acts: Acts) = Page(Bg, pad = 12, gap = 10, bottom = { Main("Frühere Wochen") { acts.tab(1, null) } }) {
    Hd("Deine Woche", acts.back)
    val v = d.last7.map { d.eatenOn(it) }
    C(Orange) {
        G(Icons.Rounded.Restaurant, if (d.simple) "Tage mit Einträgen" else "kcal pro Tag")
        Bars(v.map { if (d.simple) (if (it > 0) 1.0 else 0.0) else it }, d.last7.map { it.short }, 134, Color.White.copy(alpha = .56f), Ink, 6, radius = 13, top = if (d.simple) null else v.map { if (it > 0) n1(it / 1000) else "" }, labelSize = 15) { acts.open(daysOf(Area.FOOD, d.last7[it])) }
        if (!d.simple) d.avgOf { d.eatenOn(it) }?.let { T("Im Schnitt ${n0(it)}, in Tausend angezeigt", 16, modifier = Modifier.padding(top = 2.dp)) }
    }
    RowOf {
        Stat(Pink, Icons.Rounded.MonitorWeight, "Gewicht", d.week?.weightChange?.let { "${signed(it)} kg" } ?: "–", "gegen die Vorwoche") { acts.open("weight") }
        Stat(Yellow, Icons.Rounded.EggAlt, "Eiweiß", if (d.simple) "ansehen" else d.avgOf { d.proteinOn(it) }?.let { "${n0(it)} g" } ?: "–", if (d.simple) "" else "im Schnitt") { acts.classic("protein") }
    }
    RowOf {
        Stat(Lilac, Icons.Rounded.Bedtime, "Schlaf", d.avgSleep()?.let { "${hm(it)} h" } ?: "–", "im Schnitt") { acts.open("sleep") }
        val units = d.trainings.count { it.start.toLocalDate() in d.last7 }
        Stat(Green, Icons.AutoMirrored.Rounded.DirectionsRun, "Sport", "${n0(d.sportWeek().sum())} min", if (units == 1) "1 Einheit" else "$units Einheiten") { acts.open("sport") }
    }
    d.week?.let { w -> C(Color.White, label = "Wochenbericht", onClick = { acts.classic("week") }) { G(Icons.Rounded.ThumbUp, "Das lief gut"); T(w.praise, 17.5, weight = FontWeight.Medium, line = 23.5, modifier = Modifier.padding(top = 5.dp)) } }
}
