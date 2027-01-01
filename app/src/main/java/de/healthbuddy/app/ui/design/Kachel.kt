package de.healthbuddy.app.ui.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val Apricot = Color(0xFFFF7A4D)
internal val Sun = Color(0xFFFFD23F)
internal val Mint = Color(0xFF6FDDA0)
internal val Lavender = Color(0xFFB9A4FF)
internal val Rose = Color(0xFFFF9CC6)
internal val Sky = Color(0xFF8CC4FF)
internal val Aqua = Color(0xFFCBE6FF)

/** Bereiche des Kachelrads. [STATS] liegt hinter „Körper“ und steht nicht auf dem Rad. */
enum class Area(val label: String, val icon: ImageVector, val color: Color, val tint: Color) {
    ALL("Überblick", Icons.Rounded.Dashboard, Sun, Color(0xFFFFF4CF)),
    FOOD("Essen", Icons.Rounded.Restaurant, Apricot, Color(0xFFFFE5DA)),
    SPORT("Sport", Icons.Rounded.FitnessCenter, Mint, Color(0xFFDDF6E7)),
    SLEEP("Schlaf", Icons.Rounded.Bedtime, Lavender, Color(0xFFEAE4FF)),
    BODY("Körper", Icons.Rounded.AccessibilityNew, Rose, Color(0xFFFFE6F0)),
    MOOD("Stimmung", Icons.Rounded.Mood, Color(0xFF5FD3CC), Color(0xFFDDF6F4)),
    CYCLE("Zyklus", Icons.Rounded.WaterDrop, Color(0xFFFF7F8E), Color(0xFFFFE7EA)),
    COACH("Coach", Icons.AutoMirrored.Rounded.Chat, Sky, Color(0xFFE0F0FF)),
    STATS("Statistiken", Icons.Rounded.QueryStats, Sky, Color(0xFFFFE6F0));

    /** Kacheln, mit denen ein Bereich anfängt. */
    val start: Board<Brick> get() = Board(when (this) {
        ALL -> listOf(Tile(Brick.FREE, 2, 2), Tile(Brick.SLEEP), Tile(Brick.SPORT), Tile(Brick.WEIGHT), Tile(Brick.PROTEIN), Tile(Brick.WATER), Tile(Brick.STEPS), Tile(Brick.MOOD), Tile(Brick.CYCLE), Tile(Brick.DAYS, 2, 1), Tile(Brick.RECOVERY), Tile(Brick.STREAK), Tile(Brick.TRAININGS, 2, 2))
        FOOD -> listOf(Tile(Brick.MEALS, 2, 3), Tile(Brick.PROTEIN), Tile(Brick.WATER), Tile(Brick.PLANNED, 2, 2), Tile(Brick.SHOP), Tile(Brick.FRIDGE), Tile(Brick.IDEAS), Tile(Brick.WEEK), Tile(Brick.DAYS, 2, 1))
        // Nur heute und der Überblick: Alles zum Starten liegt hinter dem Knopf in der Mitte (StartPage)
        SPORT -> listOf(Tile(Brick.NOW, 2, 2), Tile(Brick.SPORT), Tile(Brick.SPORTWEEK), Tile(Brick.NEXT, 2, 1), Tile(Brick.TRAININGS), Tile(Brick.RECOVERY))
        SLEEP -> listOf(Tile(Brick.SLEEP, 2, 1), Tile(Brick.HYPNO, 2, 2), Tile(Brick.DEEP), Tile(Brick.REM), Tile(Brick.BED), Tile(Brick.PULSE), Tile(Brick.NIGHTS, 2, 2))
        BODY -> listOf(Tile(Brick.FIGURE, 1, 3), Tile(Brick.WEIGHT), Tile(Brick.BELLY), Tile(Brick.FAT), Tile(Brick.MUSCLE), Tile(Brick.STATS), Tile(Brick.FORECAST, 2, 1), Tile(Brick.SIZES, 2, 2), Tile(Brick.PHOTOS), Tile(Brick.MEDAL))
        MOOD -> listOf(Tile(Brick.MOODWEEK, 2, 2), Tile(Brick.ENERGY), Tile(Brick.STRESS), Tile(Brick.GOODFOR, 2, 1), Tile(Brick.BREATHE), Tile(Brick.HELP), Tile(Brick.CHECK), Tile(Brick.PRIVACY))
        CYCLE -> listOf(Tile(Brick.CYCLE, 2, 2), Tile(Brick.CYCWEIGHT), Tile(Brick.APPETITE), Tile(Brick.CYCLEN), Tile(Brick.PERIOD), Tile(Brick.BEFORE, 2, 1), Tile(Brick.CYCCAL), Tile(Brick.PRIVACY))
        COACH -> listOf(Tile(Brick.DAY, 2, 2), Tile(Brick.STEP), Tile(Brick.STREAK), Tile(Brick.ASK, 2, 1), Tile(Brick.IDEAS), Tile(Brick.KNOW), Tile(Brick.MEDAL), Tile(Brick.RECOVERY))
        STATS -> listOf(Tile(Brick.RATIO, 2, 2), Tile(Brick.GIRTHS, 2, 2), Tile(Brick.LOST), Tile(Brick.BUTTER), Tile(Brick.CURVE, 2, 2))
    })

    companion object {
        val WHEEL = entries - STATS
        /** Felder auf dem Rad; der Zyklus nur, wenn der Bereich an ist. */
        internal fun wheel(d: Dash) = if (d.cycle != null) WHEEL else WHEEL - CYCLE
    }
}

/** Alle Kacheln des Kachelrads. Jede darf in jeden Bereich. */
enum class Brick(val label: String, val icon: ImageVector, val color: Color, val maxH: Int = 2) {
    FREE("Noch frei", Icons.Rounded.Restaurant, Apricot), MEALS("Mahlzeiten", Icons.Rounded.Restaurant, Apricot, 3), PLANNED("Geplantes Essen", Icons.Rounded.Event, Color.White),
    PROTEIN("Eiweiß", Icons.Rounded.EggAlt, Color.White), WATER("Wasser", Icons.Rounded.WaterDrop, Aqua), SHOP("Einkauf", Icons.Rounded.ShoppingCart, Sun),
    FRIDGE("Kühlschrank", Icons.Rounded.Kitchen, Color.White), IDEAS("Was esse ich noch?", Icons.Rounded.Lightbulb, Mint), WEEK("Woche", Icons.Rounded.CalendarViewWeek, Color.White),
    RECIPES("Rezepte", Icons.AutoMirrored.Rounded.MenuBook, Color.White), PRODUCTS("Lebensmittel", Icons.Rounded.Inventory2, Color.White), FASTING("Fasten", Icons.Rounded.Timer, Apricot),
    SPORT("Sport", Icons.AutoMirrored.Rounded.DirectionsRun, Mint), SPORTWEEK("Diese 7 Tage", Icons.Rounded.CalendarViewWeek, Color.White), STRENGTH("Kraft", Icons.Rounded.FitnessCenter, Sun),
    TRAININGS("Letzte Trainings", Icons.Rounded.History, Color.White), NEXT("Sportplan", Icons.Rounded.Event, Mint), STEPS("Schritte", Icons.AutoMirrored.Rounded.DirectionsWalk, Color.White),
    ACTIVE("Aktiv", Icons.Rounded.Bolt, Color.White), RECOVERY("Erholung", Icons.Rounded.Favorite, Rose),
    SLEEP("Schlaf", Icons.Rounded.Bedtime, Lavender), HYPNO("Verlauf", Icons.AutoMirrored.Rounded.ShowChart, Color.White), DEEP("Tief", Icons.Rounded.NightsStay, Color.White), REM("REM", Icons.Rounded.Visibility, Sky),
    BED("Ins Bett", Icons.Rounded.Alarm, Sun), PULSE("Ruhepuls", Icons.Rounded.MonitorHeart, Color.White), NIGHTS("Nächte davor", Icons.Rounded.History, Color.White),
    FIGURE("Deine Figur", Icons.Rounded.AccessibilityNew, Color.White, 3), WEIGHT("Gewicht", Icons.Rounded.MonitorWeight, Rose), BELLY("Bauch", Icons.Rounded.Straighten, Color.White),
    FAT("Fettanteil", Icons.Rounded.Opacity, Color.White), MUSCLE("Muskeln", Icons.Rounded.FitnessCenter, Color.White), STATS("Statistiken", Icons.Rounded.QueryStats, Sky),
    FORECAST("Vorhersage", Icons.Rounded.Timeline, Sun), SIZES("Alle Maße", Icons.Rounded.Straighten, Color.White), PHOTOS("Fotos", Icons.Rounded.PhotoLibrary, Rose),
    RATIO("Bauch im Verhältnis zur Größe", Icons.Rounded.Straighten, Color.White), GIRTHS("Umfang", Icons.Rounded.Timeline, Color.White), LOST("Was weg ist", Icons.Rounded.PieChart, Apricot),
    BUTTER("So viel Butter", Icons.Rounded.ShoppingBasket, Sun), CURVE("Gewicht im Verlauf", Icons.AutoMirrored.Rounded.ShowChart, Color.White),
    DAY("Dein Tag", Icons.AutoMirrored.Rounded.Chat, Sky), STEP("Kleiner Schritt", Icons.Rounded.Flag, Color.White), STREAK("Serie", Icons.Rounded.LocalFireDepartment, Sun),
    ASK("Frag mich etwas", Icons.Rounded.Edit, Color.White), KNOW("Coach-Verlauf", Icons.Rounded.School, Color.White), MEDAL("Medaille", Icons.Rounded.EmojiEvents, Sun),
    MOOD("Stimmung", Icons.Rounded.Mood, Color(0xFF5FD3CC)), MOODWEEK("Deine Woche", Icons.Rounded.Mood, Color(0xFF5FD3CC)), ENERGY("Energie", Icons.Rounded.Bolt, Color.White), STRESS("Stress", Icons.Rounded.Psychology, Color.White),
    GOODFOR("Was dir guttut", Icons.Rounded.Insights, Sun), BREATHE("Durchatmen", Icons.Rounded.Air, Lavender), HELP("Gut für dich", Icons.Rounded.Spa, Mint), CHECK("Monats-Check", Icons.Rounded.Checklist, Color.White), PRIVACY("Deine Daten", Icons.Rounded.Lock, Color.White),
    CYCLE("Zyklus", Icons.Rounded.WaterDrop, Color(0xFFFF7F8E)), CYCWEIGHT("Zyklusgewicht", Icons.Rounded.MonitorWeight, Color.White), APPETITE("Appetit", Icons.Rounded.Restaurant, Color.White), CYCLEN("Zykluslänge", Icons.Rounded.Timeline, Color.White),
    PERIOD("Periode", Icons.Rounded.WaterDrop, Color.White), BEFORE("Oft kurz davor", Icons.Rounded.Insights, Sun), CYCCAL("Kalender", Icons.Rounded.CalendarMonth, Color.White),
    DAYS("Letzte Tage", Icons.Rounded.CalendarMonth, Color.White), COSTS("KI-Kosten", Icons.Rounded.Payments, Color.White),
    STRETCH("Dehnen", Icons.Rounded.SelfImprovement, Sun), GYM("Gym", Icons.Rounded.FitnessCenter, Rose),
    RUN("Lauftrainer", Icons.AutoMirrored.Rounded.DirectionsRun, Mint), SWIM("Schwimmtrainer", Icons.Rounded.Pool, Sky),
    NOW("Jetzt dran", Icons.Rounded.Bolt, Color.White),
}

/** Schrift, Rad und Grundfarbe der Kachelseiten; das Drehrad zeigt „Körper“ damit in seinem eigenen Aussehen. */
internal class RadStyle(
    val font: androidx.compose.ui.text.font.FontFamily, val ink: Color, val wheel: WheelLook, val ground: Color?, val radius: Int = 26,
    /** Hat das Design die Seiten zum Planen der Woche? */
    val planner: Boolean = true,
    /** Farbe eines Bereichs auf dem Rad. */
    val paint: (Area) -> Color = { it.color },
)
internal val RAD_WHEEL = WheelLook(Color(0xFF1A1530), 280, 266, 238, 94, 18, 72, 174, 160)
internal val RAD_STYLE = RadStyle(Outfit, Color(0xFF1A1530), RAD_WHEEL, null)
internal val LocalRad = staticCompositionLocalOf { RAD_STYLE }
internal val RAD_SKIN get() = skinOf(de.healthbuddy.app.ui.AppDesign.KACHELRAD)

internal const val CELL = 97
internal const val SPACE = 10

/** Freie Höhe zwischen Kopf und Rad auf Seiten mit fill. */
internal val LocalRoom = staticCompositionLocalOf { 400.dp }

/** Oben, Mitte, unten: Die Mitte bekommt alle Höhe, die übrig bleibt, aber mindestens [least]; dann wird geschoben. */
@Composable
internal fun Stage(least: Dp, top: @Composable ColumnScope.() -> Unit, middle: @Composable () -> Unit, bottom: @Composable ColumnScope.() -> Unit) {
    val room = LocalRoom.current
    Layout(content = {
        Column(verticalArrangement = Arrangement.spacedBy(SPACE.dp), content = top); Box { middle() }; Column(verticalArrangement = Arrangement.spacedBy(SPACE.dp), content = bottom)
    }, modifier = Modifier.fillMaxWidth()) { (a, m, b), c ->
        val loose = c.copy(minHeight = 0, maxHeight = Constraints.Infinity); val pa = a.measure(loose); val pb = b.measure(loose); val gap = 8.dp.roundToPx()
        val h = (room.roundToPx() - pa.height - pb.height - 2 * gap).coerceAtLeast(least.roundToPx())
        val pm = m.measure(c.copy(minWidth = c.maxWidth, minHeight = h, maxHeight = h))
        layout(c.maxWidth, pa.height + pb.height + h + 2 * gap) { pa.place(0, 0); pm.place(0, pa.height + gap); pb.place(0, pa.height + h + 2 * gap) }
    }
}
/** Bei großer Systemschrift werden auch die Kacheln höher. */
@Composable internal fun cell(): Int = (CELL * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).toInt()

/** Oben die Leiste, in der Mitte die Kacheln, unten das Rad; die Kacheln laufen unter das Rad. Beim Tippen macht das Rad der Tastatur Platz. */
@Composable
internal fun RadFrame(tint: Color, place: Any, head: @Composable RowScope.() -> Unit, wheel: (@Composable (Color) -> Unit)?, below: Int = LocalRad.current.wheel.height, port: Port = rememberPort(), fill: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val bg by animateColorAsState(LocalRad.current.ground ?: tint, label = "Grund")
    val dens = LocalDensity.current
    // Ein neuer Bereich oder Tag fängt oben an
    var seen by rememberSaveable { mutableStateOf(place.toString()) }
    LaunchedEffect(place) { if (seen != place.toString()) { seen = place.toString(); port.scroll.scrollTo(0) } }
    val typing = WindowInsets.ime.getBottom(dens) > 0
    // Die schmale Gestenleiste darf auf dem Rad liegen, die Leiste mit drei Tasten nicht
    val bar = with(dens) { WindowInsets.navigationBars.getBottom(this).toDp() }.let { if (it > 30.dp) it else 0.dp }
    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().imePadding().padding(bottom = if (typing) 0.dp else bar)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = head)
        Box(Modifier.weight(1f).fillMaxWidth().port(port)) {
            key(place) {
                val low = if (typing || wheel == null) 14.dp else (below + 4).dp
                val list: @Composable () -> Unit = { Column(Modifier.fillMaxSize().verticalScroll(port.scroll).padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = low), verticalArrangement = Arrangement.spacedBy(SPACE.dp), content = content) }
                // Seiten, die den Platz genau füllen, müssen wissen, wie viel es ist
                if (fill) BoxWithConstraints(Modifier.fillMaxSize()) { CompositionLocalProvider(LocalRoom provides maxHeight - low - 2.dp, content = list) } else list()
            }
            if (wheel != null && !typing) Box(Modifier.align(Alignment.BottomCenter)) { wheel(bg) }
        }
    }
}

@Composable internal fun RowScope.HeadTitle(text: String) = Big(text, 29, weight = FontWeight.Bold, modifier = Modifier.weight(1f), tight = -0.02)
@Composable internal fun HeadButton(icon: ImageVector, label: String, onClick: () -> Unit) = IconBox(icon, label, 46, 23, Color.White, LocalRad.current.ink, 24, onClick = onClick)
@Composable
internal fun HeadPill(icon: ImageVector?, text: String, dark: Boolean = false, onClick: () -> Unit) {
    val ink = LocalRad.current.ink; val fg = if (dark) Color.White else ink
    Row(Modifier.height(46.tall()).tile(if (dark) ink else Color.White, 23, text, onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { icon?.let { Ic(it, 21, fg, Modifier.padding(end = 2.dp)) }; T(text, 16.5, fg, FontWeight.Bold, Modifier.padding(start = 4.dp), lines = 1) }
}

/**
 * Eine Kachel: Zeichen und Name, große Zahl, eine Zeile dazu; [body] füllt den Rest darunter, [side] den Platz rechts daneben
 * (nur in breiten Kacheln), [back] liegt dahinter und [end] frei darüber.
 */
@Composable
internal fun Kachel(
    color: Color, icon: ImageVector?, label: String, value: String = "", sub: String = "", modifier: Modifier = Modifier, big: Int = 31, bars: List<Double> = emptyList(), zoom: Boolean = false, subLines: Int = 1,
    /** Klein rechts neben dem Namen und rechts neben der Zeile unter der Zahl. */
    labelEnd: (@Composable () -> Unit)? = null, subEnd: (@Composable () -> Unit)? = null,
    end: (@Composable BoxScope.() -> Unit)? = null, onClick: (() -> Unit)? = null, back: (@Composable BoxScope.() -> Unit)? = null, sideW: Int = 180, side: (@Composable ColumnScope.() -> Unit)? = null, body: (@Composable ColumnScope.() -> Unit)? = null,
) = Box(modifier.fillMaxSize().tile(color, LocalRad.current.radius, label, onClick)) {
    back?.invoke(this)
    val narrow = LocalDensity.current.fontScale > 1.15f
    val mini = bars.takeLast(5).takeIf { !narrow }.orEmpty().takeIf { l -> side == null && l.count { it > 0 } > 1 }
    val head: @Composable ColumnScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) { icon?.let { Ic(it, 19, modifier = Modifier.padding(end = 1.dp)) }; T(label, 15, lines = 1, line = 19, modifier = Modifier.padding(start = if (icon != null) 5.dp else 0.dp).then(if (labelEnd != null) Modifier.weight(1f) else Modifier)); labelEnd?.invoke() }
        if (value.isNotEmpty()) Big(value, big, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp, end = if (mini != null) 46.dp else 0.dp))
        if (subEnd != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { T(sub, 14.5, weight = FontWeight.Medium, lines = 1, line = 18, modifier = Modifier.weight(1f).padding(end = 6.dp)); subEnd() }
        else if (sub.isNotEmpty()) T(sub, 14.5, weight = FontWeight.Medium, lines = subLines, line = 18)
    }
    Column(Modifier.fillMaxSize().padding(start = 15.dp, end = 13.dp, top = 11.dp, bottom = 9.dp)) {
        if (side == null) head() else Row(if (body == null) Modifier.weight(1f) else Modifier) {
            Column(Modifier.weight(1f), content = head)
            Column(Modifier.padding(start = 10.dp).width(sideW.dp).then(if (body == null) Modifier.fillMaxHeight() else Modifier), verticalArrangement = Arrangement.SpaceEvenly, content = side)
        }
        body?.invoke(this)
    }
    if (mini != null) Box(Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 14.dp)) { MiniBars(mini, zoom) }
    end?.invoke(this)
}

/** Fünf schmale Balken, der letzte ist heute. */
@Composable
private fun MiniBars(v: List<Double>, zoom: Boolean) {
    val ink = LocalRad.current.ink
    val lo = if (zoom) v.min() else 0.0; val span = (v.max() - lo).coerceAtLeast(1e-6); val floor = if (zoom) 10 else 4
    Row(Modifier.height(38.dp), horizontalArrangement = Arrangement.spacedBy(3.5.dp), verticalAlignment = Alignment.Bottom) {
        v.forEachIndexed { i, x -> Box(Modifier.width(6.dp).height((floor + (38 - floor) * (x - lo) / span).dp).clip(CircleShape).background(if (i == v.lastIndex) ink else ink.copy(alpha = .28f))) }
    }
}

/** Dunkle oder farbige Taste in einer Kachel. */
@Composable
internal fun TileButton(text: String, icon: ImageVector? = null, color: Color = LocalRad.current.ink, fg: Color = Color.White, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Row(modifier.height(44.tall()).tile(color, 22, text, onClick).padding(horizontal = 15.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Ic(it, 21, fg, Modifier.padding(end = 6.dp)) }; T(text, 16, fg, FontWeight.Bold, lines = 1)
    }

@Composable
internal fun RadGauge(share: Float, color: Color = LocalRad.current.ink, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(LocalRad.current.ink.copy(alpha = .13f))) { Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0f, 1f)).clip(CircleShape).background(color)) }

/** Zwei Kacheln nebeneinander, [h] Felder hoch. */
@Composable
internal fun Pair2(h: Int = 1, content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().height((cell() * h + SPACE * (h - 1)).dp), horizontalArrangement = Arrangement.spacedBy(SPACE.dp), content = content)
