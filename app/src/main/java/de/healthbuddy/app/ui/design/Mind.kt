package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.mind.DayNote
import de.healthbuddy.app.mind.MOODS
import de.healthbuddy.app.mind.MindSettings
import de.healthbuddy.app.mind.WellCheck
import de.healthbuddy.app.ui.AppDesign
import java.time.LocalDate

/** Stimmung und Zyklus: Rahmen, Farben und Bauteile, einmal gebaut für alle Designs. */
/** Kacheln, die [MindBrick] zeichnet. */
internal val Brick.isMind get() = this in Brick.MOOD..Brick.CYCCAL
/** Zyklus-Kacheln nur, wenn der Bereich an ist. */
internal fun Brick.mindFits(d: Dash) = this !in Brick.CYCLE..Brick.CYCCAL || d.cycle != null
internal val Teal = Color(0xFF5FD3CC)
internal val TealTint = Color(0xFFDDF6F4)
internal val Coral = Color(0xFFFF7F8E)
internal val CoralTint = Color(0xFFFFE7EA)
internal val Wine = Color(0xFFB3203A)
internal val MOOD_COLORS = listOf(Lavender, Sky, Color(0xFFFFF1B8), Mint, Sun)
internal val MOOD_ICONS = listOf(Icons.Rounded.SentimentVeryDissatisfied, Icons.Rounded.SentimentDissatisfied, Icons.Rounded.SentimentNeutral, Icons.Rounded.SentimentSatisfied, Icons.Rounded.SentimentVerySatisfied)

/** Was Stimmung und Zyklus auslösen können. */
class MindActs(
    val save: (DayNote) -> Unit = {},
    val check: (WellCheck) -> Unit = {},
    val settings: (MindSettings) -> Unit = {},
    /** Diktieren; der erkannte Text kommt zurück. null = auf diesem Handy nicht möglich. */
    val listen: (((String) -> Unit) -> Unit)? = null,
    val call: (String) -> Unit = {},
)

private val CLASSIC = Skin(
    FontFamily.Default, false, TealTint, Color.White, Color(0xFFF2F2F7), Color(0xFF241F3D), Color(0xFF645E7E), Color(0xFF6B5BE0), Color.White,
    Color(0xFFFF8A73), Color(0xFFF4B400), Lavender, Mint, Rose, Aqua, 22, 14,
)

/** Farben der Seiten in einem Design. Auf dunklem Grund trägt die Schrift die Farbe, sonst die Fläche. */
internal class MindLook(val design: AppDesign) {
    val s: Skin = if (design == AppDesign.CLASSIC) CLASSIC else skinOf(design)
    val wheel: WheelLook? = when (design) { AppDesign.KACHELRAD -> RAD_WHEEL; AppDesign.DREHRAD -> BIG_WHEEL; else -> null }
    fun card(c: Color) = if (s.dark) s.card else c
    fun plain() = if (s.dark) s.card else Color.White
    /** Ruhige Fläche in einer Karte, zum Beispiel für nicht gewählte Tasten. */
    fun soft() = s.ink.copy(alpha = if (s.dark) .14f else .07f)
    fun style() = RadStyle(s.font, s.ink, wheel ?: RAD_WHEEL, if (s.dark) s.bg else null)
}
internal val LocalMind = staticCompositionLocalOf { MindLook(AppDesign.KACHELRAD) }

private val PAGES = setOf("mood", "moodadd", "moodwhy", "good", "breathe", "muscles", "walk", "three", "worry", "check", "cycle", "cycleadd", "cyclecal", "mindata", "stretch", "stretchrun", "stretchown", "gym", "gymrun", "gymedit", "gymlift", "gymscan", "gymmax", "start") + TRAINER_PAGES
fun isMindPage(page: String) = page.substringBefore(':') in PAGES
/** „mood“ und „cycle“ sind in den Rad-Designs Felder des Rads und keine eigenen Seiten. */
internal fun isMindPageIn(design: AppDesign, page: String) = isMindPage(page) && !((page == "mood" || page == "cycle") && (design == AppDesign.KACHELRAD || design == AppDesign.DREHRAD))

@Composable
internal fun MindPage(design: AppDesign, page: String, d: Dash, acts: Acts) = MindScope(design) {
    val day = dateIn(page)?.takeIf { !it.isAfter(d.today) } ?: d.today
    when (page.substringBefore(':')) {
        "moodadd" -> MoodEntry(d, acts, day)
        "moodwhy" -> MoodWhy(d, acts)
        "good" -> GoodPage(d, acts)
        "breathe" -> BreathePage(acts)
        "muscles" -> StepsPage("Muskeln lösen", MUSCLES, acts)
        "walk" -> StepsPage("Kurz raus", WALK, acts, awake = false)
        "three" -> ThreePage(d, acts)
        "worry" -> WorryPage(d, acts)
        "check" -> CheckPage(d, acts)
        "cycleadd" -> CycleEntry(d, acts, day)
        "cyclecal" -> CycleCalendar(d, acts)
        "mindata" -> DataPage(d, acts)
        "stretch", "stretchrun", "stretchown" -> StretchPage(page, d, acts)
        "gym", "gymrun", "gymedit", "gymlift", "gymscan", "gymmax" -> GymPage(page, d, acts)
        "start" -> StartPage(page, d, acts)
        in TRAINER_PAGES -> TrainerPage(page, d, acts)
        "cycle" -> AreaPage(Area.CYCLE, d, acts)
        else -> AreaPage(Area.MOOD, d, acts)
    }
}

@Composable
internal fun MindScope(design: AppDesign, content: @Composable () -> Unit) {
    val look = MindLook(design)
    CompositionLocalProvider(LocalMind provides look, LocalRad provides look.style()) { DesignText(look.s.font, look.s.ink, content) }
}

/** Bereich als eigene Seite, für Designs ohne Rad: dieselben Kacheln wie im Kachelrad. */
@Composable
private fun AreaPage(area: Area, d: Dash, acts: Acts) = MindFrame(area.label, area.tint, acts.back, buttons = {
    if (area == Area.CYCLE) MindButton(Icons.Rounded.CalendarMonth, "Kalender") { acts.open("cyclecal") }
    MindButton(Icons.Rounded.Lock, "Deine Daten") { acts.open("mindata") }
}, bottom = { MainButton("Eintragen", Icons.Rounded.Add) { acts.open(if (area == Area.CYCLE) "cycleadd" else "moodadd") } }) { AreaTiles(area, d, acts) }

/** Die Kacheln eines Bereichs; das Drehrad zeigt sie über seinem Rad. */
@Composable
internal fun AreaTiles(area: Area, d: Dash, acts: Acts) {
    if (area == Area.MOOD) LowHint(d, acts)
    BrickGrid(Board(area.start.tiles.filter { it.kind.fits(d) })) { MindBrick(it, d, acts) }
}

@Composable internal fun MindButton(icon: ImageVector, label: String, onClick: () -> Unit) = LocalMind.current.let { IconBox(icon, label, 46, 23, it.plain(), it.s.ink, 24, onClick = onClick) }

@Composable
internal fun MainButton(text: String, icon: ImageVector? = Icons.Rounded.Check, onClick: () -> Unit) = LocalMind.current.let { WideButton(text, 60, 26, it.s.accent, it.s.onAccent, icon = icon, onClick = onClick) }

/** Seite mit Titel und Schließen; unten steht das Rad oder eine feste Taste. */
@Composable
internal fun MindFrame(
    title: String, tint: Color, close: () -> Unit, place: Any = title, buttons: @Composable RowScope.() -> Unit = {},
    wheel: (@Composable (Color) -> Unit)? = null, bottom: (@Composable () -> Unit)? = null, fill: Boolean = false, below: Int = LocalRad.current.wheel.height, content: @Composable ColumnScope.() -> Unit,
) = Box {
    RadFrame(tint, place, head = { HeadTitle(title); buttons(); MindButton(Icons.Rounded.Close, "Schließen", close) }, wheel = wheel ?: bottom?.let { b ->
        { bg -> Box(Modifier.fillMaxWidth().background(bg).padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) { b() } }
    }, below = if (wheel != null) below else 84, fill = fill, content = content)
}

/** Weiße (oder im dunklen Design graue) Karte mit Zeichen und Namen, so hoch wie ihr Inhalt. */
@Composable
internal fun MindCard(icon: ImageVector?, label: String, color: Color = LocalMind.current.plain(), modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().tile(color, 26, label, onClick).padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 13.dp)) {
        if (label.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) { icon?.let { Ic(it, 19, modifier = Modifier.padding(end = 6.dp)) }; T(label, 15, lines = 1) }
        content()
    }

@Composable
internal fun Face(mood: Int, size: Int, modifier: Modifier = Modifier) = Box(modifier.size(size.dp).clip(CircleShape).background(MOOD_COLORS[mood - 1]), contentAlignment = Alignment.Center) { Ic(MOOD_ICONS[mood - 1], size * .74f, Color(0xFF1A1530), label = MOODS[mood - 1]) }

/** Auswahl zum Antippen, beliebig viele. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <E> Chips(all: List<E>, on: Set<E>, name: (E) -> String, color: Color = LocalMind.current.s.accent, fg: Color = LocalMind.current.s.onAccent, onToggle: (E) -> Unit) {
    val look = LocalMind.current
    FlowRow(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { e -> val sel = e in on
            Box(Modifier.heightIn(min = 42.dp).tile(if (sel) color else look.soft(), 21, name(e)) { onToggle(e) }.semantics { role = Role.Checkbox; stateDescription = if (sel) "gewählt" else "nicht gewählt" }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { T(name(e), 15, if (sel) fg else look.s.ink, lines = 1) }
        }
    }
}

/** Stufe 1 bis 5; noch einmal auf dieselbe Stufe nimmt sie zurück. */
@Composable
internal fun Steps5(value: Int?, color: Color, label: String, onSet: (Int?) -> Unit) {
    val look = LocalMind.current
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        (1..5).forEach { n -> Box(Modifier.weight(1f).heightIn(min = 44.dp).tile(Color.Transparent, 9, "$label $n von 5") { onSet(if (value == n) null else n) }.semantics { contentDescription = "$label $n von 5" }, contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(24.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp)).background(if (n <= (value ?: 0)) color else look.soft()))
        } }
    }
}

/** Mehrzeiliges Textfeld mit Diktieren. */
@Composable
internal fun Note(value: String, hint: String, acts: Acts, modifier: Modifier = Modifier, minHeight: Int = 46, onChange: (String) -> Unit) {
    val look = LocalMind.current
    Row(modifier.fillMaxWidth().heightIn(min = minHeight.dp).tile(look.soft(), 23).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = if (minHeight > 60) Alignment.Top else Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
            if (value.isEmpty()) T(hint, 16, look.s.ink.copy(alpha = .62f), FontWeight.Medium)
            androidx.compose.foundation.text.BasicTextField(
                value, { onChange(it.take(1000)) }, Modifier.fillMaxWidth(), cursorBrush = SolidColor(look.s.ink), maxLines = if (minHeight > 60) 14 else 4,
                textStyle = androidx.compose.material3.LocalTextStyle.current.copy(color = look.s.ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
            )
        }
        acts.mind.listen?.let { listen -> IconBox(Icons.Rounded.Mic, "Sagen", 44, 22, Color.Transparent, look.s.ink, 23) { listen { t -> onChange(if (value.isBlank()) t else "${value.trimEnd()} $t") } } }
    }
}

/** Der Tag, für den man einträgt, mit Pfeilen zu den Tagen davor. */
@Composable
internal fun DayPick(day: LocalDate, today: LocalDate, onDay: (LocalDate) -> Unit) = Row(Modifier.fillMaxWidth().height(46.dp).tile(LocalMind.current.plain(), 23), verticalAlignment = Alignment.CenterVertically) {
    IconBox(Icons.Rounded.ChevronLeft, "Tag davor", 46, 23, Color.Transparent, LocalMind.current.s.ink, 28) { onDay(day.minusDays(1)) }
    T(dayTitle(day, today), 16.5, weight = FontWeight.Bold, modifier = Modifier.weight(1f), align = androidx.compose.ui.text.style.TextAlign.Center, lines = 1)
    if (day.isBefore(today)) IconBox(Icons.Rounded.ChevronRight, "Tag danach", 46, 23, Color.Transparent, LocalMind.current.s.ink, 28) { onDay(day.plusDays(1)) } else Box(Modifier.size(46.dp))
}

/** Fragt vor dem Schließen, wenn etwas geändert und nicht gespeichert ist. */
@Composable
internal fun LeaveStrip(show: Boolean, onNo: () -> Unit, onYes: () -> Unit) {
    if (!show) return
    val look = LocalMind.current
    Row(Modifier.fillMaxWidth().tile(look.plain(), 26).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        T("Änderungen speichern?", 16, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); TileButton("Nein", null, look.soft(), look.s.ink, onClick = onNo); TileButton("Ja", Icons.Rounded.Check, look.s.accent, look.s.onAccent, onClick = onYes)
    }
}

/** Menü-Taste für Designs, deren Startseite sie braucht. */
@Composable internal fun MenuButton(acts: Acts) = MindButton(Icons.Rounded.Menu, "Menü", acts.menu)

/** Speichern oder verwerfen, auch mit der Zurück-Geste. */
@Composable internal fun GuardBack(changed: Boolean, leaving: Boolean, onAsk: () -> Unit) = BackHandler(enabled = changed && !leaving, onBack = onAsk)
