package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.coach.Coach
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.Planner
import de.healthbuddy.app.sport.Sport
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt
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
            page.startsWith("day") -> KrDays(d, acts, dateIn(page) ?: d.today)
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
    BackHandler(enabled = at != start || edit) { if (edit) edit = false else pick = if (at == Area.STATS) Area.BODY else start }
    val boards = remember(d.boards) { Boards.fromText(d.boards) }
    val board = boards.of(at)
    if (edit) { KrEdit(at, board, d, onChange = { acts.boards(boards.with(at, it).toText()) }) { edit = false }; return }
    val tape = at == Area.BODY || at == Area.STATS
    val sel = turns.indexOf(if (at == Area.STATS) Area.BODY else at).coerceAtLeast(0)
    RadFrame(at.tint, at, head = {
        HeadTitle(at.label)
        if (at != Area.STATS) HeadButton(Icons.Rounded.CalendarMonth, "Vortage") { acts.open(if (at == Area.CYCLE) "cyclecal" else "day:${d.today.minusDays(1)}") }
        HeadButton(Icons.Rounded.DashboardCustomize, "Umbauen") { edit = true }
        if (at == Area.STATS) HeadButton(Icons.Rounded.Close, "Schließen") { if (start == Area.STATS) acts.back() else pick = Area.BODY } else HeadButton(Icons.Rounded.Menu, "Menü", acts.menu)
    }, wheel = { bg ->
        Wheel(
            turns.map { Spoke(it.label, it.icon, it.color, value = it.value(d)) }, sel, { pick = turns[it] },
            if (tape) Icons.Rounded.Straighten else Icons.Rounded.Add, when { tape -> "Messen"; at == Area.SPORT -> "Training eintragen"; at == Area.MOOD -> "Stimmung eintragen"; at == Area.CYCLE -> "Zyklus eintragen"; else -> "Essen eintragen" },
            { when { tape -> acts.open("measure"); at == Area.SPORT -> acts.addSport(null, null); at == Area.MOOD -> acts.open("moodadd"); at == Area.CYCLE -> acts.open("cycleadd"); else -> acts.eat(HealthConnectManager.guessMealType(d.now.hour)) } },
            onLong = { acts.open("day:${d.today}") }, look = RAD_WHEEL, ground = bg,
        )
    }) {
        NoticeStrip(d, Color.White, Ink, 22)
        if (at == Area.COACH) Answer(d, acts)
        if (at == Area.MOOD) LowHint(d, acts)
        val tiles = board.tiles.filter { it.kind.fits(d) }
        if (tiles.isEmpty()) Box(Modifier.fillMaxWidth().height(cell().dp)) { Kachel(Color.White, Icons.Rounded.DashboardCustomize, "Noch keine Kacheln", sub = "Tippe hier und hol dir welche vom Rad.", subLines = 2, onClick = { edit = true }) }
        BrickGrid(Board(tiles)) { BrickBody(it, at, d, acts) { a -> pick = a } }
    }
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

/** Inhalt einer Kachel; [go] dreht das Rad zu einem anderen Bereich. */
@Composable
internal fun BrickBody(t: Tile<Brick>, at: Area, d: Dash, acts: Acts, go: (Area) -> Unit) {
    val k = t.kind; val tall = t.h > 1; val wide = t.w == 2; val large = tall && wide
    val c = k.color; val ic = k.icon
    val meal = HealthConnectManager.guessMealType(d.now.hour)
    when (k) {
        Brick.FREE -> {
            val title = when { d.simple -> "Dein Tag"; d.gain && d.left > 0 -> "Noch bis zum Ziel"; d.left >= 0 -> "Noch frei"; d.gain -> "Über dem Ziel"; else -> "Über Plan" }
            Kachel(c, ic, title, d.leftBig, if (d.simple) d.leftWord else if (wide) "kcal von ${n0(d.budget)}" else "kcal", big = if (large) 58 else if (tall) 42 else 31, onClick = acts.todayInfo, end = {
                if (large) Row(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp)) { d.foods.sortedBy { it.time }.takeLast(3).forEach { f -> Dish(f.name, 50, Modifier.tile(Color.Transparent, 12, f.name) { acts.editFood(f) }) } }
                if (tall) TileButton(if (wide) "${mealShort(meal)} eintragen" else mealShort(meal), Icons.Rounded.Add, modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).then(if (wide) Modifier else Modifier.fillMaxWidth())) { acts.eat(meal) }
                else if (wide) Plus("Essen eintragen", Modifier.align(Alignment.CenterEnd).padding(end = 14.dp), 46) { acts.eat(meal) }
            })
        }
        Brick.MEALS -> Kachel(c, ic, k.label, if (tall) "" else if (d.simple) "${d.foods.size}" else n0(d.eaten), if (tall) "" else if (d.simple) "Einträge" else "kcal gegessen", onClick = { acts.open("day:${d.today}") }) {
            if (tall) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                listOf(1 to "Früh", 2 to "Mittag", 3 to "Abend", 4 to "Snacks").forEach { (m, name) ->
                    val l = d.foods.filter { it.mealType == m || (m == 4 && it.mealType == 0) }
                    Row(Modifier.fillMaxWidth().height(36.dp).tile(Color.Transparent, 8, if (l.isEmpty()) "$name eintragen" else name) { if (l.isEmpty()) acts.eat(m) else acts.open("day:${d.today}") }, verticalAlignment = Alignment.CenterVertically) {
                        if (l.isEmpty()) Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(24.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 18, Color.White) } } else Dish(l.maxBy { it.kcal }.name, 30)
                        T(name, 15.5, modifier = Modifier.weight(1f).padding(start = 8.dp), lines = 1); if (l.isNotEmpty()) T(if (d.simple) "✓" else n0(l.sumOf { it.kcal }), 15.5, weight = FontWeight.Bold)
                    }
                }
            }
        }
        Brick.PLANNED -> Planned(t, d, acts)
        Brick.PROTEIN -> Kachel(c, ic, k.label, if (d.simple) (if (d.proteinShare >= .95f) "genug" else "noch offen") else "${n0(d.protein)} g", if (d.simple) "für heute" else "von ${d.proteinGoal} g", bars = if (d.simple) emptyList() else d.last7.map { d.proteinOn(it) }, big = if (tall) 42 else 31, onClick = { acts.classic("protein") }) {
            if (tall) { Filler(); RadGauge(d.proteinShare, Apricot); if (!d.simple) T(if (d.proteinLeft >= 1) "noch ${n0(d.proteinLeft)} g" else "geschafft", 14.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp)) }
        }
        Brick.WATER -> Kachel(c, ic, k.label, liters(d.waterMl), "von ${liters(d.waterGoal)}", big = if (tall) 42 else 31, onClick = acts.waterInfo, end = { Plus("250 ml Wasser dazu", Modifier.align(Alignment.BottomEnd).padding(11.dp)) { acts.water(250) } }) {
            if (tall) { Box(Modifier.height(10.dp)); RadGauge(d.waterMl / d.waterGoal.coerceAtLeast(1).toFloat(), Color(0xFF3B8EEA)) }
        }
        Brick.SHOP -> {
            val list = remember(d.plan, d.recipes, d.today) { Planner.shopping(d.plan, d.today, d.recipes) }
            val open = list.filter { it.key !in d.plan.bought }
            val days = (0L..6L).count { n -> d.plan.dinner(d.today.plusDays(n))?.let { !it.done && it.food != null } == true }
            Kachel(c, ic, k.label, if (list.isEmpty()) "leer" else if (open.isEmpty()) "alles da" else "${open.size} offen", if (list.isEmpty()) "Abende planen" else if (days == 0) "auf der Liste" else if (days == 1) "für 1 Abend" else "für $days Abende", onClick = { acts.open("shop") }) {
                if (tall) Lines(open.take(if (wide) 4 else 3).map { it.name to if (wide) it.amount else "" })
            }
        }
        Brick.FRIDGE -> Kachel(c, ic, k.label, "Was geht?", "Foto machen", big = 25, onClick = acts.fridge) { if (tall) Mark(ic) }
        Brick.IDEAS -> Kachel(c, ic, k.label, if (d.ideas.isEmpty()) "Ideen" else if (d.ideas.size == 1) "1 Idee" else "${d.ideas.size} Ideen", d.ideas.firstOrNull()?.template?.name ?: "ansehen", big = 27, onClick = acts.ideas) {
            if (tall) Lines(d.ideas.drop(1).take(3).map { it.template.name to if (wide) d.kcal(it.template.kcal) else "" })
        }
        Brick.WEEK -> { val v = d.last7.map { d.eatenOn(it) }
            Kachel(c, ic, k.label, if (d.simple) "${v.count { it > 0 }} Tage" else d.avgOf { d.eatenOn(it) }?.let { n0(it) } ?: "–", if (d.simple) "mit Einträgen" else "kcal im Schnitt", bars = if (d.simple || tall) emptyList() else v, onClick = { acts.classic("week") }) { if (tall && !d.simple) WeekBars(d, v, wide, Apricot) }
        }
        Brick.RECIPES -> Kachel(c, ic, k.label, if (d.recipes.isEmpty()) "Neues" else "${d.recipes.size}", if (d.recipes.isEmpty()) "Rezept anlegen" else if (d.recipes.size == 1) "eigenes Rezept" else "eigene Rezepte", onClick = acts.recipes) { if (tall) Lines(d.recipes.take(3).map { it.name to "" }) }
        Brick.PRODUCTS -> Kachel(c, ic, k.label, "${d.ownFoods.size}", "gemerkt", onClick = acts.ownFoods) { if (tall) Lines(d.ownFoods.take(3).map { it.name to "" }) }
        Brick.FASTING -> Kachel(c, ic, k.label, d.fasting?.let { "${it.clock} h" } ?: "Timer", d.fasting?.let { if (it.done) "geschafft" else "von ${it.goalHours} h" } ?: "ansehen", onClick = { acts.classic("fasting") }) { if (tall) d.fasting?.let { Filler(); RadGauge(it.progress) } }

        Brick.SPORT -> {
            val now = d.sportOn(d.today); val min = now.sumOf { it.minutes }; val w = now.maxByOrNull { it.minutes }; val last = w ?: d.lastTraining
            val open = { if (at != Area.SPORT) go(Area.SPORT) else if (last != null) acts.session(last) else acts.classic("sport") }
            if (min > 0 || !tall || last == null) Kachel(c, w?.let { workoutIcon(it.type) } ?: ic, if (at == Area.SPORT) "Heute" else k.label, "$min min", w?.type ?: "heute noch nichts", bars = if (tall) emptyList() else d.sportWeek(), big = if (tall) 42 else 31, onClick = open) { if (tall && w != null) Facts(w) }
            else Kachel(c, workoutIcon(last.type), "Zuletzt", "${last.minutes} min", "${last.type}, ${dayShort(last.start.toLocalDate(), d.today)}", big = 42, onClick = open) { Facts(last) }
        }
        Brick.SPORTWEEK -> { val v = d.sportWeek(); val n = d.last7.sumOf { d.sportOn(it).size }
            Kachel(c, ic, k.label, "${n0(v.sum())} min", if (n == 1) "1 Einheit" else "$n Einheiten", bars = if (tall) emptyList() else v, onClick = { acts.classic("sport") }) { if (tall) WeekBars(d, v, wide, Mint) }
        }
        Brick.STRENGTH -> Kachel(c, ic, k.label, "${d.strengthDone} von ${d.strengthGoal}", if (d.strengthDone >= d.strengthGoal) "Ziel erreicht" else "diese Woche", onClick = { acts.classic("sport") }) {
            if (tall) { Filler(); RadGauge(d.enduranceMin / d.enduranceGoal.coerceAtLeast(1).toFloat()); T("${d.enduranceMin} von ${d.enduranceGoal} min Ausdauer", 14.5, weight = FontWeight.Medium, lines = 2, modifier = Modifier.padding(top = 5.dp)) }
        }
        Brick.TRAININGS -> { val l = d.allSport
            Kachel(c, ic, k.label, if (large && l.isNotEmpty()) "" else "${l.size}", if (large && l.isNotEmpty()) "" else "in 12 Wochen", onClick = { acts.open("trainings") }) {
                if (large && l.isNotEmpty()) Column(Modifier.fillMaxSize().padding(top = if (l.size > 2) 0.dp else 8.dp), verticalArrangement = if (l.size > 2) Arrangement.SpaceEvenly else Arrangement.spacedBy(10.dp)) { l.take(3).forEach { w ->
                    Row(Modifier.fillMaxWidth().tile(Color.Transparent, 10, "${w.type} ansehen") { acts.session(w) }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).tile(Mint, 14), contentAlignment = Alignment.Center) { Ic(workoutIcon(w.type), 23) }
                        Column(Modifier.weight(1f).padding(start = 11.dp)) { T(w.type, 16, weight = FontWeight.Bold, lines = 1, line = 19); T(w.facts(), 13.5, Dim, FontWeight.Medium, lines = 1, line = 17) }
                        T(dayShort(w.start.toLocalDate(), d.today), 14.5, lines = 1)
                    }
                } }
                else if (tall) Lines(l.take(3).map { it.type to "" })
            }
        }
        Brick.NEXT -> { val p = (0L..6L).firstNotNullOfOrNull { openSport(d, d.today.plusDays(it)) }
            Kachel(c, p?.let { sportIcon(it.sport) } ?: ic, k.label, p?.let { "${dayName(it.date, d.today).let { n -> if (n == "Heute" || n == "Morgen" || wide) n else it.date.short }} ${clock(it.at)}" } ?: "offen", p?.let { "${sportName(it.sport)}, ${it.minutes} min" } ?: "Sport einplanen", big = 27, onClick = { acts.open("plansport") }) {
                if (tall && p != null && p.date == d.today) { Filler(); TileButton("Erledigt", Icons.Rounded.Check) { acts.addSport(sportOf(p.sport), p.minutes) } } else if (tall) Mark(ic)
            }
        }
        Brick.STEPS -> Kachel(c, ic, k.label, n0(d.steps.toDouble()), "von ${n0(d.stepGoal.toDouble())}", bars = if (wide && !tall) d.last7.map { d.stepsOn(it).toDouble() } else emptyList(), big = if (tall) 38 else 31, onClick = acts.stepsInfo) { if (tall) WeekBars(d, d.last7.map { d.stepsOn(it).toDouble() }, wide, Mint) }
        Brick.ACTIVE -> Kachel(c, ic, k.label, if (d.simple) (if (d.activeKcal >= d.activeGoal) "geschafft" else "läuft") else "${n0(d.activeKcal)} kcal", if (d.simple) "Bewegung heute" else "von ${n0(d.activeGoal.toDouble())}", big = 29, onClick = { acts.classic("sport") }) { if (tall) { Filler(); RadGauge((d.activeKcal / d.activeGoal.coerceAtLeast(1)).toFloat(), Mint) } }
        Brick.RECOVERY -> Kachel(c, ic, k.label, d.recovery ?: "–", d.recoveryHint ?: "braucht Schlaf", big = if (tall) 38 else 31, onClick = { acts.classic("recovery") }) { if (tall) Mark(ic) }

        Brick.SLEEP -> { val v = d.last7.map { d.sleepOn(it)?.toDouble() ?: 0.0 }
            Kachel(c, ic, if (wide || at == Area.SLEEP) "Letzte Nacht" else k.label, d.sleepMin?.let { "${hm(it.toInt())} h" } ?: "–", d.sleepVs?.first?.replace("unter deinem Schnitt", "weniger")?.replace("über deinem Schnitt", "mehr") ?: if (d.sleepMin == null) "noch keine Daten" else "gemessen", bars = if (tall) emptyList() else v, big = if (tall) 38 else 31, onClick = { if (at != Area.SLEEP) go(Area.SLEEP) else acts.classic("sleep") }) { if (tall) WeekBars(d, v, wide, Ink) }
        }
        Brick.HYPNO -> { val n = d.sleep?.night
            Kachel(c, ic, k.label, "", n?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "Sobald deine Uhr eine Nacht gemessen hat, siehst du hier die Schlafphasen.", subLines = 3, onClick = { acts.classic("sleep") }) {
                if (n != null && n.hasStages && tall) {
                    val cols = listOf(Apricot, Sky, Color(0xFFD9CFFF), Color(0xFF5B3FD0))
                    Hypno(n.stages, cols, Modifier.padding(top = 8.dp).fillMaxWidth().weight(1f))
                    if (wide) Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) { listOf("wach", "REM", "leicht", "tief").forEachIndexed { i, x -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(11.dp).clip(RoundedCornerShape(4.dp)).background(cols[i])); T(x, 13.5, Dim, FontWeight.Medium, Modifier.padding(start = 5.dp), lines = 1) } } }
                }
            }
        }
        Brick.DEEP, Brick.REM -> { val m = d.sleep?.night?.takeIf { it.hasStages }?.let { n -> StageSum.of(n)[if (k == Brick.DEEP) 0 else 1].second }
            Kachel(c, ic, k.label, m?.let { "${hm(it)} h" } ?: "–", m?.let { x -> d.sleepMin?.let { "${n0(x * 100.0 / it.coerceAtLeast(1))} % der Nacht" } } ?: "von der Uhr", onClick = { acts.classic("sleep") }) { if (tall) Mark(ic) }
        }
        Brick.BED -> Kachel(c, ic, k.label, clock(d.plan.bedMin), if (d.bedReminder) "Erinnerung ${d.reminderAt}" else "Erinnerung aus", onClick = { acts.open("bed") }, end = {
            IconBox(if (d.bedReminder) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff, if (d.bedReminder) "Erinnerung ausschalten" else "Erinnerung einschalten", 42, 21, if (d.bedReminder) Ink else Ink.copy(alpha = .12f), if (d.bedReminder) Color.White else Ink, 23, Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp)) { acts.bedReminder(!d.bedReminder) }
        }) { if (tall) { Filler(); T("Aufstehen ${clock(d.plan.wakeMin)}", 15) } }
        Brick.PULSE -> { val n = d.sleep?.night; Kachel(c, ic, k.label, n?.restingHr?.toString() ?: "–", n?.hrvMs?.let { "HRV ${n0(it)} ms" } ?: "in der Nacht", onClick = { acts.classic("sleep") }) { if (tall) Mark(ic) } }
        Brick.NIGHTS -> { val l = d.nights.filter { it.date != d.today }.sortedByDescending { it.date }
            Kachel(c, ic, k.label, if (large && l.isNotEmpty()) "" else "${d.nights.size}", if (large && l.isNotEmpty()) "" else "Nächte gemessen", onClick = { acts.open("nights") }) {
                if (large && l.isNotEmpty()) Column(Modifier.fillMaxSize().padding(top = if (l.size > 2) 0.dp else 8.dp), verticalArrangement = if (l.size > 2) Arrangement.SpaceEvenly else Arrangement.spacedBy(10.dp)) { l.take(4).forEach { n -> Row(Modifier.fillMaxWidth().tile(Color.Transparent, 8, "Nacht ansehen") { acts.open("nights:${n.date}") }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(dayShort(n.date, d.today), 15, modifier = Modifier.width(86.dp), lines = 1); RadGauge(n.asleepMin / 600f, Lavender, Modifier.weight(1f)); T("${hm(n.asleepMin)} h", 15.5, weight = FontWeight.Bold, modifier = Modifier.width(64.dp), align = TextAlign.End, lines = 1)
                } } }
                else if (tall) Lines(l.take(3).map { dayShort(it.date, d.today) to hm(it.asleepMin) })
            }
        }

        Brick.DAY -> { val tip = d.planTip(); val a = d.lastAnswer()
            Kachel(c, ic, k.label, onClick = { acts.classic("coach") }) {
                T(tip?.head ?: d.recoveryHint?.replaceFirstChar { it.uppercase() } ?: if (a == null) "Was willst du wissen?" else "Frag weiter", if (wide) 25 else 20, weight = FontWeight.Bold, lines = 2, modifier = Modifier.padding(top = 3.dp))
                if (tall) T(tip?.why ?: d.nextSport() ?: "Ich kenne deine Werte und nenne meine Quellen.", 15, weight = FontWeight.Medium, lines = 3, line = 19, modifier = Modifier.padding(top = 4.dp))
                if (large) { Filler(); if (tip != null) TileButton(tip.button, Icons.Rounded.Event) { acts.plan(tip.plan) } else TileButton("Woche planen", Icons.Rounded.Event) { acts.open("plan") } }
            }
        }
        Brick.STEP -> Kachel(c, ic, k.label, onClick = if (d.stepDone) acts.otherStep else acts.stepDone) {
            T(if (d.stepDone) "Geschafft!" else d.step.ifEmpty { "Iss heute in Ruhe." }, if (wide || tall) 18 else 15, weight = FontWeight.Bold, lines = if (tall) 5 else if (wide) 2 else 3, line = if (wide || tall) 22 else 17.5, modifier = Modifier.padding(top = 2.dp, end = if (wide && !tall) 50.dp else 0.dp))
            if (tall) { Filler(); if (!d.stepDone) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TileButton("Geschafft", Icons.Rounded.Check, onClick = acts.stepDone); if (wide) TileButton("Etwas anderes", null, Ink.copy(alpha = .08f), Ink, onClick = acts.otherStep) } }
        }
        Brick.STREAK -> Kachel(c, ic, k.label, if (d.streak == 1) "1 Tag" else "${d.streak} Tage", if (d.jokers == 1) "1 Joker" else if (d.jokers > 0) "${d.jokers} Joker" else "in Folge", onClick = acts.streakInfo) { if (tall) Mark(ic) }
        Brick.MEDAL -> Kachel(c, ic, k.label, d.medal?.first ?: "–", d.medal?.second ?: "braucht ein Ziel", big = 25, onClick = acts.medalInfo) { if (tall) Mark(ic) }
        Brick.ASK -> Ask(t, d, acts)
        Brick.KNOW -> Kachel(c, ic, k.label, "Mit Quellen", "alle Antworten", big = 24, onClick = { acts.classic("coach") }) { if (tall) Mark(ic) }
        Brick.DAYS -> Kachel(c, if (wide) null else ic, if (wide) "" else k.label, onClick = { acts.open("day:${d.today.minusDays(1)}") }, sub = if (wide) "" else "28 Tage ansehen", value = if (wide) "" else "Vortage", big = 27, end = if (wide) { { SevenDays(d, acts) } } else null)
        Brick.COSTS -> Kachel(c, ic, k.label, d.costs?.let { String.format(java.util.Locale.GERMANY, "%.2f $", it.monthUsd) } ?: "–", "diesen Monat", onClick = { acts.tab(3, "ai") }) { if (tall) d.costs?.let { Filler(); RadGauge(it.monthShare.toFloat()) } }

        else -> if (k.isMind) MindBrick(t, d, acts) else BodyBrick(t, at, d, acts, go)
    }
}

@Composable private fun ColumnScope.Filler() = Box(Modifier.weight(1f))
@Composable private fun ColumnScope.Mark(icon: ImageVector) = Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomEnd) { Ic(icon, 58, Ink.copy(alpha = .14f)) }
@Composable private fun ColumnScope.Lines(list: List<Pair<String, String>>) = Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Bottom) { list.forEach { (a, b) -> Row(Modifier.padding(top = 3.dp)) { T(a, 14.5, weight = FontWeight.Medium, lines = 1, modifier = Modifier.weight(1f)); if (b.isNotEmpty()) T(b, 14.5, lines = 1) } } }
@Composable private fun Facts(w: Workout) = Column(Modifier.padding(top = 8.dp)) { listOfNotNull(w.kcal?.let { "${n0(it.toDouble())} kcal" }, w.distanceKm?.let { "${n1(it)} km" }, w.avgHr?.let { "Puls $it" }).forEach { T(it, 15, lines = 1, line = 20) } }
@Composable private fun Plus(label: String, modifier: Modifier, size: Int = 40, onClick: () -> Unit) = IconBox(Icons.Rounded.Add, label, size, size / 2, Ink, Color.White, 24, modifier, onClick)

/** Sieben Balken im Rest einer hohen Kachel. */
@Composable
private fun ColumnScope.WeekBars(d: Dash, v: List<Double>, labels: Boolean, color: Color) {
    val max = v.max().coerceAtLeast(1e-6)
    Row(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        v.forEachIndexed { i, x -> Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { Box(Modifier.fillMaxWidth().fillMaxHeight((x / max).toFloat().coerceIn(.04f, 1f)).clip(RoundedCornerShape(7.dp)).background(if (i == v.lastIndex) Ink else if (color == Ink) Ink.copy(alpha = .28f) else color)) }
            if (labels) T(d.last7[i].short, 13, lines = 1, line = 16)
        } }
    }
}

/** Die letzten sieben Tage: Essen als Balken bis zum Tagesziel, darunter der Sport. */
@Composable
private fun SevenDays(d: Dash, acts: Acts) = Row(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 7.dp)) {
    d.last7.forEach { day ->
        val e = d.eatenOn(day); val sport = d.sportOn(day).maxByOrNull { it.minutes }
        Column(Modifier.weight(1f).fillMaxHeight().tile(Color.Transparent, 12, longDay(day)) { acts.open("day:$day") }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            T(day.short, 14, if (day == d.today) Ink else Dim, if (day == d.today) FontWeight.Bold else FontWeight.SemiBold, lines = 1, line = 17)
            Box(Modifier.size(12.dp, 32.dp).clip(CircleShape).background(Ink.copy(alpha = .1f)), contentAlignment = Alignment.BottomCenter) { if (e > 0) Box(Modifier.fillMaxWidth().fillMaxHeight((e / d.budgetOn(day).coerceAtLeast(1.0)).toFloat().coerceIn(.15f, 1f)).clip(CircleShape).background(Apricot)) }
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { if (sport != null) Ic(workoutIcon(sport.type), 21, label = sport.type) else Box(Modifier.size(4.dp).clip(CircleShape).background(Ink.copy(alpha = .22f))) }
        }
    }
}

/** Geplantes Abendessen: so gegessen, doch anders oder neu vorschlagen lassen. */
@Composable
private fun Planned(t: Tile<Brick>, d: Dash, acts: Acts) {
    var shift by rememberSaveable { mutableIntStateOf(0) }
    val now = d.plan.dinner(d.today); val eaten = now?.done == true || d.foods.any { it.mealType == MealType.MEAL_TYPE_DINNER }
    val next = if (now != null && !now.done) now else if (eaten) d.plan.dinner(d.today.plusDays(1))?.takeIf { !it.done } else null
    val tall = t.h > 1; val wide = t.w == 2; val tonight = next != null && next.date == d.today; val plan = { acts.open("plan") }
    val food = next?.food
    if (food == null) Kachel(Color.White, t.kind.icon, if (eaten) "Morgen Abend" else "Heute Abend", if (wide) "Noch nichts geplant" else "offen", if (tall && wide) "Ich schlage dir Gerichte vor, die du kennst und die zu deinem Ziel passen." else "Abend planen", big = 25, subLines = 3, onClick = plan) {
        if (tall) { Filler(); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TileButton("Vorschlagen", if (wide) Icons.Rounded.AutoAwesome else null, Apricot, Ink) { acts.plan(suggest(d, false, shift)); shift++ }; if (wide) TileButton("Aussuchen", null, Ink.copy(alpha = .07f), Ink, onClick = plan) } }
    } else Kachel(Color.White, t.kind.icon, if (tonight) (if (wide) "Geplant für heute Abend" else "Heute Abend") else if (wide) "Geplant für morgen Abend" else "Morgen Abend", onClick = plan, end = { if (wide || tall) Dish(food.name, if (wide && tall) 92 else 62, Modifier.align(if (wide) Alignment.TopEnd else Alignment.BottomEnd).padding(if (wide) 8.dp else 4.dp)) }) {
        T(food.name, if (wide && tall) 23 else if (tall) 19 else 16, weight = FontWeight.Bold, lines = 2, line = if (wide && tall) 27 else if (tall) 22 else 19, modifier = Modifier.padding(top = 3.dp, end = if (wide) (if (tall) 88 else 60).dp else 0.dp))
        if (tall && !d.simple) T("${n0(food.kcal)} kcal, ${n0(food.proteinG)} g Eiweiß", 14.5, weight = FontWeight.Medium, lines = 2, line = 18, modifier = Modifier.padding(end = if (wide) 80.dp else 0.dp))
        if (tall && wide) { Filler(); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tonight) { TileButton("So gegessen", Icons.Rounded.Check, Apricot, Ink) { acts.eatPlanned(next) }; TileButton("Doch anders", null, Ink.copy(alpha = .07f), Ink) { acts.open("other") } } else TileButton("Ändern", null, Ink.copy(alpha = .07f), Ink, onClick = plan)
        } }
    }
}

@Composable
private fun Ask(t: Tile<Brick>, d: Dash, acts: Acts) {
    var q by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank()) { acts.ask(q); q = "" } }
    if (t.w == 1) Kachel(t.kind.color, t.kind.icon, t.kind.label, "Coach", "kennt deine Werte", big = 27, onClick = { acts.classic("coach") })
    else Kachel(t.kind.color, t.kind.icon, t.kind.label) {
        Row(Modifier.padding(top = 5.dp).fillMaxWidth().height(44.dp).tile(Area.COACH.tint, 22).padding(start = 15.dp, end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, d.starters.firstOrNull() ?: "Wie esse ich mehr Eiweiß?", Ink, Dim, 16, Modifier.weight(1f), onDone = send); IconBox(Icons.AutoMirrored.Rounded.Send, "Fragen", 38, 19, Ink, Color.White, 20, onClick = send)
        }
        if (t.h > 1) Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) { d.starters.drop(1).take(2).forEach { s -> T("$s ›", 15, lines = 1, modifier = Modifier.fillMaxWidth().tile(Color.Transparent, 8, s) { acts.ask(s) }.padding(vertical = 5.dp)) } }
    }
}

// ---------- Umbauen ----------

@Composable
private fun KrEdit(area: Area, board: Board<Brick>, d: Dash, onChange: (Board<Brick>?) -> Unit, onDone: () -> Unit) {
    val now by rememberUpdatedState(board); val save by rememberUpdatedState(onChange)
    val before = rememberSaveable { board.toText() }
    var held by remember { mutableStateOf<Brick?>(null) }
    var pos by remember { mutableStateOf(Offset.Zero) }
    val rest = Brick.entries.filter { k -> k.fits(d) && board.tiles.none { it.kind == k } }.sortedBy { k -> if (area.start.tiles.any { it.kind == k }) 0 else 1 }
    var sel by rememberSaveable { mutableIntStateOf(0) }
    val at = sel.coerceIn(0, (rest.size - 1).coerceAtLeast(0))
    val scroll = rememberScrollState(); val scope = rememberCoroutineScope(); val haptic = LocalHapticFeedback.current; val dens = LocalDensity.current
    val unit = (74 * dens.fontScale.coerceIn(1f, 1.4f)).toInt()
    var view by remember { mutableIntStateOf(0) }
    val add = { if (rest.isNotEmpty()) { val k = rest[at]; save(now.put(area.start.tiles.firstOrNull { it.kind == k } ?: Tile(k))); scope.launch { delay(120); scroll.animateScrollTo(scroll.maxValue) } } }
    Column(Modifier.fillMaxSize().background(area.tint).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 8.dp, bottom = 8.dp).height(48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HeadTitle("Umbauen")
            if (board.toText() != before) HeadPill(Icons.Rounded.RestartAlt, "Zurück") { save(Board.parse(before, area.start, Brick.entries, 3)) }
            else if (board != area.start) HeadPill(Icons.Rounded.RestartAlt, "Anfang") { save(null) }
            HeadPill(null, "Fertig", dark = true, onClick = onDone)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().onSizeChanged { view = it.height }.verticalScroll(scroll).padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = (RAD_WHEEL.height + 4).dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth().height((board.rows * (unit + SPACE)).dp)) {
                    val col = (maxWidth - SPACE.dp) / 2
                    val stepX = with(dens) { (col + SPACE.dp).toPx() }; val stepY = with(dens) { (unit + SPACE).dp.toPx() }
                    // unter dem Rad ist kein Platz zum Ablegen: dort läuft das Brett beim Ziehen weiter
                    val hidden = with(dens) { (RAD_WHEEL.height - 20).dp.toPx() }; val pull = with(dens) { 7.dp.toPx() }
                    board.spots().forEach { s -> key(s.tile.kind) {
                        val k = s.tile.kind; val on = held == k
                        val home = IntOffset((stepX * s.col).roundToInt(), (stepY * s.row).roundToInt())
                        val place by animateIntOffsetAsState(home, label = "Platz")
                        val w = if (s.tile.w == 2) maxWidth else col; val h = (unit * s.tile.h + SPACE * (s.tile.h - 1)).dp
                        val size = with(dens) { Offset(w.toPx(), h.toPx()) }
                        val here by rememberUpdatedState(home); val dim by rememberUpdatedState(size)
                        Box(
                            Modifier.zIndex(if (on) 2f else 0f).offset { if (on) IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) else place }.size(w, h).rotate(if (on) 3f else if ((s.row + s.col) % 2 == 0) -.5f else .6f)
                                .pointerInput(k) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); held = k; pos = Offset(here.x.toFloat(), here.y.toFloat()) },
                                        onDragEnd = { held = null }, onDragCancel = { held = null },
                                    ) { ch, by ->
                                        ch.consume(); pos += by
                                        val top = pos.y - scroll.value
                                        if (top < 0) pos += Offset(0f, scroll.dispatchRawDelta(-pull)) else if (top + dim.y > view - hidden) pos += Offset(0f, scroll.dispatchRawDelta(pull))
                                        // liegt die Mitte über einer anderen Kachel, rückt die gezogene an deren Platz
                                        val c = pos + dim / 2f
                                        val x = (c.x / stepX).toInt().coerceIn(0, 1); val y = (c.y / stepY).toInt().coerceAtLeast(0)
                                        now.spots().firstOrNull { it.tile.kind != k && x in it.col until it.col + it.tile.w && y in it.row until it.row + it.tile.h }?.let { save(now.move(k, it.tile.kind)) }
                                    }
                                },
                        ) {
                            Column(Modifier.fillMaxSize().tile(k.color, 24, "${k.label}: Größe ändern") { save(now.resize(k, k.maxH)) }.then(if (on) Modifier.border(4.dp, Ink, RoundedCornerShape(24.dp)) else Modifier).padding(start = 42.dp, end = 36.dp, top = 9.dp)) {
                                T(k.label, 15.5, weight = FontWeight.Bold, lines = 2, line = 18.5); Ic(k.icon, 24, modifier = Modifier.padding(top = 3.dp))
                            }
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(topStart = 24.dp, bottomEnd = 18.dp)).background(Ink).clickable(onClickLabel = "${k.label} entfernen") { save(now.remove(k)) }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Remove, 21, Color.White, label = "${k.label} entfernen") }
                            Box(Modifier.align(Alignment.BottomEnd).padding(7.dp).size(30.dp).clip(CircleShape).background(Ink.copy(alpha = .1f)), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.OpenInFull, 17, modifier = Modifier.rotate(90f)) }
                        }
                    } }
                }
                T(if (rest.isEmpty()) "Alle Kacheln liegen schon hier. Tippen ändert die Größe, gedrückt halten verschiebt." else "Tippen ändert die Größe, gedrückt halten verschiebt. Mit Plus holst du die Kachel vom Rad dazu.", 15, weight = FontWeight.Medium, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp))
            }
            if (rest.isNotEmpty()) Box(Modifier.align(Alignment.BottomCenter)) {
                Wheel(rest.map { Spoke(it.short, it.icon, if (it.color == Color.White) WHITE_TURN[it.ordinal % WHITE_TURN.size] else it.color) }, at, { sel = it }, Icons.Rounded.Add, "${rest[at].label} dazuholen", add, loop = rest.size > 4, look = RAD_WHEEL, ground = area.tint)
            }
        }
    }
}
/** Weiße Kacheln bekommen auf dem Rad eine Farbe, sonst wäre die Hälfte des Rads weiß. */
private val WHITE_TURN = listOf(Sky, Sun, Rose, Mint, Lavender, Apricot, Aqua)
private val Brick.short: String get() = when (this) {
    Brick.IDEAS -> "Ideen"; Brick.PLANNED -> "Geplant"; Brick.TRAININGS -> "Trainings"; Brick.RATIO -> "Verhältnis"; Brick.LOST -> "Fett weg"; Brick.BUTTER -> "Butter"; Brick.CURVE -> "Kurve"; Brick.ASK -> "Fragen"; Brick.STEP -> "Schritt"
    Brick.KNOW -> "Antworten"; Brick.DAYS -> "Tage"; Brick.SPORTWEEK -> "7 Tage"; Brick.NIGHTS -> "Nächte"; Brick.FIGURE -> "Figur"; Brick.SIZES -> "Maße"; Brick.PRODUCTS -> "Produkte"; Brick.MOODWEEK -> "Woche"; Brick.GOODFOR -> "Tut gut"; Brick.HELP -> "Übungen"; Brick.CHECK -> "Check"; Brick.PRIVACY -> "Daten"; Brick.CYCWEIGHT -> "Wasser"; Brick.CYCLEN -> "Länge"; Brick.BEFORE -> "Davor"; else -> label
}

// ---------- Vortage ----------

@Composable
private fun KrDays(d: Dash, acts: Acts, start: LocalDate) {
    val list = d.pastDays
    var at by rememberSaveable { mutableIntStateOf(list.indexOf(start).let { if (it < 0) list.lastIndex else it }) }
    val i = at.coerceIn(list.indices); val day = list[i]
    LaunchedEffect(day, d.writes) { if (day != d.today) acts.needDay(day) }
    val turn = listOf(Area.ALL, Area.COACH, Area.BODY, Area.SPORT)
    val items = remember(d) { list.mapIndexed { n, t ->
        val sport = d.sportOn(t).maxByOrNull { it.minutes }; val e = d.eatenOn(t)
        Spoke("${t.short} ${t.dayOfMonth}.", sport?.let { workoutIcon(it.type) } ?: if (e > 0) Icons.Rounded.Restaurant else Icons.Rounded.Today, turn[n % 4].color, value = if (t == d.today) "heute" else if (d.simple || e < 1) "" else n0(e))
    } }
    RadFrame(turn[i % 4].tint, day, head = {
        HeadTitle(if (day == d.today) "Heute" else if (day == d.today.minusDays(1)) "Gestern" else "${dayName(day, d.today)}, ${day.dayOfMonth}.${day.monthValue}.")
        HeadButton(Icons.Rounded.Menu, "Menü", acts.menu); HeadButton(Icons.Rounded.Close, "Schließen", acts.back)
    }, wheel = { bg -> Wheel(items, i, { at = it }, Icons.AutoMirrored.Rounded.KeyboardReturn, "Zurück", acts.back, loop = false, look = RAD_WHEEL, ground = bg) }) {
        val e = d.eatenOn(day); val sport = d.sportOn(day); val sleep = d.sleepOn(day); val kg = d.kgOn(day); val ok = d.kcalOk(day)
        Pair2 {
            Box(Modifier.weight(1f)) { Kachel(Apricot, Icons.Rounded.Restaurant, "Gegessen", if (e < 1) "–" else if (d.simple) (if (ok == true) "passt" else "eingetragen") else n0(e), if (e < 1) "nichts eingetragen" else if (d.simple) "" else "von ${n0(d.budgetOn(day))} kcal", big = if (d.simple) 25 else 31, onClick = { if (day == d.today) acts.todayInfo() else acts.tab(1, null) }) }
            Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.EggAlt, "Eiweiß", if (e < 1) "–" else if (d.simple) (if (d.proteinOn(day) >= d.proteinGoal * .8) "gut" else "eher wenig") else "${n0(d.proteinOn(day))} g", if (d.simple) "" else "von ${d.proteinGoal} g", big = if (d.simple) 25 else 31, onClick = { acts.classic("protein") }) }
        }
        if (sport.isEmpty()) Pair2 { Kachel(Mint, Icons.Rounded.SelfImprovement, "Sport", "Ruhetag", "kein Training", onClick = { acts.open("trainings") }) }
        sport.forEach { w -> Pair2 { Kachel(Mint, workoutIcon(w.type), w.type, "${w.minutes} min", listOfNotNull("${clock(w.start.toLocalTime())} Uhr", w.kcal?.takeIf { !d.simple }?.let { "${n0(it.toDouble())} kcal" }, w.distanceKm?.let { "${n1(it)} km" }).joinToString(", "), onClick = { acts.session(w) }, end = { Ic(workoutIcon(w.type), 56, Ink.copy(alpha = .3f), Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) }) } }
        Pair2 {
            Box(Modifier.weight(1f)) { Kachel(Lavender, Icons.Rounded.Bedtime, "Schlaf", sleep?.let { "${hm(it)} h" } ?: "–", d.night(day)?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "nichts gemessen", onClick = { acts.open("nights:$day") }) }
            Box(Modifier.weight(1f)) { Kachel(if (kg != null) Rose else Color.White, Icons.Rounded.MonitorWeight, "Gewicht", kg?.let { "${n1(it)} kg" } ?: "–", if (kg == null) "nicht gewogen" else "an diesem Tag", onClick = { acts.open("body") }) }
        }
        Pair2 {
            val s = d.stepsOn(day)
            Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.AutoMirrored.Rounded.DirectionsWalk, "Schritte", if (s > 0) n0(s.toDouble()) else "–", "von ${n0(d.stepGoal.toDouble())}", onClick = acts.stepsInfo) }
            Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.CalendarMonth, "Verlauf", "Alle Tage", "auch ältere", big = 25, onClick = { acts.tab(1, null) }) }
        }
        DayMeals(RAD_SKIN, d, acts, day)
    }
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
    val planned = if (instead) d.plan.dinner(d.today)?.takeIf { !it.done } else null
    BackHandler(enabled = adding && items.isNotEmpty()) { adding = false }
    if (adding || items.isEmpty()) { KrPick(d, acts, planned, { adding = false; sel = items.size }) { if (items.isEmpty()) acts.back() else adding = false }; return }
    val i = sel.coerceIn(0, items.size - 1); val a = remember(items[i]) { Amounts(items[i].food) }
    val save = { if (planned != null) acts.plan(d.plan.remove(planned.id)); acts.saveBasket() }
    RadFrame(Area.FOOD.tint, "menge", below = FOOD_DIAL.height, head = {
        Big(HealthConnectManager.mealName(d.basket.meal), 29, weight = FontWeight.Bold, modifier = Modifier.weight(1f).tile(Color.Transparent, 10, "Mahlzeit und Uhrzeit ändern", acts.basketDetails), tight = -0.02)
        HeadPill(Icons.Rounded.Check, "Eintragen", dark = true, onClick = save); HeadButton(Icons.Rounded.Close, "Schließen", acts.back)
    }, wheel = { Dial(a.count, a.step, i, { n -> acts.basket(d.basket.replace(i, a.with(n))) }, save, FOOD_DIAL) }) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEachIndexed { n, it ->
                val x = remember(it) { Amounts(it.food) }
                Column(Modifier.size(108.dp, 112.dp).tile(if (n == i) Apricot else Color.White, 26, x.base) { sel = n }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Dish(it.food.name, 60); T(x.text, 15, weight = FontWeight.Bold, lines = 1) }
            }
            Column(Modifier.size(84.dp, 112.dp).border(2.5.dp, Ink, RoundedCornerShape(26.dp)).tile(Color.Transparent, 26, "Noch etwas dazu") { adding = true }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(Icons.Rounded.Add, 30); T("mehr", 15.5) }
        }
        Column(Modifier.fillMaxWidth().tile(Color.White, 26).padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { T(a.base, 20, weight = FontWeight.Bold, lines = 2, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Close, "${a.base} entfernen", 40, 20, Ink.copy(alpha = .07f), Ink, 21) { acts.basket(d.basket.removeAt(i)) } }
            Row(verticalAlignment = Alignment.Bottom) { val u = a.text.substringAfter(' '); Big(a.text.substringBefore(' '), 74, weight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false), tight = -0.05); T(u, if (u.length > 3) 24 else 32, weight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)) }
            if (!d.simple) T("${n0(items[i].food.kcal)} kcal, ${n0(items[i].food.proteinG)} g Eiweiß", 17, weight = FontWeight.Medium)
        }
        if (!d.simple) T("Zusammen ${n0(d.basket.kcal)}, ${d.afterText}", 16.5, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().tile(Color.White, 22).padding(vertical = 12.dp, horizontal = 10.dp))
    }
}

@Composable
private fun KrPick(d: Dash, acts: Acts, planned: PlanItem?, onDone: () -> Unit, onClose: () -> Unit) {
    var way by rememberSaveable { mutableIntStateOf(2) }
    var typing by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    var swap by rememberSaveable { mutableLongStateOf(0L) }
    val run = { n: Int -> when (n) { 0 -> typing = true; 1 -> acts.camera(); 2 -> acts.speak(); 3 -> acts.scan(); else -> acts.recipes() } }
    val pick = { t: FoodTemplate -> acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); onDone() }
    val send = { if (q.isNotBlank()) { acts.search(q); q = ""; typing = false; onDone() } }
    RadFrame(Area.FOOD.tint, "wahl", head = { HeadTitle(if (planned != null) "Doch anders" else HealthConnectManager.mealName(d.meal)); HeadButton(Icons.Rounded.Close, "Schließen", onClose) }, wheel = { bg ->
        Wheel(WAYS, way, { way = it }, WAYS[way].icon, WAYS[way].label, { run(way) }, onTap = { way = it; run(it) }, look = RAD_WHEEL, ground = bg)
    }) {
        val food = planned?.food
        if (typing) Row(Modifier.fillMaxWidth().height(58.dp).tile(Color.White, 26).padding(start = 18.dp, end = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, "Lachs 150, Kartoffeln 250", Ink, Dim, 18, Modifier.weight(1f), onDone = send); IconBox(Icons.AutoMirrored.Rounded.Send, "Dazulegen", 44, 22, Ink, Color.White, 23, onClick = send)
        }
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
        val list = (if (q.isBlank()) d.often else (d.often + d.dishes).distinctBy { it.key }.known(q)).take(12)
        if (list.isEmpty()) Pair2 { Kachel(Color.White, Icons.Rounded.Restaurant, "Deine Gerichte", "Noch keine", "Was du einträgst, steht beim nächsten Mal hier.", subLines = 2, big = 25) }
        DishRows(list.take(4), d, pick)
        if (q.isBlank()) Pair2 {
            val y = d.yesterday.filter { it.mealType == d.meal || (d.meal == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) }
            Box(Modifier.weight(1f)) { if (y.isEmpty()) Kachel(Color.White, Icons.Rounded.Inventory2, "Lebensmittel", "Meine", "gemerkte Produkte", big = 25, onClick = acts.ownFoods) else Kachel(Color.White, Icons.Rounded.Replay, "Wie gestern", if (d.simple) "${y.size} Einträge" else "${n0(y.sumOf { it.kcal })} kcal", y.first().name, big = 27, onClick = acts.likeYesterday) }
            Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Edit, "Von Hand", "pro 100 g", "oder ganze Menge", big = 25, onClick = acts.manualFood) }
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
                    Dish(t.name, 66); T(t.name, 16.5, weight = FontWeight.Bold, lines = 2, line = 19, align = TextAlign.Center, modifier = Modifier.padding(top = 5.dp)); if (!d.simple) T(d.kcal(t.kcal), 14.5, Dim, FontWeight.Medium, lines = 1)
                }
                Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(32.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(if (on) Icons.Rounded.Check else Icons.Rounded.Add, 21, Color.White) }
            }
        }
        if (two.size == 1) Box(Modifier.weight(1f))
    }
}
