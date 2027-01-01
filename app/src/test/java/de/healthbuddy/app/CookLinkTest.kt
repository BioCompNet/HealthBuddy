package de.healthbuddy.app

import de.healthbuddy.app.food.AmountEdit
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.CookAmount
import de.healthbuddy.app.food.CookDraft
import de.healthbuddy.app.food.CookLink
import de.healthbuddy.app.food.CookMeal
import de.healthbuddy.app.food.Dishes
import de.healthbuddy.app.food.Extras
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.FoodTemplates
import de.healthbuddy.app.food.Macro
import de.healthbuddy.app.food.toTemplate
import de.healthbuddy.app.ui.design.CookView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Rezept-Link aus dem Kochbuch: lesen, ablehnen, umrechnen; Unbekanntes wird nirgends zu 0. */
class CookLinkTest {
    private val tacos = "healthbuddy://essen?v=1&name=Smash%20Burger%20Tacos&g=150&kcal=380&eiweiss=21.5&kh=15.7&zucker=2.1&fett=25.3&gesfett=9.4&ballast=0.8&salz=1.0"
    private val all = CookMeal("Smash Burger Tacos", 150.0, 380.0, 21.5, 15.7, 2.1, 25.3, 9.4, 0.8, 1.0)
    private fun ok(link: String) = (CookLink.parse(link) as CookLink.Result.Ok).meal
    private fun bad(link: String) = CookLink.parse(link) as CookLink.Result.Bad
    private fun with(field: String) = "healthbuddy://essen?v=1&name=Test&$field"
    private fun CookMeal.save(a: CookAmount) = entry(a, 3, Instant.EPOCH)

    @Test fun gueltiger_link() {
        assertEquals(all, ok(tacos))
        // aus HTML-Quelltext kopiert
        assertEquals(all, ok(tacos.replace("&", "&amp;")))
        assertEquals(all, ok(" $tacos\n"))
    }

    @Test fun nur_kochbuch_links_werden_abgefangen() {
        assertTrue(CookLink.isLink(tacos))
        listOf("4056489000001", "https://example.org/essen?v=1", "healthbuddy://anderes?v=1", "healthbuddy://essenx?v=1", "").forEach { assertFalse(it, CookLink.isLink(it)) }
    }

    @Test fun umlaute_und_sonderzeichen() {
        assertEquals("Käsespätzle mit Röstzwiebeln & Öl, süß 🌮", ok("healthbuddy://essen?v=1&kcal=1&name=K%C3%A4sesp%C3%A4tzle%20mit%20R%C3%B6stzwiebeln%20%26%20%C3%96l%2C%20s%C3%BC%C3%9F%20%F0%9F%8C%AE").name)
        // unkodiert, wie es manche Scanner liefern
        assertEquals("Grüne Soße", ok("healthbuddy://essen?v=1&name=Grüne Soße").name)
        assertEquals("A B C", ok("healthbuddy://essen?v=1&name=A%0AB%00%09C%E2%80%AE").name)
        bad("healthbuddy://essen?v=1&name=100%&kcal=1")
    }

    @Test fun name_hoechstens_200_zeichen() {
        assertEquals(200, ok("healthbuddy://essen?v=1&name=" + "a".repeat(300)).name!!.length)
        // ein Emoji an der Grenze wird nicht zerschnitten
        assertEquals("a".repeat(199), ok("healthbuddy://essen?v=1&name=" + "a".repeat(199) + "%F0%9F%8C%AE").name)
    }

    @Test fun fehlende_felder_bleiben_unbekannt() {
        val m = ok("healthbuddy://essen?v=1&name=Suppe&kcal=200&fett=0")
        assertEquals(CookMeal("Suppe", kcal = 200.0, fatG = 0.0), m)
        assertNull(m.times(1.5).proteinG)
        assertFalse(m.weighable)
        assertNull("Gramm ohne Gewicht", m.save(CookAmount(100.0, true)))
        val e = m.save(CookAmount(1.5))!!
        assertEquals(300.0, e.kcal, 1e-9)
        // Fett 0 ist bekannt, der Rest nicht
        assertEquals(Extras(unknown = setOf(Macro.PROTEIN, Macro.CARBS, Macro.SUGAR)), e.extra)
        assertEquals(CookMeal(null), ok("healthbuddy://essen?v=1&kcal=&name="))
    }

    @Test fun ohne_name_oder_kalorien_wird_nichts_gespeichert() {
        assertNull(ok(with("g=100")).save(CookAmount()))
        assertNull(ok("healthbuddy://essen?v=1&kcal=100").save(CookAmount()))
        val d = CookDraft(ok("healthbuddy://essen?v=1&fett=3"), 3, LocalDate.EPOCH)
        assertFalse(CookView(d).ready)
        assertFalse(CookView(d.copy(typedName = "Suppe")).ready)
        assertTrue(CookView(d.copy(typedName = "Suppe", typedKcal = "250")).ready)
        // was im Code steht, lässt sich nicht überschreiben
        assertEquals(380.0, CookDraft(all, 3, LocalDate.EPOCH, typedKcal = "1").meal(1.0).kcal!!, 0.0)
    }

    @Test fun unsinnige_zahlen() {
        listOf("-1", "NaN", "Infinity", "1e3", "1d", "0x10", "21,5", "abc", "1.2.3", ".", "%2B5", "١٢", "10000.1", "9".repeat(400)).forEach { n ->
            listOf("g", "kcal", "salz").forEach { k -> assertTrue("$k=$n", CookLink.parse(with("$k=$n")) is CookLink.Result.Bad) }
        }
        assertTrue("Fett" in bad(with("fett=-3")).message)
        assertTrue("10.000" in bad(with("kcal=10001")).message)
        assertEquals(10000.0, ok(with("kcal=10000")).kcal!!, 0.0)
        assertEquals(0.0, ok(with("zucker=0")).sugarG!!, 0.0)
        bad(with("kcal=100&kcal=900"))
        // Gewicht 0 ist erlaubt, damit lässt sich aber nicht in Gramm rechnen
        assertFalse(ok(with("g=0")).weighable)
    }

    @Test fun andere_versionen() {
        bad(tacos.replace("v=1", "v=2")).let { assertTrue("zu neu" in it.title); assertTrue("Version 2" in it.message) }
        listOf("v=0", "v=1.0", "v=", "v=abc", "v=99999999999999", "").forEach { assertTrue(it, CookLink.parse(tacos.replace("v=1", it)) is CookLink.Result.Bad) }
    }

    @Test fun umrechnen() {
        val half = all.save(CookAmount(0.5))!!
        assertEquals("Smash Burger Tacos, ½ Portion", half.name); assertEquals(190.0, half.kcal, 1e-9); assertEquals(0.5, half.extra!!.saltG!!, 1e-9)
        assertEquals("Smash Burger Tacos", all.save(CookAmount())!!.name)
        assertEquals(570.0, all.save(CookAmount(1.5))!!.kcal, 1e-9)
        val g = all.save(CookAmount(200.0, true))!!
        assertEquals("Smash Burger Tacos, 200 g", g.name); assertEquals(506.67, g.kcal, 0.01); assertEquals(12.53, g.extra!!.satFatG!!, 0.01)
        listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY).forEach { assertNull(all.save(CookAmount(it))) }
        assertEquals(CookAmount(225.0, true), CookAmount(1.5).switched(all)); assertEquals(CookAmount(1.5), CookAmount(230.0, true).switched(all))
        // mehr Salz, als Health Connect annimmt
        assertNull(all.copy(saltG = 300.0).save(CookAmount()))
        assertNotNull(all.copy(saltG = 300.0).save(CookAmount(0.5)))
    }

    @Test fun anzeige() {
        val v = CookView(CookDraft(all, 3, LocalDate.EPOCH, CookAmount(1.5)))
        assertEquals("1½ Portionen", "${v.number} ${v.unit}"); assertEquals("570 kcal, 225 g", v.sub)
        assertEquals("507 kcal, 1,3 Portionen", CookView(CookDraft(all, 3, LocalDate.EPOCH, CookAmount(200.0, true))).sub)
        assertEquals("½ Portion", CookView(CookDraft(all, 3, LocalDate.EPOCH, CookAmount(.5))).let { "${it.number} ${it.unit}" })
        assertEquals("unbekannt", CookView.gram(null)); assertEquals("0,0 g", CookView.gram(0.0))
        assertEquals(0.5, v.set(-3.0).amount.count, 0.0); assertEquals(10.0, v.set(99.0).amount.count, 0.0)
    }

    /** Merken, Menge ändern, Sicherung: Unbekanntes bleibt unbekannt, der Rest geht mit. */
    @Test fun unbekannt_ueberlebt_speichern() {
        val e = ok("healthbuddy://essen?v=1&name=Suppe&kcal=200&gesfett=2&salz=1.5").save(CookAmount())!!
        val t: FoodTemplate = e.toTemplate()
        assertEquals("Eiweiß unbekannt", t.proteinText)
        assertEquals(t, FoodTemplates.fromJson(FoodTemplates.toJson(listOf(t))).single())
        assertEquals(t.extra, Dishes.fromJson(Dishes.toJson(Dishes.merge(emptyList(), listOf(e)))).single().food.extra)
        val two = Amounts(t).with(2.0)
        assertEquals(3.0, two.extra!!.saltG!!, 1e-9); assertNull(two.extra!!.fiberG); assertEquals(t.extra!!.unknown, two.extra!!.unknown)
        assertEquals("Suppe", AmountEdit.split(two.name).base)
        val saved = HealthData(foods = listOf(SavedFood(1, 0, e.name, e.kcal, 3, extra = e.extra)))
        assertEquals(saved, HealthBackup.fromJson(HealthBackup.toJson(saved)))
        assertEquals(setOf(Macro.CARBS, Macro.FAT, Macro.SUGAR), e.extra!!.known(5.0, 0.0, 0.0, 0.0).unknown)
        // ältere Einträge ohne Zusatz bleiben, wie sie waren
        assertNull(FoodTemplates.fromJson("""[{"name":"Skyr","kcal":100}]""").single().extra)
    }

    /** Der Link öffnet die App, und der Haken ist der einzige Weg zum Speichern. */
    @Test fun link_ist_angemeldet() {
        val m = java.io.File("src/main/AndroidManifest.xml").readText()
        val f = m.split("<intent-filter>").single { "android:scheme=\"healthbuddy\"" in it }.substringBefore("</intent-filter>")
        listOf("android.intent.action.VIEW", "android.intent.category.DEFAULT", "android.intent.category.BROWSABLE", "android:host=\"essen\"").forEach { assertTrue(it, it in f) }
    }
}
