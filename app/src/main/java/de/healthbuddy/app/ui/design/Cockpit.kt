package de.healthbuddy.app.ui.design

import androidx.compose.ui.platform.LocalFocusManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.AiProvider
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

private val Bg = Color(0xFF0B0E10)
private val Card = Color(0xFF161B1F)
private val Btn = Color(0xFF222A2F)
private val Off = Color(0xFF2C3338)
private val Bar = Color(0xFF37424A)
private val Lime = Color(0xFFC6FF3D)
private val Cyan = Color(0xFF36D6FF)
private val Orange = Color(0xFFFF8A3D)
private val Violet = Color(0xFFB18CFF)
private val Mute = Color(0xFF9FB0B8)
private val Good = Color(0xFF2F4412)
private val Weak = Color(0xFF4A2A16)
private val Now = Color(0xFF1C3A44)
private val STAGES = listOf(Orange, Cyan, Color(0xFF5C6D9C), Violet)

@Composable
internal fun Cockpit(page: String, d: Dash, acts: Acts) = DesignText(FontFamily.Default, Color.White) {
    when (page) {
        "food" -> CkFood(d, acts)
        "weight" -> CkWeight(d, acts)
        "sleep" -> CkSleep(d, acts)
        "sport" -> CkSport(d, acts)
        else -> {
            val start = when (page) { "coach" -> 1; "week" -> 2; "tech" -> 3; else -> 0 }
            val pager = rememberPagerState(start) { 4 }
            val scope = rememberCoroutineScope()
            val go = { n: Int -> scope.launch { pager.animateScrollToPage(n) }; Unit }
            // von einer gewischten Seite führt Zurück erst zum Start
            BackHandler(enabled = page == "" && pager.currentPage > 0) { go(0) }
            val home = { if (page == "") go(0) else acts.back() }
            HorizontalPager(pager, Modifier.background(Bg)) { n ->
                when (n) { 0 -> CkHome(d, acts, go); 1 -> CkCoach(d, acts, home); 2 -> CkWeek(d, acts, home); else -> CkTech(d, acts, home) }
            }
        }
    }
}

@Composable
private fun Hd(title: String, sub: String, onHome: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    IconBox(Icons.Rounded.GridView, "Zum Start", 46, 15, Btn, Color.White, onClick = onHome)
    T(title, 25, weight = FontWeight.Bold, modifier = Modifier.padding(start = 13.dp).weight(1f), lines = 1)
    T(sub, 15, Mute, lines = 1)
}

@Composable
private fun C(modifier: Modifier = Modifier, label: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().tile(Card, 18, label, onClick).padding(horizontal = 15.dp, vertical = 13.dp), content = content)

@Composable
private fun RowScope.Num(title: String, value: String, sub: String, color: Color, onClick: (() -> Unit)? = null) = C(Modifier.weight(1f).fillMaxHeight(), title, onClick) {
    T(title, 15, Mute, lines = 1)
    Big(value, 26, weight = FontWeight.Bold)
    T(sub, 14.5, color, lines = 1)
}

/** Große Zahl mit Einheit links, zwei kurze Angaben rechts. */
@Composable
private fun Head(value: String, unit: String, right: String, color: Color) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
        Big(value, 68, weight = FontWeight.Bold)
        T(unit, 22, weight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 9.dp))
    }
    T(right, 17, color, align = TextAlign.End, modifier = Modifier.padding(bottom = 6.dp).widthIn(max = 160.dp))
}

@Composable
private fun Ends(a: String, b: String, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { T(a, 14.5, Mute, lines = 1); T(b, 14.5, Mute, lines = 1) }

private val DARK_SKIN get() = skinOf(de.healthbuddy.app.ui.AppDesign.COCKPIT)

// ---------- Start ----------

@Composable
private fun CkHome(d: Dash, acts: Acts, go: (Int) -> Unit) = Page(Bg, gap = 10, bottom = {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.weight(2f).heightIn(min = 70.dp).tile(Lime, 20, "Essen eintragen") { acts.eat(HealthConnectManager.guessMealType()) }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 31, Bg, label = "Essen eintragen") }
        listOf(Triple(Icons.Rounded.Mic, "Sagen", acts.speak), Triple(Icons.Rounded.QrCodeScanner, "Scannen", acts.scan), Triple(Icons.Rounded.PhotoCamera, "Foto", acts.camera)).forEach { (ic, t, a) ->
            Box(Modifier.weight(1f).heightIn(min = 70.dp).tile(Btn, 20, t, a), contentAlignment = Alignment.Center) { Ic(ic, 31, label = t) }
        }
    }
}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBox(Icons.Rounded.GridView, "Menü", 44, 15, Btn, Color.White, onClick = acts.menu)
        Box(Modifier.weight(1f))
        listOf("Coach", "Woche", "Technik").forEachIndexed { i, t ->
            T(t, 15, Mute, modifier = Modifier.tile(Color.Transparent, 12, t) { go(i + 1) }.padding(horizontal = 9.dp, vertical = 12.dp))
        }
    }
    NoticeStrip(d, Btn, Color.White, 14)
    Gauge(d, acts)
    DayStrip(DARK_SKIN, d) { acts.open("day:$it") }
    RowOf(12) {
        Tile("Gewicht", d.kg?.let { n1(it) } ?: "–", d.remaining?.let { "noch ${kgText(it)} kg" } ?: "eintragen", Lime, d.weights.takeLast(8).map { it.second }) { acts.open("weight") }
        Tile("Schlaf", d.sleepMin?.let { hm(it.toInt()) } ?: "–", d.sleepMin?.let { if (it >= d.sleepGoalH * 60 - 45) "genug" else "kurz" } ?: "keine Daten", if (d.sleepMin != null && d.sleepMin < d.sleepGoalH * 60 - 45) Orange else Cyan, d.last7.mapNotNull { d.sleepOn(it)?.toDouble() }) { acts.open("sleep") }
    }
    RowOf(12) {
        val todayMin = d.minutesOn(d.today)
        Tile("Training", if (todayMin > 0) "$todayMin min" else "–", d.workouts.maxByOrNull { it.minutes }?.title ?: "heute noch frei", Cyan, d.sportWeek(), d.steps) { acts.open("sport") }
        Tile("Erholung", d.recovery ?: "–", d.recoveryHint ?: "braucht Schlafdaten", if (d.recovery == "gut") Lime else Orange, emptyList()) { acts.classic("recovery") }
    }
    RowOf(12) {
        Tile("Stimmung", d.moodToday.ifEmpty { "–" }, d.moodSub, Lime, d.last7.mapNotNull { d.mind.on(it).mood?.toDouble() }) { acts.open("mood") }
        val c = d.cycle
        if (c != null) Tile("Zyklus", c.dayText, c.nextText, Coral, emptyList()) { acts.open("cycle") }
        else Tile("Durchatmen", "3 min", "sofort starten", Violet, emptyList()) { acts.open("breathe") }
    }
    RowOf(12) {
        Slim("${n0(d.steps.toDouble())} Schritte", acts.stepsInfo) {}
        Slim("${liters(d.waterMl)} Wasser", acts.waterInfo) {
            Box(Modifier.size(34.dp).tile(Btn, 11, "250 ml Wasser dazu") { acts.water(250) }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 22, Cyan, label = "250 ml Wasser dazu") }
        }
    }
    PulseDay(d, acts)
    RecentSport(DARK_SKIN, d, acts)
    Extras(DARK_SKIN, d, acts)
}

@Composable
private fun RowScope.Slim(text: String, onClick: () -> Unit, end: @Composable () -> Unit) =
    Row(Modifier.weight(1f).heightIn(min = 44.dp).tile(Card, 14, text, onClick).padding(start = 15.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) { T(text, 15, modifier = Modifier.weight(1f), lines = 1); end() }

@Composable
private fun RowScope.Tile(title: String, value: String, sub: String, color: Color, spark: List<Double>, steps: Long? = null, onClick: () -> Unit) =
    Box(Modifier.weight(1f).tile(Card, 18, title, onClick).padding(horizontal = 15.dp, vertical = 11.dp)) {
        Column {
            T(title, 15, Mute, lines = 1)
            Big(value, 28, weight = FontWeight.Bold)
            if (steps == null) T(sub, 14.5, color, lines = 1)
            else Row(verticalAlignment = Alignment.CenterVertically) { T(sub, 14.5, color, lines = 1, modifier = Modifier.weight(1f).padding(end = 5.dp)); StepsMark(steps, Color.White) }
        }
        // bei großer Schrift braucht der Text den Platz
        if (androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.25f) Spark(spark, color, Modifier.align(Alignment.BottomEnd).padding(bottom = 20.dp).size(50.dp, 30.dp))
    }

@Composable
private fun Gauge(d: Dash, acts: Acts) = Box(Modifier.fillMaxWidth().height(268.dp), contentAlignment = Alignment.TopCenter) {
    Canvas(Modifier.size(364.dp, 268.dp)) {
        val c = Offset(size.width / 2, 178.dp.toPx())
        val r = 176.dp.toPx()
        for (q in 0..60) {
            val t = Math.toRadians(150.0 + 4 * q)
            val on = q / 60f <= d.eatenShare && d.eaten > 0
            val len = (if (q % 5 == 0) 22 else 14).dp.toPx()
            val v = Offset(cos(t).toFloat(), sin(t).toFloat())
            drawLine(if (on) Lime else Off, c + v * r, c + v * (r - len), 4.dp.toPx())
        }
        val ri = 138.dp.toPx()
        val box = Offset(c.x - ri, c.y - ri); val s = Size(ri * 2, ri * 2); val st = Stroke(9.dp.toPx())
        drawArc(Off, 150f, 240f, false, box, s, style = st)
        if (d.protein > 0) drawArc(Orange, 150f, 240f * d.proteinShare, false, box, s, style = st)
    }
    Column(Modifier.padding(top = 92.dp).width(236.dp).tile(Color.Transparent, 40, "Heute im Einzelnen", acts.todayInfo), horizontalAlignment = Alignment.CenterHorizontally) {
        Big(d.leftBig, 64, weight = FontWeight.Bold, align = TextAlign.Center)
        T(if (d.simple) d.leftWord else "${d.leftWord} von ${n0(d.budget)}", 17, Lime, lines = 1)
        T(
            if (d.simple) (if (d.proteinShare >= 0.95f) "genug Eiweiß" else "Eiweiß ist noch offen") else "${n0(d.protein)} von ${d.proteinGoal} g Eiweiß",
            17, Orange, lines = 1, modifier = Modifier.padding(top = 6.dp).tile(Color.Transparent, 12, "Eiweiß") { acts.classic("protein") }.padding(8.dp),
        )
    }
}

@Composable
private fun PulseDay(d: Dash, acts: Acts) = Column(Modifier.fillMaxWidth().tile(Color.Transparent, 12, "Heute im Einzelnen", acts.todayInfo)) {
    Row(Modifier.fillMaxWidth()) {
        T(if (d.pulse.isEmpty()) "Dein Tag, noch ohne Pulswerte" else "Dein Tag in Pulsschlägen", 15, Mute, modifier = Modifier.weight(1f))
        d.pulse.lastOrNull()?.let { T("${it.second}", 15, Cyan) }
    }
    Canvas(Modifier.fillMaxWidth().height(82.dp)) {
        val x = { min: Int -> min / 1440f * size.width }
        val base = size.height - 2.dp.toPx()
        drawLine(Off, Offset(0f, base), Offset(size.width, base), 2.dp.toPx())
        d.foods.map { it.time.atZone(ZoneId.systemDefault()).toLocalTime().let { t -> t.hour * 60 + t.minute } }.distinctBy { it / 30 }.forEach {
            drawLine(Lime, Offset(x(it), 4.dp.toPx()), Offset(x(it), base), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())))
        }
        if (d.pulse.size > 1) {
            val lo = d.pulse.minOf { it.second } - 8f; val hi = maxOf(d.pulse.maxOf { it.second }.toFloat(), lo + 60)
            val p = Path()
            d.pulse.forEachIndexed { i, (m, b) ->
                val y = base - (b - lo) / (hi - lo) * (base - 4.dp.toPx())
                // Lücken über eine Stunde (Uhr nicht getragen) nicht verbinden
                if (i == 0 || m - d.pulse[i - 1].first > 60) p.moveTo(x(m), y) else p.lineTo(x(m), y)
            }
            drawPath(p, Cyan, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { listOf("0 Uhr", "6", "12", "18", "24").forEach { T(it, 13, Mute) } }
}

// ---------- Essen ----------

@Composable
private fun CkFood(d: Dash, acts: Acts) {
    var query by rememberSaveable { mutableStateOf(d.typed ?: "") }
    val keys = LocalFocusManager.current
    var sel by rememberSaveable { mutableIntStateOf(0) }
    var typed by rememberSaveable { mutableStateOf("") }
    val items = d.basket.items
    val i = sel.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    // „Noch etwas dazu“: Auswahl statt Zahlenfeld, bis etwas gewählt ist
    var more by rememberSaveable { mutableStateOf(false) }
    val port = rememberPort()
    OnFoodStep(d, port) { sel = items.lastIndex; typed = ""; more = it; query = "" }
    d.hand?.let { HandPage(it, d, acts); return }
    BackHandler(enabled = more && items.isNotEmpty()) { more = false }
    val amount = remember(items, i) { items.getOrNull(i)?.let { Amounts(it.food) } }
    fun set(n: Double) { amount?.let { acts.basket(d.basket.replace(i, it.with(n))) } }
    fun key(k: String) {
        typed = when (k) { "" -> typed.dropLast(1); "," -> if ("," in typed || typed.isEmpty()) typed else "$typed,"; else -> (typed + k).take(5) }
        typed.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { set(it) }
    }
    fun pick(t: FoodTemplate) { acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); sel = items.size; typed = ""; more = false; query = ""; keys.clearFocus() }
    val submit = { if (query.isNotBlank()) { acts.search(query); sel = items.size; typed = ""; more = false; query = ""; keys.clearFocus() } }
    Page(Bg, gap = 11, port = port, bottom = { if (items.isNotEmpty() && query.isBlank()) WideButton("Eintragen", 64, 20, Lime, Bg, size = 21, onClick = acts.saveBasket) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("${HealthConnectManager.mealName(d.meal)}, ${if (d.basket.isEmpty) (if (d.forDay == d.today) clock(d.now) else clock(de.healthbuddy.app.food.EntryDay.usualTime(d.meal))) else clock(java.time.Instant.ofEpochMilli(d.basket.at))}", 19, Mute, modifier = Modifier.weight(1f).tile(Color.Transparent, 10, "Mahlzeit und Uhrzeit ändern", acts.basketDetails).padding(vertical = 8.dp), lines = 1)
            IconBox(Icons.Rounded.Close, "Schließen", 44, 14, Color.Transparent, Color.White, 28, onClick = acts.back)
        }
        if (!d.simple) T("${dayShort(d.forDay, d.today)} ${d.eatenOf(d.forDay)}", 15, lines = 1)
        if (query.isBlank()) EntryDayRow(DARK_SKIN, d, acts)
        Row(Modifier.fillMaxWidth().height(60.dp).border(2.dp, Lime, RoundedCornerShape(18.dp)).padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Ic(Icons.Rounded.Search, 25)
            Line(query, { query = it }, FIND_HINT, Color.White, Mute, 18, Modifier.weight(1f).padding(horizontal = 9.dp), onDone = submit)
            if (query.isBlank()) IconBox(Icons.Rounded.Mic, "Sagen", 46, 14, Color.Transparent, Color.White, onClick = acts.speak)
            else IconBox(Icons.AutoMirrored.Rounded.Send, "Dazulegen", 46, 14, Lime, Bg, onClick = submit)
        }
        if (query.isNotBlank()) { FindHits(DARK_SKIN, query, d, acts, { query = "" }, submit, ::pick); return@Page }
        val hits = d.often.filter { it.key !in d.basket.keys }
        if (items.isEmpty() || more) {
            hits.take(7).takeIf { it.isNotEmpty() }?.let { list ->
                T("Oft bei dir", 15, Mute)
                C { list.forEachIndexed { n, t ->
                    if (n > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Off))
                    Row(Modifier.fillMaxWidth().tile(Color.Transparent, 8, "${t.name} dazulegen") { pick(t) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dish(t.name, 38, fallback = Mute)
                        T(t.name, 17, modifier = Modifier.weight(1f).padding(horizontal = 11.dp), lines = 2)
                        T(d.num(t.kcal), 16, Mute); Ic(Icons.Rounded.Add, 24, Lime, Modifier.padding(start = 8.dp))
                    }
                } }
            }
            RowOf(9) {
                listOf("Foto" to acts.camera, "Scan" to acts.scan, "Rezept" to acts.recipes, "Alle" to acts.allDishes).forEach { (t, a) ->
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).tile(Btn, 14, t, a), contentAlignment = Alignment.Center) { T(t, 16) }
                }
            }
            MoreWays(DARK_SKIN, d, acts)
        }
        if (items.isNotEmpty()) {
            Column {
                Row(Modifier.padding(bottom = 5.dp)) {
                    Box(Modifier.weight(1f)); T("Menge", 14, Mute, modifier = Modifier.width(88.dp), align = TextAlign.End)
                    if (!d.simple) { T("kcal", 14, Mute, modifier = Modifier.width(58.dp), align = TextAlign.End); T("Eiweiß", 14, Mute, modifier = Modifier.width(56.dp), align = TextAlign.End) }
                }
                items.forEachIndexed { n, it ->
                    val a = remember(it) { Amounts(it.food) }
                    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).tile(if (n == i) Color(0xFF1D2A10) else Color.Transparent, 10, "Menge ändern") { sel = n; typed = ""; more = false }.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(a.base, 17.5, modifier = Modifier.weight(1f), lines = 2)
                        T(a.text, 17, if (n == i) Lime else Color.White, modifier = Modifier.width(88.dp), align = TextAlign.End, lines = 1)
                        if (!d.simple) { T(n0(it.food.kcal), 17, modifier = Modifier.width(52.dp), align = TextAlign.End); T(if (it.food.proteinUnknown) "–" else d.gram(it.food.proteinG), 17, Orange, modifier = Modifier.width(56.dp), align = TextAlign.End) }
                    }
                }
            }
            if (!d.simple) C { Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                val after = d.afterLeft
                listOf(Triple("Zusammen", n0(d.basket.kcal), Color.White), Triple(if (after >= 0) "Danach frei" else "Über Plan", n0(kotlin.math.abs(after)), Lime), Triple(if (d.forDay == d.today) "Eiweiß heute" else "Eiweiß am Tag", "${n0(d.proteinOn(d.forDay) + d.basket.proteinG)} g", Orange)).forEach { (t, v, c) ->
                    Column { T(t, 15, Mute); T(v, 29, c, FontWeight.Bold) }
                }
            } }
            if (amount != null && !more) {
                val m = rememberMeasures(d, i, amount)
                MeasureRow(DARK_SKIN, m) { typed = ""; acts.basket(d.basket.replace(i, it)) }
                RowOf(9) {
                    amount.quick.forEach { q -> Box(Modifier.weight(1f).heightIn(min = 42.dp).tile(Btn, 14, "Menge $q") { typed = ""; set(q) }, contentAlignment = Alignment.Center) { T(n1(q).removeSuffix(",0"), 17) } }
                    editValues(d, acts, i, amount, m)?.let { Box(Modifier.weight(1f).heightIn(min = 42.dp).tile(Btn, 14, "Werte ändern", it), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Edit, 21, label = "Werte ändern") } }
                    Box(Modifier.weight(1f).heightIn(min = 42.dp).tile(Btn, 14, "${amount.base} entfernen") { typed = ""; acts.basket(d.basket.removeAt(i)) }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Close, 22, Orange, label = "Entfernen") }
                }
                listOf("123", "456", "789", ",0<").forEach { r ->
                    RowOf(9) { r.forEach { k ->
                        val v = if (k == '<') "" else "$k"
                        Box(Modifier.weight(1f).heightIn(min = 54.dp).tile(Card, 16, if (k == '<') "Löschen" else v) { key(v) }, contentAlignment = Alignment.Center) {
                            if (k == '<') Ic(Icons.AutoMirrored.Rounded.Backspace, 26, label = "Löschen") else T(v, 26)
                        }
                    } }
                }
            }
        }
    }
}

// ---------- Gewicht ----------

@Composable
private fun CkWeight(d: Dash, acts: Acts) = Page(Bg, bottom = { WideButton("Gewicht eintragen", 64, 20, Lime, Bg, icon = Icons.Rounded.Add, onClick = acts.weightInfo) }) {
    Hd("Gewicht", d.weights.firstOrNull()?.let { "seit ${dayMonth(it.first)}" } ?: "", acts.back)
    Head(d.kg?.let { n1(it) } ?: "–", "kg", listOfNotNull(d.achieved?.let { signed(if (d.gain) it else -it) + " kg" }, d.remaining?.let { "noch ${n1(it)}" }).joinToString("\n"), Lime)
    C {
        if (d.weights.size < 2) T("Ab dem zweiten Wiegen siehst du hier deinen Weg.", 16, Mute)
        WeightPath(d, Lime, Color(0x1CC6FF3D), Mute, Color.White, Modifier.fillMaxWidth().height(if (d.weights.size < 2) 0.dp else 226.dp))
        pathLabels(d)?.let { (a, b) -> Ends(a, b, Modifier.padding(top = 6.dp)) }
    }
    val t = d.trend
    RowOf {
        Num("Trend", paceText(t?.perWeek), "kg je Woche", Lime) { acts.classic("trend") }
        Num(if (d.targetKg > 0) "Ziel ${kgText(d.targetKg)}" else "Ziel", t?.forecast?.let { dayMonth(it) } ?: "offen", if (t?.forecast != null) "bei diesem Tempo" else "noch keine Prognose", Cyan) { acts.classic("trend") }
    }
    if (!d.simple) RowOf {
        Num("Verbrauch", t?.tdee?.let { n0(it.toDouble()) } ?: "–", if (t?.tdee != null) "kcal am Tag" else "braucht mehr Tage", Cyan) { acts.classic("trend") }
        Num("Gegessen", t?.avgIntake?.let { n0(it.toDouble()) } ?: "–", "im Schnitt", Orange) { acts.classic("trend") }
    }
    C(label = "Körper und Fotos", onClick = { acts.tab(2, null) }) {
        if (d.girths.isEmpty()) T("Umfang messen und Fotos ansehen ›", 16)
        else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { d.girths.forEach { (n, v) -> Column(Modifier.weight(1f)) { T(n, 15, Mute); T(signed(v).removeSuffix(",0"), 20, weight = FontWeight.Bold) } } }
            T("cm seit dem Start", 14.5, Mute, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

// ---------- Schlaf ----------

@Composable
private fun CkSleep(d: Dash, acts: Acts) {
    val night = d.sleep?.night
    Page(Bg, bottom = { WideButton(if (d.bedReminder) "Erinnerung um ${d.reminderAt} ist an" else "Erinnere mich um ${d.reminderAt}", 60, 20, if (d.bedReminder) Btn else Lime, if (d.bedReminder) Color.White else Bg, icon = Icons.Rounded.Bedtime) { acts.bedReminder(!d.bedReminder) } }) {
        Hd("Schlaf", night?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "", acts.back)
        Head(d.sleepMin?.let { hm(it.toInt()) } ?: "–", "h", d.sleepVs?.first?.replace("unter ", "unter\n")?.replace("über ", "über\n") ?: "noch kein Vergleich", if (d.sleepVs?.second == false) Orange else Lime)
        if (night != null && night.hasStages) {
            C(label = "Schlafanalyse", onClick = { acts.classic("sleep") }) { Row {
                Column(Modifier.width(48.tall()).height(116.dp).padding(end = 4.dp), verticalArrangement = Arrangement.SpaceAround) { listOf("wach", "REM", "leicht", "tief").forEach { T(it, 13.5, Mute, lines = 1) } }
                Hypno(night.stages, STAGES, Modifier.weight(1f).height(116.dp))
            } }
            RowOf { StageSum.of(night).forEachIndexed { n, (t, m) ->
                C(Modifier.weight(1f)) { Box(Modifier.size(26.dp, 6.dp).clip(CircleShape).background(STAGES[listOf(3, 1, 2)[n]])); T(hm(m), 21, weight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp)); T(t, 14, Mute) }
            } }
        } else if (night == null && d.sleepMin == null) C { T("Sobald deine Uhr eine Nacht gemessen hat, steht sie hier.", 16, Mute) }
        C(label = "Schlafanalyse", onClick = { acts.classic("sleep") }) {
            T("Letzte 7 Nächte, Ziel ${kgText(d.sleepGoalH.toDouble())} h", 15, Mute, modifier = Modifier.padding(bottom = 12.dp))
            Bars(d.last7.map { d.sleepOn(it)?.div(60.0) }, d.last7.map { it.short }, 140, Bar, if (d.sleepVs?.second == false) Orange else Lime, 6, radius = 5, goal = d.sleepGoalH.toDouble(), goalColor = Lime, labelSize = 14)
        }
        C(label = "Erholung", onClick = { acts.classic("recovery") }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { T("Erholung ${d.recovery ?: "noch offen"}", 19, weight = FontWeight.Bold); T(d.recoveryHint ?: "", 15, Mute, lines = 1) }
            Row(Modifier.padding(top = 9.dp).height(12.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf("niedrig" to Orange, "mittel" to Orange, "gut" to Lime).forEach { (w, c) -> Box(Modifier.weight(1f).fillMaxHeight().background(if (d.recovery == w) c else Off)) }
            }
            Ends(night?.restingHr?.let { "Ruhepuls $it" } ?: "", night?.hrvMs?.let { h -> "HRV ${n0(h)} ms" + (d.sleep?.hrvBaseline?.let { ", sonst ${n0(it)}" } ?: "") } ?: "", Modifier.padding(top = 8.dp))
        }
        RecentNights(DARK_SKIN, d, acts)
    }
}

internal object StageSum {
    fun of(n: de.healthbuddy.app.analysis.SleepNight): List<Pair<String, Int>> = listOf(
        "tief" to n.minutesIn(de.healthbuddy.app.analysis.SleepStage.DEEP), "REM" to n.minutesIn(de.healthbuddy.app.analysis.SleepStage.REM), "leicht" to n.minutesIn(de.healthbuddy.app.analysis.SleepStage.LIGHT),
    )
}

// ---------- Sport ----------

@Composable
private fun CkSport(d: Dash, acts: Acts) = Page(Bg, bottom = { WideButton("Training starten", 64, 20, Lime, Bg, icon = Icons.Rounded.PlayArrow) { acts.open("start") } }) {
    val w = d.lastTraining
    Hd(w?.type ?: "Sport", d.trainingWhen() ?: "", acts.back)
    if (w == null) C { T("Noch kein Training in den letzten Wochen. Die Uhr trägt von selbst ein, oder du trägst es unter „Training starten“ nach.", 16, Mute) }
    else {
        Head("${w.minutes}", "min", listOfNotNull(w.distanceKm?.let { "${n1(it)} km" }, w.kcal?.let { "${n0(it.toDouble())} kcal" }).joinToString("\n"), Cyan)
        if (w.hrPerMin.size > 1) C(label = "Training im Einzelnen", onClick = { acts.session(w) }) {
            T("Puls, im Schnitt ${w.avgHr}", 15, Mute, modifier = Modifier.padding(bottom = 6.dp))
            Spark(w.hrPerMin.map { it.toDouble() }, Cyan, Modifier.fillMaxWidth().height(110.dp))
        }
        val z = d.zoneMinutes(w)
        if (z.isNotEmpty()) C(label = "Training im Einzelnen", onClick = { acts.session(w) }) {
            val names = listOf("leicht", "locker", "zügig", "hart", "Maximum"); val cols = listOf(Cyan, Lime, Color(0xFFFFD23F), Orange, Color(0xFFFF4D6D))
            (4 downTo 0).forEach { n -> Row(Modifier.heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                T("${n + 1}", 16.5, cols[n], FontWeight.Bold, Modifier.width(22.dp)); T(names[n], 16.5, modifier = Modifier.width(88.dp), lines = 1)
                Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(Btn)) { Box(Modifier.fillMaxWidth(z[n] / z.max().coerceAtLeast(1).toFloat()).height(14.dp).clip(RoundedCornerShape(4.dp)).background(cols[n])) }
                T("${z[n]} min", 16, modifier = Modifier.width(62.dp), align = TextAlign.End)
            } }
        }
    }
    val wk = d.sportWeek()
    C(label = "Sportanalyse", onClick = { acts.classic("sport") }) {
        T("Letzte 7 Tage: ${n0(wk.sum())} min, ${d.strengthWeek()} × Kraft", 15, Mute, modifier = Modifier.padding(bottom = 8.dp))
        Bars(wk, d.last7.map { it.short }, 92, Bar, Cyan, 6, radius = 5, top = wk.map { if (it > 0) n0(it) else "" }, labelSize = 14)
    }
    NowStrip(DARK_SKIN, d, acts)
    RecentSport(DARK_SKIN, d, acts, skipLast = true)
}

// ---------- Coach ----------

@Composable
private fun CkCoach(d: Dash, acts: Acts, onHome: () -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank() && !d.coachBusy) { acts.ask(q); q = "" } }
    Page(Bg, bottom = {
        Row(Modifier.fillMaxWidth().height(62.dp).border(2.dp, Lime, RoundedCornerShape(20.dp)).padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, if (d.coachBusy) "Der Coach überlegt …" else "Frag etwas", Color.White, Mute, 18, Modifier.weight(1f), onDone = send)
            AskButton(q, d.coachBusy, acts, 46, 14, Lime, Bg, 25, send)
        }
    }) {
        Hd("Coach", "kennt deine Werte", onHome)
        val list = d.coach.takeLast(4)
        if (list.isEmpty()) {
            T("Frag, was du wissen willst. Zum Beispiel:", 16, Mute)
            d.starters.forEach { s -> C(label = s, onClick = { acts.ask(s) }) { T(s, 17.5) } }
        }
        list.forEachIndexed { n, m ->
            if (m.fromUser) T(m.text, 18, weight = FontWeight.Medium, modifier = Modifier.align(Alignment.End).widthIn(max = 300.dp).tile(Btn, 20).padding(horizontal = 16.dp, vertical = 12.dp))
            else C(label = "Ganze Antwort mit Quellen", onClick = { acts.classic("coach") }) {
                val v = remember(m) { CoachView(m) }
                if (v.head.isNotEmpty()) T(v.head, if (v.head.length <= 26) 32 else 22, Lime, FontWeight.Bold)
                if (v.body.isNotEmpty()) T(v.body, 17, weight = FontWeight.Medium, line = 23.5, modifier = Modifier.padding(top = 4.dp))
                v.lines.forEach { T("· $it", 16, Color(0xFFCFD8DC), FontWeight.Medium, Modifier.padding(top = 5.dp), line = 22) }
                if (n == list.lastIndex) Facts(d).forEach { (ic, t, x, c) -> FactRow(ic, t, x, c) }
            }
        }
        if (d.coachBusy) T("Der Coach überlegt …", 16, Mute)
        if (d.ideas.isNotEmpty() && (d.proteinLeft > 20 || d.gain)) C {
            T(if (d.proteinLeft > 20) "Etwas mit viel Eiweiß" else "Passt heute noch", 22, weight = FontWeight.Bold)
            if (!d.simple && d.proteinLeft > 0) T("Dir fehlen noch ${n0(d.proteinLeft)} g", 15, Mute, modifier = Modifier.padding(bottom = 6.dp))
            d.ideas.take(3).forEach { s -> Row(Modifier.fillMaxWidth().tile(Color.Transparent, 8, s.template.name) { acts.eat(HealthConnectManager.guessMealType()); acts.basket(d.basket.add(listOf(BasketItem(s.template)), HealthConnectManager.guessMealType())) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Dish(s.template.name, 40, fallback = Mute); T(s.template.name, 16.5, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), lines = 2); T(d.gram(s.template.proteinG), 16.5, Orange, FontWeight.Bold)
            } }
        }
    }
}

internal class Fact(val icon: ImageVector, val title: String, val value: String, val color: Color) {
    operator fun component1() = icon; operator fun component2() = title; operator fun component3() = value; operator fun component4() = color
}

/** Messwerte von heute, die der Coach kennt. */
private fun Facts(d: Dash): List<Fact> = listOfNotNull(
    d.sleepMin?.let { Fact(Icons.Rounded.Bedtime, "Schlaf", "${hm(it.toInt())} h", if (d.sleepVs?.second == false) Orange else Cyan) },
    d.sleep?.let { s -> s.night.hrvMs?.let { h -> Fact(Icons.Rounded.MonitorHeart, "HRV", s.hrvBaseline?.let { "${n0(h)} ms, sonst ${n0(it)}" } ?: "${n0(h)} ms", Orange) } },
    d.minutesOn(d.today).takeIf { it > 0 }?.let { Fact(Icons.AutoMirrored.Rounded.DirectionsRun, "Heute schon", "$it min", Cyan) },
)

@Composable
private fun FactRow(ic: ImageVector, t: String, v: String, c: Color) = Column {
    Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(Off))
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Ic(ic, 24, c); T(t, 16, modifier = Modifier.weight(1f).padding(start = 10.dp)); T(v, 16.5, weight = FontWeight.Bold) }
}

// ---------- Woche ----------

private class WeekRow(val label: String, val now: Boolean, val cells: List<Triple<String, Color, LocalDate>>)

@Composable
private fun CkWeek(d: Dash, acts: Acts, onHome: () -> Unit) {
    var month by rememberSaveable { mutableStateOf(false) }
    val rows = remember(d, month) { if (month) monthRows(d) else dayRows(d) }
    Page(Bg, bottom = {
        RowOf(8) { listOf("Woche", "Monat", "Alles").forEachIndexed { n, t ->
            val on = (n == 1) == month && n < 2
            Box(Modifier.weight(1f).heightIn(min = 52.dp).tile(if (on) Lime else Btn, 14, t) { if (n == 2) acts.tab(1, null) else month = n == 1 }, contentAlignment = Alignment.Center) { T(t, 16.5, if (on) Bg else Color.White, FontWeight.Bold) }
        } }
    }) {
        Hd(if (month) "4 Wochen" else "Woche", if (month) "Schnitt je Tag" else "${d.last7.first().dayOfMonth}. bis ${dayMonth(d.today)}", onHome)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { Box(Modifier.width(if (month) 50.dp else 34.dp)); listOf("kcal", "Eiweiß", "Schlaf", "Sport", "kg").forEach { T(it, 14, Mute, modifier = Modifier.weight(1f), align = TextAlign.Center) } }
            rows.forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                T(r.label, 15.5, if (r.now) Lime else Color.White, FontWeight.Bold, Modifier.width(if (month) 50.dp else 34.dp), lines = 1)
                r.cells.forEach { (t, c, day) -> Box(Modifier.weight(1f).heightIn(min = 50.dp).tile(c, 9, "Tag ansehen", if (month) null else ({ acts.dayInfo(day) })), contentAlignment = Alignment.Center) { T(t, 15.5, weight = FontWeight.Bold, lines = 1) } }
            } }
        }
        RowOf {
            val logged = d.last7.dropLast(1).map { d.eatenOn(it) }.filter { it > 0 }
            if (!d.simple) Num("kcal je Tag", if (logged.isEmpty()) "–" else n0(logged.average()), "Ziel ${n0(d.kcalGoal.toDouble())} plus Sport", Lime)
            Num("Gewicht", d.week?.weightChange?.let { signed(it) + " kg" } ?: "–", "gegen die Vorwoche", Lime) { acts.open("weight") }
        }
        d.week?.let { w -> C(label = "Wochenbericht", onClick = { acts.classic("week") }) { T("Das lief gut", 18, weight = FontWeight.Bold); T(w.praise, 16.5, Color(0xFFCFD8DC), FontWeight.Medium, Modifier.padding(top = 3.dp), line = 22.5) } }
    }
}

private fun cellsOf(d: Dash, day: LocalDate, now: Boolean, kcal: Double, prot: Double, sleep: Int?, sport: Int, kg: Double?, kcalOk: Boolean?): List<Triple<String, Color, LocalDate>> {
    val col = { ok: Boolean? -> if (ok == null) Card else if (ok) Good else Weak }
    val pOk = if (kcal < 1) null else prot >= d.proteinGoal * 0.8
    val word = { ok: Boolean? -> if (ok == null) "·" else if (ok) "gut" else "naja" }
    return listOf(
        Triple(if (kcal < 1) "·" else if (d.simple) word(kcalOk) else n0(kcal), if (now && kcal >= 1) Now else col(kcalOk), day),
        Triple(if (kcal < 1) "·" else if (d.simple) word(pOk) else n0(prot), if (now && kcal >= 1) Now else col(pOk), day),
        Triple(sleep?.let { hm(it) } ?: "·", col(sleep?.let { it >= d.sleepGoalH * 60 - 45 }), day),
        Triple(if (sport > 0) "$sport" else "·", if (sport > 0) Good else Card, day),
        Triple(kg?.let { n1(it) } ?: "·", Card, day),
    )
}

private fun dayRows(d: Dash) = d.last7.map { WeekRow(it.short, it == d.today, cellsOf(d, it, it == d.today, d.eatenOn(it), d.proteinOn(it), d.sleepOn(it), d.minutesOn(it), d.kgOn(it), d.kcalOk(it))) }

private fun monthRows(d: Dash) = (3 downTo 0).map { k ->
    val days = (6 downTo 0).map { d.today.minusDays(it + 7L * k) }
    val eaten = days.filter { d.eatenOn(it) > 0 && it != d.today }
    val kcal = eaten.map { d.eatenOn(it) }.ifEmpty { listOf(0.0) }.average()
    val ok = eaten.takeIf { it.isNotEmpty() }?.let { l -> l.count { d.kcalOk(it) == true } * 2 >= l.size }
    WeekRow("${days.first().dayOfMonth}.${days.first().monthValue}.", k == 0, cellsOf(d, days.last(), false, kcal, eaten.map { d.proteinOn(it) }.ifEmpty { listOf(0.0) }.average(), days.mapNotNull { d.sleepOn(it) }.takeIf { it.isNotEmpty() }?.average()?.toInt(), days.sumOf { d.minutesOn(it) }, days.mapNotNull { d.kgOn(it) }.takeIf { it.isNotEmpty() }?.average(), ok))
}

// ---------- Technik ----------

@Composable
private fun CkTech(d: Dash, acts: Acts, onHome: () -> Unit) = Page(Bg) {
    Hd("Technik", d.version, onHome)
    d.costs?.let { c -> C(label = "KI und Kosten", onClick = { acts.tab(3, "costs") }) {
        T("KI-Kosten in diesem Monat", 15, Mute)
        Row(verticalAlignment = Alignment.Bottom) { T("${usd(c.monthUsd)} $", 42, weight = FontWeight.Bold); T("von ${usd(c.limitUsd)} $ Grenze", 15, Mute, modifier = Modifier.padding(start = 10.dp, bottom = 9.dp)) }
        Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(14.dp).clip(CircleShape).background(Off)) { Box(Modifier.fillMaxWidth(c.monthShare.toFloat().coerceIn(0f, 1f)).height(14.dp).background(Lime)) }
        Ends("heute ${usd(c.todayUsd)} $", if (c.monthRequests == 1) "1 Anfrage" else "${c.monthRequests} Anfragen", Modifier.padding(top = 8.dp))
    } }
    C {
        T("Wer rechnet?", 15, Mute, modifier = Modifier.padding(bottom = 9.dp))
        RowOf(8) { listOf(Triple(AiProvider.AUTO, "Auto", "wählt selbst"), Triple(AiProvider.NANO, "Handy", "ohne Netz"), Triple(AiProvider.GROQ, "Groq", "schnell"), Triple(AiProvider.CLOUD, "Gemini", "genauer")).forEach { (p, t, s) ->
            val on = p == d.provider
            Column(Modifier.weight(1f).heightIn(min = 68.dp).tile(if (on) Lime else Btn, 14, t) { acts.provider(p) }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { T(t, 16.5, if (on) Bg else Color.White, FontWeight.Bold, lines = 1); T(s, 12, if (on) Bg else Color.White, FontWeight.Medium, lines = 1) }
        } }
    }
    C {
        Switch("Neue Essensfotos", "fragt nach jedem Foto", d.watchPhotos) { acts.tab(3, null) }
        Switch("Erinnerung ans Bett", "abends um ${d.reminderAt}", d.bedReminder) { acts.bedReminder(!d.bedReminder) }
    }
    listOf(Triple(Icons.Rounded.Backup, "Daten sichern" to "alles in einer Datei", { acts.tab(3, "backup") }), Triple(Icons.Rounded.SystemUpdate, (if (d.updateReady) "Neue Version laden" else "Nach Updates schauen") to "jetzt läuft ${d.version.ifEmpty { "die neueste" }}", acts.update), Triple(Icons.Rounded.GridView, "Alle Einstellungen" to "auch das Design wechseln", { acts.tab(3, null) })).forEach { (ic, t, a) ->
        C(label = t.first, onClick = a) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(ic, 28, Cyan); Column(Modifier.padding(start = 12.dp)) { T(t.first, 17.5, weight = FontWeight.Bold); T(t.second, 15, Mute) } } }
    }
}

private fun usd(v: Double) = String.format(java.util.Locale.GERMANY, "%.2f", v)

@Composable
private fun Switch(t: String, s: String, on: Boolean, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).tile(Color.Transparent, 12, t, onClick), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { T(t, 17.5, weight = FontWeight.Bold); T(s, 15, Mute) }
    Toggle(on, Lime, Bar, Bg)
}

@Composable
internal fun Toggle(on: Boolean, onColor: Color, offColor: Color, knob: Color) =
    Box(Modifier.size(52.dp, 30.dp).clip(CircleShape).background(if (on) onColor else offColor).padding(4.dp), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) { Box(Modifier.size(22.dp).clip(CircleShape).background(knob)) }
