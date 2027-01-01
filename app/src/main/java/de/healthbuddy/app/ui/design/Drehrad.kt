package de.healthbuddy.app.ui.design

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate

private val Ink = Color(0xFF173B35)
private val Red = Color(0xFFF4502F)
private val Yellow = Color(0xFFFFC83D)
private val Blue = Color(0xFFA9C7F5)
private val Pink = Color(0xFFF7A8C4)
private val Green = Color(0xFF2F7D6B)
private val Sand = Color(0xFFFCE9D2)

private const val ALL = 0
private const val EAT = 1
private const val SPORT = 2
private const val WEIGHT = 3
private const val COACH = 4
private const val SLEEP = 5
private const val MOOD = 6
private const val CYCLE = 7

/** Themen des Rads, jedes mit seinem Wert von heute: so steht das Wichtigste schon auf dem Rad. */
private fun topics(d: Dash) = listOfNotNull(
    Spoke("Überblick", Icons.Rounded.Dashboard, Color(0xFFFFF7EA)),
    Spoke("Essen", Icons.Rounded.Restaurant, Red, value = if (d.simple) "" else n0(d.eaten), white = true),
    Spoke("Sport", Icons.Rounded.FitnessCenter, Yellow, Color(0xFFFFEDB8), d.minutesOn(d.today).let { if (it > 0) "$it min" else "" }),
    Spoke("Körper", Icons.Rounded.AccessibilityNew, Pink, Color(0xFFFDE1EB), d.kg?.let { n1(it) } ?: ""),
    Spoke("Coach", Icons.AutoMirrored.Rounded.Chat, Green, Color(0xFFD2EBE0), white = true),
    Spoke("Schlaf", Icons.Rounded.Bedtime, Blue, Color(0xFFDDE9FC), d.sleepMin?.let { hm(it.toInt()) } ?: ""),
    Spoke("Stimmung", Icons.Rounded.Mood, Teal, TealTint, d.moodToday),
    d.cycle?.let { c -> Spoke("Zyklus", Icons.Rounded.WaterDrop, Coral, CoralTint, if (c.day != null) c.dayText else "") },
)
private val WAYS = listOf(
    Spoke("Tippen", Icons.Rounded.Keyboard, Blue), Spoke("Foto", Icons.Rounded.PhotoCamera, Yellow), Spoke("Sagen", Icons.Rounded.Mic, Red, white = true),
    Spoke("Scan", Icons.Rounded.QrCodeScanner, Pink), Spoke("Rezept", Icons.AutoMirrored.Rounded.MenuBook, Green, white = true),
)

@Composable
internal fun Drehrad(page: String, d: Dash, acts: Acts) = DesignText(Bricolage, Ink) {
    when {
        page == "food" -> DrFood(d, acts)
        page == "forecast" -> CompositionLocalProvider(LocalRad provides STYLE) { ForecastPage(d, acts) }
        page == "stats" -> CompositionLocalProvider(LocalRad provides STYLE) { StatsPage(d, acts) }
        page.startsWith("measure") -> CompositionLocalProvider(LocalRad provides STYLE) { MeasurePage(d, acts, BodyPart.entries.firstOrNull { it.name == page.substringAfter(':', "") }) }
        page == "week" || page.startsWith("day") -> CompositionLocalProvider(LocalRad provides STYLE) { AreaDays(d, acts, areaIn(page), dateIn(page) ?: d.today) { day -> DayBody(WHEEL_SKIN, d, acts, day) { acts.open(if (d.kgOn(day) != null) daysOf(Area.BODY, day) else "body") } } }
        else -> DrHome(page, d, acts)
    }
}

/** „Körper“ kommt vom Kachelrad, hier in den Farben des Drehrads. */
private val STYLE = RadStyle(Bricolage, Ink, BIG_WHEEL, Sand, paint = { when (it) { Area.FOOD -> Color(0xFFFF8A66); Area.SPORT -> Yellow; Area.SLEEP, Area.COACH -> Blue; Area.BODY -> Pink; Area.ALL -> Color(0xFF9FD3C1); else -> it.color } })
private val AREAS = listOf(Area.ALL, Area.FOOD, Area.SPORT, Area.BODY, Area.COACH, Area.SLEEP, Area.MOOD, Area.CYCLE)

/** Oben der Inhalt, unten fest das Rad. */
@Composable
private fun Frame(tint: Color, gap: Int = 14, wheel: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val bg by animateColorAsState(tint, label = "Grund")
    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(gap.dp), content = content)
        wheel()
    }
}

@Composable
private fun Top(label: String, acts: Acts) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    T(label, 22, modifier = Modifier.weight(1f), lines = 2)
    IconBox(Icons.Rounded.Menu, "Menü", 44, 22, Color.Transparent, Ink, 28, Modifier.offset(x = 10.dp), acts.menu)
}

@Composable
private fun Giant(value: String, unit: String, sub: String, size: Int = 118, onClick: (() -> Unit)? = null) = Column(Modifier.fillMaxWidth().tile(Color.Transparent, 20, value, onClick)) {
    Row(verticalAlignment = Alignment.Bottom) {
        Big(value, size, modifier = Modifier.weight(1f, fill = false), tight = -0.05)
        if (unit.isNotEmpty()) T(unit, 36, weight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 6.dp, bottom = (size * 0.1f).dp))
    }
    if (sub.isNotEmpty()) T(sub, 20, line = 26)
}

private class KV(val value: String, val label: String, val onClick: (() -> Unit)? = null)

@Composable
private fun Facts(vararg x: KV) = RowOf(14) { x.forEach { k ->
    Column(Modifier.weight(1f).tile(Color.Transparent, 4, k.label, k.onClick)) {
        Box(Modifier.fillMaxWidth().height(2.5.dp).background(Ink))
        Big(k.value, 25, modifier = Modifier.padding(top = 6.dp), tight = -0.02)
        T(k.label, 15.5, lines = 1)
    }
} }

// ---------- Themen ----------

@Composable
private fun DrHome(page: String, d: Dash, acts: Acts) {
    val start = when (page) { "coach" -> COACH; "sleep" -> SLEEP; "sport" -> SPORT; "weight", "body" -> WEIGHT; "eat" -> EAT; "mood" -> MOOD; "cycle" -> if (d.cycle != null) CYCLE else MOOD; else -> ALL }
    var topic by rememberSaveable { mutableIntStateOf(start) }
    BackHandler(enabled = topic != start) { topic = start }
    val items = topics(d)
    if (topic > items.lastIndex) topic = MOOD
    // Beim Coach und beim Schlaf bleibt die Mitte das Plus fürs Essen
    val plus = { when (topic) { SPORT -> acts.open("start"); WEIGHT -> acts.open("measure"); MOOD -> acts.open("moodadd"); CYCLE -> acts.open("cycleadd"); else -> acts.eat(HealthConnectManager.guessMealType()) } }
    Frame(items[topic].tint, wheel = {
        Wheel(items, topic, { topic = it }, when (topic) { WEIGHT -> Icons.Rounded.Straighten; SPORT -> Icons.Rounded.PlayArrow; else -> Icons.Rounded.Add }, when (topic) { SPORT -> "Training starten"; WEIGHT -> "Messen"; MOOD -> "Stimmung eintragen"; CYCLE -> "Zyklus eintragen"; else -> "Essen eintragen" }, plus, onLong = { acts.open(daysOf(AREAS[it], d.today)) })
    }) {
        NoticeStrip(d, Color.White.copy(alpha = .75f), Ink, 22)
        when (topic) {
            ALL -> DrAll(d, acts) { p -> when (p) { "sleep" -> { topic = SLEEP }; "sport" -> { topic = SPORT }; "weight" -> { topic = WEIGHT }; "mood" -> { topic = MOOD }; "cycle" -> { topic = CYCLE }; else -> acts.open(p) } }
            COACH -> DrCoach(d, acts); SLEEP -> DrSleep(d, acts); SPORT -> DrSport(d, acts); WEIGHT -> DrBody(d, acts); MOOD -> DrMind(Area.MOOD, d, acts); CYCLE -> DrMind(Area.CYCLE, d, acts); else -> DrEat(d, acts)
        }
    }
}

/** Stimmung und Zyklus: dieselben Kacheln wie im Kachelrad, in den Farben des Drehrads. */
@Composable
private fun DrMind(area: Area, d: Dash, acts: Acts) {
    Top(area.label, acts)
    MindScope(de.healthbuddy.app.ui.AppDesign.DREHRAD) { Column(verticalArrangement = Arrangement.spacedBy(SPACE.dp)) { AreaTiles(area, d, acts) } }
}

private val WHEEL_SKIN get() = skinOf(de.healthbuddy.app.ui.AppDesign.DREHRAD)

/** Alles auf einen Blick, ohne zu drehen: heute, die letzten Tage und die letzten Trainings. */
@Composable
private fun DrAll(d: Dash, acts: Acts, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Row(Modifier.weight(1f).tile(Color.Transparent, 12, "Heute im Einzelnen", acts.todayInfo), verticalAlignment = Alignment.Bottom) {
            Big(d.leftBig, 58, tight = -0.05, modifier = Modifier.weight(1f, fill = false))
            Column(Modifier.padding(start = 9.dp, bottom = 9.dp)) { T(d.leftWord, 17, weight = FontWeight.Bold, lines = 1); if (!d.simple) T("von ${n0(d.budget)}", 14.5, lines = 1) }
        }
        IconBox(Icons.Rounded.Menu, "Menü", 44, 22, Color.Transparent, Ink, 28, Modifier.offset(x = 10.dp).align(Alignment.Top), acts.menu)
    }
    GlanceGrid(WHEEL_SKIN, glance(d, acts, go))
    DayStrip(WHEEL_SKIN, d) { acts.open("day:$it") }
    RecentSport(WHEEL_SKIN, d, acts)
    Extras(WHEEL_SKIN, d, acts)
}

@Composable
private fun DrEat(d: Dash, acts: Acts) {
    Top(when { d.simple -> "Dein Tag"; d.gain && d.left > 0 -> "Noch bis zum Ziel"; d.left >= 0 -> "Noch frei"; d.gain -> "Über dem Ziel"; else -> "Über Plan" }, acts)
    val rest = when {
        d.simple -> if (d.proteinShare < .95f) "Eiweiß ist noch offen" else "genug Eiweiß für heute"
        d.proteinLeft >= 1 -> "kcal, dazu fehlen ${n0(d.proteinLeft)} g Eiweiß"
        else -> "kcal, Eiweiß geschafft"
    }
    Giant(d.leftBig, "", rest, 84, acts.todayInfo)
    // Der Tag nach Mahlzeiten, wie in der Tagesansicht
    DayMeals(WHEEL_SKIN, d, acts, d.today)
    Column {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Ink.copy(alpha = .13f)))
        Row(Modifier.fillMaxWidth().height(56.dp).tile(Color.Transparent, 8, "Wasser", acts.waterInfo), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.WaterDrop, 28, Color(0xFF3F78D6)) }
            T("${liters(d.waterMl)} Wasser", 19, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), lines = 1)
            IconBox(Icons.Rounded.Add, "250 ml Wasser dazu", 42, 21, Ink, Color.White) { acts.water(250) }
        }
    }
    DayStrip(WHEEL_SKIN, d) { acts.open(daysOf(Area.FOOD, it)) }
    Extras(WHEEL_SKIN, d, acts)
}

@Composable
private fun DrSleep(d: Dash, acts: Acts) {
    val n = d.sleep?.night
    Top("Letzte Nacht", acts)
    Giant(d.sleepMin?.let { hm(it.toInt()) } ?: "–", "h", d.sleepVs?.let { (t, _) -> t.replaceFirstChar { it.uppercase() } } ?: if (d.sleepMin == null) "Noch keine Nacht von der Uhr" else "", onClick = { acts.classic("sleep") })
    if (n != null && n.hasStages) {
        val cols = listOf(Red, Color(0xFF5B86D9), Color(0xFFA9C0EA), Ink)
        Hypno(n.stages, cols, Modifier.fillMaxWidth().height(124.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { StageSum.of(n).forEachIndexed { i, (t, m) -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(cols[listOf(3, 1, 2)[i]])); T("$t ${hm(m)}", 16, modifier = Modifier.padding(start = 6.dp)) } } }
    }
    Facts(KV(n?.restingHr?.toString() ?: "–", "Ruhepuls") { acts.classic("sleep") }, KV(n?.hrvMs?.let { "${n0(it)} ms" } ?: "–", "HRV") { acts.classic("sleep") }, KV(d.recovery ?: "–", "Erholung") { acts.classic("recovery") })
    T(if (d.bedReminder) "Erinnerung ans Bett um ${d.reminderAt} ist an" else "Um ${d.reminderAt} ans Bett erinnern", 17, modifier = Modifier.tile(Color.White.copy(alpha = .7f), 24, "Erinnerung ans Bett") { acts.bedReminder(!d.bedReminder) }.padding(horizontal = 18.dp, vertical = 12.dp))
    RecentNights(WHEEL_SKIN, d, acts)
}

@Composable
private fun DrSport(d: Dash, acts: Acts) {
    val w = d.lastTraining; val wk = d.sportWeek()
    Top(w?.let { "${it.type}, ${d.trainingWhen()}" } ?: "Sport", acts)
    Giant(w?.minutes?.toString() ?: "0", "min", w?.let { listOfNotNull(it.distanceKm?.let { k -> "${n1(k)} km" }, it.kcal?.let { k -> "$k kcal" }, it.avgHr?.let { p -> "Puls $p" }).joinToString(", ") }?.ifEmpty { "ohne weitere Messwerte" } ?: "Noch nichts in den letzten Wochen", onClick = w?.let { { acts.session(it) } })
    Bars(wk, d.last7.map { it.short }, 118, Color(0xFFE0A400), Ink, 6, radius = 12, top = wk.map { if (it > 0) n0(it) else "" }, labelSize = 16) { acts.classic("sport") }
    Facts(KV("${n0(wk.sum())} min", "in 7 Tagen") { acts.classic("sport") }, KV("${d.strengthWeek()} ×", "Kraft") { acts.classic("sport") }, KV(n0(d.steps.toDouble()), "Schritte", acts.stepsInfo))
    d.nextSport()?.let { T(it, 17) }
    NowStrip(WHEEL_SKIN, d, acts)
    RecentSport(WHEEL_SKIN, d, acts, skipLast = true)
}

@Composable
private fun DrBody(d: Dash, acts: Acts) {
    val last = d.weights.lastOrNull()
    Top(last?.let { if (it.first == d.today) "Heute gewogen" else "Gewogen am ${dayMonth(it.first)}" } ?: "Gewicht", acts)
    Giant(last?.let { n1(it.second) } ?: "–", "kg", d.achieved?.let { "${n1(it)} kg ${if (d.gain) "mehr" else "leichter"} als am Start" } ?: "", onClick = acts.weightInfo)
    WeightPath(d, Ink, Pink.copy(alpha = .33f), Ink, Red, Modifier.fillMaxWidth().height(if (d.weights.size < 2) 1.dp else 172.dp), 5.dp)
    Facts(KV(if (d.targetKg > 0) "${kgText(d.targetKg)} kg" else "–", d.trend?.forecast?.let { "um den ${dayMonth(it)}" } ?: "Ziel") { acts.classic("trend") }, KV(paceText(d.trend?.perWeek), "kg je Woche") { acts.classic("trend") })
    CompositionLocalProvider(LocalRad provides STYLE) {
        val tiles = listOf(Tile(Brick.FIGURE, 1, 3), Tile(Brick.BELLY), Tile(Brick.FAT), Tile(Brick.STATS), Tile(Brick.FORECAST, 2, 1), Tile(Brick.SIZES, 2, 2), Tile(Brick.MUSCLE), Tile(Brick.PHOTOS))
        BrickGrid(Board(tiles.filter { it.kind.fits(d) })) { BodyBrick(it, Area.BODY, d, acts) { acts.open("stats") } }
    }
}

@Composable
private fun DrCoach(d: Dash, acts: Acts) {
    var q by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank() && !d.coachBusy) { acts.ask(q); q = "" } }
    val a = d.lastAnswer(); val tip = d.planTip()
    val waiting = d.coachBusy
    Top(if (waiting) d.coach.lastOrNull { it.fromUser }?.text ?: "Coach" else a?.first ?: "Coach", acts)
    when {
        waiting -> Big("Moment …", 60)
        a != null -> {
            val v = remember(a.second) { CoachView(a.second) }
            if (v.head.isNotEmpty()) T(v.head, if (v.head.length <= 18) 66 else if (v.head.length <= 34) 42 else 28, weight = FontWeight.ExtraBold, line = if (v.head.length <= 18) 64 else if (v.head.length <= 34) 43 else 32, modifier = Modifier.tile(Color.Transparent, 10, "Ganze Antwort mit Quellen") { acts.classic("coach") })
            if (v.body.isNotEmpty()) T(v.body, 19, line = 25.5)
            v.lines.forEach { T("· $it", 17.5, line = 23.5) }
        }
        tip != null -> { T(tip.head, 60, weight = FontWeight.ExtraBold, line = 60); T(tip.why, 19, line = 25.5) }
        else -> T("Was willst du wissen?", 56, weight = FontWeight.ExtraBold, line = 56)
    }
    if (tip != null && !waiting) WideButton(tip.button, 58, 29, Ink, Color.White, size = 19, weight = FontWeight.Bold) { acts.plan(tip.plan) }
    Row(Modifier.fillMaxWidth().height(56.dp).border(2.5.dp, Ink, RoundedCornerShape(28.dp)).padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Line(q, { q = it }, if (a == null) "Frag etwas" else "Weiterfragen", Ink, Ink.copy(alpha = .7f), 18, Modifier.weight(1f), onDone = send)
        AskButton(q, waiting, acts, 44, 22, Ink, Color.White, 24, send)
    }
    if (a == null && !waiting) d.starters.take(3).forEach { s -> T(s, 17, modifier = Modifier.tile(Color.White.copy(alpha = .7f), 24, s) { acts.ask(s) }.padding(horizontal = 18.dp, vertical = 11.dp)) }
}

// ---------- Essen eintragen ----------

@Composable
private fun DrFood(d: Dash, acts: Acts) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var sel by rememberSaveable { mutableIntStateOf(0) }
    val items = d.basket.items
    OnFoodStep(d) { more -> sel = items.lastIndex; adding = more }
    d.hand?.let { h -> CompositionLocalProvider(LocalRad provides STYLE) { HandPage(h, d, acts) }; return }
    val show = adding || items.isEmpty()
    BackHandler(enabled = adding && items.isNotEmpty()) { adding = false }
    if (show) DrPlus(d, acts, onDone = { adding = false; sel = items.size }, onClose = { if (items.isEmpty()) acts.back() else adding = false })
    else {
        val i = sel.coerceIn(0, items.size - 1)
        val a = remember(items[i]) { Amounts(items[i].food) }; val m = rememberMeasures(d, i, a)
        // bei großer Schrift kleiner, damit die Maße (Scheibe, Portion) über dem Rad Platz haben
        val big = LocalDensity.current.fontScale > 1.2f
        Frame(Sand, wheel = {
            Column {
                // fest über dem Rad: beim Scrollen verschwand die Summe halb dahinter
                if (!d.simple) T("Zusammen ${n0(d.basket.kcal)}, ${d.afterText}", 17, weight = FontWeight.Bold, align = TextAlign.Center, lines = 1, modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).fillMaxWidth().tile(Color.White, 24).padding(vertical = 11.dp, horizontal = 10.dp))
                Dial(a.count, a.step, i, { n -> acts.basket(d.basket.replace(i, a.with(n))) }, acts.saveBasket)
            }
        }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MealTitle(d, HealthConnectManager.mealName(d.meal), 23, Ink, Ink.copy(alpha = .75f), Modifier.weight(1f).tile(Color.Transparent, 10, "Mahlzeit und Uhrzeit ändern", acts.basketDetails).padding(vertical = 6.dp))
                IconBox(Icons.Rounded.Close, "Schließen", 44, 22, Color.Transparent, Ink, 30, onClick = acts.back)
            }
            if (d.forDay != d.today) EntryDayRow(WHEEL_SKIN, d, acts)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEachIndexed { n, it ->
                    val x = remember(it) { Amounts(it.food) }
                    Column(Modifier.size(112.dp, 118.dp).tile(if (n == i) Yellow else Color.White, 30, x.base) { sel = n }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Dish(it.food.name, 62); T(x.text, 15.5, weight = FontWeight.Bold, lines = 1) }
                }
                Column(Modifier.size(84.dp, 118.dp).border(2.5.dp, Ink, RoundedCornerShape(30.dp)).tile(Color.Transparent, 30, "Noch etwas dazu") { adding = true }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(Icons.Rounded.Add, 32); T("mehr", 15.5) }
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                T(a.base, 23, weight = FontWeight.Bold, lines = 2, align = TextAlign.Center)
                Row(verticalAlignment = Alignment.Bottom) {
                    val (v, u) = a.text.substringBefore(' ') to a.text.substringAfter(' ')
                    Big(v, if (big) 70 else 108, modifier = Modifier.weight(1f, fill = false), tight = -0.05); T(u, if (u.length > 3) 26 else if (big) 30 else 42, weight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 6.dp, bottom = if (big) 8.dp else 14.dp))
                }
                T(listOf(if (m.note.isEmpty()) m.hint else "", d.kcal(items[i].food.kcal), if (d.simple) "" else "${n0(items[i].food.proteinG)} g Eiweiß", if (m.note.isEmpty()) "" else "geschätzt").filter { it.isNotEmpty() }.joinToString(", "), 19, align = TextAlign.Center)
                Row {
                    val word = @Composable { t: String, label: String, go: () -> Unit -> T(t, 16, Ink.copy(alpha = .75f), modifier = Modifier.tile(Color.Transparent, 12, label, go).padding(horizontal = 14.dp, vertical = if (big) 3.dp else 8.dp)) }
                    editValues(d, acts, i, a, m)?.let { word("Werte ändern", "Werte je 100 g ändern", it) }
                    word("entfernen", "${a.base} entfernen") { acts.basket(d.basket.removeAt(i)) }
                }
            }
            MeasureRow(WHEEL_SKIN, m, brief = true) { acts.basket(d.basket.replace(i, it)) }
        }
    }
}

@Composable
private fun DrPlus(d: Dash, acts: Acts, onDone: () -> Unit, onClose: () -> Unit) {
    var way by rememberSaveable { mutableIntStateOf(2) }
    var q by rememberSaveable { mutableStateOf(d.typed ?: "") }
    val focus = remember { FocusRequester() }; val keys = LocalFocusManager.current
    val run = { n: Int -> when (n) { 0 -> { focus.requestFocus(); Unit }; 1 -> acts.camera(); 2 -> acts.speak(); 3 -> acts.scan(); else -> acts.recipes() } }
    val pick = { t: FoodTemplate -> acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); q = ""; keys.clearFocus(); onDone() }
    val send = { if (q.isNotBlank()) { acts.search(q); q = ""; keys.clearFocus(); onDone() } }
    Frame(Sand, 11, wheel = { if (q.isBlank() && WindowInsets.ime.getBottom(LocalDensity.current) == 0) Wheel(WAYS, way, { way = it }, WAYS[way].icon, WAYS[way].label, { run(way) }, onTap = { way = it; run(it) }) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { MealTitle(d, HealthConnectManager.mealName(d.meal), 23, Ink, Ink.copy(alpha = .75f), Modifier.weight(1f)); IconBox(Icons.Rounded.Close, "Schließen", 44, 22, Color.Transparent, Ink, 30, onClick = onClose) }
        if (q.isBlank()) EntryDayRow(WHEEL_SKIN, d, acts)
        FindField(WHEEL_SKIN, q, { q = it }, focus, send)
        if (q.isNotBlank()) { FindHits(WHEEL_SKIN, q, d, acts, { q = "" }, send, pick); return@Frame }
        MoreWays(WHEEL_SKIN, d, acts)
        val list = d.often
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(if (list.isEmpty()) "Dreh am Rad, wie du es eintragen willst" else "Oft bei dir", 18, modifier = Modifier.weight(1f))
            if (list.isNotEmpty()) T("alle ›", 17, modifier = Modifier.tile(Color.Transparent, 10, "Alle Gerichte", acts.allDishes).padding(8.dp))
        }
        list.take(8).forEach { t ->
            Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).tile(Color.White, 26, "${t.name} dazulegen") { pick(t) }.padding(horizontal = 14.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Dish(t.name, 46)
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { T(t.name, 19, weight = FontWeight.Bold, lines = 2); if (!d.simple) T(d.kcal(t.kcal), 15.5, lines = 1) }
                Box(Modifier.size(42.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 26, Color.White) }
            }
        }
    }
}
