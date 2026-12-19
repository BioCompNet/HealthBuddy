package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val dateFmt = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)

/** Gewichtstrend in kg pro Woche (lineare Regression), null bei zu wenig Daten. */
fun weightTrendPerWeek(points: List<WeightPoint>): Double? {
    if (points.size < 3) return null
    val t0 = points.first().time.epochSecond
    val xs = points.map { (it.time.epochSecond - t0) / 86400.0 }
    val ys = points.map { it.kg }
    if (xs.last() - xs.first() < 7) return null
    val mx = xs.average()
    val my = ys.average()
    val num = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
    val den = xs.sumOf { (it - mx) * (it - mx) }
    if (den == 0.0) return null
    return num / den * 7
}

@Composable
fun HistoryScreen(vm: MainViewModel) {
    HistoryContent(vm.prefs.dailyKcalGoal, vm.history, vm.weights, vm.prefs.targetWeightKg.toDouble())
}

@Composable
internal fun HistoryContent(goal: Int, days: List<DayTotals>, weights: List<WeightPoint>, target: Double) {
    val logged = days.filter { it.eatenKcal > 0 }
    val trend = weightTrendPerWeek(weights)

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item { Text("Verlauf", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }

        item {
            SectionCard("Kalorien, letzte 14 Tage", Icons.Default.BarChart, Palette.Food) {
                KcalBars(days.takeLast(14), goal)
                Spacer(Modifier.height(8.dp))
                if (logged.isEmpty()) {
                    Text("Noch keine Mahlzeiten eingetragen.")
                } else {
                    val avg = logged.map { it.eatenKcal }.average()
                    val under = logged.sumOf { goal + it.activeKcal - it.eatenKcal }
                    Text("Ø ${avg.roundToInt()} kcal pro Tag an ${logged.size} Tagen mit Einträgen (28 Tage)")
                    Text(
                        if (under >= 0) "Zusammen ${under.roundToInt()} kcal unter Budget, grob %.1f kg Fett.".format(under / 7700)
                        else "Zusammen ${(-under).roundToInt()} kcal über Budget.",
                    )
                }
            }
        }

        item {
            SectionCard("Gewicht, letzte 90 Tage", Icons.Default.ShowChart, Palette.Weight) {
                if (weights.size < 2) {
                    Text("Für eine Kurve brauche ich mindestens zwei Gewichtswerte.")
                } else {
                    WeightChart(weights, target.takeIf { it > 0 })
                    Spacer(Modifier.height(8.dp))
                    trend?.let { Text("Trend: %+.2f kg pro Woche".format(it)) }
                }
            }
        }

        item {
            SectionCard("Zielprognose", Icons.Default.Flag, Palette.Steps) {
                val latest = weights.lastOrNull()?.kg
                when {
                    target <= 0 -> Text("Setz in den Einstellungen ein Zielgewicht, dann rechne ich aus, wann du es erreichst.")
                    latest == null -> Text("Trag dein Gewicht ein, dann kann ich rechnen.")
                    latest <= target -> Text("🎉 Ziel erreicht! Du bist bei %.1f kg.".format(latest))
                    trend == null -> Text("Noch zu wenige Gewichtswerte über mindestens eine Woche für eine Prognose.")
                    trend >= 0 -> Text("Im Moment geht das Gewicht nicht nach unten (%+.2f kg pro Woche). Bleib dran!".format(trend))
                    else -> {
                        val weeks = (latest - target) / -trend
                        val date = LocalDate.now().plusDays((weeks * 7).roundToInt().toLong())
                        Text("Bei deinem Tempo erreichst du %.1f kg etwa am".format(target))
                        Text(date.format(dateFmt), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Noch %.1f kg, rund %.0f Wochen.".format(latest - target, weeks))
                    }
                }
            }
        }
    }
}

@Composable
private fun KcalBars(days: List<DayTotals>, goal: Int) {
    val maxV = (days.maxOfOrNull { maxOf(it.eatenKcal, goal + it.activeKcal) } ?: goal.toDouble()).coerceAtLeast(1.0) * 1.1
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        if (days.isEmpty()) return@Canvas
        val slot = size.width / days.size
        val barW = slot * 0.6f
        days.forEachIndexed { i, d ->
            val budget = goal + d.activeKcal
            val h = (d.eatenKcal / maxV * size.height).toFloat()
            val color = when {
                d.eatenKcal == 0.0 -> line.copy(alpha = 0.2f)
                d.eatenKcal > budget -> Palette.Over
                else -> Palette.Steps
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h.coerceAtLeast(4f)),
                size = Size(barW, h.coerceAtLeast(4f)),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }
        val gy = (size.height - goal / maxV * size.height).toFloat()
        drawLine(line, Offset(0f, gy), Offset(size.width, gy), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(days.firstOrNull()?.date?.let { "${it.dayOfMonth}.${it.monthValue}." } ?: "", style = MaterialTheme.typography.bodySmall)
        Text("– – Budget $goal kcal", style = MaterialTheme.typography.bodySmall)
        Text("heute", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WeightChart(points: List<WeightPoint>, target: Double?) {
    val lo = minOf(points.minOf { it.kg }, target ?: Double.MAX_VALUE) - 1
    val hi = points.maxOf { it.kg } + 1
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
        Text("%.1f kg".format(points.first().kg), style = MaterialTheme.typography.bodySmall)
        if (target != null) Text("– – Ziel %.1f kg".format(target), style = MaterialTheme.typography.bodySmall)
        Text("%.1f kg".format(points.last().kg), style = MaterialTheme.typography.bodySmall)
    }
}
