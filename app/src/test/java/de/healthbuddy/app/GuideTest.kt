package de.healthbuddy.app

import de.healthbuddy.app.ai.AiUnavailableException
import de.healthbuddy.app.ui.cleanKey
import de.healthbuddy.app.ui.guideWanted
import de.healthbuddy.app.ui.keyProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideTest {
    private fun wanted(hidden: Boolean = false, groq: String = "", allowed: Boolean = true, gemini: String = "") = guideWanted(hidden, groq, allowed, gemini)

    @Test fun kommt_ohne_schluessel() = assertTrue(wanted())
    @Test fun haekchen_schaltet_sie_ab() = assertFalse(wanted(hidden = true))
    @Test fun mit_schluessel_nicht_noetig() {
        assertFalse(wanted(groq = "gsk_x"))
        assertFalse(wanted(gemini = "AIza"))
    }

    /** Unter 18 ohne Bestätigung nutzt die App den Groq-Schlüssel nicht, also fehlt er noch. */
    @Test fun unter_18_ohne_eltern_haekchen() = assertTrue(wanted(groq = "gsk_x", allowed = false))

    @Test fun schluessel_ohne_leerraum() = assertEquals("gsk_ab", cleanKey(" gsk_\n ab\t"))

    @Test fun fehler_in_einfachen_worten() {
        assertTrue("Internet" in keyProblem(java.net.UnknownHostException("api.groq.com")))
        assertTrue("kennt diesen Schlüssel nicht" in keyProblem(AiUnavailableException("Groq: Schlüssel ungültig (Einstellungen prüfen).")))
    }
}
