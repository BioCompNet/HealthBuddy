package de.healthbuddy.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Rowing
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material.icons.rounded.SportsVolleyball
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.R
import de.healthbuddy.app.analysis.SleepStage
import de.healthbuddy.app.analysis.StageSpan
import de.healthbuddy.app.ui.foodArt
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal val Bricolage = FontFamily(Font(R.font.bricolage_600, FontWeight.SemiBold), Font(R.font.bricolage_700, FontWeight.Bold), Font(R.font.bricolage_800, FontWeight.ExtraBold))
internal val Outfit = FontFamily(Font(R.font.outfit_500, FontWeight.Medium), Font(R.font.outfit_600, FontWeight.SemiBold), Font(R.font.outfit_700, FontWeight.Bold))

/** Schrift und Grundfarbe eines Designs. */
@Composable
internal fun DesignText(font: FontFamily, color: Color, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = font, color = color, fontSize = 16.sp), content = content)

@Composable
internal fun T(
    text: String, size: Number = 16, color: Color = LocalTextStyle.current.color, weight: FontWeight = FontWeight.SemiBold, modifier: Modifier = Modifier,
    align: TextAlign? = null, lines: Int = Int.MAX_VALUE, line: Number? = null, strike: Boolean = false,
) {
    val high = (line ?: (size.toFloat() * 1.24f)).toFloat().sp; val deco = if (strike) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
    if (lines == Int.MAX_VALUE) Text(text, modifier, color = color, fontSize = size.toFloat().sp, fontWeight = weight, textAlign = align, lineHeight = high, textDecoration = deco)
    // Zu lang für den Platz: erst kleiner werden, dann erst „…“
    else BasicText(
        text, modifier, maxLines = lines, overflow = TextOverflow.Ellipsis, autoSize = de.healthbuddy.app.ui.fitSizes(size.toFloat()),
        style = LocalTextStyle.current.merge(color = color, fontSize = size.toFloat().sp, fontWeight = weight, textAlign = align ?: TextAlign.Unspecified, lineHeight = high, textDecoration = deco),
    )
}

/** Schritte von heute, klein in einer Ecke. */
@Composable
internal fun StepsMark(steps: Long, color: Color = LocalTextStyle.current.color, size: Number = 14.5) = Row(verticalAlignment = Alignment.CenterVertically) {
    Ic(Icons.AutoMirrored.Rounded.DirectionsWalk, 16, color, label = "Schritte"); T(n0(steps.toDouble()), size, color, FontWeight.Bold, Modifier.padding(start = 2.dp), lines = 1, line = 18)
}

/** Name der Mahlzeit und darunter klein, wie viel an dem Tag schon gegessen ist. */
@Composable
internal fun MealTitle(d: Dash, title: String, size: Int, color: Color, mute: Color, modifier: Modifier = Modifier) = Column(modifier) {
    Big(title, size, color, FontWeight.Bold, tight = -0.02)
    if (!d.simple) T("${dayShort(d.forDay, d.today).replaceFirstChar { if (d.forDay >= d.today.minusDays(1)) it.lowercase() else it.toString() }} ${d.eatenOf(d.forDay)}", 14.5, mute, FontWeight.Medium, lines = 1, line = 18)
}

/** Feste Höhen in Kacheln wachsen mit der Systemschrift, sonst schneiden sie den Text ab. */
@Composable
internal fun Number.tall(): Dp = (toFloat() * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp

/** Große Zahl, die nie umbricht: wird bei wenig Platz oder großer Systemschrift kleiner. */
@Composable
internal fun Big(text: String, size: Int, color: Color = LocalTextStyle.current.color, weight: FontWeight = FontWeight.ExtraBold, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, tight: Double = -0.04) =
    BasicText(
        text, modifier, maxLines = 1, softWrap = false,
        style = LocalTextStyle.current.copy(color = color, fontWeight = weight, letterSpacing = tight.em, textAlign = align, fontSize = size.sp, lineHeight = 1.1.em),
        autoSize = TextAutoSize.StepBased(minFontSize = (size * 0.35f).coerceAtLeast(10f).sp, maxFontSize = size.sp, stepSize = 1.sp),
    )

@Composable
internal fun Ic(icon: ImageVector, size: Number = 26, color: Color = LocalTextStyle.current.color, modifier: Modifier = Modifier, label: String? = null) =
    Icon(icon, label, modifier.size(size.toFloat().dp), tint = color)

/** Grundgerüst jeder Seite: oben scrollbar, unten eine feste Leiste. Achtet auf Statusleiste, Navigationsleiste und Tastatur. */
@Composable
internal fun Page(bg: Color, modifier: Modifier = Modifier, pad: Int = 14, gap: Int = 12, bottom: (@Composable () -> Unit)? = null, port: Port = rememberPort(), content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxSize().background(bg).statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = pad.dp)) {
        Column(Modifier.weight(1f).port(port).verticalScroll(port.scroll).padding(top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(gap.dp), content = content)
        if (bottom != null) Box(Modifier.padding(bottom = 10.dp)) { bottom() }
    }

@Composable
internal fun RowOf(gap: Int = 10, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(gap.dp), content = content)

/** Fläche mit Ecken, Farbe und Tipp-Aktion. */
internal fun Modifier.tile(color: Color, radius: Number, label: String? = null, onClick: (() -> Unit)? = null): Modifier =
    // durchsichtige Flächen nicht beschneiden, sonst fehlt dem ersten Buchstaben eine Ecke
    (if (color == Color.Transparent) this else this.clip(RoundedCornerShape(radius.toFloat().dp)).background(color)).then(if (onClick == null) Modifier else Modifier.clickable(onClickLabel = label, onClick = onClick))

@Composable
internal fun IconBox(icon: ImageVector, label: String, size: Int, radius: Int, bg: Color, fg: Color, icSize: Int = 26, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.size(size.dp).tile(bg, radius, label, onClick), contentAlignment = Alignment.Center) { Ic(icon, icSize, fg, label = label) }

@Composable
internal fun WideButton(text: String, height: Int, radius: Int, bg: Color, fg: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, size: Int = 20, weight: FontWeight = FontWeight.ExtraBold, onClick: () -> Unit) =
    Row(
        modifier.fillMaxWidth().height(height.dp).tile(bg, radius, text, onClick).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Ic(it, 26, fg) }
        T(text, size, fg, weight, lines = 1)
    }

/** Rechts im Eingabefeld des Coachs: leer ein Mikrofon, beim Tippen Senden. */
@Composable
internal fun AskButton(q: String, busy: Boolean, acts: Acts, size: Int, radius: Int, bg: Color, fg: Color, icSize: Int, send: () -> Unit) {
    val speak = q.isBlank()
    IconBox(if (speak) Icons.Rounded.Mic else Icons.AutoMirrored.Rounded.Send, if (speak) "Frage sagen" else "Fragen", size, radius, bg, fg, icSize, Modifier.alpha(if (busy) .4f else 1f)) { if (!busy) { if (speak) acts.askVoice() else send() } }
}

/** Eingabezeile ohne Material-Rahmen, damit jedes Design seine eigene Form behält. */
@Composable
internal fun Line(value: String, onChange: (String) -> Unit, hint: String, color: Color, hintColor: Color, size: Int = 17, modifier: Modifier = Modifier, action: ImeAction = ImeAction.Send, number: Boolean = false, onDone: () -> Unit) =
    Box(modifier) {
        if (value.isEmpty()) T(hint, size, hintColor, FontWeight.Medium, lines = 1)
        BasicTextField(
            value, onChange, Modifier.fillMaxWidth(), singleLine = true, cursorBrush = SolidColor(color),
            textStyle = LocalTextStyle.current.copy(color = color, fontSize = size.sp, fontWeight = FontWeight.SemiBold),
            keyboardOptions = KeyboardOptions(imeAction = action, keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text), keyboardActions = KeyboardActions { onDone() },
        )
    }

/** Bild zum Gericht; das Hauptgericht entscheidet, nicht die Beilage. */
internal fun dishArt(name: String): Int? {
    val n = name.lowercase()
    val first = n.substringBefore(" mit ")
    return when {
        "rührei" in first || "omelett" in first || "spiegelei" in first -> R.drawable.food_ei
        "hähnchen" in first || "hackpfanne" in first || "steak" in first -> R.drawable.food_fleisch
        "kartoffel" in first && "suppe" !in first && "salat" !in first -> R.drawable.food_kartoffel
        "käsebrot" in first -> R.drawable.food_brot
        else -> foodArt(first) ?: foodArt(n)
    }
}

@Composable
internal fun Dish(name: String, size: Int, modifier: Modifier = Modifier, fallback: Color = LocalTextStyle.current.color) {
    val art = dishArt(name)
    Box(modifier.size(size.dp), contentAlignment = Alignment.Center) {
        if (art != null) Image(painterResource(art), null, Modifier.size(size.dp), contentScale = ContentScale.Fit)
        else Ic(Icons.Rounded.Restaurant, size * 0.55f, fallback)
    }
}

// ---------- Diagramme ----------

/** Gewicht als Linie, Prognose gepunktet bis zum Ziel. */
@Composable
internal fun WeightPath(d: Dash, color: Color, fill: Color, future: Color, dot: Color, modifier: Modifier, width: Dp = 4.dp) {
    val pts = d.weights
    if (pts.size < 2) return
    val first = pts.first().first
    val span = ChronoUnit.DAYS.between(first, pts.last().first).coerceAtLeast(1)
    val target = d.targetKg.takeIf { it > 0 }
    val lastKg = pts.last().second
    val fc = d.trend?.forecast?.takeIf { target != null && it > pts.last().first }
    // weit entfernte Ziele am Rand abschneiden, damit der eigene Weg gut zu sehen bleibt
    val end = fc?.let { minOf(ChronoUnit.DAYS.between(first, it), span + (span * 0.8).toLong() + 7) } ?: span
    val lo = minOf(pts.minOf { it.second }, target?.takeIf { fc != null } ?: Double.MAX_VALUE)
    val hi = maxOf(pts.maxOf { it.second }, target?.takeIf { fc != null } ?: 0.0)
    val range = (hi - lo).coerceAtLeast(0.5)
    Canvas(modifier) {
        val pad = 10.dp.toPx()
        val x = { days: Long -> pad + days.toFloat() / end * (size.width - 2 * pad) }
        val y = { kg: Double -> pad + ((hi - kg) / range).toFloat() * (size.height - 2 * pad) }
        val line = Path().apply { pts.forEachIndexed { i, (t, k) -> x(ChronoUnit.DAYS.between(first, t)).let { px -> if (i == 0) moveTo(px, y(k)) else lineTo(px, y(k)) } } }
        val area = Path().apply { addPath(line); lineTo(x(span), size.height); lineTo(x(0), size.height); close() }
        drawPath(area, fill)
        val w = width.toPx()
        if (fc != null && target != null) {
            drawLine(future.copy(alpha = future.alpha * 0.7f), Offset(0f, y(target)), Offset(size.width, y(target)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())))
            val full = ChronoUnit.DAYS.between(first, fc)
            val kgEnd = lastKg + (target - lastKg) * (end - span).toDouble() / (full - span).coerceAtLeast(1)
            drawLine(future, Offset(x(span), y(lastKg)), Offset(x(end), y(kgEnd)), w * 0.8f, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(1f, w * 2.2f)))
            if (full == end) drawCircle(dot, w * 1.4f, Offset(x(end), y(target)))
        }
        drawPath(line, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, w * 2f, Offset(x(span), y(lastKg)))
        drawCircle(dot, w * 1.35f, Offset(x(span), y(lastKg)))
    }
}

/** Schlafphasen als Stufen: wach, REM, leicht, tief. */
@Composable
internal fun Hypno(stages: List<StageSpan>, colors: List<Color>, modifier: Modifier) {
    val total = stages.maxOfOrNull { it.toMin } ?: return
    Canvas(modifier) {
        val row = size.height / 4
        stages.forEach { s ->
            val k = when (s.stage) { SleepStage.AWAKE -> 0; SleepStage.REM -> 1; SleepStage.DEEP -> 3; else -> 2 }
            val x = s.fromMin.toFloat() / total * size.width
            val w = (s.minutes.toFloat() / total * size.width - 1.dp.toPx()).coerceAtLeast(1.5.dp.toPx())
            val r = minOf(5.dp.toPx(), w / 2)
            drawRoundRect(colors[k], Offset(x, k * row), Size(w, row - 3.dp.toPx()), CornerRadius(r, r))
        }
    }
}

/** Balken je Tag mit Beschriftung; [hi] ist der hervorgehobene Balken, null-Werte bleiben ein Strich. */
@Composable
internal fun Bars(
    values: List<Double?>, labels: List<String>, height: Int, color: Color, hiColor: Color, hi: Int, modifier: Modifier = Modifier, radius: Int = 9, gap: Int = 7,
    top: List<String>? = null, goal: Double? = null, goalColor: Color = Color.Transparent, labelSize: Int = 13, textColor: Color = LocalTextStyle.current.color,
    onClick: ((Int) -> Unit)? = null,
) {
    val max = maxOf(values.maxOf { it ?: 0.0 }, goal ?: 0.0, 1e-6)
    val under = 18.tall()
    // Platz bis zur Ziellinie freihalten, sonst liegt sie in der Überschrift darüber
    Box(modifier.fillMaxWidth().heightIn(min = if (goal != null) under + (8 + goal / max * height).dp else 0.dp), contentAlignment = Alignment.BottomStart) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap.dp), verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { i, v ->
                Column(
                    Modifier.weight(1f).then(if (onClick != null) Modifier.clip(RoundedCornerShape(radius.dp)).clickable { onClick(i) } else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    top?.get(i)?.takeIf { it.isNotEmpty() }?.let { T(it, labelSize, textColor, lines = 1, modifier = Modifier.padding(bottom = 3.dp)) }
                    Box(Modifier.fillMaxWidth().height(((v ?: 0.0) / max * height).coerceAtLeast(3.0).dp).clip(RoundedCornerShape(minOf(radius, ((v ?: 0.0) / max * height / 2).toInt() + 1).dp)).background(if (i == hi) hiColor else color))
                    T(labels[i], labelSize, textColor, lines = 1, line = 16, modifier = Modifier.padding(top = 4.dp).height(under))
                }
            }
        }
        if (goal != null) Canvas(Modifier.align(Alignment.BottomStart).fillMaxWidth().offset(y = -under - (4 + goal / max * height).dp).height(2.dp)) {
            drawLine(goalColor, Offset(0f, 0f), Offset(size.width, 0f), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
        }
    }
}

@Composable
internal fun Spark(values: List<Double>, color: Color, modifier: Modifier) {
    if (values.size < 2) return
    val lo = values.min(); val hi = values.max()
    Canvas(modifier) {
        val p = Path()
        values.forEachIndexed { i, v ->
            val x = i * size.width / (values.size - 1)
            val y = if (hi - lo < 1e-9) size.height / 2 else size.height - ((v - lo) / (hi - lo)).toFloat() * size.height
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, color, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Schmaler Hinweis oben auf dem Start, einer nach dem anderen. */
@Composable
internal fun NoticeStrip(d: Dash, bg: Color, fg: Color, radius: Int, modifier: Modifier = Modifier) {
    if (d.notices.isEmpty()) return
    var at by rememberSaveable { mutableIntStateOf(0) }
    val i = at % d.notices.size; val n = d.notices[i]
    Row(modifier.fillMaxWidth().tile(bg, radius, n.text, n.onClick).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        T(n.text, 14.5, fg, modifier = Modifier.weight(1f), lines = 2)
        if (d.notices.size > 1) T("${i + 1} von ${d.notices.size} ›", 14.5, fg, FontWeight.Bold, Modifier.padding(start = 4.dp).tile(Color.Transparent, 10, "Nächster Hinweis") { at = i + 1 }.padding(horizontal = 4.dp, vertical = 5.dp))
        else T("›", 14.5, fg, FontWeight.Bold, Modifier.padding(start = 8.dp))
    }
}

/** Tage und Datumsangaben unter dem Gewichtsverlauf. */
internal fun pathLabels(d: Dash): Pair<String, String>? {
    val a = d.weights.firstOrNull()?.first ?: return null
    return dayMonth(a) to (d.trend?.forecast?.let { "Ziel um den ${dayMonth(it)}" } ?: dayMonth(d.weights.last().first))
}

internal val LocalDate.short get() = shortDay(this)

/** Letzte Frage und Antwort des Coachs, für Designs mit einer großen Antwort. */
internal fun Dash.lastAnswer(): Pair<String?, de.healthbuddy.app.coach.ChatMessage>? {
    val i = coach.indexOfLast { !it.fromUser }
    if (i < 0) return null
    return coach.take(i).lastOrNull { it.fromUser }?.text to coach[i]
}

/** Kernsatz und Rest: Die erste kurze Aussage wird groß, alles andere bleibt lesbar darunter. */
internal fun splitLead(text: String): Pair<String, String> {
    val t = text.replace("**", "").trim()
    val end = Regex("[.!?](\\s|$)").find(t)?.range?.first ?: return if (t.length <= 60) t to "" else "" to t
    val head = t.take(end + 1)
    return if (head.length <= 60) head to t.drop(end + 1).trim() else "" to t
}

/** „Erinnere mich“: Zeitpunkt der Erinnerung vor der geplanten Schlafenszeit. */
internal val Dash.reminderAt: String get() = clock(plan.bedMin - de.healthbuddy.app.plan.BedReminder.BEFORE_MIN)

/** Zuletzt gelaufene Woche als Minuten je Tag. */
internal fun Dash.sportWeek(): List<Double> = last7.map { minutesOn(it).toDouble() }
internal fun Dash.strengthWeek(): Int = trainings.filter { it.strength && it.start.toLocalDate() in last7 }.map { it.start.toLocalDate() }.distinct().size
internal fun Dash.trainingWhen(): String? = lastTraining?.let { w ->
    val day = w.start.toLocalDate()
    (if (day == today) "heute" else if (day == today.minusDays(1)) "gestern" else dayMonth(day)) + ", " + clock(w.start.toLocalTime())
}

/** Minuten eines Trainings in den Pulszonen 1 bis 5; leer ohne Pulsdaten. */
internal fun Dash.zoneMinutes(w: de.healthbuddy.app.analysis.Workout): List<Int> {
    val z = sport?.zones ?: return emptyList()
    if (w.hrPerMin.isEmpty() || z.size < 5) return emptyList()
    val out = IntArray(5)
    w.hrPerMin.forEach { b -> out[z.indexOfLast { b >= it.fromBpm }.coerceIn(0, 4)]++ }
    return out.toList()
}

/** Kernaussage und Rest einer Coach-Antwort; bei gegliederten Antworten kommen Kasten und Schritte als Zeilen dazu. */
internal class CoachView(m: de.healthbuddy.app.coach.ChatMessage) {
    private val parts = splitLead(m.answer?.lead ?: m.text)
    val head = parts.first
    val body = parts.second
    val lines: List<String> = m.answer?.let { a -> a.box.map { it.replace("**", "") } + a.steps.map { "${it.title}: ${it.text}".replace("**", "") } }.orEmpty()
}

/** Passt der Tag zum Ziel? null = nichts eingetragen. */
internal fun Dash.kcalOk(day: LocalDate): Boolean? {
    val e = eatenOn(day); if (e < 1) return null
    val b = budgetOn(day)
    return if (gain) e >= b * 0.95 else e <= b * 1.05
}

/** Regelbasierter Vorschlag zum Plan: nach einer schwachen Nacht Kraft verschieben, sonst das nächste Krafttraining einplanen. */
internal class PlanTip(val head: String, val why: String, val button: String, val from: LocalDate?, val to: LocalDate, val plan: de.healthbuddy.app.plan.WeekPlan)

internal fun Dash.planTip(): PlanTip? {
    val tomorrow = today.plusDays(1)
    val now = plan.sport(today)
    val light = readiness?.light
    if (now != null && !now.done && light != null && light != de.healthbuddy.app.analysis.Light.GREEN && de.healthbuddy.app.sport.SportCatalog.all.firstOrNull { it.key == now.sport }?.strength == true)
        return PlanTip("Lieber morgen.", "Deine Erholung ist heute $recovery. Ausgeruht schaffst du beim Krafttraining mehr.", "Auf morgen, ${clock(now.at)}", today, tomorrow, plan.move(now.id, tomorrow))
    val planned = (0L..6L).count { plan.sport(today.plusDays(it)) != null }
    if (strengthDone + planned >= strengthGoal || plan.sport(tomorrow) != null) return null
    val item = de.healthbuddy.app.plan.PlanItem(0, tomorrow, de.healthbuddy.app.plan.PlanKind.SPORT, meal = 0, sport = "gym", minutes = 40, at = 17 * 60 + 30)
    return PlanTip("Kraft morgen", "$strengthDone von $strengthGoal Krafttrainings sind diese Woche geschafft.", "Morgen 17:30 einplanen", null, tomorrow, plan.put(item))
}

/** „Geplant: morgen 17:30, Gym“ */
internal fun Dash.nextSport(): String? = (0L..6L).firstNotNullOfOrNull { n -> plan.sport(today.plusDays(n))?.takeIf { !it.done } }?.let { p ->
    "Geplant: ${dayName(p.date, today).let { if (it == "Heute" || it == "Morgen") it.lowercase() else it }} ${clock(p.at)}, ${sportName(p.sport)}"
}
internal fun sportOf(key: String) = de.healthbuddy.app.sport.SportCatalog.all.firstOrNull { it.key == key }
internal fun sportName(key: String): String = if (key == "gym") "Krafttraining" else sportOf(key)?.name ?: "Training"

internal fun sportIcon(key: String): ImageVector = when (key) {
    "gym", "hanteln", "calisthenics" -> Icons.Rounded.FitnessCenter
    "schwimmen", "freiwasser" -> Icons.Rounded.Pool
    "rudergeraet", "rudern" -> Icons.Rounded.Rowing
    "gehen", "wandern" -> Icons.AutoMirrored.Rounded.DirectionsWalk
    "volleyball" -> Icons.Rounded.SportsVolleyball
    "rad", "ergometer" -> Icons.AutoMirrored.Rounded.DirectionsBike
    "yoga", "pilates", "dehnen", "gymnastik" -> Icons.Rounded.SelfImprovement
    "fussball" -> Icons.Rounded.SportsSoccer
    "tennis" -> Icons.Rounded.SportsTennis
    else -> Icons.AutoMirrored.Rounded.DirectionsRun
}
internal fun workoutIcon(type: String): ImageVector = sportIcon(de.healthbuddy.app.sport.SportCatalog.all.firstOrNull { it.name.equals(type, true) }?.key ?: if ("kraft" in type.lowercase()) "gym" else if ("schwimm" in type.lowercase()) "schwimmen" else "")

/** Schnitt der letzten Tage ohne heute, nur Tage mit Einträgen. */
internal fun Dash.avgOf(f: (LocalDate) -> Double): Double? = last7.dropLast(1).filter { eatenOn(it) > 0 }.map(f).takeIf { it.isNotEmpty() }?.average()
internal fun Dash.avgSleep(): Int? = last7.mapNotNull { sleepOn(it) }.takeIf { it.isNotEmpty() }?.average()?.toInt()

/** „Frühstück“, „Mittag“, „Abend“ für schmale Tasten. */
internal fun mealShort(meal: Int): String = de.healthbuddy.app.HealthConnectManager.mealName(meal).removeSuffix("essen").let { if (it == "Essen") "Essen" else it }
