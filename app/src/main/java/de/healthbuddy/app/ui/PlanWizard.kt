package de.healthbuddy.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.healthbuddy.app.goal.DailyActivity
import de.healthbuddy.app.goal.EnergyCalc
import de.healthbuddy.app.goal.EnergyPlan
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.goal.PlanInput
import de.healthbuddy.app.goal.PlanResult
import de.healthbuddy.app.goal.Sex
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WInk = Color(0xFF2E2850)
private val WMint = Color(0xFF4FC6B3)
private val WSky = Color(0xFF86A8F0)
private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)

private fun deNum(v: Double, dec: Int = 1) = String.format(Locale.GERMANY, "%.${dec}f", v).let { if (dec > 0) it.trimEnd('0').trimEnd(',') else it }
private fun deInt(v: Int) = String.format(Locale.GERMANY, "%,d", v)

/** Fragebogen als Vollbild-Dialog. */
@Composable
fun PlanWizard(
    initial: PlanInput,
    weightFromHealth: Boolean,
    onDone: (PlanInput, EnergyPlan) -> Unit,
    onDismiss: () -> Unit,
    creditPct: Int = 50,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            PlanWizardContent(initial, weightFromHealth, onDone = onDone, onCancel = onDismiss, creditPct = creditPct)
        }
    }
}

@Composable
internal fun PlanWizardContent(
    initial: PlanInput,
    weightFromHealth: Boolean,
    startStep: Int = 0,
    showDetails: Boolean = false,
    onDone: (PlanInput, EnergyPlan) -> Unit,
    onCancel: () -> Unit,
    creditPct: Int = 50,
) {
    var step by remember { mutableIntStateOf(startStep) }
    var sex by remember { mutableStateOf(initial.sex) }
    var age by remember { mutableStateOf(if (initial.age > 0) initial.age.toString() else "") }
    var height by remember { mutableStateOf(if (initial.heightCm > 0) deNum(initial.heightCm, 0) else "") }
    var weight by remember { mutableStateOf(if (initial.weightKg > 0) deNum(initial.weightKg) else "") }
    var fat by remember { mutableStateOf(initial.bodyFatPct?.let { deNum(it) } ?: "") }
    var activity by remember { mutableStateOf(initial.activity) }
    var sessions by remember { mutableStateOf(initial.sportSessionsPerWeek.toString()) }
    var minutes by remember { mutableStateOf(initial.sportMinutes.toString()) }
    var direction by remember { mutableStateOf(initial.direction) }
    var target by remember { mutableStateOf(if (initial.targetKg > 0) deNum(initial.targetKg) else "") }
    // gespeichertes (evtl. gedeckeltes) Tempo auf den nächsten Knopf runden
    var pace by remember {
        val list = if (initial.direction == GoalDirection.GAIN) EnergyCalc.GAIN_PACES else EnergyCalc.LOSE_PACES
        mutableStateOf(list.minByOrNull { kotlin.math.abs(it - initial.paceKgPerWeek) } ?: initial.paceKgPerWeek)
    }
    var caution by remember { mutableStateOf(initial.medicalCaution) }
    var glp1 by remember { mutableStateOf(initial.glp1) }
    var ed by remember { mutableStateOf(initial.eatingDisorder) }
    var strength by remember { mutableIntStateOf(initial.strengthPerWeek) }
    var details by remember { mutableStateOf(showDetails) }

    val input = PlanInput(
        sex = sex,
        age = age.trim().toIntOrNull() ?: 0,
        heightCm = height.toNumber() ?: 0.0,
        weightKg = weight.toNumber() ?: 0.0,
        bodyFatPct = fat.toNumber(),
        activity = activity,
        sportSessionsPerWeek = sessions.trim().toIntOrNull()?.coerceIn(0, 14) ?: 0,
        sportMinutes = minutes.trim().toIntOrNull()?.coerceIn(0, 300) ?: 0,
        direction = direction,
        targetKg = target.toNumber() ?: (weight.toNumber() ?: 0.0),
        paceKgPerWeek = pace,
        medicalCaution = caution,
        glp1 = glp1 && direction != GoalDirection.GAIN,
        eatingDisorder = ed,
        strengthPerWeek = strength,
    )
    val w = weight.toNumber() ?: 0.0
    val t = target.toNumber() ?: w
    // Ziel muss zur Richtung passen
    val targetError = when {
        direction == GoalDirection.LOSE && t >= w -> "Beim Abnehmen muss das Ziel unter deinem Gewicht liegen."
        direction == GoalDirection.GAIN && t <= w -> "Beim Zunehmen muss das Ziel über deinem Gewicht liegen."
        else -> null
    }
    val result = EnergyCalc.compute(input)
    // Schritt 1 prüfen, damit man nicht erst am Ende ohne Erklärung hängen bleibt
    val aboutError = when {
        input.age <= 0 || input.heightCm <= 0 || input.weightKg <= 0 -> "Bitte Alter, Größe und Gewicht eintragen."
        input.age < 10 -> "Für Kinder unter 10 Jahren rechnet die App keinen Bedarf."
        input.age > 110 -> "Bitte prüf dein Alter."
        input.heightCm !in 120.0..230.0 -> "Größe bitte in Zentimetern, z. B. 180."
        input.weightKg !in 30.0..350.0 -> "Bitte prüf dein Gewicht."
        else -> null
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(
                            if (i <= step) Brush.linearGradient(listOf(WMint, WSky)) else Brush.linearGradient(listOf(Color(0xFFE6E1F4), Color(0xFFE6E1F4))),
                        ),
                    )
                }
            }
            Text(
                if (step < 3) "SCHRITT ${step + 1} VON 4" else "DEIN ERGEBNIS",
                fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp, color = Color(0xFF7F6FD0),
            )
            when (step) {
                0 -> {
                    Title("Über dich", "Damit wir deinen Grundumsatz berechnen können. Bleibt nur auf deinem Handy.")
                    WCard {
                        Label("Körper (für die Formel)")
                        Segmented(Sex.entries.map { (if (it == Sex.MALE) "♂ " else "♀ ") + it.label }, Sex.entries.indexOf(sex)) { sex = Sex.entries[it] }
                    }
                    WCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NumField("Alter (Jahre)", age, Modifier.weight(1f)) { age = it }
                            NumField("Größe (cm)", height, Modifier.weight(1f)) { height = it }
                        }
                        Spacer(Modifier.height(8.dp))
                        NumField(
                            "Gewicht (kg)", weight, Modifier.fillMaxWidth(),
                            hint = if (weightFromHealth) "✓ aus Health Connect" else null,
                        ) { weight = it }
                        aboutError?.takeIf { age.isNotBlank() && height.isNotBlank() && weight.isNotBlank() }?.let {
                            Text(it, color = warnColor(), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    WCard {
                        Label("Körperfett in % (freiwillig)")
                        NumField("z. B. 28", fat, Modifier.fillMaxWidth()) { fat = it }
                        Small("Wenn deine Waage es misst, rechne ich damit genauer.")
                    }
                }
                1 -> {
                    Title("Dein Alltag", "Wie bewegst du dich an einem normalen Tag, ohne Sport?")
                    WCard {
                        DailyActivity.entries.forEach { a ->
                            Option(a.icon, a.label, a.example, a == activity) { activity = a }
                        }
                    }
                    WCard {
                        Label("Sport pro Woche")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NumField("Einheiten", sessions, Modifier.weight(1f)) { sessions = it }
                            NumField("je Minuten", minutes, Modifier.weight(1f)) { minutes = it }
                        }
                        Small("💡 Sport zählt nicht im Alltag mit. An Trainingstagen bekommst du einen Teil der gemessenen Sport-Kalorien deiner Uhr dazu, so zählt nichts doppelt.")
                    }
                    WCard {
                        Label("🏋️ Krafttraining pro Woche (Ziel)")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (0..4).forEach { n ->
                                Chip2(if (n == 4) "4+" else "$n×", strength == n, true, Modifier.weight(1f)) { strength = n }
                            }
                        }
                        Small(
                            if (direction == GoalDirection.GAIN) "2× pro Woche reicht, damit du Muskeln statt Fett aufbaust."
                            else "2× pro Woche reicht, damit du beim Abnehmen Fett statt Muskeln verlierst. Zählt auch zu Hause mit Gewichten oder Bändern.",
                        )
                    }
                }
                2 -> {
                    Title("Dein Ziel", null)
                    WCard {
                        Segmented(GoalDirection.entries.map { it.icon + " " + it.label }, GoalDirection.entries.indexOf(direction)) {
                            val d = GoalDirection.entries[it]
                            if (d != direction) {
                                direction = d
                                pace = when (d) { GoalDirection.LOSE -> 0.5; GoalDirection.GAIN -> 0.25; GoalDirection.HOLD -> 0.0 }
                                // passendes Ziel vorschlagen
                                val now = weight.toNumber()
                                if (now != null) target = deNum(
                                    when (d) {
                                        GoalDirection.LOSE -> if (t < now) t else now - 5
                                        GoalDirection.GAIN -> if (t > now) t else now + 5
                                        GoalDirection.HOLD -> now
                                    },
                                )
                            }
                        }
                        if (direction != GoalDirection.HOLD) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1f)) { ReadOnlyTile("Jetzt", (weight.toNumber()?.let { deNum(it) } ?: "–") + " kg") }
                                NumField("Ziel (kg)", target, Modifier.weight(1f)) { target = it }
                            }
                            (targetError ?: (result as? PlanResult.Blocked)?.reason)?.let {
                                Text(it, color = warnColor(), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    if (direction != GoalDirection.HOLD) {
                        WCard {
                            Label("Tempo")
                            val paces = if (direction == GoalDirection.LOSE) EnergyCalc.LOSE_PACES else EnergyCalc.GAIN_PACES
                            val maxPace = (weight.toNumber() ?: 100.0) * 0.01
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                paces.forEach { p ->
                                    val allowed = direction == GoalDirection.GAIN || p <= maxPace + 1e-9
                                    val label = (if (direction == GoalDirection.LOSE) "−" else "+") + deNum(p, 2) + " kg"
                                    Chip2(label, p == pace, allowed, Modifier.weight(1f)) { pace = p }
                                }
                            }
                            Small(
                                if (direction == GoalDirection.LOSE) "pro Woche · 0,5 kg ist ein guter Mittelweg. Mehr als 1 % deines Gewichts pro Woche geht auf die Muskeln."
                                else "pro Woche · langsam zunehmen und Krafttraining, damit es Muskeln werden.",
                            )
                            (result as? PlanResult.Ok)?.plan?.let { pl ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                                    Pill((if (pl.adjustment >= 0) "+" else "−") + deInt(kotlin.math.abs(pl.adjustment)) + " kcal / Tag", Color(0xFFFFF1E6), Color(0xFFD0611A))
                                    pl.weeksToGoal?.let { w ->
                                        Pill("🎯 Ziel ca. " + LocalDate.now().plusWeeks(w.toLong()).format(monthFmt), Color(0xFFEAF7EF), Color(0xFF2E8A5E))
                                    }
                                }
                            }
                        }
                    }
                    WCard {
                        Label("Trifft etwas davon zu?")
                        CheckRow("Schwanger oder stillend", caution) { caution = it }
                        CheckRow("Essstörung (jetzt oder früher)", ed) { ed = it }
                        if (direction != GoalDirection.GAIN) CheckRow("Ich nehme eine Abnehmspritze (GLP-1)", glp1) { glp1 = it }
                    }
                }
                else -> ResultStep(result, details, creditPct) { details = !details }
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { if (step == 0) onCancel() else step-- }) { Text(if (step == 0) "Später" else "Zurück") }
            val canNext = when (step) {
                0 -> aboutError == null
                2, 3 -> result is PlanResult.Ok && (direction == GoalDirection.HOLD || targetError == null)
                else -> true
            }
            Button(
                enabled = canNext,
                onClick = {
                    if (step < 3) step++ else (result as? PlanResult.Ok)?.let { onDone(input, it.plan) }
                },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WInk, contentColor = Color.White),
            ) {
                Text(
                    when (step) { 2 -> "Bedarf berechnen"; 3 -> "Übernehmen"; else -> "Weiter" },
                    fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun ResultStep(result: PlanResult, details: Boolean, creditPct: Int, onToggle: () -> Unit) {
    when (result) {
        is PlanResult.Blocked -> {
            Title("Hier stoppe ich", null)
            WCard { Text(result.reason) }
        }
        is PlanResult.Ok -> {
            val p = result.plan
            Title("So viel brauchst du", null)
            val dark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(
                    if (dark) Brush.linearGradient(listOf(Color(0xFF4A3426), Color(0xFF3A2C4A)))
                    else Brush.linearGradient(listOf(Color(0xFFFFE9DF), Color(0xFFF3E8FF))),
                ).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(deInt(p.targetKcal), fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
                Text("kcal pro Tag · davon 🥚 ${p.proteinG} g Eiweiß", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val goalLine = when {
                    p.direction == GoalDirection.HOLD -> "So hältst du dein Gewicht."
                    p.weeksToGoal != null -> "Ziel etwa im " + LocalDate.now().plusWeeks(p.weeksToGoal.toLong()).format(monthFmt) +
                        " (" + (if (p.direction == GoalDirection.LOSE) "−" else "+") + deNum(p.paceKgPerWeek, 2) + " kg pro Woche)"
                    else -> "Setz ein Zielgewicht, dann sag ich dir, wann du es erreichst."
                }
                Text(goalLine, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
            WCard {
                Text(
                    "🧮 " + deInt(p.dailyNoSport) + " kcal Alltag " + (if (p.adjustment >= 0) "+ " else "− ") + deInt(kotlin.math.abs(p.adjustment)) +
                        " = " + deInt(p.targetKcal) + " kcal an Tagen ohne Sport.",
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (creditPct > 0) "🏃 An Trainingstagen kommen $creditPct % deiner gemessenen Sport-Kalorien dazu."
                    else "🏃 Sport-Kalorien werden nicht dazugerechnet (Einstellung 0 %).",
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text("🔄 Alle 2 Wochen vergleiche ich, was du isst, mit deinem Gewichtstrend und passe die Zahl an. Das ist genauer als jede Formel.", fontSize = 13.sp)
                p.notes.forEach { Text("ℹ️ $it", fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
            }
            WCard {
                Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
                    Text("Wie kommt das zustande?", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(if (details) "▲" else "▼", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AnimatedVisibility(details) {
                    Column(Modifier.padding(top = 8.dp)) {
                        Line("Grundumsatz in Ruhe", deInt(p.bmr) + " kcal")
                        Line("Formel", if (p.usedKatch) "Katch-McArdle (Körperfett)" else "Mifflin-St Jeor")
                        Line("× Alltag (PAL)", deInt(p.dailyNoSport) + " kcal")
                        Line("Ziel " + p.direction.label.lowercase(), (if (p.adjustment >= 0) "+" else "−") + deInt(kotlin.math.abs(p.adjustment)) + " kcal")
                        Line("= Tagesziel ohne Sport", deInt(p.targetKcal) + " kcal")
                        Line("Gesamtbedarf mit Sport (Info)", "≈ " + deInt(p.averageWithSport) + " kcal")
                        Line("Untergrenze", "nie unter " + deInt(p.floorKcal) + " kcal")
                        Line("Eiweiß", "${p.proteinG} g (1,6–2,0 g je kg)")
                    }
                }
            }
        }
    }
}

@Composable private fun Title(t: String, sub: String?) {
    Text(t, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    if (sub != null) Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable private fun Label(t: String) = Text(t, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
@Composable private fun Small(t: String) = Text(t, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun WCard(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 1.dp) {
        Column(Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        options.forEachIndexed { i, o ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (i == selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { onSelect(i) }.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                FitText(o, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (i == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun NumField(label: String, value: String, modifier: Modifier, hint: String? = null, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, modifier = modifier, singleLine = true,
        label = { Text(label) }, keyboardOptions = numberKeyboard,
        supportingText = hint?.let { { Text(it, color = Color(0xFF2E8A5E)) } },
        shape = RoundedCornerShape(14.dp),
    )
}

@Composable
private fun ReadOnlyTile(label: String, value: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 9.dp)) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Option(icon: String, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp))
            .background(if (selected) WMint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .then(if (selected) Modifier.border(2.dp, WMint, RoundedCornerShape(16.dp)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 22.sp, modifier = Modifier.width(34.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Chip2(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) WMint.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.7f else 0.3f))
            .then(if (selected) Modifier.border(2.dp, WMint, RoundedCornerShape(12.dp)) else Modifier)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun Pill(t: String, bg: Color, fg: Color) {
    Text(t, Modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 9.dp, vertical = 4.dp), color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(label, fontSize = 13.5.sp)
    }
}

@Composable
private fun Line(a: String, b: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(a, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(b, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
