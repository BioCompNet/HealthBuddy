package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.WorkoutEntry
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Was die Eintragen-Fenster über vergangene Tage wissen: wo schon etwas steht, und welche Trainings es gibt. */
internal class EntryDays(
    val food: Set<LocalDate> = emptySet(), val sport: Set<LocalDate> = emptySet(),
    val workouts: (LocalDate) -> List<WorkoutEntry> = { emptyList() }, val need: (LocalDate) -> Unit = {},
)
internal val LocalEntryDays = compositionLocalOf { EntryDays() }

private val SHORT = DateTimeFormatter.ofPattern("EE", Locale.GERMAN)
private val LONG = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)

/** „Heute“, „Gestern“ oder „So, 27.12.“. */
internal fun dayText(day: LocalDate, today: LocalDate = LocalDate.now()): String = when (day) {
    today -> "Heute"
    today.minusDays(1) -> "Gestern"
    else -> "${day.format(SHORT).removeSuffix(".")}, ${day.dayOfMonth}.${day.monthValue}." + if (day.year != today.year) "${day.year}" else ""
}

/** Text auf dem Knopf: bei vergangenen Tagen steht der Tag dabei, damit nichts im falschen landet. */
internal fun forDay(day: LocalDate, text: String, today: LocalDate = LocalDate.now()): String =
    if (day == today) text else "Für ${dayText(day, today).replace("Gestern", "gestern")} ${text.replaceFirstChar { it.lowercase() }}"

/** Heute, Gestern oder ein Tag aus dem Kalender. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayPills(day: LocalDate, color: Color, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now(), onDay: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill("Heute", selected = day == today, color = color) { onDay(today) }
        Pill("Gestern", selected = day == today.minusDays(1), color = color) { onDay(today.minusDays(1)) }
        val other = day < today.minusDays(1)
        Pill(if (other) "📅 ${dayText(day, today)}" else "📅 Anderer Tag", selected = other, color = color) { open = true }
    }
    if (open) DayDialog(day, today, { open = false }) { open = false; onDay(it) }
}

@Composable
internal fun DayDialog(day: LocalDate, today: LocalDate, onClose: () -> Unit, onDay: (LocalDate) -> Unit) = SheetDialog(onClose) { DayCalendar(day, today, onClose, onDay) }

/** Monatskalender mit einem Punkt für Essen und einem für Sport; kommende Tage lassen sich nicht wählen. */
@Composable
internal fun DayCalendar(day: LocalDate, today: LocalDate, onClose: () -> Unit, onDay: (LocalDate) -> Unit) {
    val known = LocalEntryDays.current
    var sel by remember { mutableStateOf(day) }
    var month by remember { mutableStateOf(YearMonth.from(day)) }
    val ink = MaterialTheme.colorScheme.onSurface
    val sport = Color(0xFF2EB67D)
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Welcher Tag?", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = ink, modifier = Modifier.weight(1f))
                Arrow("✕", "Schließen", true, onClose)
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Arrow("‹", "Monat davor", true) { month = month.minusMonths(1) }
                Text(month.format(MONTH), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Arrow("›", "Monat danach", month < YearMonth.from(today)) { month = month.plusMonths(1) }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach { Text(it, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
            val cells: List<LocalDate?> = List(month.atDay(1).dayOfWeek.value - 1) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { d -> if (d == null) Spacer(Modifier.weight(1f)) else Day(d, d == sel, d == today, d <= today, d in known.food, d in known.sport, sport, Modifier.weight(1f)) { sel = d } }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(Palette.Food to "Essen da", sport to "Sport da").forEach { (c, t) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).clip(CircleShape).background(c)); Spacer(Modifier.width(6.dp)); Text(t, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            Text(sel.format(LONG), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(top = 12.dp))
            Box(
                Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.primary).clickable { onDay(sel) },
                contentAlignment = Alignment.Center,
            ) { Text("Diesen Tag nehmen", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
        }
    }
}

@Composable
private fun Arrow(sign: String, label: String, on: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).clip(CircleShape).alpha(if (on) 1f else .3f).clickable(enabled = on, onClickLabel = label, onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { Text(sign, fontSize = if (sign == "✕") 16.sp else 26.sp, color = MaterialTheme.colorScheme.onSurface) }

@Composable
private fun Day(d: LocalDate, on: Boolean, today: Boolean, open: Boolean, food: Boolean, sport: Boolean, sportColor: Color, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 48.dp).alpha(if (open) 1f else .3f).clip(RoundedCornerShape(15.dp))
            .background(if (on) c.primary else if (today) c.primaryContainer else c.surfaceVariant.copy(alpha = .55f))
            .clickable(enabled = open, onClick = onClick)
            .semantics { selected = on; contentDescription = d.format(LONG) + (if (food) ", Essen da" else "") + (if (sport) ", Sport da" else "") },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("${d.dayOfMonth}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (on) c.onPrimary else if (today) c.onPrimaryContainer else c.onSurface)
        Row(Modifier.heightIn(min = 7.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (food) Box(Modifier.size(6.dp).clip(CircleShape).background(Palette.Food))
            if (sport) Box(Modifier.size(6.dp).clip(CircleShape).background(sportColor))
        }
    }
}
