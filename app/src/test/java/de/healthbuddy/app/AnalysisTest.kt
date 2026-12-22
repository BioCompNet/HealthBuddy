package de.healthbuddy.app

import de.healthbuddy.app.analysis.SleepAnalysis
import de.healthbuddy.app.analysis.SportAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisTest {
    @Test fun schlaf() {
        val r = SleepAnalysis.analyze(AnalysisSamples.nights(), 45, AnalysisSamples.workoutDays)!!
        assertTrue(r.score in 0..100)
        assertTrue(r.efficiency in 0.8..1.0)
        assertEquals(1.0, r.deepShare + r.remShare + r.lightShare, 0.01)
        assertEquals(8.0, SleepAnalysis.durationGoal(13).low, 0.0)
        assertEquals(7.0, SleepAnalysis.durationGoal(45).low, 0.0)
    }

    @Test fun sport() {
        val r = SportAnalysis.analyze(AnalysisSamples.workouts(), AnalysisSamples.resting(), emptyList(), 45, AnalysisSamples.today)
        assertEquals(177, SportAnalysis.hrMaxFor(45, null))
        assertTrue(r.restingChange!! < -3)                 // Ruhepuls sinkt in den Beispieldaten
        assertTrue(r.progress.first { it.type == "Crosstrainer" }.let { it.firstAvgHr > it.lastAvgHr })
        assertTrue(r.acwr!! in 0.5..2.0)
        assertEquals(5, r.zones.size)
        assertTrue(r.zones.zipWithNext().all { (a, b) -> b.fromBpm == a.toBpm + 1 })
    }
}
