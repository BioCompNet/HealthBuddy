package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.Planner
import java.time.LocalDate
import kotlin.math.roundToInt

private val Bg = Color(0xFFC9D9FF)
private val Ink = Color(0xFF13204D)
private val Blue = Color(0xFF1D3FBB)
private val Yellow = Color(0xFFFFD23F)
private val Soft = Color(0xFFDCE6FF)
private val Ice = Color(0xFFEAF0FF)
private val Mute = Color(0xFF56618A)
private val Clear = Color.White.copy(alpha = .17f)

@Composable
internal fun Wochenplan(page: String, d: Dash, acts: Acts) = DesignText(Figtree, Ink) {
    when (page) {
        "food" -> WpFood(d, acts, false)
        "other" -> WpFood(d, acts, true)
        "sleep" -> WpSleep(d, acts)
        "sport" -> WpDays(d, acts, sport = true)
        "plan" -> WpDays(d, acts, sport = false)
        else -> {
            var tab by rememberSaveable { mutableIntStateOf(when (page) { "shop" -> 1; "weight" -> 2; "coach" -> 3; else -> 0 }) }
            BackHandler(enabled = page == "" && tab != 0) { tab = 0 }
            val nav = @Composable { Nav(tab) { tab = it } }
            when (tab) { 0 -> WpHome(d, acts, nav); 1 -> WpShop(d, acts, nav); 2 -> WpGoal(d, acts, nav); else -> WpCoach(d, acts, nav) }
        }
    }
}

@Composable
private fun Nav(sel: Int, onSel: (Int) -> Unit) = Row(Modifier.fillMaxWidth().tile(Color.White, 28).padding(7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    listOf(Icons.Rounded.CalendarViewWeek to "Plan", Icons.Rounded.ShoppingCart to "Einkauf", Icons.Rounded.Flag to "Ziel", Icons.AutoMirrored.Rounded.Chat to "Coach").forEachIndexed { i, (ic, t) ->
        val on = i == sel; val c = if (on) Color.White else Ink
        Column(Modifier.weight(1f).height(56.dp).tile(if (on) Blue else Color.Transparent, 22, t) { onSel(i) }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(ic, 25, c); T(t, 14, c, FontWeight.Bold, lines = 1) }
    }
}

@Composable
private fun C(color: Color = Color.White, modifier: Modifier = Modifier, label: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().tile(color, 26, label, onClick).padding(horizontal = 16.dp, vertical = 13.dp), content = content)

@Composable
private fun Hd(title: String, onBack: (() -> Unit)? = null, end: @Composable () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
    if (onBack != null) IconBox(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück", 42, 21, Color.Transparent, Ink, 28, onClick = onBack)
    T(title, 28, weight = FontWeight.ExtraBold, modifier = Modifier.weight(1f).padding(start = 4.dp), lines = 1); end()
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
    Column(Modifier.weight(1f)) { T(top, 16, Color.White.copy(alpha = .88f)); Row(verticalAlignment = Alignment.Bottom) { Big(value, 58, Color.White); T(unit, 24, Color.White, FontWeight.ExtraBold, Modifier.padding(start = 5.dp, bottom = 7.dp)) } }
    T(right, 17, Color.White, FontWeight.Bold, Modifier.padding(bottom = 7.dp).widthIn(max = 180.dp), TextAlign.End)
}

@Composable
private fun Progress(share: Float) = Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(16.dp).clip(CircleShape).background(Color.White.copy(alpha = .22f))) { Box(Modifier.fillMaxWidth(share.coerceIn(0f, 1f)).fillMaxHeight().background(Yellow)) }

private fun options(d: Dash) = Planner.options((d.often + d.dishes).distinctBy { it.key }, d.recipes, d.kcalGoal * .3)
private fun suggest(d: Dash, again: Boolean, shift: Int) = Planner.suggest(
    d.plan, d.today, options(d), d.kcalGoal * .3, d.strengthGoal, again, shift, d.trainings.filter { it.strength }.map { it.start.toLocalDate() }.toSet(),
    dinnerDone = d.foods.any { it.mealType == MealType.MEAL_TYPE_DINNER },
)
/** Geplantes Training, das heute noch nicht aus der Uhr oder von Hand da ist. */
private fun openSport(d: Dash, day: LocalDate): PlanItem? = d.plan.sport(day)?.takeIf { p ->
    !p.done && !(day == d.today && d.trainings.any { it.start.toLocalDate() == day && it.strength == (sportOf(p.sport)?.strength == true) })
}

private val PLAN_SKIN get() = skinOf(de.healthbuddy.app.ui.AppDesign.WOCHENPLAN)

// ---------- Diese Woche ----------

@Composable
private fun WpHome(d: Dash, acts: Acts, nav: @Composable () -> Unit) {
    var off by rememberSaveable { mutableIntStateOf(0) }
    var shift by rememberSaveable { mutableIntStateOf(0) }
    val day = d.today.plusDays(off.toLong()); val now = off == 0
    Page(Bg, pad = 12, gap = 8, bottom = nav) {
        Hd(if (off < 0) dayTitle(day, d.today) else "Diese Woche", end = {
            IconBox(Icons.Rounded.Menu, "Menü", 44, 16, Color.Transparent, Ink, onClick = acts.menu)
            IconBox(Icons.Rounded.Add, "Essen eintragen", 44, 16, Color.White, Ink, 28) { acts.eat(HealthConnectManager.guessMealType(d.now.hour)) }
            Box(Modifier.width(8.dp)); IconBox(Icons.Rounded.Mic, "Sagen", 44, 16, Yellow, Ink, 28, onClick = acts.speak)
        })
        NoticeStrip(d, Color.White, Ink, 20)
        // Vier Wochen zurück und sechs Tage voraus; anfangs stehen drei vergangene Tage links von heute
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = (maxWidth - 36.dp) / 7
            val scroll = rememberScrollState(with(LocalDensity.current) { ((cell + 6.dp) * (PAST_DAYS - 1 - 3)).roundToPx() })
            Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(6.dp)) { (1 - PAST_DAYS..6).forEach { n -> val t = d.today.plusDays(n.toLong()); val c = if (n == off) Color.White else Ink
                Column(Modifier.width(cell).height(80.dp).tile(if (n == off) Blue else if (n < 0) Color.White.copy(alpha = .62f) else Color.White, 20, longDay(t)) { off = n }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    T(if (n == 0) "heute" else t.short, 13.5, c, lines = 1, line = 16); T("${t.dayOfMonth}", 20, c, FontWeight.ExtraBold, line = 23)
                    Row(Modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (n <= 0) { if (d.eatenOn(t) > 0) Ic(Icons.Rounded.Restaurant, 14, c); d.sportOn(t).maxByOrNull { it.minutes }?.let { Ic(workoutIcon(it.type), 16, c, label = it.type) } }
                        else { if (d.plan.dinner(t)?.food != null) Ic(Icons.Rounded.Restaurant, 14, c.copy(alpha = .45f)); d.plan.sport(t)?.let { Ic(sportIcon(it.sport), 16, c.copy(alpha = .45f)) } }
                    }
                }
            } }
        }
        if (off < 0) { DayBody(PLAN_SKIN, d, acts, day); return@Page }
        if (now) GlanceGrid(PLAN_SKIN, glance(d, acts).take(4))
        if (now) {
            d.workouts.sortedBy { it.start }.forEach { w -> Entry("${w.title}, ${w.minutes} min", clock(w.start) + if (w.ownEntry) ", von dir" else ", von der Uhr", null, workoutIcon(w.title), { acts.open("sport") }) { CheckBox(true, "erledigt", null) } }
            d.foods.groupBy { it.mealType }.values.sortedBy { l -> l.minOf { it.time } }.forEach { l ->
                val top = l.maxBy { it.kcal }
                val sub = listOf(d.kcal(l.sumOf { it.kcal }), if (l.size > 1) "dazu " + l.filter { it !== top }.joinToString(", ") { it.name } else "").filter { it.isNotEmpty() }.joinToString(", ")
                Entry(top.name, sub.ifEmpty { HealthConnectManager.mealName(top.mealType) }, top.name, null, { if (l.size == 1) acts.editFood(top) else acts.open("day:${d.today}") }) { CheckBox(true, "gegessen", null) }
            }
        }
        openSport(d, day)?.let { p -> Entry("${sportName(p.sport)}, ${p.minutes} min", "geplant um ${clock(p.at)}", null, sportIcon(p.sport), { acts.open("sport") }) { if (now) CheckBox(false, "Erledigt, eintragen") { acts.addSport(sportOf(p.sport), p.minutes) } } }
        val meal = d.plan.dinner(day)
        when {
            meal?.food != null && !meal.done -> C(Blue) {
                Row(Modifier.tile(Color.Transparent, 18, "Woche planen") { acts.open("plan") }, verticalAlignment = Alignment.CenterVertically) {
                    Dish(meal.food.name, 100, fallback = Color.White)
                    Column(Modifier.padding(start = 10.dp)) { T(listOf(if (now && d.now.hour in 17..22) "Jetzt dran" else if (now) "Heute Abend" else "Abendessen", d.kcal(meal.food.kcal)).filter { it.isNotEmpty() }.joinToString(", "), 16, Color.White.copy(alpha = .88f)); T(meal.food.name, 24, Color.White, FontWeight.ExtraBold, lines = 3, line = 27) }
                }
                Row(Modifier.padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (now) WideButton("So gegessen", 60, 22, Yellow, Ink, Modifier.weight(1.45f), Icons.Rounded.Check, 18) { acts.eatPlanned(meal) }
                    WideButton(if (now) "Doch anders" else "Ändern", 60, 22, Clear, Color.White, Modifier.weight(1f), size = 16, weight = FontWeight.Bold) { acts.open(if (now) "other" else "plan") }
                }
            }
            meal == null && !(now && d.foods.any { it.mealType == MealType.MEAL_TYPE_DINNER }) -> C(Blue) {
                T(if (now) "Heute Abend ist noch frei" else "Für ${dayName(day, d.today).let { if (it == "Morgen") "morgen" else it }} ist noch nichts geplant", 23, Color.White, FontWeight.ExtraBold)
                T("Ich schlage Gerichte vor, die du kennst und die zu deinem Ziel passen.", 15.5, Color.White.copy(alpha = .88f), FontWeight.Medium, Modifier.padding(top = 3.dp))
                Row(Modifier.padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    WideButton("Vorschlagen", 58, 22, Yellow, Ink, Modifier.weight(1.3f), Icons.Rounded.AutoAwesome, 17) { acts.plan(suggest(d, false, shift)); shift++ }
                    WideButton("Aussuchen", 58, 22, Clear, Color.White, Modifier.weight(1f), size = 16, weight = FontWeight.Bold) { acts.open("plan") }
                }
            }
            else -> Unit
        }
        if (now) {
            Entry("Um ${clock(d.plan.bedMin)} ins Bett", d.sleepMin?.let { "letzte Nacht ${hm(it.toInt())} h" } ?: "Schlafzeiten ansehen", null, Icons.Rounded.Bedtime, { acts.open("sleep") }) {
                IconBox(if (d.bedReminder) Icons.Rounded.AlarmOn else Icons.Rounded.AlarmOff, if (d.bedReminder) "Erinnerung ausschalten" else "Erinnerung einschalten", 40, 14, if (d.bedReminder) Blue else Ice, if (d.bedReminder) Color.White else Blue, 23) { acts.bedReminder(!d.bedReminder) }
            }
            RowOf(8) {
                Row(Modifier.weight(1f).height(46.dp).tile(Color.White, 20, "Schritte", acts.stepsInfo).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { T("${n0(d.steps.toDouble())} Schritte", 15.5, weight = FontWeight.Bold, lines = 1) }
                Row(Modifier.weight(1f).height(46.dp).tile(Color.White, 20, "Wasser", acts.waterInfo).padding(start = 14.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) { T("${liters(d.waterMl)} Wasser", 15.5, weight = FontWeight.Bold, modifier = Modifier.weight(1f), lines = 1); IconBox(Icons.Rounded.Add, "250 ml Wasser dazu", 36, 14, Ice, Blue, 23) { acts.water(250) } }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp).tile(Color.Transparent, 10, "Heute im Einzelnen", acts.todayInfo)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { T(if (d.simple) "Tag: ${d.leftBig}" else "${d.leftBig} ${d.leftWord}", 16.5, weight = FontWeight.Bold); T(d.kg?.let { "${n1(it)} kg" + if (d.targetKg > 0) ", Ziel ${kgText(d.targetKg)}" else "" } ?: "", 16.5, weight = FontWeight.Bold) }
                val planned = meal?.takeIf { !it.done }?.food?.kcal ?: 0.0
                Canvas(Modifier.padding(top = 7.dp, bottom = 4.dp).fillMaxWidth().height(13.dp).clip(CircleShape).background(Color.White)) {
                    val a = size.width * d.eatenShare; val b = (a + size.width * (planned / d.budget.coerceAtLeast(1.0)).toFloat()).coerceAtMost(size.width)
                    drawRect(Blue, size = Size(a, size.height))
                    clipRect(a, 0f, b, size.height) { drawRect(Blue.copy(alpha = .2f)); var x = a - 20.dp.toPx(); while (x < b) { drawLine(Blue.copy(alpha = .5f), Offset(x, size.height * 1.5f), Offset(x + 14.dp.toPx(), -size.height * .5f), 5.dp.toPx()); x += 11.dp.toPx() } }
                }
            }
            GlanceGrid(PLAN_SKIN, glance(d, acts).drop(6))
            RecentSport(PLAN_SKIN, d, acts)
            Extras(PLAN_SKIN, d, acts)
        }
    }
}

// ---------- Essen eintragen / Doch anders ----------

@Composable
private fun WpFood(d: Dash, acts: Acts, instead: Boolean) {
    val meal = if (instead) d.plan.dinner(d.today)?.takeIf { !it.done } else null
    var swap by rememberSaveable { mutableLongStateOf(0L) }
    var typing by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    val items = d.basket.items
    val send = { if (q.isNotBlank()) { acts.search(q); q = ""; typing = false } }
    val others = d.plan.items.filter { it.kind == PlanKind.MEAL && it.date > d.today && !it.done && it.food != null }.take(3)
    val pick = others.firstOrNull { it.id == swap }
    Page(Bg, pad = 12, gap = 8, bottom = {
        when {
            items.isNotEmpty() -> Yell(if (meal != null) "Stattdessen eintragen" else "Eintragen") { if (meal != null) acts.plan(d.plan.remove(meal.id)); acts.saveBasket() }
            meal != null && pick != null -> Yell("Tauschen und eintragen") { val p = d.plan.move(meal.id, pick.date); acts.plan(p); p.items.firstOrNull { it.id == pick.id }?.let(acts.eatPlanned); acts.back() }
        }
    }) {
        Hd(if (instead) "Doch anders" else HealthConnectManager.mealName(d.meal)) { IconBox(Icons.Rounded.Close, "Schließen", 44, 22, Color.Transparent, Ink, 30, onClick = acts.back) }
        if (meal?.food != null) T("Geplant war ${meal.food.name}${if (d.simple) "" else " mit ${n0(meal.food.kcal)} kcal"}. Was gab es stattdessen?", 18, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 8.dp))
        RowOf(8) { listOf(Triple(Icons.Rounded.Mic, "Sagen", acts.speak), Triple(Icons.Rounded.PhotoCamera, "Foto", acts.camera), Triple(Icons.Rounded.QrCodeScanner, "Scan", acts.scan), Triple(Icons.Rounded.Keyboard, "Tippen", { typing = !typing })).forEachIndexed { i, (ic, t, a) ->
            val c = if (i == 0) Color.White else Ink
            Column(Modifier.weight(1f).height(72.dp).tile(if (i == 0) Blue else Color.White, 24, t, a), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(ic, 28, c); T(t, 15, c, FontWeight.Bold, lines = 1) }
        } }
        if (!instead) MoreWays(PLAN_SKIN, d, acts)
        if (typing) Row(Modifier.fillMaxWidth().height(58.dp).tile(Color.White, 24).padding(start = 18.dp, end = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, "Lachs 150, Kartoffeln 250", Ink, Mute, 18, Modifier.weight(1f), onDone = send); IconBox(Icons.AutoMirrored.Rounded.Send, "Dazulegen", 44, 18, Yellow, Ink, 24, onClick = send)
        }
        if (items.isNotEmpty()) {
            items.forEachIndexed { i, it -> val a = remember(it) { Amounts(it.food) }
                Row(Modifier.fillMaxWidth().tile(Color.White, 24).padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dish(it.food.name, 46, fallback = Blue); Two(a.base, listOf(a.text, d.kcal(it.food.kcal)).filter { it.isNotEmpty() }.joinToString(", "), Modifier.weight(1f).padding(horizontal = 10.dp), size = 17)
                    IconBox(Icons.Rounded.Remove, "${a.base}: weniger", 40, 15, Ice, Blue, 24) { if (a.count - a.step > 0) acts.basket(d.basket.replace(i, a.with(a.count - a.step))) else acts.basket(d.basket.removeAt(i)) }
                    Box(Modifier.width(5.dp)); IconBox(Icons.Rounded.Add, "${a.base}: mehr", 40, 15, Ice, Blue, 24) { acts.basket(d.basket.replace(i, a.with(a.count + a.step))) }
                    IconBox(Icons.Rounded.Close, "${a.base} entfernen", 36, 15, Color.Transparent, Mute, 21) { acts.basket(d.basket.removeAt(i)) }
                }
            }
            C(Soft, label = "Mahlzeit und Uhrzeit ändern", onClick = acts.basketDetails) { Two(if (d.simple) d.basket.countText else "${n0(d.basket.kcal)} kcal, ${n0(d.basket.proteinG)} g Eiweiß", listOf(d.afterText, HealthConnectManager.mealName(d.basket.meal)).filter { it.isNotEmpty() }.joinToString(", ")) }
        }
        if (meal?.food != null && items.isEmpty() && others.isNotEmpty()) {
            T("Von einem anderen Tag tauschen", 18, weight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
            others.forEach { o -> val on = o.id == swap; val f = o.food!!
                Row(Modifier.fillMaxWidth().heightIn(min = 88.dp).tile(Color.White, 28, f.name) { swap = if (on) 0 else o.id }.then(if (on) Modifier.border(3.dp, Blue, RoundedCornerShape(28.dp)) else Modifier).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dish(f.name, 68, fallback = Blue); Two(f.name, listOf(dayName(o.date, d.today), d.kcal(f.kcal), if (d.simple) "" else "${n0(f.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.joinToString(", "), Modifier.weight(1f).padding(horizontal = 11.dp), size = 18)
                    Ic(if (on) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked, 30, if (on) Blue else Blue.copy(alpha = .4f))
                }
            }
            if (pick != null) C(Soft) {
                T("So ändert sich deine Woche", 17, weight = FontWeight.ExtraBold)
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Dish(pick.food!!.name, 42); T("Heute", 17); Ic(Icons.Rounded.SwapHoriz, 27); Dish(meal.food.name, 42); T(dayName(pick.date, d.today), 17, lines = 1) }
                if (!d.simple) (d.left - pick.food!!.kcal).let { T(if (it >= 0) "Heute bleiben dir dann ${n0(it)} kcal frei." else "Heute bist du dann ${n0(-it)} kcal über Plan.", 16, weight = FontWeight.Medium) }
            }
        } else {
            val list = if (q.isBlank()) d.often else (d.often + d.dishes).distinctBy { it.key }.known(q)
            Row(Modifier.padding(start = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) { T(if (list.isEmpty()) "Noch keine Gerichte" else "Oft bei dir", 18, weight = FontWeight.ExtraBold, modifier = Modifier.weight(1f)); listOf("Rezepte" to acts.recipes, "alle" to acts.allDishes).forEach { (t, a) -> T("$t ›", 16, Blue, FontWeight.Bold, Modifier.tile(Color.Transparent, 12, t, a).padding(8.dp)) } }
            list.filter { it.key !in d.basket.keys }.take(7).forEach { t -> Entry(t.name, d.kcal(t.kcal), t.name, null, { acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)) }) { Ic(Icons.Rounded.Add, 27, Blue) } }
        }
    }
}

// ---------- Woche planen und Sportwoche ----------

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
private fun WpDays(d: Dash, acts: Acts, sport: Boolean) {
    var edit by rememberSaveable { mutableStateOf<String?>(null) }
    var shift by rememberSaveable { mutableIntStateOf(1) }
    BackHandler(enabled = edit != null) { edit = null }
    edit?.let { WpPick(d, acts, LocalDate.parse(it), sport) { edit = null }; return }
    val days = remember(d.today) { (0L..6L).map { d.today.plusDays(it) } }
    val full = days.all { d.plan.dinner(it) != null || (it == d.today && d.foods.any { f -> f.mealType == MealType.MEAL_TYPE_DINNER }) }
    Page(Bg, pad = 12, gap = 8, bottom = { if (sport) Yell("Training nachtragen", Icons.Rounded.Add) { acts.addSport(null, null) } else Yell(if (full) "Andere Woche vorschlagen" else "Woche vorschlagen lassen", Icons.Rounded.AutoAwesome) { acts.plan(suggest(d, full, shift)); shift++ } }) {
        Hd(if (sport) "Sport" else "Woche planen", acts.back)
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
                    Column(Modifier.width(38.dp), horizontalAlignment = Alignment.CenterHorizontally) { T(day.short, 14, fg, line = 16); T("${day.dayOfMonth}", 20, fg, FontWeight.ExtraBold, line = 23) }
                    Box(Modifier.padding(start = 6.dp)) { if (m?.food != null) Dish(m.food.name, 46, fallback = if (today) Color.White else Blue) else Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Restaurant, 24, fg.copy(alpha = .45f)) } }
                    Two(m?.food?.name ?: "Noch frei", if (m?.food == null) "tippen zum Aussuchen" else if (m.done) "gegessen" else d.kcal(m.food.kcal), Modifier.weight(1f).padding(horizontal = 9.dp), fg, if (today) Color.White.copy(alpha = .85f) else Mute, 16.5)
                    if (s != null) IconBox(sportIcon(s.sport), sportName(s.sport), 42, 15, if (today) Clear else Ice, if (today) Color.White else Blue, 25) { acts.open("sport") }
                    if (m != null && !m.done) Grip(handle, fg) else Box(Modifier.width(36.dp))
                }
            }
        }
        if (!sport) {
            val k = days.mapNotNull { d.plan.dinner(it)?.food?.kcal }
            if (k.isNotEmpty() && !d.simple) C(Soft) { Row(verticalAlignment = Alignment.CenterVertically) { val ok = k.average() in d.kcalGoal * .18..d.kcalGoal * .38; Ic(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Restaurant, 28, Blue); Two(if (ok) "Passt zu deinem Ziel" else "Abende sind eher ${if (k.average() > d.kcalGoal * .38) "üppig" else "klein"}", "im Schnitt ${n0(k.average())} kcal am Abend", Modifier.padding(start = 11.dp), size = 16.5) } }
        } else RecentSport(PLAN_SKIN, d, acts)
    }
}

@Composable
private fun Grip(handle: Modifier, fg: Color) = Box(handle.size(36.dp, 52.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.DragIndicator, 24, fg.copy(alpha = .5f), label = "Ziehen zum Tauschen") }

/** Einen Tag von Hand planen: Gericht oder Sport aussuchen. */
@Composable
private fun WpPick(d: Dash, acts: Acts, day: LocalDate, sport: Boolean, onDone: () -> Unit) = Page(Bg, pad = 12, gap = 8) {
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
        T("Was willst du machen?", 18, weight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
        (listOfNotNull(sportOf("gym")) + d.recentSports + listOfNotNull(sportOf("gehen"), sportOf("schwimmen"), sportOf("rad"), sportOf("yoga"), sportOf("volleyball"))).distinctBy { it.key }.forEach { s ->
            Entry(sportName(s.key), "", null, sportIcon(s.key), { acts.plan(d.plan.put(PlanItem(now?.id ?: 0, day, PlanKind.SPORT, meal = 0, sport = s.key, minutes = now?.minutes ?: 40, at = now?.at ?: (17 * 60 + 30)))); onDone() }) { CheckBox(now?.sport == s.key, "gewählt", null) }
        }
    } else {
        val now = d.plan.dinner(day)
        T("Was soll es abends geben?", 18, weight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp))
        val list = remember(d) { options(d) }
        list.forEach { o -> Entry(o.food.name, listOf(d.kcal(o.food.kcal), if (d.simple) "" else "${n0(o.food.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.joinToString(", "), o.food.name, null, { acts.plan(d.plan.put(PlanItem(now?.takeIf { !it.done }?.id ?: 0, day, PlanKind.MEAL, food = o.food, source = o.source))); onDone() }) { CheckBox(now?.food?.key == o.food.key, "gewählt", null) } }
        if (now != null && !now.done) T("Abend frei lassen", 17, Blue, FontWeight.Bold, Modifier.tile(Soft, 22, "Abend frei lassen") { acts.plan(d.plan.remove(now.id)); onDone() }.padding(horizontal = 18.dp, vertical = 13.dp))
    }
}

@Composable
private fun Stepper(label: String, value: String, onStep: (Int) -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    T(label, 17, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Remove, "$label: weniger", 44, 16, Ice, Blue) { onStep(-1) }
    T(value, 19, weight = FontWeight.ExtraBold, modifier = Modifier.width(92.dp), align = TextAlign.Center, lines = 1); IconBox(Icons.Rounded.Add, "$label: mehr", 44, 16, Ice, Blue) { onStep(1) }
}

// ---------- Einkauf ----------

@Composable
private fun WpShop(d: Dash, acts: Acts, nav: @Composable () -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val list = remember(d.plan, d.recipes, d.today) { Planner.shopping(d.plan, d.today, d.recipes) }
    val got = list.count { it.key in d.plan.bought }
    val add = { if (q.isNotBlank()) { acts.plan(d.plan.copy(extra = (d.plan.extra + q.trim()).distinctBy { it.lowercase() })); q = "" } }
    Page(Bg, pad = 12, gap = 9, bottom = nav) {
        Hd("Einkauf") { if (list.isNotEmpty()) IconBox(Icons.Rounded.Share, "Liste teilen", 44, 16, Color.Transparent, Ink) { acts.share(list.filter { it.key !in d.plan.bought }.joinToString("\n") { "☐ ${it.name}${if (it.amount.isEmpty()) "" else ", ${it.amount}"}" }) } }
        if (list.isEmpty()) C { Two("Noch nichts auf der Liste", "Plane Abendessen, dann entsteht die Liste von selbst."); Box(Modifier.height(10.dp)); Yell("Woche planen", Icons.Rounded.CalendarViewWeek) { acts.open("plan") } }
        else Column(Modifier.padding(horizontal = 6.dp)) {
            Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxWidth(got / list.size.toFloat()).fillMaxHeight().background(Blue)) }
            val until = d.plan.items.filter { it.kind == PlanKind.MEAL && !it.done && it.date >= d.today && it.date < d.today.plusDays(7) }.maxOfOrNull { it.date }
            T("$got von ${list.size} im Wagen" + (until?.let { ", reicht bis ${dayName(it, d.today).let { n -> if (n == "Heute" || n == "Morgen") n.lowercase() else n }}" } ?: ""), 15.5, modifier = Modifier.padding(top = 6.dp))
        }
        list.groupBy { it.group }.forEach { (g, l) -> C {
            T(g.label, 17, weight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 3.dp))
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

// ---------- Ziel ----------

@Composable
private fun WpGoal(d: Dash, acts: Acts, nav: @Composable () -> Unit) = Page(Bg, pad = 12, gap = 9, bottom = nav) {
    Hd("Dein Ziel") { IconBox(Icons.Rounded.Edit, "Ziel ändern", 44, 16, Color.Transparent, Ink) { acts.tab(3, "target") } }
    val a = d.achieved; val r = d.remaining; val last = d.weights.lastOrNull()
    C(Blue, label = "Trend ansehen", onClick = { acts.classic("trend") }) {
        Hero(last?.let { if (it.first == d.today) "Heute" else dayMonth(it.first) } ?: "Noch nicht gewogen", last?.let { n1(it.second) } ?: "–", "kg", listOfNotNull(a?.let { "${n1(it)} kg geschafft" }, r?.let { "noch ${n1(it)} kg" }).joinToString("\n"))
        if (r != null) Progress(((a ?: 0.0) / ((a ?: 0.0) + r)).toFloat())
    }
    if (d.weights.size > 1) C(label = "Trend ansehen", onClick = { acts.classic("trend") }) { WeightPath(d, Blue, Blue.copy(alpha = .11f), Mute, Yellow, Modifier.fillMaxWidth().height(136.dp), 5.dp) }
    val steps = remember(d) { goalSteps(d) }
    if (steps.isNotEmpty()) C { steps.forEach { s -> Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).tile(s.color, 20), contentAlignment = Alignment.Center) { Ic(s.icon, 23, if (s.color == Blue) Color.White else Ink) }
        Two(s.title, s.sub, Modifier.weight(1f).padding(horizontal = 13.dp)); T(n1(s.kg), 21, weight = FontWeight.ExtraBold)
    } } }
    if (!d.simple) C(Soft, label = "Bedarf und Prognose", onClick = { acts.classic("trend") }) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.Restaurant, 27, Blue); Two("${n0(d.kcalGoal.toDouble())} kcal am Tag plus Sport", d.trend?.tdee?.let { "dein echter Verbrauch: ${n0(it.toDouble())} kcal" } ?: "dein echter Verbrauch braucht noch ein paar Tage", Modifier.padding(start = 12.dp), size = 16.5) } }
    Yell("Gewicht eintragen", Icons.Rounded.Add, acts.weightInfo)
}

private class GoalStep(val title: String, val sub: String, val kg: Double, val icon: ImageVector, val color: Color)

/** Etappen aus echten Werten: geschaffte 5-kg-Schritte, das aktuelle Tempo und das Ziel. */
private fun goalSteps(d: Dash): List<GoalStep> = buildList {
    val s = d.start ?: return@buildList; val k = d.kg ?: return@buildList; val sign = if (d.gain) 1 else -1
    val fives = ((d.achieved ?: 0.0) / 5).toInt()
    if (fives > 0) { val mark = s + sign * 5.0 * fives
        val day = d.weights.firstOrNull { (it.second - mark) * sign >= 0 }?.first
        add(GoalStep(if (fives == 1) "Die ersten 5 kg" else "${fives * 5} kg geschafft", day?.let { dayMonth(it) } ?: "geschafft", mark, Icons.Rounded.Check, Blue)) }
    val pace = d.trend?.perWeek?.takeIf { it * sign > 0.03 }; val target = d.targetKg.takeIf { it > 0 && d.remaining != null }
    if (pace != null) {
        fun at(weeks: Int) = (k + pace * weeks).let { v -> if (target == null) v else if (d.gain) minOf(v, target) else maxOf(v, target) }
        add(GoalStep("In einer Woche", "${signed(pace, 2).replace("−", "minus ").replace("+", "plus ")} kg bei deinem Tempo", at(1), Icons.Rounded.Person, Yellow))
        if (target == null || at(4) != target) add(GoalStep("In vier Wochen", dayMonth(d.today.plusDays(28)), at(4), Icons.Rounded.CalendarToday, Bg))
    }
    if (target != null) add(GoalStep("Ziel", d.trend?.forecast?.let { "um den ${dayMonth(it)}" } ?: "noch keine Prognose", target, Icons.Rounded.Flag, Color.White))
}

// ---------- Schlaf ----------

@Composable
private fun WpSleep(d: Dash, acts: Acts) {
    var times by rememberSaveable { mutableStateOf(false) }
    val n = d.sleep?.night
    Page(Bg, pad = 12, gap = 9, bottom = { Yell(if (times) "Fertig" else "Schlafzeiten ändern") { times = !times } }) {
        Hd("Schlaf", acts.back)
        C(Blue, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) { Hero("Letzte Nacht", d.sleepMin?.let { hm(it.toInt()) } ?: "–", "h", "geplant ${hm(d.plan.nightMin).removeSuffix(":00")} h" + (n?.let { "\n${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "")) }
        if (times) C {
            T("Dein Plan", 17, weight = FontWeight.ExtraBold)
            Stepper("Ins Bett", clock(d.plan.bedMin)) { acts.plan(d.plan.copy(bedMin = (d.plan.bedMin + it * 10 + 1440) % 1440)) }
            Stepper("Aufstehen", clock(d.plan.wakeMin)) { acts.plan(d.plan.copy(wakeMin = (d.plan.wakeMin + it * 10 + 1440) % 1440)) }
        }
        C(label = "Schlafanalyse", onClick = { acts.classic("sleep") }) {
            T("Geplant und geschlafen", 17, weight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 5.dp))
            // Zeitachse: eine Stunde vor der geplanten Zeit bis zwei Stunden nach dem geplanten Aufstehen
            val from = Math.floorDiv(d.plan.bedMin - 60, 60) * 60
            // volle Stunden an der Achse: Spanne durch drei teilbar
            val span = (((d.plan.bedMin - from + d.plan.nightMin + 120).coerceAtLeast(300) + 179) / 180 * 180).toFloat()
            fun x(min: Int) = ((((min - from) % 1440) + 1440) % 1440).let { if (it > 1200) it - 1440 else it } / span
            d.last7.forEach { day -> val night = d.night(day)
                Row(Modifier.height(32.dp), verticalAlignment = Alignment.CenterVertically) { T(day.short, 15, weight = FontWeight.Bold, modifier = Modifier.width(34.dp))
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
        if (n != null && n.hasStages) RowOf(8) { StageSum.of(n).forEach { (t, m) -> C(modifier = Modifier.weight(1f)) { T(hm(m), 22, weight = FontWeight.ExtraBold); T(t, 15, Mute, FontWeight.Medium) } } }
        C(label = "Erholung", onClick = { acts.classic("recovery") }) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.Favorite, 28, Blue); Two("Erholung ${d.recovery ?: "noch offen"}", d.recoveryHint ?: "braucht Schlafdaten von der Uhr", Modifier.padding(start = 12.dp), size = 17) } }
        C(Soft, label = "Erinnerung", onClick = { acts.bedReminder(!d.bedReminder) }) { Row(verticalAlignment = Alignment.CenterVertically) { Two("Heute um ${clock(d.plan.bedMin)} ins Bett", if (d.bedReminder) "Erinnerung um ${d.reminderAt}" else "Erinnerung ist aus", Modifier.weight(1f), dim = Ink, size = 17); Toggle(d.bedReminder, Blue, Blue.copy(alpha = .3f), Color.White) } }
        RecentNights(PLAN_SKIN, d, acts)
    }
}

// ---------- Coach ----------

@Composable
private fun WpCoach(d: Dash, acts: Acts, nav: @Composable () -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    var keep by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank()) { acts.ask(q); q = "" } }
    val a = d.lastAnswer(); val tip = d.planTip()?.takeIf { keep != d.today.toString() }
    Page(Bg, pad = 12, gap = 9, bottom = {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth().height(58.dp).tile(Color.White, 26).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) { Line(q, { q = it }, "Frag etwas", Ink, Mute, 18, Modifier.weight(1f), onDone = send); IconBox(Icons.AutoMirrored.Rounded.Send, "Fragen", 44, 18, Color.Transparent, Blue, onClick = send) }
            nav()
        }
    }) {
        Hd("Coach")
        (if (d.coachBusy) d.coach.lastOrNull { it.fromUser }?.text else a?.first)?.let { T(it, 18, Color.White, FontWeight.Medium, Modifier.align(Alignment.End).widthIn(max = 300.dp).tile(Blue, 26).padding(horizontal = 17.dp, vertical = 13.dp)) }
        if (d.coachBusy) C { T("Ich überlege …", 26, weight = FontWeight.ExtraBold) }
        else if (a != null) C(label = "Ganze Antwort mit Quellen", onClick = { acts.classic("coach") }) {
            val v = remember(a.second) { CoachView(a.second) }
            if (v.head.isNotEmpty()) T(v.head, if (v.head.length <= 22) 31 else 23, weight = FontWeight.ExtraBold)
            if (v.body.isNotEmpty()) T(v.body, 17.5, weight = FontWeight.Medium, line = 24, modifier = Modifier.padding(top = 5.dp))
            v.lines.forEach { T("· $it", 16, weight = FontWeight.Medium, line = 22, modifier = Modifier.padding(top = 5.dp)) }
        }
        if (tip != null && !d.coachBusy) {
            C { T(tip.head, if (a == null) 31 else 22, weight = FontWeight.ExtraBold); T("${tip.why} Ich würde deinen Plan so ändern:", 16.5, weight = FontWeight.Medium, line = 23, modifier = Modifier.padding(top = 4.dp)) }
            val new = tip.plan.sport(tip.to)
            if (tip.from != null) d.plan.sport(tip.from)?.let { Change("Heute", sportIcon(it.sport), sportName(it.sport), "Heute", Icons.Rounded.SelfImprovement, "Ruhetag") }
            Change(dayName(tip.to, d.today), Icons.Rounded.SelfImprovement, "Ruhetag", "${dayName(tip.to, d.today)}, ${clock(new?.at ?: 0)}", sportIcon(new?.sport ?: "gym"), "${new?.minutes ?: 40} min ${sportName(new?.sport ?: "gym")}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WideButton("Lass alles so", 58, 24, Color.White, Ink, Modifier.weight(1f), size = 16, weight = FontWeight.Bold) { keep = d.today.toString() }
                WideButton("Plan ändern", 58, 24, Yellow, Ink, Modifier.weight(1.3f), Icons.Rounded.Check, 18) { acts.plan(tip.plan) }
            }
        }
        if (!d.coachBusy) (if (a == null) d.starters.take(4) else d.starters.take(2)).forEach { s -> T(s, 15.5, modifier = Modifier.tile(Soft, 22, s) { acts.ask(s) }.padding(horizontal = 15.dp, vertical = 12.dp)) }
    }
}

@Composable
private fun Change(fromDay: String, fromIcon: ImageVector, from: String, toDay: String, toIcon: ImageVector, to: String) = Row(Modifier.fillMaxWidth().tile(Color.White, 26).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Half(fromDay, fromIcon, from, Color.Transparent, Ink); Ic(Icons.AutoMirrored.Rounded.ArrowForward, 28, Blue, Modifier.padding(horizontal = 3.dp)); Half(toDay, toIcon, to, Ice, Blue)
}

@Composable
private fun RowScope.Half(day: String, icon: ImageVector, text: String, bg: Color, fg: Color) = Column(Modifier.weight(1f).tile(bg, 20).padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { T(day, 15, Mute, FontWeight.Medium, lines = 1); Ic(icon, 30, fg); T(text, 16, weight = FontWeight.Bold, lines = 1) }
