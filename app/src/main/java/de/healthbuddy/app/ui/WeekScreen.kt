package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.analysis.WeekAnalysis
import de.healthbuddy.app.analysis.WeekReport
import de.healthbuddy.app.analysis.WeekTile
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WeekTop = Color(0xFF5B4BDB)
private val WeekBottom = Color(0xFF9B6BF2)
private val WeekInk = Color(0xFF2E2850)
private val WeekSoft = Color(0xFF6E6890)
private val Good = Color(0xFF2EB67D)
private val Warn = Color(0xFFE59A2F)

/** Kurze Zeile auf dem Startbildschirm (Sonntag und Montag). */
@Composable
internal fun WeekHomeCard(r: WeekReport, gain: Boolean, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFEDE9FF), Color(0xFFF6EEFF))))
            .clickable(onClickLabel = "Wochenbericht öffnen", onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("📊", fontSize = 26.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Dein Wochenbericht ist da", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = WeekInk)
            val good = r.tiles.count { it.good == true }
            Text("≈ ${WeekAnalysis.fatText(r, gain)} ${if (gain) "Aufbau" else "Fett"} · $good von ${r.tiles.size} Zielen grün",
                fontSize = 12.sp, color = WeekSoft)
        }
        Text("›", fontSize = 26.sp, color = WeekTop)
    }
}

@Composable
internal fun WeekContent(r: WeekReport, gain: Boolean, onBack: () -> Unit = {}, onTile: (String) -> Unit = {}, onWeight: () -> Unit = {}) {
    val fmt = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
    Column(Modifier.fillMaxWidth().background(Color(0xFFF7F5FB))) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(Brush.verticalGradient(listOf(WeekTop, WeekBottom))).statusBarsPadding().padding(bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = Color.White) }
                Text("Deine Woche", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Text("${r.from.format(fmt)} bis ${r.to.format(fmt)} · ${r.loggedDays} Tage eingetragen", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Text(WeekAnalysis.fatText(r, gain), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 48.sp)
            Text(if (gain) "geschätzter Aufbau-Überschuss" else "geschätzt an Körperfett", color = Color.White, fontSize = 13.sp)
            r.weightChange?.let {
                Text(
                    String.format(Locale.GERMANY, "Waage im Wochenschnitt: %+.1f kg", it),
                    color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Gewicht öffnen", onClick = onWeight).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(r.praise, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            r.tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { t -> Tile(t, Modifier.weight(1f)) { onTile(t.label) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFFFF4E0)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("🎯", fontSize = 22.sp)
                Spacer(Modifier.width(10.dp))
                Text(r.focus, fontSize = 13.sp, color = WeekInk, lineHeight = 18.sp)
            }
            Text("Fett geschätzt aus deinem Budget minus Gegessenem (7 700 kcal ≈ 1 kg). Die Waage schwankt durch Wasser, der Wochenschnitt ist ehrlicher als ein einzelner Tag.",
                fontSize = 11.sp, color = WeekSoft, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun Tile(t: WeekTile, modifier: Modifier, onClick: () -> Unit) {
    val col = when (t.good) { true -> Good; false -> Warn; null -> Color(0xFFB5B0CC) }
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).clickable(onClickLabel = "${t.label} öffnen", onClick = onClick).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.emoji, fontSize = 18.sp)
            Spacer(Modifier.width(6.dp))
            Text(t.label, fontSize = 12.5.sp, color = WeekSoft, modifier = Modifier.weight(1f))
            Box(Modifier.width(9.dp).height(9.dp).clip(RoundedCornerShape(5.dp)).background(col))
        }
        Text(t.value, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = WeekInk, modifier = Modifier.padding(top = 4.dp))
        Text(t.sub, fontSize = 11.5.sp, color = WeekSoft)
    }
}

@Composable
internal fun WeekPage(r: WeekReport?, gain: Boolean, onBack: () -> Unit, onTile: (String) -> Unit = {}, onWeight: () -> Unit = {}) {
    Box(Modifier.fillMaxSize().background(Color(0xFFF7F5FB))) {
        if (r != null) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { WeekContent(r, gain, onBack, onTile, onWeight) }
        else Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("📊", fontSize = 56.sp)
            Text("Noch zu wenig für einen Bericht", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Trag an mindestens 3 Tagen dein Essen ein, dann fasst der Bericht deine Woche zusammen.",
                textAlign = TextAlign.Center, color = WeekSoft, modifier = Modifier.padding(top = 6.dp))
            androidx.compose.material3.TextButton(onClick = onBack) { Text("Zurück") }
        }
    }
}
