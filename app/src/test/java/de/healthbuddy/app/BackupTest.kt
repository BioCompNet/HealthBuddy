package de.healthbuddy.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

/** Umzug aufs neue Handy: alles drin, nichts doppelt, nichts überschrieben. Alle Werte sind erfunden. */
class BackupTest {
    @get:Rule val tmp = TemporaryFolder()

    private val min = 60_000L
    private val t = 1_700_000_000_000L
    private val food = SavedFood(t, 3600, "Skyr, 200 g", 126.0, 1, 22.0, 8.0, 0.4, 7.0)
    private val run = SavedWorkout(t, t + 30 * min, 3600, 56, "Laufen", 300.0, "workout-a")
    private val weight = SavedWeight(t, 3600, 80.5)
    private val data = HealthData(listOf(food), listOf(run), listOf(weight))

    private fun prefs(vararg v: Pair<String, Any>) = mapOf("healthbuddy" to mapOf(*v))
    private fun saved(vararg v: Pair<String, Any>) = DataBackup.parse(DataBackup.toJson(prefs(*v), null)).prefs.getJSONObject("healthbuddy")
    private fun merge(key: String, here: String, file: String) = DataBackup.mergePrefs(mapOf(key to here), saved(key to file))[key] as String

    @Test fun jeder_speicherort_ist_beruecksichtigt() {
        val src = File("src/main/java").walk().filter { it.extension == "kt" }.map { it.readText() }.toList()
        assertTrue(src.isNotEmpty())
        val used = src.flatMap { s -> Regex("getSharedPreferences\\(\"([^\"]+)\"").findAll(s).map { it.groupValues[1] } }.toSet()
        assertEquals("Neuer Speicher? In DataBackup.FILES oder NOT_SAVED eintragen", used, DataBackup.FILES.toSet() + DataBackup.NOT_SAVED)
        assertTrue("Neue Datenbank? In die Sicherung aufnehmen", src.none { "@Database" in it || "preferencesDataStore" in it })
        assertEquals("Neuer Ordner in filesDir? In die Sicherung aufnehmen", 1, src.sumOf { Regex("filesDir").findAll(it).count() })
    }

    @Test fun zip_hin_und_zurueck() {
        val old = tmp.newFolder("alt"); val new = tmp.newFolder("neu")
        val a = File(old, "2026-01-05_1.jpg").apply { writeText("bild a") }
        val b = File(old, "2026-02-05_2.jpg").apply { writeText("bild b") }
        File(new, a.name).writeText("schon da")
        val out = ByteArrayOutputStream()
        DataBackup.writeZip(out, DataBackup.toJson(prefs("age" to 40, "pace" to 0.5f, "plan_done" to true, "last" to 5L, "user_name" to "Ä"), data), listOf(a, b))
        var prefs: Map<String, Any> = emptyMap()
        val (content, photos) = DataBackup.readFile(ByteArrayInputStream(out.toByteArray()), new) { prefs = DataBackup.mergePrefs(emptyMap<String, Any>(), it.prefs.getJSONObject("healthbuddy")) }
        assertEquals(data, content.health)
        assertEquals(mapOf("age" to 40, "pace" to 0.5f, "plan_done" to true, "last" to 5L, "user_name" to "Ä"), prefs)
        assertEquals(1, photos)
        assertEquals("schon da", File(new, a.name).readText())
        assertEquals("bild b", File(new, b.name).readText())
        assertEquals(2, new.list()!!.size)
    }

    @Test fun sterne_beider_handys_bleiben() = assertEquals("run,swim,gym:A", merge("start_stars", "run,swim", "swim,gym:A"))

    @Test fun sport_anteil_bleibt_erhalten() =
        assertEquals(37, DataBackup.mergePrefs(mapOf("sport_credit" to 50), saved("sport_credit" to 37))["sport_credit"])

    @Test fun alte_json_sicherung_bleibt_lesbar() {
        val json = """{"app":"HealthBuddy","version":1,"prefs":{"healthbuddy":{"age":{"t":"i","v":40},"last_photo_id":{"t":"l","v":999},"asked_workout_perms":{"t":"b","v":true}}}}"""
        val (c, photos) = DataBackup.readFile(json.byteInputStream(), tmp.root) {}
        assertEquals(null, c.health)
        assertEquals(0, photos)
        // Foto-Nummer und Rechte-Merker des alten Handys gelten hier nicht
        assertEquals(mapOf<String, Any>("age" to 40), DataBackup.mergePrefs(emptyMap<String, Any>(), c.prefs.getJSONObject("healthbuddy")))
    }

    @Test fun fremde_dateien_aendern_nichts() {
        val zip = ByteArrayOutputStream().also { o -> java.util.zip.ZipOutputStream(o).use { it.putNextEntry(java.util.zip.ZipEntry("a.txt")); it.closeEntry() } }.toByteArray()
        for (bytes in listOf(zip, "hallo".toByteArray(), "{}".toByteArray(), ByteArray(0))) {
            var called = false
            assertThrows(IllegalArgumentException::class.java) { DataBackup.readFile(ByteArrayInputStream(bytes), tmp.root) { called = true } }
            assertFalse(called)
        }
    }

    @Test fun ki_schluessel_stehen_nie_in_der_datei() {
        val json = DataBackup.toJson(prefs("gemini_key" to "geheim1", "groq_key" to "geheim2"), data)
        assertFalse("geheim" in json)
        assertTrue(DataBackup.parse(json).hadKeys)
        val file = JSONObject("""{"gemini_key":{"t":"s","v":"fremd"}}""")
        assertTrue(DataBackup.mergePrefs(emptyMap<String, Any>(), file).isEmpty())
    }

    @Test fun zweites_einlesen_erzeugt_nichts_doppelt() {
        assertEquals(data, HealthBackup.missing(data, HealthData()))
        assertEquals(0, HealthBackup.missing(data, data).size)
        // zweimal dasselbe zur selben Zeit gegessen bleibt zweimal
        assertEquals(1, HealthBackup.missing(HealthData(listOf(food, food)), HealthData(listOf(food))).foods.size)
    }

    @Test fun hier_korrigiertes_essen_kommt_nicht_doppelt() {
        val edited = food.copy(time = t - t % min, name = "Skyr, 250 g", kcal = 158.0)
        assertEquals(0, HealthBackup.missing(HealthData(listOf(food)), HealthData(listOf(edited))).size)
        assertEquals(1, HealthBackup.missing(HealthData(listOf(food)), HealthData(listOf(food.copy(name = "Apfel, 200 g")))).size)
    }

    @Test fun kaputte_eintraege_blockieren_den_rest_nicht() {
        val o = HealthBackup.toJson(data)
        o.getJSONArray("foods").put(JSONObject().put("t", t)).put(JSONObject().put("t", t).put("kcal", -5))
        o.getJSONArray("workouts").put(JSONObject().put("a", t).put("b", t).put("type", 1))
        assertEquals(data, HealthBackup.fromJson(o))
    }

    @Test fun koerpermasse_werden_zusammengefuehrt() {
        fun m(id: Long, waist: Double) = """{"id":$id,"d":"2026-01-0$id","v":{"WAIST":$waist}}"""
        val r = JSONArray(merge("measurements", "[${m(1, 99.0)},${m(3, 97.0)}]", "[${m(1, 100.0)},${m(2, 98.0)}]"))
        assertEquals(listOf(1L, 3L, 2L), (0 until 3).map { r.getJSONObject(it).getLong("id") })
        assertEquals(99.0, r.getJSONObject(0).getJSONObject("v").getDouble("WAIST"), 0.0)
        assertEquals("[]", merge("measurements", "", "[]"))
    }

    @Test fun trinken_und_stueckgewichte_werden_zusammengefuehrt() {
        val d = LocalDate.now()
        assertEquals("$d=750;${d.minusDays(1)}=1500", merge("water_log", "$d=750", "$d=500;${d.minusDays(1)}=1500"))
        assertEquals(setOf("apfel=150.0", "ei=60.0"), merge("custom_pieces", "apfel=150.0", "apfel=120.0;ei=60.0").split(';').toSet())
    }

    @Test fun trainer_kommt_mit_und_behaelt_alle_laeufe() {
        fun log(start: Long) = de.healthbuddy.app.trainer.RunLog(start, de.healthbuddy.app.trainer.RunGoal.START, 0, 480_000, true)
        val s = de.healthbuddy.app.trainer.TrainerState(run = de.healthbuddy.app.trainer.RunGoal.START, runs = listOf(log(1_000)))
        val both = de.healthbuddy.app.trainer.TrainerState.fromJson(merge("trainer", s.toJson(), s.copy(runs = listOf(log(1_000), log(99_000_000))).toJson()))
        assertEquals(listOf(1_000L, 99_000_000L), both.runs.map { it.start })
    }

    @Test fun rueckmeldung_nennt_zahlen() {
        assertEquals("1 Essens-Eintrag, 1 Training, 1 Gewicht, 6 Körpermessungen, 0 Fotos.", BackupText.counts(data, 6, 0))
        assertEquals("Essen, Sport und Gewicht waren schon vollständig da.", BackupText.imported(HealthData(), 3))
        assertTrue("alten Handy" in BackupText.hint(0, 0, keysMissing = false, withoutHealth = true))
    }
}
