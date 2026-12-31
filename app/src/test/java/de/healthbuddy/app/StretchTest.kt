package de.healthbuddy.app

import de.healthbuddy.app.stretch.Cue
import de.healthbuddy.app.stretch.Feel
import de.healthbuddy.app.stretch.Move
import de.healthbuddy.app.stretch.Program
import de.healthbuddy.app.stretch.Shot
import de.healthbuddy.app.stretch.StepKind
import de.healthbuddy.app.stretch.StretchPlan
import de.healthbuddy.app.stretch.StretchReminder
import de.healthbuddy.app.stretch.StretchState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StretchTest {
    private val s = StretchState()
    private val morning = StretchPlan(s, Program.MORNING)

    @Test fun ablauf_ist_lueckenlos_und_zaehlt_jede_seite() {
        morning.steps.zipWithNext().forEach { (a, b) -> assertEquals(a.to, b.from) }
        assertEquals(6, morning.steps.count { it.kind == StepKind.BREATH && it.move == Move.NECK })
        assertEquals(2, morning.steps.count { it.kind == StepKind.SWITCH })
        assertNull(morning.at(morning.total))
    }

    @Test fun programme_dauern_fuenf_bis_zehn_minuten() = (Program.entries - Program.OWN).forEach { assertTrue("$it ${s.minutes(it)}", s.minutes(it) in 5..10) }

    @Test fun atemrad_geht_auf_und_zu() {
        val b = morning.steps.first { it.kind == StepKind.BREATH }
        assertEquals(0f, Cue(b, b.from).open, .001f)
        assertEquals(1f, Cue(b, b.from + StretchPlan.IN).open, .001f)
        assertEquals("Einatmen" to 4, Cue(b, b.from).let { it.word to it.seconds })
        assertEquals("Ausatmen" to 6, Cue(b, b.from + StretchPlan.IN).let { it.word to it.seconds })
        assertEquals(1, Cue(b, b.to - 1).seconds)
    }

    @Test fun vor_und_zurueck_springen() {
        val second = morning.steps.first { it.index == 1 }.from
        assertEquals(second, morning.next(0))
        assertEquals(0L, morning.back(second + 1000))
        assertEquals(second, morning.back(second + 5000))
        assertEquals(morning.total, morning.next(morning.total - 1))
    }

    @Test fun zu_viel_macht_kuerzer_aber_nie_unter_zwei_atemzuege() {
        val less = (1..9).fold(s) { x, _ -> x.feel(Program.MORNING, Feel.HARD) }
        assertEquals(2, less.breaths(Program.MORNING, Move.NECK))
        assertEquals(s.minutes(Program.AFTER), less.minutes(Program.AFTER))
        assertTrue(s.feel(Program.MORNING, Feel.EASY).minutes(Program.MORNING) > s.minutes(Program.MORNING))
    }

    @Test fun vorschlag_passt_zur_lage() {
        val day = LocalDate.of(2026, 12, 31)
        assertEquals(Program.AFTER, Program.suggest(day.atTime(20, 0), day.atTime(18, 30)))
        assertEquals(Program.EVENING, Program.suggest(day.atTime(22, 0), day.atTime(18, 30)))
        assertEquals(Program.MORNING, Program.suggest(day.atTime(7, 0), null))
        assertEquals(Program.OFFICE, Program.suggest(day.atTime(14, 0), null))
        assertEquals(Program.BACK, Program.suggest(day.plusDays(2).atTime(14, 0), null))
        val at = { sport: String -> Program.suggest(day.atTime(20, 0), day.atTime(18, 30), sport) }
        assertEquals(listOf(Program.GYM, Program.GYM, Program.SWIM, Program.VOLLEY, Program.VOLLEY, Program.AFTER), listOf("Gym", "Krafttraining", "Schwimmen", "Volleyball", "Beachvolleyball", "Laufen").map(at))
    }

    @Test fun merken_und_sichern() {
        val day = LocalDate.of(2026, 12, 31)
        val a = s.copy(voice = false).toggle(Move.CHILD).toggle(Move.NECK).feel(Program.BACK, Feel.EASY).did(Program.BACK, day)
        assertEquals(a, StretchState.fromJson(a.toJson()))
        assertEquals(listOf(Move.NECK, Move.CHILD), a.own)
        assertEquals(s, StretchState.fromJson("kaputt"))
        val b = s.did(Program.MORNING, day.minusDays(1)).did(Program.MORNING, day.minusDays(10))
        assertEquals(2, StretchState.merge(a, b).week(day))
        assertEquals(1, a.week(day))
    }

    @Test fun erinnerung_kommt_zur_naechsten_uhrzeit() {
        val now = LocalDateTime.of(2026, 12, 31, 8, 0)
        assertEquals(LocalDateTime.of(2027, 1, 1, 7, 0), StretchReminder.next(7 * 60, now))
        assertEquals(LocalDateTime.of(2026, 12, 31, 9, 0), StretchReminder.next(9 * 60, now))
    }

    @Test fun puppe_geht_hinein_atmet_und_wechselt_die_seite() {
        val plan = StretchPlan(listOf(Move.CALF, Move.SHOULDERS)) { 1 }
        fun shot(ms: Long) = Shot.of(plan.at(ms)!!, ms)
        assertEquals(0f, shot(0).enter); assertEquals(1f, shot(StretchPlan.READY - 1).enter)
        val breath = plan.steps.filter { it.kind == StepKind.BREATH }
        assertEquals(Shot(1f, 0f, false, 1f), shot(breath[0].from))
        assertEquals(1f, shot(breath[0].from + StretchPlan.IN).breath)
        val swap = plan.steps.first { it.kind == StepKind.SWITCH }
        assertEquals(1f, shot(swap.from).enter); assertFalse(shot(swap.from).mirrored)
        assertEquals(Shot(1f, 0f, true, 1f), shot(swap.to - 1)); assertTrue(shot(breath[1].from).mirrored)
        // Schulterkreisen läuft weiter und nicht zurück
        val round = breath[2].from
        val way = (0 until 10_000L step 250).map { shot(round + it).breath }
        assertEquals(way.sorted(), way); assertTrue(way.last() > .98f)
    }

    @Test fun jede_uebung_hat_film_und_standbild() = Move.entries.forEach { m ->
        val dir = java.io.File("src/main/assets/dehnen"); val n = m.name.lowercase()
        assertTrue(n, java.io.File(dir, "$n.webp").length() > 1000)
        val data = java.io.File(dir, "$n.film").readBytes(); val b = java.nio.ByteBuffer.wrap(data)
        val count = b.int + b.int; repeat(4) { assertTrue(n, b.float in 0f..1f) }; assertTrue(n, count >= 24)
        assertEquals(n, data.size, 24 + 4 * count + (0 until count).sumOf { b.int })
    }
}
