package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.analysis.CompositionReport
import java.util.Locale
import kotlin.math.abs

private val FatColor = Color(0xFFFF9F43)
private val LeanColor = Color(0xFF4C8DF6)

private fun kg(v: Double) = String.format(Locale.GERMANY, "%+.1f kg", v).replace("+-", "−").replace("-", "−")

/** Fett oder Muskeln? Aus Körperfett/Magermasse der Waage. */
@Composable
internal fun CompositionCard(r: CompositionReport?) {
    SectionCard("Fett oder Muskeln?", Icons.Default.Insights, Palette.Food) {
        if (r == null) {
            Text(
                "Hast du eine Körperfettwaage? Wenn sie Körperfett oder Magermasse in Health Connect schreibt, zeige ich hier, " +
                    "ob du Fett oder Muskeln verlierst (ab 4 Messungen über 2 Wochen).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        Text("Letzte ${r.days} Tage, Trend aus ${r.points.size} Messungen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(when (r.good) { true -> "✅"; false -> "⚠️"; null -> "ℹ️" }, fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Text(r.title, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
        }
        // Aufteilung der Veränderung
        val f = abs(r.fatChange); val l = abs(r.leanChange)
        val tot = (f + l).coerceAtLeast(0.01)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xFFEFF1F5))) {
            if (f > 0.05) Box(Modifier.weight((f / tot).toFloat().coerceAtLeast(0.08f)).height(30.dp).background(FatColor), contentAlignment = Alignment.Center) {
                Text("${(f / tot * 100).toInt()} %", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            if (l > 0.05) Box(Modifier.weight((l / tot).toFloat().coerceAtLeast(0.08f)).height(30.dp).background(LeanColor), contentAlignment = Alignment.Center) {
                Text("${(l / tot * 100).toInt()} %", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Legend(FatColor, "🔥 Fett", kg(r.fatChange), Modifier.weight(1f))
            Legend(LeanColor, "💪 Muskeln & Wasser", kg(r.leanChange), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        TrendLines(r)
        Text(r.advice, fontSize = 13.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
        Text(
            "Körperfettwaagen schwanken von Tag zu Tag stark (Wasser, Uhrzeit). Ich nutze deshalb nur den Trend über Wochen.",
            fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun Legend(c: Color, label: String, value: String, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/** Fettmasse und Magermasse als zwei Linien (je eigene Skala, es geht um die Richtung). */
@Composable
private fun TrendLines(r: CompositionReport) {
    val pts = r.points
    val first = pts.first().date
    val span = java.time.temporal.ChronoUnit.DAYS.between(first, pts.last().date).toFloat().coerceAtLeast(1f)
    Canvas(Modifier.fillMaxWidth().height(90.dp)) {
        fun line(vals: List<Double>, c: Color) {
            val lo = vals.min(); val hi = vals.max(); val rng = (hi - lo).coerceAtLeast(0.5)
            val path = Path()
            pts.forEachIndexed { i, p ->
                val x = java.time.temporal.ChronoUnit.DAYS.between(first, p.date) / span * size.width
                val y = size.height * 0.1f + (1 - ((vals[i] - lo) / rng).toFloat()) * size.height * 0.8f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(c, 3.dp.toPx(), Offset(x, y))
            }
            drawPath(path, c, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        }
        line(pts.map { it.fatKg!! }, FatColor)
        line(pts.map { it.leanMass!! }, LeanColor)
    }
}
