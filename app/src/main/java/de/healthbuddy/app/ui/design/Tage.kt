package de.healthbuddy.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.mind.moodWord
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tage eines Bereichs: Jeder Bereich bringt selbst mit, was auf dem Rad, in der Übersicht und im Tag steht.
 * Ein neuer Bereich braucht nur einen Eintrag in [DAY_VIEWS].
 */
internal class DayView(
    val area: Area,
    /** Überschrift der Übersicht und was rechts daneben steht. */
    val title: (Dash) -> String, val note: (Dash) -> String = { "" },
    /** Zeichen und kurzer Wert auf dem Rad. */
    val spoke: (Dash, LocalDate) -> Pair<ImageVector, String>,
    /** Höhe des Balkens, null ohne Wert. */
    val bar: (Dash, LocalDate) -> Double?,
    val goal: (Dash) -> Double? = { null },
    /** Balken vom kleinsten zum größten Wert statt ab null. */
    val zoom: Boolean = false,
    /** Tage, durch die das Rad geht, älteste zuerst; leer = noch nichts da. */
    val days: (Dash) -> List<LocalDate> = { it.pastDays },
    val empty: String = "",
    val shown: (Dash) -> Boolean = { true },
    val body: @Composable ColumnScope.(Dash, Acts, LocalDate) -> Unit,
)

private fun Dash.nightOn(day: LocalDate) = night(day) ?: sleep?.night?.takeIf { it.date == day }
private fun Dash.usualSleep(day: LocalDate) = pastDays.filter { it != day }.mapNotNull { sleepOn(it) }.takeIf { it.size > 2 }?.average()?.roundToInt()
/** Tage mit Gewicht oder Umfängen. */
private fun Dash.bodyDays() = (weights.map { it.first } + body.map { it.date }).distinct().sorted().takeLast(60)
private fun Dash.kgBefore(day: LocalDate) = weights.lastOrNull { it.first < day }

internal val DAY_VIEWS: List<DayView> = listOf(
    DayView(Area.FOOD, { if (it.simple) "Essen am Tag" else "kcal am Tag" }, { "Ziel gestrichelt" }, { d, x -> Icons.Rounded.Restaurant to d.eatenOn(x).let { if (it < 1) "–" else if (d.simple) "" else n0(it) } },
        { d, x -> d.eatenOn(x).takeIf { it > 0 } }, { it.kcalGoal.toDouble() }) { d, acts, day -> FoodDay(d, acts, day) },
    DayView(Area.SPORT, { "Minuten am Tag" }, { d -> "7 Tage: ${n0(d.sportWeek().sum())} min" }, { d, x -> d.sportOn(x).maxByOrNull { it.minutes }.let { w -> (w?.let { workoutIcon(it.type) } ?: Icons.Rounded.SelfImprovement) to if (w == null) "Pause" else "${d.minutesOn(x)} min" } },
        { d, x -> d.minutesOn(x).toDouble().takeIf { it > 0 } }) { d, acts, day -> SportDay(d, acts, day) },
    DayView(Area.SLEEP, { "Stunden je Nacht" }, { d -> d.pastDays.mapNotNull { d.sleepOn(it) }.takeIf { it.isNotEmpty() }?.let { "Schnitt ${hm(it.average().roundToInt())}" } ?: "" }, { d, x -> Icons.Rounded.Bedtime to (d.sleepOn(x)?.let { hm(it) } ?: "–") },
        { d, x -> d.sleepOn(x)?.toDouble() }, { it.sleepGoalH * 60.0 }) { d, acts, day -> SleepDay(d, acts, day) },
    DayView(Area.BODY, { "Gewicht" }, { d -> d.weights.filter { it.first in d.bodyDays().takeLast(14) }.let { l -> if (l.size < 2) "" else (l.last().second - l.first().second).let { x -> if (abs(x) < .05) "gleich geblieben" else "${n1(abs(x))} kg ${if (x < 0) "weniger" else "mehr"}" } } },
        { d, x -> d.kgOn(x).let { k -> if (k != null) Icons.Rounded.MonitorWeight to n1(k) else Icons.Rounded.Straighten to "Maße" } }, { d, x -> d.kgOn(x) }, zoom = true, days = { it.bodyDays() },
        empty = "Noch kein Gewicht und kein Umfang eingetragen.") { d, acts, day -> BodyDay(d, acts, day) },
    DayView(Area.MOOD, { "Stimmung" }, { "oben ist gut" }, { d, x -> d.mind.on(x).mood.let { m -> (if (m == null) Icons.Rounded.Mood else MOOD_ICONS[m - 1]) to (moodWord(m) ?: "–") } }, { d, x -> d.mind.on(x).mood?.toDouble() }) { d, acts, day -> MoodDay(d, acts, day) },
    DayView(Area.CYCLE, { "Blutung" }, { d -> d.cycle?.nextText ?: "" }, { d, x -> Icons.Rounded.WaterDrop to (d.cycle?.dayOn(x)?.let { "Tag $it" } ?: "–") }, { d, x -> d.cycle?.flow?.get(x)?.ordinal?.toDouble()?.takeIf { it > 0 } },
        shown = { it.cycle != null }) { d, acts, day -> CycleDay(d, acts, day) },
)

/** Seitenname für die Tage eines Bereichs; Bereiche ohne eigene Tage zeigen alles. */
internal fun daysOf(area: Area, day: LocalDate) = if (DAY_VIEWS.any { it.area == area }) "day@${area.name}:$day" else "day:$day"
internal fun areaIn(page: String): Area = page.substringAfter('@', "").substringBefore(':').let { n -> Area.entries.firstOrNull { it.name == n } } ?: Area.ALL

private val TURN = listOf(Area.ALL, Area.COACH, Area.BODY, Area.SPORT)

/** Durch die Tage drehen: oben der Bereich, darunter die letzten zwei Wochen als Balken, dann der Tag. [all]: ein ganzer Tag. */
@Composable
internal fun AreaDays(d: Dash, acts: Acts, start: Area, first: LocalDate, all: @Composable ColumnScope.(LocalDate) -> Unit) {
    var area by rememberSaveable { mutableStateOf(start) }
    var want by rememberSaveable { mutableStateOf(first.toString()) }
    val views = DAY_VIEWS.filter { it.shown(d) }; val v = views.firstOrNull { it.area == area }
    val list = remember(d, area) { (v?.days?.invoke(d) ?: d.pastDays) }
    val none = list.isEmpty(); val days = list.ifEmpty { listOf(d.today) }
    // Hat der Bereich an dem Tag nichts, dann der letzte davor
    val i = LocalDate.parse(want).let { w -> days.indexOfLast { it <= w }.let { if (it < 0) 0 else it } }; val day = days[i]
    LaunchedEffect(day, d.writes) { if (day != d.today) acts.needDay(day) }
    val rad = LocalRad.current
    val items = remember(d, area, rad) { days.mapIndexed { n, t ->
        val s = v?.spoke?.invoke(d, t); val e = d.eatenOn(t)
        if (s != null) Spoke("${t.short} ${t.dayOfMonth}.", s.first, rad.paint(area), value = s.second)
        else Spoke("${t.short} ${t.dayOfMonth}.", d.sportOn(t).maxByOrNull { it.minutes }?.let { workoutIcon(it.type) } ?: if (e > 0) Icons.Rounded.Restaurant else Icons.Rounded.Today, rad.paint(TURN[n % 4]), value = if (t == d.today) "heute" else if (d.simple || e < 1) "" else n0(e))
    } }
    val now = i == days.lastIndex
    RadFrame(if (v != null) area.tint else TURN[i % 4].tint, "$area $day", below = rad.wheel.height, head = {
        HeadTitle(if (day == d.today) "Heute" else if (day == d.today.minusDays(1)) "Gestern" else "${day.short}, ${day.dayOfMonth}.${day.monthValue}.")
        HeadButton(Icons.Rounded.CalendarMonth, "Alle Tage") { when (area) { Area.SPORT -> acts.open("trainings"); Area.SLEEP -> acts.open("nights"); Area.CYCLE -> acts.open("cyclecal"); else -> acts.tab(1, null) } }; HeadButton(Icons.Rounded.Close, "Schließen", acts.back)
    }, wheel = { bg -> Wheel(items, i, { want = days[it].toString() }, if (now) Icons.AutoMirrored.Rounded.KeyboardReturn else Icons.Rounded.Today, if (now) "Zurück" else "Zum letzten Tag", { if (now) acts.back() else want = days.last().toString() }, loop = false, look = rad.wheel, ground = bg) }) {
        val chips = listOf(Area.ALL to "Alles") + views.map { it.area to it.area.label }
        // Der gewählte Bereich soll in der Reihe zu sehen sein
        val row = rememberScrollState(); LaunchedEffect(area, row.maxValue) { if (row.maxValue in 1 until Int.MAX_VALUE) row.animateScrollTo(row.maxValue * chips.indexOfFirst { it.first == area }.coerceAtLeast(0) / chips.lastIndex) }
        Row(Modifier.fillMaxWidth().horizontalScroll(row), horizontalArrangement = Arrangement.spacedBy(6.dp)) { chips.forEach { (a, t) -> val on = a == area
            Box(Modifier.heightIn(min = 42.dp).tile(if (on) rad.ink else Color.White, 21, t) { area = a }.padding(horizontal = 13.dp), contentAlignment = Alignment.Center) { T(t, 15.5, if (on) Color.White else rad.ink, FontWeight.Bold, lines = 1) }
        } }
        if (v == null) all(day)
        else if (none) Pair2 { Kachel(Color.White, area.icon, area.label, "Noch nichts da", v.empty, big = 25, subLines = 2, onClick = if (area == Area.BODY) { { acts.open("measure") } } else null) }
        else { Strip(v, d, days, i) { want = it.toString() }; v.body(this, d, acts, day) }
    }
}

/** Zwei Wochen als Balken; ein Tipp springt zu dem Tag. */
@Composable
private fun Strip(v: DayView, d: Dash, days: List<LocalDate>, at: Int, onDay: (LocalDate) -> Unit) {
    val rad = LocalRad.current
    val page = (days.lastIndex - at) / 14; val end = days.size - page * 14; val part = days.subList((end - 14).coerceAtLeast(0), end)
    val vals = part.map { v.bar(d, it) }; val goal = v.goal(d)
    val known = vals.filterNotNull(); val lo = if (v.zoom && known.isNotEmpty()) known.min() else 0.0
    val top = maxOf(known.maxOrNull() ?: 0.0, goal ?: 0.0); val span = (top - lo).coerceAtLeast(1e-6)
    Column(Modifier.fillMaxWidth().tile(Color.White, rad.radius).padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 8.dp)) {
        Row(Modifier.padding(horizontal = 3.dp)) { T(v.title(d), 15, lines = 1, modifier = Modifier.weight(1f)); T(v.note(d), 14.5, weight = FontWeight.Medium, lines = 1) }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Row(Modifier.fillMaxWidth()) { part.forEachIndexed { i, day -> val on = day == days[at]; val x = vals[i]
                Column(Modifier.weight(1f).tile(Color.Transparent, 8, longDay(day)) { onDay(day) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 2.5.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().height(if (x == null) 3.dp else ((if (v.zoom) 12 else 4) + (if (v.zoom) 44 else 52) * ((x - lo) / span)).dp).clip(RoundedCornerShape(6.dp)).background(if (x == null) rad.ink.copy(alpha = .14f) else if (on) rad.ink else rad.paint(v.area)))
                    }
                    Box(Modifier.padding(top = 4.dp).size(23.dp).clip(CircleShape).background(if (on) rad.ink else Color.Transparent), contentAlignment = Alignment.Center) { T("${day.dayOfMonth}", 13, if (on) Color.White else rad.ink.copy(alpha = .75f), if (on) FontWeight.Bold else FontWeight.SemiBold, lines = 1, line = 16, align = TextAlign.Center) }
                }
            } }
            if (goal != null) Canvas(Modifier.fillMaxWidth().height(56.dp)) { val y = size.height - (4 + 52 * (goal / span)).toFloat().dp.toPx() + 1.dp.toPx(); drawLine(rad.ink.copy(alpha = .5f), Offset(0f, y), Offset(size.width, y), 1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))) }
        }
    }
}

// ---------- Ein Tag je Bereich ----------

private val skin @Composable get() = skinOf(if (LocalRad.current.radius == RAD_STYLE.radius && LocalRad.current.font == RAD_STYLE.font) de.healthbuddy.app.ui.AppDesign.KACHELRAD else de.healthbuddy.app.ui.AppDesign.DREHRAD)

@Composable
internal fun FoodDay(d: Dash, acts: Acts, day: LocalDate) {
    val e = d.eatenOn(day); val ok = d.kcalOk(day)
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(LocalRad.current.paint(Area.FOOD), Icons.Rounded.Restaurant, "Gegessen", if (e < 1) "–" else if (d.simple) (if (ok == true) "passt" else "eingetragen") else n0(e), if (e < 1) "nichts eingetragen" else if (d.simple) "" else "von ${n0(d.budgetOn(day))} kcal", big = if (d.simple) 25 else 31, onClick = { tellFood(d, acts, day) }) }
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.EggAlt, "Eiweiß", if (e < 1) "–" else if (d.simple) (if (d.proteinOn(day) >= d.proteinGoal * .8) "gut" else "eher wenig") else "${n0(d.proteinOn(day))} g", if (d.simple) "" else "von ${d.proteinGoal} g", big = if (d.simple) 25 else 31, onClick = { tellProtein(d, acts, day) }) }
    }
    DayMeals(skin, d, acts, day)
}

/** Jedes Training des Tages; [acts] öffnet die Einzelheiten. */
@Composable
internal fun Workouts(d: Dash, acts: Acts, day: LocalDate) {
    val sport = d.sportOn(day); val ink = LocalRad.current.ink; val c = LocalRad.current.paint(Area.SPORT)
    if (sport.isEmpty()) Pair2 { Kachel(c, Icons.Rounded.SelfImprovement, "Sport", "Ruhetag", "kein Training", onClick = { acts.open("trainings") }) }
    sport.forEach { w -> Pair2 { Kachel(c, workoutIcon(w.type), w.type, "${w.minutes} min", listOfNotNull("${clock(w.start.toLocalTime())} Uhr", w.kcal?.takeIf { !d.simple }?.let { "${n0(it.toDouble())} kcal" }, w.distanceKm?.let { "${n1(it)} km" }, w.avgHr?.let { "Puls $it" }).joinToString(", "), onClick = { acts.session(w) }, end = { Ic(workoutIcon(w.type), 56, ink.copy(alpha = .3f), Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 10.dp)) }) } }
}

@Composable
private fun SportDay(d: Dash, acts: Acts, day: LocalDate) {
    Workouts(d, acts, day)
    SkinAdd(skin, "Sport", d, day) { acts.sportOn(day) }
    val s = d.stepsOn(day); val a = if (day == d.today) d.activeKcal else d.totals(day)?.activeKcal ?: 0.0
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.AutoMirrored.Rounded.DirectionsWalk, "Schritte", if (s > 0) n0(s.toDouble()) else "–", if (s >= d.stepGoal) "Ziel erreicht" else "von ${n0(d.stepGoal.toDouble())}", onClick = { tellSteps(d, acts, day) }) }
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Bolt, "Aktiv", if (a < 1) "–" else if (d.simple) (if (a >= d.activeGoal) "geschafft" else "bewegt") else "${n0(a)} kcal", if (d.simple) "Bewegung am Tag" else "von ${n0(d.activeGoal.toDouble())}", big = 29, onClick = { if (day == d.today) acts.classic("sport") else acts.explain("⚡", "Aktiv, ${dayShort(day, d.today)}", if (a < 1) "Für diesen Tag ist keine Bewegung gemessen." else if (d.simple) "An diesem Tag hast du dich bewegt." else "${n0(a)} kcal durch Bewegung, dein Ziel sind ${n0(d.activeGoal.toDouble())} kcal am Tag.") }) }
    }
}

@Composable
private fun SleepDay(d: Dash, acts: Acts, day: LocalDate) {
    val n = d.nightOn(day); val min = d.sleepOn(day); val usual = d.usualSleep(day); val stages = n?.takeIf { it.hasStages }
    val vs = if (min == null) "An diesem Tag hat keine Uhr gemessen." else usual?.let { u -> val x = min - u; if (abs(x) < 10) "so lang wie sonst" else "${abs(x)} min ${if (x < 0) "weniger" else "mehr"} als sonst" } ?: "gemessen"
    Pair2(if (stages != null) 2 else 1) {
        Kachel(if (LocalRad.current.paint(Area.SLEEP) == Lavender) Lavender else Color.White, Icons.Rounded.Bedtime, "Nacht auf ${dayName(day, day.minusDays(9))}", min?.let { "${hm(it)} h" } ?: "–", vs, subLines = 2, big = if (stages != null) 42 else 31, onClick = { acts.open("nights:$day") }, sideW = (118 * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).toInt(),
            side = if (n != null) { { T("${clock(n.start.toLocalTime())} bis ${clock(n.end.toLocalTime())}", 14.5, align = TextAlign.End, lines = 1, modifier = Modifier.fillMaxWidth()) } } else null, body = if (stages != null) { { Night(stages, Modifier.weight(1f), if (LocalRad.current.paint(Area.SLEEP) == Lavender) Lavender else Color.White) } } else null)
    }
    val others = d.nights.filter { it.date != day }; val hr = others.mapNotNull { it.restingHr }.takeIf { it.size > 2 }?.average(); val hv = others.mapNotNull { it.hrvMs }.takeIf { it.size > 2 }?.average()
    if (n != null) Pair2 {
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Favorite, "Ruhepuls", n.restingHr?.toString() ?: "–", hr?.let { "sonst ${n0(it)}" } ?: "in der Nacht", onClick = { acts.open("nights:$day") }) }
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.MonitorHeart, "HRV", n.hrvMs?.let { "${n0(it)} ms" } ?: "–", hv?.let { "sonst ${n0(it)} ms" } ?: "in der Nacht", onClick = { acts.open("nights:$day") }) }
    }
}

@Composable
private fun BodyDay(d: Dash, acts: Acts, day: LocalDate) {
    val kg = d.kgOn(day); val old = d.kgBefore(day)
    fun diff(x: Double, unit: String) = if (abs(x) < .05) "gleich geblieben" else "${n1(abs(x)).removeSuffix(",0")} $unit ${if (x < 0) "weniger" else "mehr"}"
    if (kg != null) Pair2 { Kachel(LocalRad.current.paint(Area.BODY), Icons.Rounded.MonitorWeight, "Gewicht", "${n1(kg)} kg", old?.let { "${diff(kg - it.second, "kg")} als am ${dayMonth(it.first)}".replace("gleich geblieben als am", "so viel wie am") } ?: "dein erster Wert", onClick = { acts.weightInfo() }) }
    val m = d.body.lastOrNull { it.date == day }?.values.orEmpty().entries.toList()
    m.chunked(2).forEach { two -> Pair2 { two.forEach { (p, x) -> val b = d.body.lastOrNull { it.date < day && p in it.values }?.values?.get(p)
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Straighten, p.label, "${n1(x).removeSuffix(",0")} cm", b?.let { diff(x - it, "cm") } ?: "erste Messung", onClick = { acts.open("measure:${p.name}") }) }
    }; if (two.size == 1) Box(Modifier.weight(1f)) } }
    Pair2 {
        if (m.isEmpty()) Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Straighten, "Umfänge", "–", "nicht gemessen", onClick = { acts.open("measure") }) }
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.PhotoLibrary, "Fotos", "${d.photos}", if (d.photos > 1) "vergleichen" else "ansehen", onClick = { acts.classic("photos") }) }
    }
}
