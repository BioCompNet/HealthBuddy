package de.healthbuddy.app

import de.healthbuddy.app.update.Changelog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NewsTest {
    private val all = Changelog.items
    private val newest = all.filter { it.date == all.first().date }

    @Test fun liste_ist_sortiert_und_eindeutig() {
        assertEquals(all.map { it.date }.sortedDescending(), all.map { it.date })
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }

    @Test fun neue_installation_zeigt_nichts() = assertTrue(Changelog.unseen(null, freshInstall = true).isEmpty())

    @Test fun erstes_update_zeigt_nur_das_neueste_datum() = assertEquals(newest, Changelog.unseen(null, freshInstall = false))

    @Test fun uebersprungene_versionen_kommen_zusammen() {
        val seen = all.drop(4).map { it.id }.toSet()
        assertEquals(all.take(4), Changelog.unseen(seen, freshInstall = false))
        assertTrue(Changelog.unseen(all.map { it.id }.toSet(), freshInstall = false).isEmpty())
    }

    /** Wer NEUIGKEITEN.txt ändert, muss die Neuerung auch in Changelog eintragen. */
    @Test fun neuigkeiten_stehen_auch_in_der_liste() {
        val notes = File("../NEUIGKEITEN.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.drop(1)
        assertTrue(notes.isNotEmpty())
        notes.forEach { n -> assertTrue("Fehlt in Changelog (News.kt): $n", newest.any { n.startsWith(it.emoji) }) }
    }
}
