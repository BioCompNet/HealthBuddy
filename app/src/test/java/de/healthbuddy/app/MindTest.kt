package de.healthbuddy.app

import de.healthbuddy.app.analysis.DayValue
import de.healthbuddy.app.analysis.IllnessAnalysis
import de.healthbuddy.app.mind.CycleAnalysis
import de.healthbuddy.app.mind.CyclePause
import de.healthbuddy.app.mind.DayNote
import de.healthbuddy.app.mind.EffectKind
import de.healthbuddy.app.mind.Feeling
import de.healthbuddy.app.mind.Flow
import de.healthbuddy.app.mind.MindData
import de.healthbuddy.app.mind.MindFacts
import de.healthbuddy.app.mind.MindLog
import de.healthbuddy.app.mind.MindSettings
import de.healthbuddy.app.mind.MoodAnalysis
import de.healthbuddy.app.mind.Symptom
import de.healthbuddy.app.mind.WellCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MindTest {
    private val today = LocalDate.of(2026, 12, 29)
    private fun bleed(from: String, days: Int) = LocalDate.parse(from).let { s -> (0L until days).map { DayNote(s.plusDays(it), flow = if (it == 0L) Flow.LIGHT else Flow.MEDIUM) } }
    /** Zyklen mit 28, 30 und 29 Tagen, zuletzt ab 11. Dezember. */
    private val cycles = bleed("2026-09-15", 5) + bleed("2026-10-13", 5) + bleed("2026-11-12", 5) + bleed("2026-12-11", 5)

    @Test fun tagebuch_hin_und_zurueck() {
        val log = MindLog().put(DayNote(today, 4, setOf(Feeling.CALM, Feeling.TIRED), 3, 2, "Treffen", listOf("Sonne"), "Arbeit", Flow.SPOT, setOf(Symptom.CRAMPS), 2, true, true)).put(WellCheck(today, listOf(2, 3, 3, 2, 3)))
        assertEquals(log, MindLog.fromJson(log.toJson()))
        assertEquals(65, log.lastCheck!!.score)
        assertTrue("leerer Tag verschwindet", log.put(DayNote(today)).days.isEmpty())
        assertEquals(MindLog(), MindLog.fromJson("kaputt"))
        assertEquals(1, MindLog.fromJson("""{"days":[{"d":"unsinn"},{"d":"2026-12-01","m":9,"f":["NEU"],"e":3}]}""").days.size)
        val s = MindSettings(false, false, true, true, true, true, CyclePause.NURSING)
        assertEquals(s, MindSettings.fromJson(s.toJson())); assertEquals(MindSettings(), MindSettings.fromJson(""))
    }

    @Test fun umzug_verliert_nichts() {
        val here = MindLog().put(DayNote(today, mood = 4)).put(WellCheck(today, listOf(4)))
        val file = MindLog().put(DayNote(today, mood = 1, energy = 2)).put(DayNote(today.minusDays(1), flow = Flow.LIGHT)).put(WellCheck(today, listOf(0)))
        val m = MindLog.merge(here, file)
        assertEquals(DayNote(today, mood = 4, energy = 2), m.on(today)); assertEquals(Flow.LIGHT, m.on(today.minusDays(1)).flow); assertEquals(listOf(WellCheck(today, listOf(4))), m.checks)
    }

    @Test fun zyklus_wird_als_zeitraum_geschaetzt() {
        val r = CycleAnalysis.analyze(cycles, today)
        assertEquals(listOf(28, 30, 29), r.lengths); assertEquals(19, r.day); assertEquals(29, r.length); assertEquals(5, r.periodLength)
        assertEquals(LocalDate.of(2027, 1, 7)..LocalDate.of(2027, 1, 11), r.next)
        assertFalse(r.bleeding); assertTrue(r.secondHalf); assertFalse(r.waterDays); assertEquals(0, r.lateDays)
        assertNull("nur auf Wunsch", r.fertile)
        val f = CycleAnalysis.analyze(cycles, today, fertile = true).fertile!!
        assertTrue(f.start < f.endInclusive && f.endInclusive < r.next!!.start)
        assertEquals(2, CycleAnalysis.analyze(cycles, LocalDate.of(2027, 1, 13)).lateDays)
    }

    @Test fun zyklus_raender() {
        val none = CycleAnalysis.analyze(emptyList(), today)
        assertNull(none.day); assertNull(none.next); assertFalse(none.own)
        val one = CycleAnalysis.analyze(bleed("2026-12-27", 3), today)
        assertEquals(3, one.day); assertTrue(one.bleeding); assertFalse(one.own); assertNull("läuft noch", one.periodLength)
        assertEquals("ohne eigene Zyklen breiter", 8, java.time.temporal.ChronoUnit.DAYS.between(one.next!!.start, one.next!!.endInclusive))
        assertNull("Schmierblutung ist keine Periode", CycleAnalysis.analyze(listOf(DayNote(today, flow = Flow.SPOT)), today).day)
        assertNull("zu lange her", CycleAnalysis.analyze(bleed("2026-05-01", 4), today).day)
        val pause = CycleAnalysis.analyze(cycles, today, pause = CyclePause.PREGNANT)
        assertNull(pause.day); assertNull(pause.next); assertFalse(pause.secondHalf)
        // Lücke von einem Tag trennt nicht, eine vergessene Periode macht keinen Riesenzyklus
        assertEquals(1, CycleAnalysis.periods(listOf(today, today.plusDays(2))).size)
        assertTrue(CycleAnalysis.analyze(bleed("2026-09-01", 4) + bleed("2026-12-11", 5), today).lengths.isEmpty())
    }

    @Test fun eigene_eintraege_gehen_vor_health_connect() {
        val other = mapOf(today to Flow.HEAVY, today.minusDays(1) to Flow.MEDIUM)
        assertEquals(2, CycleAnalysis.analyze(emptyList(), today, other).day)
        assertNull(CycleAnalysis.analyze(listOf(DayNote(today, flow = Flow.NONE), DayNote(today.minusDays(1), flow = Flow.NONE)), today, other).day)
    }

    @Test fun muster_vor_der_periode() {
        val notes = cycles + DayNote(LocalDate.of(2026, 11, 10), symptoms = setOf(Symptom.HEADACHE), energy = 2) + DayNote(LocalDate.of(2026, 12, 9), symptoms = setOf(Symptom.HEADACHE), energy = 1) + DayNote(LocalDate.of(2026, 10, 11), symptoms = setOf(Symptom.PIMPLES))
        val b = CycleAnalysis.analyze(notes, today).before!!
        assertEquals(setOf("Kopfweh", "wenig Energie"), b.what.toSet()); assertEquals(2, b.times); assertEquals(3, b.of)
        assertNull(CycleAnalysis.analyze(cycles, today).before)
    }

    @Test fun stimmung_und_schlaf() {
        val notes = (0L until 20).map { DayNote(today.minusDays(it), mood = if (it % 2 == 0L) 4 else 2, stress = if (it % 2 == 0L) 2 else 5) }
        val data = MindData(notes.associate { it.date to if (it.mood == 4) 450 else 330 }, emptyMap(), notes.filter { it.stress == 5 }.associate { it.date to 400.0 }, notes.map { it.date }.toSet())
        val r = MoodAnalysis.report(notes, data)
        assertEquals(EffectKind.SLEEP, r.best?.kind); assertEquals(4.0, r.best!!.high, .01); assertEquals(2.0, r.best!!.low, .01)
        assertNull("ohne Sporttage kein Vergleich", r.effects.firstOrNull { it.kind == EffectKind.SPORT })
        assertEquals(400.0, r.effects.first { it.kind == EffectKind.SNACKS }.diff, .01)
        val few = MoodAnalysis.report(notes.take(10), data)
        assertFalse(few.ready); assertEquals(4, few.missing); assertTrue(few.effects.isEmpty())
        assertNull("kein Unterschied, keine Aussage", MoodAnalysis.report(notes.map { it.copy(mood = 3) }, data).best)
    }

    @Test fun lange_unten() {
        assertTrue(MoodAnalysis.lowForLong((0L until 8).map { DayNote(today.minusDays(it), mood = 2) }, today))
        assertFalse(MoodAnalysis.lowForLong((0L until 5).map { DayNote(today.minusDays(it), mood = 1) }, today))
        assertFalse(MoodAnalysis.lowForLong((0L until 14).map { DayNote(today.minusDays(it), mood = 3) }, today))
        assertFalse("alte Tage zählen nicht", MoodAnalysis.lowForLong((20L until 30).map { DayNote(today.minusDays(it), mood = 1) }, today))
    }

    @Test fun ins_internet_geht_nur_erlaubtes() {
        val log = cycles.fold(MindLog()) { l, n -> l.put(n) }.put(DayNote(today, 2, setOf(Feeling.SAD), 2, 4, "GEHEIM", listOf("GEHEIM"), "GEHEIM", symptoms = setOf(Symptom.CRAMPS)))
        val c = CycleAnalysis.analyze(log.days.values, today)
        fun text(s: MindSettings, cloud: Boolean) = MindFacts.lines(log, c, s, today, cloud).joinToString("\n")
        assertEquals("", text(MindSettings(), true))
        val all = text(MindSettings(coachCloudMood = true, coachCloudCycle = true), true)
        assertTrue("Zyklustag 19." in all); assertFalse("Krämpfe" in all || "traurig" in all)
        assertFalse("Zyklus" in text(MindSettings(coachCloudMood = true), true)); assertFalse("Stimmung" in text(MindSettings(coachCloudCycle = true), true))
        assertTrue("Krämpfe" in text(MindSettings(), false)); assertEquals("", text(MindSettings(coachLocal = false), false))
        listOf(true, false).forEach { assertFalse("GEHEIM" in text(MindSettings(coachCloudMood = true, coachCloudCycle = true), it)) }
    }

    @Test fun zweite_zyklushaelfte_ist_keine_krankheit() {
        fun series(base: Double, now: Double) = (1L..20L).map { DayValue(today.minusDays(it), base + (it % 2) * .1) } + DayValue(today, now)
        val rest = series(58.0, 64.0); val temp = series(36.4, 36.95)
        assertNotNull(IllnessAnalysis.check(emptyList(), rest, temp, emptyList(), today))
        assertNull(IllnessAnalysis.check(emptyList(), rest, temp, emptyList(), today, secondHalf = true))
        assertNotNull("Fieber bleibt auffällig", IllnessAnalysis.check(emptyList(), series(58.0, 72.0), series(36.4, 38.2), emptyList(), today, secondHalf = true))
    }

    @Test fun frauen_sehen_den_zyklus_von_selbst() {
        assertTrue(MindSettings().showsCycle(true)); assertFalse(MindSettings().showsCycle(false)); assertFalse(MindSettings(cycleArea = false).showsCycle(true)); assertTrue(MindSettings(cycleArea = true).showsCycle(false))
    }
}
