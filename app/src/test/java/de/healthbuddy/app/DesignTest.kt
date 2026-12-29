package de.healthbuddy.app

import de.healthbuddy.app.analysis.BodyStats
import de.healthbuddy.app.body.BodyMeasurement
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.QuickLine
import de.healthbuddy.app.food.Recipe
import de.healthbuddy.app.food.RecipeItem
import de.healthbuddy.app.goal.Sex
import de.healthbuddy.app.plan.BedReminder
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.Planner
import de.healthbuddy.app.plan.ShopGroup
import de.healthbuddy.app.plan.WeekPlan
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.design.Area
import de.healthbuddy.app.ui.design.Board
import de.healthbuddy.app.ui.design.Boards
import de.healthbuddy.app.ui.design.Brick
import de.healthbuddy.app.ui.design.pastDays
import de.healthbuddy.app.ui.design.sportOn
import de.healthbuddy.app.ui.design.stepsOn
import de.healthbuddy.app.ui.design.Tile
import de.healthbuddy.app.ui.design.TileKind
import de.healthbuddy.app.ui.design.splitLead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Logik hinter den vier Designs: Plan, Einkaufsliste, Kachelbrett, Eingabezeile. */
class DesignTest {
    private val mon = LocalDate.of(2026, 12, 28)
    private fun meal(name: String, day: LocalDate, done: Boolean = false) = PlanItem(0, day, PlanKind.MEAL, food = FoodTemplate(name, 500.0, 30.0), done = done)

    @Test fun plan_tauscht_zwei_abende() {
        val p = WeekPlan().put(meal("Lachs", mon)).put(meal("Suppe", mon.plusDays(1)))
        val q = p.move(p.dinner(mon)!!.id, mon.plusDays(1))
        assertEquals("Suppe", q.dinner(mon)!!.food!!.name)
        assertEquals("Lachs", q.dinner(mon.plusDays(1))!!.food!!.name)
        assertEquals(2, q.items.size)
    }

    @Test fun gegessenes_bleibt_liegen() {
        val p = WeekPlan().put(meal("Lachs", mon, done = true)).put(meal("Suppe", mon.plusDays(1)))
        assertEquals(p, p.move(p.dinner(mon.plusDays(1))!!.id, mon))
        assertEquals(p, p.move(p.dinner(mon)!!.id, mon.plusDays(3)))
    }

    @Test fun plan_uebersteht_speichern() {
        val p = Planner.suggest(WeekPlan(bedMin = 1330, persons = 2, bought = setOf("eier"), extra = listOf("Skyr")), mon, Planner.options(emptyList(), emptyList(), 600.0), 600.0, 2)
        assertEquals(p, WeekPlan.fromJson(p.toJson(), mon))
        assertEquals(WeekPlan(), WeekPlan.fromJson("kaputt"))
    }

    @Test fun vorschlag_fuellt_nur_leere_abende_und_verteilt_kraft() {
        val own = WeekPlan().put(meal("Pizza", mon.plusDays(2)))
        val p = Planner.suggest(own, mon, Planner.options(emptyList(), emptyList(), 600.0), 600.0, 2)
        val days = (0L..6L).map { mon.plusDays(it) }
        assertEquals("Pizza", p.dinner(mon.plusDays(2))!!.food!!.name)
        assertTrue(days.all { p.dinner(it) != null })
        assertEquals("jeden Abend etwas anderes", 7, days.map { p.dinner(it)!!.food!!.key }.toSet().size)
        val sport = days.filter { p.sport(it) != null }
        assertEquals(2, sport.size)
        assertTrue(java.time.temporal.ChronoUnit.DAYS.between(sport[0], sport[1]) >= 2)
        // schon gegessen: heute kein Abendessen mehr vorschlagen
        assertNull(Planner.suggest(WeekPlan(), mon, Planner.options(emptyList(), emptyList(), 600.0), 600.0, 0, dinnerDone = true).dinner(mon))
    }

    @Test fun einkaufsliste_rechnet_zusammen() {
        val r = Recipe(7, "Chili", 4.0, listOf(RecipeItem("Hackfleisch", 500.0, 900.0), RecipeItem("Paprika", 400.0, 120.0)))
        val lachs = Planner.BASICS.first { it.key == "lachs" }
        val p = WeekPlan(persons = 2, extra = listOf("Milch"))
            .put(PlanItem(0, mon, PlanKind.MEAL, food = lachs.food, source = "blachs"))
            .put(PlanItem(0, mon.plusDays(1), PlanKind.MEAL, food = r.template(1.0), source = "r7"))
            .put(meal("Döner", mon.plusDays(2)))
        val l = Planner.shopping(p, mon, listOf(r)).associateBy { it.name }
        assertEquals("300 g", l["Lachsfilet"]!!.amount)
        assertEquals("250 g", l["Hackfleisch"]!!.amount)
        assertEquals(ShopGroup.FRESH, l["Paprika"]!!.group)
        assertEquals(ShopGroup.COLD, l["Milch"]!!.group)
        assertEquals("2 Portionen", l["Döner"]!!.amount)
        assertEquals("1,3 kg", Planner.amountText("Kartoffeln", 1250.0))
        assertEquals("4 Stück", Planner.amountText("Eier", 200.0))
        assertTrue(Planner.shopping(p.done(p.dinner(mon)!!.id), mon, listOf(r)).none { it.name == "Lachsfilet" })
    }

    @Test fun grundgerichte_sind_plausibel() = Planner.BASICS.forEach { b ->
        assertTrue("${b.name}: ${b.food.kcal}", b.food.kcal in 300.0..750.0)
        val f = b.food
        assertEquals(b.name, f.kcal, f.proteinG * 4 + f.carbsG * 4 + f.fatG * 9, f.kcal * 0.15)
    }

    @Test fun brett_packt_dicht_und_uebersteht_speichern() {
        val b = Board.DEFAULT
        assertEquals(12, b.rows)
        assertEquals(b, Board.fromText(b.toText()))
        assertEquals(b, Board.fromText(""))
        val leer = TileKind.entries.fold(b) { x, k -> x.remove(k) }
        assertEquals(leer, Board.fromText(leer.toText()))
        val spots = b.add(TileKind.COACH).resize(TileKind.COACH).spots()
        val cells = spots.flatMap { s -> (0 until s.tile.w).flatMap { x -> (0 until s.tile.h).map { y -> (s.col + x) to (s.row + y) } } }
        assertEquals("keine Kachel liegt auf einer anderen", cells.size, cells.toSet().size)
        assertTrue(spots.all { it.col + it.tile.w <= 2 })
        assertEquals(TileKind.STEPS, b.place(TileKind.STEPS, .5f, .5f).tiles.first().kind)
        assertEquals(listOf(TileKind.WATER), Board.fromText("NEUEKACHEL:1x1,WATER:9x9").tiles.map { it.kind })
    }

    @Test fun jeder_bereich_hat_sein_eigenes_brett() {
        val b = Boards().with(Area.FOOD, Area.FOOD.start.remove(Brick.SHOP)).with(Area.BODY, Area.BODY.start.resize(Brick.FIGURE, 3))
        val c = Boards.fromText(b.toText())
        assertEquals(b, c)
        assertFalse(c.of(Area.FOOD).tiles.any { it.kind == Brick.SHOP })
        assertEquals(Area.SPORT.start, c.of(Area.SPORT))
        assertFalse(c.with(Area.FOOD, null).changed(Area.FOOD))
        assertEquals(Area.ALL.start, Boards.fromText("KAPUTT;ALL=").of(Area.ALL))
        Area.entries.forEach { a -> assertEquals(a.start.tiles.size, a.start.tiles.map { it.kind }.distinct().size) }
    }

    @Test fun koerperfett_nach_us_navy() {
        assertEquals(23.9, BodyStats.navyFat(Sex.MALE, 183.0, 40.0, 98.8, null)!!, .1)
        assertNull(BodyStats.navyFat(Sex.FEMALE, 170.0, 34.0, 80.0, null))
        assertNull(BodyStats.navyFat(Sex.MALE, 0.0, 40.0, 98.0, null))
    }

    private fun waist(day: Long, v: Double) = BodyMeasurement(day, mon.plusDays(day), mapOf(BodyPart.WAIST to v))

    @Test fun vorhersage_braucht_genug_messungen_und_wird_ungenauer() {
        val l = listOf(waist(-42, 104.0), waist(-28, 102.0), waist(-14, 100.0), waist(0, 98.0))
        assertNull(BodyStats.trend(l.drop(1), BodyPart.WAIST, mon))
        assertNull(BodyStats.trend(listOf(waist(-3, 99.0), waist(-2, 99.0), waist(-1, 98.0), waist(0, 98.0)), BodyPart.WAIST, mon))
        val t = BodyStats.trend(l, BodyPart.WAIST, mon)!!
        assertEquals(-1.0, t.perWeek, .001)
        val a = t.inDays(14); val b = t.inDays(84)
        assertEquals(96.0, a.mid, .001)
        assertTrue(b.high - b.low > a.high - a.low)
        assertEquals(-6.0, BodyStats.changes(l).single().diff, .001)
    }

    @Test fun vorhersagetage_enden_am_ziel_oder_nach_zwoelf_wochen() {
        assertEquals(listOf(0L, 14L, 28L, 42L, 56L, 70L, 84L), BodyStats.forecastDays(mon, null).map { it.toEpochDay() - mon.toEpochDay() })
        assertEquals(listOf(0L, 14L, 30L), BodyStats.forecastDays(mon, mon.plusDays(30)).map { it.toEpochDay() - mon.toEpochDay() })
    }

    @Test fun suchtext_beim_tippen() {
        assertEquals(QuickLine.Ask("skyr", null), QuickLine.ask("skyr")); assertEquals(QuickLine.Ask("skyr lidl", null), QuickLine.ask(" skyr lidl "))
        assertEquals(QuickLine.Ask("skyr", 200.0), QuickLine.ask("skyr 200 g")); assertEquals(QuickLine.Ask("skyr", 150.0), QuickLine.ask("skyr 150"))
        // „2“ sind Stück, keine Gramm; mehrere Sachen oder ein Buchstabe geben keine Vorschläge
        assertEquals(QuickLine.Ask("eier", null), QuickLine.ask("2 eier"))
        listOf("", "s", "lachs 150 kartoffeln 250").forEach { org.junit.Assert.assertNull(it, QuickLine.ask(it)) }
    }

    @Test fun eigenes_steht_vor_gegessenem() {
        val own = listOf(de.healthbuddy.app.food.OwnFood(1, "Skyr Mango", 80.0, 9.0))
        val eaten = listOf(de.healthbuddy.app.food.FoodTemplate("Skyr mit Apfel, 1 Schale", 220.0), de.healthbuddy.app.food.FoodTemplate("Skyr Mango, 200 g", 160.0, 18.0), de.healthbuddy.app.food.FoodTemplate("Linsensuppe", 390.0))
        assertEquals(listOf("Skyr Mango, 200 g", "Skyr mit Apfel, 1 Schale"), QuickLine.mine(QuickLine.Ask("skyr", null), own, eaten).map { it.name })
        assertEquals(80.0, QuickLine.mine(QuickLine.Ask("skyr mango", 100.0), own, eaten).first().kcal, 0.01)
    }

    @Test fun eingabezeile_wird_zerlegt() {
        assertEquals(listOf("lachs" to 150.0, "kartoffeln" to 250.0, "salat" to null), QuickLine.split("lachs 150 kartoffeln 250 salat").map { it.name to it.amount })
        assertEquals(listOf("eier" to 2.0, "brot" to 1.0), QuickLine.split("2 eier, 1 brot").map { it.name to it.amount })
        val skyr = OwnFood(1, "Skyr", 60.0, 10.0)
        assertEquals(120.0, QuickLine.resolve(QuickLine.split("skyr 200 g").single(), listOf(skyr), emptyList())!!.kcal, 0.5)
        assertNotNull(QuickLine.resolve(QuickLine.split("kartoffeln 250").single(), emptyList(), emptyList()))
        assertNull(QuickLine.resolve(QuickLine.split("xyzzy 100").single(), emptyList(), emptyList()))
    }

    @Test fun menge_aendert_werte_anteilig() {
        val a = Amounts(FoodTemplate("Lachs, 150 g", 300.0, 31.0))
        assertEquals("150 g", a.text)
        val b = a.with(300.0)
        assertEquals(600.0, b.kcal, 0.5)
        assertEquals("300 g", Amounts(b).text)
        assertEquals("Lachs", Amounts(b).base)
        assertEquals("1 Schale", Amounts(FoodTemplate("Salat, 1 Schale", 105.0, 2.0)).text)
        assertEquals("1 Portion", Amounts(FoodTemplate("Lachs mit Kartoffeln", 580.0, 38.0)).text)
        assertEquals(870.0, Amounts(FoodTemplate("Lachs mit Kartoffeln", 580.0, 38.0)).with(1.5).kcal, 0.5)
        // viele kleine Schritte dürfen nicht wegdriften
        var f = FoodTemplate("Lachs, 150 g", 300.0, 31.0)
        repeat(30) { f = Amounts(f).with(Amounts(f).count + 10) }
        repeat(30) { f = Amounts(f).with(Amounts(f).count - 10) }
        assertEquals(300.0, f.kcal, 1.0)
    }

    @Test fun erinnerung_auch_nach_mitternacht() {
        val now = LocalDateTime.of(2026, 12, 28, 22, 0)
        assertEquals(LocalDateTime.of(2026, 12, 29, 21, 40), BedReminder.next(22 * 60 + 10, now))
        assertEquals(LocalDateTime.of(2026, 12, 28, 23, 45), BedReminder.next(15, now))
    }

    @Test fun kernsatz_und_design_namen() {
        assertEquals("Lieber morgen." to "Ausgeruht schaffst du mehr.", splitLead("**Lieber morgen.** Ausgeruht schaffst du mehr."))
        assertEquals("", splitLead("Das hier ist ein sehr langer erster Satz, der als große Überschrift niemals auf den Bildschirm passen würde. Rest.").first)
        assertEquals(AppDesign.CLASSIC, AppDesign.of(""))
        assertEquals(AppDesign.CLASSIC, AppDesign.of("GIBTSNICHT"))
        assertEquals(AppDesign.KACHELRAD, AppDesign.of("WOCHENPLAN"))
        AppDesign.entries.forEach { assertEquals(it, AppDesign.of(it.name)) }
        assertFalse(AppDesign.entries.drop(1).any { it.scheme == null })
    }

    private val zone = java.time.ZoneId.systemDefault()
    private fun entry(day: LocalDate, h: Int, title: String) = WorkoutEntry(title + h, title, 0, day.atTime(h, 0).atZone(zone).toInstant(), day.atTime(h, 40).atZone(zone).toInstant(), true, kcal = 200.0)

    @Test fun vortage_zeigen_sport_ohne_doppelte() {
        val gestern = mon.minusDays(1)
        val d = de.healthbuddy.app.ui.design.Dash(
            today = mon, trainings = listOf(de.healthbuddy.app.analysis.Workout("Gym", "", gestern.atTime(18, 5), 40)),
            days = mapOf(gestern to DaySummary(steps = 9000, eatenKcal = 1800.0, workouts = listOf(entry(gestern, 18, "Gym"), entry(gestern, 7, "Laufen")))),
            workouts = listOf(entry(mon, 8, "Schwimmen")),
        )
        assertEquals(listOf("Laufen", "Gym"), d.sportOn(gestern).map { it.type })
        assertEquals(80, d.minutesOn(gestern))
        assertEquals(1800.0, d.eatenOn(gestern), 0.1)
        assertEquals(9000L, d.stepsOn(gestern))
        // heute ist noch nicht in der Auswertung, gehört aber trotzdem in die Liste
        assertEquals("Schwimmen", d.lastTraining!!.type)
        assertEquals(28, d.pastDays.size)
        assertEquals(mon, d.pastDays.last())
    }

    @Test fun fruehere_naechte_bleiben_ohne_die_letzte() {
        val n = de.healthbuddy.app.analysis.SleepNight(mon.minusDays(1), mon.minusDays(2).atTime(23, 0), mon.minusDays(1).atTime(6, 30))
        val d = de.healthbuddy.app.ui.design.Dash(today = mon, sleepMin = 400, sleep = null, nights = listOf(n))
        assertEquals(450, d.sleepOn(mon.minusDays(1)))
        assertEquals(400, d.sleepOn(mon))
    }

    @Test fun ueberblick_nennt_jedes_thema_auch_ohne_daten() {
        val l = de.healthbuddy.app.ui.design.glance(de.healthbuddy.app.ui.design.Dash(today = mon), de.healthbuddy.app.ui.design.Acts())
        assertEquals(listOf("Schlaf", "Sport", "Eiweiß", "Gewicht", "Stimmung", "Schritte", "Wasser", "Erholung", "Aktiv", "Ziel", "Woche"), l.map { it.label })
        // Modus ohne Zahlen: keine kcal und kein Eiweiß in Gramm
        val s = de.healthbuddy.app.ui.design.glance(de.healthbuddy.app.ui.design.Dash(today = mon, simple = true, protein = 50.0), de.healthbuddy.app.ui.design.Acts())
        assertTrue(s.none { "kcal" in it.value || it.value.endsWith(" g") })
    }

    @Test fun seitennamen_mit_datum() {
        assertEquals(mon, de.healthbuddy.app.ui.design.dateIn("day:2026-12-28"))
        assertNull(de.healthbuddy.app.ui.design.dateIn("nights"))
        assertNull(de.healthbuddy.app.ui.design.dateIn("day:kaputt"))
    }

    @Test fun groesse_setzen_laesst_den_rest_liegen() {
        val b = Board.DEFAULT.size(TileKind.SLEEP, 2, 2)
        assertEquals(2 to 2, b.tiles.first { it.kind == TileKind.SLEEP }.let { it.w to it.h })
        assertEquals(Board.DEFAULT.tiles.map { it.kind }, b.tiles.map { it.kind })
    }

    @Test fun ziehen_landet_unter_dem_finger() {
        // Neben eine große Kachel getauscht: Die Nachbarin rückt auf, nichts springt zurück
        val b = Board(listOf(Tile(Brick.FREE, 2, 2), Tile(Brick.WEIGHT), Tile(Brick.PROTEIN, 2, 2), Tile(Brick.WATER), Tile(Brick.STEPS)))
        val c = b.place(Brick.WEIGHT, 1.5f, 2.5f); val at = c.spots().associateBy { it.tile.kind }
        assertEquals(1 to 2, at.getValue(Brick.WEIGHT).let { it.col to it.row }); assertEquals(0 to 2, at.getValue(Brick.WATER).let { it.col to it.row })
        assertEquals(c.spots().toSet(), c.place(Brick.WEIGHT, 1.5f, 2.5f).spots().toSet()); assertEquals(b, b.place(Brick.WEIGHT, .5f, 2.5f))
        // Jede Kachel ist überall in der Nähe des Fingers und keine geht verloren
        Board.DEFAULT.tiles.forEach { t -> (0 until Board.DEFAULT.rows).forEach { y -> val x = Board.DEFAULT.place(t.kind, .5f, y + .5f); assertEquals(Board.DEFAULT.tiles.toSet(), x.tiles.toSet()); assertTrue(x.away(t.kind, .5f, y + .5f) <= Board.DEFAULT.away(t.kind, .5f, y + .5f)) } }
        // Ausgeblendete Kacheln behalten ihren Platz in der Liste
        assertEquals(listOf(Brick.WATER, Brick.FREE, Brick.WEIGHT), Board(listOf(Tile(Brick.WEIGHT), Tile(Brick.FREE), Tile(Brick.WATER))).like(Board(listOf(Tile(Brick.WATER), Tile(Brick.WEIGHT)))).tiles.map { it.kind })
    }

    @Test fun rad_halten_oeffnet_die_tage_des_bereichs() {
        val p = de.healthbuddy.app.ui.design.daysOf(Area.SLEEP, mon)
        assertEquals(Area.SLEEP, de.healthbuddy.app.ui.design.areaIn(p)); assertEquals(mon, de.healthbuddy.app.ui.design.dateIn(p))
        assertEquals("day:$mon", de.healthbuddy.app.ui.design.daysOf(Area.COACH, mon))
        assertEquals(Area.ALL, de.healthbuddy.app.ui.design.areaIn("day:$mon"))
        // Koerper: nur Tage mit Werten, jeder einmal
        val d = de.healthbuddy.app.ui.design.Dash(today = mon, weights = listOf(mon.minusDays(9) to 80.0, mon.minusDays(2) to 79.5), body = listOf(waist(-2, 90.0), waist(-5, 91.0)))
        assertEquals(listOf(mon.minusDays(9), mon.minusDays(5), mon.minusDays(2)), de.healthbuddy.app.ui.design.DAY_VIEWS.first { it.area == Area.BODY }.days(d))
    }
}
