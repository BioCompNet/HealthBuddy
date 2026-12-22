package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.analysis.TrendReport
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private val TrendTop = Color(0xFF2F80ED)
private val TrendBottom = Color(0xFF56CCF2)
private val TrendLine = Color(0xFF7B61FF)
private val ForecastColor = Color(0xFF27AE60)
private val longFmt = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)
private val shortFmt = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)

private fun kg(v: Double) = String.format(Locale.GERMANY, "%.1f kg", v)

/** Eine Zeile für die Startseite oder den Verlauf: Prognose-Datum. */
internal fun trendTileValue(r: TrendReport?): String? = when {
    r == null -> null
    r.reached -> "Erreicht"
    r.forecast != null -> r.forecast.format(shortFmt)
    else -> null
}

/** Seite „Bedarf & Prognose“: echter Verbrauch, geglättete Kurve mit Prognose, Zieldatum. */
@Composable
internal fun TrendContent(
    r: TrendReport?, gain: Boolean, onBack: () -> Unit, today: LocalDate = LocalDate.now(),
    onWeight: () -> Unit = {}, onEaten: () -> Unit = {}, onTarget: () -> Unit = {},
) {
    val openWindow = LocalOpenWindow.current
    val explainBurn = {
        openWindow(
            InfoWindow.Explain(
                "🔥", "Dein echter Verbrauch", "So viel verbrauchst du im Schnitt am Tag, mit Alltag und Sport. Isst du weniger, nimmst du ab, isst du mehr, nimmst du zu.",
                value = r?.tdee?.let { String.format(Locale.GERMANY, "%,d kcal", it) },
            ),
        )
    }
    FeaturePage(
        "Bedarf & Prognose", "Aus deinem Essen und deiner Waage gelernt", TrendTop, TrendBottom, onBack,
        hero = {
            if (r?.tdee != null) {
                Spacer(Modifier.height(14.dp))
                Text(String.format(Locale.GERMANY, "%,d", r.tdee), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Kurz erklärt", onClick = explainBurn).padding(horizontal = 12.dp))
                Text("kcal pro Tag verbrauchst du wirklich", color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp)
            }
        },
    ) {
        if (r == null) {
            PageCard("Noch keine Gewichtswerte", "⚖️", onClick = onWeight, onClickLabel = "Gewicht eintragen") {
                Text("Wieg dich ein paar Mal pro Woche morgens, dann lerne ich deinen echten Bedarf und sage dir, wann du dein Ziel erreichst.", color = PageSoft, fontSize = 13.sp)
            }
            return@FeaturePage
        }
        // 1) Gemessener Bedarf
        PageCard("Dein echter Verbrauch", "🔥") {
            if (r.tdee == null) {
                Text(
                    "Ich lerne noch. Dafür brauche ich mindestens 10 vollständig eingetragene Tage und 6 Wiegungen in 4 Wochen " +
                        "(gerade: ${r.tdeeDays} Tage).",
                    fontSize = 13.sp, color = PageSoft,
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TrendStat("Gegessen Ø", r.avgIntake?.let { String.format(Locale.GERMANY, "%,d", it) } ?: "–", Color(0xFFE64A19), onEaten)
                    TrendStat("Waage", r.perWeek?.let { String.format(Locale.GERMANY, "%+.2f", it) + " kg/W" } ?: "–", TrendLine, onWeight)
                    TrendStat("Verbrauch", String.format(Locale.GERMANY, "%,d", r.tdee), TrendTop, explainBurn)
                }
                Spacer(Modifier.height(8.dp))
                r.plannedTdee?.let { p ->
                    val d = r.tdee - p
                    Text(
                        when {
                            abs(d) < 80 -> String.format(Locale.GERMANY, "Passt genau zur Schätzung aus dem Fragebogen (%,d kcal). 👍", p)
                            d > 0 -> String.format(Locale.GERMANY, "Du verbrauchst etwa %,d kcal mehr als anfangs geschätzt (%,d). Schön!", d, p)
                            else -> String.format(Locale.GERMANY, "Etwa %,d kcal weniger als anfangs geschätzt (%,d). Kein Problem, das Tagesziel passt sich an.", -d, p)
                        },
                        fontSize = 13.sp, color = PageInk,
                    )
                }
                Text(
                    "Rechnung: Ø gegessen an ${r.tdeeDays} Tagen minus Gewichtsänderung × 7.700 kcal pro kg. " +
                        "Alle 2 Wochen schlage ich dir damit ein neues Tagesziel vor.",
                    fontSize = 11.5.sp, color = PageSoft, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        // 2) Kurve
        PageCard("Gewicht ohne Wasser-Schwankungen", "📉") {
            Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Gewicht eintragen", onClick = onWeight)) { TrendChart(r, today) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
                Legend(Color(0xFFB9B3D6), "Waage", dot = true)
                Legend(TrendLine, "Trend")
                if (r.forecast != null) Legend(ForecastColor, "Prognose")
            }
            Text(
                "Die Waage schwankt täglich um 1 bis 2 kg (Wasser, Salz, Darminhalt). Die Linie glättet das, " +
                    "so siehst du, was wirklich passiert.",
                fontSize = 11.5.sp, color = PageSoft, modifier = Modifier.padding(top = 6.dp),
            )
        }
        // 3) Prognose
        PageCard("Wann bist du am Ziel?", "🎯", onClick = onTarget, onClickLabel = "Zielgewicht ändern") {
            when {
                r.target == null -> Text("Setz in den Einstellungen ein Zielgewicht, dann rechne ich das Datum aus.", fontSize = 13.sp, color = PageSoft)
                r.reached -> Text("🎉 Ziel erreicht! Trend ${kg(r.trendKg)}, Ziel ${kg(r.target)}.", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PageInk)
                r.forecast != null -> {
                    Text(String.format(Locale.GERMANY, "Bei deinem Tempo erreichst du %s etwa am", kg(r.target)), fontSize = 13.sp, color = PageSoft)
                    Text(r.forecast.format(longFmt), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = ForecastColor)
                    if (r.earliest != null && r.latest != null) {
                        Text("wahrscheinlich zwischen ${r.earliest.format(shortFmt)} und ${r.latest.format(longFmt)}", fontSize = 12.5.sp, color = PageSoft)
                    }
                    val weeks = ChronoUnit.DAYS.between(today, r.forecast) / 7.0
                    Text(
                        String.format(Locale.GERMANY, "Noch %.1f kg · rund %.0f Wochen · %+.2f kg pro Woche", abs(r.trendKg - r.target), weeks, r.perWeek ?: 0.0),
                        fontSize = 12.5.sp, color = PageInk, modifier = Modifier.padding(top = 4.dp),
                    )
                }
                r.stalled -> Text(
                    String.format(Locale.GERMANY, "Gerade %+.2f kg pro Woche, also kein klarer Schritt Richtung Ziel. Das ist oft nur Wasser. Bleib 2 Wochen dran, dann passe ich dein Tagesziel an.", r.perWeek ?: 0.0),
                    fontSize = 13.sp, color = PageInk,
                )
                else -> Text("Für eine Prognose brauche ich Wiegungen über mindestens eine Woche.", fontSize = 13.sp, color = PageSoft)
            }
        }
        if (gain) Text("Beim Zunehmen gilt dasselbe: die Linie zeigt echten Aufbau, nicht das Abendessen von gestern.", fontSize = 11.5.sp, color = PageSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun TrendStat(label: String, value: String, color: Color, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = color)
        Text(label, fontSize = 11.sp, color = PageSoft)
    }
}

@Composable
private fun Legend(c: Color, label: String, dot: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(if (dot) 8.dp else 14.dp, if (dot) 8.dp else 4.dp).clip(if (dot) CircleShape else RoundedCornerShape(2.dp)).background(c))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp, color = PageSoft)
    }
}

/** Waagenpunkte, geglättete Linie und gestrichelte Prognose bis zum Ziel. */
@Composable
private fun TrendChart(r: TrendReport, today: LocalDate) {
    val pts = r.points
    val end = r.forecast?.takeIf { ChronoUnit.DAYS.between(today, it) <= 400 } ?: today
    val start = pts.first().date
    val total = ChronoUnit.DAYS.between(start, end).coerceAtLeast(1).toFloat()
    val values = pts.mapNotNull { it.raw } + pts.map { it.trend } + listOfNotNull(r.target)
    val lo = values.min() - 0.6
    val hi = values.max() + 0.6
    Canvas(Modifier.fillMaxWidth().height(180.dp)) {
        fun x(d: LocalDate) = ChronoUnit.DAYS.between(start, d) / total * size.width
        fun y(v: Double) = (size.height - (v - lo) / (hi - lo) * size.height).toFloat()
        r.target?.let { t ->
            drawLine(ForecastColor.copy(alpha = 0.5f), Offset(0f, y(t)), Offset(size.width, y(t)), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        }
        pts.forEach { p -> p.raw?.let { drawCircle(Color(0xFFB9B3D6), 6f, Offset(x(p.date), y(it))) } }
        val path = Path()
        pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.date), y(p.trend)) else path.lineTo(x(p.date), y(p.trend)) }
        drawPath(path, TrendLine, style = Stroke(7f, cap = StrokeCap.Round))
        if (r.forecast != null && r.target != null && end == r.forecast) {
            drawLine(
                ForecastColor, Offset(x(pts.last().date), y(pts.last().trend)), Offset(x(r.forecast), y(r.target)), 6f,
                cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 14f)),
            )
            drawCircle(ForecastColor, 11f, Offset(x(r.forecast), y(r.target)))
        }
        drawCircle(Color.White, 9f, Offset(x(pts.last().date), y(pts.last().trend)))
        drawCircle(TrendLine, 6f, Offset(x(pts.last().date), y(pts.last().trend)))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(start.format(shortFmt), fontSize = 11.sp, color = PageSoft)
        Text("heute ${kg(r.trendKg)}", fontSize = 11.sp, color = TrendLine, fontWeight = FontWeight.Bold)
        if (end != today) Text("${end.format(shortFmt)} · ${kg(r.target ?: 0.0)}", fontSize = 11.sp, color = ForecastColor, fontWeight = FontWeight.Bold)
    }
}

/** Kurze, antippbare Karte im Verlauf. */
@Composable
internal fun TrendLinkCard(r: TrendReport?, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFE3F0FF), Color(0xFFE6FAF5))))
            .clickable(onClickLabel = "Bedarf und Prognose öffnen", onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🎯", fontSize = 26.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Bedarf & Zielprognose", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PageInk)
            Text(
                listOfNotNull(
                    r?.tdee?.let { String.format(Locale.GERMANY, "Verbrauch %,d kcal", it) },
                    when {
                        r?.reached == true -> "Ziel erreicht 🎉"
                        r?.forecast != null -> "Ziel ≈ ${r.forecast.format(shortFmt)}"
                        else -> null
                    },
                ).joinToString(" · ").ifEmpty { "Geglättete Kurve und Zieldatum" },
                fontSize = 12.sp, color = PageSoft,
            )
        }
        Text("›", fontSize = 26.sp, color = TrendTop)
    }
}
