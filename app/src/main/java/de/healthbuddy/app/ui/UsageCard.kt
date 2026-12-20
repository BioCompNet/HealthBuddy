package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.ai.AiSource
import de.healthbuddy.app.ai.UsageStats
import java.util.Locale

private val Ink = Color(0xFF1F2540)
private val Soft = Color(0xFF6B7089)
private fun srcColor(s: AiSource) = when (s) { AiSource.LOCAL -> Color(0xFF4CB782); AiSource.GROQ -> Color(0xFFFF8A3D); AiSource.GEMINI -> Color(0xFF5B8DEF) }
private fun srcIcon(s: AiSource) = when (s) { AiSource.LOCAL -> "📱"; AiSource.GROQ -> "⚡"; AiSource.GEMINI -> "✨" }

/** 12.345 oder 12,3 Tsd. */
private fun tokens(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.GERMANY, "%.1f Mio.", n / 1_000_000.0)
    n >= 10_000 -> String.format(Locale.GERMANY, "%.1f Tsd.", n / 1000.0)
    else -> String.format(Locale.GERMANY, "%,d", n)
}

/** Schöne Verbrauchs-Statistik: Tokens pro Tag nach KI, Mahlzeiten, Anteile, Groq-Tageslimit. */
@Composable
fun UsageCard(s: UsageStats, groqActive: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF1F4FF), Color(0xFFFFF5EC)))).padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📊", fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Text("KI-Verbrauch", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigStat(Modifier.weight(1f), "Heute", s.todayRequests, s.todayTokens)
            BigStat(Modifier.weight(1f), "7 Tage", s.weekRequests, s.weekTokens)
            BigStat(Modifier.weight(1f), "Monat", s.monthRequests, s.monthTokens)
        }

        Spacer(Modifier.height(16.dp))
        Text("Tokens pro Tag · 14 Tage", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        val maxT = s.days.maxOf { it.total }.coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val n = s.days.size
            val bw = size.width / n
            s.days.forEachIndexed { i, d ->
                var y = size.height
                val x = i * bw + bw * 0.18f
                val w = bw * 0.64f
                if (d.total == 0) drawRoundRect(Color(0xFFE3E6F0), Offset(x, size.height - 3.dp.toPx()), Size(w, 3.dp.toPx()), CornerRadius(2.dp.toPx()))
                AiSource.entries.forEach { src ->
                    val h = size.height * (d.tokens[src] ?: 0) / maxT
                    if (h > 0) {
                        drawRoundRect(srcColor(src), Offset(x, y - h), Size(w, h), CornerRadius(4.dp.toPx()))
                        y -= h
                    }
                }
                if (i == n - 1) drawRoundRect(Ink.copy(alpha = 0.25f), Offset(x - 2.dp.toPx(), y - 4.dp.toPx()), Size(w + 4.dp.toPx(), size.height - y + 4.dp.toPx()), CornerRadius(6.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(s.days.first().date.let { "${it.dayOfMonth}.${it.monthValue}." }, fontSize = 10.sp, color = Soft)
            Text("heute", fontSize = 10.sp, color = Soft)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AiSource.entries.forEach { src ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(srcColor(src)))
                    Spacer(Modifier.width(4.dp))
                    Text(src.label, fontSize = 12.sp, color = Soft)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Donut(s.bySource, Modifier.size(96.dp))
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val total = s.bySource.values.sum().coerceAtLeast(1)
                AiSource.entries.forEach { src ->
                    val c = s.bySource[src] ?: 0
                    Text("${srcIcon(src)} ${src.label}: $c (${c * 100 / total} %)", fontSize = 13.sp, color = Ink)
                }
                Text("im Monat", fontSize = 11.sp, color = Soft)
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(Modifier.weight(1f), "🗣️", "${s.textMeals}", "per Sprache/Text")
            Pill(Modifier.weight(1f), "📷", "${s.photoMeals}", "per Foto")
            Pill(Modifier.weight(1f), "🧮", tokens(s.avgTokensPerMeal), "Tokens je Mahlzeit")
        }

        if (groqActive || s.groqToday > 0) {
            Spacer(Modifier.height(14.dp))
            Text("⚡ Groq heute (kostenloses Limit)", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            LimitBar("Anfragen", s.groqToday, UsageStats.GROQ_REQUESTS_PER_DAY)
            LimitBar("Tokens", s.groqTokensToday, UsageStats.GROQ_TOKENS_PER_DAY)
            Text("Ist das Limit erreicht, rechnet automatisch die lokale KI weiter.", fontSize = 11.sp, color = Soft)
        }
        if (s.monthUsd > 0.0005) {
            Spacer(Modifier.height(8.dp))
            Text(String.format(Locale.GERMANY, "Gemini-Kosten im Monat: %.3f $", s.monthUsd), fontSize = 12.sp, color = Soft)
        }
    }
}

@Composable
private fun BigStat(modifier: Modifier, label: String, requests: Int, tok: Int) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
        Text(label, fontSize = 12.sp, color = Soft)
        Text("$requests", fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = Ink)
        Text(if (requests == 1) "Anfrage" else "Anfragen", fontSize = 11.sp, color = Soft)
        Text("${tokens(tok)} Tokens", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF5B6CC9))
    }
}

@Composable
private fun Donut(by: Map<AiSource, Int>, modifier: Modifier) {
    Canvas(modifier) {
        val total = by.values.sum()
        val w = 14.dp.toPx()
        val o = Offset(w / 2, w / 2); val sz = Size(size.width - w, size.height - w)
        if (total == 0) { drawArc(Color(0xFFE3E6F0), 0f, 360f, false, o, sz, style = Stroke(w)); return@Canvas }
        var start = -90f
        AiSource.entries.forEach { src ->
            val sweep = 360f * (by[src] ?: 0) / total
            if (sweep > 0) drawArc(srcColor(src), start, sweep - 2f, false, o, sz, style = Stroke(w))
            start += sweep
        }
    }
}

@Composable
private fun Pill(modifier: Modifier, icon: String, value: String, label: String) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$icon $value", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
        Text(label, fontSize = 10.5.sp, color = Soft)
    }
}

@Composable
private fun LimitBar(label: String, used: Int, max: Int) {
    val f = (used.toFloat() / max).coerceIn(0f, 1f)
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = Soft, modifier = Modifier.width(64.dp))
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White)) {
            Box(Modifier.fillMaxWidth(f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(if (f > 0.8f) Color(0xFFF2545B) else Color(0xFFFF8A3D)))
        }
        Text(String.format(Locale.GERMANY, "%s / %s", tokens(used), tokens(max)), fontSize = 11.sp, color = Ink, modifier = Modifier.padding(start = 8.dp).width(96.dp))
    }
}
