package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.healthbuddy.app.WorkoutEntry
import de.healthbuddy.app.sport.DetailKind
import de.healthbuddy.app.sport.EnergyCost
import de.healthbuddy.app.sport.Intensity
import de.healthbuddy.app.sport.SameWorkout
import de.healthbuddy.app.sport.SportDetail
import de.healthbuddy.app.sport.Stroke
import de.healthbuddy.app.sport.Sport
import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.sport.SportGroup
import java.time.LocalDate
import kotlin.math.roundToInt

/** Farben je Gruppe, damit die Kacheln bunt, aber geordnet wirken. */
private fun groupColors(g: SportGroup): Pair<Color, Color> = when (g) {
    SportGroup.GYM -> Color(0xFF8E7BEF) to Color(0xFFB48CF0)
    SportGroup.CARDIO -> Color(0xFFFF8A70) to Color(0xFFFFB38A)
    SportGroup.BALL -> Color(0xFFF4A940) to Color(0xFFFFD36E)
    SportGroup.WATER -> Color(0xFF3FA9F5) to Color(0xFF7FD3F7)
    SportGroup.MIND -> Color(0xFF4FC6B3) to Color(0xFF8FE0C9)
    SportGroup.OTHER -> Color(0xFF8A94A6) to Color(0xFFB5BDCB)
}

private fun groupTint(g: SportGroup): Color = when (g) {
    SportGroup.GYM -> Color(0xFFF1EDFF)
    SportGroup.CARDIO -> Color(0xFFFFF0EA)
    SportGroup.BALL -> Color(0xFFFFF6E3)
    SportGroup.WATER -> Color(0xFFE8F5FE)
    SportGroup.MIND -> Color(0xFFE8F8F3)
    SportGroup.OTHER -> Color(0xFFF0F2F5)
}

/** Sport eintragen: erst Sportart wählen (Schnellwahl, Suche, Gruppen), dann Dauer und Gefühl. */
@Composable
fun WorkoutDialog(
    onDismiss: () -> Unit,
    onSave: (Sport, Long, Double?, java.time.Instant) -> Unit,
    existing: List<WorkoutEntry> = emptyList(),
    weightKg: Double = 80.0,
    recentKeys: List<String> = emptyList(),
    strengthDone: Int = 0,
    strengthGoal: Int = 0,
    initialSport: Sport? = null,
    initialMinutes: Long? = null,
    initialIntensity: Intensity? = null,
    initialDetail: SportDetail = SportDetail(),
    restKcalPerDay: Double? = null,
    initialDay: LocalDate = LocalDate.now(),
    onDetail: (Sport, java.time.Instant, Long, SportDetail) -> Unit = { _, _, _, _ -> },
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SportSheet(
            onDismiss, onSave, existing, weightKg, recentKeys, strengthDone, strengthGoal, Modifier.padding(horizontal = 14.dp),
            initialSport = initialSport, initialMinutes = initialMinutes, initialIntensity = initialIntensity,
            initialDetail = initialDetail, restKcalPerDay = restKcalPerDay, initialDay = initialDay, onDetail = onDetail,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SportSheet(
    onDismiss: () -> Unit,
    onSave: (Sport, Long, Double?, java.time.Instant) -> Unit,
    existing: List<WorkoutEntry>,
    weightKg: Double,
    recentKeys: List<String>,
    strengthDone: Int,
    strengthGoal: Int,
    modifier: Modifier = Modifier,
    initialSport: Sport? = null,
    now: java.time.LocalTime = java.time.LocalTime.now(),
    initialMinutes: Long? = null,
    initialIntensity: Intensity? = null,
    initialDetail: SportDetail = SportDetail(),
    restKcalPerDay: Double? = null,
    maxHeight: androidx.compose.ui.unit.Dp = 700.dp,
    initialDay: LocalDate = LocalDate.now(),
    onDetail: (Sport, java.time.Instant, Long, SportDetail) -> Unit = { _, _, _, _ -> },
) {
    val today = remember { LocalDate.now() }
    var day by remember { mutableStateOf(initialDay) }
    val days = LocalEntryDays.current
    // Trainings des gewählten Tages, damit nichts doppelt zählt
    LaunchedEffect(day) { if (day != today) days.need(day) }
    val there = if (day == today) existing else days.workouts(day)
    var sport by remember { mutableStateOf(initialSport) }
    var query by remember { mutableStateOf("") }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp).heightIn(max = maxHeight).verticalScroll(rememberScrollState())) {
            val s = sport
            if (s == null) {
                Text("Was hast du gemacht?", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Jede Bewegung zählt, auch zehn Minuten. 💪",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DayPills(day, SPORT_DAY, Modifier.padding(top = 10.dp), today) { day = it }
                Spacer(Modifier.height(12.dp))
                // Schnellwahl: große Kacheln, die man ohne Suchen trifft
                SportCatalog.quick(recentKeys).chunked(2).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth().padding(top = if (r > 0) 8.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { q -> QuickSportTile(q, Modifier.weight(1f)) { sport = q } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("🔎  Sportart suchen, z. B. Tennis") },
                    shape = RoundedCornerShape(16.dp),
                )
                val found = SportCatalog.search(query)
                SportGroup.entries.forEach { g ->
                    val list = found.filter { it.group == g }
                    if (list.isEmpty()) return@forEach
                    Text(
                        g.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        list.forEach { sp -> SportChip(sp) { sport = sp } }
                    }
                }
                if (found.isEmpty()) {
                    Text("Nichts gefunden. Nimm einfach „Training“ unter Sonstiges.", fontSize = 12.5.sp, modifier = Modifier.padding(top = 12.dp))
                    SportChip(SportCatalog.byKey("sonstiges")!!) { sport = SportCatalog.byKey("sonstiges") }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Schließen") }
            } else {
                SportDetails(
                    s, onBack = { sport = null }, onDismiss, onSave, there, weightKg, strengthDone, strengthGoal, now,
                    // Vorgaben aus der Spracheingabe nur für die erkannte Sportart
                    initialMinutes.takeIf { s == initialSport }, initialIntensity.takeIf { s == initialSport },
                    if (s == initialSport) initialDetail else SportDetail(), restKcalPerDay, day, today, { day = it }, onDetail,
                )
            }
        }
    }
}

@Composable
private fun QuickSportTile(s: Sport, modifier: Modifier, onClick: () -> Unit) {
    val (a, b) = groupColors(s.group)
    Row(
        modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(a, b)))
            .clickable(onClickLabel = "${s.name} eintragen", onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Text(s.emoji, fontSize = 21.sp)
        }
        Spacer(Modifier.width(8.dp))
        FitText(s.name, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, maxLines = 1)
    }
}

@Composable
private fun SportChip(s: Sport, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(groupTint(s.group))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(s.emoji, fontSize = 17.sp)
        Spacer(Modifier.width(6.dp))
        Text(s.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF2E2850))
    }
}

private val durations = listOf(15L, 30L, 45L, 60L, 90L)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SportDetails(
    s: Sport,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Sport, Long, Double?, java.time.Instant) -> Unit,
    existing: List<WorkoutEntry>,
    weightKg: Double,
    strengthDone: Int,
    strengthGoal: Int,
    now: java.time.LocalTime,
    initialMinutes: Long? = null,
    initialIntensity: Intensity? = null,
    initialDetail: SportDetail = SportDetail(),
    restKcalPerDay: Double? = null,
    day: LocalDate,
    today: LocalDate,
    onDay: (LocalDate) -> Unit,
    onDetail: (Sport, java.time.Instant, Long, SportDetail) -> Unit = { _, _, _, _ -> },
) {
    val past = day != today
    var minutesText by remember { mutableStateOf((initialMinutes ?: 45L).toString()) }
    var intensity by remember { mutableStateOf(initialIntensity ?: Intensity.MEDIUM) }
    var kcalText by remember { mutableStateOf("") }
    var earlier by remember { mutableStateOf(false) }
    var startText by remember { mutableStateOf("") }
    var pastText by remember { mutableStateOf(USUAL_START) }
    val minutes = minutesText.trim().toLongOrNull()?.takeIf { it in 1..600 }
    var speedText by remember { mutableStateOf(initialDetail.speedKmh?.let(::num) ?: "") }
    var inclineText by remember { mutableStateOf(initialDetail.inclinePct?.let(::num) ?: "") }
    var wattsText by remember { mutableStateOf(initialDetail.watts?.toString() ?: "") }
    var distText by remember {
        mutableStateOf(
            initialDetail.distanceKm?.let { if (EnergyCost.kind(s) == DetailKind.SWIM) (it * 1000).roundToInt().toString() else num(it) } ?: ""
        )
    }
    var stroke by remember { mutableStateOf(initialDetail.stroke) }
    val kind = EnergyCost.kind(s)
    val detail = SportDetail(
        speedKmh = speedText.toNum(),
        inclinePct = inclineText.toNum(),
        watts = wattsText.toNum()?.roundToInt(),
        distanceKm = distText.toNum()?.let { if (kind == DetailKind.SWIM) it / 1000.0 else it },
        stroke = stroke,
    )
    val burn = minutes?.let { EnergyCost.estimate(s, intensity, it, weightKg, detail, restKcalPerDay) }
    val estimate = burn?.activeKcal
    val kcalOwn = if (kcalText.isBlank()) null else parseKcal(kcalText)
    val zone = java.time.ZoneId.systemDefault()
    // Standard: "gerade fertig", also Beginn = jetzt − Dauer; sonst eigene Uhrzeit
    val startInstant: java.time.Instant? = if (past) parseTime(pastText)?.let { day.atTime(it).atZone(zone).toInstant() }
    else if (!earlier) {
        java.time.Instant.now().minusSeconds((minutes ?: 0) * 60)
    } else parseTime(startText)?.let {
        val t = java.time.LocalDate.now().atTime(it).atZone(zone).toInstant()
        if (t.isAfter(java.time.Instant.now())) t.minus(java.time.Duration.ofDays(1)) else t
    }
    val endInstant = startInstant?.plusSeconds((minutes ?: 0) * 60)
    val endsInFuture = endInstant != null && endInstant.isAfter(java.time.Instant.now().plusSeconds(60))
    val movedToYesterday = !past && earlier && startInstant != null && startInstant.atZone(zone).toLocalDate().isBefore(java.time.LocalDate.now())
    val overlap = if (startInstant != null && endInstant != null) SameWorkout.overlap(existing, startInstant, endInstant) else null
    // Gleiche Zeit, gleiche Sportart oder gleiche Gruppe („Krafttraining“ und „Gym“): nachfragen, ob es dasselbe ist
    val same = overlap ?: SameWorkout.alike(existing, s)
    var another by remember(day) { mutableStateOf(false) }
    // „Nein, ein weiteres“ zur selben Zeit: gleich danach (oder davor) einplanen, dann zählen beide
    var moved by remember(day) { mutableStateOf<String?>(null) }
    fun addAnother() {
        another = true
        val o = overlap ?: return
        val begin = day.atStartOfDay(zone).toInstant()
        val until = if (past) day.plusDays(1).atStartOfDay(zone).toInstant() else java.time.Instant.now()
        val at = SameWorkout.free(existing, startInstant ?: return, minutes ?: return, begin, until) ?: return
        val text = at.atZone(zone).format(hm)
        if (past) pastText = text else { startText = text; earlier = true }
        moved = "Beginn auf $text Uhr gesetzt, ${if (at.isBefore(o.start)) "direkt vor" else "gleich nach"} „${o.title}“. So zählen beide."
    }
    // Hat die Uhr das Training schon, keine zweiten kcal schreiben (sonst doppelt)
    val kcalToSave = if (overlap != null) null else kcalOwn ?: estimate
    val (a, b) = groupColors(s.group)

    // Kopf: gewählte Sportart groß, mit "ändern"
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(a, b))).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Text(s.emoji, fontSize = 28.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                if (s.strength && strengthGoal > 0) "Kraftziel: $strengthDone von $strengthGoal diese Woche 💪"
                else s.group.label,
                color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp,
            )
        }
        Box(
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Andere Sportart", onClick = onBack).padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) { Text("ändern", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
    }

    DayPills(day, a, Modifier.padding(top = 12.dp), today, onDay)
    if (same != null && (overlap != null || !another)) SameTraining(same, zone, a, onSame = onDismiss) { addAnother() }

    Label("Wie lange?")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        durations.forEach { d ->
            Pill("$d min", selected = minutes == d, color = a) { minutesText = d.toString() }
        }
        OutlinedTextField(
            minutesText, { minutesText = it }, singleLine = true, modifier = Modifier.width(96.dp),
            label = { Text("min") }, isError = minutes == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }

    Label("Wie hat es sich angefühlt?")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Intensity.entries.forEach { i ->
            val sel = i == intensity
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                    .background(if (sel) a.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .then(if (sel) Modifier.border(2.dp, a, RoundedCornerShape(16.dp)) else Modifier)
                    .clickable { intensity = i }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(i.emoji, fontSize = 22.sp)
                Text(i.label, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
            }
        }
    }

    if (kind != DetailKind.NONE) {
        Label("Genauer? (freiwillig, macht die kcal genauer)")
        DetailInputs(
            kind, a, minutes,
            speedText, { speedText = it }, inclineText, { inclineText = it },
            wattsText, { wattsText = it }, distText, { distText = it }, stroke, { stroke = it },
        )
    }

    Label("Wann?")
    if (past) OutlinedTextField(
        pastText, { pastText = it }, singleLine = true, modifier = Modifier.width(150.dp),
        label = { Text("Beginn") }, isError = startInstant == null,
    ) else Row(verticalAlignment = Alignment.CenterVertically) {
        Pill("Gerade fertig", selected = !earlier, color = a) { earlier = false }
        Spacer(Modifier.width(6.dp))
        Pill("Früher", selected = earlier, color = a) {
            if (!earlier && startText.isBlank()) startText = now.minusMinutes((minutes ?: 45) + 60).format(hm)
            earlier = true
        }
        if (earlier) {
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                startText, { startText = it }, singleLine = true, modifier = Modifier.width(118.dp),
                label = { Text(if (movedToYesterday) "Beginn (gestern)" else "Beginn") }, isError = startInstant == null,
            )
        }
    }

    moved?.takeIf { overlap == null }?.let { Text(it, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp)) }

    // Ergebnis: Kalorien als freundliche, ehrliche Schätzung
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(18.dp)).background(groupTint(s.group)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    overlap != null -> "Deine Uhr misst die kcal"
                    kcalOwn != null -> "${kcalOwn.roundToInt()} kcal"
                    estimate != null -> "≈ ${estimate.roundToInt()} kcal"
                    else -> "–"
                },
                fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E2850),
            )
            Text(
                if (overlap != null) "Sie hat um diese Zeit schon „${overlap.title}“ aufgezeichnet. Ich trage nur die Zeit ein, damit nichts doppelt zählt."
                else "zusätzlich verbrannt (ohne Grundumsatz), ${weightKg.roundToInt()} kg" +
                    (burn?.let { " · ${it.method} · ${num(it.met)} MET" } ?: "") + ". Zeigt dein Gerät kcal an? Trag sie rechts ein.",
                fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFF4A4468),
            )
        }
        if (overlap == null) {
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                kcalText, { kcalText = it }, singleLine = true, modifier = Modifier.width(92.dp),
                label = { Text("kcal") }, isError = kcalText.isNotBlank() && kcalOwn == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
    }
    if (endsInFuture) {
        Text("Das Training würde in der Zukunft enden. Bitte Beginn oder Dauer anpassen.", color = warnColor(), fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp))
    }

    val ok = minutes != null && startInstant != null && !endsInFuture && (kcalText.isBlank() || kcalOwn != null)
    Box(
        Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
            .background(if (ok) Brush.linearGradient(listOf(a, b)) else Brush.linearGradient(listOf(Color(0xFFC9CDD6), Color(0xFFC9CDD6))))
            .clickable(enabled = ok) { onDetail(s, startInstant ?: java.time.Instant.now(), minutes ?: 0, detail); onSave(s, minutes ?: 0, kcalToSave, startInstant ?: java.time.Instant.now()) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (minutes == null) "Eintragen" else if (past) "${s.emoji}  " + forDay(day, "$minutes min eintragen", today) else "${s.emoji}  $minutes min ${s.name} eintragen",
            color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, textAlign = TextAlign.Center,
        )
    }
    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Abbrechen") }
}

/** Übliche Uhrzeit beim Nachtragen; lässt sich ändern. */
private const val USUAL_START = "18:00"
private val SPORT_DAY = Color(0xFF8E7BEF)

/** Die Uhr hat an dem Tag schon etwas Passendes: einmal nachfragen, damit es nicht doppelt zählt. */
@Composable
private fun SameTraining(w: WorkoutEntry, zone: java.time.ZoneId, color: Color, onSame: () -> Unit, onOther: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)).background(color.copy(alpha = 0.14f)).padding(14.dp),
) {
    Text("⌚ Schon aufgezeichnet", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Text("${w.title}, ${w.start.atZone(zone).format(hm)} Uhr, ${java.time.Duration.between(w.start, w.end).toMinutes()} min", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 2.dp))
    Text("Ist es dasselbe Training? Dann zählt es schon.", fontSize = 13.sp)
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Ja, dasselbe", selected = true, color = color, onClick = onSame)
        Pill("Nein, ein weiteres", selected = false, color = color, onClick = onOther)
    }
}

@Composable
private fun Label(t: String) =
    Text(t, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))

@Composable
internal fun Pill(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp))
            .background(if (selected) color else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.5.sp)
    }
}

private fun num(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else String.format(java.util.Locale.GERMANY, "%.1f", d)

private fun String.toNum(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

/** Felder für Tempo, Steigung, Watt, Strecke oder Schwimmlage, je nach Sportart. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailInputs(
    kind: DetailKind,
    color: Color,
    minutes: Long?,
    speed: String, onSpeed: (String) -> Unit,
    incline: String, onIncline: (String) -> Unit,
    watts: String, onWatts: (String) -> Unit,
    dist: String, onDist: (String) -> Unit,
    stroke: Stroke?, onStroke: (Stroke?) -> Unit,
) {
    @Composable
    fun Field(value: String, onChange: (String) -> Unit, label: String, width: Int = 104) = OutlinedTextField(
        value, onChange, singleLine = true, modifier = Modifier.width(width.dp), label = { Text(label) },
        isError = value.isNotBlank() && value.toNum() == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )

    @Composable
    fun Quick(values: List<String>, current: String, unit: String, onPick: (String) -> Unit) =
        values.forEach { v -> Pill("$v $unit", selected = current.toNum() == v.toNum(), color = color) { onPick(if (current.toNum() == v.toNum()) "" else v) } }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(color.copy(alpha = 0.07f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (kind) {
            DetailKind.TREADMILL -> {
                SmallHead("⚡ Tempo")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Quick(listOf("6", "9", "11"), speed, "km/h", onSpeed)
                    Field(speed, onSpeed, "km/h", 84)
                }
                SmallHead("⛰️ Steigung")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Quick(listOf("0", "3", "6", "10"), incline, "%", onIncline)
                    Field(incline, onIncline, "%", 72)
                }
            }
            DetailKind.RUN_WALK -> {
                SmallHead("📍 Strecke oder Tempo")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Field(dist, onDist, "km")
                    Text("  oder  ", fontSize = 12.5.sp)
                    Field(speed, onSpeed, "km/h")
                }
                val v = speed.toNum() ?: dist.toNum()?.let { d -> minutes?.takeIf { it > 0 }?.let { d / (it / 60.0) } }
                if (v != null && v > 0) {
                    val pace = 60.0 / v
                    Text(
                        "= ${num(v)} km/h · ${pace.toInt()}:${"%02d".format(((pace % 1) * 60).roundToInt().coerceAtMost(59))} min/km",
                        fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4A4468),
                    )
                }
            }
            DetailKind.BIKE -> {
                SmallHead("🚴 Tempo oder Watt")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Field(speed, onSpeed, "km/h")
                    Text("  oder  ", fontSize = 12.5.sp)
                    Field(watts, onWatts, "Watt")
                }
            }
            DetailKind.ERGO, DetailKind.ROW -> {
                SmallHead("⚙️ Leistung laut Display")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Quick(listOf("100", "150", "200"), watts, "W", onWatts)
                    Field(watts, onWatts, "Watt", 84)
                }
            }
            DetailKind.SWIM -> {
                SmallHead("🏊 Lage")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Stroke.entries.forEach { st -> Pill("${st.emoji} ${st.label}", selected = stroke == st, color = color) { onStroke(if (stroke == st) null else st) } }
                }
                SmallHead("📏 Strecke")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Quick(listOf("500", "1000"), dist, "m", onDist)
                    Field(dist, onDist, "Meter", 92)
                }
            }
            DetailKind.NONE -> Unit
        }
    }
}

@Composable
private fun SmallHead(t: String) = Text(t, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A4468))
