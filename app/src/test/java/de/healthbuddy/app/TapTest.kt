package de.healthbuddy.app

import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.ui.NavTrail
import de.healthbuddy.app.ui.weightProgressText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Weg durch die App (Zurück) und Texte der kleinen Fenster. */
class TapTest {
    private fun NavTrail.at() = here.tab to here.detail

    @Test fun zurueck_fuehrt_dorthin_wo_man_herkam() {
        // Heute -> Wochenbericht -> Verlauf (Balken) -> zurück -> zurück
        var n = NavTrail().go(0, "week").go(1, null)
        assertEquals(1 to null, n.at())
        n = n.back(); assertEquals(0 to "week", n.at())
        n = n.back(); assertEquals(0 to null, n.at())
        assertFalse(n.canGoBack)
        assertEquals(n, n.back())
    }

    @Test fun reiter_unten_vergisst_den_weg() {
        assertFalse(NavTrail().go(0, "sleep").go(2, null).start(1).canGoBack)
    }

    @Test fun gleiche_seite_zaehlt_nicht_doppelt() {
        val n = NavTrail().go(0, "trend")
        assertEquals(n, n.go(0, "trend"))
    }

    @Test fun neuer_besuch_hat_eigene_nummer_zurueck_behaelt_sie() {
        val sport = NavTrail().go(0, "sport")
        val again = sport.back().go(0, "sport")
        assertNotEquals(sport.here.id, again.here.id)
        assertEquals(sport.here.id, sport.go(0, "sleep").back().here.id)
        assertTrue(again.canGoBack)
    }

    @Test fun gewicht_text() {
        assertEquals("−9,4 kg seit Start · noch 1,6 kg bis zum Ziel", weightProgressText(86.6, 96.0, 85.0, GoalDirection.LOSE))
        assertEquals("noch 12,0 kg bis zum Ziel", weightProgressText(97.0, 96.0, 85.0, GoalDirection.LOSE))
        assertEquals("+2,0 kg seit Start · Ziel erreicht 🎉", weightProgressText(72.0, 70.0, 72.0, GoalDirection.GAIN))
        assertNull(weightProgressText(80.0, 0.0, 0.0, GoalDirection.LOSE))
    }
}
