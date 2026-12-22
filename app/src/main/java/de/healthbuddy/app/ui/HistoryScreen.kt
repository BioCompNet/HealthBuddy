package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.DayTotals
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.WeightPoint
import de.healthbuddy.app.goal.GoalDirection
import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val dateFmt = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)

/**
 * Gewichtstrend in kg pro Woche: geglättet (Wasser-Schwankungen fallen raus) über die
 * letzten 4 Wochen, damit er das aktuelle Tempo zeigt. Null bei zu wenig Daten.
 */
fun weightTrendPerWeek(points: List<WeightPoint>, today: LocalDate = LocalDate.now()): Double? =
    de.healthbuddy.app.goal.trendPerWeek(
        points.map { it.time.atZone(java.time.ZoneId.systemDefault()).toLocalDate() to it.kg }, 28, today,
    )

@Composable
fun HistoryScreen(vm: MainViewModel) {
    @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion
    HistoryContent(
        vm.prefs.dailyKcalGoal, vm.history, vm.weights, vm.prefs.targetWeightKg.toDouble(),
        direction = vm.prefs.direction, proteinGoal = vm.prefs.effectiveProteinG,
        plannedPace = vm.prefs.paceKgPerWeek.toDouble(), strength = vm.strengthWeek, endurance = vm.enduranceWeek,
        credit = vm.creditByDay,
        trendReport = vm.trend, onOpenTrend = { vm.openDetail("trend") }, onOpenCoach = { vm.openDetail("coach") },
        onOpenWeek = { vm.openDetail("week") }, onDay = { vm.window = InfoWindow.Day(it) },
        scrollToKcal = vm.scrollTo == "kcal", onScrolled = { vm.scrollTo = null },
    )
}

@Composable
internal fun HistoryContent(
    goal: Int,
    allDays: List<DayTotals>,
    weights: List<WeightPoint>,
    target: Double,
    direction: GoalDirection = GoalDirection.LOSE,
    proteinGoal: Int = 130,
    plannedPace: Double = 0.5,
    strength: Int = 0,
    endurance: Int = 0,
    credit: Map<LocalDate, Double> = emptyMap(),
    trendReport: de.healthbuddy.app.analysis.TrendReport? = null,
    onOpenTrend: (() -> Unit)? = null,
    onOpenCoach: (() -> Unit)? = null,
    onOpenWeek: () -> Unit = {},
    onDay: (LocalDate) -> Unit = {},
    /** Einmal zu den Kalorien-Balken scrollen (Sprung aus dem Wochenbericht). */
    scrollToKcal: Boolean = false,
    onScrolled: () -> Unit = {},
) {
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val kcalIndex = 2 + listOfNotNull(onOpenTrend, onOpenCoach).size
    androidx.compose.runtime.LaunchedEffect(scrollToKcal) {
        if (scrollToKcal) { list.scrollToItem(kcalIndex); onScrolled() }
    }
    // eine Quelle für Balken und Text: die letzten 14 Tage
    val days = allDays.takeLast(14)
    // heute ist noch nicht fertig und würde die Schnitte nach unten ziehen
    val logged = days.filter { it.eatenKcal > 0 && it.date != LocalDate.now() }
    val trend = weightTrendPerWeek(weights)
    val gain = direction == GoalDirection.GAIN

    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item { Text("Verlauf", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }

        onOpenTrend?.let { open -> item { TrendLinkCard(trendReport, open) } }
        onOpenCoach?.let { open -> item { CoachLinkCard(open) } }

        item { WeekSummary(allDays, weights, direction, proteinGoal, plannedPace, trend, strength, endurance, onOpenWeek) }

        item {
            SectionCard("Kalorien, letzte 14 Tage", Icons.Default.BarChart, Palette.Food) {
                KcalBars(days, goal, gain, credit, onDay)
                Spacer(Modifier.height(8.dp))
                if (logged.isEmpty()) {
                    Text("Noch keine Mahlzeiten eingetragen.")
                } else {
                    val avg = logged.map { it.eatenKcal }.average()
                    // Vergleich mit dem Tagesbudget inkl. Sport-Gutschrift
                    val avgBudget = logged.map { goal + (credit[it.date] ?: 0.0) }.average()
                    val diff = avg - avgBudget
                    Text(String.format(Locale.GERMANY, "Ø %,.0f kcal an %d abgeschlossenen Tagen mit Einträgen", avg, logged.size))
                    Text(
                        when {
                            kotlin.math.abs(diff) < 50 -> String.format(Locale.GERMANY, "Im Schnitt genau auf deinem Tagesbudget (Ø %,.0f kcal inkl. Sport). 👍", avgBudget)
                            diff < 0 -> String.format(Locale.GERMANY, "Im Schnitt %,.0f kcal unter deinem Tagesbudget (Ø %,.0f kcal inkl. Sport).", -diff, avgBudget)
                            else -> String.format(Locale.GERMANY, "Im Schnitt %,.0f kcal über deinem Tagesbudget (Ø %,.0f kcal inkl. Sport).", diff, avgBudget)
                        },
                    )
                    if (logged.any { (credit[it.date] ?: 0.0) >= 1 }) {
                        Text("Trainingstage zählen mit ihrer Sport-Gutschrift (blauer Strich über dem Balken).", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            SectionCard(
                "Gewicht, letzte 90 Tage", Icons.Default.ShowChart, Palette.Weight,
                onOpenTrend?.let { Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Kurve und Prognose öffnen", onClick = it) } ?: Modifier,
            ) {
                if (weights.size < 2) {
                    Text("Für eine Kurve brauche ich mindestens zwei Gewichtswerte.")
                } else {
                    WeightChart(weights, target.takeIf { it > 0 })
                    Spacer(Modifier.height(8.dp))
                    trend?.let { Text(String.format(Locale.GERMANY, "Geglätteter Trend der letzten 4 Wochen: %+.2f kg pro Woche", it)) }
                }
            }
        }

        if (onOpenTrend == null) item {
            SectionCard("Zielprognose", Icons.Default.Flag, Palette.Steps) {
                val latest = weights.lastOrNull()?.kg
                when {
                    target <= 0 -> Text("Setz in den Einstellungen ein Zielgewicht, dann rechne ich aus, wann du es erreichst.")
                    latest == null -> Text("Trag dein Gewicht ein, dann kann ich rechnen.")
                    direction == GoalDirection.HOLD -> Text(String.format(Locale.GERMANY, "Du hältst dein Gewicht. Aktuell %.1f kg, Trend %+.2f kg pro Woche.", latest, trend ?: 0.0))
                    if (gain) latest >= target else latest <= target ->
                        Text(String.format(Locale.GERMANY, "🎉 Ziel erreicht! Du bist bei %.1f kg.", latest))
                    trend == null -> Text("Noch zu wenige Gewichtswerte über mindestens eine Woche für eine Prognose.")
                    // fast kein Tempo: sonst kämen Prognosen wie "im Jahr 2036"
                    (if (gain) trend < 0.05 else trend > -0.05) -> Text(
                        String.format(
                            Locale.GERMANY,
                            "Im Moment bewegt sich das Gewicht nicht in Richtung Ziel (%+.2f kg pro Woche). Das ist normal, Wasser schwankt. Gib es 2 Wochen, dann passe ich dein Ziel an.",
                            trend,
                        ),
                    )
                    else -> {
                        val weeks = kotlin.math.abs(latest - target) / kotlin.math.abs(trend)
                        val date = LocalDate.now().plusDays((weeks * 7).roundToInt().toLong())
                        Text(String.format(Locale.GERMANY, "Bei deinem Tempo erreichst du %.1f kg etwa am", target))
                        Text(date.format(dateFmt), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(String.format(Locale.GERMANY, "Noch %.1f kg, rund %.0f Wochen.", kotlin.math.abs(latest - target), weeks))
                    }
                }
            }
        }
    }
}

@Composable
private fun KcalBars(days: List<DayTotals>, goal: Int, gain: Boolean = false, credit: Map<LocalDate, Double> = emptyMap(), onDay: (LocalDate) -> Unit = {}) {
    val maxV = (days.maxOfOrNull { maxOf(it.eatenKcal, goal + (credit[it.date] ?: 0.0)) } ?: goal.toDouble()).coerceAtLeast(1.0) * 1.1
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    val open by rememberUpdatedState(onDay)
    Canvas(
        Modifier.fillMaxWidth().height(140.dp).pointerInput(days) {
            // jeder Tag hat die ganze Spalte als Tippfläche, auch über einem kurzen Balken
            detectTapGestures { p -> days.getOrNull((p.x / size.width * days.size).toInt())?.let { open(it.date) } }
        },
    ) {
        if (days.isEmpty()) return@Canvas
        val slot = size.width / days.size
        val barW = slot * 0.6f
        days.forEachIndexed { i, d ->
            val h = (d.eatenKcal / maxV * size.height).toFloat()
            val budget = goal + (credit[d.date] ?: 0.0)
            // kein Rot: über dem Ziel ist ein neutraler Farbton, kein Fehler
            val onTrack = if (gain) d.eatenKcal >= budget * 0.95 else d.eatenKcal <= budget * 1.05
            val color = when {
                d.eatenKcal == 0.0 -> line.copy(alpha = 0.2f)
                onTrack -> Palette.Steps
                else -> Color(0xFFB9A6F2)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h.coerceAtLeast(4f)),
                size = Size(barW, h.coerceAtLeast(4f)),
                cornerRadius = CornerRadius(8f, 8f),
            )
            // Trainingstag: Budget inkl. Gutschrift als kurzer blauer Strich
            if (budget - goal >= 1) {
                val by = (size.height - budget / maxV * size.height).toFloat()
                drawLine(Palette.Sport, Offset(i * slot + (slot - barW) / 2 - 2f, by), Offset(i * slot + (slot + barW) / 2 + 2f, by), 5f, cap = StrokeCap.Round)
            }
        }
        val gy = (size.height - goal / maxV * size.height).toFloat()
        drawLine(line, Offset(0f, gy), Offset(size.width, gy), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(days.firstOrNull()?.date?.let { "${it.dayOfMonth}.${it.monthValue}." } ?: "", style = MaterialTheme.typography.bodySmall)
        Text("– – Ziel $goal kcal", style = MaterialTheme.typography.bodySmall)
        Text("heute", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WeightChart(points: List<WeightPoint>, target: Double?) {
    val lo = minOf(points.minOf { it.kg }, target ?: Double.MAX_VALUE) - 1
    val hi = maxOf(points.maxOf { it.kg }, target ?: -Double.MAX_VALUE) + 1
    val t0 = points.first().time.epochSecond.toDouble()
    val t1 = points.last().time.epochSecond.toDouble().coerceAtLeast(t0 + 1)
    val dashColor = Palette.Steps
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        fun x(p: WeightPoint) = ((p.time.epochSecond - t0) / (t1 - t0) * size.width).toFloat()
        fun y(kg: Double) = (size.height - (kg - lo) / (hi - lo) * size.height).toFloat()
        target?.let {
            drawLine(dashColor, Offset(0f, y(it)), Offset(size.width, y(it)), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p), y(p.kg)) else path.lineTo(x(p), y(p.kg)) }
        drawPath(path, Palette.Weight, style = Stroke(6f, cap = StrokeCap.Round))
        points.forEach { drawCircle(Palette.WeightDark, 7f, Offset(x(it), y(it.kg))) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(String.format(Locale.GERMANY, "%.1f kg", points.first().kg), style = MaterialTheme.typography.bodySmall)
        if (target != null) Text(String.format(Locale.GERMANY, "– – Ziel %.1f kg", target), style = MaterialTheme.typography.bodySmall)
        Text(String.format(Locale.GERMANY, "%.1f kg", points.last().kg), style = MaterialTheme.typography.bodySmall)
    }
}

/** Wochenansicht: Durchschnitt statt Einzeltage, Trend gegen das geplante Tempo. */
@Composable
private fun WeekSummary(
    days: List<DayTotals>, weights: List<WeightPoint>, direction: GoalDirection, proteinGoal: Int,
    plannedPace: Double, trend: Double?, strength: Int, endurance: Int, onOpen: () -> Unit,
) {
    val monday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    val week = days.filter { !it.date.isBefore(monday) }
    // Schnitte nur über abgeschlossene Tage (montags früh sonst nur das Frühstück); heute ist trotzdem "eingetragen"
    val logged = week.filter { it.eatenKcal > 0 && it.date != LocalDate.now() }
    val loggedCount = week.count { it.eatenKcal > 0 }
    SectionCard(
        "Diese Woche", Icons.Default.Insights, Palette.Voice,
        Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Wochenbericht öffnen", onClick = onOpen),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("Ø kcal", if (logged.isEmpty()) "–" else String.format(Locale.GERMANY, "%,.0f", logged.map { it.eatenKcal }.average()), Palette.FoodDark)
            Stat("Ø Eiweiß", if (logged.isEmpty()) "–" else String.format(Locale.GERMANY, "%.0f g", logged.map { it.proteinG }.average()), Color(0xFFC48A00))
            Stat("Ø Schritte", if (week.isEmpty()) "–" else String.format(Locale.GERMANY, "%,.0f", week.map { it.steps.toDouble() }.average()), Palette.StepsDark)
        }
        Spacer(Modifier.height(6.dp))
        Text(String.format(Locale.GERMANY, "Eingetragen an %d von %d Tagen · 🏋️ %d× Kraft · 🏃 %d min Ausdauer", loggedCount, week.size, strength, endurance), style = MaterialTheme.typography.bodySmall)
        if (logged.isNotEmpty()) {
            val p = logged.map { it.proteinG }.average()
            Text(
                if (p >= proteinGoal * 0.9) "🥚 Eiweiß im Ziel, das schützt deine Muskeln."
                else String.format(Locale.GERMANY, "🥚 Im Schnitt fehlen %.0f g Eiweiß pro Tag, z. B. ein Skyr oder Quark.", proteinGoal - p),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (trend != null && direction != GoalDirection.HOLD) {
            val wanted = if (direction == GoalDirection.GAIN) plannedPace else -plannedPace
            Text(
                String.format(Locale.GERMANY, "⚖️ Trend %+.2f kg/Woche, geplant %+.2f kg/Woche", trend, wanted) +
                    when {
                        kotlin.math.abs(trend - wanted) <= 0.2 -> " · genau im Plan ✓"
                        else -> " · ich passe dein Ziel automatisch an"
                    },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
