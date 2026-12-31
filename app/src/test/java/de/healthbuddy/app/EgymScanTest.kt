package de.healthbuddy.app

import de.healthbuddy.app.food.TextRow
import de.healthbuddy.app.gym.EgymReader
import de.healthbuddy.app.gym.EgymScan
import de.healthbuddy.app.gym.Lift
import de.healthbuddy.app.gym.ScanRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Angenommene Anordnungen: Ein echtes Bildschirmfoto der EGYM-App lag beim Bauen nicht vor. */
class EgymScanTest {
    private val today = LocalDate.of(2026, 12, 31)
    private fun t(s: String, x: Int, y: Int, h: Int = 40) = TextRow(s, x, y, x + s.length * h / 2, y + h)
    private fun read(vararg r: TextRow) = EgymReader.read(r.toList(), today)!!

    @Test fun liste_mit_gewicht_rechts_und_runden_darunter() {
        val s = read(t("Training vom 28.12.2026", 60, 100), t("27 min · 6.240 kg bewegt", 60, 160), t("Beinpresse", 60, 300), t("97 kg", 900, 310), t("2 x 15", 60, 350, 30), t("Rückentrainer", 60, 450), t("44,5 kg", 900, 460), t("2 Runden, 12 Wdh.", 60, 500, 30))
        assertEquals(listOf(ScanRow(Lift.LEG_PRESS, 97.0, 15, 2), ScanRow(Lift.BACK, 44.5, 12, 2)), s.rows)
        assertFalse(s.test); assertEquals(LocalDate.of(2026, 12, 28), s.date); assertTrue(s.dated); assertEquals(27, s.minutes)
    }

    @Test fun kacheln_nebeneinander() {
        val s = read(t("Abduktor", 60, 300), t("Adduktor", 600, 302), t("50 kg", 60, 380, 60), t("55 kg", 600, 382, 60), t("Butterfly", 60, 600), t("Butterfly Reverse", 600, 600), t("30 kg", 60, 680, 60), t("20 kg", 600, 680, 60))
        assertEquals(mapOf(Lift.ABDUCTOR to 50.0, Lift.ADDUCTOR to 55.0, Lift.BUTTERFLY to 30.0, Lift.REVERSE_FLY to 20.0), s.rows.associate { it.lift to it.kg })
        assertTrue(s.rows.all { it.sure }); assertFalse(s.dated); assertEquals(today, s.date)
    }

    @Test fun saetze_einzeln_und_summe_zaehlt_nicht() {
        val s = read(t("Chest Press", 60, 300), t("42 kg x 15", 60, 360), t("42 kg x 13", 60, 420), t("+2 kg", 500, 360), t("Total moved 380 kg", 60, 480), t("Lat Pulldown", 60, 600), t("46 kg × 15", 60, 660), t("Gesamt", 60, 760), t("390 kg", 400, 760), t("1.260 kg", 60, 820))
        assertEquals(listOf(ScanRow(Lift.CHEST_PRESS, 42.0, 15, 2), ScanRow(Lift.LAT_PULL, 46.0, 15, null)), s.rows)
    }

    @Test fun unsicheres_wird_markiert() {
        val s = read(t("Bauchtrainer", 60, 300), t("30", 900, 300), t("Latzug", 60, 400), t("Rotator", 60, 500), t("20 kg", 900, 500), t("30 kg", 900, 540))
        assertEquals(listOf(30.0, null, 30.0), s.rows.map { it.kg }); assertTrue(s.rows.none { it.sure && it.kg != null })
        assertEquals(20.0, read(t("Rudern", 60, 300), t("20", 900, 300), t("kg", 945, 305, 30)).rows.single().takeIf { it.sure }!!.kg!!, 0.0)
    }

    @Test fun krafttest_und_daten() {
        assertTrue(read(t("Dein Krafttest", 60, 100), t("Leg Press 138 kg", 60, 300)).test)
        fun d(s: String) = EgymReader.dateIn(s, today)
        assertEquals(LocalDate.of(2026, 12, 19), d("Sa., 19. Dezember")); assertEquals(LocalDate.of(2026, 3, 5), d("Mar 5, 2026")); assertEquals(LocalDate.of(2025, 3, 2), d("2. März 2025"))
        assertEquals(LocalDate.of(2026, 12, 31), d("31.12. 18:20")); assertEquals(today.minusDays(1), d("Gestern, 18:20")); assertNull(d("42.5 kg")); assertNull(d("18:20"))
        assertEquals(LocalDate.of(2025, 5, 6), EgymReader.dateIn("6.5.", LocalDate.of(2026, 1, 3)))
    }

    @Test fun nur_egym_bilder_werden_abgezweigt() {
        fun fits(vararg r: TextRow) = EgymScan.fits(r.toList(), today)
        assertFalse(fits(t("200 g Mehl", 60, 100), t("1 kg Kartoffeln", 60, 160))); assertNull(EgymReader.read(emptyList(), today))
        assertFalse(fits(t("Beinpresse", 60, 100), t("90 kg", 600, 100))); assertTrue(fits(t("eGym", 60, 20), t("Beinpresse", 60, 100), t("90 kg", 600, 100)))
        assertTrue(fits(t("Beinpresse 90 kg", 60, 100), t("Latzug 40 kg", 60, 200), t("Rudern 40 kg", 60, 300)))
    }

    @Test fun zweites_bild_ergaenzt() {
        val a = EgymScan(false, today, false, null, listOf(ScanRow(Lift.ROW, 44.0), ScanRow(Lift.ABS, null, sure = false)))
        val b = EgymScan(false, today.minusDays(3), true, 25, listOf(ScanRow(Lift.ABS, 30.0), ScanRow(Lift.ROW, null), ScanRow(Lift.CALF, 60.0)))
        val s = a.plus(b); assertEquals(listOf(44.0, 30.0, 60.0), s.rows.map { it.kg }); assertEquals(today.minusDays(3), s.date); assertEquals(25, s.minutes)
    }
}
