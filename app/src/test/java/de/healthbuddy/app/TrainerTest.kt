package de.healthbuddy.app

import de.healthbuddy.app.analysis.Feel
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.WeekPlan
import de.healthbuddy.app.trainer.Drill
import de.healthbuddy.app.trainer.Pace
import de.healthbuddy.app.trainer.Pain
import de.healthbuddy.app.trainer.Part
import de.healthbuddy.app.trainer.RunClock
import de.healthbuddy.app.trainer.RunGoal
import de.healthbuddy.app.trainer.RunLevel
import de.healthbuddy.app.trainer.RunLog
import de.healthbuddy.app.trainer.RunPlan
import de.healthbuddy.app.trainer.SwimGoal
import de.healthbuddy.app.trainer.SwimLevel
import de.healthbuddy.app.trainer.SwimLog
import de.healthbuddy.app.trainer.SwimPlan
import de.healthbuddy.app.trainer.TrainerState
import de.healthbuddy.app.trainer.TrainerWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/** Lauf- und Schwimmtrainer: Pläne, Regeln, Wochenplan und die Uhr des Laufs. Alle Werte sind erfunden. */
class TrainerTest {
    private val mon = LocalDate.of(2027, 1, 4)
    private fun at(d: LocalDate, h: Int = 18) = d.atTime(h, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val start = TrainerState().startRun(RunGoal.START, RunLevel.NEW, at(mon.minusDays(1)))
    private fun TrainerState.did(day: Int, feel: Feel? = Feel.GOOD, pain: Pain? = Pain.NO, enough: Boolean = true) = mon.plusDays(day.toLong()).let { d -> ran(RunLog(at(d), run!!, runPlace(d).step, 480_000, enough, feel, pain)) }
    private fun TrainerState.step(day: Int) = runPlace(mon.plusDays(day.toLong())).step

    // ---- Lauf ----
    @Test fun ablauf_ist_lueckenlos_und_endet_mit_gehen() = RunGoal.entries.forEach { g -> g.steps.forEach { s ->
        val p = RunPlan(s)
        p.legs.zipWithNext().forEach { (a, b) -> assertEquals(a.to, b.from) }
        assertEquals(s.reps, p.legs.count { it.n > 0 }); assertEquals(Pace.WALK, p.legs.last().pace); assertNull(p.at(p.total))
        assertTrue("$g ${s.size}: ${p.minutes}", p.minutes in 20..65)
    } }

    @Test fun laufzeit_waechst_ohne_grosse_spruenge() {
        val m = RunGoal.START.steps.map { it.minutes }
        assertEquals(12, m.size); assertEquals(8.0, m.first(), .01); assertEquals(30.0, m.last(), .01)
        m.zipWithNext().forEach { (a, b) -> assertTrue("$a -> $b", b >= a && b - a <= 4) }
        assertEquals(m, RunGoal.KM5.steps.take(12).map { it.minutes })
    }

    @Test fun texte_unterwegs() {
        val p = RunPlan(RunGoal.START.steps[2]); val first = p.legs[1]
        assertEquals("Lauf 1 von 6", p.title(first)); assertEquals("dann 2 min gehen", p.then(first)); assertEquals("6 × 2 min", p.step.size)
        assertEquals("Lauf 1 von 6. Zwei Minuten laufen. So langsam, dass du noch reden kannst.", p.speech(first))
        assertEquals("Pause nach Lauf 1", p.title(p.legs[2])); assertEquals("dann bist du fertig", p.then(p.legs.last()))
        val long = RunPlan(RunGoal.START.steps.last()); val l = long.legs[1]
        assertEquals("Die Hälfte ist geschafft.", long.extra(l.from + l.ms / 2 - 100, l.from + l.ms / 2)); assertEquals("Noch eine Minute.", long.extra(l.to - 60_100, l.to - 60_000)); assertNull(long.extra(l.from + 5000, l.from + 5200))
    }

    @Test fun uhr_zaehlt_ueber_wechsel_pause_und_langen_schlaf_hinweg() {
        val p = RunPlan(RunGoal.START.steps[0]); var c = RunClock(p, at = 1000)
        c = c.tick(1000 + 330_000)                       // 5 min gehen, dann 30 s laufen, ohne einen einzigen Zwischenschritt
        assertEquals(330_000, c.ms); assertEquals(30_000, c.ran)
        c = c.pause(332_000); assertEquals(331_000, c.ms)
        c = c.tick(900_000); assertEquals(331_000, c.ms)
        c = c.resume(900_000).tick(910_000); assertEquals(341_000, c.ms); assertEquals(41_000, c.ran)
        c = c.skip(910_000); assertEquals(p.legs[1].to, c.ms); assertEquals("Übersprungenes zählt nicht", 41_000, c.ran)
        c = c.back(911_000); assertEquals(p.legs[1].from, c.ms)
        c = c.tick(99_000_000); assertTrue(c.over); assertEquals(p.total, c.ms); assertTrue(c.enough)
    }

    @Test fun nach_allen_laeufen_der_woche_geht_es_weiter() {
        val one = start.did(0); assertEquals(0, one.step(1)); assertEquals(1, one.runPlace(mon.plusDays(1)).done)
        assertEquals(1, one.did(3).step(4))
        assertEquals(0, one.copy(runWeek = 3).did(2).step(3))
    }

    @Test fun leicht_springt_vor_aber_nie_zweimal_hintereinander() {
        val a = start.did(0, Feel.EASY); assertEquals(1, a.step(1))
        val b = a.did(3, Feel.EASY); assertEquals("erst die Woche fertig machen", 1, b.step(4))
        assertEquals(2, b.did(7, Feel.EASY).step(8))
    }

    @Test fun hart_wiederholt_und_zweimal_hart_wird_leichter() {
        val s = start.did(0).did(3).did(7, Feel.HARD); assertEquals(1, s.step(8)); assertEquals(0, s.runPlace(mon.plusDays(8)).done)
        assertEquals(0, s.did(10, Feel.HARD).step(11))
    }

    @Test fun schmerz_haelt_an_bis_es_wieder_gut_ist() {
        val s = start.did(0).did(3).did(7, Feel.GOOD, Pain.YES)
        assertTrue(s.hurt); assertEquals(0, s.step(8))
        assertFalse(s.copy(healed = at(mon.plusDays(9))).hurt)
        assertFalse("ein wenig: leichter, aber keine Pause", start.did(0, pain = Pain.LITTLE).hurt)
    }

    @Test fun pause_steigt_leichter_wieder_ein_und_antwort_laesst_sich_aendern() {
        val s = start.did(0).did(3).did(7).did(10); assertEquals(2, s.step(11))
        assertEquals(1, s.step(10 + 12)); assertEquals(0, s.step(10 + 25)); assertEquals("nie unter null", 0, s.step(10 + 90))
        val changed = s.ran(s.runs.last().copy(feel = Feel.HARD)); assertEquals(4, changed.runs.size); assertEquals(1, changed.step(11))
    }

    @Test fun abgebrochener_lauf_zaehlt_nicht_und_ziel_wird_erreicht() {
        assertEquals(0, start.did(0, enough = false).runPlace(mon.plusDays(1)).done)
        var s = start; (0 until 24).forEach { s = s.did(it * 3) }
        assertTrue(s.runDone(mon.plusDays(70))); assertEquals("30 min", s.nextRun(mon.plusDays(70)).size)
        assertEquals("neues Ziel fängt neu an", 11, s.startRun(RunGoal.KM5, RunLevel.HALF, at(mon.plusDays(71))).step(72))
    }

    @Test fun vorschau_nennt_die_naechsten_laeufe() {
        assertEquals(listOf("8 × 1 min", "8 × 1 min", "6 × 1:30 min"), start.runAhead(mon, 3).map { it.size })
        val fast = start.startRun(RunGoal.FASTER, RunLevel.HALF, 0); assertEquals(listOf("6 × 1 min", "25 min", "8 × 1 min"), fast.runAhead(mon, 3).map { it.size })
    }

    // ---- Schwimmen ----
    @Test fun einheit_wie_im_entwurf() {
        val p = SwimPlan(SwimGoal.KM1, 2, SwimLevel.MIDDLE, false, Drill.CATCH_UP)
        assertEquals(1200, p.meters); assertEquals(listOf("200 m", "4 × 50 m", "6 × 100 m", "200 m"), p.sets.map { it.size })
        assertEquals("Ruhig, Abschlag, sechs Hunderter, locker", p.words); assertEquals("je 4 Bahnen", p.main.lanes(25)); assertEquals("je 1 Bahn", p.sets[1].lanes(50))
        assertEquals(1300, SwimPlan(SwimGoal.KM1, 2, SwimLevel.MIDDLE, true, Drill.CATCH_UP).meters)
        assertTrue(p.minutes(null) in 35..45)
    }

    @Test fun schwimmen_wird_langsam_mehr_und_endet_beim_ziel() = SwimGoal.entries.forEach { g -> SwimLevel.entries.forEach { l ->
        val m = (0 until g.size).map { SwimPlan(g, it, l, false, Drill.KICK).meters }
        m.zipWithNext().forEach { (a, b) -> assertTrue("$g $l $m", b <= a * 1.35) }
        assertTrue("$g $l $m", m.all { it in 400..2000 })
        if (g == SwimGoal.KM1) assertEquals(1000, SwimPlan(g, 7, l, true, Drill.KICK).main.total)
    } }

    @Test fun schwimmen_folgt_den_antworten() {
        val s = TrainerState(swim = SwimGoal.KM1)
        fun TrainerState.swam(day: Int, feel: Feel, part: Part = Part.ALL): TrainerState { val d = mon.plusDays(day.toLong()); val p = nextSwim(d); return swam(SwimLog(at(d), swim!!, p.step, p.meters, p.extra, part, feel)) }
        assertEquals(1, s.swam(0, Feel.GOOD).swimPlace(mon.plusDays(1)).step)
        assertEquals(0, s.swam(0, Feel.HARD).swimPlace(mon.plusDays(1)).step); assertEquals(0, s.swam(0, Feel.GOOD, Part.LESS).swimPlace(mon.plusDays(1)).step)
        val easy = s.swam(0, Feel.EASY).nextSwim(mon.plusDays(7)); assertTrue(easy.extra); assertEquals(1, easy.step); assertEquals(6, easy.main.reps)
        assertTrue("jedes Mal eine andere Technik", s.swimAhead(mon, 5).map { it.drill }.toSet().size == 5)
        var x = s; (0 until 8).forEach { x = x.swam(it * 7, Feel.GOOD) }; assertTrue(x.swimDone(mon.plusDays(55)))
    }

    // ---- Woche ----
    private val both = start.copy(swim = SwimGoal.KM1)
    private fun fill(p: WeekPlan, s: TrainerState, today: LocalDate, k: TrainerWeek.Known = TrainerWeek.Known(), again: Boolean = false) = TrainerWeek.fill(p, s, today, k, { 28 + it }, { 40 }, again = again)
    private fun WeekPlan.days(sport: String, from: LocalDate = mon) = items.filter { it.sport == sport && it.date < from.plusDays(7) && it.date >= from }.map { it.date.dayOfWeek }

    @Test fun woche_verteilt_laeufe_und_schwimmen_um_volleyball() {
        val k = TrainerWeek.Known(usual = mapOf(DayOfWeek.SUNDAY to "volleyball"), games = setOf("volleyball"))
        val p = fill(WeekPlan(), both, mon, k)
        assertEquals(2, p.days("laufen").size); assertEquals(1, p.days("schwimmen").size); assertEquals(2, p.days("laufen", mon.plusDays(7)).size)
        assertTrue("nach dem Spiel ist frei: ${p.items.map { it.date.dayOfWeek to it.sport }}", p.items.none { it.date.dayOfWeek == DayOfWeek.MONDAY || it.date.dayOfWeek == DayOfWeek.SUNDAY })
        val runs = p.items.filter { it.sport == "laufen" }.map { it.date }; runs.zipWithNext().forEach { (a, b) -> assertTrue(b >= a.plusDays(2)) }
        assertEquals("Dauer je Lauf", listOf(28, 29, 30, 31), p.items.filter { it.sport == "laufen" }.map { it.minutes })
        assertEquals("zweimal füllen ändert nichts", p, fill(p, both, mon, k))
    }

    @Test fun dreimal_laufen_passt_auch_und_eigenes_bleibt_stehen() {
        val gym = WeekPlan().put(PlanItem(0, mon.plusDays(1), PlanKind.SPORT, meal = 0, sport = "gym", minutes = 40))
        val p = fill(gym, both.copy(runWeek = 3), mon)
        assertEquals("gym", p.sport(mon.plusDays(1))?.sport); assertEquals(3, p.days("laufen").size); assertEquals(1, p.days("schwimmen").size)
        assertEquals("gym", fill(p, both, mon, again = true).sport(mon.plusDays(1))?.sport)
    }

    @Test fun verpasstes_verschwindet_und_die_restwoche_wird_nicht_vollgestopft() {
        val p = fill(WeekPlan(), both, mon); val late = fill(p, both, mon.plusDays(6))
        assertTrue(late.items.none { it.date < mon.plusDays(6) })
        assertTrue(fill(WeekPlan(), both, mon.plusDays(6)).items.count { it.date == mon.plusDays(6) } <= 1)
    }

    @Test fun schmerz_nimmt_die_laeufe_aus_der_woche() {
        val hurt = both.did(0, pain = Pain.YES); val p = fill(fill(WeekPlan(), both, mon), hurt, mon.plusDays(1))
        assertTrue(p.items.none { it.sport == "laufen" }); assertTrue(p.items.any { it.sport == "schwimmen" })
    }

    @Test fun freigehaltene_tage_bleiben_frei() {
        val p = fill(WeekPlan(), both, mon); val day = p.items.first { it.sport == "laufen" }.date
        val q = fill(p, both.keepFree(day, true, mon), mon, again = true)
        assertNull(q.sport(day)); assertEquals(2, q.days("laufen").size)
        assertTrue(both.keepFree(day, true, mon).keepFree(day, false, mon).off.isEmpty())
    }

    @Test fun gewohnte_spieltage_werden_erkannt() {
        val did = (0L..5L).associate { mon.minusDays(1).minusWeeks(it) to setOf("volleyball") } + (mon.minusDays(3) to setOf("volleyball"))
        assertEquals(mapOf(DayOfWeek.SUNDAY to "volleyball"), TrainerWeek.usual(did, setOf("volleyball"), mon))
    }

    // ---- Speichern ----
    @Test fun speichern_und_sichern() {
        val s = both.did(0, Feel.EASY).did(3, Feel.HARD, Pain.LITTLE).copy(pool = 50, voice = false, healed = 5, off = setOf(mon)).swam(SwimLog(at(mon), SwimGoal.KM1, 0, 1000, true, Part.MOST, Feel.GOOD))
        assertEquals(s, TrainerState.fromJson(s.toJson())); assertEquals(TrainerState(), TrainerState.fromJson("kaputt"))
        assertEquals(s, TrainerState.merge(TrainerState(), s))
        val other = TrainerState(run = RunGoal.FASTER).ran(RunLog(1, RunGoal.FASTER, 0, 5, true)); val m = TrainerState.merge(other, s)
        assertEquals(RunGoal.FASTER, m.run); assertEquals(3, m.runs.size); assertEquals(SwimGoal.KM1, m.swim)
    }
}
