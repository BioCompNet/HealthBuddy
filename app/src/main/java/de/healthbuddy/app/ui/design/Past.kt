package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.WorkoutEntry
import de.healthbuddy.app.analysis.SleepNight
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.food.Protein
import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.ui.AppDesign
import java.time.LocalDate
import java.time.ZoneId

/** Vortage, Sportverlauf, Nächte und Überblick: einmal gebaut, in den Farben und Formen jedes Designs. */
internal class Skin(
    val font: FontFamily, val dark: Boolean, val bg: Color, val card: Color, val soft: Color, val ink: Color, val mute: Color, val accent: Color, val onAccent: Color,
    val food: Color, val protein: Color, val sleep: Color, val sport: Color, val weight: Color, val water: Color, val radius: Int, val pad: Int,
) {
    /** Auf dunklem Grund trägt die Schrift die Farbe, auf hellem die Fläche. */
    fun box(c: Color) = if (dark) soft else c
    fun sign(c: Color) = if (dark) c else if (c.red * .3f + c.green * .59f + c.blue * .11f < .5f) Color.White else ink
    val line get() = ink.copy(alpha = .13f)
}

private val DARK = Skin(
    FontFamily.Default, true, Color(0xFF0B0E10), Color(0xFF161B1F), Color(0xFF222A2F), Color.White, Color(0xFF9FB0B8), Color(0xFFC6FF3D), Color(0xFF0B0E10),
    Color(0xFFC6FF3D), Color(0xFFFF8A3D), Color(0xFFB18CFF), Color(0xFF36D6FF), Color(0xFFC6FF3D), Color(0xFF36D6FF), 18, 14,
)
private val WHEEL = Skin(
    Bricolage, false, Color(0xFFFCE9D2), Color.White.copy(alpha = .78f), Color.White, Color(0xFF173B35), Color(0xFF4C6660), Color(0xFF173B35), Color.White,
    Color(0xFFF4502F), Color(0xFFFFB199), Color(0xFFA9C7F5), Color(0xFFFFC83D), Color(0xFFF7A8C4), Color(0xFFBFD9FA), 24, 18,
)
private val TILES = Skin(
    Outfit, false, Color(0xFFECE8F6), Color.White, Color(0xFFECE8F6), Color(0xFF15131F), Color(0xFF625D75), Color(0xFF15131F), Color.White,
    Color(0xFFFF7A4D), Color(0xFFFFD23F), Color(0xFFB9A4FF), Color(0xFF7BE0A8), Color(0xFFFFB3D1), Color(0xFFCBE6FF), 28, 12,
)
private val RAD = Skin(
    Outfit, false, Color(0xFFFFF4CF), Color.White, Color(0xFFFFFBEC), Color(0xFF1A1530), Color(0xFF5D5775), Color(0xFF1A1530), Color.White,
    Color(0xFFFF7A4D), Color(0xFFFFD23F), Color(0xFFB9A4FF), Color(0xFF6FDDA0), Color(0xFFFF9CC6), Color(0xFFCBE6FF), 26, 14,
)
internal fun skinOf(d: AppDesign) = when (d) { AppDesign.COCKPIT -> DARK; AppDesign.BAUSTEINE -> TILES; AppDesign.KACHELRAD -> RAD; else -> WHEEL }

/** Seiten, die in allen Designs gleich aufgebaut sind; true, wenn [page] eine davon ist. */
internal fun isPastPage(page: String) = page == "trainings" || page.startsWith("nights") || page.startsWith("day")

@Composable
internal fun PastPage(design: AppDesign, page: String, d: Dash, acts: Acts) {
    val s = skinOf(design)
    DesignText(s.font, s.ink) {
        when {
            page == "trainings" -> TrainingsPage(s, d, acts)
            page.startsWith("nights") -> NightsPage(s, d, acts, dateIn(page))
            else -> DaysPage(s, d, acts, dateIn(page) ?: d.today.minusDays(1), areaIn(page) == Area.FOOD)
        }
    }
}
internal fun dateIn(page: String): LocalDate? = page.substringAfter(':', "").takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

// ---------- Werte eines Tages ----------

/** So viele Tage lassen sich durchblättern; so weit reichen auch kcal, Eiweiß und Schritte. */
internal const val PAST_DAYS = 28
internal val Dash.pastDays: List<LocalDate> get() = (PAST_DAYS - 1L downTo 0L).map { today.minusDays(it) }

internal fun Dash.foodsOn(day: LocalDate): List<FoodEntry>? = when (day) {
    today -> foods
    else -> days[day]?.foods ?: if (day == today.minusDays(1) && yesterday.isNotEmpty()) yesterday else null
}
internal fun Dash.stepsOn(day: LocalDate): Long = if (day == today) steps else totals(day)?.steps ?: days[day]?.steps ?: 0L

/** Alles an Sport an einem Tag: aus der Auswertung, ergänzt um das, was dort (noch) fehlt. */
internal fun Dash.sportOn(day: LocalDate): List<Workout> {
    val known = trainings.filter { it.start.toLocalDate() == day }
    val more = (if (day == today) workouts else days[day]?.workouts.orEmpty()).map { it.asWorkout() }
        .filter { w -> w.start.toLocalDate() == day && known.none { it.start < w.start.plusMinutes(w.minutes.toLong()) && w.start < it.start.plusMinutes(it.minutes.toLong()) } }
    return (known + more).sortedBy { it.start }
}
internal fun WorkoutEntry.asWorkout() = Workout(
    SportCatalog.byType(exerciseType)?.takeIf { it.key != "sonstiges" }?.name ?: title, "", start.atZone(ZoneId.systemDefault()).toLocalDateTime(), minutes, kcal.toInt().takeIf { it > 0 }, strength = SportCatalog.byType(exerciseType)?.strength == true, entry = this, kcalEstimated = kcalEstimated,
)

/** Alle bekannten Trainings, neueste zuerst. */
internal val Dash.allSport: List<Workout> get() {
    val now = sportOn(today)
    return (trainings.filter { it.start.toLocalDate() != today } + now).sortedByDescending { it.start }
}

internal fun dayShort(day: LocalDate, today: LocalDate): String = when (day) { today -> "Heute"; today.minusDays(1) -> "Gestern"; else -> "${day.short}, ${day.dayOfMonth}.${day.monthValue}." }
internal fun dayTitle(day: LocalDate, today: LocalDate): String = if (day == today || day == today.minusDays(1)) dayName(day, today) + ", " + dayMonth(day) else longDay(day)
internal fun Workout.facts(): String = listOfNotNull("$minutes min", distanceKm?.let { "${n1(it)} km" }, kcal?.let { "${n0(it.toDouble())} kcal" }, avgHr?.let { "Puls $it" }).joinToString(", ")

// ---------- Bausteine ----------

@Composable
private fun Card(s: Skin, modifier: Modifier = Modifier, label: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().tile(s.card, s.radius, label, onClick).padding(horizontal = 15.dp, vertical = 12.dp), content = content)

@Composable
private fun Head(s: Skin, title: String, onBack: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
    IconBox(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück", 44, 22, if (s.dark) s.soft else Color.Transparent, s.ink, 27, onClick = onBack)
    T(title, 25, weight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 8.dp), lines = 1)
}

@Composable
private fun Sign(s: Skin, icon: ImageVector, color: Color, size: Int = 40) = Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * .36f).dp)).background(s.box(color)), contentAlignment = Alignment.Center) { Ic(icon, size * .58f, s.sign(color)) }

@Composable
private fun Title(s: Skin, text: String, more: String? = null, note: String = "", onMore: () -> Unit = {}) = Row(Modifier.fillMaxWidth().heightIn(min = 34.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    T(text, 17.5, weight = FontWeight.Bold, modifier = Modifier.weight(1f), lines = 1)
    if (note.isNotEmpty()) T(note, 14.5, s.ink, FontWeight.Medium, lines = 1)
    if (more != null) T("$more ›", 15.5, if (s.dark) s.accent else s.ink, modifier = Modifier.tile(Color.Transparent, 12, more, onMore).padding(horizontal = 6.dp, vertical = 7.dp), lines = 1)
}

/**
 * Tage nebeneinander, heute rechts: kcal als Balken bis zum Tagesziel, darunter ein Zeichen für den Sport.
 * Ein Tipp öffnet den Tag.
 */
@Composable
internal fun DayStrip(s: Skin, d: Dash, sel: LocalDate? = null, all: Boolean = false, onDay: (LocalDate) -> Unit) {
    val days = if (all) d.pastDays else d.last7
    val scroll = rememberScrollState(Int.MAX_VALUE)
    Row(if (all) Modifier.fillMaxWidth().horizontalScroll(scroll) else Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { day ->
            val on = day == sel; val fg = if (on) s.onAccent else s.ink
            val e = d.eatenOn(day); val share = (e / d.budgetOn(day).coerceAtLeast(1.0)).coerceIn(0.0, 1.0).toFloat()
            val sport = d.sportOn(day).maxByOrNull { it.minutes }
            Column(
                (if (all) Modifier.width(48.dp) else Modifier.weight(1f)).tile(if (on) s.accent else s.card, (s.radius * .7f), longDay(day)) { onDay(day) }.padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                T(day.short, 13, if (on) fg else s.mute, lines = 1, line = 15)
                T("${day.dayOfMonth}", 17, fg, FontWeight.Bold, lines = 1, line = 20)
                Box(Modifier.padding(top = 4.dp).size(9.dp, 26.dp).clip(CircleShape).background(fg.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) {
                    if (e > 0) Box(Modifier.fillMaxWidth().fillMaxHeight(share.coerceAtLeast(.12f)).clip(CircleShape).background(if (on) fg else s.food))
                }
                Box(Modifier.padding(top = 4.dp).size(20.dp), contentAlignment = Alignment.Center) {
                    if (sport != null) Ic(workoutIcon(sport.type), 19, if (on) fg else if (s.dark) s.sport else s.ink, label = sport.type) else Box(Modifier.size(4.dp).clip(CircleShape).background(fg.copy(alpha = .25f)))
                }
            }
        }
    }
}

@Composable
internal fun SportRow(s: Skin, d: Dash, w: Workout, acts: Acts, withDay: Boolean = true) =
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).tile(Color.Transparent, 10, "${w.type} ansehen") { acts.session(w) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Sign(s, workoutIcon(w.type), s.sport)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row { T(w.type, 17, weight = FontWeight.Bold, modifier = Modifier.weight(1f), lines = 1); T(if (withDay) dayShort(w.start.toLocalDate(), d.today) else clock(w.start.toLocalTime()), 15, s.mute, lines = 1) }
            T(w.facts(), 15, s.mute, FontWeight.Medium, lines = 1)
        }
    }

/** Die letzten Trainings mit dem Weg zur ganzen Liste. */
@Composable
internal fun RecentSport(s: Skin, d: Dash, acts: Acts, count: Int = 3, skipLast: Boolean = false) {
    val list = d.allSport.drop(if (skipLast) 1 else 0)
    if (list.isEmpty() && skipLast) return
    Column {
        Title(s, if (skipLast) "Davor" else "Letzte Trainings", "Alle ${d.allSport.size}".takeIf { d.allSport.isNotEmpty() }) { acts.open("trainings") }
        Card(s) {
            if (list.isEmpty()) T(if (d.syncing) "Wird gerade geladen …" else "In den letzten 12 Wochen ist noch kein Training da.", 15.5, s.mute, FontWeight.Medium)
            list.take(count).forEachIndexed { i, w -> if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(s.line)); SportRow(s, d, w, acts) }
        }
    }
}

/** Die letzten Nächte als Zeilen mit Balken; [open] zeigt, welche aufgeklappt ist. */
@Composable
internal fun RecentNights(s: Skin, d: Dash, acts: Acts, count: Int = 3) {
    val list = d.nights.filter { it.date != d.today }.sortedByDescending { it.date }
    if (list.isEmpty()) return
    Column {
        Title(s, "Nächte davor", "Alle ${d.nights.size}") { acts.open("nights") }
        Card(s) { list.take(count).forEach { n -> NightRow(s, d, n) { acts.open("nights:${n.date}") } } }
    }
}

@Composable
private fun NightRow(s: Skin, d: Dash, n: SleepNight, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).tile(Color.Transparent, 10, "Nacht ansehen", onClick), verticalAlignment = Alignment.CenterVertically) {
    T(dayShort(n.date, d.today), 15.5, modifier = Modifier.width(98.dp), lines = 1)
    Box(Modifier.weight(1f).height(13.dp).clip(CircleShape).background(s.ink.copy(alpha = .1f))) { Box(Modifier.fillMaxWidth((n.asleepMin / 600f).coerceIn(.02f, 1f)).height(13.dp).clip(CircleShape).background(s.sleep)) }
    T("${hm(n.asleepMin)} h", 16, weight = FontWeight.Bold, modifier = Modifier.width(66.dp), align = TextAlign.End, lines = 1)
}

// ---------- Überblick ----------

internal class Glance(val icon: ImageVector, val label: String, val value: String, val sub: String, val color: (Skin) -> Color, val bars: List<Double> = emptyList(), val zoom: Boolean = false, val steps: Long? = null, val onClick: () -> Unit)

/** Alle Themen mit dem Wert von heute und den letzten sieben Tagen. [go]: Seite des Designs öffnen. */
internal fun glance(d: Dash, acts: Acts, go: (String) -> Unit = acts.open): List<Glance> = buildList {
    val week = d.last7
    val nights = week.map { d.sleepOn(it)?.toDouble() ?: 0.0 }
    add(Glance(Icons.Rounded.Bedtime, "Schlaf", d.sleepMin?.let { "${hm(it.toInt())} h" } ?: "–", d.sleepVs?.first?.substringBefore(" deinem")?.replace("unter", "weniger")?.replace("über", "mehr") ?: if (d.sleepMin != null) "letzte Nacht" else if (d.nights.isEmpty()) "keine Nacht da" else "heute offen", { it.sleep }, nights) { go("sleep") })
    val min = d.minutesOn(d.today)
    val name = d.sportOn(d.today).maxByOrNull { it.minutes }?.type
    add(Glance(name?.let { workoutIcon(it) } ?: Icons.AutoMirrored.Rounded.DirectionsRun, "Sport", if (min > 0) "$min min" else "${n0(d.sportWeek().sum())} min", if (min > 0) name ?: "heute" else "in 7 Tagen", { it.sport }, d.sportWeek(), steps = d.steps) { go("sport") })
    add(Glance(Icons.Rounded.EggAlt, "Eiweiß", if (d.simple) (if (d.proteinShare >= .95f) "genug" else "noch offen") else "${n0(d.protein)} g", if (d.simple) "für heute" else "von ${d.proteinGoal} g", { it.protein }, if (d.simple) emptyList() else week.map { d.proteinOn(it) }) { acts.classic("protein") })
    add(Glance(Icons.Rounded.MonitorWeight, "Gewicht", d.kg?.let { "${n1(it)} kg" } ?: "–", d.remaining?.let { "noch ${kgText(it)} kg" } ?: if (d.kg == null) "eintragen" else "zuletzt", { it.weight }, d.weights.takeLast(7).map { it.second }, true) { go("weight") })
    add(Glance(Icons.Rounded.Mood, "Stimmung", d.moodToday.ifEmpty { "–" }, d.moodSub, { Teal }, d.last7.takeLast(5).map { d.mind.on(it).mood?.toDouble() ?: 0.0 }) { go("mood") })
    d.cycle?.let { c -> add(Glance(Icons.Rounded.WaterDrop, "Zyklus", c.dayText, c.nextText, { Coral }) { go("cycle") }) }
    add(Glance(Icons.AutoMirrored.Rounded.DirectionsWalk, "Schritte", n0(d.steps.toDouble()), "von ${n0(d.stepGoal.toDouble())}", { it.sport }, week.map { d.stepsOn(it).toDouble() }, onClick = acts.stepsInfo))
    add(Glance(Icons.Rounded.WaterDrop, "Wasser", liters(d.waterMl), "von ${liters(d.waterGoal)}", { it.water }, onClick = acts.waterInfo))
    add(Glance(Icons.Rounded.Favorite, "Erholung", d.recovery ?: "–", d.recoveryHint ?: "braucht Schlaf", { it.weight }) { acts.classic("recovery") })
    if (!d.simple) add(Glance(Icons.Rounded.Bolt, "Aktiv", "${n0(d.activeKcal)} kcal", "von ${n0(d.activeGoal.toDouble())}", { it.protein }, week.map { if (it == d.today) d.activeKcal else d.totals(it)?.activeKcal ?: 0.0 }) { acts.classic("sport") })
    if (!d.simple) add(Glance(Icons.Rounded.Flag, "Ziel", d.trend?.forecast?.let { dayMonth(it) } ?: "offen", if (d.trend?.forecast != null) "bei dem Tempo" else "keine Prognose", { it.weight }) { acts.classic("trend") })
    if (!d.simple) add(Glance(Icons.Rounded.CalendarMonth, "Woche", d.avgOf { d.eatenOn(it) }?.let { "Ø ${n0(it)}" } ?: "–", "kcal am Tag", { it.food }, week.map { d.eatenOn(it) }) { acts.classic("week") })
    d.fasting?.let { f -> add(Glance(Icons.Rounded.Timer, "Fasten", "${f.clock} h", if (f.done) "geschafft" else "von ${f.goalHours} h", { it.protein }) { acts.classic("fasting") }) }
}

@Composable
internal fun GlanceGrid(s: Skin, list: List<Glance>, cols: Int = 2) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    list.chunked(cols).forEach { row -> RowOf(8) {
        row.forEach { g ->
            Row(Modifier.weight(1f).fillMaxHeight().tile(s.card, s.radius * .8f, g.label, g.onClick).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cols < 3) Sign(s, g.icon, g.color(s), 38)
                Column(Modifier.weight(1f).padding(start = if (cols < 3) 9.dp else 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        T(g.label, 13.5, s.mute, lines = 1, line = 16, modifier = Modifier.weight(1f))
                        if (g.bars.any { it > 0 } && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) Mini(s, g.bars, g.zoom)
                    }
                    Big(g.value, 21, weight = FontWeight.Bold, tight = -0.03)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        T(g.sub, 13, s.mute, FontWeight.Medium, lines = 1, line = 16, modifier = Modifier.weight(1f))
                        g.steps?.let { StepsMark(it, s.ink, 13) }
                    }
                }
            }
        }
        repeat(cols - row.size) { Box(Modifier.weight(1f)) }
    } }
}

/** Sieben winzige Balken, der letzte ist heute. */
@Composable
private fun Mini(s: Skin, v: List<Double>, zoom: Boolean) {
    val lo = if (zoom) v.min() else 0.0; val span = (v.max() - lo).coerceAtLeast(1e-6)
    Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        v.forEachIndexed { i, x -> Box(Modifier.width(4.dp).height((2 + 14 * (x - lo) / span).dp).clip(CircleShape).background(if (i == v.lastIndex) s.ink else s.ink.copy(alpha = .32f))) }
    }
}

/** Serie, Medaille, kleiner Schritt und Essensideen, wie im bisherigen Design. */
@Composable
internal fun Extras(s: Skin, d: Dash, acts: Acts) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    RowOf(8) {
        Extra(s, Icons.Rounded.LocalFireDepartment, if (d.streak == 1) "1 Tag" else "${d.streak} Tage", if (d.jokers > 0) "Serie, ${d.jokers} Joker" else "deine Serie", s.protein, Modifier.weight(1f), acts.streakInfo)
        d.medal?.let { (value, sub) -> Extra(s, Icons.Rounded.EmojiEvents, value, sub, s.weight, Modifier.weight(1f), acts.medalInfo) }
            ?: Extra(s, Icons.Rounded.CalendarMonth, "Verlauf", "alle Tage", s.sleep, Modifier.weight(1f)) { acts.tab(1, null) }
    }
    if (d.step.isNotEmpty() && !d.stepDone) Card(s) {
        T("Kleiner Schritt für heute", 14, s.mute, lines = 1)
        T(d.step, 17, modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WideButton("Geschafft", 44, s.radius * 2 / 3, s.accent, s.onAccent, Modifier.weight(1.2f), Icons.Rounded.Check, 16, FontWeight.Bold, acts.stepDone)
            WideButton("Etwas anderes", 44, s.radius * 2 / 3, if (s.dark) s.soft else s.ink.copy(alpha = .08f), s.ink, Modifier.weight(1f), null, 15, FontWeight.SemiBold, acts.otherStep)
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).tile(s.card, s.radius * .8f, "Was kann ich noch essen?", acts.ideas).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(Icons.Rounded.Restaurant, 22, if (s.dark) s.food else s.ink); T("Was kann ich noch essen?", 16, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), lines = 1); T("›", 18, s.mute)
    }
}

@Composable
private fun Extra(s: Skin, icon: ImageVector, value: String, sub: String, color: Color, modifier: Modifier, onClick: () -> Unit) =
    Row(modifier.tile(s.card, s.radius * .8f, sub, onClick).padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Sign(s, icon, color, 38)
        Column(Modifier.padding(start = 9.dp)) { Big(value, 19, weight = FontWeight.Bold, tight = -0.02); T(sub, 13, s.mute, FontWeight.Medium, lines = 1, line = 16) }
    }

internal val Dash.likeBefore get() = if (forDay == today) "Wie gestern" else "Wie am Tag davor"

/** Tag, für den eingetragen wird: heute, gestern oder einer aus dem Kalender. */
@Composable
internal fun EntryDayRow(s: Skin, d: Dash, acts: Acts) {
    var open by remember { mutableStateOf(false) }
    val day = d.forDay; val other = day < d.today.minusDays(1)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        @Composable
        fun chip(text: String, on: Boolean, icon: ImageVector? = null, onClick: () -> Unit) = Row(
            Modifier.height(44.dp).tile(if (on) s.accent else if (s.dark) s.soft else s.card, 22, text, onClick).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) { val c = if (on) s.onAccent else s.ink; if (icon != null) Ic(icon, 20, c); T(text, 15.5, c, FontWeight.Bold, lines = 1) }
        chip("Heute", day == d.today) { acts.chooseDay(d.today) }
        chip("Gestern", day == d.today.minusDays(1)) { acts.chooseDay(d.today.minusDays(1)) }
        chip(if (other) dayShort(day, d.today) else "Anderer Tag", other, Icons.Rounded.CalendarMonth) { open = true }
    }
    if (open) de.healthbuddy.app.ui.DayDialog(day, d.today, { open = false }) { open = false; acts.chooseDay(it) }
}

/** Weitere Wege zum Eintragen, die nicht auf den großen Tasten liegen. */
@Composable
internal fun MoreWays(s: Skin, d: Dash, acts: Acts) {
    val before = d.before.filter { it.mealType == d.meal || (d.meal == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) }
    val list = listOfNotNull(
        if (before.isNotEmpty()) d.likeBefore to acts.likeYesterday else null,
        "Von Hand" to acts.manualFood, "Meine Lebensmittel" to acts.ownFoods, "Speisekarte" to acts.menuPhoto, "Galerie" to acts.gallery, "Kühlschrank" to acts.fridge,
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { (t, a) -> Box(Modifier.heightIn(min = 44.dp).tile(if (s.dark) s.soft else s.card, 22, t, a).padding(horizontal = 15.dp), contentAlignment = Alignment.Center) { T(t, 15.5, lines = 1) } }
    }
}

// ---------- Ein Tag ----------

private class Slot(val type: Int, val label: String, val share: Double)
private val SLOTS = listOf(Slot(MealType.MEAL_TYPE_BREAKFAST, "Frühstück", .25), Slot(MealType.MEAL_TYPE_LUNCH, "Mittag", .35), Slot(MealType.MEAL_TYPE_DINNER, "Abendessen", .30), Slot(MealType.MEAL_TYPE_SNACK, "Snacks", .10))

/** Anteil einer Mahlzeit am Tagesziel. */
internal fun mealShare(type: Int) = SLOTS.firstOrNull { it.type == type }?.share ?: .10

/** Ein Tag im Einzelnen: Werte, Sport, Nacht und jede Mahlzeit zum Ändern und Löschen. [foodFirst]: die Mahlzeiten stehen oben. */
@Composable
internal fun DayBody(s: Skin, d: Dash, acts: Acts, day: LocalDate, foodFirst: Boolean = false, onWeight: () -> Unit = { acts.open("weight") }) {
    val eaten = d.eatenOn(day); val sport = d.sportOn(day); val sleep = d.sleepOn(day); val kg = d.kgOn(day)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RowOf(8) {
            val ok = d.kcalOk(day)
            Value(s, if (d.simple) "Essen" else "kcal", if (eaten < 1) "–" else if (d.simple) (if (ok == true) "passt" else "naja") else n0(eaten), if (d.simple || eaten < 1) "" else "von ${n0(d.budgetOn(day))}") { tellFood(d, acts, day) }
            Value(s, "Eiweiß", if (eaten < 1) "–" else if (d.simple) (if (d.proteinOn(day) >= d.proteinGoal * .8) "gut" else "wenig") else "${n0(d.proteinOn(day))} g", if (d.simple || eaten < 1) "" else "von ${d.proteinGoal} g") { tellProtein(d, acts, day) }
            Value(s, "Schritte", d.stepsOn(day).takeIf { it > 0 }?.let { n0(it.toDouble()) } ?: "–", "von ${n0(d.stepGoal.toDouble())}") { tellSteps(d, acts, day) }
        }
        if (foodFirst) DayMeals(s, d, acts, day)
        RowOf(8) {
            Value(s, "Schlaf", sleep?.let { "${hm(it)} h" } ?: "–", d.night(day)?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "Nacht davor") { acts.open("nights:$day") }
            Value(s, "Sport", if (sport.isEmpty()) "–" else "${sport.sumOf { it.minutes }} min", (d.credit[day] ?: 0.0).takeIf { it >= 1 && !d.simple && day != d.today }?.let { "+${n0(it)} kcal" } ?: if (sport.isEmpty()) "Pause" else if (sport.size == 1) "1 Einheit" else "${sport.size} Einheiten") { if (sport.size == 1) acts.session(sport[0]) else acts.open("trainings") }
            Value(s, "Gewicht", kg?.let { "${n1(it)}" } ?: "–", if (kg == null) "nicht gewogen" else "kg", onWeight)
        }
        if (sport.isNotEmpty()) Card(s) { sport.forEach { SportRow(s, d, it, acts, withDay = false) } }
        SkinAdd(s, "Sport", d, day) { acts.sportOn(day) }
        if (!foodFirst) DayMeals(s, d, acts, day)
    }
}

/** Was hinter kcal, Eiweiß und Schritten eines Tages steckt: heute die eigene Seite, sonst die Werte genau dieses Tages. */
internal fun tellFood(d: Dash, acts: Acts, day: LocalDate) = if (day == d.today) acts.todayInfo() else {
    val bonus = d.budgetOn(day) - d.kcalGoal
    val sum = if (d.eatenOn(day) < 1) "An diesem Tag ist nichts eingetragen." else if (d.simple) "" else "Zusammen ${n0(d.eatenOn(day))} von ${n0(d.budgetOn(day))} kcal" + if (bonus >= 1) ", davon ${n0(bonus)} durch Sport." else "."
    acts.explain("🍽️", "Gegessen, ${dayShort(day, d.today)}", (d.perMeal(day) { "${n0(it.sumOf { f -> f.kcal })} kcal" } + sum).filter { it.isNotEmpty() }.joinToString("\n"))
}
internal fun tellProtein(d: Dash, acts: Acts, day: LocalDate) = if (day == d.today) acts.classic("protein") else {
    val sum = if (d.eatenOn(day) < 1) "An diesem Tag ist nichts eingetragen." else if (d.simple) (if (d.proteinOn(day) >= d.proteinGoal * .8) "An diesem Tag war es genug Eiweiß." else "An diesem Tag war es eher wenig Eiweiß.") else "Zusammen ${n0(d.proteinOn(day))} von ${d.proteinGoal} g."
    acts.explain("🥚", "Eiweiß, ${dayShort(day, d.today)}", ((if (d.simple) emptyList() else d.perMeal(day) { "${n0(it.sumOf { f -> f.proteinG })} g" }) + sum).joinToString("\n"))
}
internal fun tellSteps(d: Dash, acts: Acts, day: LocalDate) = if (day == d.today) acts.stepsInfo() else {
    val n = d.stepsOn(day); val goal = n0(d.stepGoal.toDouble())
    acts.explain("👟", "Schritte, ${dayShort(day, d.today)}", if (n < 1) "Für diesen Tag sind keine Schritte da." else "${n0(n.toDouble())} Schritte, " + if (n >= d.stepGoal) "Ziel von $goal erreicht." else "dein Ziel sind $goal.")
}
/** Je Mahlzeit eine Zeile, ohne Zahlen nur der Name dessen, was es gab. */
private fun Dash.perMeal(day: LocalDate, value: (List<FoodEntry>) -> String): List<String> = SLOTS.mapNotNull { s ->
    foodsOn(day).orEmpty().filter { it.mealType == s.type || (s.type == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) }.takeIf { it.isNotEmpty() }?.let { l -> "${s.label}: ${if (simple) l.joinToString(", ") { it.name } else value(l)}" }
}

/** Die Mahlzeiten eines Tages, jede zum Ändern und Löschen. Lädt den Tag bei Bedarf nach. */
@Composable
internal fun DayMeals(s: Skin, d: Dash, acts: Acts, day: LocalDate) {
    LaunchedEffect(day, d.writes) { if (day != d.today) acts.needDay(day) }
    val foods = d.foodsOn(day)
    Column {
        Title(s, "Mahlzeiten", note = d.eatenOf(day))
        if (foods == null) Card(s) { T(if (d.eatenOn(day) < 1) "An diesem Tag ist nichts eingetragen." else "Wird geladen …", 15.5, s.mute, FontWeight.Medium) }
        else if (foods.isEmpty() && day != d.today) Card(s) { T("An diesem Tag ist nichts eingetragen.", 15.5, s.mute, FontWeight.Medium) }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { SLOTS.forEach { Meal(s, d, acts, day, it, foods) } }
        if (day != d.today) Box(Modifier.padding(top = 8.dp)) { SkinAdd(s, "Essen", d, day) { acts.eatOn(de.healthbuddy.app.ui.firstMissingMeal(foods.orEmpty()), day) } }
    }
}

/** „Essen nachtragen“, heute „Sport eintragen“. */
@Composable
internal fun SkinAdd(s: Skin, what: String, d: Dash, day: LocalDate, onClick: () -> Unit) =
    WideButton("$what ${if (day == d.today) "eintragen" else "nachtragen"}", 50, s.radius, s.accent, s.onAccent, Modifier, Icons.Rounded.Add, 17, FontWeight.Bold, onClick)

@Composable
private fun androidx.compose.foundation.layout.RowScope.Value(s: Skin, label: String, value: String, sub: String, onClick: () -> Unit) =
    Column(Modifier.weight(1f).fillMaxHeight().tile(s.card, s.radius * .75f, label, onClick).padding(horizontal = 11.dp, vertical = 8.dp)) {
        T(label, 13.5, s.mute, lines = 1); Big(value, 23, weight = FontWeight.Bold, tight = -0.03); if (sub.isNotEmpty()) T(sub, 12.5, s.mute, FontWeight.Medium, lines = 1)
    }

@Composable
private fun Meal(s: Skin, d: Dash, acts: Acts, day: LocalDate, slot: Slot, all: List<FoodEntry>) {
    val items = all.filter { it.mealType == slot.type || (slot.type == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) }.sortedBy { it.time }
    val now = day == d.today
    if (items.isEmpty() && !now) return
    Card(s) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(slot.label, 17, weight = FontWeight.Bold, lines = 1)
                val prot = if (slot.type == MealType.MEAL_TYPE_SNACK) "${n0(items.sumOf { it.proteinG })} g Eiweiß" else "${n0(items.sumOf { it.proteinG })} von ${n0(Protein.mealTarget(d.proteinGoal))} g Eiweiß"
                if (!d.simple) T("${n0(items.sumOf { it.kcal })} von ${n0(d.budgetOn(day) * slot.share)} kcal, $prot", 14, s.mute, FontWeight.Medium, lines = 1)
            }
            IconBox(Icons.Rounded.Add, "${slot.label} ${if (now) "eintragen" else "nachtragen"}", 40, 20, if (s.dark) s.soft else s.ink.copy(alpha = .08f), s.ink, 23) { if (now) acts.eat(slot.type) else acts.eatOn(slot.type, day) }
        }
        items.forEach { f ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (f.ownEntry) Modifier.tile(Color.Transparent, 8, "${f.name} ändern") { acts.editFood(f) } else Modifier), verticalAlignment = Alignment.CenterVertically) {
                Dish(f.name, 36, fallback = s.mute)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) { T(f.name, 16, lines = 2); T(listOf(clock(f.time), if (d.simple || f.proteinG < 1) "" else "${n0(f.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.joinToString(", "), 13.5, s.mute, FontWeight.Medium, lines = 1) }
                T(d.num(f.kcal), 16.5, weight = FontWeight.Bold)
                if (f.ownEntry) IconBox(Icons.Rounded.Close, "${f.name} löschen", 40, 20, Color.Transparent, s.mute, 19) { acts.deleteFood(f) }
            }
        }
    }
}

@Composable
private fun DaysPage(s: Skin, d: Dash, acts: Acts, start: LocalDate, foodFirst: Boolean) {
    var at by rememberSaveable { mutableStateOf(start.toString()) }
    val day = LocalDate.parse(at); val first = d.pastDays.first()
    val go = { to: LocalDate -> at = to.coerceIn(minOf(first, start), d.today).toString() }
    Page(s.bg, pad = s.pad, gap = 10, bottom = {
        RowOf(8) {
            WideButton(dayShort(day.minusDays(1), d.today), 54, s.radius, if (s.dark) s.soft else s.card, s.ink, Modifier.weight(1f), Icons.Rounded.ChevronLeft, 16, FontWeight.Bold) { go(day.minusDays(1)) }
            if (day < d.today) WideButton(dayShort(day.plusDays(1), d.today), 54, s.radius, if (s.dark) s.soft else s.card, s.ink, Modifier.weight(1f), Icons.Rounded.ChevronRight, 16, FontWeight.Bold) { go(day.plusDays(1)) }
            else WideButton("Essen", 54, s.radius, s.accent, s.onAccent, Modifier.weight(1f), Icons.Rounded.Add, 16, FontWeight.Bold) { acts.eat(HealthConnectManager.guessMealType(d.now.hour)) }
        }
    }) {
        Head(s, dayTitle(day, d.today), acts.back)
        DayStrip(s, d, day, all = true, onDay = go)
        DayBody(s, d, acts, day, foodFirst)
    }
}

// ---------- Alle Trainings ----------

@Composable
private fun TrainingsPage(s: Skin, d: Dash, acts: Acts) {
    var only by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = only != null) { only = null }
    val all = remember(d) { d.allSport }
    val list = all.filter { only == null || it.type == only }
    val monday = { x: LocalDate -> x.minusDays(x.dayOfWeek.value - 1L) }
    Page(s.bg, pad = s.pad, gap = 10, bottom = { WideButton("Training eintragen", 58, s.radius, s.accent, s.onAccent, icon = Icons.Rounded.Add, size = 18) { acts.addSport(null, null) } }) {
        Head(s, "Alle Trainings", acts.back)
        if (all.isEmpty()) Card(s) { T(if (d.syncing) "Wird gerade geladen …" else "In den letzten 12 Wochen ist noch kein Training da. Die Uhr trägt von selbst ein, oder du tippst unten.", 16, s.mute, FontWeight.Medium) }
        else {
            val weeks = (7L downTo 0L).map { monday(d.today).minusWeeks(it) }
            val mins = weeks.map { w -> list.filter { monday(it.start.toLocalDate()) == w }.sumOf { it.minutes }.toDouble() }
            Card(s, label = "Sportanalyse", onClick = { acts.classic("sport") }) {
                T("Minuten je Woche", 14.5, s.mute, modifier = Modifier.padding(bottom = 6.dp))
                Bars(mins, weeks.map { "${it.dayOfMonth}.${it.monthValue}." }, 84, s.ink.copy(alpha = .2f), if (s.dark) s.sport else s.ink, 7, radius = 8, top = mins.map { if (it > 0) n0(it) else "" }, labelSize = 12)
            }
            val types = all.groupingBy { it.type }.eachCount().entries.sortedByDescending { it.value }
            if (types.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf<Pair<String?, String>>(null to "Alle ${all.size}") + types.map { it.key to "${it.key} ${it.value}" }).forEach { (k, t) ->
                    val on = k == only
                    Box(Modifier.heightIn(min = 42.dp).tile(if (on) s.accent else s.card, 21, t) { only = k }.padding(horizontal = 15.dp), contentAlignment = Alignment.Center) { T(t, 15.5, if (on) s.onAccent else s.ink, lines = 1) }
                }
            }
            list.groupBy { monday(it.start.toLocalDate()) }.forEach { (w, l) ->
                val name = when (w) { monday(d.today) -> "Diese Woche"; monday(d.today).minusWeeks(1) -> "Letzte Woche"; else -> "Ab ${dayMonth(w)}" }
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp)) { T(name, 17.5, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); T("${l.size} ×, ${l.sumOf { it.minutes }} min", 15, s.mute) }
                    Card(s) { l.forEachIndexed { i, x -> if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(s.line)); SportRow(s, d, x, acts) } }
                }
            }
        }
    }
}

// ---------- Alle Nächte ----------

@Composable
private fun NightsPage(s: Skin, d: Dash, acts: Acts, start: LocalDate?) {
    val list = d.nights.sortedByDescending { it.date }
    var open by rememberSaveable { mutableStateOf((start ?: list.firstOrNull()?.date)?.toString() ?: "") }
    Page(s.bg, pad = s.pad, gap = 10, bottom = { WideButton("Schlafanalyse", 58, s.radius, s.accent, s.onAccent, icon = Icons.Rounded.Bedtime, size = 18) { acts.classic("sleep") } }) {
        Head(s, "Alle Nächte", acts.back)
        if (list.isEmpty()) Card(s) { T(if (d.syncing) "Wird gerade geladen …" else "Sobald deine Uhr eine Nacht gemessen hat, steht sie hier.", 16, s.mute, FontWeight.Medium) }
        else {
            val avg = list.map { it.asleepMin }.average().toInt()
            T("${list.size} Nächte, im Schnitt ${hm(avg)} h", 15.5, s.mute, modifier = Modifier.padding(horizontal = 4.dp))
            if (start != null && list.none { it.date == start }) Card(s) { T("Für die Nacht auf ${dayShort(start, d.today)} ist nichts gemessen.", 15.5, s.mute, FontWeight.Medium) }
        }
        list.forEach { n ->
            val on = open == n.date.toString()
            Column(Modifier.fillMaxWidth().tile(s.card, s.radius * .8f).then(if (on) Modifier.border(2.dp, if (s.dark) s.sleep else s.ink, RoundedCornerShape((s.radius * .8f).dp)) else Modifier).padding(horizontal = 14.dp, vertical = 3.dp).animateContentSize()) {
                NightRow(s, d, n) { open = if (on) "" else n.date.toString() }
                if (on) Column(Modifier.padding(top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    T("${clock(n.start.toLocalTime())} bis ${clock(n.end.toLocalTime())}", 15.5, s.mute)
                    if (n.hasStages) {
                        val cols = listOf(s.food, Color(0xFF5B86D9), s.ink.copy(alpha = .28f), if (s.dark) s.sleep else Color(0xFF5B3FD6))
                        Hypno(n.stages, cols, Modifier.fillMaxWidth().height(92.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { StageSum.of(n).forEachIndexed { i, (t, m) -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(cols[listOf(3, 1, 2)[i]])); T("$t ${hm(m)}", 15, modifier = Modifier.padding(start = 6.dp)) } } }
                    }
                    listOfNotNull(n.restingHr?.let { "Ruhepuls $it" }, n.hrvMs?.let { "HRV ${n0(it)} ms" }).takeIf { it.isNotEmpty() }?.let { T(it.joinToString(", "), 15.5) }
                }
            }
        }
    }
}
