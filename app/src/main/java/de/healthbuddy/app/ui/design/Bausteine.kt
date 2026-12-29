package de.healthbuddy.app.ui.design

import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import kotlin.math.roundToInt

private val Bg = Color(0xFFECE8F6)
private val Ink = Color(0xFF15131F)
private val Orange = Color(0xFFFF7A4D)
private val Yellow = Color(0xFFFFD23F)
private val Water = Color(0xFF4BA6FF)
private val Blue = Color(0xFF9CCBFF)
private val Lilac = Color(0xFFB9A4FF)
private val Green = Color(0xFF7BE0A8)
private val Pink = Color(0xFFFFB3D1)

private val TileKind.color: Color get() = when (this) {
    TileKind.KCAL, TileKind.WEEK -> Orange; TileKind.PROTEIN, TileKind.GOAL -> Yellow; TileKind.WATER -> Color(0xFFCBE6FF); TileKind.SLEEP -> Lilac
    TileKind.STEPS, TileKind.SPORT, TileKind.COACH, TileKind.TRAININGS -> Green; TileKind.MEALS -> Color(0xFFFFD9C9); TileKind.WEIGHT, TileKind.PHOTOS, TileKind.RECOVERY -> Pink; TileKind.FASTING -> Color(0xFFFFD9C9)
    TileKind.COSTS -> Color(0xFFD9D3EA); TileKind.FRIDGE -> Color(0xFFCBEBDD); TileKind.MOOD -> Teal; TileKind.CYCLE -> Coral
}
private val TileKind.icon: ImageVector get() = when (this) {
    TileKind.KCAL -> Icons.Rounded.Restaurant; TileKind.PROTEIN -> Icons.Rounded.EggAlt; TileKind.WATER -> Icons.Rounded.WaterDrop; TileKind.SLEEP -> Icons.Rounded.Bedtime
    TileKind.STEPS -> Icons.AutoMirrored.Rounded.DirectionsWalk; TileKind.WEIGHT -> Icons.Rounded.MonitorWeight; TileKind.SPORT -> Icons.AutoMirrored.Rounded.DirectionsRun; TileKind.RECOVERY -> Icons.Rounded.Favorite
    TileKind.FASTING -> Icons.Rounded.Timer; TileKind.GOAL -> Icons.Rounded.Flag; TileKind.COACH -> Icons.AutoMirrored.Rounded.Chat; TileKind.COSTS -> Icons.Rounded.Payments
    TileKind.PHOTOS -> Icons.Rounded.PhotoLibrary; TileKind.FRIDGE -> Icons.Rounded.Kitchen; TileKind.WEEK -> Icons.Rounded.CalendarViewWeek
    TileKind.MEALS -> Icons.Rounded.Restaurant; TileKind.TRAININGS -> Icons.Rounded.FitnessCenter; TileKind.MOOD -> Icons.Rounded.Mood; TileKind.CYCLE -> Icons.Rounded.WaterDrop
}

@Composable
internal fun Bausteine(page: String, d: Dash, acts: Acts) = DesignText(Outfit, Ink) {
    when (page) {
        "food" -> BsFood(d, acts)
        "edit" -> BsEdit(d, acts)
        "weight" -> BsWeight(d, acts)
        "sleep" -> BsSleep(d, acts)
        "sport" -> BsSport(d, acts)
        "coach" -> BsCoach(d, acts)
        "week" -> BsWeek(d, acts)
        else -> BsHome(d, acts)
    }
}

@Composable
private fun C(color: Color, modifier: Modifier = Modifier, label: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().tile(color, 30, label, onClick).padding(horizontal = 17.dp, vertical = 15.dp), content = content)

@Composable
private fun G(icon: ImageVector, text: String, fg: Color = Ink) = Row(verticalAlignment = Alignment.CenterVertically) { Ic(icon, 21, fg); T(text, 16.5, fg, lines = 1, modifier = Modifier.padding(start = 6.dp)) }

@Composable
private fun V(value: String, sub: String = "", size: Int = 34) { Big(value, size, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp)); if (sub.isNotEmpty()) T(sub, 15.5, weight = FontWeight.Medium, lines = 1) }

@Composable
private fun RowScope.Stat(color: Color, icon: ImageVector, title: String, value: String, sub: String, onClick: (() -> Unit)? = null) = C(color, Modifier.weight(1f).fillMaxHeight(), title, onClick) { G(icon, title); V(value, sub, 31) }

@Composable
private fun Hd(title: String, onClose: () -> Unit) = Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    T(title, 29, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Close, "Schließen", 46, 23, Color.White, Ink, 27, onClick = onClose)
}

@Composable
private fun Main(text: String, icon: ImageVector? = null, onClick: () -> Unit) = WideButton(text, 70, 32, Ink, Color.White, icon = icon, size = 21, weight = FontWeight.Bold, onClick = onClick)

/** Große Zahl links, zwei Zeilen rechts. */
@Composable
private fun Hero(value: String, unit: String, right: String) = Row(verticalAlignment = Alignment.Bottom) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) { Big(value, 78, weight = FontWeight.Bold, tight = -0.05); if (unit.isNotEmpty()) T(unit, 32, weight = FontWeight.Bold, modifier = Modifier.padding(start = 7.dp, bottom = 9.dp)) }
    T(right, 17, align = TextAlign.End, modifier = Modifier.padding(bottom = 11.dp).widthIn(max = 170.dp))
}

// ---------- Brett ----------

private val TILE_SKIN get() = skinOf(de.healthbuddy.app.ui.AppDesign.BAUSTEINE)
private const val UNIT = 97
private const val GAP = 10

@Composable
private fun BsHome(d: Dash, acts: Acts) {
    val board = remember(d.board, d.cycle != null) { Board.fromText(d.board).fitting(d) }
    Page(Bg, pad = 12, gap = 10, bottom = {
        Row(Modifier.fillMaxWidth().height(82.dp).tile(Ink, 32), verticalAlignment = Alignment.CenterVertically) {
            listOf(Triple(Icons.Rounded.Mic, "Sagen", acts.speak), Triple(Icons.Rounded.PhotoCamera, "Foto", acts.camera), Triple(Icons.Rounded.QrCodeScanner, "Scan", acts.scan), Triple(Icons.AutoMirrored.Rounded.Chat, "Coach", { acts.open("coach") })).forEach { (ic, t, a) ->
                Column(Modifier.weight(1f).fillMaxHeight().tile(Color.Transparent, 30, t, a), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(ic, 29, Color.White); T(t, 14.5, Color.White, lines = 1) }
            }
        }
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBox(Icons.Rounded.Menu, "Menü", 46, 23, Color.White, Ink, onClick = acts.menu)
            T("Dein Brett", 28, weight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp), lines = 1)
            Row(Modifier.height(46.dp).tile(Color.White, 23, "Umbauen") { acts.open("edit") }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.DashboardCustomize, 22); T("Umbauen", 16.5, modifier = Modifier.padding(start = 6.dp)) }
        }
        NoticeStrip(d, Color.White, Ink, 22)
        DayStrip(TILE_SKIN, d) { acts.open("day:$it") }
        if (board.tiles.isEmpty()) C(Color.White) { T("Dein Brett ist leer. Tippe auf Umbauen und hol dir Kacheln.", 17) }
        BoxWithConstraints(Modifier.fillMaxWidth().height((board.rows * (UNIT + GAP)).dp)) {
            val col = (maxWidth - GAP.dp) / 2
            board.spots().forEach { s ->
                Box(Modifier.offset((col + GAP.dp) * s.col, ((UNIT + GAP) * s.row).dp).size(if (s.tile.w == 2) maxWidth else col, (UNIT * s.tile.h + GAP * (s.tile.h - 1)).dp)) { TileBody(s.tile, d, acts) }
            }
        }
        Extras(TILE_SKIN, d, acts)
    }
}

/** Den Zyklus nur zeigen, wenn der Bereich an ist. */
private fun Board<TileKind>.fitting(d: Dash) = if (d.cycle == null) remove(TileKind.CYCLE) else this

private fun openTile(k: TileKind, d: Dash, acts: Acts) = when (k) {
    TileKind.KCAL, TileKind.WEEK -> acts.open("week"); TileKind.PROTEIN -> acts.classic("protein"); TileKind.WATER -> acts.waterInfo(); TileKind.SLEEP -> acts.open("sleep")
    TileKind.STEPS -> acts.stepsInfo(); TileKind.WEIGHT -> acts.open("weight"); TileKind.SPORT -> acts.open("sport"); TileKind.RECOVERY -> acts.classic("recovery"); TileKind.FASTING -> acts.classic("fasting")
    TileKind.GOAL -> acts.classic("trend"); TileKind.COACH -> acts.open("coach"); TileKind.COSTS -> acts.tab(3, "ai"); TileKind.PHOTOS -> acts.classic("photos"); TileKind.FRIDGE -> acts.fridge()
    TileKind.MEALS -> acts.open("day:${d.today}"); TileKind.TRAININGS -> acts.open("trainings"); TileKind.MOOD -> acts.open("mood"); TileKind.CYCLE -> acts.open("cycle")
}

private fun head(k: TileKind, d: Dash): Pair<String, String> = when (k) {
    TileKind.KCAL -> d.leftBig to d.leftWord
    TileKind.PROTEIN -> if (d.simple) (if (d.proteinShare >= .95f) "genug" else "noch offen") to "" else "${n0(d.protein)} g" to "von ${d.proteinGoal} g"
    TileKind.WATER -> liters(d.waterMl) to "von ${liters(d.waterGoal)}"
    TileKind.SLEEP -> (d.sleepMin?.let { "${hm(it.toInt())} h" } ?: "–") to (d.sleepVs?.first ?: "letzte Nacht")
    TileKind.STEPS -> n0(d.steps.toDouble()) to "von ${n0(d.stepGoal.toDouble())}"
    TileKind.WEIGHT -> (d.kg?.let { "${n1(it)} kg" } ?: "–") to (if (d.targetKg > 0) "Ziel ${kgText(d.targetKg)} kg" else "")
    TileKind.SPORT -> "${n0(d.sportWeek().sum())} min" to "in 7 Tagen"
    TileKind.RECOVERY -> (d.recovery ?: "–") to (d.recoveryHint ?: "braucht Schlafdaten")
    TileKind.FASTING -> (d.fasting?.clock?.let { "$it h" } ?: "Fasten") to (d.fasting?.let { "von ${it.goalHours} h" } ?: "Timer öffnen")
    TileKind.GOAL -> (d.trend?.forecast?.let { dayMonth(it) } ?: "offen") to (d.remaining?.let { "noch ${kgText(it)} kg" } ?: "Prognose")
    TileKind.COACH -> "Frag mich" to "kennt deine Werte"
    TileKind.COSTS -> (d.costs?.let { String.format(java.util.Locale.GERMANY, "%.2f $", it.monthUsd) } ?: "–") to "diesen Monat"
    TileKind.PHOTOS -> "${d.photos}" to (if (d.photos == 1) "Foto" else "Fotos")
    TileKind.FRIDGE -> "Was geht?" to "Foto vom Kühlschrank"
    TileKind.MEALS -> (if (d.simple) "${d.foods.size} Einträge" else n0(d.eaten)) to (if (d.simple) "heute" else "kcal gegessen")
    TileKind.TRAININGS -> "${d.allSport.size}" to "in 12 Wochen"
    TileKind.MOOD -> d.moodToday.ifEmpty { "offen" } to d.moodSub
    TileKind.CYCLE -> (d.cycle?.dayText ?: "aus") to (d.cycle?.nextText ?: "")
    TileKind.WEEK -> (if (d.simple) "Woche" else d.avgOf { d.eatenOn(it) }?.let { n0(it) } ?: "–") to (if (d.simple) "ansehen" else "kcal im Schnitt")
}

@Composable
private fun TileBody(t: Tile<TileKind>, d: Dash, acts: Acts) {
    val (value, sub) = head(t.kind, d)
    val tall = t.h == 2; val wide = t.w == 2
    Box(Modifier.fillMaxSize().tile(t.kind.color, 30, t.kind.label) { openTile(t.kind, d, acts) }) {
        // Große Kacheln mit Zeilen statt einer Zahl
        if (tall && wide && t.kind == TileKind.TRAININGS && d.allSport.isNotEmpty()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                G(t.kind.icon, "Letzte Trainings"); Box(Modifier.weight(1f))
                d.allSport.take(3).forEach { w -> Row(Modifier.fillMaxWidth().height(46.dp).tile(Color.Transparent, 10, w.type) { acts.session(w) }, verticalAlignment = Alignment.CenterVertically) {
                    Ic(workoutIcon(w.type), 27); Column(Modifier.weight(1f).padding(start = 11.dp)) { T(w.type, 16.5, weight = FontWeight.Bold, lines = 1); T(w.facts(), 14, weight = FontWeight.Medium, lines = 1) }; T(dayShort(w.start.toLocalDate(), d.today), 14.5, lines = 1)
                } }
            }
            return@Box
        }
        if (tall && wide && t.kind == TileKind.MEALS) {
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row { Box(Modifier.weight(1f)) { G(t.kind.icon, "Mahlzeiten") }; T(d.kcal(d.eaten), 16, lines = 1) }; Box(Modifier.weight(1f))
                listOf(1, 2, 3, 4).chunked(2).forEach { two -> Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { two.forEach { m ->
                    val l = d.foods.filter { it.mealType == m || (m == 4 && it.mealType == 0) }
                    Column(Modifier.weight(1f).height(64.dp).tile(Color.White.copy(alpha = .7f), 20, if (l.isEmpty()) "${mealShort(m)} eintragen" else mealShort(m)) { if (l.isEmpty()) acts.eat(m) else acts.open("day:${d.today}") }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        T(mealShort(m), 14, weight = FontWeight.Medium, lines = 1); T(if (l.isEmpty()) "+" else if (d.simple) "✓" else "${n0(l.sumOf { it.kcal })} kcal", 18, weight = FontWeight.Bold, lines = 1)
                    }
                } } }
            }
            return@Box
        }
        if (t.kind == TileKind.WATER) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight((d.waterMl / d.waterGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)).background(Water))
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            G(t.kind.icon, if (t.kind == TileKind.KCAL && !d.simple) d.leftWord.removePrefix("kcal ").replaceFirstChar { it.uppercase() }.let { if (it == "Frei") "Noch frei" else it } else if (t.kind == TileKind.KCAL) "Dein Tag" else if (t.kind == TileKind.SPORT && !tall && !wide) "Sport, 7 Tage" else t.kind.label)
            Big(value, if (t.kind == TileKind.KCAL && wide && tall) 72 else 33, weight = FontWeight.Bold, tight = -0.05)
            if (sub.isNotEmpty() && t.kind != TileKind.KCAL && (tall || wide)) T(sub, 15, weight = FontWeight.Medium, lines = 1)
            if (tall) {
                Box(Modifier.weight(1f))
                when (t.kind) {
                    TileKind.KCAL -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (wide) d.foods.sortedBy { it.time }.takeLast(3).forEach { f -> Box(Modifier.size(54.dp).tile(Color.White, 18, f.name) { acts.editFood(f) }, contentAlignment = Alignment.Center) { Dish(f.name, 44) } }
                        val meal = HealthConnectManager.guessMealType(d.now.hour)
                        Row(Modifier.weight(1f).height(54.dp).tile(Ink, 22, "Essen eintragen") { acts.eat(meal) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.Add, 26, Color.White); T(mealShort(meal), 18, Color.White, modifier = Modifier.padding(start = 6.dp), lines = 1) }
                    }
                    TileKind.PROTEIN -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        val full = (d.proteinShare * 15).roundToInt()
                        repeat(3) { r -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { repeat(5) { c -> Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(9.dp)).background(if (r * 5 + c < full) Ink else Ink.copy(alpha = .13f))) } } }
                    }
                    TileKind.WATER -> Row(verticalAlignment = Alignment.CenterVertically) { T("+ 0,25 l", 16, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Add, "250 ml Wasser dazu", 44, 22, Ink, Color.White) { acts.water(250) } }
                    TileKind.WEIGHT -> Heights(d.weights.takeLast(8).map { it.second }, true)
                    TileKind.SPORT -> Heights(d.sportWeek(), false)
                    TileKind.SLEEP -> Heights(d.last7.map { d.sleepOn(it)?.toDouble() ?: 0.0 }, false)
                    TileKind.WEEK -> Heights(d.last7.map { d.eatenOn(it) }, false)
                    TileKind.STEPS -> Meter((d.steps / d.stepGoal.coerceAtLeast(1).toFloat()))
                    TileKind.MOOD -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { d.last7.takeLast(if (wide) 7 else 3).forEach { x -> d.mind.on(x).mood.let { m -> if (m != null) Face(m, 38) else Box(Modifier.size(38.dp).clip(CircleShape).background(Ink.copy(alpha = .13f))) } } }
                    TileKind.CYCLE -> d.cycle?.day?.let { Meter(it / d.cycle.length.toFloat()) }
                    TileKind.FASTING -> d.fasting?.let { Meter(it.progress) }
                    TileKind.COSTS -> d.costs?.let { Meter(it.monthShare.toFloat()) }
                    TileKind.GOAL -> d.achieved?.let { a -> Meter((a / (a + (d.remaining ?: 0.0)).coerceAtLeast(.1)).toFloat()) }
                    else -> Box(Modifier.align(Alignment.End)) { Ic(t.kind.icon, 64, Ink.copy(alpha = .16f)) }
                }
            }
        }
        if (t.kind == TileKind.KCAL && !tall) Box(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)) { IconBox(Icons.Rounded.Add, "Essen eintragen", 46, 23, Ink, Color.White) { acts.eat(HealthConnectManager.guessMealType(d.now.hour)) } }
        if (t.kind == TileKind.WATER && !tall) Box(Modifier.align(Alignment.BottomEnd).padding(10.dp)) { IconBox(Icons.Rounded.Add, "250 ml Wasser dazu", 40, 20, Ink, Color.White) { acts.water(250) } }
    }
}

@Composable
private fun Meter(share: Float) = Box(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(Ink.copy(alpha = .13f))) { Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0f, 1f)).clip(CircleShape).background(Ink)) }

/** Kleine Balken ohne Beschriftung; [zoom]: vom kleinsten zum größten Wert (Gewicht), sonst ab null. */
@Composable
private fun Heights(v: List<Double>, zoom: Boolean) {
    if (v.size < 2) return
    val lo = if (zoom) v.min() else 0.0; val span = (v.max() - lo).coerceAtLeast(0.1)
    Row(Modifier.fillMaxWidth().height(70.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        v.forEachIndexed { i, x -> Box(Modifier.weight(1f).height((16 + 54 * (x - lo) / span).dp).clip(CircleShape).background(if (i == v.lastIndex) Ink else Ink.copy(alpha = .27f))) }
    }
}

// ---------- Umbauen ----------

@Composable
private fun BsEdit(d: Dash, acts: Acts) {
    val board = remember(d.board, d.cycle != null) { Board.fromText(d.board).fitting(d) }
    val now by rememberUpdatedState(board); val save by rememberUpdatedState(acts.board)
    val unit = 70
    var held by remember { mutableStateOf<TileKind?>(null) }
    var pos by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf<TileKind?>(null) }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { T("Umbauen", 29, weight = FontWeight.Bold); T("Ziehen zum Verschieben, antippen für die Größe", 14.5, weight = FontWeight.Medium, lines = 2) }
            Box(Modifier.height(46.dp).tile(Ink, 23, "Fertig", acts.back).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { T("Fertig", 17, Color.White) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().height((board.rows * (unit + GAP) + 10).dp)) {
                val dens = LocalDensity.current
                val col = (maxWidth - GAP.dp) / 2
                val stepX = with(dens) { (col + GAP.dp).toPx() }; val stepY = with(dens) { (unit + GAP).dp.toPx() }
                val spots = board.spots()
                spots.forEach { s -> key(s.tile.kind) {
                    val k = s.tile.kind
                    val home = IntOffset((stepX * s.col).roundToInt(), (stepY * s.row).roundToInt())
                    val rest by animateIntOffsetAsState(home, label = "Platz")
                    val on = held == k
                    val w = if (s.tile.w == 2) maxWidth else col; val h = (unit * s.tile.h + GAP * (s.tile.h - 1)).dp
                    val size = with(dens) { Offset(w.toPx(), h.toPx()) }
                    val here by rememberUpdatedState(home); val dim by rememberUpdatedState(size)
                    Box(
                        Modifier.zIndex(if (on) 2f else 0f).offset { if (on) IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) else rest }.size(w, h).rotate(if (on) 3f else if (s.row % 2 == 0) -.6f else .8f)
                            .pointerInput(k) {
                                detectDragGestures(
                                    onDragStart = { held = k; active = k; pos = Offset(here.x.toFloat(), here.y.toFloat()) },
                                    onDragEnd = { held = null }, onDragCancel = { held = null },
                                ) { ch, by ->
                                    ch.consume(); pos += by
                                    // liegt die Mitte über einer anderen Kachel, rückt die gezogene an deren Platz
                                    val c = pos + dim / 2f
                                    val x = (c.x / stepX).toInt().coerceIn(0, 1); val y = (c.y / stepY).toInt().coerceAtLeast(0)
                                    now.spots().firstOrNull { it.tile.kind != k && x in it.col until it.col + it.tile.w && y in it.row until it.row + it.tile.h }?.let { save(now.move(k, it.tile.kind).toText()) }
                                }
                            },
                    ) {
                        Column(Modifier.fillMaxSize().tile(k.color, 28, "${k.label} auswählen") { active = if (active == k) null else k }.then(if (on || active == k) Modifier.border(4.dp, Ink, RoundedCornerShape(28.dp)) else Modifier).padding(horizontal = 15.dp, vertical = 9.dp)) {
                            G(k.icon, k.label); Big(head(k, d).first, 27, weight = FontWeight.Bold)
                        }
                        IconBox(Icons.Rounded.Remove, "${k.label} entfernen", 34, 17, Ink, Color.White, 21, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp)) { save(now.remove(k).toText()) }
                        if (active == k) Box(Modifier.align(Alignment.BottomEnd).offset(8.dp, 8.dp).size(46.dp).tile(Orange, 23, "Größe ändern") { save(now.resize(k).toText()) }.border(4.dp, Ink, CircleShape), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.OpenInFull, 21, label = "Größe ändern") }
                    }
                } }
            }
        }
        val rest = TileKind.entries.filter { k -> board.tiles.none { it.kind == k } && !(d.teen && k == TileKind.FASTING) && !(d.cycle == null && k == TileKind.CYCLE) }
        if (rest.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)).background(Color.White).heightIn(max = 330.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("Noch mehr Kacheln", 20, weight = FontWeight.Bold)
            rest.chunked(2).forEach { two -> RowOf {
                two.forEach { k -> Row(Modifier.weight(1f).height(62.dp).tile(k.color, 24, "${k.label} dazuholen") { save(now.add(k).toText()); active = k }.padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) { Ic(k.icon, 26); T(k.label, 16.5, modifier = Modifier.weight(1f).padding(start = 8.dp), lines = 1); Ic(Icons.Rounded.AddCircle, 26) } }
                if (two.size == 1) Box(Modifier.weight(1f))
            } }
            T("Grundstellung", 15.5, modifier = Modifier.tile(Bg, 18, "Grundstellung") { save("") }.padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
}

// ---------- Essen ----------

@Composable
private fun BsFood(d: Dash, acts: Acts) {
    var find by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    var sel by rememberSaveable { mutableIntStateOf(-1) }
    val items = d.basket.items
    val send = { if (q.isNotBlank()) { acts.search(q); q = ""; find = false } }
    Page(Bg, pad = 12, gap = 10, bottom = { if (items.isNotEmpty()) Main("Eintragen", onClick = acts.saveBasket) }) {
        C(Orange) {
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f).tile(Color.Transparent, 12, "Mahlzeit und Uhrzeit ändern", acts.basketDetails).padding(vertical = 6.dp)) { G(Icons.Rounded.Restaurant, HealthConnectManager.mealName(d.meal)) }; IconBox(Icons.Rounded.Close, "Schließen", 40, 20, Color.Transparent, Ink, 28, onClick = acts.back) }
            if (d.simple) Hero(if (items.isEmpty()) "leer" else "${items.size}", "", if (items.isEmpty()) "tippe an, was es gab" else d.basket.countText)
            else Hero(n0(d.basket.kcal), "", "${n0(d.basket.proteinG)} g Eiweiß\n" + (d.left - d.basket.kcal).let { if (it >= 0) "${n0(it)} kcal bleiben" else "${n0(-it)} kcal über Plan" })
        }
        if (find) Row(Modifier.fillMaxWidth().height(60.dp).tile(Color.White, 30).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, "Lachs 150, Kartoffeln 250", Ink, Ink.copy(alpha = .6f), 18, Modifier.weight(1f), onDone = send); IconBox(Icons.AutoMirrored.Rounded.Send, "Dazulegen", 44, 22, Ink, Color.White, 24, onClick = send)
        }
        val i = if (sel in items.indices) sel else items.lastIndex
        if (i >= 0) {
            val a = remember(items[i]) { Amounts(items[i].food) }
            Row(Modifier.fillMaxWidth().tile(Color.White, 30).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBox(Icons.Rounded.Remove, "Weniger", 48, 24, Ink, Color.White) { if (a.count - a.step > 0) acts.basket(d.basket.replace(i, a.with(a.count - a.step))) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { T(a.base, 16.5, lines = 1); T(a.text, 22, weight = FontWeight.Bold, lines = 1) }
                IconBox(Icons.Rounded.Add, "Mehr", 48, 24, Ink, Color.White) { acts.basket(d.basket.replace(i, a.with(a.count + a.step))) }
            }
        }
        val pool = if (q.isBlank()) d.often else (d.often + d.dishes).distinctBy { it.key }.known(q)
        val cells: List<Pair<Int, FoodTemplate>> = items.mapIndexed { n, it -> n to it.food } + pool.filter { it.key !in d.basket.keys }.take(if (items.size > 4) 6 else 11 - items.size).map { -1 to it }
        val rows = buildList { if (cells.isNotEmpty()) { add(cells.take(2)); addAll(cells.drop(2).chunked(3)) } }
        rows.forEachIndexed { r, row -> RowOf {
            row.forEachIndexed { c, (n, t) ->
                val on = n >= 0; val wide = r == 0 && c == 0
                Box(Modifier.weight(if (wide) 2.07f else 1f).height(122.dp).tile(if (on) Yellow else Color.White, 28, if (on) "${t.name}: Menge ändern" else "${t.name} dazulegen") { if (on) sel = n else { acts.basket(d.basket.add(listOf(BasketItem(t)), d.meal)); sel = items.size } }.then(if (on && n == i) Modifier.border(3.dp, Ink, RoundedCornerShape(28.dp)) else Modifier)) {
                    val x = remember(t) { Amounts(t) }
                    val label = @Composable { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) { T(x.base, 15.5, lines = if (on || wide) 2 else 1, align = TextAlign.Center, line = 18); T(if (on || d.simple) x.text else d.kcal(t.kcal), 14, weight = FontWeight.Medium, lines = 1) } }
                    if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) { Dish(t.name, 92); Box(Modifier.weight(1f, false)) { label() } }
                    else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Dish(t.name, 60); label() }
                    if (on) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(34.dp).tile(Ink, 17, "${x.base} entfernen") { acts.basket(d.basket.removeAt(n)); sel = -1 }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Check, 20, Color.White, label = "gewählt, tippen zum Entfernen") }
                }
            }
            val empty = if (r == 0) 2 - row.size else 3 - row.size
            repeat(empty) { Box(Modifier.weight(1f)) }
        } }
        RowOf(8) {
            listOf(Triple(Icons.Rounded.Mic, "Sagen", acts.speak) to Lilac, Triple(Icons.Rounded.PhotoCamera, "Foto", acts.camera) to Green, Triple(Icons.Rounded.QrCodeScanner, "Scan", acts.scan) to Blue, Triple(Icons.Rounded.Search, "Suchen", { find = !find }) to Pink).forEach { (x, c) ->
                Column(Modifier.weight(1f).height(72.dp).tile(c, 26, x.second, x.third), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Ic(x.first, 27); T(x.second, 14.5, lines = 1) }
            }
        }
        RowOf(8) { listOf("Rezepte" to acts.recipes, "Alle Gerichte" to acts.allDishes).forEach { (t, a) -> Box(Modifier.weight(1f).height(46.dp).tile(Color.White, 23, t, a), contentAlignment = Alignment.Center) { T(t, 15.5, lines = 1) } } }
        MoreWays(TILE_SKIN, d, acts)
    }
}

// ---------- Gewicht ----------

@Composable
private fun BsWeight(d: Dash, acts: Acts) {
    val last = d.kg
    var kg by rememberSaveable(last) { mutableDoubleStateOf(last ?: d.startKg.takeIf { it > 0 } ?: 80.0) }
    fun step(by: Double) { kg = ((kg + by) * 10).roundToInt() / 10.0 }
    Page(Bg, pad = 12, gap = 10, bottom = { Main("Eintragen") { acts.addWeight(kg); acts.back() } }) {
        Hd("Gewicht", acts.back)
        Row(Modifier.fillMaxWidth().tile(Pink, 30).padding(horizontal = 15.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBox(Icons.Rounded.Remove, "100 g weniger", 62, 31, Ink, Color.White, 34) { step(-0.1) }
            Column(Modifier.weight(1f).tile(Color.Transparent, 20, "Zahl eintippen", acts.weightInfo), horizontalAlignment = Alignment.CenterHorizontally) { Big(n1(kg), 76, weight = FontWeight.Bold, tight = -0.05, align = TextAlign.Center); T(last?.let { "kg, zuletzt ${n1(it)}" } ?: "kg, noch nie gewogen", 17, lines = 1) }
            IconBox(Icons.Rounded.Add, "100 g mehr", 62, 31, Ink, Color.White, 34) { step(0.1) }
        }
        if (d.weights.size > 1) C(Color.White, label = "Trend ansehen", onClick = { acts.classic("trend") }) {
            G(if (d.gain) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown, "Seit ${dayMonth(d.weights.first().first)}")
            WeightPath(d, Ink, Pink, Color(0xFF8A84A0), Orange, Modifier.padding(top = 8.dp).fillMaxWidth().height(170.dp), 5.dp)
        }
        RowOf {
            Stat(Yellow, Icons.Rounded.Flag, if (d.targetKg > 0) "Ziel ${kgText(d.targetKg)} kg" else "Ziel", d.trend?.forecast?.let { dayMonth(it) } ?: "offen", d.remaining?.let { "noch ${kgText(it)} kg" } ?: "keine Prognose") { acts.classic("trend") }
            Stat(Green, Icons.Rounded.Celebration, "Geschafft", d.achieved?.let { "${kgText(it)} kg" } ?: "–", if (d.achieved != null && d.remaining != null) "von ${kgText(d.achieved!! + d.remaining!!)} kg" else "seit dem Start") { acts.classic("trend") }
        }
        if (d.girths.isNotEmpty()) RowOf { d.girths.forEach { (t, v) -> Column(Modifier.weight(1f).tile(Lilac, 26, "Umfang") { acts.tab(2, null) }.padding(horizontal = 14.dp, vertical = 12.dp)) { T(t, 15.5); Big("${signed(v).removeSuffix(",0")} cm", 25, weight = FontWeight.Bold) } } }
        else C(Lilac, label = "Körper und Fotos", onClick = { acts.tab(2, null) }) { T("Umfang messen und Fotos ansehen", 16.5) }
    }
}

// ---------- Schlaf ----------

@Composable
private fun BsSleep(d: Dash, acts: Acts) {
    val n = d.sleep?.night
    Page(Bg, pad = 12, gap = 10, bottom = { Main(if (d.bedReminder) "Erinnerung um ${d.reminderAt} ist an" else "Erinnere mich um ${d.reminderAt}", Icons.Rounded.Alarm) { acts.bedReminder(!d.bedReminder) } }) {
        Hd("Schlaf", acts.back)
        C(Lilac, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) { G(Icons.Rounded.Bedtime, "Letzte Nacht"); Hero(d.sleepMin?.let { hm(it.toInt()) } ?: "–", "", listOfNotNull(n?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" }, d.sleepVs?.first?.replace("deinem ", "")).joinToString("\n")) }
        if (n != null && n.hasStages) C(Color.White, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) {
            val cols = listOf(Orange, Water, Color(0xFFD9CFFA), Color(0xFF5B3FD6))
            Hypno(n.stages, cols, Modifier.fillMaxWidth().height(108.dp))
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { StageSum.of(n).forEachIndexed { i, (t, m) -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(cols[listOf(3, 1, 2)[i]])); T("$t ${hm(m)}", 15.5, modifier = Modifier.padding(start = 6.dp)) } } }
        }
        C(Blue, label = "Schlafanalyse", onClick = { acts.classic("sleep") }) {
            G(Icons.Rounded.CalendarViewWeek, "7 Nächte, Ziel ${kgText(d.sleepGoalH.toDouble())} h"); Box(Modifier.height(10.dp))
            Bars(d.last7.map { d.sleepOn(it)?.div(60.0) }, d.last7.map { it.short }, 104, Ink.copy(alpha = .19f), Ink, 6, radius = 12, goal = d.sleepGoalH.toDouble(), goalColor = Ink, labelSize = 14)
        }
        RowOf {
            Stat(Yellow, Icons.Rounded.Favorite, "Erholung", d.recovery ?: "–", d.recoveryHint ?: "braucht Schlafdaten") { acts.classic("recovery") }
            Stat(Green, Icons.Rounded.MonitorHeart, "Ruhepuls", n?.restingHr?.toString() ?: "–", n?.restingHr?.let { r -> d.sleep?.hrBaseline?.let { b -> if (kotlin.math.abs(r - b) < 2.5) "wie sonst" else "sonst ${n0(b)}" } } ?: "in der Nacht") { acts.classic("sleep") }
        }
        RecentNights(TILE_SKIN, d, acts)
    }
}

// ---------- Sport ----------

@Composable
private fun BsSport(d: Dash, acts: Acts) = Page(Bg, pad = 12, gap = 10, bottom = { Main("Training eintragen") { acts.addSport(null, null) } }) {
    val w = d.lastTraining; val wk = d.sportWeek()
    Hd("Sport", acts.back)
    C(Green, label = "Training im Einzelnen", onClick = w?.let { { acts.session(it) } }) {
        G(w?.let { workoutIcon(it.type) } ?: Icons.AutoMirrored.Rounded.DirectionsRun, w?.let { "${it.type}, ${d.trainingWhen()}" } ?: "Noch kein Training")
        Hero("${w?.minutes ?: 0}", "min", listOfNotNull(w?.distanceKm?.let { "${n1(it)} km" }, w?.kcal?.let { "$it kcal" }).joinToString("\n"))
    }
    val z = w?.let { d.zoneMinutes(it) }.orEmpty()
    if (w != null && z.isNotEmpty()) C(Color.White, label = "Training im Einzelnen", onClick = { acts.session(w) }) {
        G(Icons.Rounded.MonitorHeart, "So hart war es")
        Row(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(16.dp)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(Color(0xFFD8F5E4), Color(0xFFA9E8C4), Yellow, Orange, Color(0xFFD92F4B)).forEachIndexed { i, c -> if (z[i] > 0) Box(Modifier.weight(z[i].toFloat()).fillMaxHeight().background(c)) }
        }
        Row(Modifier.fillMaxWidth()) { listOf("locker" to z[0] + z[1], "zügig" to z[2], "hart" to z[3] + z[4]).forEach { (t, m) -> T("$t\n$m min", 15.5, modifier = Modifier.weight(1f), align = TextAlign.Center) } }
    }
    C(Blue, label = "Sportanalyse", onClick = { acts.classic("sport") }) {
        G(Icons.Rounded.CalendarViewWeek, "${n0(wk.sum())} min in 7 Tagen"); Box(Modifier.height(4.dp))
        Bars(wk, d.last7.map { it.short }, 78, Ink.copy(alpha = .19f), Ink, 6, radius = 12, top = wk.map { if (it > 0) n0(it) else "" }, labelSize = 15)
    }
    d.nextSport()?.let { C(Color.White) { G(Icons.Rounded.Event, it) } }
    RecentSport(TILE_SKIN, d, acts, skipLast = true)
    T("Schnell eintragen", 17, modifier = Modifier.padding(start = 6.dp))
    RowOf(8) { d.recentSports.take(4).forEachIndexed { i, s ->
        Column(Modifier.weight(1f).tile(listOf(Yellow, Blue, Pink, Lilac)[i], 26, "${s.name} eintragen") { acts.addSport(s, null) }.padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Ic(sportIcon(s.key), 34); T(s.name, 14, lines = 1) }
    } }
}

// ---------- Coach ----------

@Composable
private fun BsCoach(d: Dash, acts: Acts) {
    var q by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank()) { acts.ask(q); q = "" } }
    val a = d.lastAnswer(); val tip = d.planTip()
    Page(Bg, pad = 12, gap = 10, bottom = {
        Row(Modifier.fillMaxWidth().height(70.dp).tile(Ink, 32).padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, "Frag etwas", Color.White, Color.White.copy(alpha = .75f), 18, Modifier.weight(1f), onDone = send); IconBox(Icons.AutoMirrored.Rounded.Send, "Fragen", 48, 24, Color.Transparent, Color.White, 27, onClick = send)
        }
    }) {
        Hd("Coach", acts.back)
        val question = if (d.coachBusy) d.coach.lastOrNull { it.fromUser }?.text else a?.first
        question?.let { T(it, 18, Color.White, FontWeight.Medium, Modifier.align(Alignment.End).widthIn(max = 300.dp).tile(Ink, 28).padding(horizontal = 18.dp, vertical = 14.dp)) }
        if (d.coachBusy) C(Yellow) { T("Ich überlege …", 30, weight = FontWeight.Bold) }
        else if (a != null) C(Yellow, label = "Ganze Antwort mit Quellen", onClick = { acts.classic("coach") }) {
            val v = remember(a.second) { CoachView(a.second) }
            if (v.head.isNotEmpty()) T(v.head, if (v.head.length <= 18) 44 else 27, weight = FontWeight.Bold, line = if (v.head.length <= 18) 46 else 31)
            if (v.body.isNotEmpty()) T(v.body, 18, weight = FontWeight.Medium, line = 24.5, modifier = Modifier.padding(top = 7.dp))
            v.lines.forEach { T("· $it", 16.5, weight = FontWeight.Medium, line = 22.5, modifier = Modifier.padding(top = 6.dp)) }
        } else {
            C(Yellow) { T("Was willst du wissen?", 38, weight = FontWeight.Bold, line = 40) }
            d.starters.take(4).forEach { s -> C(Color.White, label = s, onClick = { acts.ask(s) }) { T(s, 17.5) } }
        }
        T("Dein Stand heute", 17, modifier = Modifier.padding(start = 6.dp))
        RowOf {
            listOf(Triple(Icons.Rounded.Bedtime, d.sleepMin?.let { "${hm(it.toInt())} h" } ?: "–", "Schlaf") to Lilac, Triple(Icons.Rounded.MonitorHeart, d.recovery ?: "–", "Erholung") to Pink, Triple(Icons.AutoMirrored.Rounded.DirectionsRun, "${d.minutesOn(d.today)} min", "Sport") to Green).forEachIndexed { i, (x, c) ->
                Column(Modifier.weight(1f).tile(c, 28, x.third) { if (i == 1) acts.classic("recovery") else acts.open(if (i == 0) "sleep" else "sport") }.padding(horizontal = 14.dp, vertical = 13.dp)) { Ic(x.first, 27); Big(x.second, 25, weight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp)); T(x.third, 15.5, weight = FontWeight.Medium) }
            }
        }
        if (tip != null) Offer(Icons.Rounded.Event, "${dayName(tip.to, d.today)}, ${clock(tip.plan.sport(tip.to)?.at ?: 0)}", "Krafttraining", tip.why, "Einplanen") { acts.plan(tip.plan) }
        else d.nextSport()?.let { C(Color.White) { G(Icons.Rounded.Event, it) } }
        d.ideas.firstOrNull()?.let { s -> Offer(Icons.Rounded.Restaurant, "Passt heute noch", s.template.name, listOf(d.kcal(s.template.kcal), if (d.simple) "" else "${n0(s.template.proteinG)} g Eiweiß").filter { it.isNotEmpty() }.joinToString(", "), "Dazulegen") { val m = HealthConnectManager.guessMealType(d.now.hour); acts.basket(d.basket.add(listOf(BasketItem(s.template)), m)); acts.eat(m) } }
    }
}

@Composable
private fun Offer(icon: ImageVector, top: String, title: String, sub: String, label: String, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().tile(Color.White, 30).padding(horizontal = 17.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { G(icon, top); T(title, 25, weight = FontWeight.Bold, lines = 2); T(sub, 15.5, weight = FontWeight.Medium) }
    IconBox(Icons.Rounded.Add, label, 60, 30, Ink, Color.White, 34, onClick = onClick)
}

// ---------- Woche ----------

@Composable
private fun BsWeek(d: Dash, acts: Acts) = Page(Bg, pad = 12, gap = 10, bottom = { Main("Frühere Wochen") { acts.tab(1, null) } }) {
    Hd("Deine Woche", acts.back)
    val v = d.last7.map { d.eatenOn(it) }
    C(Orange) {
        G(Icons.Rounded.Restaurant, if (d.simple) "Tage mit Einträgen" else "kcal pro Tag")
        Bars(v.map { if (d.simple) (if (it > 0) 1.0 else 0.0) else it }, d.last7.map { it.short }, 134, Color.White.copy(alpha = .56f), Ink, 6, radius = 13, top = if (d.simple) null else v.map { if (it > 0) n1(it / 1000) else "" }, labelSize = 15) { acts.dayInfo(d.last7[it]) }
        if (!d.simple) d.avgOf { d.eatenOn(it) }?.let { T("Im Schnitt ${n0(it)}, in Tausend angezeigt", 16, modifier = Modifier.padding(top = 2.dp)) }
    }
    RowOf {
        Stat(Pink, Icons.Rounded.MonitorWeight, "Gewicht", d.week?.weightChange?.let { "${signed(it)} kg" } ?: "–", "gegen die Vorwoche") { acts.open("weight") }
        Stat(Yellow, Icons.Rounded.EggAlt, "Eiweiß", if (d.simple) "ansehen" else d.avgOf { d.proteinOn(it) }?.let { "${n0(it)} g" } ?: "–", if (d.simple) "" else "im Schnitt") { acts.classic("protein") }
    }
    RowOf {
        Stat(Lilac, Icons.Rounded.Bedtime, "Schlaf", d.avgSleep()?.let { "${hm(it)} h" } ?: "–", "im Schnitt") { acts.open("sleep") }
        val units = d.trainings.count { it.start.toLocalDate() in d.last7 }
        Stat(Green, Icons.AutoMirrored.Rounded.DirectionsRun, "Sport", "${n0(d.sportWeek().sum())} min", if (units == 1) "1 Einheit" else "$units Einheiten") { acts.open("sport") }
    }
    d.week?.let { w -> C(Color.White, label = "Wochenbericht", onClick = { acts.classic("week") }) { G(Icons.Rounded.ThumbUp, "Das lief gut"); T(w.praise, 17.5, weight = FontWeight.Medium, line = 23.5, modifier = Modifier.padding(top = 5.dp)) } }
}
