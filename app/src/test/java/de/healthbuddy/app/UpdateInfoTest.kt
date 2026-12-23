package de.healthbuddy.app

import de.healthbuddy.app.update.UpdateInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class UpdateInfoTest {
    private val sha = "a".repeat(64)
    private fun json(url: String = UpdateInfo.BASE + "HealthBuddy-512.zip", sum: String = sha) =
        """{"code":512,"name":"0.3.0","url":"$url","sha256":"$sum","size":28400000,"builtAt":1798012800000,"title":"Scanner","notes":["Eins",""," ","Zwei"]}"""

    @Test fun liest_version() {
        val i = UpdateInfo.parse(json())!!
        assertEquals(512L, i.code)
        assertEquals("Scanner", i.title)
        assertEquals(listOf("Eins", "Zwei"), i.notes)
    }

    @Test fun lehnt_fremde_adresse_ab() {
        assertNull(UpdateInfo.parse(json(url = "https://example.com/HealthBuddy-512.zip")))
        assertNull(UpdateInfo.parse(json(url = "http://github.com/BioCompNet/HealthBuddy/releases/download/app/x.zip")))
    }

    @Test fun lehnt_kaputtes_ab() {
        assertNull(UpdateInfo.parse("Not Found"))
        assertNull(UpdateInfo.parse("{}"))
        assertNull(UpdateInfo.parse(json(sum = "abc")))
    }

    @Test fun pruefsumme() {
        val f = File.createTempFile("healthbuddy", ".bin").apply { writeText("abc"); deleteOnExit() }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", UpdateInfo.sha256(f))
    }
}
