package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.motivation.DayMark
import de.healthbuddy.app.motivation.Milestone
import de.healthbuddy.app.motivation.Streak
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Alles, was der Startbildschirm für die Motivation braucht. */
data class HomeData(
    val name: String,
    val greeting: String,
    val streak: Streak,
    val milestone: Milestone?,
    /** Neueste Körpermessung (null = noch nie gemessen). */
    val girths: Girths?,
    /** Erste Körpermessung, für "seit Start". */
    val firstGirths: Girths?,
    /** Geschätzte Figur beim Zielgewicht. */
    val goalGirths: Girths?,
    val step: String,
    val stepDone: Boolean,
)

private val Ink = Color(0xFF2E2850)
private val Muted = Color(0xFF7A7399)
private val Good = Color(0xFF2E8A5E)
private val Mint = Color(0xFF4FC6B3)
private val Sky = Color(0xFF86A8F0)
private val Lilac = Color(0xFFB48CF0)
private val Coral = Color(0xFFFF9A7A)
private val Amber = Color(0xFFF2A93B)

@Composable
private fun isDark() = MaterialTheme.colorScheme.surface.luminance() < 0.4f

private fun de(fmt: String, v: Double) = String.format(Locale.GERMANY, fmt, v)

/** Summe der Umfangs-Änderungen (ohne Oberarm, der darf ruhig wachsen). */
internal fun girthChange(first: Girths?, now: Girths?): Double? {
    if (first == null || now == null) return null
    val parts = BodyPart.entries.filter { it != BodyPart.UPPER_ARM && first[it] != null && now[it] != null }
    if (parts.isEmpty()) return null
    return parts.sumOf { now.getValue(it) - first.getValue(it) }
}

@Composable
internal fun HomeHeader(home: HomeData) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                java.time.LocalDate.now().let {
                    it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.GERMAN) + ", " +
                        it.dayOfMonth + ". " + it.month.getDisplayName(TextStyle.FULL, Locale.GERMAN)
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                home.greeting + (if (home.name.isNotBlank()) " ${home.name}" else "") + " 👋",
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
            )
        }
        val s = home.streak
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isDark()) Color(0xFF4A3426) else Color(0xFFFFF1E6))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (s.days > 0) "🔥 ${s.days} ${if (s.days == 1) "Tag" else "Tage"} dabei" else "🌱 Neu starten",
                color = Color(0xFFD0611A), fontWeight = FontWeight.Bold, fontSize = 13.sp,
            )
            Text(
                if (s.jokersLeft > 0) "1 Joker übrig" else "Joker eingesetzt",
                color = Color(0xFFB5794D), fontSize = 10.5.sp,
            )
        }
    }
}

@Composable
internal fun HeroCard(home: HomeData) {
    val dark = isDark()
    val bg = if (dark) {
        Brush.radialGradient(listOf(Color(0xFF2F4A46), Color(0xFF29323F), Color(0xFF2B2640)), center = Offset(500f, 380f), radius = 900f)
    } else {
        Brush.radialGradient(listOf(Color.White, Color(0xFFE7F8F3), Color(0xFFECE6FB)), center = Offset(500f, 380f), radius = 900f)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(430.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(bg),
    ) {
        // Du heute, in der Mitte
        AvatarFigure(
            home.girths ?: emptyMap(), null,
            Modifier.align(Alignment.TopCenter).offset(x = (-14).dp).padding(top = 16.dp).height(320.dp).aspectRatio(0.86f),
        )
        // Ziel-Ich, blass rechts daneben
        home.goalGirths?.let { goal ->
            Column(
                Modifier.align(Alignment.TopEnd).padding(top = 112.dp, end = 4.dp).width(92.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AvatarFigure(goal, null, Modifier.height(130.dp).aspectRatio(0.86f).graphicsLayer(alpha = 0.42f), shadow = false)
                Text(
                    "Dein Ziel-Ich" + (goal[BodyPart.WAIST]?.let { "\n" + de("%.0f cm Bauch", it) } ?: ""),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (dark) Color(0xFFCBC3EC) else Color(0xFF6B6390),
                    textAlign = TextAlign.Center, lineHeight = 13.sp,
                )
            }
        }
        // Erfolge links
        Column(Modifier.align(Alignment.TopStart).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val m = home.milestone
            if (m != null && m.lostKg >= 0.1) Chip("Seit Start", de("−%.1f kg", m.lostKg), good = true)
            girthChange(home.firstGirths, home.girths)?.takeIf { it <= -0.5 }?.let { Chip("Umfang", de("−%.0f cm", -it), good = true) }
            home.girths?.get(BodyPart.WAIST)?.let { Chip("Bauch", de("%.0f cm", it), good = false) }
            if (home.girths == null) Chip("Tipp", "Miss dich im\nKörper-Tab", good = false)
        }
        // Nächster Meilenstein unten
        Surface(
            Modifier.align(Alignment.BottomCenter).padding(14.dp).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = (if (dark) Color(0xFF221E33) else Color.White).copy(alpha = 0.9f),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                val m = home.milestone
                if (m == null) {
                    Text("Trag dein Gewicht ein, dann zeige ich dir hier deinen nächsten Meilenstein. 🏅", fontSize = 13.sp)
                } else {
                    Row {
                        Text("Nächster Meilenstein: −${m.nextKg} kg 🏅", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${(m.progress * 100).roundToInt()} %", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    GradientBar(m.progress)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        de("Nur noch %.1f kg.", m.remainingKg) +
                            (m.etaDays?.let { d -> if (d <= 60) " Bei deinem Tempo etwa in $d ${if (d == 1) "Tag" else "Tagen"}." else "" } ?: " Jeder Tag bringt dich näher."),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Chip(label: String, value: String, good: Boolean) {
    val dark = isDark()
    Column(
        Modifier
            .shadow(6.dp, RoundedCornerShape(16.dp), clip = false, ambientColor = Color(0x22463282), spotColor = Color(0x22463282))
            .clip(RoundedCornerShape(16.dp))
            .background(if (dark) Color(0xFF2A2540) else Color.White)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        Text(label, fontSize = 11.sp, color = if (dark) Color(0xFFB9B2D6) else Muted)
        Text(
            value, fontSize = if (value.contains('\n')) 13.sp else 17.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp,
            color = if (good) (if (dark) Color(0xFF7FD8A8) else Good) else (if (dark) Color.White else Ink),
        )
    }
}

@Composable
private fun GradientBar(progress: Float) {
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
        drawRoundRect(Color(0xFFE6E1F4).copy(alpha = 0.8f), cornerRadius = r)
        if (progress > 0f) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(Mint, Sky, Lilac), endX = size.width),
                size = Size(maxOf(size.height, size.width * progress), size.height), cornerRadius = r,
            )
        }
    }
}

/** Kalorien des Tages, freundlich formuliert. */
@Composable
internal fun TodayKcalCard(eaten: Double, burned: Double, budget: Double, hour: Int) {
    val remaining = budget - eaten
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                val share = if (budget > 0) (eaten / budget).toFloat() else 0f
                val track = MaterialTheme.colorScheme.surfaceVariant
                Canvas(Modifier.size(86.dp)) {
                    val sw = 9.dp.toPx()
                    val inset = sw / 2
                    val arcSize = Size(size.width - sw, size.height - sw)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw))
                    drawArc(
                        if (remaining >= 0) Coral else Amber, -90f, 360f * share.coerceIn(0f, 1f), false,
                        Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(de("%,.0f", abs(remaining)), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text(if (remaining >= 0) "kcal frei" else "kcal drüber", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    when {
                        eaten <= 0 -> "Neuer Tag, neue Chance"
                        remaining >= 0 -> "Heute läuft gut"
                        else -> "Heute etwas mehr"
                    },
                    fontWeight = FontWeight.Bold, fontSize = 16.sp,
                )
                Text(
                    de("%,.0f gegessen", eaten) + " · " + de("%,.0f durch Bewegung", burned) + "\n" + when {
                        eaten <= 0 -> "Sag mir einfach, was du isst."
                        remaining < 0 -> "Kein Drama, ein Tag entscheidet nichts."
                        hour >= 16 && remaining >= 450 -> "Abendessen ist noch locker drin."
                        else -> "Du hast noch Luft für den Tag."
                    },
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
internal fun SmallStepCard(step: String, done: Boolean, onDone: () -> Unit, onOther: () -> Unit) {
    val dark = isDark()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (dark) Brush.linearGradient(listOf(Color(0xFF3D2C2A), Color(0xFF3A2834)))
                else Brush.linearGradient(listOf(Color(0xFFFFF4EC), Color(0xFFFFE9F0))),
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("DEIN KLEINER SCHRITT HEUTE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD0611A), letterSpacing = 0.4.sp)
        Text(step, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        if (done) {
            Text("Geschafft! Genau solche Schritte machen den Unterschied. 🎉", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color(0xFF7FD8A8) else Good)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onDone, colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White)) { Text("Erledigt ✓") }
                Spacer(Modifier.width(6.dp))
                TextButton(onClick = onOther) { Text("Anderer Vorschlag") }
            }
        }
    }
}

@Composable
internal fun WeekCard(streak: Streak) {
    SoftCard {
        Text("Diese Woche", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            streak.week.forEach { (day, mark) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val (bg, fg, label) = when (mark) {
                        DayMark.DONE -> Triple(Mint, Color.White, "✓")
                        DayMark.JOKER -> Triple(Color(0xFFFFE7C2), Color(0xFFB5794D), "🃏")
                        DayMark.PAUSE -> Triple(MaterialTheme.colorScheme.surfaceVariant, Muted, "·")
                        DayMark.TODAY_OPEN -> Triple(Color.Transparent, Mint, "?")
                        DayMark.FUTURE -> Triple(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), Muted, "")
                    }
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .then(if (mark == DayMark.TODAY_OPEN) Modifier.border(2.dp, Mint, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN).take(2),
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        val joker = streak.jokerUsedThisWeek
        Text(
            when {
                joker != null -> joker.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.GERMAN) +
                    " war Pause, der Joker hat deine Serie gehalten. Pausen gehören dazu."
                streak.days >= 3 -> "${streak.days} Tage am Stück dabei. Dranbleiben ist wichtiger als perfekt sein."
                else -> "Jeder Eintrag zählt. Ein Tag Pause pro Woche ist mit dem Joker okay."
            },
            fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
internal fun QuickActions(onPhoto: () -> Unit, onSpeak: () -> Unit, onSport: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
        ActionBubble("📷", "Foto", Color(0xFFFFF1E6), 56, onPhoto)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .shadow(10.dp, CircleShape, ambientColor = Sky, spotColor = Sky)
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Mint, Sky)))
                    .clickable(onClick = onSpeak),
                contentAlignment = Alignment.Center,
            ) { Text("🎙️", fontSize = 32.sp) }
            Text("Sagen", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
        }
        ActionBubble("🏃", "Sport", Color(0xFFE8F1FF), 56, onSport)
    }
}

@Composable
private fun ActionBubble(emoji: String, label: String, bg: Color, sizeDp: Int, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(sizeDp.dp).clip(RoundedCornerShape(20.dp)).background(bg).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Text(emoji, fontSize = 24.sp) }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
internal fun SoftCard(content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 1.dp,
    ) { Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) { content() } }
}

/** Feier-Dialog bei einem neuen Meilenstein. */
@Composable
fun MilestoneDialog(home: HomeData, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) { MilestoneCard(home, onDismiss) }
}

@Composable
internal fun MilestoneCard(home: HomeData, onDismiss: () -> Unit) {
    val m = home.milestone ?: return
    Surface(shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🏅", fontSize = 44.sp)
            Text("Meilenstein geschafft!", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(
                "Minus ${m.reachedKg} kg seit dem Start. Das hast du mit vielen kleinen Schritten geschafft, nicht mit einem großen.",
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
            )
            if (home.firstGirths != null && home.girths != null && home.firstGirths != home.girths) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                    AvatarFigure(home.firstGirths, null, Modifier.height(190.dp).aspectRatio(0.86f).graphicsLayer(alpha = 0.4f), shadow = false)
                    Text("→", fontSize = 26.sp, color = Muted, modifier = Modifier.padding(bottom = 80.dp))
                    AvatarFigure(home.girths, null, Modifier.height(190.dp).aspectRatio(0.86f), shadow = false)
                }
                Text("Start · heute", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val badges = BodyPart.entries.mapNotNull { p ->
                    val a = home.firstGirths[p]; val b = home.girths[p]
                    if (a != null && b != null && b - a <= -0.5 && p != BodyPart.UPPER_ARM) p to (b - a) else null
                }.sortedBy { it.second }.take(3)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    badges.forEach { (p, d) ->
                        Text(
                            "${p.label} " + de("%.0f cm", d).replace("-", "−"),
                            Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFEEF9F5)).padding(horizontal = 10.dp, vertical = 6.dp),
                            color = Good, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                        )
                    }
                }
            }
            Text(
                "Nächstes Ziel: −${m.nextKg} kg. Gönn dir heute etwas, das nicht ums Essen geht. ✨",
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
            )
            Button(
                onClick = onDismiss, modifier = Modifier.padding(top = 14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White),
            ) { Text("Weiter so", fontSize = 15.sp) }
        }
    }
}
