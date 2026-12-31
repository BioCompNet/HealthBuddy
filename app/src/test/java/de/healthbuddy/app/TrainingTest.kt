package de.healthbuddy.app

import de.healthbuddy.app.analysis.Feel
import de.healthbuddy.app.analysis.Lap
import de.healthbuddy.app.analysis.Mood3
import de.healthbuddy.app.analysis.PlanType
import de.healthbuddy.app.analysis.Shape
import de.healthbuddy.app.analysis.SportAnalysis
import de.healthbuddy.app.analysis.SwimStyle
import de.healthbuddy.app.analysis.TrainingKind
import de.healthbuddy.app.analysis.TrainingNote
import de.healthbuddy.app.analysis.TrainingNotes
import de.healthbuddy.app.analysis.TrainingStats
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.analysis.startMs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Erfundene Trainings für Rechnungen und Bilder. */
internal object TrainingSamples {
    val today: LocalDate = LocalDate.of(2026, 12, 28)
    private val ago = listOf(80L, 66, 52, 45, 38, 30, 21, 11, 0)
    private fun pulse(n: Int, base: Int) = (0 until n).map { minOf(88 + it * 9, base) + (it * 7) % 13 + if (it > n * .85 && it < n - 2) 14 else 0 }
    val swim = ago.mapIndexed { i, d -> Workout("Schwimmen", "🏊", today.minusDays(d).atTime(17, 5), listOf(36, 37, 38, 39, 41, 39, 41, 40, 45)[i], 290 + i * 12, pulse(45, 126), distanceKm = listOf(1.0, 1.05, 1.1, 1.15, 1.25, 1.2, 1.3, 1.35, 1.5)[i], style = SwimStyle.CRAWL, laps = if (i == 8) List(60) { Lap(41 + it % 4, 25.0) } else emptyList()) }
    val run = ago.mapIndexed { i, d -> Workout("Laufband", "🏃", today.minusDays(d).atTime(6, 30), 35, 430 + i * 6, pulse(35, 138), 18 + i, distanceKm = 4.6 + i * .12) }
    val ball = ago.takeLast(6).mapIndexed { i, d -> Workout("Volleyball", "🏐", today.minusDays(d).atTime(19, 0), 75, 430, pulse(75, 112 + i * 8)) }
    val gym = ago.flatMapIndexed { i, d -> listOf(d, d + 3).take(if (i % 3 == 0) 1 else 2) }.sortedDescending().map { Workout("Gym", "🏋️", today.minusDays(it).atTime(11, 10), 40, 240, pulse(40, 108), strength = true) }
    val row = listOf(Workout("Rudergerät", "🚣", today.atTime(18, 0), 20, 170, pulse(20, 128), kcalEstimated = true))
    val zones = SportAnalysis.zones(180, 58)
    fun stats(l: List<Workout>, notes: TrainingNotes = TrainingNotes(), all: List<Workout> = l) = TrainingStats(l.last(), all, notes, zones, 58, 180, today)
}

class TrainingTest {
    private val s = TrainingSamples

    @Test fun schwimmen_tempo_vergleich_und_bestwerte() {
        val x = s.stats(s.swim)
        assertEquals(TrainingKind.SWIM, x.kind)
        assertEquals("1.500 m", x.dist(x.now.meters!!)); assertEquals("3:00", x.pace(x.now.kmh!!))
        assertEquals(Mood3.UP, x.paceVs!!.dir); assertTrue(x.longest)
        assertEquals("1.500 m", x.bestDistance!!.value); assertEquals("1.350 m", x.bestDistance!!.beforeText)
        assertEquals("2.000 m", x.milestone!!.title); assertEquals("noch 500 m", x.milestone!!.text)
        assertEquals(15, x.splits.size)
        assertNull("Puls im Wasser zählt nicht für den Fortschritt", x.samePulse)
    }

    @Test fun ohne_strecke_kein_tempo_mit_eigener_angabe_schon() {
        val l = s.swim.map { it.copy(distanceKm = null) }
        s.stats(l).let { assertNull(it.now.kmh); assertNull(it.milestone); assertNull(it.bestPace); assertTrue("Strecke" in it.more) }
        val x = s.stats(l, TrainingNotes().put(TrainingNote(l.last().startMs + 5 * 60_000, "Schwimmen", 1500)))
        assertEquals("3:00", x.pace(x.now.kmh!!))
    }

    @Test fun anderer_stil_wird_nicht_verglichen() {
        val l = s.swim.dropLast(1) + s.swim.last().copy(style = SwimStyle.BREAST)
        s.stats(l).let { assertNull(it.paceVs); assertNull(it.paceProgress); assertFalse(it.fastest) }
    }

    @Test fun erstes_mal_zeigt_keinen_fortschritt() {
        val x = s.stats(s.row)
        assertTrue(x.first); assertNull(x.minutesVs); assertNull(x.distProgress); assertNull(x.loadVs)
        assertEquals("Dein erstes Mal in den letzten 12 Wochen.", x.headline())
    }

    @Test fun laufen_gleicher_puls() = s.stats(s.run).let { assertTrue(it.samePulse!!.change > .2); assertTrue(it.recovery!!.change > 0); assertEquals(0, it.splits.size) }

    @Test fun vorschlag_folgt_den_regeln() {
        val x = s.stats(s.swim)
        val p = x.next(Shape())
        assertEquals(PlanType.FASTER, p.type); assertTrue(p.day > s.today)
        assertEquals(p.day.plusDays(1), x.next(Shape(busy = setOf(p.day))).day)
        assertEquals(PlanType.REST, x.next(Shape(ill = true, tired = true)).type)
        assertEquals(PlanType.EASY, x.next(Shape(tired = true)).type)
        val hard = TrainingNotes().put(TrainingNote(s.swim.last().startMs, "Schwimmen", feel = Feel.HARD))
        assertEquals(PlanType.EASY, s.stats(s.swim, hard).next(Shape()).type)
        // nie mehr als etwa ein Zehntel dazu
        listOf(s.swim, s.run, s.ball, s.gym, s.row).forEach { l -> val y = s.stats(l); assertTrue(y.next(Shape()).minutes <= l.takeLast(4).map { it.minutes }.average() * 1.15 + 5) }
    }

    @Test fun kein_text_mit_null() = listOf(s.swim, s.run, s.ball, s.gym, s.row).flatMap { l -> l.indices.map { l.take(it + 1) } }.forEach { l ->
        val x = s.stats(l, all = l); val p = x.next(Shape())
        (listOf(x.headline(), x.good, x.more, p.title, p.why, p.size, x.milestone?.title.orEmpty(), x.inReach?.text.orEmpty()) + p.steps.map { it.first + it.second }).forEach { assertFalse(it, "null" in it || "NaN" in it || "-" in it.replace("-mal", "")) }
    }

    @Test fun angaben_ueberstehen_speichern_und_sicherung() {
        val a = TrainingNotes().put(TrainingNote(10_000_000, "Schwimmen", 1500, SwimStyle.CRAWL, Feel.GOOD, 25))
        assertEquals(a, TrainingNotes.fromJson(a.toJson())); assertTrue(TrainingNotes.fromJson("kaputt").list.isEmpty())
        val b = TrainingNotes().put(TrainingNote(10_000_000, "Schwimmen", 900)).put(TrainingNote(90_000_000, "Laufband", 5000))
        val file = JSONObject().put("training_notes", JSONObject().put("t", "s").put("v", b.toJson()))
        val m = TrainingNotes.fromJson(DataBackup.mergePrefs(mapOf("training_notes" to a.toJson()), file)["training_notes"] as String)
        assertEquals(listOf(1500, 5000), m.list.map { it.meters })
        assertTrue(a.put(a.list[0].copy(meters = null, style = null, feel = null)).list.isEmpty())
    }
}
