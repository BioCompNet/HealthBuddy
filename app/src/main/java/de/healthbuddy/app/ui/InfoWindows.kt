package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.DaySummary
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.WeightPoint
import de.healthbuddy.app.WorkoutEntry
import de.healthbuddy.app.analysis.Hydration
import de.healthbuddy.app.analysis.SportAnalysis
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.analysis.Zone
import de.healthbuddy.app.body.BodyMeasurement
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.motivation.Milestone
import de.healthbuddy.app.motivation.milestoneStep
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Kleine Fenster, die sich beim Antippen eines Wertes öffnen. */
sealed interface InfoWindow {
    /** Gewicht eintragen, Mini-Kurve, Weg zur Prognose. */
    data object Weight : InfoWindow
    /** Nächster Meilenstein. */
    data object Medal : InfoWindow
    /** Woher „kcal frei“ kommt. */
    data object Today : InfoWindow
    data object Water : InfoWindow
    data object Steps : InfoWindow
    /** Was an einem Tag gegessen und gemacht wurde. */
    data class Day(val date: LocalDate) : InfoWindow
    /** Eine Trainingseinheit. */
    data class Session(val workout: Workout, val zones: List<Zone>) : InfoWindow
    /** Neue App-Version ansehen und installieren. */
    data object Update : InfoWindow
    /** Einmal nach einem Update: was neu ist. */
    data object News : InfoWindow
    /** Anleitung: kostenlose KI bei Groq einrichten. */
    data class Guide(val step: GuideStep = GuideStep.START) : InfoWindow
    /** Kurze Erklärung zu einem Wert. */
    data class Explain(val emoji: String, val title: String, val text: String, val value: String? = null) : InfoWindow
}

/** Öffnet von jeder Seite aus eine kurze Erklärung (oder ein anderes Fenster). */
internal val LocalOpenWindow = staticCompositionLocalOf<(InfoWindow) -> Unit> { {} }

private val longDay = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)
private val shortDay = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMAN)
private val hourMinute = DateTimeFormatter.ofPattern("HH:mm")
private fun de(fmt: String, vararg v: Any) = String.format(Locale.GERMANY, fmt, *v)

/** „−9,4 kg seit Start · noch 1,6 kg bis zum Ziel“; nur Fortschritt in Zielrichtung, kein Vorwurf. */
internal fun weightProgressText(latest: Double, start: Double, target: Double, direction: GoalDirection): String? {
    val gain = direction == GoalDirection.GAIN
    val change = latest - start
    val since = if (start > 0 && abs(change) >= 0.05 && (direction == GoalDirection.HOLD || (change > 0) == gain))
        (if (change > 0) "+" else "−") + de("%.1f kg seit Start", abs(change)) else null
    val rest = if (gain) target - latest else latest - target
    val goal = when {
        target <= 0 || direction == GoalDirection.HOLD -> null
        rest < 0.05 -> "Ziel erreicht 🎉"
        else -> de("noch %.1f kg bis zum Ziel", rest)
    }
    return listOfNotNull(since, goal).joinToString(" · ").ifEmpty { null }
}

/** Zeigt das offene Fenster und das Essens-Formular; liegt über Reitern und Unterseiten. */
@Composable
internal fun InfoWindows(vm: MainViewModel) {
    @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion
    val close = {
        if (vm.window == InfoWindow.News) vm.news.markSeen()
        vm.window = null
    }
    val open: (String) -> Unit = { vm.window = null; vm.openDetail(it) }
    vm.window?.let { w ->
        Dialog(onDismissRequest = close) {
            when (w) {
                InfoWindow.Weight -> WeightWindow(
                    vm.weights, vm.prefs.startWeightKg.toDouble(), vm.prefs.targetWeightKg.toDouble(), vm.prefs.direction, close,
                    onSave = { vm.addWeight(it); close() }, onTrend = { open("trend") },
                )
                InfoWindow.Medal -> {
                    val m = de.healthbuddy.app.motivation.computeMilestone(
                        vm.prefs.startWeightKg.toDouble(), vm.weights, weightTrendPerWeek(vm.weights), vm.prefs.direction, vm.prefs.targetWeightKg.toDouble(),
                    )
                    if (m == null) LaunchedEffect(Unit) { close() }
                    else MedalWindow(m, vm.prefs.targetWeightKg.toDouble(), close, onTrend = { open("trend") })
                }
                InfoWindow.Today -> TodayWindow(
                    vm.summary, vm.prefs.dailyKcalGoal, vm.prefs.sportCreditPct, vm.prefs.effectiveProteinG, vm.effectiveStepGoal,
                    vm.prefs.direction == GoalDirection.GAIN, close,
                    onProtein = { open("protein") }, onSteps = { vm.window = InfoWindow.Steps }, onSport = { open("sport") },
                    onIdeas = {
                        close()
                        vm.jumpTo(0)
                        vm.suggestOpen = true
                    },
                )
                InfoWindow.Water -> WaterWindow(
                    vm.waterOwnMl, vm.waterOtherMl,
                    Hydration.goalMl(vm.prefs.sex, vm.prefs.age, vm.summary.workouts.sumOf { Duration.between(it.start, it.end).toMinutes() }.toInt()),
                    close, onAdd = vm::addWater,
                )
                InfoWindow.Steps -> StepsWindow(
                    vm.history.takeLast(7).map { it.date to if (it.date == LocalDate.now()) maxOf(it.steps, vm.summary.steps) else it.steps },
                    vm.effectiveStepGoal, close, onDay = { vm.window = InfoWindow.Day(it) },
                )
                is InfoWindow.Day -> {
                    var day by remember(w.date) { mutableStateOf<DaySummary?>(null) }
                    var failed by remember(w.date) { mutableStateOf(false) }
                    LaunchedEffect(w.date, vm.writes) {
                        val d = vm.loadDay(w.date)
                        if (d != null) day = d
                        failed = d == null
                    }
                    DayWindow(
                        w.date, day, vm.prefs.dailyKcalGoal, vm.prefs.sportCreditPct, close, failed = failed,
                        onFood = { vm.foodForm = it }, onSport = { open("sport") },
                        onAddFood = { meal -> close(); vm.jumpTo(0); vm.openQuickAdd(meal, w.date) }, onAddSport = { close(); vm.sportDay = w.date },
                    )
                }
                is InfoWindow.Session -> SessionWindow(
                    w.workout, w.zones, close,
                    onDelete = w.workout.entry?.takeIf { it.ownEntry }?.let { e -> { vm.deleteWorkout(e); close() } },
                )
                InfoWindow.Update -> UpdateWindow(
                    vm.updater.state, close, onStart = vm.updater::start, onLater = { vm.updater.later(); close() },
                    onCancel = vm.updater::cancel, onPermission = vm.updater::openPermission, onCheck = { vm.updater.check() },
                )
                InfoWindow.News -> NewsWindow(
                    vm.news.fresh, close,
                    onItem = { vm.news.markSeen(); open("news:${it.id}") }, onAll = { vm.news.markSeen(); open("news") },
                )
                is InfoWindow.Guide -> GuideHost(vm, w.step, close)
                is InfoWindow.Explain -> ExplainWindow(w, close)
            }
        }
    }
    vm.sportDay?.let { day ->
        WorkoutDialog(
            onDismiss = { vm.sportDay = null },
            onSave = { sport, minutes, kcal, start ->
                vm.addWorkout(sport.type, minutes, kcal, start)
                vm.prefs.recentSports = de.healthbuddy.app.sport.SportCatalog.remember(vm.prefs.recentSports, sport.key)
                vm.sportDay = null
            },
            existing = vm.summary.workouts,
            weightKg = vm.weights.lastOrNull()?.kg ?: vm.prefs.startWeightKg.toDouble().takeIf { it > 0 } ?: 80.0,
            recentKeys = vm.prefs.recentSports, strengthDone = vm.strengthWeek, strengthGoal = vm.prefs.strengthPerWeek,
            restKcalPerDay = vm.restKcalPerDay(), onDetail = vm::noteWorkout, initialDay = day,
        )
    }
    // Hier statt auf der Startseite, damit das Fenster auch über den Seiten des bisherigen Designs aufgeht
    vm.spokenSport?.let { sp ->
        WorkoutDialog(
            onDismiss = { vm.spokenSport = null },
            onSave = { sport, minutes, kcal, start ->
                vm.addWorkout(sport.type, minutes, kcal, start)
                vm.prefs.recentSports = de.healthbuddy.app.sport.SportCatalog.remember(vm.prefs.recentSports, sport.key)
                vm.spokenSport = null
            },
            existing = vm.summary.workouts,
            weightKg = vm.weights.lastOrNull()?.kg ?: vm.prefs.startWeightKg.toDouble().takeIf { it > 0 } ?: 80.0,
            recentKeys = vm.prefs.recentSports,
            strengthDone = vm.strengthWeek,
            strengthGoal = vm.prefs.strengthPerWeek,
            initialDay = sp.day ?: java.time.LocalDate.now(),
            initialSport = sp.sport,
            initialMinutes = sp.minutes,
            initialIntensity = sp.intensity,
            initialDetail = sp.detail,
            restKcalPerDay = vm.restKcalPerDay(), onDetail = vm::noteWorkout,
        )
    }
    vm.foodForm?.let { f ->
        FoodDialog(
            initial = f, mealType = f.mealType, onDismiss = { vm.foodForm = null },
            onSave = { vm.saveFood(it, replaceId = f.id.ifEmpty { null }); vm.foodForm = null },
        )
    }
}

/** Rahmen aller kleinen Fenster: Titel, ✕ und scrollbarer Inhalt. */
@Composable
internal fun WindowFrame(title: String, onClose: () -> Unit, subtitle: String? = null, footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Schließen", onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("✕", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            subtitle?.let { Hint(it) }
            // mit Fußzeile schrumpft nur der Inhalt, die Fußzeile bleibt auch bei großer Schrift sichtbar
            val size = if (footer == null) Modifier.heightIn(max = 560.dp) else Modifier.weight(1f, fill = false).heightIn(max = 560.dp)
            Column(size.verticalScroll(rememberScrollState()), content = content)
            footer?.invoke()
        }
    }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)

@Composable
internal fun MainButton(text: String, enabled: Boolean = true, color: Color? = null, onClick: () -> Unit) {
    val colors = if (color == null) androidx.compose.material3.ButtonDefaults.buttonColors()
    else androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White)
    Button(onClick, Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 48.dp), enabled = enabled, colors = colors) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RoundButton(text: String, label: String, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(50.dp).clip(CircleShape).background(tint.copy(alpha = if (enabled) 0.2f else 0.08f))
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Bar(share: Double, color: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(color.copy(alpha = 0.2f))) {
        Box(Modifier.fillMaxWidth(share.coerceIn(0.0, 1.0).toFloat()).height(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
    }
}

/** Zeile „Name … Wert“, mit [onClick] antippbar. */
@Composable
private fun ValueRow(label: String, value: String, bold: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick).heightIn(min = 48.dp) else Modifier)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FitText(
            label, Modifier.weight(1f), fontSize = if (bold) 17.sp else 15.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal,
            maxLines = 2,
        )
        Text(value, Modifier.padding(start = 10.dp), fontSize = if (bold) 17.sp else 15.sp, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Bold)
    }
}

/** Linie mit Punkten über echte Tage; bei nur einem Wert ein Punkt in der Mitte. */
@Composable
private fun MiniLine(points: List<Pair<Long, Double>>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(96.dp)) {
        if (points.isEmpty()) return@Canvas
        val pad = 6.dp.toPx()
        val lo = points.minOf { it.second }; val hi = points.maxOf { it.second }
        val span = (hi - lo).coerceAtLeast(0.5)
        val t0 = points.first().first; val dt = (points.last().first - t0).toFloat()
        val pts = points.map { (t, v) ->
            Offset(
                if (dt <= 0f) size.width / 2 else pad + (t - t0) / dt * (size.width - 2 * pad),
                (pad + (1 - (v - lo) / span) * (size.height - 2 * pad)).toFloat(),
            )
        }
        val path = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        if (pts.size <= 20) pts.forEach { drawCircle(color, 4.dp.toPx(), it) } else drawCircle(color, 5.dp.toPx(), pts.last())
    }
}

/** Gewicht: Wert mit −/+ oder Tippen, darunter die Kurve und der Weg zur Prognose. */
@Composable
internal fun WeightWindow(
    weights: List<WeightPoint>, startKg: Double, targetKg: Double, direction: GoalDirection,
    onClose: () -> Unit, onSave: (Double) -> Unit, onTrend: () -> Unit,
) {
    val latest = weights.lastOrNull()?.kg
    var text by remember { mutableStateOf((latest ?: startKg.takeIf { it > 0 })?.let { de("%.1f", it) } ?: "") }
    val value = text.toNumber()?.takeIf { it in 20.0..400.0 }
    val ink = MaterialTheme.colorScheme.onSurface
    WindowFrame("⚖️ Gewicht", onClose) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            RoundButton("−", "0,1 kg weniger", Palette.Weight, value != null) { value?.let { text = de("%.1f", (it - 0.1).coerceAtLeast(20.0)) } }
            BasicTextField(
                text, { text = it }, Modifier.padding(start = 10.dp).width(118.dp), singleLine = true, keyboardOptions = numberKeyboard,
                textStyle = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, color = ink, textAlign = TextAlign.End),
                cursorBrush = SolidColor(Palette.Weight),
                decorationBox = { field ->
                    if (text.isEmpty()) Text("0,0", Modifier.fillMaxWidth(), fontSize = 38.sp, color = ink.copy(alpha = 0.3f), textAlign = TextAlign.End)
                    field()
                },
            )
            Text(" kg", Modifier.padding(end = 10.dp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            RoundButton("+", "0,1 kg mehr", Palette.Weight, value != null) { value?.let { text = de("%.1f", (it + 0.1).coerceAtMost(400.0)) } }
        }
        Hint(
            if (text.isNotBlank() && value == null) "Bitte 20 bis 400 kg" else "Zahl antippen zum Eintippen",
            Modifier.fillMaxWidth(), TextAlign.Center,
        )
        if (weights.size >= 2) {
            MiniLine(weights.map { it.time.epochSecond to it.kg }, Palette.Weight, Modifier.padding(top = 10.dp))
            Row {
                Hint(de("%.1f kg", weights.first().kg), Modifier.weight(1f))
                Hint(de("%.1f kg", weights.last().kg))
            }
        }
        latest?.let { l -> weightProgressText(l, startKg, targetKg, direction) }?.let { Hint(it, Modifier.fillMaxWidth().padding(top = 6.dp), TextAlign.Center) }
        MainButton("Eintragen", enabled = value != null) { value?.let(onSave) }
        TextButton(onTrend, Modifier.align(Alignment.CenterHorizontally)) { Text("Kurve und Prognose ›") }
    }
}

/** Wie weit es bis zur nächsten Medaille ist und was danach kommt. */
@Composable
internal fun MedalWindow(m: Milestone, targetKg: Double, onClose: () -> Unit, onTrend: () -> Unit) {
    WindowFrame(if (m.goalReached) "🎯 Ziel erreicht" else "🏅 Nächste Medaille", onClose) {
        if (m.goalReached) {
            Text(m.sign + de("%.1f kg geschafft!", m.doneKg), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Hint("Ab jetzt geht es ums Halten.", Modifier.padding(top = 4.dp))
        } else {
            Text(de("Noch %.1f kg bis ", m.remainingKg) + "${m.sign}${m.nextText} kg", fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Bar(m.progress.toDouble(), AppTheme.colors.amber)
            val total = abs(targetKg - m.startKg).takeIf { targetKg > 0 }
            val next = m.nextExactKg ?: m.nextKg.toDouble()
            val after = next + milestoneStep(m.direction)
            Hint(
                listOfNotNull(
                    m.etaDays?.let { if (it <= 1) "Bei deinem Tempo etwa morgen." else "Bei deinem Tempo in etwa $it Tagen." },
                    when {
                        total != null && next >= total - 0.05 -> "Dann bist du an deinem Ziel. 🎯"
                        total != null && after >= total -> "Danach kommt schon dein Ziel: ${m.sign}" + de("%.1f kg.", total)
                        else -> "Danach kommt ${m.sign}" + de("%.0f kg.", after)
                    },
                ).joinToString(" "),
                Modifier.padding(top = 10.dp),
            )
            if (m.reachedKg > 0) Hint("Schon geschafft: ${m.sign}${m.reachedKg} kg ✓", Modifier.padding(top = 4.dp))
        }
        TextButton(onTrend, Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)) { Text("Kurve und Prognose ›") }
    }
}

/** Die Rechnung hinter „kcal frei“, dazu Eiweiß und Schritte. */
@Composable
internal fun TodayWindow(
    s: DaySummary, goal: Int, creditPct: Int, proteinGoal: Int, stepGoal: Int, gain: Boolean,
    onClose: () -> Unit, onProtein: () -> Unit, onSteps: () -> Unit, onSport: () -> Unit, onIdeas: () -> Unit,
) {
    val credit = s.workoutKcal * creditPct / 100.0
    val free = goal + credit - s.eatenKcal
    WindowFrame("Dein Tag", onClose) {
        ValueRow("🎯 Tagesziel", de("%,d", goal))
        if (credit >= 1) ValueRow("🏃 Training ($creditPct % der Uhr) ›", "+ " + de("%,.0f", credit), onClick = onSport)
        ValueRow("🍽️ Gegessen", "− " + de("%,.0f", s.eatenKcal))
        HorizontalDivider(Modifier.padding(vertical = 4.dp), thickness = 2.dp)
        ValueRow(
            when { gain && free > 0 -> "Bis zum Ziel"; gain -> "Über dem Ziel 🎉"; free >= 0 -> "Noch frei"; else -> "Über Plan" },
            de("%,.0f kcal", abs(free)), bold = true,
        )
        Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Eiweiß öffnen", onClick = onProtein).padding(bottom = 8.dp)) {
            ValueRow("🥚 Eiweiß ›", de("%.0f / %d g", s.proteinG, proteinGoal))
            Bar(s.proteinG / proteinGoal.coerceAtLeast(1), AppTheme.colors.protein)
        }
        Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Schritte der Woche", onClick = onSteps).padding(bottom = 8.dp)) {
            ValueRow("👟 Schritte ›", de("%,d / %,d", s.steps, stepGoal))
            Bar(s.steps.toDouble() / stepGoal.coerceAtLeast(1), AppTheme.colors.steps)
        }
        MainButton("Was kann ich noch essen?", onClick = onIdeas)
    }
}

/** Trinken: Glas dazu oder wieder weg, andere Mengen. */
@Composable
internal fun WaterWindow(ownMl: Int, otherMl: Int, goalMl: Int, onClose: () -> Unit, onAdd: (Int) -> Unit) {
    val blue = Color(0xFF2D9CDB)
    val ml = ownMl + otherMl
    WindowFrame("💧 Trinken", onClose) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            RoundButton("−", "Ein Glas weniger", blue, ownMl > 0) { onAdd(-Hydration.GLASS_ML) }
            FitText(de("%.2f l", ml / 1000.0), Modifier.width(150.dp), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 1)
            RoundButton("+", "Ein Glas mehr", blue) { onAdd(Hydration.GLASS_ML) }
        }
        Hint(de("von %.1f l · ein Tipp ist ein Glas (%d ml)", goalMl / 1000.0, Hydration.GLASS_ML), Modifier.fillMaxWidth().padding(vertical = 6.dp), TextAlign.Center)
        Bar(ml.toDouble() / goalMl.coerceAtLeast(1), blue)
        if (otherMl > 0) Hint(de("Davon %.2f l aus einer anderen App.", otherMl / 1000.0), Modifier.padding(top = 6.dp))
        Hint("Andere Menge dazu", Modifier.padding(top = 14.dp, bottom = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(150 to "☕", 330 to "🥫", 500 to "🍶").forEach { (n, icon) ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(blue.copy(alpha = 0.16f))
                        .clickable(onClickLabel = "$n Milliliter dazu") { onAdd(n) }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("$n ml", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(icon, fontSize = 15.sp)
                }
            }
        }
        MainButton("Fertig", color = Color(0xFF1F7FB8), onClick = onClose)
    }
}

/** Schritte der letzten 7 Tage; ein Balken öffnet den Tag. */
@Composable
internal fun StepsWindow(days: List<Pair<LocalDate, Long>>, goal: Int, onClose: () -> Unit, onDay: (LocalDate) -> Unit) {
    val today = days.lastOrNull()?.second ?: 0
    WindowFrame("👟 Schritte", onClose, subtitle = "Die letzten 7 Tage") {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text(de("%,d", today), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Hint(de(" von %,d heute", goal), Modifier.padding(bottom = 6.dp))
        }
        val max = maxOf(days.maxOfOrNull { it.second } ?: 0L, goal.toLong(), 1L)
        val color = AppTheme.colors.steps
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            days.forEach { (d, n) ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Tag ansehen") { onDay(d) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FitText(de("%.1f", n / 1000.0), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Box(Modifier.height(110.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().height((110f * n / max).coerceAtLeast(4f).dp).clip(RoundedCornerShape(7.dp))
                                .background(if (n >= goal) color else color.copy(alpha = 0.45f)),
                        )
                    }
                    Text(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.GERMAN).take(2), fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp))
                }
            }
        }
        val full = days.dropLast(1).map { it.second }.filter { it > 0 }
        Hint(
            listOfNotNull(
                "In Tausend. Kräftig = Ziel erreicht.",
                full.takeIf { it.isNotEmpty() }?.let { de("Ø %,.0f an den vollen Tagen.", it.average()) },
            ).joinToString(" "),
            Modifier.padding(top = 8.dp),
        )
    }
}

/** Ein Tag: Essen, Training, Schritte. Eigene Einträge lassen sich antippen und ändern. */
@Composable
internal fun DayWindow(
    date: LocalDate, s: DaySummary?, goal: Int, creditPct: Int, onClose: () -> Unit, failed: Boolean = false,
    onFood: (FoodEntry) -> Unit, onSport: () -> Unit,
    /** Für diesen Tag nachtragen; mit der ersten Mahlzeit, die noch fehlt. */
    onAddFood: ((Int) -> Unit)? = null, onAddSport: (() -> Unit)? = null,
) {
    val sub = s?.let { de("%,.0f von %,.0f kcal · %.0f g Eiweiß", it.eatenKcal, goal + it.workoutKcal * creditPct / 100.0, it.proteinG) }
    WindowFrame(date.format(longDay), onClose, subtitle = sub) {
        if (s == null) {
            if (failed) Hint("Diesen Tag konnte ich gerade nicht lesen.")
            else CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            return@WindowFrame
        }
        if (s.foods.isEmpty()) Hint("An diesem Tag ist kein Essen eingetragen.", Modifier.padding(vertical = 8.dp))
        s.foods.sortedBy { it.time }.forEach { f ->
            ValueRow("${mealIcon(f.mealType)} ${f.name}", de("%,.0f", f.kcal), onClick = if (f.ownEntry) ({ onFood(f) }) else null)
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        s.workouts.forEach { w ->
            ValueRow("${workoutIcon(w)} ${w.title}, ${Duration.between(w.start, w.end).toMinutes()} min ›", if (w.kcal >= 1) de("%,.0f kcal", w.kcal) else "", onClick = onSport)
        }
        ValueRow("👟 Schritte", de("%,d", s.steps))
        if (onAddFood != null && onAddSport != null) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { AddPill("＋ Essen") { onAddFood(firstMissingMeal(s.foods)) } }
            Box(Modifier.weight(1f)) { AddPill("＋ Sport", onAddSport) }
        }
        if (s.foods.any { it.ownEntry }) Hint("Eigene Einträge antippen, um sie zu ändern.", Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun AddPill(text: String, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer).clickable(onClickLabel = "$text nachtragen", onClick = onClick),
    contentAlignment = Alignment.Center,
) { Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onPrimaryContainer) }

/** Die erste Mahlzeit des Tages ohne Eintrag, sonst Snack. */
internal fun firstMissingMeal(foods: List<FoodEntry>): Int =
    listOf(MealType.MEAL_TYPE_BREAKFAST, MealType.MEAL_TYPE_LUNCH, MealType.MEAL_TYPE_DINNER).firstOrNull { m -> foods.none { it.mealType == m } } ?: MealType.MEAL_TYPE_SNACK

private fun mealIcon(type: Int) = when (type) {
    MealType.MEAL_TYPE_BREAKFAST -> "🥐"
    MealType.MEAL_TYPE_LUNCH -> "🍝"
    MealType.MEAL_TYPE_DINNER -> "🍲"
    else -> "🍎"
}

private fun workoutIcon(w: WorkoutEntry) = de.healthbuddy.app.sport.SportCatalog.byType(w.exerciseType)?.emoji ?: "💪"

/** Einzelheiten einer Trainingseinheit; selbst eingetragene kann man löschen. */
@Composable
internal fun SessionWindow(w: Workout, zones: List<Zone>, onClose: () -> Unit, onDelete: (() -> Unit)?) {
    WindowFrame("${w.emoji} ${w.type}", onClose, subtitle = w.start.format(longDay) + ", " + w.start.format(hourMinute) + " bis " + w.start.plusMinutes(w.minutes.toLong()).format(hourMinute) + " Uhr") {
        ValueRow("Dauer", "${w.minutes} min")
        w.kcal?.let { ValueRow("Kalorien", "$it kcal") }
        w.distanceKm?.takeIf { it > 0 }?.let { ValueRow("Strecke", de("%.1f km", it)) }
        w.avgHr?.let { ValueRow("Puls im Schnitt", "$it") }
        w.maxHr?.let { ValueRow("Höchster Puls", "$it") }
        w.recoveryDrop1Min?.let { ValueRow("Puls 1 Minute danach", "−$it") }
        if (w.hrPerMin.isNotEmpty()) {
            val counts = zones.map { z -> z to w.hrPerMin.count { SportAnalysis.zoneOf(it, zones) == z.number } }.filter { it.second > 0 }
            if (counts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).height(12.dp).clip(RoundedCornerShape(6.dp))) {
                    counts.forEach { (z, n) -> Box(Modifier.weight(n.toFloat()).height(12.dp).background(SportColors.Zones[z.number - 1])) }
                }
                Hint(counts.joinToString(" · ") { (z, n) -> "${z.name} $n min" }, Modifier.padding(top = 6.dp))
            }
        } else Hint("Für diese Einheit gibt es keinen Pulsverlauf.", Modifier.padding(top = 6.dp))
        if (onDelete != null) TextButton(onDelete, Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)) { Text("Eintrag löschen") }
    }
}

/** Alle Messungen einer Körperstelle: Kurve und Liste mit Unterschied zur vorigen Messung. */
@Composable
internal fun GirthWindow(part: BodyPart, all: List<BodyMeasurement>, onClose: () -> Unit, onMeasure: () -> Unit) {
    val list = all.mapNotNull { m -> m.values[part]?.let { m.date to it } }
    val total = if (list.size >= 2) list.last().second - list.first().second else null
    WindowFrame("📏 ${part.label}", onClose) {
        if (list.isEmpty()) Hint("Hier hast du noch nicht gemessen (${part.hint}).")
        else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(de("%.1f cm", list.last().second), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                total?.let { Hint(de("  %+.1f cm seit Start", it).replace("-", "−"), Modifier.padding(bottom = 6.dp)) }
            }
            if (list.size >= 2) MiniLine(list.map { it.first.toEpochDay() to it.second }, Palette.Voice, Modifier.padding(vertical = 10.dp))
            list.indices.reversed().forEach { i ->
                val diff = if (i > 0) list[i].second - list[i - 1].second else null
                ValueRow(list[i].first.format(shortDay), de("%.1f cm", list[i].second) + (diff?.let { de("  (%+.1f)", it).replace("-", "−") } ?: ""))
            }
        }
        MainButton("Neu messen", onClick = onMeasure)
    }
}

/** Kurze Erklärung in ein, zwei Sätzen. */
@Composable
internal fun ExplainWindow(e: InfoWindow.Explain, onClose: () -> Unit) {
    WindowFrame("${e.emoji} ${e.title}", onClose) {
        e.value?.let { Text(it, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 6.dp)) }
        Text(e.text, fontSize = 15.sp, lineHeight = 21.sp)
    }
}
