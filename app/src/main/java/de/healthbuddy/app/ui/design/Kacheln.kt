package de.healthbuddy.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.analysis.SleepNight
import de.healthbuddy.app.analysis.SleepStage
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Protein
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.Planner
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private val Ink: Color @Composable get() = LocalRad.current.ink
private val Dim: Color @Composable get() = LocalRad.current.ink.copy(alpha = .72f)
private val Phase = listOf(Color(0xFF4A2FC0), Sky, Color(0xFFEFEAFF), Apricot)
/** Auf weißem Grund trägt der Balken die Farbe, auf farbigem ist er hell. */
private fun onTile(c: Color, bar: Color) = if (c == Color.White) bar else Color.White.copy(alpha = .62f)
private fun Dash.kcalSteps(v: Double) = if (v > 0 && !simple) n1(v / 1000) else ""

private class Meal(val type: Int, val name: String, val foods: List<FoodEntry>) { val kcal get() = foods.sumOf { it.kcal }; val protein get() = foods.sumOf { it.proteinG } }
private val Dash.meals: List<Meal> get() = listOf(1 to "Früh", 2 to "Mittag", 3 to "Abend", 4 to "Snacks").map { (m, n) -> Meal(m, n, foods.filter { it.mealType == m || (m == 4 && it.mealType == 0) }) }

/**
 * Inhalt einer Kachel; [go] dreht das Rad zu einem anderen Bereich. Klein zeigt nur das Wichtigste,
 * hoch und breit legen Einzelheiten dazu, groß zeigt alles. [c]: Farbe der Kachel.
 */
@Composable
internal fun BrickBody(t: Tile<Brick>, at: Area, d: Dash, acts: Acts, c: Color = t.kind.color, go: (Area) -> Unit) {
    val k = t.kind; val tall = t.h > 1; val wide = t.w == 2; val large = tall && wide; val flat = wide && !tall
    val ic = k.icon; val big = if (large) 42 else if (tall) 38 else 31
    val meal = HealthConnectManager.guessMealType(d.now.hour)
    when (k) {
        Brick.FREE -> {
            val title = when { d.simple -> "Dein Tag"; d.gain && d.left > 0 -> "Noch bis zum Ziel"; d.left >= 0 -> "Noch frei"; d.gain -> "Über dem Ziel"; else -> "Über Plan" }
            val bonus = if (d.simple) 0.0 else (d.budget - d.kcalGoal).coerceAtLeast(0.0)
            val rows: @Composable ColumnScope.(Int) -> Unit = { n ->
                val open = d.meals.firstOrNull { it.type == meal && it.foods.isEmpty() }
                (d.meals.filter { it.foods.isNotEmpty() }.takeLast(if (open != null) n - 1 else n) + listOfNotNull(open)).forEach { MealRow(it, d, acts, if (flat) 25 else 28, narrow = !wide) }
            }
            Kachel(c, ic, title, d.leftBig, if (d.simple) d.leftWord else d.eatenOf(), big = if (large) 46 else big, onClick = acts.todayInfo, sideW = if (d.simple && flat) 198 else 178,
                side = if (large || (flat && !d.simple)) { { rows(3) } } else if (flat) { { Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        RadGauge(d.proteinShare, if (c == Color.White) Apricot else Ink)
                        T(if (d.proteinShare < .95f) "Eiweiß noch offen" else "genug Eiweiß", 14.5, weight = FontWeight.Medium, lines = 1, modifier = Modifier.padding(top = 5.dp))
                    }
                    Plus("Essen eintragen", Modifier, 46) { acts.eat(meal) }
                } } } else null,
            ) {
                if (tall && !wide) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.SpaceEvenly) { rows(3) }
                if (large) {
                    Filler(); RadGauge(if (d.simple) d.proteinShare else d.eatenShare)
                    Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(if (d.simple) (if (d.proteinShare < .95f) "Eiweiß ist noch offen" else "genug Eiweiß für heute") else if (bonus >= 1) "${n0(bonus)} kcal\ndurch Sport" else "${n0(d.eaten)} kcal\ngegessen", 14.5, weight = FontWeight.Bold, lines = 2, line = 18, modifier = Modifier.weight(1f))
                        TileButton("${mealShort(meal)} eintragen", Icons.Rounded.Add) { acts.eat(meal) }
                    }
                }
            }
        }
        Brick.MEALS -> Kachel(c, ic, k.label, if (tall) "" else if (d.simple) "${d.foods.size}" else n0(d.eaten), if (tall) (if (wide) "" else d.eatenOf()) else if (d.simple) "Einträge" else "von ${n0(d.budget)} kcal", onClick = { acts.open(daysOf(Area.FOOD, d.today)) }, sideW = if (d.simple) 216 else 190,
            labelEnd = if (tall && wide && !d.simple) { { T(d.eatenOf(), 14.5, weight = FontWeight.Medium, lines = 1, line = 19) } } else null, side = if (flat) { {
            if (!d.simple) d.meals.forEach { MealRow(it, d, acts, 19) }
            else Row(Modifier.fillMaxWidth()) { d.meals.forEach { m -> Column(Modifier.weight(1f).tile(Color.Transparent, 10, if (m.foods.isEmpty()) "${m.name} eintragen" else m.name) { if (m.foods.isEmpty()) acts.eat(m.type) else acts.open(daysOf(Area.FOOD, d.today)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                MealSign(m, 40); T(m.name, 13, lines = 1, line = 17, modifier = Modifier.padding(top = 3.dp))
            } } }
        } } else null) {
            if (tall) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) { d.meals.forEach { m ->
                Row(Modifier.fillMaxWidth().height((if (t.h > 2) 60 else if (wide) 37 else 35).tall()).tile(Color.Transparent, 8, if (m.foods.isEmpty()) "${m.name} eintragen" else m.name) { if (m.foods.isEmpty()) acts.eat(m.type) else acts.open(daysOf(Area.FOOD, d.today)) }, verticalAlignment = Alignment.CenterVertically) {
                    val bigFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
                    MealSign(m, if (wide && t.h > 2) 46 else if (wide) 34 else if (bigFont) 23 else 30)
                    if (wide) Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) { T(m.name, 15.5, weight = FontWeight.Bold, lines = 1, line = 18); T(if (m.foods.isEmpty()) "noch offen" else m.foods.joinToString(", ") { it.name }, if (t.h > 2) 14.5 else 13.5, weight = FontWeight.Medium, lines = if (t.h > 2) 2 else 1, line = if (t.h > 2) 18 else 16) }
                    else T(m.name, if (bigFont) 14.5 else 15.5, modifier = Modifier.weight(1f).padding(start = if (bigFont) 5.dp else 8.dp, end = 4.dp), lines = 1)
                    if (m.foods.isNotEmpty() || !d.simple) Column(horizontalAlignment = Alignment.End) { MealKcal(m, d, if (wide) 15.5 else 14.5, if (wide) 9f else 1.15f); if (wide && !d.simple && m.foods.isNotEmpty()) T("${n0(m.protein)} g Eiweiß", 13.5, weight = FontWeight.Medium, lines = 1, line = 16) }
                }
            } }
        }
        Brick.PLANNED -> Planned(t, d, acts, c)
        Brick.PROTEIN -> {
            val each = Protein.mealTarget(d.proteinGoal)
            Kachel(c, ic, k.label, if (d.simple) (if (d.proteinShare >= .95f) "genug" else "noch offen") else "${n0(d.protein)} g", if (d.simple) "für heute" else if (tall) (if (d.proteinLeft >= 1) "noch ${n0(d.proteinLeft)} g${if (wide) " bis ${d.proteinGoal} g" else ""}" else "geschafft") + (if (large) "\n${d.eatenOf()}" else "") else "von ${d.proteinGoal} g", subLines = if (large) 2 else 1,
                big = if (d.simple) 27 else big, bars = if (d.simple || t.w * t.h > 1) emptyList() else d.last7.map { d.proteinOn(it) }, onClick = { acts.classic("protein") }, sideW = if (large) 188 else 196,
                side = if (large) { { d.meals.forEach { m -> Row(Modifier.height(23.tall()), verticalAlignment = Alignment.CenterVertically) {
                    T(m.name, 14.5, lines = 1, modifier = Modifier.width(56.dp)); RadGauge((m.protein / each).toFloat(), if (c == Color.White) Apricot else Ink, Modifier.weight(1f)); if (!d.simple) T("${n0(m.protein)} g", 14.5, weight = FontWeight.Bold, lines = 1, align = TextAlign.End, modifier = Modifier.width(42.dp))
                } } } } else if (flat) { { if (d.simple) RadGauge(d.proteinShare, if (c == Color.White) Apricot else Ink) else WeekBars(d.last7.map { d.proteinOn(it) }, d.last7.map { it.short }, onTile(c, Apricot), d.proteinGoal.toDouble()) } } else null,
            ) {
                if (tall && !wide) {
                    Box(Modifier.height(9.dp)); RadGauge(d.proteinShare, if (c == Color.White) Apricot else Ink)
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { d.meals.take(3).forEach { Row2(it.name, if (it.foods.isEmpty()) "offen" else if (d.simple) (if (it.protein >= each * .8) "gut" else "wenig") else "${n0(it.protein)} g") }; if (!d.simple) T(d.eatenOf(), 14.5, weight = FontWeight.Medium, lines = 1, line = 19) }
                }
                if (large) {
                    Filler()
                    val idea = d.ideas.maxByOrNull { it.template.proteinG }
                    if (idea != null) DishOffer(idea.template, if (d.simple) "bringt Eiweiß" else "bringt ${n0(idea.template.proteinG)} g", c, d, acts)
                    else if (!d.simple) WeekBars(d.last7.map { d.proteinOn(it) }, null, onTile(c, Apricot), d.proteinGoal.toDouble())
                }
            }
        }
        Brick.WATER -> {
            val goal = d.waterGoal.coerceAtLeast(1); val of = ceil(goal / 250.0).toInt().coerceIn(1, 14); val full = (d.waterMl / 250).coerceIn(0, of); val rest = ceil((goal - d.waterMl) / 250.0).toInt()
            val say = if (rest <= 0) "geschafft" else if (rest == 1) "noch 1 Glas" else "noch $rest Gläser"
            val glass: @Composable (Int, Int) -> Unit = { i, s -> Ic(Icons.Rounded.LocalDrink, s, Ink.copy(alpha = if (i < full) 1f else .22f)) }
            Kachel(c, ic, k.label, liters(d.waterMl), if (large) "von ${liters(goal)}, $say" else if (flat) say else if (tall) "" else "von ${liters(goal)}", big = big, onClick = acts.waterInfo, sideW = 206,
                back = if (tall && !wide) { { Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight((d.waterMl / goal.toFloat()).coerceIn(0f, 1f)).background(Sky.copy(alpha = .6f))) } } else null,
                side = if (flat) { { Row(verticalAlignment = Alignment.CenterVertically) {
                    val per = if (of > 10) 7 else if (of > 8) 5 else 4
                    Column(Modifier.weight(1f)) { (0 until of).chunked(per).forEach { r -> Row(Modifier.padding(vertical = 2.dp)) { r.forEach { Box(Modifier.weight(1f)) { glass(it, if (per > 5) 19 else 25) } }; repeat(per - r.size) { Box(Modifier.weight(1f)) } } } }
                    Plus("250 ml Wasser dazu", Modifier.padding(start = 8.dp), 46) { acts.water(250) }
                } } } else null,
                end = if (wide) null else { { Plus("250 ml Wasser dazu", Modifier.align(Alignment.BottomEnd).padding(11.dp)) { acts.water(250) } } },
            ) {
                if (tall && !wide) { Filler(); T(say, 14.5, weight = FontWeight.Bold, lines = 2, line = 18, modifier = Modifier.padding(bottom = 6.dp, end = 46.dp)) }
                if (large) {
                    Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { repeat(of) { Box(Modifier.weight(1f)) { glass(it, if (of > 10) 23 else if (of > 8) 29 else 36) } } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 3.dp)) {
                        TileButton("Glas", Icons.Rounded.Add, modifier = Modifier.weight(1f)) { acts.water(250) }; TileButton("+ 0,5 l", null, Color.White.copy(alpha = .7f), Ink, Modifier.weight(1f)) { acts.water(500) }; TileButton("Zurück", null, Color.White.copy(alpha = .7f), Ink, Modifier.weight(1f)) { acts.water(-250) }
                    }
                }
            }
        }
        Brick.SHOP -> {
            val list = remember(d.plan, d.recipes, d.today) { Planner.shopping(d.plan, d.today, d.recipes) }
            val open = list.filter { it.key !in d.plan.bought }
            val days = (0L..6L).count { n -> d.plan.dinner(d.today.plusDays(n))?.let { !it.done && it.food != null } == true }
            Kachel(c, ic, k.label, if (list.isEmpty()) "leer" else if (open.isEmpty()) "alles da" else "${open.size} offen", if (list.isEmpty()) "Abende planen" else if (days == 0) "auf der Liste" else if (days == 1) "für 1 Abend" else "für $days Abende", onClick = { acts.open("shop") },
                side = if (flat && open.isNotEmpty()) { { open.take(3).forEach { Row2(it.name, it.amount) } } } else null) {
                if (large && open.isNotEmpty()) Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { open.take(8).chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { two.forEach { Row2(it.name, it.amount, Modifier.weight(1f)) }; if (two.size == 1) Box(Modifier.weight(1f)) } } }
                else if (tall && list.isEmpty()) T("Plane deine Abende, dann steht hier, was du dafür brauchst.", 14.5, weight = FontWeight.Medium, lines = 5, line = 18, modifier = Modifier.padding(top = 6.dp))
                else if (tall) Lines(open.take(4).map { it.name to "" })
            }
        }
        Brick.FRIDGE -> Kachel(c, ic, k.label, "Was geht?", if (tall && !wide) "Fotografier, was da ist, ich mache daraus einen Vorschlag." else "Foto machen", big = 25, subLines = if (tall) 5 else 1, onClick = acts.fridge, side = if (flat) { { T("Fotografier, was da ist, ich mache daraus einen Vorschlag.", 14.5, weight = FontWeight.Medium, lines = 4, line = 18) } } else null) {
            if (large) { T("Fotografier, was da ist. Ich schlage dir etwas vor, das zu deinem Tag passt.", 15, weight = FontWeight.Medium, lines = 3, line = 19, modifier = Modifier.padding(top = 4.dp)); Filler(); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TileButton("Foto machen", Icons.Rounded.PhotoCamera, onClick = acts.fridge); TileButton("Rezepte", null, Ink.copy(alpha = .07f), Ink, onClick = acts.recipes) } } else if (tall) Mark(ic)
        }
        Brick.IDEAS -> Kachel(c, ic, k.label, if (tall && d.ideas.isNotEmpty()) "" else if (d.ideas.isEmpty()) "Ideen" else if (d.ideas.size == 1) "1 Idee" else "${d.ideas.size} Ideen", if (tall && d.ideas.isNotEmpty()) "" else if (flat) "passen noch" else d.ideas.firstOrNull()?.template?.name ?: "ansehen", big = 27, onClick = acts.ideas, sideW = 206,
            side = if (flat && d.ideas.isNotEmpty()) { { d.ideas.take(2).forEach { IdeaRow(it.template, d, acts, false) } } } else null) {
            if (tall && d.ideas.isNotEmpty()) Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { d.ideas.take(3).forEach { IdeaRow(it.template, d, acts, wide) } }
            else if (tall) Mark(ic)
        }
        Brick.WEEK -> { val v = d.last7.map { d.eatenOn(it) }; val ok = d.last7.dropLast(1).mapNotNull { d.kcalOk(it) }; val bar = onTile(c, Apricot); val goal = d.kcalGoal.toDouble()
            Kachel(c, ic, k.label, if (d.simple) "${v.count { it > 0 }} Tage" else d.avgOf { d.eatenOn(it) }?.let { n0(it) } ?: "–", if (d.simple) "mit Einträgen" else "kcal im Schnitt", big = if (large) 38 else 31, bars = if (d.simple || t.w * t.h > 1) emptyList() else v, onClick = { acts.classic("week") }, sideW = if (large) 150 else 190,
                side = if (large && ok.isNotEmpty()) { { T("${ok.count { it }} von ${ok.size} Tagen\nim Plan", 14.5, weight = FontWeight.Bold, lines = 2, line = 18, align = TextAlign.End, modifier = Modifier.fillMaxWidth()) } } else if (flat && !d.simple) { { WeekBars(v, d.last7.map { it.short }, bar, goal) } } else if (flat && ok.isNotEmpty()) { { T("${ok.count { it }} von ${ok.size} Tagen im Plan", 15, weight = FontWeight.Bold, lines = 2) } } else null) {
                if (tall && d.simple) WeekBars(d.last7.map { d.eatenOn(it).coerceAtMost(d.budgetOn(it)) }, d.last7.map { it.short }, bar)
                else if (tall) WeekBars(v, d.last7.map { it.short }, bar, if (large) null else goal, if (large) v.map { d.kcalSteps(it) } else null)
            }
        }
        Brick.RECIPES -> Kachel(c, ic, k.label, if (d.recipes.isEmpty()) "Neues" else "${d.recipes.size}", if (d.recipes.isEmpty()) "Rezept anlegen" else if (d.recipes.size == 1) "eigenes Rezept" else "eigene Rezepte", onClick = acts.recipes,
            side = if (flat && d.recipes.isNotEmpty()) { { d.recipes.take(3).forEach { Row2(it.name, d.num(it.kcalPerPortion)) } } } else null) {
            if (tall && d.recipes.isEmpty()) T("Einmal eingetragen, danach reicht ein Tipp.", 14.5, weight = FontWeight.Medium, lines = 4, modifier = Modifier.padding(top = 6.dp))
            else if (tall) Lines(d.recipes.take(4).map { it.name to if (wide) listOf(d.kcal(it.kcalPerPortion), d.gram(it.proteinPerPortion).let { g -> if (g.isEmpty()) "" else "$g Eiweiß" }).filter { x -> x.isNotEmpty() }.joinToString(", ") else "" })
        }
        Brick.PRODUCTS -> Kachel(c, ic, k.label, "${d.ownFoods.size}", "gemerkt", onClick = acts.ownFoods, side = if (flat && d.ownFoods.isNotEmpty()) { { d.ownFoods.take(3).forEach { Row2(it.name, d.num(it.kcal)) } } } else null) {
            if (tall && d.ownFoods.isEmpty()) T("Was du scannst oder von Hand einträgst, steht danach hier.", 14.5, weight = FontWeight.Medium, lines = 4, modifier = Modifier.padding(top = 6.dp))
            else if (tall) { Lines(d.ownFoods.take(4).map { it.name to if (wide && !d.simple) "${n0(it.kcal)} kcal je 100 g" else "" }) }
        }
        Brick.FASTING -> { val f = d.fasting
            Kachel(c, ic, k.label, f?.let { "${it.clock} h" } ?: "Timer", f?.let { if (it.done) "geschafft" else "von ${it.goalHours} h" } ?: "ansehen", big = big, onClick = { acts.classic("fasting") }, side = if (flat && f != null) { { RadGauge(f.progress); Row2("Phase", f.phase.title); Row2(if (f.done) "Ziel war um" else "Ziel um", clock(f.goalAt)) } } else null) {
                if (tall && f != null) { if (wide) T(f.phase.text, 15, weight = FontWeight.Medium, lines = 3, line = 19, modifier = Modifier.padding(top = 5.dp)); Filler(); Row2("Phase", f.phase.title); Row2(if (f.done) "Ziel war um" else "Ziel um", clock(f.goalAt), Modifier.padding(top = 3.dp, bottom = 8.dp)); RadGauge(f.progress) } else if (tall) Mark(ic)
            }
        }

        Brick.SPORT -> {
            val now = d.sportOn(d.today); val min = now.sumOf { it.minutes }; val w = now.maxByOrNull { it.minutes }; val last = w ?: d.lastTraining; val week = d.sportWeek()
            val open = { if (at != Area.SPORT) go(Area.SPORT) else if (last != null) acts.session(last) else acts.classic("sport") }
            val steps: @Composable () -> Unit = { StepsMark(d.steps) }
            val old = min == 0 && tall && last != null; val show = if (old) last else w
            val facts = show?.let { x -> listOfNotNull(x.distanceKm?.let { "Strecke" to "${n1(it)} km" }, x.kcal?.takeIf { !d.simple }?.let { "Verbrauch" to "${n0(it.toDouble())} kcal" }, x.avgHr?.let { "Puls" to "$it" }, x.start.toLocalTime().let { "Uhrzeit" to clock(it) }) }.orEmpty()
            Kachel(
                c, show?.let { workoutIcon(it.type) } ?: ic, if (old) "Zuletzt" else if (at == Area.SPORT) "Heute" else k.label, "${if (old) last!!.minutes else min} min",
                if (old) "${last!!.type}, ${dayShort(last.start.toLocalDate(), d.today)}" else if (w == null) (if (wide) "heute noch nichts" else "noch nichts") else if (flat) listOfNotNull(w.distanceKm?.let { "${n1(it)} km" }, w.kcal?.takeIf { !d.simple }?.let { "$it kcal" }).joinToString(", ").ifEmpty { w.type } else if (large) listOfNotNull(w.type, w.distanceKm?.let { "${n1(it)} km" }, w.avgHr?.let { "Puls $it" }).joinToString(", ") else w.type,
                bars = if (t.w * t.h > 1) emptyList() else week, big = big, onClick = open, labelEnd = if (flat || old) steps else null, subEnd = if (flat || old) null else steps, sideW = if (large) 118 else 190,
                side = if (flat) { { WeekBars(week, d.last7.map { it.short }, onTile(c, Mint)) } } else if (large) { { T("${n0(week.sum())} min\nin 7 Tagen", 14.5, weight = FontWeight.Bold, align = TextAlign.End, lines = 2, line = 18, modifier = Modifier.fillMaxWidth()) } } else null,
            ) {
                if (tall && !wide) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 3.dp), verticalArrangement = Arrangement.SpaceEvenly) { if (facts.isEmpty()) T("Ohne Uhr trainiert? Trag es unter „Training starten“ nach.", 14.5, weight = FontWeight.Medium, lines = 4) else facts.take(3).forEach { (a, b) -> Row2(a, b) } }
                if (large) Row(Modifier.weight(1f).padding(top = 6.dp)) { Column(Modifier.weight(1.15f)) { WeekBars(week, d.last7.map { it.short }, onTile(c, Mint)) }; Column(Modifier.weight(1f).fillMaxHeight().padding(start = 18.dp), verticalArrangement = Arrangement.SpaceEvenly) { Goals(d) } }
            }
        }
        Brick.SPORTWEEK -> { val v = d.sportWeek(); val n = d.last7.sumOf { d.sportOn(it).size }; val bar = onTile(c, Mint)
            Kachel(c, ic, k.label, "${n0(v.sum())} min", if (n == 1) "1 Einheit" else "$n Einheiten", big = if (large) 38 else 31, bars = if (t.w * t.h > 1) emptyList() else v, onClick = { acts.classic("sport") }, sideW = if (large) 170 else 190, subEnd = { StepsMark(d.steps) },
                side = if (flat) { { WeekBars(v, d.last7.map { it.short }, bar) } } else if (large) { { Goals(d) } } else null) { if (tall) WeekBars(v, d.last7.map { it.short }, bar, null, if (large) v.map { if (it > 0) n0(it) else "" } else null) }
        }
        Brick.STRENGTH -> { val l = d.allSport.filter { it.strength }; val end = d.enduranceMin / d.enduranceGoal.coerceAtLeast(1).toFloat()
            Kachel(c, ic, k.label, "${d.strengthDone} von ${d.strengthGoal}", if (d.strengthDone >= d.strengthGoal) "Ziel erreicht" else "diese Woche", big = big, onClick = { acts.classic("sport") },
                side = if (flat) { { Column { T("Ausdauer", 14.5, lines = 1); RadGauge(end, modifier = Modifier.padding(vertical = 5.dp)); T("${d.enduranceMin} von ${d.enduranceGoal} min", 14.5, weight = FontWeight.Medium, lines = 1) } } } else null) {
                if (large) Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.SpaceEvenly) { Column { Row2("Ausdauer", "${d.enduranceMin} von ${d.enduranceGoal} min"); RadGauge(end, modifier = Modifier.padding(top = 5.dp)) }; l.take(1).forEach { w -> SessionRow(w, d, acts, c) } }
                else if (tall) { Filler(); RadGauge(end); T("${d.enduranceMin} von ${d.enduranceGoal} min Ausdauer", 14.5, weight = FontWeight.Medium, lines = 2, line = 18, modifier = Modifier.padding(top = 5.dp)) }
            }
        }
        Brick.TRAININGS -> { val l = d.allSport; val rows = large && l.isNotEmpty()
            Kachel(c, ic, k.label, if (rows) "" else "${l.size}", if (rows) "" else "in 12 Wochen", onClick = { acts.open("trainings") }, sideW = 206, side = if (flat && l.isNotEmpty()) { { l.take(2).forEach { SessionRow(it, d, acts, c, 30, false) } } } else null) {
                if (rows) Column(Modifier.fillMaxSize().padding(top = if (l.size > 2) 0.dp else 8.dp), verticalArrangement = if (l.size > 2) Arrangement.SpaceEvenly else Arrangement.spacedBy(10.dp)) { l.take(3).forEach { SessionRow(it, d, acts, c) } }
                else if (tall && l.isEmpty()) Mark(ic) else if (tall) Lines(l.take(4).map { it.type to "${it.minutes} min" })
            }
        }
        Brick.STRETCH -> { val p = d.stretchNow(); val s = d.stretch; val moves = s.moves(p); val go = { acts.open("stretchrun:${p.name}") }
            Kachel(c, ic, if (wide) d.stretchWhy(p) else p.label, if (wide) "Dehnen, ${s.minutes(p)} min" else "${s.minutes(p)} min", if (flat) moves.take(3).joinToString(", ") { it.title } else if (tall) "" else "Dehnen", big = if (wide) 27 else big, onClick = { acts.open("stretch:${p.name}") },
                end = if (tall) null else { { IconBox(Icons.Rounded.PlayArrow, "Dehnen starten", if (wide) 52 else 42, 26, Ink, Color.White, 28, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.TopEnd).padding(end = if (wide) 14.dp else 10.dp, top = if (wide) 0.dp else 10.dp), go) } }) {
                if (tall) { Lines(moves.take(if (large) 4 else 3).map { it.title to if (large) "${if (it.sides) "je " else ""}${s.breaths(p, it)} Atemzüge" else "" }); TileButton("Starten", Icons.Rounded.PlayArrow, onClick = go) }
            }
        }
        Brick.GYM -> { val r = d.gym.run; val p = r?.plan ?: d.gym.suggest(); val last = d.gym.lastOf(p); val lifts = d.gym.lifts(p); val go = { acts.open("gymrun:${p.name}") }
            val sub = if (r != null) "${r.sets.size} Sätze geschafft" else if (last != null) "zuletzt ${dayShort(last.date, d.today)}" else if (wide) "Sätze und Gewicht mitzählen" else "Gewicht zählen"
            Kachel(c, ic, if (r != null) "Training läuft" else k.label, p.label, sub, big = big, onClick = { acts.open("gym:${p.name}") },
                end = if (tall) null else { { IconBox(Icons.Rounded.PlayArrow, if (r != null) "Weiter trainieren" else "Training starten", if (wide) 52 else 42, 26, Ink, Color.White, 28, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.TopEnd).padding(end = if (wide) 14.dp else 10.dp, top = if (wide) 0.dp else 10.dp), go) } }) {
                if (tall) { Lines(lifts.take(if (large) 4 else 2).map { l -> l.title to if (large) d.gym.before(l, p.circuit).maxOfOrNull { it.kg }?.takeIf { it > 0 }?.let { "${kgText(it)} kg" }.orEmpty() else "" }); TileButton(if (r != null) "Weiter" else "Starten", Icons.Rounded.PlayArrow, onClick = go) }
            }
        }
        Brick.RUN, Brick.SWIM -> TrainerTile(k == Brick.RUN, wide, tall, d, acts, c)
        Brick.NOW -> NowTile(wide, tall, d, acts, c)
        Brick.NEXT -> { val all = (0L..6L).mapNotNull { openSport(d, d.today.plusDays(it)) }; val p = all.firstOrNull()
            fun day(x: PlanItem) = dayName(x.date, d.today).let { n -> if (n == "Heute" || n == "Morgen") n else x.date.short }
            Kachel(c, p?.let { sportIcon(it.sport) } ?: ic, k.label, p?.let { "${day(it)} ${clock(it.at)}" } ?: "offen", p?.let { "${sportName(it.sport)}, ${it.minutes} min" } ?: "Sport einplanen", big = 27, onClick = { acts.open("plansport") },
                side = if (flat && all.size > 1) { { all.drop(1).take(3).forEach { Row2("${day(it)} ${clock(it.at)}", "${it.minutes} min") } } } else if (flat) { { T("Ein fester Termin hilft beim Dranbleiben.", 14.5, weight = FontWeight.Medium, lines = 3) } } else null) {
                if (tall) {
                    if (wide) Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { all.drop(1).take(3).forEach { Row2("${day(it)} ${clock(it.at)}", "${sportName(it.sport)}, ${it.minutes} min") } } else if (p?.date == d.today) Filler() else Lines(all.drop(1).take(3).map { "${day(it)} ${clock(it.at)}" to "${it.minutes} min" })
                    if (p != null && p.date == d.today) TileButton("Erledigt", Icons.Rounded.Check) { acts.addSport(sportOf(p.sport), p.minutes) } else if (p == null) TileButton("Einplanen", Icons.Rounded.Event) { acts.open("plansport") }
                }
            }
        }
        Brick.STEPS -> { val v = d.last7.map { d.stepsOn(it).toDouble() }; val goal = d.stepGoal.toDouble(); val known = v.dropLast(1).filter { it > 0 }; val bar = onTile(c, Mint)
            val rest = goal - d.steps; val left = if (rest > 0) "noch ${n0(rest)}" else "geschafft"
            Kachel(c, ic, k.label, n0(d.steps.toDouble()), if (tall) left + (if (large && rest > 0) " bis zum Ziel" else "") else "von ${n0(goal)}", big = big, onClick = acts.stepsInfo, sideW = if (large) 160 else 190,
                side = if (flat) { { WeekBars(v, d.last7.map { it.short }, bar, goal) } } else if (large && known.isNotEmpty()) { { T(reached(known.average(), v.count { it >= goal }, v.count { it > 0 }), 14, weight = FontWeight.Bold, lines = 2, line = 18, align = TextAlign.End, modifier = Modifier.fillMaxWidth()) } } else null) {
                if (tall) WeekBars(v, d.last7.map { it.short }, bar, if (large) null else goal, if (large) v.map { if (it > 0) n1(it / 1000) else "" } else null)
            }
        }
        Brick.ACTIVE -> { val v = d.last7.map { if (it == d.today) d.activeKcal else d.totals(it)?.activeKcal ?: 0.0 }; val goal = d.activeGoal.toDouble(); val bar = onTile(c, Mint); val known = v.dropLast(1).filter { it > 0 }
            Kachel(c, ic, k.label, if (d.simple) (if (d.activeKcal >= d.activeGoal) "geschafft" else "läuft") else "${n0(d.activeKcal)} kcal", if (d.simple) "Bewegung heute" else "von ${n0(goal)}", big = if (large) 38 else 29, onClick = { acts.classic("sport") }, sideW = if (large) 150 else 190,
                side = if (flat) { { WeekBars(v, d.last7.map { it.short }, bar, goal) } } else if (large && known.isNotEmpty() && !d.simple) { { T(reached(known.average(), v.count { it >= goal }, v.count { it > 0 }), 14, weight = FontWeight.Bold, lines = 2, line = 18, align = TextAlign.End, modifier = Modifier.fillMaxWidth()) } } else null) {
                if (tall) WeekBars(v, d.last7.map { it.short }, bar, if (large && !d.simple) null else goal, if (large && !d.simple) v.map { if (it > 0) n0(it) else "" } else null)
            }
        }
        Brick.RECOVERY -> { val r = d.readiness; val f = r?.factors.orEmpty()
            Kachel(c, ic, k.label, d.recovery ?: "–", if (large && r != null) r.advice else d.recoveryHint ?: "braucht Schlaf", big = big, subLines = if (large) 2 else 1, onClick = { acts.classic("recovery") }, sideW = 170, side = if (flat && f.isNotEmpty()) { { f.take(3).forEach { Row2(it.label, it.value.removeSuffix(" bpm")) } } } else null) {
                if (tall && f.isEmpty()) { if (large && r != null) Filler() else T(r?.advice ?: "Nach einer Nacht mit Uhr siehst du hier, wie erholt du bist.", 14.5, weight = FontWeight.Medium, lines = 4, line = 18, modifier = Modifier.padding(top = 6.dp)) }
                else if (tall) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.SpaceEvenly) { f.take(if (large) 4 else 3).forEach { x -> if (large) Row(verticalAlignment = Alignment.CenterVertically) { T(x.label, 14.5, weight = FontWeight.Medium, lines = 1, line = 18, modifier = Modifier.weight(1f)); T(x.value.removeSuffix(" bpm"), 15, weight = FontWeight.Bold, lines = 1, line = 18); T(x.normal?.removeSuffix(" bpm") ?: "lerne noch", 14, weight = FontWeight.Medium, lines = 1, line = 18, align = TextAlign.End, modifier = Modifier.width(98.dp)) } else Row2(x.label.removeSuffix(" gestern"), x.value.removeSuffix(" bpm")) } }
            }
        }

        Brick.SLEEP -> { val v = d.last7.map { d.sleepOn(it)?.toDouble() ?: 0.0 }; val n = d.sleep?.night?.takeIf { it.hasStages }
            val times = d.sleep?.night?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" }
            val vs = d.sleepVs?.first?.replace("unter deinem Schnitt", if (large) "weniger als sonst" else "weniger")?.replace("über deinem Schnitt", if (large) "mehr als sonst" else "mehr") ?: if (d.sleepMin == null) "noch keine Daten" else "gemessen"
            Kachel(c, ic, if (wide || at == Area.SLEEP) "Letzte Nacht" else k.label, d.sleepMin?.let { "${hm(it.toInt())} h" } ?: "–", if (tall && !wide) times ?: vs else vs, bars = if (t.w * t.h > 1) emptyList() else v, big = big, onClick = { if (at != Area.SLEEP) go(Area.SLEEP) else acts.classic("sleep") }, sideW = if (large) 118 else 186,
                side = if (flat && n != null) { { PhaseBar(n); Column(Modifier.padding(top = 5.dp)) { Row2("tief ${hm(StageSum.of(n)[0].second)}", "REM ${hm(StageSum.of(n)[1].second)}"); times?.let { T(it, 14.5, weight = FontWeight.Medium, lines = 1, line = 19) } } } }
                else if (flat) { { WeekBars(v, d.last7.map { it.short }, onTile(c, Lavender)) } } else if (large && times != null) { { T(times, 14.5, align = TextAlign.End, lines = 1, modifier = Modifier.fillMaxWidth()) } } else null) {
                if (tall && n == null) WeekBars(v, d.last7.map { it.short }, onTile(c, Lavender))
                else if (large) Night(n!!, Modifier.weight(1f))
                else if (tall) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 3.dp), verticalArrangement = Arrangement.SpaceEvenly) { StageSum.of(n!!).forEachIndexed { i, (a, m) -> Row2(a, hm(m), dot = Phase[i]) } }
            }
        }
        Brick.HYPNO -> { val n = d.sleep?.night?.takeIf { it.hasStages }
            Kachel(c, ic, k.label, "", d.sleep?.night?.let { "${clock(it.start.toLocalTime())} bis ${clock(it.end.toLocalTime())}" } ?: "Sobald deine Uhr eine Nacht gemessen hat, siehst du hier die Schlafphasen.", subLines = 3, onClick = { acts.classic("sleep") }, sideW = 214, side = if (flat && n != null) { { Hypno(n.stages, hypnoOn(c), Modifier.fillMaxWidth().weight(1f)) } } else null) {
                if (n != null && large) Night(n, Modifier.weight(1f), c)
                else if (n != null && tall) Hypno(n.stages, hypnoOn(c), Modifier.padding(vertical = 8.dp).fillMaxWidth().weight(1f))
            }
        }
        Brick.DEEP, Brick.REM -> { val i = if (k == Brick.DEEP) 0 else 1
            val m = d.sleep?.night?.takeIf { it.hasStages }?.let { StageSum.of(it)[i].second }
            val v = d.last7.map { x -> d.night(x)?.takeIf { it.hasStages }?.let { StageSum.of(it)[i].second.toDouble() } ?: 0.0 }; val known = v.dropLast(1).filter { it > 0 }; val bar = onTile(c, Lavender)
            Kachel(c, ic, k.label, m?.let { "${hm(it)} h" } ?: "–", m?.let { x -> d.sleepMin?.let { "${n0(x * 100.0 / it.coerceAtLeast(1))} % der Nacht" } } ?: "von der Uhr", big = big, onClick = { acts.classic("sleep") }, sideW = if (large) 140 else 190,
                side = if (flat) { { WeekBars(v, d.last7.map { it.short }, bar) } } else if (large && known.isNotEmpty()) { { T("Schnitt\n${hm(known.average().roundToInt())} h", 14.5, weight = FontWeight.Bold, lines = 2, line = 18, align = TextAlign.End, modifier = Modifier.fillMaxWidth()) } } else null) {
                if (tall) WeekBars(v, d.last7.map { it.short }, bar, null, if (large) v.map { if (it > 0) hm(it.toInt()) else "" } else null)
            }
        }
        Brick.BED -> { val inBed = ((d.plan.wakeMin - d.plan.bedMin) % 1440 + 1440) % 1440
            val late = d.nights.takeLast(7).map { it.start.toLocalTime().let { x -> (x.hour * 60 + x.minute + 720) % 1440 } }.takeIf { it.size > 2 }?.average()?.roundToInt()?.let { clock(it - 720) }
            Kachel(c, ic, k.label, clock(d.plan.bedMin), if (d.bedReminder) "Erinnerung ${d.reminderAt}" else "Erinnerung aus", big = big, onClick = { acts.open("bed") }, sideW = 200, end = {
                IconBox(if (d.bedReminder) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff, if (d.bedReminder) "Erinnerung ausschalten" else "Erinnerung einschalten", 42, 21, if (d.bedReminder) Ink else Ink.copy(alpha = .12f), if (d.bedReminder) Color.White else Ink, 23, Modifier.align(if (flat) Alignment.CenterEnd else Alignment.TopEnd).padding(top = if (flat) 0.dp else 8.dp, end = if (flat) 12.dp else 8.dp)) { acts.bedReminder(!d.bedReminder) }
            }, side = if (flat) { { Column(Modifier.padding(end = 56.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { Row2("Aufstehen", clock(d.plan.wakeMin)); Row2("im Bett", "${hm(inBed)} h"); late?.let { Row2("zuletzt um", it) } } } } else null) {
                if (tall) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.SpaceEvenly) { Row2("Aufstehen", clock(d.plan.wakeMin)); Row2(if (wide) "Zeit im Bett" else "im Bett", "${hm(inBed)} h"); late?.let { Row2(if (wide) "So bist du zuletzt ins Bett (Schnitt)" else "zuletzt um", it) } }
            }
        }
        Brick.PULSE -> { val n = d.sleep?.night; val hr = d.nights.takeLast(14).mapNotNull { it.restingHr?.toDouble() }; val hv = d.nights.takeLast(14).mapNotNull { it.hrvMs }
            val usual = d.sleep?.hrBaseline?.let { "sonst ${n0(it)}" }
            Kachel(c, ic, k.label, n?.restingHr?.toString() ?: "–", if (t.w * t.h > 1 && usual != null) usual else n?.hrvMs?.let { "HRV ${n0(it)} ms" } ?: "in der Nacht", big = big, onClick = { acts.classic("sleep") }, sideW = if (large) 176 else 186,
                side = if (flat) { { Spark(hr, Ink, Modifier.fillMaxWidth().height(30.dp)); n?.hrvMs?.let { Row2("HRV", "${n0(it)} ms") } } }
                else if (large && n?.hrvMs != null) { { T("HRV", 15, lines = 1, line = 19); Big("${n0(n.hrvMs)} ms", 42, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp)); T(d.sleep.hrvBaseline?.let { "sonst ${n0(it)} ms" } ?: "", 14.5, weight = FontWeight.Medium, lines = 1, line = 18) } } else null) {
                if (large) { Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) { Spark(hr, Ink, Modifier.weight(1f).fillMaxHeight()); Spark(hv, Ink, Modifier.weight(1f).fillMaxHeight()) }; if (maxOf(hr.size, hv.size) > 1) T("die letzten ${maxOf(hr.size, hv.size)} Nächte", 14, weight = FontWeight.Medium, lines = 1) }
                else if (tall) { Spark(hr, Ink, Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp)); n?.hrvMs?.let { Row2("HRV", "${n0(it)} ms") } }
            }
        }
        Brick.NIGHTS -> { val l = d.nights.filter { it.date != d.today }.sortedByDescending { it.date }; val rows = large && l.isNotEmpty(); val v = d.last7.map { d.sleepOn(it)?.toDouble() ?: 0.0 }
            Kachel(c, ic, k.label, if (rows) "" else "${d.nights.size}", if (rows) "" else "Nächte gemessen", onClick = { acts.open("nights") }, sideW = 190, side = if (flat) { { WeekBars(v, d.last7.map { it.short }, onTile(c, Lavender), d.sleepGoalH * 60.0) } } else null) {
                if (rows) Column(Modifier.fillMaxSize().padding(top = if (l.size > 2) 0.dp else 8.dp), verticalArrangement = if (l.size > 2) Arrangement.SpaceEvenly else Arrangement.spacedBy(10.dp)) { l.take(4).forEach { n -> Row(Modifier.fillMaxWidth().tile(Color.Transparent, 8, "Nacht ansehen") { acts.open("nights:${n.date}") }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(dayShort(n.date, d.today), 15, modifier = Modifier.width(86.dp), lines = 1); RadGauge(n.asleepMin / 600f, if (c == Color.White) Lavender else Ink, Modifier.weight(1f)); T("${hm(n.asleepMin)} h", 15.5, weight = FontWeight.Bold, modifier = Modifier.width(64.dp), align = TextAlign.End, lines = 1)
                } } }
                else if (tall && l.isEmpty()) Mark(ic) else if (tall) Lines(l.take(4).map { dayShort(it.date, d.today) to hm(it.asleepMin) })
            }
        }

        Brick.DAY -> { val tip = d.planTip(); val a = d.lastAnswer(); val why = tip?.why ?: d.nextSport() ?: "Ich kenne deine Werte und nenne meine Quellen."
            Kachel(c, ic, k.label, onClick = { acts.classic("coach") }) {
                T(tip?.head ?: d.recoveryHint?.replaceFirstChar { it.uppercase() } ?: if (a == null) "Was willst du wissen?" else "Frag weiter", if (large) 25 else 20, weight = FontWeight.Bold, lines = if (flat) 1 else 2, line = if (large) 30 else 24, modifier = Modifier.padding(top = 3.dp))
                if (tall || wide) T(why, if (flat) 14 else 15, weight = FontWeight.Medium, lines = if (flat) 2 else 4, line = if (flat) 17 else 19, modifier = Modifier.padding(top = if (flat) 0.dp else 4.dp))
                if (large) { Filler(); if (tip != null) TileButton(tip.button, Icons.Rounded.Event) { acts.plan(tip.plan) } else if (LocalRad.current.planner) TileButton("Woche planen", Icons.Rounded.Event) { acts.open("plan") } else TileButton("Etwas fragen", Icons.AutoMirrored.Rounded.Send) { acts.classic("coach") } }
            }
        }
        Brick.STEP -> Kachel(c, ic, k.label, onClick = if (d.stepDone) acts.otherStep else acts.stepDone, end = if (flat && !d.stepDone) { { IconBox(Icons.Rounded.Check, "Geschafft", 46, 23, Ink, Color.White, 25, Modifier.align(Alignment.CenterEnd).padding(end = 14.dp), acts.stepDone) } } else null) {
            T(if (d.stepDone) "Geschafft!" else d.step.ifEmpty { "Iss heute in Ruhe." }, if (large) 22 else if (wide || tall) 18 else 15, weight = FontWeight.Bold, lines = if (tall) 5 else if (wide) 2 else 3, line = if (large) 27 else if (wide || tall) 22 else 17.5, modifier = Modifier.padding(top = 2.dp, end = if (flat) 58.dp else 0.dp))
            if (tall) { Filler(); if (!d.stepDone) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TileButton("Geschafft", Icons.Rounded.Check, onClick = acts.stepDone); if (wide) TileButton("Etwas anderes", null, Ink.copy(alpha = .08f), Ink, onClick = acts.otherStep) } }
        }
        Brick.STREAK -> Kachel(c, ic, k.label, if (d.streak == 1) "1 Tag" else "${d.streak} Tage", if (d.jokers == 1) "1 Joker" else if (d.jokers > 0) "${d.jokers} Joker" else "in Folge", big = big, onClick = acts.streakInfo, sideW = if (large) 170 else 200,
            side = if (flat) { { Entered(d, d.last7, true) } } else if (large) { { T("Ein Tag mit Eintrag zählt. Der Joker schützt eine Pause pro Woche.", 14, weight = FontWeight.Medium, lines = 4, line = 17.5) } } else null) {
            if (large) Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { d.pastDays.takeLast(21).chunked(7).forEach { Entered(d, it, false) } }
            else if (tall) { Filler(); Entered(d, d.last7, false); T("die letzten 7 Tage", 14, weight = FontWeight.Medium, lines = 1, modifier = Modifier.padding(top = 5.dp)) }
        }
        Brick.MEDAL -> { val got = d.achieved ?: 0.0; val all = got + (d.remaining ?: 0.0)
            Kachel(c, ic, k.label, d.medal?.first ?: "–", d.medal?.second ?: "braucht ein Ziel", big = if (large) 34 else 25, onClick = acts.medalInfo, side = if (flat && all > 0) { { Column { RadGauge((got / all).toFloat()); T("${kgText(got)} von ${kgText(all)} kg", 14.5, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(top = 6.dp)) } } } else null) {
                if (tall && all > 0) { if (large) Mark(ic) else Filler(); T("${kgText(got)} von ${kgText(all)} kg", 14.5, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(vertical = 6.dp)); RadGauge((got / all).toFloat()) } else if (tall) Mark(ic)
            }
        }
        Brick.ASK -> Ask(t, d, acts, c)
        Brick.KNOW -> { val q = d.coach.filter { it.fromUser }.map { it.text }.asReversed()
            Kachel(c, ic, k.label, "Mit Quellen", if (tall && q.isNotEmpty()) "zuletzt gefragt" else "alle Antworten", big = 24, onClick = { acts.classic("coach") }, side = if (flat && q.isNotEmpty()) { { T(q.first(), 14.5, weight = FontWeight.Medium, lines = 4, line = 18) } } else null) {
                if (tall && q.isNotEmpty()) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { q.take(if (wide) 3 else 1).forEach { T(it, 14.5, weight = FontWeight.Medium, lines = if (wide) 2 else 5, line = 18) } } else if (tall) Mark(ic)
            }
        }
        Brick.DAYS -> { val days = if (at == Area.FOOD || at == Area.SPORT || at == Area.SLEEP) at else Area.ALL // im Bereich Essen die Essenstage, im Überblick der ganze Tag
            Kachel(c, if (flat) null else ic, if (flat) "" else k.label, onClick = { acts.open(daysOf(days, d.today.minusDays(1))) }, sub = if (flat || tall) "" else "28 Tage ansehen", value = if (flat || tall) "" else "Vortage", big = 27, end = if (flat) { { SevenDays(d, acts, days) } } else null) {
                if (large) Box(Modifier.weight(1f)) { SevenDays(d, acts, days, true) }
                else if (tall) Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { d.last7.takeLast(5).reversed().forEach { x -> Row2(dayShort(x, d.today).substringBefore(","), d.eatenOn(x).let { e -> if (e < 1) "–" else if (d.simple) "✓" else n0(e) }, Modifier.tile(Color.Transparent, 8, longDay(x)) { acts.open(daysOf(days, x)) }.padding(vertical = 3.dp)) } }
            }
        }
        Brick.COSTS -> { val x = d.costs; val usd = { v: Double -> String.format(Locale.GERMANY, "%.2f $", v) }
            Kachel(c, ic, k.label, x?.let { usd(it.monthUsd) } ?: "–", "diesen Monat", big = big, onClick = { acts.tab(3, "costs") }, side = if (flat && x != null) { { Row2("heute", usd(x.todayUsd)); Row2("Anfragen", "${x.monthRequests}"); Row2("Grenze", usd(x.limitUsd)) } } else null) {
                if (tall && x != null) { Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { Row2("heute", usd(x.todayUsd)); Row2("Anfragen", "${x.monthRequests}"); Row2("Grenze", usd(x.limitUsd)) }; RadGauge(x.monthShare.toFloat()) }
            }
        }

        else -> if (k.isMind) MindBrick(t, d, acts) else BodyBrick(t, at, d, acts, c, go)
    }
}

// ---------- Teile der Kacheln ----------

/** Tage im Ziel nur, wenn es welche gibt: Eine Null hilft niemandem. */
private fun reached(average: Double, days: Int, of: Int) = "Schnitt ${n0(average)}" + if (days > 0) "\n$days von $of Tagen im Ziel" else "\nin den letzten Tagen"

@Composable internal fun ColumnScope.Filler() = Box(Modifier.weight(1f))
@Composable private fun ColumnScope.Mark(icon: ImageVector) = Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomEnd) { Ic(icon, 58, Ink.copy(alpha = .14f)) }
@Composable private fun ColumnScope.Lines(list: List<Pair<String, String>>) = Column(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.SpaceEvenly) { list.forEach { (a, b) -> Row2(a, b) } }
@Composable private fun Plus(label: String, modifier: Modifier, size: Int = 40, onClick: () -> Unit) = IconBox(Icons.Rounded.Add, label, size, size / 2, Ink, Color.White, 24, modifier, onClick)

/** Name links, Wert rechts. */
@Composable
internal fun Row2(name: String, value: String, modifier: Modifier = Modifier, dot: Color? = null) = Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    if (dot != null) Box(Modifier.padding(end = 6.dp).size(11.dp).clip(RoundedCornerShape(4.dp)).background(dot))
    T(name, 14.5, weight = FontWeight.Medium, lines = 1, line = 19, modifier = Modifier.weight(1f).padding(end = 6.dp)); if (value.isNotEmpty()) T(value, 14.5, weight = FontWeight.Bold, lines = 1, line = 19)
}

@Composable
private fun MealSign(m: Meal, size: Int) = if (m.foods.isEmpty()) Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) { Box(Modifier.size((size * .8f).dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, size * .6f, Color.White) } } else Dish(m.foods.maxBy { it.kcal }.name, size)

@Composable
private fun MealRow(m: Meal, d: Dash, acts: Acts, high: Int = 28, narrow: Boolean = false) = Row(Modifier.fillMaxWidth().height(high.tall()).tile(Color.Transparent, 8, if (m.foods.isEmpty()) "${m.name} eintragen" else m.name) { if (m.foods.isEmpty()) acts.eat(m.type) else acts.open(daysOf(Area.FOOD, d.today)) }, verticalAlignment = Alignment.CenterVertically) {
    MealSign(m, minOf(high - 1, 26)); T(m.name, 14.5, lines = 1, line = 18, modifier = Modifier.weight(1f).padding(start = 7.dp, end = 4.dp)); if (m.foods.isNotEmpty() || !d.simple) MealKcal(m, d, short = if (narrow) 1.15f else 1.35f)
}

/** „520 von 560“: gegessen vom Anteil dieser Mahlzeit am Tagesziel; ab der Schriftgröße [short] „520/560“, damit der Name Platz hat. */
@Composable
private fun MealKcal(m: Meal, d: Dash, size: Number = 14.5, short: Float) = if (d.simple) T("✓", size, weight = FontWeight.Bold, lines = 1, line = 18) else Row(verticalAlignment = Alignment.CenterVertically) {
    T(n0(m.kcal), size, weight = FontWeight.Bold, lines = 1, line = 18); T("${if (androidx.compose.ui.platform.LocalDensity.current.fontScale > short) "/" else " von "}${n0(d.budget * mealShare(m.type))}", 12.5, weight = FontWeight.Medium, lines = 1, line = 18)
}

private fun take(t: FoodTemplate, d: Dash, acts: Acts) { val m = HealthConnectManager.guessMealType(d.now.hour); acts.basket(d.basket.add(listOf(BasketItem(t)), m)); acts.eat(m) }

@Composable
private fun DishOffer(t: FoodTemplate, sub: String, c: Color, d: Dash, acts: Acts) = Row(Modifier.fillMaxWidth().height(62.tall()).tile(if (c == Color.White) Area.FOOD.tint else Color.White.copy(alpha = .6f), 20, "${t.name} dazulegen") { take(t, d, acts) }.padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically) {
    Dish(t.name, 46); Column(Modifier.weight(1f).padding(start = 9.dp, end = 6.dp)) { T(t.name, 15.5, weight = FontWeight.Bold, lines = 2, line = 18); T(sub, 14, weight = FontWeight.Medium, lines = 1, line = 17) }
    Box(Modifier.size(38.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 23, Color.White) }
}

@Composable
private fun IdeaRow(t: FoodTemplate, d: Dash, acts: Acts, facts: Boolean) = Row(Modifier.fillMaxWidth().height((if (facts) 44 else 34).tall()).tile(Color.Transparent, 8, "${t.name} dazulegen") { take(t, d, acts) }, verticalAlignment = Alignment.CenterVertically) {
    Dish(t.name, if (facts) 40 else 30)
    Column(Modifier.weight(1f).padding(start = 8.dp)) { T(t.name, if (facts) 15.5 else 14.5, weight = if (facts) FontWeight.Bold else FontWeight.SemiBold, lines = if (facts) 1 else 2, line = if (facts) 19 else 16.5); if (facts && !d.simple) T("${n0(t.kcal)} kcal, ${n0(t.proteinG)} g Eiweiß", 13.5, weight = FontWeight.Medium, lines = 1, line = 16) }
    if (facts) Box(Modifier.size(32.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 20, Color.White) }
}

@Composable
private fun SessionRow(w: Workout, d: Dash, acts: Acts, c: Color, size: Int = 38, full: Boolean = true) = Row(Modifier.fillMaxWidth().tile(Color.Transparent, 10, "${w.type} ansehen") { acts.session(w) }, verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(size.dp).tile(if (c == Color.White) Mint else Color.White.copy(alpha = .6f), size * .37f), contentAlignment = Alignment.Center) { Ic(workoutIcon(w.type), size * .6f) }
    Column(Modifier.weight(1f).padding(start = 11.dp)) { T(w.type, if (full) 16 else 14.5, weight = FontWeight.Bold, lines = 1, line = if (full) 19 else 17); T(if (full) (if (d.simple) "${w.minutes} min" else w.facts()) else "${w.minutes} min, ${dayShort(w.start.toLocalDate(), d.today)}", 13.5, Dim, FontWeight.Medium, lines = 1, line = 17) }
    if (full) T(dayShort(w.start.toLocalDate(), d.today), 14.5, lines = 1)
}

/** Kraft und Ausdauer dieser Woche gegen das Ziel. */
@Composable
private fun Goals(d: Dash) {
    Column { Row2("Kraft", "${d.strengthDone} von ${d.strengthGoal}"); RadGauge(d.strengthDone / d.strengthGoal.coerceAtLeast(1).toFloat(), modifier = Modifier.padding(top = 3.dp)) }
    Column(Modifier.padding(top = 6.dp)) { Row2("Ausdauer", "${d.enduranceMin} min"); RadGauge(d.enduranceMin / d.enduranceGoal.coerceAtLeast(1).toFloat(), modifier = Modifier.padding(top = 3.dp)) }
}

/** An welchen Tagen etwas eingetragen ist. */
@Composable
private fun Entered(d: Dash, days: List<LocalDate>, names: Boolean) = Row(Modifier.fillMaxWidth()) { days.forEach { x -> val on = d.eatenOn(x) > 0
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        if (names) T(x.short, 13, lines = 1, line = 17, modifier = Modifier.padding(bottom = 3.dp))
        Box(Modifier.size(if (names) 25.dp else 19.dp).clip(CircleShape).background(if (on) Ink else Ink.copy(alpha = .12f)), contentAlignment = Alignment.Center) { if (on) Ic(Icons.Rounded.Check, if (names) 17 else 13, Color.White) }
    }
} }

@Composable
private fun PhaseBar(n: SleepNight) = Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) { StageSum.of(n).forEachIndexed { i, (_, m) -> if (m > 0) Box(Modifier.weight(m.toFloat()).fillMaxHeight().background(Phase[i])) } }
private fun hypnoOn(c: Color) = listOf(Phase[3], Phase[1], if (c == Color.White) Color(0xFFD9CFFF) else Phase[2], Phase[0])

/** Ganze Nacht mit allen Phasen und ihren Zeiten. */
@Composable
internal fun Night(n: SleepNight, modifier: Modifier, c: Color = Lavender) = Column(modifier.fillMaxWidth().padding(top = 9.dp)) {
    Hypno(n.stages, hypnoOn(c), Modifier.fillMaxWidth().weight(1f))
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) { val big = LocalDensity.current.fontScale > 1.15f; (StageSum.of(n) + ("wach" to n.minutesIn(SleepStage.AWAKE))).forEachIndexed { i, (a, m) -> Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(11.dp).clip(RoundedCornerShape(4.dp)).background(if (i == 2) hypnoOn(c)[2] else Phase[i])); T(if (big) a else "$a ${hm(m)}", 14, lines = 1, modifier = Modifier.padding(start = 4.dp))
    } } }
}

/** Balken im Rest einer Kachel, der letzte ist heute; [top]: Werte darüber, [goal]: gestrichelte Linie. */
@Composable
internal fun ColumnScope.WeekBars(v: List<Double>, labels: List<String>?, color: Color, goal: Double? = null, top: List<String>? = null) {
    val ink = Ink; val max = maxOf(v.max(), goal ?: 0.0, 1e-6)
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)) {
        val h = maxHeight - (if (top != null) 18.dp else 0.dp)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) { v.forEachIndexed { i, x -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            top?.get(i)?.takeIf { it.isNotEmpty() }?.let { T(it, 13, lines = 1, line = 17) }
            Box(Modifier.fillMaxWidth().height((h * (x / max).toFloat()).coerceAtLeast(3.dp)).clip(RoundedCornerShape(6.dp)).background(if (i == v.lastIndex) ink else color))
        } } }
        if (goal != null) Canvas(Modifier.fillMaxSize()) { val y = size.height * (1 - (goal / max).toFloat()) + 1.dp.toPx(); drawLine(ink.copy(alpha = .5f), Offset(0f, y), Offset(size.width, y), 1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))) }
    }
    if (labels != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) { labels.forEachIndexed { i, x -> T(x, if (LocalDensity.current.fontScale > 1.15f) 11.5 else 13, weight = if (i == labels.lastIndex) FontWeight.Bold else FontWeight.Medium, lines = 1, line = 17, align = TextAlign.Center, modifier = Modifier.weight(1f)) } }
}

/** Die letzten sieben Tage: Essen als Balken bis zum Tagesziel, darunter der Sport; [full] mit Zahlen und Schlaf. */
@Composable
private fun SevenDays(d: Dash, acts: Acts, area: Area, full: Boolean = false) = Row(Modifier.fillMaxSize().padding(horizontal = if (full) 0.dp else 6.dp, vertical = if (full) 2.dp else 7.dp)) {
    d.last7.forEach { day ->
        val e = d.eatenOn(day); val sport = d.sportOn(day).maxByOrNull { it.minutes }
        Column(Modifier.weight(1f).fillMaxHeight().tile(Color.Transparent, 12, longDay(day)) { acts.open(daysOf(area, day)) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            T(day.short, 14, if (day == d.today) Ink else Dim, if (day == d.today) FontWeight.Bold else FontWeight.SemiBold, lines = 1, line = 17)
            Box(Modifier.size(if (full) 18.dp else 12.dp, if (full) 54.dp else 32.dp).clip(CircleShape).background(Ink.copy(alpha = .1f)), contentAlignment = Alignment.BottomCenter) { if (e > 0) Box(Modifier.fillMaxWidth().fillMaxHeight((e / d.budgetOn(day).coerceAtLeast(1.0)).toFloat().coerceIn(.15f, 1f)).clip(CircleShape).background(Apricot)) }
            if (full && !d.simple) T(if (e < 1) "–" else n0(e), 13, weight = FontWeight.Bold, lines = 1, line = 16)
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { if (sport != null) Ic(workoutIcon(sport.type), 21, label = sport.type) else Box(Modifier.size(4.dp).clip(CircleShape).background(Ink.copy(alpha = .22f))) }
            if (full) T(d.sleepOn(day)?.let { "${hm(it)} h" } ?: "–", 13, weight = FontWeight.Medium, lines = 1, line = 16)
        }
    }
}

/** Geplantes Abendessen: so gegessen, doch anders oder neu vorschlagen lassen. */
@Composable
private fun Planned(t: Tile<Brick>, d: Dash, acts: Acts, c: Color) {
    var shift by rememberSaveable { mutableIntStateOf(0) }
    val now = d.plan.dinner(d.today); val eaten = now?.done == true || d.foods.any { it.mealType == MealType.MEAL_TYPE_DINNER }
    val next = if (now != null && !now.done) now else if (eaten) d.plan.dinner(d.today.plusDays(1))?.takeIf { !it.done } else null
    val tall = t.h > 1; val wide = t.w == 2; val tonight = next != null && next.date == d.today; val plan = { acts.open("plan") }
    val food = next?.food
    if (food == null) Kachel(c, t.kind.icon, if (eaten) "Morgen Abend" else "Heute Abend", if (wide) "Noch nichts geplant" else "offen", if (tall && wide) "Ich schlage dir Gerichte vor, die du kennst und die zu deinem Ziel passen." else "Abend planen", big = 25, subLines = 3, onClick = plan) {
        if (tall) { Filler(); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TileButton("Vorschlagen", if (wide) Icons.Rounded.AutoAwesome else null, Apricot, Ink) { acts.plan(suggest(d, false, shift)); shift++ }; if (wide) TileButton("Aussuchen", null, Ink.copy(alpha = .07f), Ink, onClick = plan) } }
    } else Kachel(c, t.kind.icon, if (tonight) (if (wide) "Geplant für heute Abend" else "Heute Abend") else if (wide) "Geplant für morgen Abend" else "Morgen Abend", onClick = plan, end = { if (wide || tall) Dish(food.name, if (wide && tall) 92 else 62, Modifier.align(if (wide) Alignment.TopEnd else Alignment.BottomEnd).padding(if (wide) 8.dp else 4.dp)) }) {
        T(food.name, if (wide && tall) 23 else if (tall) 19 else 16, weight = FontWeight.Bold, lines = if (wide && !tall) 1 else 2, line = if (wide && tall) 27 else if (tall) 22 else 19, modifier = Modifier.padding(top = 3.dp, end = if (wide) (if (tall) 88 else 60).dp else 0.dp))
        if ((tall || wide) && !d.simple) T("${n0(food.kcal)} kcal, ${n0(food.proteinG)} g Eiweiß", 14.5, weight = FontWeight.Medium, lines = if (wide) 1 else 2, line = 18, modifier = Modifier.padding(end = if (wide) 80.dp else 0.dp))
        if ((tall || wide) && tonight && !d.simple) T("heute ${d.eatenOf()}", 14.5, weight = FontWeight.Medium, lines = 1, line = 18, modifier = Modifier.padding(end = if (wide) 80.dp else 0.dp))
        if (tall && wide) { Filler(); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tonight) { TileButton("So gegessen", Icons.Rounded.Check, Apricot, Ink) { acts.eatPlanned(next) }; TileButton("Doch anders", null, Ink.copy(alpha = .07f), Ink) { acts.open("other") } } else TileButton("Ändern", null, Ink.copy(alpha = .07f), Ink, onClick = plan)
        } }
    }
}

@Composable
private fun Ask(t: Tile<Brick>, d: Dash, acts: Acts, c: Color) {
    var q by rememberSaveable { mutableStateOf("") }
    val send = { if (q.isNotBlank() && !d.coachBusy) { acts.ask(q); q = "" } }
    if (t.w == 1) Kachel(c, t.kind.icon, t.kind.label, if (t.h > 1) "" else "Coach", big = 27, onClick = { acts.classic("coach") }, end = { Box(Modifier.align(Alignment.BottomEnd).padding(9.dp)) { AskButton("", d.coachBusy, acts, 42, 21, Ink, Color.White, 23) {} } }) {
        if (t.h > 1) Column(Modifier.weight(1f).padding(bottom = 44.dp), verticalArrangement = Arrangement.SpaceEvenly) { d.starters.take(2).forEach { s -> T("$s ›", 14.5, weight = FontWeight.Medium, lines = 2, line = 18, modifier = Modifier.fillMaxWidth().tile(Color.Transparent, 8, s) { acts.ask(s) }) } }
    }
    else Kachel(c, t.kind.icon, t.kind.label) {
        Row(Modifier.padding(top = 5.dp).fillMaxWidth().height(44.dp).tile(Area.COACH.tint, 22).padding(start = 15.dp, end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(q, { q = it }, d.starters.firstOrNull() ?: "Wie esse ich mehr Eiweiß?", Ink, Dim, 16, Modifier.weight(1f), onDone = send); AskButton(q, d.coachBusy, acts, 38, 19, Ink, Color.White, 21, send)
        }
        if (t.h > 1) Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) { d.starters.drop(1).take(2).forEach { s -> T("$s ›", 15, lines = 1, modifier = Modifier.fillMaxWidth().tile(Color.Transparent, 8, s) { acts.ask(s) }.padding(vertical = 5.dp)) } }
    }
}
