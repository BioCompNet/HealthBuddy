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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.analysis.Fasting
import de.healthbuddy.app.analysis.FastingPhase
import de.healthbuddy.app.analysis.FastingState
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val FastTop = Color(0xFF8E2DE2)
private val FastBottom = Color(0xFF4A00E0)
private val FastRing = Color(0xFFFFC857)
private val fastHm = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
private val dayHm = DateTimeFormatter.ofPattern("EE HH:mm", java.util.Locale.GERMAN).withZone(ZoneId.systemDefault())

/** Fastenfenster: Ring seit der letzten Mahlzeit, Ziel wählbar, Phasen kurz erklärt. */
@Composable
internal fun FastingContent(
    state: FastingState?, enabled: Boolean, goalHours: Int, teen: Boolean,
    onToggle: (Boolean) -> Unit, onGoal: (Int) -> Unit, onBack: () -> Unit,
) {
    FeaturePage(
        "Fastenfenster", if (enabled) "Zeit seit deiner letzten Mahlzeit" else "Freiwillig: nur wenn es dir guttut", FastTop, FastBottom, onBack,
        hero = {
            if (enabled && state != null) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(200.dp)) {
                        val sw = 22f
                        drawArc(Color.White.copy(alpha = 0.2f), -90f, 360f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw))
                        drawArc(FastRing, -90f, 360f * state.progress, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.phase.emoji, fontSize = 26.sp)
                        Text(state.clock, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
                        Text("von $goalHours Stunden", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                }
                Text(
                    if (state.done) "🎉 Ziel geschafft! Iss, wenn du Hunger hast." else "Ziel um ${fastHm.format(state.goalAt)} Uhr",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                )
            }
        },
    ) {
        if (teen) {
            PageCard("Nicht für dich gedacht", "🌱") {
                Text("Intervallfasten ist für Jugendliche nicht empfohlen. Regelmäßig essen hilft dir beim Wachsen und beim Sport.", fontSize = 13.sp, color = PageSoft)
            }
            return@FeaturePage
        }
        PageCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Fasten-Timer anzeigen", fontWeight = FontWeight.Bold, color = PageInk)
                    Text("Kachel auf der Startseite, startet mit jeder Mahlzeit neu", fontSize = 12.sp, color = PageSoft)
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            if (enabled) {
                Text("Fastenziel", fontWeight = FontWeight.Bold, color = PageInk, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Fasting.CHOICES.forEach { h ->
                        val sel = h == goalHours
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(if (sel) Brush.linearGradient(listOf(FastTop, FastBottom)) else Brush.linearGradient(listOf(Color(0xFFF1ECFB), Color(0xFFF1ECFB))))
                                .clickable { onGoal(h) }.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$h:${24 - h}", fontWeight = FontWeight.ExtraBold, color = if (sel) Color.White else PageInk)
                            Text("$h h fasten", fontSize = 10.5.sp, color = if (sel) Color.White.copy(alpha = 0.9f) else PageSoft)
                        }
                    }
                }
            }
        }
        if (enabled) {
            state?.let { s ->
                PageCard("Letzte Mahlzeit", "🍽️") {
                    Text("${dayHm.format(s.lastMeal)} Uhr · ein neuer Eintrag startet den Timer neu.", fontSize = 13.sp, color = PageInk)
                }
            } ?: PageCard("Noch keine Mahlzeit", "🍽️") {
                Text("Sobald du etwas einträgst, läuft der Timer.", fontSize = 13.sp, color = PageSoft)
            }
            PageCard("Was passiert ungefähr?", "🧭") {
                val h = (state?.elapsed?.toMinutes() ?: 0) / 60.0
                FastingPhase.entries.forEach { p ->
                    val now = state != null && state.phase == p
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                        Text(p.emoji, fontSize = 18.sp, modifier = Modifier.width(30.dp))
                        Column(Modifier.weight(1f)) {
                            Text("ab ${p.fromH} h · ${p.title}", fontWeight = if (now) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (now) FastTop else if (h >= p.fromH) PageInk else PageSoft, fontSize = 13.5.sp)
                            Text(p.text, fontSize = 12.sp, color = PageSoft)
                        }
                    }
                }
            }
        }
        PageCard(tint = Color(0xFFFFF7E6)) {
            Text(
                "Ehrlich gesagt: Studien zeigen, dass Intervallfasten beim Abnehmen etwa so gut wirkt wie normales Kalorienzählen. " +
                    "Es hilft vor allem, wenn dir feste Essenszeiten das Durchhalten leichter machen.",
                fontSize = 12.sp, color = Color(0xFF6B4E16),
            )
        }
    }
}
