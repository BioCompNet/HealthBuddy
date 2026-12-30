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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.goal.GoalDirection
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
    /** Krafttrainings diese Woche und Wochenziel. */
    val strengthDone: Int = 0,
    val strengthGoal: Int = 3,
    /** Ausdauer-Minuten diese Woche und Ziel. */
    val enduranceMin: Int = 0,
    val enduranceGoal: Int = 150,
    val direction: GoalDirection = GoalDirection.LOSE,
    /** Nach einer Pause wieder da. */
    val welcomeBack: Boolean = false,
    /** Einfach-Modus: weniger auf dem Bildschirm. */
    val simple: Boolean = false,
    /** Gestrichelten Vorher-Umriss zeigen. */
    val showPrevious: Boolean = true,
    /** Hinweis bei mehreren kurzen Nächten. */
    val sleepHint: String? = null,
    /** Kurze Nacht: Titel und Text (Schlaf & Hunger). */
    val hungerHint: Pair<String, String>? = null,
    /** Gewicht über Nacht hoch: Wasser-Erklärung. */
    val weightHint: Pair<String, String>? = null,
    /** Hinweis nach dem automatischen Nachjustieren. */
    val adjustNote: String? = null,
    /** Vorgeschlagenes neues Tagesziel (0 = keins) und das bisherige. */
    val adjustOfferKcal: Int = 0,
    val adjustOldKcal: Int = 0,
)

private val Ink: Color get() = AppTheme.colors.ink
private val Muted: Color get() = AppTheme.colors.muted
private val Good: Color get() = AppTheme.colors.good
private val Mint: Color get() = AppTheme.colors.mint
private val Sky: Color get() = AppTheme.colors.sky
private val Lilac: Color get() = AppTheme.colors.lilac
private val Coral: Color get() = AppTheme.colors.coral
private val Amber: Color get() = AppTheme.colors.amber
/** Dunkle Fläche für Leiste und Knöpfe (bei „Mitternacht“ etwas heller als der Hintergrund). */
private val Dock: Color get() = if (AppTheme.choice == ThemeChoice.NIGHT) Color(0xFF2E3160) else Ink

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
internal fun HomeHeader(home: HomeData, onResync: (() -> Unit)? = null, syncing: Boolean = false, onStreak: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    java.time.LocalDate.now().let {
                        it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.GERMAN) + ", " +
                            it.dayOfMonth + ". " + it.month.getDisplayName(TextStyle.FULL, Locale.GERMAN)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onResync != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(17.dp))
                            .background(if (isDark()) Color(0xFF26334A) else Color(0xFFE8F0FE))
                            .clickable(enabled = !syncing, onClickLabel = "Daten aus Health Connect neu laden", onClick = onResync),
                        contentAlignment = Alignment.Center,
                    ) {
                        FitText(if (syncing) "⏳" else "🔄", fontSize = 15.sp, maxLines = 1)
                    }
                }
            }
            Text(
                home.greeting + (if (home.name.isNotBlank()) " ${home.name}" else "") + " 👋",
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
            )
        }
        val s = home.streak
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isDark()) Color(0xFF4A3426) else AppTheme.colors.warmBg)
                .clickable(onClickLabel = "Deine Woche ansehen", onClick = onStreak)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (s.days > 0) "🔥 ${s.days} ${if (s.days == 1) "Tag" else "Tage"} dabei" else "🌱 Neu starten",
                color = AppTheme.colors.warmText, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            )
            Text(
                if (s.jokersLeft > 0) "1 Joker übrig" else "Joker eingesetzt",
                color = Color(0xFFB5794D), fontSize = 10.5.sp,
            )
        }
    }
}

@Composable
private fun Chip(label: String, value: String, good: Boolean, sub: String? = null, onClickLabel: String, onClick: () -> Unit) {
    val dark = isDark()
    Column(
        Modifier
            .shadow(6.dp, RoundedCornerShape(16.dp), clip = false, ambientColor = Color(0x22463282), spotColor = Color(0x22463282))
            .clip(RoundedCornerShape(16.dp))
            .background(if (dark) Color(0xFF2A2540) else Color.White)
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        Text(label, fontSize = 11.sp, color = if (dark) Color(0xFFB9B2D6) else Muted)
        Text(
            value, fontSize = if (value.contains('\n')) 13.sp else 17.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp,
            color = if (good) (if (dark) Color(0xFF7FD8A8) else Good) else (if (dark) Color.White else Ink),
        )
        sub?.let { Text(it, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (dark) Color(0xFF7FD8A8) else Good) }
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
                else Brush.linearGradient(listOf(AppTheme.colors.warmBg, AppTheme.colors.warmBg2)),
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("DEIN KLEINER SCHRITT HEUTE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AppTheme.colors.warmText, letterSpacing = 0.4.sp)
        Text(step, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        if (done) {
            Text("Geschafft! Genau solche Schritte machen den Unterschied. 🎉", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color(0xFF7FD8A8) else Good)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onDone, colors = ButtonDefaults.buttonColors(containerColor = Dock, contentColor = Color.White)) { Text("Erledigt ✓") }
                Spacer(Modifier.width(6.dp))
                TextButton(onClick = onOther) { Text("Anderer Vorschlag") }
            }
        }
    }
}

@Composable
internal fun WeekCard(streak: Streak, onDay: (java.time.LocalDate) -> Unit = {}) {
    SoftCard {
        Text("Diese Woche", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            streak.week.forEach { (day, mark) ->
                Column(
                    Modifier.clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = mark != DayMark.FUTURE, onClickLabel = "Tag ansehen") { onDay(day) }.padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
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
internal fun SoftCard(accent: Color? = null, content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        // mit Akzent: farbiger Rand und mehr Schatten, damit sich die Karte klar vom Rest abhebt
        shadowElevation = if (accent != null) 6.dp else 1.dp,
        border = accent?.let { androidx.compose.foundation.BorderStroke(2.dp, it.copy(alpha = 0.55f)) },
    ) { Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) { content() } }
}

/** Ein Tagesring: Anteil 0..1 (darf über 1 gehen), Farbe, Symbol am Ende, Wert und Name. */
data class DayRing(val share: Float, val color: Color, val icon: String, val value: String, val label: String, val onClick: (() -> Unit)? = null)

/**
 * Alle Tageswerte. Die ersten drei (Kalorien, Eiweiß, Schritte) sind die Ringe um die
 * Figur, die übrigen stehen nur in der Übersicht darunter.
 */
internal fun dayRings(
    eaten: Double, budget: Double, active: Double, activeGoal: Int, steps: Long, stepGoal: Int,
    sleepMinutes: Long?, sleepGoalH: Float, onAllowSleep: () -> Unit,
    proteinG: Double = 0.0, proteinGoal: Int = 130,
    direction: GoalDirection = GoalDirection.LOSE,
): List<DayRing> {
    val free = budget - eaten
    val kcalText = when {
        direction == GoalDirection.GAIN && free > 0 -> de("noch %,.0f", free)
        direction == GoalDirection.GAIN -> "Ziel erreicht ✓"
        free >= 0 -> de("%,.0f frei", free)
        else -> de("%,.0f über Plan", -free)
    }
    return listOf(
        DayRing(if (budget > 0) (eaten / budget).toFloat() else 0f, AppTheme.colors.kcal, "🍽️", kcalText, "Kalorien"),
        DayRing((proteinG / proteinGoal).toFloat(), AppTheme.colors.protein, "🥚",
            de("%.0f", proteinG) + " / $proteinGoal g", "Eiweiß"),
        DayRing(steps.toFloat() / stepGoal, AppTheme.colors.steps, "👟", String.format(Locale.GERMANY, "%,d / %,d", steps, stepGoal), "Schritte"),
        DayRing((active / activeGoal).toFloat(), AppTheme.colors.active, "🔥", de("%,.0f", active) + " / " + String.format(Locale.GERMANY, "%,d kcal", activeGoal), "Aktivität"),
        if (sleepMinutes == null) DayRing(0f, AppTheme.colors.sleep, "🌙", "Erlauben", "Schlaf", onAllowSleep)
        else DayRing(sleepMinutes / (sleepGoalH * 60f), AppTheme.colors.sleep, "🌙",
            "${sleepMinutes / 60}:" + "%02d".format(sleepMinutes % 60) + " / " + de("%.0f h", sleepGoalH.toDouble()), "Schlaf"),
    )
}

/** Avatar in der Mitte, die Tagesringe als Bögen drumherum, Abnahme direkt am Körper. */
@Composable
internal fun HeroRings(
    home: HomeData, allRings: List<DayRing>, centerValue: String, centerLabel: String,
    onDay: () -> Unit = {}, onBody: () -> Unit = {}, onSport: () -> Unit = {}, onWeight: () -> Unit = {}, onMedal: () -> Unit = {},
) {
    val rings = if (home.simple) allRings.take(1) else allRings.take(3)
    val dark = isDark()
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val iconBg = if (dark) Color(0xFF2A2540) else Color.White
    // Ringe und „kcal frei“ öffnen die Tagesrechnung; Figur, Schilder und Pille liegen als eigene Tippflächen darüber
    Box(
        Modifier.fillMaxWidth().height(366.dp).clickable(
            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null, onClickLabel = "Tagesrechnung ansehen", onClick = onDay,
        ),
    ) {
        Canvas(Modifier.fillMaxWidth().height(352.dp)) {
            val c = Offset(size.width / 2, 172.dp.toPx())
            // ruhiger Hintergrund hinter der Figur
            drawCircle(
                Brush.radialGradient(
                    if (dark) listOf(Color(0xFF34494A), Color(0xFF2B2F40), Color(0xFF2A2640)) else listOf(Color.White, Color(0xFFE9F8F4), Color(0xFFEFE9FB)),
                    center = Offset(c.x, c.y - 20.dp.toPx()), radius = 120.dp.toPx(),
                ),
                radius = 114.dp.toPx(), center = c,
            )
            val sw = 7.dp.toPx()
            rings.forEachIndexed { i, r ->
                val rad = 160.dp.toPx() - i * 13.dp.toPx()
                val tl = Offset(c.x - rad, c.y - rad)
                val sz = Size(rad * 2, rad * 2)
                drawArc(r.color.copy(alpha = 0.16f), 135f, 270f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                val sweep = 270f * r.share.coerceIn(0f, 1f)
                if (sweep > 0.5f) drawArc(r.color, 135f, sweep, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
            // Symbole am Ende der Bögen, innen zuerst, damit die äußeren oben liegen
            rings.indices.reversed().forEach { i ->
                val r = rings[i]
                val rad = 160.dp.toPx() - i * 13.dp.toPx()
                val a = Math.toRadians((135f + 270f * r.share.coerceIn(0f, 1f)).toDouble())
                val p = Offset(c.x + rad * kotlin.math.cos(a).toFloat(), c.y + rad * kotlin.math.sin(a).toFloat())
                drawCircle(iconBg, 11.dp.toPx(), p)
                drawCircle(r.color, 11.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                val t = measurer.measure(r.icon, androidx.compose.ui.text.TextStyle(fontSize = 10.sp))
                drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
            }
        }
        val first = home.firstGirths
        val now = home.girths
        val tags = if (first != null && now != null) {
            // Fortschritt am Körper: beim Abnehmen weniger Umfang, beim Zunehmen mehr Muskeln
            val gain = home.direction == GoalDirection.GAIN
            val parts = if (gain) listOf(BodyPart.CHEST, BodyPart.UPPER_ARM, BodyPart.THIGH) else listOf(BodyPart.CHEST, BodyPart.WAIST, BodyPart.HIPS)
            parts.mapNotNull { p ->
                val a = first[p]; val b = now[p]
                val d = if (a != null && b != null) b - a else null
                if (d != null && (if (gain) d >= 0.5 else d <= -0.5)) p to (p.label + " " + de("%+.1f", d).removeSuffix(",0").replace("-", "−")) else null
            }
        } else emptyList()
        AvatarFigure(
            now ?: emptyMap(), first?.takeIf { it != now && home.showPrevious },
            Modifier.align(Alignment.TopCenter).padding(top = 52.dp).height(254.dp).aspectRatio(0.86f),
            shadow = false, tags = tags,
        )
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 54.dp).size(236.dp).clip(CircleShape)
                .clickable(onClickLabel = "Körper öffnen", onClick = onBody),
        )
        Row(Modifier.align(Alignment.TopCenter).padding(top = 304.dp), verticalAlignment = Alignment.Bottom) {
            Text(centerValue, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(" $centerLabel", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
        }
        if (!home.simple && (home.strengthGoal > 0 || home.enduranceGoal > 0)) {
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 336.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF33294A) else Color(0xFFF1EEFF))
                    .clickable(onClickLabel = "Sport öffnen", onClick = onSport)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (home.strengthGoal > 0) {
                    val done = home.strengthDone.coerceAtMost(home.strengthGoal)
                    Text("🏋️".repeat(done) + "◻️".repeat(home.strengthGoal - done), fontSize = 11.sp)
                    Text(
                        "  Kraft ${home.strengthDone}/${home.strengthGoal}" + if (home.strengthDone >= home.strengthGoal) " ✓" else "",
                        fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (dark) Color(0xFFC9B8FF) else Color(0xFF5B3FC4),
                    )
                }
                if (home.enduranceGoal > 0) {
                    Text(
                        (if (home.strengthGoal > 0) "  ·  " else "") + "🏃 ${home.enduranceMin}/${home.enduranceGoal} min" +
                            if (home.enduranceMin >= home.enduranceGoal) " ✓" else "",
                        fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E7FC2),
                    )
                }
            }
        }
        val m = home.milestone
        Box(Modifier.align(Alignment.TopStart)) {
            // aktuelles Gewicht, darunter der Erfolg seit Start
            if (m != null) Chip(
                "⚖️ Gewicht", de("%.1f kg", m.currentKg), good = false,
                sub = if (m.doneKg >= 0.1) m.sign + de("%.1f", m.doneKg) + " seit Start" else null,
                onClickLabel = "Gewicht eintragen", onClick = onWeight,
            )
            else if (now == null) Chip("Tipp", "Miss dich im\nKörper-Tab", good = false, onClickLabel = "Körper öffnen", onClick = onBody)
        }
        if (m != null && m.goalReached) {
            Box(Modifier.align(Alignment.TopEnd)) { Chip("🎯 Ziel", "erreicht ✓", good = true, onClickLabel = "Ziel ansehen", onClick = onMedal) }
        } else if (m != null) {
            Box(Modifier.align(Alignment.TopEnd)) { Chip("🏅 ${m.sign}${m.nextText} kg", "${(m.progress * 100).roundToInt()} %", good = false, onClickLabel = "Nächste Medaille ansehen", onClick = onMedal) }
        }
    }
}

@Composable
internal fun RingLegend(rings: List<DayRing>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rings.drop(1).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { r ->
                    Row(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .then(if (r.onClick != null) Modifier.clickable(onClick = r.onClick) else Modifier)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(r.color), contentAlignment = Alignment.Center) {
                            Text(r.icon, fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            FitText(r.value, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            Text(r.label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** Schwebende Leiste für die drei häufigsten Aktionen. */
@Composable
internal fun ActionPill(onPhoto: () -> Unit, onScan: () -> Unit, onSpeak: () -> Unit, onSport: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow(12.dp, RoundedCornerShape(30.dp))
            .clip(RoundedCornerShape(30.dp))
            .background(Dock)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PillButton("📷 Foto", null, onPhoto)
        PillButton("🏷️ Scan", Brush.linearGradient(listOf(Color(0xFF3FA6A0), Color(0xFF6CC48A))), onScan)
        PillButton("🎙️ Sagen", Brush.linearGradient(listOf(Mint, Sky)), onSpeak)
        PillButton("🏃 Sport", null, onSport)
    }
}

@Composable
private fun PillButton(text: String, bg: Brush?, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(22.dp))
            .then(if (bg != null) Modifier.background(bg) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
    ) { Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, softWrap = false) }
}

/** Feier-Dialog bei einem neuen Meilenstein. */
@Composable
fun MilestoneDialog(home: HomeData, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) { MilestoneCard(home, onDismiss) }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun MilestoneCard(home: HomeData, onDismiss: () -> Unit) {
    val m = home.milestone ?: return
    Surface(shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🏅", fontSize = 44.sp)
            Text(if (m.goalReached) "Ziel erreicht!" else "Meilenstein geschafft!", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(
                (if (m.direction == GoalDirection.GAIN) "Plus" else "Minus") +
                    " ${if (m.goalReached) de("%.1f", m.doneKg) else m.reachedKg.toString()} kg seit dem Start. Das hast du mit vielen kleinen Schritten geschafft, nicht mit einem großen.",
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
            )
            if (home.firstGirths != null && home.girths != null && home.firstGirths != home.girths) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                    AvatarFigure(home.firstGirths, null, Modifier.height(190.dp).aspectRatio(0.86f).graphicsLayer(alpha = 0.4f), shadow = false)
                    Text("→", fontSize = 26.sp, color = Muted, modifier = Modifier.padding(bottom = 80.dp))
                    AvatarFigure(home.girths, null, Modifier.height(190.dp).aspectRatio(0.86f), shadow = false)
                }
                Text("Start · heute", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val gain = m.direction == GoalDirection.GAIN
                val badges = BodyPart.entries.mapNotNull { p ->
                    val a = home.firstGirths[p]; val b = home.girths[p]
                    if (a == null || b == null) return@mapNotNull null
                    val d = b - a
                    if (gain && d >= 0.5 && p != BodyPart.WAIST) p to d
                    else if (!gain && d <= -0.5 && p != BodyPart.UPPER_ARM) p to d else null
                }.sortedByDescending { kotlin.math.abs(it.second) }.take(3)
                androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    badges.forEach { (p, d) ->
                        Text(
                            "${p.label} " + de("%+.0f cm", d).replace("-", "−"),
                            Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFEEF9F5)).padding(horizontal = 10.dp, vertical = 6.dp),
                            color = Good, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                        )
                    }
                }
            }
            Text(
                when {
                    m.goalReached -> "Zielgewicht erreicht! Ab jetzt geht es ums Halten, stell im Fragebogen auf „Halten“ um. ✨"
                    m.direction == GoalDirection.GAIN -> "Nächstes Ziel: ${m.sign}${m.nextText} kg. Feier das mit deinem Lieblingsessen oder einem neuen Trainingsrekord. ✨"
                    else -> "Nächstes Ziel: ${m.sign}${m.nextText} kg. Gönn dir heute etwas, das nicht ums Essen geht. ✨"
                },
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
            )
            Button(
                onClick = onDismiss, modifier = Modifier.padding(top = 14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Dock, contentColor = Color.White),
            ) { Text("Weiter so", fontSize = 15.sp) }
        }
    }
}
