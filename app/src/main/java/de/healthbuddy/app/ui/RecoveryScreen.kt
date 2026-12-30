package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.analysis.Light
import de.healthbuddy.app.analysis.Readiness
import de.healthbuddy.app.analysis.ReadinessFactor
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object RecoveryColors {
    val Green = Color(0xFF2EB67D)
    val Yellow = Color(0xFFF2A900)
    val Red = Color(0xFFE5534B)
    val Ink = Color(0xFF1F2A33)
    val Soft = Color(0xFF6B7780)
    val Page = Color(0xFFF3F7F6)
    fun of(l: Light) = when (l) { Light.GREEN -> Green; Light.YELLOW -> Yellow; Light.RED -> Red }
    fun ofScore(s: Int) = when { s >= 70 -> Green; s >= 45 -> Yellow; else -> Red }
    fun soft(l: Light) = when (l) { Light.GREEN -> Color(0xFFE6F7EF); Light.YELLOW -> Color(0xFFFFF4D6); Light.RED -> Color(0xFFFDE8E6) }
}

/** Kleine Ampel-Karte auf der Startseite. */
@Composable
internal fun RecoveryHomeCard(r: Readiness, onClick: () -> Unit) {
    val c = RecoveryColors.of(r.light)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(RecoveryColors.soft(r.light))
            .clickable(onClickLabel = "Erholung im Detail", onClick = onClick).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TrafficLight(r.light, Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text("Erholung heute", fontSize = 12.sp, color = RecoveryColors.Soft, fontWeight = FontWeight.SemiBold)
                Text(r.title, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = RecoveryColors.Ink)
                Text(r.advice, fontSize = 12.5.sp, lineHeight = 16.sp, color = RecoveryColors.Ink.copy(alpha = 0.8f), maxLines = 5)
            }
            Box(Modifier.size(54.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                Text("${r.score}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            r.factors.take(4).forEach { f ->
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.8f)).padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(f.score?.let { RecoveryColors.ofScore(it) } ?: Color(0xFFC5CCD1)))
                    Spacer(Modifier.width(4.dp))
                    FitText("${f.emoji} ${f.value}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = RecoveryColors.Ink, maxLines = 1)
                }
            }
        }
    }
}

/** Senkrechte Ampel mit drei Lichtern, das aktive leuchtet. */
@Composable
private fun TrafficLight(l: Light, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF2B3238)).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(Light.RED, Light.YELLOW, Light.GREEN).forEach { x ->
            val on = x == l
            Box(
                Modifier.size(16.dp).clip(CircleShape)
                    .background(if (on) RecoveryColors.of(x) else RecoveryColors.of(x).copy(alpha = 0.22f)),
            )
        }
    }
}

/** Ganze Seite: Ampel, Bausteine, Verlauf, Methode. */
@Composable
fun RecoveryContent(r: Readiness, onBack: () -> Unit = {}, illness: de.healthbuddy.app.analysis.IllnessWarning? = null, onSleep: () -> Unit = {}, onSport: () -> Unit = {}) {
    val c = RecoveryColors.of(r.light)
    Column(Modifier.fillMaxWidth().background(RecoveryColors.Page)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(Brush.verticalGradient(listOf(c, c.copy(alpha = 0.75f))))
                .statusBarsPadding().padding(bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = Color.White) }
                Text("Erholung", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Text(r.date.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(160.dp)) {
                    val w = 14.dp.toPx(); val inset = w / 2
                    val sz = Size(size.width - w, size.height - w)
                    drawArc(Color.White.copy(alpha = 0.25f), 135f, 270f, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                    drawArc(Color.White, 135f, 270f * r.score / 100f, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${r.score}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 50.sp)
                    Text("${r.light.emoji} ${r.light.word}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(r.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
            Text(
                r.advice, color = Color.White, fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            illness?.let { IllnessCard(it) }
            Text("Woraus sich das ergibt", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = RecoveryColors.Ink)
            r.factors.forEach { f -> FactorCard(f, if (f.label.startsWith("Training")) onSport else onSleep) }
            if (r.history.size >= 3) HistoryCard(r)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp)) {
                Text("So rechne ich", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = RecoveryColors.Ink)
                Text(
                    "Ich vergleiche deine Werte von heute Nacht mit deinem eigenen Normalbereich der letzten 30 Tage, nicht mit fremden Durchschnittswerten. " +
                        "HRV zählt 40 %, Ruhepuls 25 %, Schlaf 25 %, Training von gestern 10 %. Grundlage: HRV-gesteuertes Training (Plews 2012, Kiviniemi 2007), " +
                        "Ruhepuls als Belastungszeichen, Belastungsverhältnis nach Gabbett 2016. Keine medizinische Diagnose.",
                    fontSize = 12.5.sp, lineHeight = 17.sp, color = RecoveryColors.Soft, modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FactorCard(f: ReadinessFactor, onClick: () -> Unit) {
    val col = f.score?.let { RecoveryColors.ofScore(it) } ?: Color(0xFFB0BAC1)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)
            .clickable(onClickLabel = "${f.label} im Detail", onClick = onClick).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(col.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { Text(f.emoji, fontSize = 19.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(f.label, fontSize = 13.sp, color = RecoveryColors.Soft, fontWeight = FontWeight.SemiBold)
                androidx.compose.foundation.layout.FlowRow {
                    Text(f.value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RecoveryColors.Ink, modifier = Modifier.padding(end = 8.dp))
                    f.normal?.let { Text("normal: $it", fontSize = 12.sp, color = RecoveryColors.Soft, modifier = Modifier.align(Alignment.Bottom).padding(bottom = 3.dp)) }
                }
            }
            f.score?.let { Text("$it", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = col) }
            Text("  ›", fontSize = 20.sp, color = RecoveryColors.Soft)
        }
        f.score?.let { s ->
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFEDF1F3))) {
                Box(Modifier.fillMaxWidth(s / 100f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(col))
            }
        }
        Text(f.note, fontSize = 12.5.sp, lineHeight = 16.sp, color = RecoveryColors.Ink.copy(alpha = 0.8f), modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun HistoryCard(r: Readiness) {
    val all = r.history + (r.date to r.score)
    val openWindow = LocalOpenWindow.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(14.dp)) {
        Text("Die letzten ${all.size} Tage", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = RecoveryColors.Ink)
        Row(Modifier.fillMaxWidth().height(110.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            all.forEach { (d, s) ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(5.dp)).clickable(onClickLabel = "Tag ansehen") {
                        openWindow(
                            InfoWindow.Explain(
                                "🚦", d.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)),
                                "Erholung von 0 bis 100. Ab 70 bist du gut erholt, unter 45 tut ein ruhiger Tag gut.", value = "$s",
                            ),
                        )
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height((s * 0.65f).coerceAtLeast(4f).dp).clip(RoundedCornerShape(5.dp)).background(RecoveryColors.ofScore(s)))
                    Text(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.GERMAN), fontSize = 10.sp, color = RecoveryColors.Soft)
                }
            }
        }
    }
}

/** Detailseite mit Scrollen; ohne Daten ein freundlicher Hinweis. */
@Composable
internal fun RecoveryPage(
    r: Readiness?, onBack: () -> Unit, illness: de.healthbuddy.app.analysis.IllnessWarning? = null, onSleep: () -> Unit = {}, onSport: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize().background(RecoveryColors.Page)) {
        if (r != null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { RecoveryContent(r, onBack, illness, onSleep, onSport) }
        } else {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🚦", fontSize = 56.sp)
                Text("Noch keine Werte für heute", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    "Trag deine Uhr nachts. Sobald Schlaf, Ruhepuls oder HRV in Health Connect ankommen, zeigt die Ampel, wie erholt du bist.",
                    textAlign = TextAlign.Center, color = RecoveryColors.Soft, modifier = Modifier.padding(top = 6.dp),
                )
                androidx.compose.material3.TextButton(onClick = onBack) { Text("Zurück") }
            }
        }
    }
}

/** Krank-Frühwarnung auf dem Startbildschirm: mehrere Körperwerte weichen gleichzeitig ab. */
@Composable
internal fun IllnessCard(w: de.healthbuddy.app.analysis.IllnessWarning, onOpen: (() -> Unit)? = null) {
    if (onOpen != null) return IllnessHomeCard(w, onOpen)
    val strong = w.level >= 2
    val top = if (strong) Color(0xFFFFD9D2) else Color(0xFFFFEBCF)
    val accent = if (strong) Color(0xFFC0392B) else Color(0xFFC26A00)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(top, Color(0xFFFFF8F3))))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Text("🤒", fontSize = 24.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Krank-Frühwarnung", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                Text(w.title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E2850), lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.75f)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            w.signals.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.emoji, fontSize = 17.sp, modifier = Modifier.width(28.dp))
                    Text(s.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF2E2850), modifier = Modifier.width(96.dp))
                    Text(s.text, fontSize = 12.5.sp, color = accent, modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(w.advice, fontSize = 12.5.sp, lineHeight = 17.sp, color = Color(0xFF4A4468))
    }
}

/** Kurzfassung für den Startbildschirm; Details auf der Erholungsseite. */
@Composable
private fun IllnessHomeCard(w: de.healthbuddy.app.analysis.IllnessWarning, onOpen: () -> Unit) {
    val strong = w.level >= 2
    val bg = if (strong) Color(0xFFFFE3DD) else Color(0xFFFFEFD9)
    val accent = if (strong) Color(0xFFC0392B) else Color(0xFFC26A00)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(bg)
            .clickable(onClickLabel = "Details", onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🤒", fontSize = 26.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(w.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF2E2850), lineHeight = 18.sp)
            FitText("${w.signals.size} Werte auffällig: " + w.signals.joinToString(" ") { it.emoji }, fontSize = 12.sp, color = accent, maxLines = 1)
            Text("Heute schonen, viel trinken, früh schlafen.", fontSize = 12.sp, color = Color(0xFF4A4468))
        }
        Text("›", fontSize = 26.sp, color = accent, modifier = Modifier.padding(start = 6.dp))
    }
}
