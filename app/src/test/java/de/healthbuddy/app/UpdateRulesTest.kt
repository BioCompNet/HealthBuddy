package de.healthbuddy.app

import de.healthbuddy.app.update.UpdateRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class UpdateRulesTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 12, 28)
    private fun ms(day: Int, h: Int, m: Int) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()

    /** Morgens nachgesehen, abends kam die neue Version: beim nächsten Öffnen muss sie auffallen. */
    @Test fun sieht_am_selben_tag_wieder_nach() {
        assertTrue(UpdateRules.due(ms(28, 23, 20), ms(28, 9, 0)))
        assertFalse(UpdateRules.due(ms(28, 9, 5), ms(28, 9, 0)))
        assertTrue(UpdateRules.due(ms(28, 9, 0), 0))
        assertTrue("Uhr zurückgestellt", UpdateRules.due(ms(27, 9, 0), ms(28, 9, 0)))
    }

    @Test fun fragt_je_version_nur_einmal() {
        assertTrue(UpdateRules.shouldAsk(514, installed = 507, asked = 0))
        assertFalse(UpdateRules.shouldAsk(514, installed = 507, asked = 514))
        assertTrue(UpdateRules.shouldAsk(520, installed = 507, asked = 514))
        assertFalse(UpdateRules.shouldAsk(514, installed = 514, asked = 0))
    }

    @Test fun sagt_ob_das_nachsehen_geklappt_hat() {
        fun text(ok: Long, fail: Long) = UpdateRules.lastCheckText(ok, fail, today, zone)
        assertNull(text(0, 0))
        assertEquals("Zuletzt nachgesehen: heute 22:31", text(ms(28, 22, 31), 0))
        assertEquals("Zuletzt nachgesehen: 23.12. 08:05", text(ms(23, 8, 5), 0))
        assertEquals("Nachsehen hat zuletzt nicht geklappt (heute 12:10), davor gestern 18:02", text(ms(27, 18, 2), ms(28, 12, 10)))
        assertEquals("Nachsehen hat zuletzt nicht geklappt (heute 12:10)", text(0, ms(28, 12, 10)))
    }
}
