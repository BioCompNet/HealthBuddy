package de.healthbuddy.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.AppTheme
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.design.Acts
import de.healthbuddy.app.ui.design.Area
import de.healthbuddy.app.ui.design.Brick
import de.healthbuddy.app.ui.design.BrickBody
import de.healthbuddy.app.ui.design.DesignPage
import de.healthbuddy.app.ui.design.DesignText
import de.healthbuddy.app.ui.design.Outfit
import de.healthbuddy.app.ui.design.RAD_STYLE
import de.healthbuddy.app.ui.design.Tile
import de.healthbuddy.app.ui.design.TileKind
import de.healthbuddy.app.ui.design.fits
import de.healthbuddy.app.ui.design.openTile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Tippt jede Kachel in jeder Größe an, auch alles, was darin antippbar ist, und prüft, wohin es führt. */
class TileLinkTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, maxPercentDifference = 100.0)

    @After fun back() { AppTheme.design = AppDesign.CLASSIC }

    private val d = DesignSamples().mind()
    private val today = d.today

    private fun recorder(to: MutableList<String>) = Acts(
        open = { to += "open:$it" }, classic = { to += "classic:$it" }, tab = { t, s -> to += "tab:$t:$s" }, back = { to += "back" }, menu = { to += "menu" },
        eat = { to += "eat" }, eatOn = { _, x -> to += "eatOn:$x" }, sportOn = { to += "sportOn:$it" }, recipes = { to += "recipes" }, fridge = { to += "fridge" }, basket = { to += "basket" },
        editFood = { to += "editFood" }, deleteFood = { to += "deleteFood" }, ownFoods = { to += "ownFoods" }, ideas = { to += "ideas" }, streakInfo = { to += "streakInfo" }, medalInfo = { to += "medalInfo" },
        stepDone = { to += "stepDone" }, otherStep = { to += "otherStep" }, water = { to += "water" }, waterInfo = { to += "waterInfo" }, stepsInfo = { to += "stepsInfo" }, dayInfo = { to += "open:day:$it" },
        todayInfo = { to += "todayInfo" }, weightInfo = { to += "weightInfo" }, addSport = { _, _ -> to += "addSport" }, session = { to += "session" }, ask = { to += "ask" }, askVoice = { to += "askVoice" },
        plan = { to += "plan" }, eatPlanned = { to += "eatPlanned" }, explain = { _, t, _ -> to += "explain:$t" }, bedReminder = { to += "bedReminder" },
    )

    private fun clicks(n: SemanticsNode, to: MutableList<() -> Unit>) {
        // Textfelder nehmen beim Antippen nur den Cursor an
        if (n.config.getOrNull(SemanticsActions.SetText) == null) n.config.getOrNull(SemanticsActions.OnClick)?.action?.let { a -> to += { a() } }
        n.children.forEach { clicks(it, to) }
    }

    private fun tapAll(name: String, content: @Composable () -> Unit) {
        val found = mutableListOf<() -> Unit>()
        paparazzi.snapshot(name) { HealthBuddyTheme {
            val view = LocalView.current as ViewRootForTest
            Box(Modifier.drawWithContent { drawContent(); found.clear(); clicks(view.semanticsOwner.unmergedRootSemanticsNode, found) }) { content() }
        } }
        assertTrue("$name: nichts zum Antippen gefunden", found.isNotEmpty())
        found.toList().forEach { it() }
    }

    /** Erlaubte Ziele; ein Eintrag mit „*“ am Ende gilt für alles, was so anfängt. */
    private val food = "open:day@FOOD:$today"
    private val allowed: Map<Brick, List<String>> = mapOf(
        Brick.FREE to listOf("todayInfo", "eat", food), Brick.MEALS to listOf("eat", food), Brick.PLANNED to listOf("open:plan", "open:other", "plan", "eatPlanned"),
        Brick.PROTEIN to listOf("classic:protein", "basket", "eat"), Brick.WATER to listOf("waterInfo", "water"), Brick.SHOP to listOf("open:shop"), Brick.FRIDGE to listOf("fridge", "recipes"),
        Brick.IDEAS to listOf("ideas", "basket", "eat"), Brick.WEEK to listOf("classic:week"), Brick.RECIPES to listOf("recipes"), Brick.PRODUCTS to listOf("ownFoods"), Brick.FASTING to listOf("classic:fasting"),
        Brick.SPORT to listOf("go:SPORT", "session"), Brick.SPORTWEEK to listOf("classic:sport"), Brick.STRENGTH to listOf("classic:sport", "session"), Brick.TRAININGS to listOf("open:trainings", "session"),
        Brick.NEXT to listOf("open:plansport", "addSport"), Brick.STEPS to listOf("stepsInfo"), Brick.ACTIVE to listOf("classic:sport"), Brick.RECOVERY to listOf("classic:recovery"),
        Brick.SLEEP to listOf("go:SLEEP", "classic:sleep"), Brick.HYPNO to listOf("classic:sleep"), Brick.DEEP to listOf("classic:sleep"), Brick.REM to listOf("classic:sleep"), Brick.PULSE to listOf("classic:sleep"),
        Brick.BED to listOf("open:bed", "bedReminder"), Brick.NIGHTS to listOf("open:nights*"),
        Brick.FIGURE to listOf("open:measure*"), Brick.WEIGHT to listOf("go:BODY", "weightInfo"), Brick.BELLY to listOf("open:measure:WAIST"), Brick.FAT to listOf("open:measure", "explain:Fettanteil"), Brick.MUSCLE to listOf("explain:*"),
        Brick.STATS to listOf("go:STATS"), Brick.FORECAST to listOf("open:forecast"), Brick.SIZES to listOf("open:measure*", "tab:2:null"), Brick.PHOTOS to listOf("classic:photos"), Brick.RATIO to listOf("explain:Bauch und Größe", "open:measure*"),
        Brick.GIRTHS to listOf("tab:2:null", "open:measure"), Brick.LOST to listOf("classic:trend"), Brick.BUTTER to listOf("explain:So viel Butter"), Brick.CURVE to listOf("classic:trend"),
        Brick.DAY to listOf("classic:coach", "plan", "open:plan"), Brick.STEP to listOf("stepDone", "otherStep"), Brick.STREAK to listOf("streakInfo"), Brick.ASK to listOf("classic:coach", "ask", "askVoice"),
        Brick.KNOW to listOf("classic:coach"), Brick.MEDAL to listOf("medalInfo"),
        Brick.MOOD to listOf("open:moodadd*"), Brick.MOODWEEK to listOf("open:moodadd*", "open:day@MOOD:$today"), Brick.ENERGY to listOf("open:moodadd"), Brick.STRESS to listOf("open:moodadd"), Brick.GOODFOR to listOf("open:moodwhy"),
        Brick.BREATHE to listOf("open:breathe"), Brick.HELP to listOf("open:good"), Brick.CHECK to listOf("open:check"), Brick.PRIVACY to listOf("open:mindata"),
        Brick.CYCLE to listOf("open:cycleadd", "open:cyclecal"), Brick.CYCWEIGHT to listOf("explain:Gewicht und Zyklus"), Brick.APPETITE to listOf("explain:Hunger und Zyklus"), Brick.CYCLEN to listOf("open:cyclecal"),
        Brick.PERIOD to listOf("open:cyclecal"), Brick.BEFORE to listOf("open:cycleadd"), Brick.CYCCAL to listOf("open:cyclecal"),
        Brick.DAYS to listOf("open:day:*"), Brick.COSTS to listOf("tab:3:costs"), Brick.STRETCH to listOf("open:stretch*"), Brick.GYM to listOf("open:gym*"), Brick.RUN to listOf("open:run"), Brick.SWIM to listOf("open:swim"), Brick.NOW to listOf("open:stretch*", "open:gym*", "open:run*", "open:swim*"),
    )
    private fun fits(got: String, ok: List<String>) = ok.any { if (it.endsWith("*")) got.startsWith(it.dropLast(1)) else got == it }

    @Test fun jede_kachel_fuehrt_zum_passenden_ziel() {
        AppTheme.design = AppDesign.KACHELRAD
        val wrong = mutableListOf<String>()
        listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2, 2 to 3).forEach { (w, h) ->
            val all = Brick.entries.filter { it.fits(d) && h <= it.maxH }.flatMap { k -> (listOf(Area.ALL) + Area.entries.filter { a -> a.start.tiles.any { it.kind == k } }).distinct().map { a -> Triple(k, a, mutableListOf<String>()) } }
            tapAll("verknuepfungen_${w}x$h") { DesignText(Outfit, RAD_STYLE.ink) { Column(Modifier.verticalScroll(rememberScrollState())) { all.forEach { (k, a, got) ->
                Box(Modifier.size((w * 190).dp, (h * 107 - 10).dp)) { BrickBody(Tile(k, w, h), a, d, recorder(got)) { got += "go:$it" } }
            } } } }
            all.forEach { (k, a, got) ->
                val ok = if (k == Brick.DAYS && a == Area.FOOD) listOf("open:day@FOOD:*") else allowed.getValue(k)
                if (got.isEmpty()) wrong += "$k ${w}x$h in $a: nichts antippbar"
                got.filterNot { fits(it, ok) }.distinct().forEach { wrong += "$k ${w}x$h in $a: $it" }
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    /** Jede Kachel mit Mahlzeiten nennt „X von Y kcal“, jede Sportkachel die Schritte, in jeder Größe. */
    @Test fun kalorien_und_schritte_stehen_immer_da() {
        AppTheme.design = AppDesign.KACHELRAD
        val missing = mutableListOf<String>()
        fun texts(n: SemanticsNode): List<String> = n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty().map { it.text } + n.children.flatMap { texts(it) }
        val days = listOf("" to d, "_leer" to d.copy(foods = emptyList(), eaten = 0.0, workouts = emptyList()))
        days.forEach { (name, x) -> listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2, 2 to 3).forEach { (w, h) ->
            listOf(Brick.FREE, Brick.MEALS, Brick.PROTEIN, Brick.SPORT, Brick.SPORTWEEK).filter { h <= it.maxH && (it != Brick.PROTEIN || h > 1) }.forEach { k ->
                var seen = ""
                paparazzi.snapshot("immer_${k.name.lowercase()}_${w}x$h$name") { HealthBuddyTheme { val view = LocalView.current as ViewRootForTest
                    Box(Modifier.size((w * 190).dp, (h * 107 - 10).dp).drawWithContent { drawContent(); seen = texts(view.semanticsOwner.unmergedRootSemanticsNode).joinToString(" ") }) { DesignText(Outfit, RAD_STYLE.ink) { BrickBody(Tile(k, w, h), Area.ALL, x, Acts()) {} } }
                } }
                val want = if (k == Brick.SPORT || k == Brick.SPORTWEEK) "8.432" else x.eatenOf().substringAfter(" ")
                if (want !in seen) missing += "$k ${w}x$h$name: „$want“ fehlt in $seen"
            }
        } }
        assertEquals("", missing.joinToString("\n"))
    }

    /** Ein vergangener Tag zeigt nur Eigenes: nichts springt zu den Werten von heute. */
    @Test fun vergangene_tage_bleiben_bei_ihrem_tag() {
        val past = today.minusDays(1)
        val ofToday = setOf("todayInfo", "stepsInfo", "classic:protein", "classic:sport", "eat")
        val wrong = mutableListOf<String>()
        AppDesign.entries.drop(1).forEach { x -> AppTheme.design = x
            (listOf("day:$past") + listOf("FOOD", "SPORT", "SLEEP", "BODY").map { "day@$it:$past" }).forEach { p ->
                val got = mutableListOf<String>()
                tapAll("verknuepfungen_${x.name.lowercase()}_${p.substringBefore(':').replace("@", "_")}") { DesignPage(x, p, d, recorder(got)) }
                got.filter { it in ofToday }.distinct().forEach { wrong += "$x $p: $it" }
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test fun kleine_bausteine_fuehren_zum_selben_thema() {
        fun of(k: TileKind) = mutableListOf<String>().also { openTile(k, d, recorder(it)) }.single()
        assertEquals("todayInfo", of(TileKind.KCAL))
        assertEquals("open:week", of(TileKind.WEEK))
        assertEquals(food, of(TileKind.MEALS))
        assertEquals("open:trainings", of(TileKind.TRAININGS))
        assertEquals("tab:3:costs", of(TileKind.COSTS))
    }
}
