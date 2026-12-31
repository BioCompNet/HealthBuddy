package de.healthbuddy.app

import java.time.LocalDate
import de.healthbuddy.app.gym.EgymScan
import de.healthbuddy.app.gym.GymPlan
import de.healthbuddy.app.gym.GymReport
import de.healthbuddy.app.gym.GymRun
import de.healthbuddy.app.gym.GymSession
import de.healthbuddy.app.gym.GymState
import de.healthbuddy.app.gym.Lift
import de.healthbuddy.app.gym.ScanRow
import de.healthbuddy.app.gym.SetDone
import de.healthbuddy.app.gym.Strength
import de.healthbuddy.app.gym.StrengthTest
import de.healthbuddy.app.gym.take
import de.healthbuddy.app.gym.tested
import de.healthbuddy.app.gym.time
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GymTest {
    private val t0 = 1_767_200_000_000L
    private fun session(start: Long, plan: GymPlan, kg: Double, n: Int = 10, lift: Lift = Lift.CHEST_PRESS) = GymSession(start, start + 40 * 60_000, plan, List(plan.rounds) { SetDone(lift, kg, n) })

    @Test fun drei_saetze_dann_die_naechste_uebung_mit_pause() {
        var r = GymState().begin(GymPlan.A, t0).run!!
        repeat(2) { r = r.add(40.0, 10, t0 + 60_000, 90_000); assertEquals(Lift.LEG_PRESS, r.lift) }
        assertEquals(3, r.round); assertEquals(t0 + 150_000, r.rest)
        r = r.add(40.0, 10, t0 + 200_000, 90_000)
        assertEquals(Lift.CHEST_PRESS, r.lift); assertEquals(1, r.round); assertFalse(r.complete)
    }

    @Test fun belegtes_geraet_ueberspringen_und_spaeter_nachholen() {
        var r = GymState().begin(GymPlan.A, t0).run!!.go(Lift.CHEST_PRESS)
        repeat(3) { r = r.add(20.0, 10, t0, 0) }
        assertEquals(Lift.ROW, r.lift)
        repeat(9) { r = r.add(20.0, 10, t0, 0) }
        assertEquals(Lift.LEG_PRESS, r.lift)
        repeat(3) { r = r.add(20.0, 10, t0, 90_000) }
        assertTrue(r.complete); assertEquals(0, r.rest); assertNull(r.next())
    }

    @Test fun zirkel_geht_runde_fuer_runde() {
        var r = GymRun(GymPlan.EGYM, t0, listOf(Lift.LEG_PRESS, Lift.CHEST_PRESS, Lift.ROW))
        val order = mutableListOf<Lift>()
        while (!r.complete) { order += r.lift; r = r.add(30.0, 15, t0, 90_000); assertEquals(0, r.rest) }
        assertEquals(listOf(Lift.LEG_PRESS, Lift.CHEST_PRESS, Lift.ROW, Lift.LEG_PRESS, Lift.CHEST_PRESS, Lift.ROW), order)
    }

    @Test fun ohne_plan_waehlt_man_jede_uebung() {
        var r = GymState().begin(GymPlan.FREE, t0).run!!
        assertNull(r.now); assertFalse(r.complete); assertEquals(r, GymState.fromJson(GymState(run = r).toJson()).run)
        r = r.go(Lift.SQUAT); repeat(3) { r = r.add(40.0, 10, t0, 0) }
        assertTrue(r.complete); r = r.go(Lift.ROW); assertEquals(Lift.ROW, r.lift); assertFalse(r.complete)
    }

    @Test fun zuruecknehmen() {
        val r = GymState().begin(GymPlan.A, t0).run!!; var x = r
        repeat(3) { x = x.add(40.0, 10, t0, 1000) }
        x = x.undo(); assertEquals(Lift.LEG_PRESS, x.lift); assertEquals(3, x.round); assertEquals(0, x.rest); assertEquals(r, r.undo())
    }

    @Test fun gewicht_vom_letzten_mal_egym_getrennt() {
        val s = GymState(sessions = listOf(session(t0, GymPlan.A, 45.0), session(t0 + 1, GymPlan.EGYM, 30.0)))
        assertEquals(45.0, s.preset(GymRun(GymPlan.A, t0, listOf(Lift.CHEST_PRESS))).kg, 0.0)
        assertEquals(30.0, s.preset(GymRun(GymPlan.EGYM, t0, listOf(Lift.CHEST_PRESS))).kg, 0.0)
        assertEquals(Lift.ROW.first, s.preset(GymRun(GymPlan.A, t0, listOf(Lift.ROW))).kg, 0.0)
    }

    @Test fun mehr_gewicht_erst_wenn_es_leicht_ging() {
        assertNull(GymState(sessions = listOf(session(t0, GymPlan.A, 45.0, 11))).raise(Lift.CHEST_PRESS, GymPlan.A))
        assertEquals(47.5, GymState(sessions = listOf(session(t0, GymPlan.A, 45.0, 12))).raise(Lift.CHEST_PRESS, GymPlan.A)!!, 0.0)
    }

    @Test fun auswertung_gegen_das_letzte_mal() {
        val a = session(t0, GymPlan.A, 45.0); val b = session(t0 + 86_400_000, GymPlan.A, 47.5)
        val r = GymReport(b, GymState(sessions = listOf(a, b)))
        assertEquals(1425.0, r.moved, 0.0); assertEquals(75.0, r.diff!!, 0.0); assertEquals(listOf(Triple(Lift.CHEST_PRESS, 45.0, 47.5)), r.best)
        assertNull(GymReport(a, GymState(sessions = listOf(a))).diff)
    }

    @Test fun plaene_wechseln_sich_ab() {
        assertEquals(GymPlan.A, GymState().suggest()); assertEquals(GymPlan.B, GymState(sessions = listOf(session(t0, GymPlan.A, 1.0))).suggest())
        assertEquals(GymPlan.EGYM, GymState(sessions = listOf(session(t0, GymPlan.EGYM, 1.0))).suggest())
    }

    @Test fun speichern_und_lesen_auch_mitten_im_training() {
        var s = GymState(sound = false, rest = 120, sessions = listOf(session(t0, GymPlan.A, 47.5))).toggle(GymPlan.A, Lift.PLANK).toggle(GymPlan.OWN, Lift.BICEPS).begin(GymPlan.A, t0 + 5)
        s = s.copy(run = s.run!!.add(42.5, 9, t0 + 9, 60_000))
        assertEquals(s, GymState.fromJson(s.toJson())); assertEquals(GymState(), GymState.fromJson("kaputt"))
        assertEquals(GymState(), GymState().begin(GymPlan.A, t0).finish())
        assertEquals(2, s.finish().sessions.size); assertNull(s.finish().run)
    }

    @Test fun sicherung_zaehlt_kein_training_doppelt() {
        val a = session(t0, GymPlan.A, 45.0); val b = session(t0 + 5, GymPlan.B, 45.0)
        assertEquals(listOf(a, b), GymState.merge(GymState(sessions = listOf(a)), GymState(sessions = listOf(a, b))).sessions)
    }

    @Test fun jede_uebung_ist_vollstaendig() {
        assertEquals(Lift.entries.mapNotNull { it.egym }.size, Lift.entries.mapNotNull { it.egym }.toSet().size)
        GymPlan.entries.forEach { p -> assertTrue(p.lifts.all { it in p.choice }) }
    }

    @Test fun krafttests_speichern_und_zusammenfuehren() {
        val d1 = LocalDate.of(2026, 9, 12); val d2 = LocalDate.of(2026, 12, 19)
        val a = GymState().tested(listOf(StrengthTest(d1, Lift.LEG_PRESS, 120.0), StrengthTest(d1, Lift.LAT_PULL, 60.0), StrengthTest(d2, Lift.LEG_PRESS, 130.0)))
        assertEquals(a, GymState.fromJson(a.toJson()))
        val b = a.tested(listOf(StrengthTest(d2, Lift.LEG_PRESS, 138.0)))
        assertEquals(3, b.tests.size); assertEquals(15.0, Strength(b.tests).percent!!, 1e-6); assertEquals(d2, Strength(b.tests).last)
        assertEquals(b.tests.toSet(), GymState.merge(b, a).tests.toSet()); assertNull(Strength(emptyList()).percent)
    }

    @Test fun eingelesenes_training_zaehlt_nur_einmal() {
        val day = LocalDate.of(2026, 12, 28); val scan = EgymScan(false, day, true, 27, listOf(ScanRow(Lift.LEG_PRESS, 97.0, 15, 2), ScanRow(Lift.LAT_PULL, 46.0), ScanRow(Lift.ABS)))
        val (s, e) = scan.time(t0 + 400 * 86_400_000L); assertEquals(27 * 60_000L, e - s)
        val g = GymState().take(scan, s, e)
        assertEquals(day, g.sessions.single().date); assertEquals(listOf(Lift.LEG_PRESS, Lift.LAT_PULL, Lift.LEG_PRESS, Lift.LAT_PULL), g.sessions.single().sets.map { it.lift })
        // zweites Bild vom selben Tag: ein Gerät berichtigt, eines dazu
        val h = g.take(scan.copy(rows = listOf(ScanRow(Lift.LAT_PULL, 47.0, 12, 1), ScanRow(Lift.ROW, 44.0, 15, 1))), 5, 6)
        val x = h.sessions.single(); assertEquals(s, x.start); assertEquals(listOf(47.0), x.of(Lift.LAT_PULL).map { it.kg }); assertEquals(2, x.of(Lift.LEG_PRESS).size); assertEquals(1, x.of(Lift.ROW).size)
    }
}
