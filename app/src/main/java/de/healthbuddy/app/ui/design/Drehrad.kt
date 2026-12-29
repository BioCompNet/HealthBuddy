package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val Ink = Color(0xFF173B35)
private val Red = Color(0xFFF4502F)
private val Yellow = Color(0xFFFFC83D)
private val Blue = Color(0xFFA9C7F5)
private val Pink = Color(0xFFF7A8C4)
private val Green = Color(0xFF2F7D6B)
private val Sand = Color(0xFFFCE9D2)

internal class Spoke(val label: String, val icon: ImageVector, val color: Color, val tint: Color = Sand, val value: String = "")

private const val ALL = 0
private const val EAT = 1
private const val SPORT = 2
private const val WEIGHT = 3
private const val COACH = 4
private const val SLEEP = 5

/** Themen des Rads, jedes mit seinem Wert von heute: so steht das Wichtigste schon auf dem Rad. */
private fun topics(d: Dash) = listOf(
    Spoke("Überblick", Icons.Rounded.Dashboard, Color(0xFFFFF7EA)),
    Spoke("Essen", Icons.Rounded.Restaurant, Red, value = if (d.simple) "" else n0(d.eaten)),
    Spoke("Sport", Icons.Rounded.FitnessCenter, Yellow, Color(0xFFFFEDB8), d.minutesOn(d.today).let { if (it > 0) "$it min" else "" }),
    Spoke("Gewicht", Icons.Rounded.MonitorWeight, Pink, Color(0xFFFDE1EB), d.kg?.let { n1(it) } ?: ""),
    Spoke("Coach", Icons.AutoMirrored.Rounded.Chat, Green, Color(0xFFD2EBE0)),
    Spoke("Schlaf", Icons.Rounded.Bedtime, Blue, Color(0xFFDDE9FC), d.sleepMin?.let { hm(it.toInt()) } ?: ""),
)
private val WAYS = listOf(
    Spoke("Tippen", Icons.Rounded.Keyboard, Blue), Spoke("Foto", Icons.Rounded.PhotoCamera, Yellow), Spoke("Sagen", Icons.Rounded.Mic, Red),
    Spoke("Scan", Icons.Rounded.QrCodeScanner, Pink), Spoke("Rezept", Icons.AutoMirrored.Rounded.MenuBook, Green),
)

@Composable
internal fun Drehrad(page: String, d: Dash, acts: Acts) = DesignText(Bricolage, Ink) {
    when {
        page == "food" -> DrFood(d, acts)
        page == "week" || page.startsWith("day") -> DrDays(d, acts, dateIn(page) ?: d.today)
        else -> DrHome(page, d, acts)
    }
}

/** Oben der Inhalt, unten fest das Rad. */
@Composable
private fun Frame(tint: Color, gap: Int = 14, wheel: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val bg by animateColorAsState(tint, label = "Grund")
    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(gap.dp), content = content)
        wheel()
    }
}

/**
 * Das Rad. Drehen wählt aus, ein Tipp auf ein Feld ebenso ([onTap] überschreibt das), die Mitte ist die große Taste.
 * Die Felder laufen im Kreis, egal wie viele es sind.
 */
@Composable
private fun Wheel(items: List<Spoke>, sel: Int, onSel: (Int) -> Unit, hub: ImageVector, hubLabel: String, onHub: () -> Unit, onTap: ((Int) -> Unit)? = null, onLong: () -> Unit = {}, loop: Boolean = true) {
    val step = 38f
    val rot = remember(items.size) { Animatable(sel.toFloat()) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val select by rememberUpdatedState(onSel); val tap by rememberUpdatedState(onTap); val long by rememberUpdatedState(onLong); val press by rememberUpdatedState(onHub)
    // ohne [loop] hat das Rad einen Anfang und ein Ende (Tage: nach heute kommt nichts mehr)
    fun mod(k: Int) = if (loop) ((k % items.size) + items.size) % items.size else k.coerceIn(0, items.size - 1)
    fun there(k: Int) = loop || k in items.indices
    LaunchedEffect(sel, items.size) {
        // kürzester Weg um das Rad
        val n = items.size; val at = rot.value
        var diff = if (loop) (sel - at) % n else sel - at
        if (!loop) Unit else if (diff > n / 2f) diff -= n else if (diff < -n / 2f) diff += n
        if (abs(diff) > 0.001f) rot.animateTo(at + diff)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(312.dp).clipToBounds()) {
        val cx = maxWidth / 2; val cy = 284.dp
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(items.size) {
                    val c = Offset(cx.toPx(), cy.toPx())
                    detectTapGestures(
                        onLongPress = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); long() },
                        onTap = { p ->
                            val v = p - c
                            val r = hypot(v.x, v.y)
                            if (r < 84.dp.toPx()) press()
                            else if (r < 290.dp.toPx()) {
                                val k = (rot.value + (Math.toDegrees(atan2(v.y, v.x).toDouble()) + 90).toFloat() / step).roundToInt()
                                if (!there(k)) Unit else if (tap != null) tap!!(mod(k)) else select(mod(k))
                            }
                        },
                    )
                }
                .pointerInput(items.size) {
                    val c = Offset(cx.toPx(), cy.toPx())
                    val end = { val k = rot.value.roundToInt(); scope.launch { rot.animateTo(k.toFloat()) }; select(mod(k)) }
                    detectDragGestures(onDragEnd = { end() }, onDragCancel = { end() }) { ch, by ->
                        val a = ch.position - by - c; val b = ch.position - c
                        val turn = Math.toDegrees((atan2(b.y, b.x) - atan2(a.y, a.x)).toDouble()).toFloat()
                        ch.consume()
                        if (abs(turn) < 90) {
                            val before = rot.value.roundToInt()
                            scope.launch { (rot.value - turn / step).let { rot.snapTo(if (loop) it else it.coerceIn(0f, items.size - 1f)) } }
                            if (rot.value.roundToInt() != before) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                },
        ) {
            val c = Offset(cx.toPx(), cy.toPx())
            val from = floor(rot.value).toInt() - 2
            for (k in from..from + 5) {
                if (!there(k)) continue
                val off = k - rot.value
                val mid = -90f + off * step
                val big = (1 - abs(off)).coerceIn(0f, 1f) * 20.dp.toPx()
                val r1 = 262.dp.toPx() + big; val r0 = 112.dp.toPx()
                drawPath(Path().apply {
                    arcTo(Rect(c, r1), mid - step / 2 + .8f, step - 1.6f, true)
                    arcTo(Rect(c, r0), mid + step / 2 - .8f, -(step - 1.6f), false)
                    close()
                }, items[mod(k)].color)
            }
            drawCircle(Ink, 80.dp.toPx(), c)
        }
        val from = floor(rot.value).toInt() - 2
        for (k in from..from + 5) {
            val off = k - rot.value
            if (abs(off) > 2.3f || !there(k)) continue
            val m = Math.toRadians((-90 + off * step).toDouble())
            val len = if (abs(off) < 1.5f) 196 else 163
            val s = items[mod(k)]
            val on = abs(off) < 0.5f
            val fg = if (s.color == Red || s.color == Green) Color.White else Ink
            Column(
                Modifier.offset(cx + (len * cos(m)).dp - 60.dp, cy + (len * sin(m)).dp - (if (s.value.isEmpty()) 34 else 42).dp).width(120.dp).rotate(off * step * .8f)
                    .semantics(mergeDescendants = true) { role = Role.Tab; selected = on; onClick(s.label) { (onTap ?: onSel)(mod(k)); true } },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Ic(s.icon, if (s.value.isEmpty()) (if (on) 40 else 32) else if (on) 34 else 27, fg)
                T(s.label, if (on) 18 else 15.5, fg, FontWeight.Bold, lines = 1)
                if (s.value.isNotEmpty()) T(s.value, if (on) 16 else 14, fg, lines = 1, line = if (on) 18 else 16)
            }
        }
        Box(Modifier.offset(cx - 30.dp, cy - 58.dp).size(60.dp).semantics { role = Role.Button; contentDescription = hubLabel; onClick(hubLabel) { onHub(); true } }, contentAlignment = Alignment.Center) { Ic(hub, 44, Color.White) }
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
    val start = when (page) { "coach" -> COACH; "sleep" -> SLEEP; "sport" -> SPORT; "weight" -> WEIGHT; "eat" -> EAT; else -> ALL }
    var topic by rememberSaveable { mutableIntStateOf(start) }
    BackHandler(enabled = topic != start) { topic = start }
    val items = topics(d)
    val days = { acts.open("day:${d.today}") }
    // Beim Coach und beim Schlaf bleibt die Mitte das Plus fürs Essen
    val plus = { when (topic) { SPORT -> acts.addSport(null, null); WEIGHT -> acts.weightInfo(); else -> acts.eat(HealthConnectManager.guessMealType()) } }
    Frame(items[topic].tint, wheel = {
        Wheel(items, topic, { topic = it }, Icons.Rounded.Add, when (topic) { SPORT -> "Training eintragen"; WEIGHT -> "Gewicht eintragen"; else -> "Essen eintragen" }, plus, onLong = days)
    }) {
        NoticeStrip(d, Color.White.copy(alpha = .75f), Ink, 22)
        when (topic) {
            ALL -> DrAll(d, acts) { p -> when (p) { "sleep" -> { topic = SLEEP }; "sport" -> { topic = SPORT }; "weight" -> { topic = WEIGHT }; else -> acts.open(p) } }
            COACH -> DrCoach(d, acts); SLEEP -> DrSleep(d, acts); SPORT -> DrSport(d, acts); WEIGHT -> DrWeight(d, acts); else -> DrEat(d, acts)
        }
    }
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

/** Durch die letzten vier Wochen drehen. */
@Composable
private fun DrDays(d: Dash, acts: Acts, start: java.time.LocalDate) {
    val list = d.pastDays
    var at by rememberSaveable { mutableIntStateOf(list.indexOf(start).coerceAtLeast(0)) }
    val day = list[at.coerceIn(list.indices)]
    val items = remember(d) { list.mapIndexed { i, t ->
        val sport = d.sportOn(t).maxByOrNull { it.minutes }
        Spoke("${t.short} ${t.dayOfMonth}.", sport?.let { workoutIcon(it.type) } ?: if (t == d.today) Icons.Rounded.Today else if (d.eatenOn(t) > 0) Icons.Rounded.Restaurant else Icons.Rounded.Remove, listOf(Yellow, Blue, Pink, Red)[i % 4], value = if (d.simple || d.eatenOn(t) < 1) "" else n0(d.eatenOn(t)))
    } }
    Frame(Sand, wheel = { Wheel(items, at, { at = it }, Icons.AutoMirrored.Rounded.KeyboardReturn, "Zurück", acts.back, loop = false) }) {
        Top(dayTitle(day, d.today), acts)
        DayBody(WHEEL_SKIN, d, acts, day)
    }
}

@Composable
private fun DrEat(d: Dash, acts: Acts) {
    Top(when { d.simple -> "Dein Tag"; d.gain && d.left > 0 -> "Noch bis zum Ziel"; d.left >= 0 -> "Noch frei"; d.gain -> "Über dem Ziel"; else -> "Über Plan" }, acts)
    val rest = when {
        d.simple -> if (d.proteinShare < .95f) "Eiweiß ist noch offen" else "genug Eiweiß für heute"
        d.proteinLeft >= 1 -> "kcal, dazu fehlen ${n0(d.proteinLeft)} g Eiweiß"
        else -> "kcal, Eiweiß geschafft"
    }
    Giant(d.leftBig, "", rest, 140, acts.todayInfo)
    Column {
        d.foods.sortedByDescending { it.time }.take(3).sortedBy { it.time }.forEach { f ->
            Box(Modifier.fillMaxWidth().height(2.dp).background(Ink.copy(alpha = .13f)))
            Row(Modifier.fillMaxWidth().height(56.dp).tile(Color.Transparent, 8, f.name) { acts.editFood(f) }, verticalAlignment = Alignment.CenterVertically) {
                Dish(f.name, 42); T(f.name, 19, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), lines = 1); T(d.num(f.kcal), 21, weight = FontWeight.Bold)
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Ink.copy(alpha = .13f)))
        Row(Modifier.fillMaxWidth().height(56.dp).tile(Color.Transparent, 8, "Wasser", acts.waterInfo), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.WaterDrop, 28, Color(0xFF3F78D6)) }
            T("${liters(d.waterMl)} Wasser", 19, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), lines = 1)
            IconBox(Icons.Rounded.Add, "250 ml Wasser dazu", 42, 21, Ink, Color.White) { acts.water(250) }
        }
    }
    Pill("Alle Mahlzeiten ansehen und ändern") { acts.open("day:${d.today}") }
    DayStrip(WHEEL_SKIN, d) { acts.open("day:$it") }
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
private fun Pill(text: String, onClick: () -> Unit) = T("$text ›", 17, modifier = Modifier.tile(Color.White.copy(alpha = .7f), 24, text, onClick).padding(horizontal = 18.dp, vertical = 12.dp), lines = 1)

@Composable
private fun DrSport(d: Dash, acts: Acts) {
    val w = d.lastTraining; val wk = d.sportWeek()
    Top(w?.let { "${it.type}, ${d.trainingWhen()}" } ?: "Sport", acts)
    Giant(w?.minutes?.toString() ?: "0", "min", w?.let { listOfNotNull(it.distanceKm?.let { k -> "${n1(k)} km" }, it.kcal?.let { k -> "$k kcal" }, it.avgHr?.let { p -> "Puls $p" }).joinToString(", ") }?.ifEmpty { "ohne weitere Messwerte" } ?: "Noch nichts in den letzten Wochen", onClick = w?.let { { acts.session(it) } })
    Bars(wk, d.last7.map { it.short }, 118, Color(0xFFE0A400), Ink, 6, radius = 12, top = wk.map { if (it > 0) n0(it) else "" }, labelSize = 16) { acts.classic("sport") }
    Facts(KV("${n0(wk.sum())} min", "in 7 Tagen") { acts.classic("sport") }, KV("${d.strengthWeek()} ×", "Kraft") { acts.classic("sport") }, KV(n0(d.steps.toDouble()), "Schritte", acts.stepsInfo))
    d.nextSport()?.let { T(it, 17) }
    RecentSport(WHEEL_SKIN, d, acts, skipLast = true)
}

@Composable
private fun DrWeight(d: Dash, acts: Acts) {
    val last = d.weights.lastOrNull()
    Top(last?.let { if (it.first == d.today) "Heute gewogen" else "Gewogen am ${dayMonth(it.first)}" } ?: "Gewicht", acts)
    Giant(last?.let { n1(it.second) } ?: "–", "kg", d.achieved?.let { "${n1(it)} kg ${if (d.gain) "mehr" else "leichter"} als am Start" } ?: "", onClick = acts.weightInfo)
    WeightPath(d, Ink, Pink.copy(alpha = .33f), Ink, Red, Modifier.fillMaxWidth().height(if (d.weights.size < 2) 1.dp else 172.dp), 5.dp)
    Facts(KV(if (d.targetKg > 0) "${kgText(d.targetKg)} kg" else "–", d.trend?.forecast?.let { "um den ${dayMonth(it)}" } ?: "Ziel") { acts.classic("trend") }, KV(paceText(d.trend?.perWeek), "kg je Woche") { acts.classic("trend") })
    T("Umfang und Fotos ansehen", 17, modifier = Modifier.tile(Color.White.copy(alpha = .7f), 24, "Körper und Fotos") { acts.tab(2, null) }.padding(horizontal = 18.dp, vertical = 12.dp))
}

@Composable
private fun DrCoach(d: Dash, acts: Acts) {
    var q by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank()) { acts.ask(q); q = "" } }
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
        IconBox(Icons.AutoMirrored.Rounded.Send, "Fragen", 44, 22, Color.Transparent, Ink, onClick = send)
    }
    if (a == null && !waiting) d.starters.take(3).forEach { s -> T(s, 17, modifier = Modifier.tile(Color.White.copy(alpha = .7f), 24, s) { acts.ask(s) }.padding(horizontal = 18.dp, vertical = 11.dp)) }
}

// ---------- Essen eintragen ----------

@Composable
private fun DrFood(d: Dash, acts: Acts) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var sel by rememberSaveable { mutableIntStateOf(0) }
    val items = d.basket.items
    val show = adding || items.isEmpty()
    BackHandler(enabled = adding && items.isNotEmpty()) { adding = false }
    if (show) DrPlus(d, acts, onDone = { adding = false; sel = items.size }, onClose = { if (items.isEmpty()) acts.back() else adding = false })
    else {
        val i = sel.coerceIn(0, items.size - 1)
        val a = remember(items[i]) { Amounts(items[i].food) }
        Frame(Sand, wheel = {
            Dial(a.count, a.step, i, { n -> acts.basket(d.basket.replace(i, a.with(n))) }, acts.saveBasket)
        }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                T(HealthConnectManager.mealName(d.meal), 23, weight = FontWeight.Bold, modifier = Modifier.weight(1f).tile(Color.Transparent, 10, "Mahlzeit und Uhrzeit ändern", acts.basketDetails).padding(vertical = 6.dp))
                IconBox(Icons.Rounded.Close, "Schließen", 44, 22, Color.Transparent, Ink, 30, onClick = acts.back)
            }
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
                    Big(v, 108, modifier = Modifier.weight(1f, fill = false), tight = -0.05); T(u, if (u.length > 3) 26 else 42, weight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 6.dp, bottom = 14.dp))
                }
                T(listOf(d.kcal(items[i].food.kcal), if (d.simple) "" else "${n0(items[i].food.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.joinToString(", "), 20)
                T("entfernen", 16, Ink.copy(alpha = .75f), modifier = Modifier.tile(Color.Transparent, 12, "${a.base} entfernen") { acts.basket(d.basket.removeAt(i)) }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            if (!d.simple) T("Zusammen ${n0(d.basket.kcal)}, ${d.afterText}", 17, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().tile(Color.White, 24).padding(vertical = 12.dp, horizontal = 10.dp))
        }
    }
}

@Composable
private fun DrPlus(d: Dash, acts: Acts, onDone: () -> Unit, onClose: () -> Unit) {
    var way by rememberSaveable { mutableIntStateOf(2) }
    var typing by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    val run = { n: Int -> when (n) { 0 -> typing = true; 1 -> acts.camera(); 2 -> acts.speak(); 3 -> acts.scan(); else -> acts.recipes() } }
    val pick = { t: FoodTemplate -> acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); onDone() }
    val send = { if (q.isNotBlank()) { acts.search(q); q = ""; onDone() } }
    Frame(Sand, 11, wheel = { Wheel(WAYS, way, { way = it }, WAYS[way].icon, WAYS[way].label, { run(way) }, onTap = { way = it; run(it) }) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { T(HealthConnectManager.mealName(d.meal), 23, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Close, "Schließen", 44, 22, Color.Transparent, Ink, 30, onClick = onClose) }
        if (typing) Row(Modifier.fillMaxWidth().height(60.dp).tile(Color.White, 30).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, "Lachs 150, Kartoffeln 250", Ink, Ink.copy(alpha = .6f), 18, Modifier.weight(1f), onDone = send)
            IconBox(Icons.AutoMirrored.Rounded.Send, "Dazulegen", 44, 22, Ink, Color.White, 24, onClick = send)
        } else Big("Was gab es?", 62)
        MoreWays(WHEEL_SKIN, d, acts)
        val list = if (q.isBlank()) d.often else (d.often + d.dishes).distinctBy { it.key }.known(q)
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(if (list.isEmpty()) "Dreh am Rad, wie du es eintragen willst" else "Oft bei dir", 18, modifier = Modifier.weight(1f))
            if (list.isNotEmpty()) T("alle ›", 17, modifier = Modifier.tile(Color.Transparent, 10, "Alle Gerichte", acts.allDishes).padding(8.dp))
        }
        list.take(8).forEach { t ->
            Row(Modifier.fillMaxWidth().height(68.dp).tile(Color.White, 26, "${t.name} dazulegen") { pick(t) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Dish(t.name, 46)
                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) { T(t.name, 19, weight = FontWeight.Bold, lines = 1); if (!d.simple) T(d.kcal(t.kcal), 15.5, lines = 1) }
                Box(Modifier.size(42.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 26, Color.White) }
            }
        }
    }
}

/** Mengenregler: eine Rastung ist [step], alle fünf Rasten steht eine Zahl. */
@Composable
private fun Dial(value: Double, step: Double, key: Int, onChange: (Double) -> Unit, onOk: () -> Unit) {
    val deg = 3.4f
    var ticks by remember(key, step) { mutableFloatStateOf((value / step).toFloat()) }
    LaunchedEffect(value) { if (abs(value / step - ticks) > 0.6) ticks = (value / step).toFloat() }
    val change by rememberUpdatedState(onChange); val ok by rememberUpdatedState(onOk)
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(332.dp).clipToBounds()) {
        val cx = maxWidth / 2; val cy = 304.dp
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(Unit) { val c = Offset(cx.toPx(), cy.toPx()); detectTapGestures { p -> if (hypot(p.x - c.x, p.y - c.y) < 84.dp.toPx()) ok() } }
                .pointerInput(key, step) {
                    val c = Offset(cx.toPx(), cy.toPx())
                    detectDragGestures(onDragEnd = { ticks = ticks.roundToInt().toFloat() }) { ch, by ->
                        val a = ch.position - by - c; val b = ch.position - c
                        val turn = Math.toDegrees((atan2(b.y, b.x) - atan2(a.y, a.x)).toDouble()).toFloat()
                        ch.consume()
                        if (abs(turn) < 90) {
                            val before = ticks.roundToInt()
                            ticks = (ticks - turn / deg).coerceIn(1f, 400f)
                            if (ticks.roundToInt() != before) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); change(ticks.roundToInt() * step) }
                        }
                    }
                },
        ) {
            val c = Offset(cx.toPx(), cy.toPx())
            drawCircle(Red, 282.dp.toPx(), c)
            val mid = ticks.roundToInt()
            for (n in mid - 30..mid + 30) {
                if (n < 0) continue
                val t = Math.toRadians((-90 + (n - ticks) * deg).toDouble())
                val v = Offset(cos(t).toFloat(), sin(t).toFloat()); val five = n % 5 == 0
                drawLine(Color.White, c + v * 268.dp.toPx(), c + v * (if (five) 228 else 246).dp.toPx(), (if (five) 5 else 3).dp.toPx(), StrokeCap.Round)
            }
            drawPath(Path().apply { moveTo(c.x, c.y - 240.dp.toPx()); lineTo(c.x - 16.dp.toPx(), c.y - 298.dp.toPx()); lineTo(c.x + 16.dp.toPx(), c.y - 298.dp.toPx()); close() }, Ink)
            drawCircle(Ink, 80.dp.toPx(), c)
        }
        val mid = ticks.roundToInt()
        for (n in mid - 14..mid + 14) {
            if (n < 0 || n % 5 != 0) continue
            val a = (n - ticks) * deg; val m = Math.toRadians((-90 + a).toDouble())
            T(n1(n * step).removeSuffix(",0"), if (abs(n - ticks) < 2) 24 else 19, Color.White, FontWeight.ExtraBold, Modifier.offset(cx + (202 * cos(m)).dp - 35.dp, cy + (202 * sin(m)).dp - 14.dp).width(70.dp).rotate(a), TextAlign.Center)
        }
        Box(Modifier.offset(cx - 30.dp, cy - 58.dp).size(60.dp).semantics { role = Role.Button; contentDescription = "Eintragen"; onClick("Eintragen") { onOk(); true } }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Check, 44, Color.White) }
    }
}
