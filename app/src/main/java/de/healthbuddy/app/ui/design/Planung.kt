package de.healthbuddy.app.ui.design

import androidx.compose.foundation.layout.widthIn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.Planner
import java.time.LocalDate
import kotlin.math.roundToInt

/** Planen im Kachelrad: Abendessen, Sport, Einkaufsliste und Schlafenszeit. */
@Composable
internal fun PlanPage(page: String, d: Dash, acts: Acts) = when (page) {
    "shop" -> ShopPage(d, acts)
    "bed" -> BedPage(d, acts)
    else -> PlanDays(d, acts, sport = page == "plansport")
}

private val Ink = Color(0xFF1A1530)
private val Blue = Ink
private val Yellow = Color(0xFFFFD23F)
private val Soft = Color.White.copy(alpha = .62f)
private val Ice = Color(0xFFF1EDF9)
private val Mute = Color(0xFF5D5775)
private val Clear = Color.White.copy(alpha = .17f)

@Composable
private fun C(color: Color = Color.White, modifier: Modifier = Modifier, label: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().tile(color, 26, label, onClick).padding(horizontal = 16.dp, vertical = 13.dp), content = content)

@Composable
private fun Hd(title: String, onBack: (() -> Unit)? = null, end: @Composable () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
    if (onBack != null) IconBox(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück", 42, 21, Color.Transparent, Ink, 28, onClick = onBack)
    T(title, 28, weight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp), lines = 1); end()
}

/** Titel und graue Zeile darunter. */
@Composable
private fun Two(title: String, sub: String, modifier: Modifier = Modifier, fg: Color = Ink, dim: Color = Mute, size: Number = 17.5) = Column(modifier) { T(title, size, fg, FontWeight.Bold, lines = 2); if (sub.isNotEmpty()) T(sub, 15, dim, FontWeight.Medium, lines = 2) }

@Composable
private fun Yell(text: String, icon: ImageVector? = null, onClick: () -> Unit) = WideButton(text, 62, 26, Yellow, Ink, icon = icon, size = 19, onClick = onClick)

@Composable
private fun CheckBox(on: Boolean, label: String, onClick: (() -> Unit)?) = Box(Modifier.size(40.dp).tile(if (on) Blue else Color.Transparent, 14, label, onClick).then(if (on) Modifier else Modifier.border(3.dp, Blue.copy(alpha = .33f), RoundedCornerShape(14.dp))), contentAlignment = Alignment.Center) { if (on) Ic(Icons.Rounded.Check, 27, Color.White, label = label) }

@Composable
private fun Entry(title: String, sub: String, food: String?, icon: ImageVector?, onClick: () -> Unit, end: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).tile(Color.White, 24, title, onClick).padding(start = 10.dp, end = 15.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(52.dp).tile(Ice, 18), contentAlignment = Alignment.Center) { if (food != null) Dish(food, 44, fallback = Blue) else icon?.let { Ic(it, 28, Blue) } }
    Two(title, sub, Modifier.weight(1f).padding(horizontal = 13.dp), size = 18); end()
}

@Composable
private fun Hero(top: String, value: String, unit: String, right: String) = Row(verticalAlignment = Alignment.Bottom) {
    Column(Modifier.weight(1f)) { T(top, 16, Color.White.copy(alpha = .88f)); Row(verticalAlignment = Alignment.Bottom) { Big(value, 58, Color.White); T(unit, 24, Color.White, FontWeight.Bold, Modifier.padding(start = 5.dp, bottom = 7.dp)) } }
    T(right, 17, Color.White, FontWeight.Bold, Modifier.padding(bottom = 7.dp).widthIn(max = 180.dp), TextAlign.End)
}

internal fun options(d: Dash) = Planner.options((d.often + d.dishes).distinctBy { it.key }, d.recipes, d.kcalGoal * .3)
internal fun suggest(d: Dash, again: Boolean, shift: Int) = Planner.suggest(
    d.plan, d.today, options(d), d.kcalGoal * .3, d.strengthGoal, again, shift, d.trainings.filter { it.strength }.map { it.start.toLocalDate() }.toSet(),
    dinnerDone = d.foods.any { it.mealType == MealType.MEAL_TYPE_DINNER },
)
/** Geplantes Training, das heute noch nicht aus der Uhr oder von Hand da ist. */
internal fun openSport(d: Dash, day: LocalDate): PlanItem? = d.plan.sport(day)?.takeIf { p ->
    !p.done && !(day == d.today && d.trainings.any { it.start.toLocalDate() == day && if (p.source == de.healthbuddy.app.trainer.TrainerWeek.MARK) it.type == sportOf(p.sport)?.name else it.strength == (sportOf(p.sport)?.strength == true) })
}

/** Sieben Tage ab heute; [canDrag] entscheidet, was sich auf einen anderen Tag ziehen lässt. */
@Composable
private fun DragWeek(days: List<LocalDate>, height: Int, canDrag: (LocalDate) -> Boolean, onMove: (LocalDate, LocalDate) -> Unit, row: @Composable (LocalDate, Boolean, Modifier) -> Unit) {
    var held by remember { mutableStateOf<LocalDate?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val step = with(LocalDensity.current) { (height + 8).dp.toPx() }
    val move by rememberUpdatedState(onMove); val can by rememberUpdatedState(canDrag)
    val target = held?.let { h -> days.getOrNull((days.indexOf(h) + (dy / step).roundToInt()).coerceIn(0, days.size - 1)) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { days.forEachIndexed { i, day ->
        val on = held == day
        val end = { held?.let { h -> days[(days.indexOf(h) + (dy / step).roundToInt()).coerceIn(0, days.size - 1)].let { t -> if (t != h) move(h, t) } }; held = null; dy = 0f }
        val drop by rememberUpdatedState(end)
        val handle = if (!canDrag(day)) Modifier else Modifier.pointerInput(day) { detectDragGestures({ held = day; dy = 0f }, { drop() }, { held = null; dy = 0f }) { ch, by -> ch.consume(); dy += by.y } }
        Box(
            Modifier.zIndex(if (on) 2f else 0f).offset { IntOffset(0, if (on) dy.roundToInt() else if (target == day && held != null && target != held) (if (days.indexOf(held!!) < i) -6 else 6) else 0) }.rotate(if (on) -1.4f else 0f).height(height.dp)
                .pointerInput(day) { detectDragGesturesAfterLongPress({ if (can(day)) { held = day; dy = 0f } }, { drop() }, { held = null; dy = 0f }) { ch, by -> if (held == day) { ch.consume(); dy += by.y } } }
                .then(if (on || (target == day && held != null)) Modifier.border(3.dp, Yellow, RoundedCornerShape(24.dp)) else Modifier),
        ) { row(day, on, handle) }
    } }
}

@Composable
private fun PlanDays(d: Dash, acts: Acts, sport: Boolean) {
    val tint = if (sport) Area.SPORT.tint else Area.FOOD.tint
    var edit by rememberSaveable { mutableStateOf<String?>(null) }
    var shift by rememberSaveable { mutableIntStateOf(1) }
    BackHandler(enabled = edit != null) { edit = null }
    edit?.let { PlanPick(d, acts, LocalDate.parse(it), sport) { edit = null }; return }
    val days = remember(d.today) { (0L..6L).map { d.today.plusDays(it) } }
    val full = days.all { d.plan.dinner(it) != null || (it == d.today && d.foods.any { f -> f.mealType == MealType.MEAL_TYPE_DINNER }) }
    Page(tint, pad = 12, gap = 8, bottom = { if (sport) Yell("Training nachtragen", Icons.Rounded.Add) { acts.addSport(null, null) } else Yell(if (full) "Andere Woche vorschlagen" else "Woche vorschlagen lassen", Icons.Rounded.AutoAwesome) { acts.plan(suggest(d, full, shift)); shift++ } }) {
        Hd(if (sport) "Sport planen" else "Woche planen", acts.back)
        if (sport) RowOf(8) {
            C(modifier = Modifier.weight(1f), label = "Sportanalyse", onClick = { acts.classic("sport") }) { Big("${d.strengthDone} von ${d.strengthGoal}", 26); T("Kraft", 15, Mute, FontWeight.Medium) }
            C(modifier = Modifier.weight(1.5f), label = "Sportanalyse", onClick = { acts.classic("sport") }) { Big("${d.enduranceMin} von ${d.enduranceGoal}", 26); T("Minuten Ausdauer", 15, Mute, FontWeight.Medium) }
        } else Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) { T("Abendessen und Sport", 15.5, lines = 1); T("zum Tauschen ziehen", 15.5, lines = 1) }
        DragWeek(days, if (sport) 62 else 65, { day -> (if (sport) openSport(d, day) else d.plan.dinner(day)?.takeIf { !it.done }) != null }, { from, to -> (if (sport) d.plan.sport(from) else d.plan.dinner(from))?.let { acts.plan(d.plan.move(it.id, to)) } }) { day, _, handle ->
            val today = day == d.today
            if (sport) {
                val p = openSport(d, day); val w = if (today) d.workouts.maxByOrNull { it.minutes } else null
                val fg = if (w != null) Color.White else Ink
                Row(Modifier.fillMaxWidth().fillMaxHeight().tile(if (w != null) Blue else if (p != null) Color.White else Color.White.copy(alpha = .44f), 24, "${longDay(day)} ändern") { edit = day.toString() }.padding(start = 9.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(day.short, 16, fg, FontWeight.Bold, Modifier.width(32.dp), TextAlign.Center)
                    Box(Modifier.size(46.dp).tile(if (w != null) Clear else if (p != null) Ice else Color.Transparent, 16), contentAlignment = Alignment.Center) { Ic(w?.let { workoutIcon(it.title) } ?: p?.let { sportIcon(it.sport) } ?: Icons.Rounded.SelfImprovement, 27, if (w != null) Color.White else Blue) }
                    Two(w?.title ?: p?.let { sportName(it.sport) } ?: "Ruhetag", if (w != null) "${w.minutes} min, erledigt" + (p?.let { ", dann ${sportName(it.sport)}" } ?: "") else p?.let { "${clock(it.at)}, ${it.minutes} min" } ?: "tippen zum Planen", Modifier.weight(1f).padding(horizontal = 11.dp), fg, if (w != null) Color.White.copy(alpha = .85f) else Mute, 17)
                    if (w != null && p == null) Ic(Icons.Rounded.Check, 27, Color.White, Modifier.padding(end = 9.dp)) else if (p != null) Grip(handle, fg)
                }
            } else {
                val m = d.plan.dinner(day); val s = d.plan.sport(day); val fg = if (today) Color.White else Ink
                Row(Modifier.fillMaxWidth().fillMaxHeight().tile(if (today) Blue else Color.White, 24, "${longDay(day)} ändern") { edit = day.toString() }.padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(38.dp), horizontalAlignment = Alignment.CenterHorizontally) { T(day.short, 14, fg, line = 16); T("${day.dayOfMonth}", 20, fg, FontWeight.Bold, line = 23) }
                    Box(Modifier.padding(start = 6.dp)) { if (m?.food != null) Dish(m.food.name, 46, fallback = if (today) Color.White else Blue) else Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Restaurant, 24, fg.copy(alpha = .45f)) } }
                    Two(m?.food?.name ?: "Noch frei", if (m?.food == null) "tippen zum Aussuchen" else if (m.done) "gegessen" else d.kcal(m.food.kcal), Modifier.weight(1f).padding(horizontal = 9.dp), fg, if (today) Color.White.copy(alpha = .85f) else Mute, 16.5)
                    if (s != null) IconBox(sportIcon(s.sport), sportName(s.sport), 42, 15, if (today) Clear else Ice, if (today) Color.White else Blue, 25) { acts.open("plansport") }
                    if (m != null && !m.done) Grip(handle, fg) else Box(Modifier.width(36.dp))
                }
            }
        }
        if (!sport) {
            val k = days.mapNotNull { d.plan.dinner(it)?.food?.kcal }
            if (k.isNotEmpty() && !d.simple) C(Soft) { Row(verticalAlignment = Alignment.CenterVertically) { val ok = k.average() in d.kcalGoal * .18..d.kcalGoal * .38; Ic(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Restaurant, 28, Blue); Two(if (ok) "Passt zu deinem Ziel" else "Abende sind eher ${if (k.average() > d.kcalGoal * .38) "üppig" else "klein"}", "im Schnitt ${n0(k.average())} kcal am Abend", Modifier.padding(start = 11.dp), size = 16.5) } }
        } else RecentSport(RAD_SKIN, d, acts)
    }
}

@Composable
private fun Grip(handle: Modifier, fg: Color) = Box(handle.size(36.dp, 52.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.DragIndicator, 24, fg.copy(alpha = .5f), label = "Ziehen zum Tauschen") }

/** Einen Tag von Hand planen: Gericht oder Sport aussuchen. */
@Composable
private fun PlanPick(d: Dash, acts: Acts, day: LocalDate, sport: Boolean, onDone: () -> Unit) = Page(if (sport) Area.SPORT.tint else Area.FOOD.tint, pad = 12, gap = 8) {
    Hd(dayName(day, d.today), onDone)
    if (sport) {
        val now = d.plan.sport(day)
        if (now != null) {
            C { Two("Uhrzeit und Dauer", sportName(now.sport))
                Stepper("Beginn", clock(now.at)) { acts.plan(d.plan.put(now.copy(at = (now.at + it * 30 + 1440) % 1440))) }
                Stepper("Dauer", "${now.minutes} min") { acts.plan(d.plan.put(now.copy(minutes = (now.minutes + it * 5).coerceIn(5, 240)))) }
            }
            Entry("Doch ein Ruhetag", "nimmt das Training aus dem Plan", null, Icons.Rounded.SelfImprovement, { acts.plan(d.plan.remove(now.id)); onDone() }) {}
        }
        T("Was willst du machen?", 18, weight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
        (listOfNotNull(sportOf("gym")) + d.recentSports + listOfNotNull(sportOf("gehen"), sportOf("schwimmen"), sportOf("rad"), sportOf("yoga"), sportOf("volleyball"))).distinctBy { it.key }.forEach { s ->
            Entry(sportName(s.key), "", null, sportIcon(s.key), { acts.plan(d.plan.put(PlanItem(now?.id ?: 0, day, PlanKind.SPORT, meal = 0, sport = s.key, minutes = now?.minutes ?: 40, at = now?.at ?: (17 * 60 + 30)))); onDone() }) { CheckBox(now?.sport == s.key, "gewählt", null) }
        }
    } else {
        val now = d.plan.dinner(day)
        T("Was soll es abends geben?", 18, weight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        val list = remember(d) { options(d) }
        list.forEach { o -> Entry(o.food.name, listOf(d.kcal(o.food.kcal), if (d.simple) "" else "${n0(o.food.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.joinToString(", "), o.food.name, null, { acts.plan(d.plan.put(PlanItem(now?.takeIf { !it.done }?.id ?: 0, day, PlanKind.MEAL, food = o.food, source = o.source))); onDone() }) { CheckBox(now?.food?.key == o.food.key, "gewählt", null) } }
        if (now != null && !now.done) T("Abend frei lassen", 17, Blue, FontWeight.Bold, Modifier.tile(Soft, 22, "Abend frei lassen") { acts.plan(d.plan.remove(now.id)); onDone() }.padding(horizontal = 18.dp, vertical = 13.dp))
    }
}

@Composable
private fun Stepper(label: String, value: String, onStep: (Int) -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    T(label, 17, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Remove, "$label: weniger", 44, 16, Ice, Blue) { onStep(-1) }
    T(value, 19, weight = FontWeight.Bold, modifier = Modifier.width(92.dp), align = TextAlign.Center, lines = 1); IconBox(Icons.Rounded.Add, "$label: mehr", 44, 16, Ice, Blue) { onStep(1) }
}

@Composable
private fun ShopPage(d: Dash, acts: Acts) {
    val tint = Area.ALL.tint
    var q by rememberSaveable { mutableStateOf("") }
    val list = remember(d.plan, d.recipes, d.today) { Planner.shopping(d.plan, d.today, d.recipes) }
    val got = list.count { it.key in d.plan.bought }
    val add = { if (q.isNotBlank()) { acts.plan(d.plan.copy(extra = (d.plan.extra + q.trim()).distinctBy { it.lowercase() })); q = "" } }
    Page(tint, pad = 12, gap = 9) {
        Hd("Einkauf", acts.back) { if (list.isNotEmpty()) IconBox(Icons.Rounded.Share, "Liste teilen", 44, 16, Color.Transparent, Ink) { acts.share(list.filter { it.key !in d.plan.bought }.joinToString("\n") { "☐ ${it.name}${if (it.amount.isEmpty()) "" else ", ${it.amount}"}" }) } }
        if (list.isEmpty()) C { Two("Noch nichts auf der Liste", "Plane Abendessen, dann entsteht die Liste von selbst."); Box(Modifier.height(10.dp)); Yell("Woche planen", Icons.Rounded.CalendarViewWeek) { acts.open("plan") } }
        else Column(Modifier.padding(horizontal = 6.dp)) {
            Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxWidth(got / list.size.toFloat()).fillMaxHeight().background(Blue)) }
            val until = d.plan.items.filter { it.kind == PlanKind.MEAL && !it.done && it.date >= d.today && it.date < d.today.plusDays(7) }.maxOfOrNull { it.date }
            T("$got von ${list.size} im Wagen" + (until?.let { ", reicht bis ${dayName(it, d.today).let { n -> if (n == "Heute" || n == "Morgen") n.lowercase() else n }}" } ?: ""), 15.5, modifier = Modifier.padding(top = 6.dp))
        }
        list.groupBy { it.group }.forEach { (g, l) -> C {
            T(g.label, 17, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 3.dp))
            l.forEach { it -> val on = it.key in d.plan.bought
                Row(Modifier.fillMaxWidth().height(42.dp).tile(Color.Transparent, 10, it.name) { acts.plan(d.plan.copy(bought = if (on) d.plan.bought - it.key else d.plan.bought + it.key)) }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).tile(if (on) Blue else Color.Transparent, 11).then(if (on) Modifier else Modifier.border(2.5.dp, Blue.copy(alpha = .33f), RoundedCornerShape(11.dp))), contentAlignment = Alignment.Center) { if (on) Ic(Icons.Rounded.Check, 20, Color.White) }
                    T(it.name, 17, if (on) Ink.copy(alpha = .55f) else Ink, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), lines = 1, strike = on)
                    if (it.name in d.plan.extra) IconBox(Icons.Rounded.Close, "${it.name} von der Liste nehmen", 36, 14, Color.Transparent, Mute, 19) { acts.plan(d.plan.copy(extra = d.plan.extra - it.name)) } else T(it.amount, 15, Mute, FontWeight.Medium)
                }
            }
        } }
        Row(Modifier.fillMaxWidth().height(56.dp).tile(Color.White, 24).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) { Line(q, { q = it }, "Noch etwas dazu", Ink, Mute, 17, Modifier.weight(1f), onDone = add); IconBox(Icons.Rounded.Add, "Auf die Liste", 44, 18, Ice, Blue, onClick = add) }
        if (list.isNotEmpty()) {
            C { Stepper("Für wie viele?", if (d.plan.persons == 1) "1 Person" else "${d.plan.persons}") { acts.plan(d.plan.copy(persons = (d.plan.persons + it).coerceIn(1, 8))) } }
            WideButton("Beim Einräumen scannen", 52, 24, Soft, Blue, icon = Icons.Rounded.QrCodeScanner, size = 17, weight = FontWeight.Bold, onClick = acts.scan)
            if (got > 0) WideButton("Alle Haken entfernen", 48, 24, Color.Transparent, Blue, size = 16, weight = FontWeight.Bold) { acts.plan(d.plan.copy(bought = emptySet())) }
        }
    }
}

@Composable
private fun BedPage(d: Dash, acts: Acts) {
    val tint = Area.SLEEP.tint
    var times by rememberSaveable { mutableStateOf(false) }
    val n = d.sleep?.night
    Page(tint, pad = 12, gap = 9, bottom = { Yell(if (times) "Fertig" else "Schlafzeiten ändern") { times = !times } }) {
        Hd("Ins Bett", acts.back)
        C(Blue, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) { Hero("Letzte Nacht", d.sleepMin?.let { hm(it.toInt()) } ?: "–", "h", "geplant ${hm(d.plan.nightMin).removeSuffix(":00")} h" + (n?.let { "\n${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "")) }
        if (times) C {
            T("Dein Plan", 17, weight = FontWeight.Bold)
            Stepper("Ins Bett", clock(d.plan.bedMin)) { acts.plan(d.plan.copy(bedMin = (d.plan.bedMin + it * 10 + 1440) % 1440)) }
            Stepper("Aufstehen", clock(d.plan.wakeMin)) { acts.plan(d.plan.copy(wakeMin = (d.plan.wakeMin + it * 10 + 1440) % 1440)) }
        }
        C(label = "Schlafanalyse", onClick = { acts.classic("sleep") }) {
            T("Geplant und geschlafen", 17, weight = FontWeight.Bold, modifier = Modifier.padding(bottom = 5.dp))
            // Zeitachse: eine Stunde vor der geplanten Zeit bis zwei Stunden nach dem geplanten Aufstehen
            val from = Math.floorDiv(d.plan.bedMin - 60, 60) * 60
            // volle Stunden an der Achse: Spanne durch drei teilbar
            val span = (((d.plan.bedMin - from + d.plan.nightMin + 120).coerceAtLeast(300) + 179) / 180 * 180).toFloat()
            fun x(min: Int) = ((((min - from) % 1440) + 1440) % 1440).let { if (it > 1200) it - 1440 else it } / span
            d.last7.forEach { day -> val night = d.night(day)
                Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) { T(day.short, 15, weight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                    Canvas(Modifier.weight(1f).height(26.dp)) {
                        val r = CornerRadius(9.dp.toPx())
                        drawRoundRect(Blue.copy(alpha = .4f), Offset(x(d.plan.bedMin) * size.width, 1.dp.toPx()), Size(d.plan.nightMin / span * size.width, size.height - 2.dp.toPx()), r, Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                        if (night != null) {
                            val a = (x(night.start.hour * 60 + night.start.minute) * size.width).coerceIn(0f, size.width); val b = (a + night.inBedMin / span * size.width).coerceAtMost(size.width)
                            drawRoundRect(if (day == d.today) Yellow else Blue, Offset(a, 4.dp.toPx()), Size((b - a).coerceAtLeast(1f), 18.dp.toPx()), CornerRadius(7.dp.toPx()))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 34.dp, top = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) { (0..3).forEach { T(clock((from + span * it / 3).toInt()), 14, Mute, FontWeight.Medium) } }
        }
        if (n != null && n.hasStages) RowOf(8) { StageSum.of(n).forEach { (t, m) -> C(modifier = Modifier.weight(1f)) { T(hm(m), 22, weight = FontWeight.Bold); T(t, 15, Mute, FontWeight.Medium) } } }
        C(label = "Erholung", onClick = { acts.classic("recovery") }) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.Favorite, 28, Blue); Two("Erholung ${d.recovery ?: "noch offen"}", d.recoveryHint ?: "braucht Schlafdaten von der Uhr", Modifier.padding(start = 12.dp), size = 17) } }
        C(Soft, label = "Erinnerung", onClick = { acts.bedReminder(!d.bedReminder) }) { Row(verticalAlignment = Alignment.CenterVertically) { Two("Heute um ${clock(d.plan.bedMin)} ins Bett", if (d.bedReminder) "Erinnerung um ${d.reminderAt}" else "Erinnerung ist aus", Modifier.weight(1f), dim = Ink, size = 17); Toggle(d.bedReminder, Blue, Blue.copy(alpha = .3f), Color.White) } }
        RecentNights(RAD_SKIN, d, acts)
    }
}
