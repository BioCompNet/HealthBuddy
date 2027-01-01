package de.healthbuddy.app

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.Bakery
import de.healthbuddy.app.food.Measures
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.QuickLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BakeryTest {
    private val lines = File("src/main/assets/baecker.tsv").readLines()
    init {
        Bls.load(File("src/main/assets/bls.tsv").readLines().asSequence())
        Bakery.load(lines.asSequence())
    }
    private fun names(q: String, n: Int = 3) = Bakery.search(q, n).map { it.name }

    @Test fun jede_zeile_hat_gueltige_werte() {
        val rows = lines.filter { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(rows.size, Bakery.size); assertEquals(rows.size, rows.map { it.substringBefore('|') }.toSet().size)
        rows.forEach { r ->
            val p = r.split('|'); val parts = p[3].split(',').map { it.trim().split(' ') }
            assertEquals(r, 100.0, parts.sumOf { it.getOrNull(1)?.toDouble() ?: 100.0 }, 0.001)
            if (parts.size > 1) assertTrue("Gemischtes braucht einen Hinweis: $r", p.getOrElse(4) { "" }.isNotBlank())
            val b = Bakery.named(p[0])!!
            assertTrue(r, b.kcal in 100.0..600.0 && b.sizes.all { it.grams in 20.0..800.0 })
        }
    }

    @Test fun findet_zopf_und_co() {
        assertEquals(listOf("Hefezopf", "Hefezopf mit Rosinen"), names("hefezopf", 2)); assertEquals("Marzipanzopf", names("marzipanzopf").first())
        assertEquals("Marzipanzopf", names("marzipan zopf").first()); assertEquals("Berliner", names("krapfen").first())
        assertEquals("Brötchen", names("semmel").first()); assertEquals("Laugenbrezel", names("breze").first())
        assertEquals(Bakery.size, names("bäcker", 999).size); assertEquals(names("hefezopf"), names("Bäcker Hefezopf"))
        assertTrue(names("skyr").isEmpty()); assertTrue(names("").isEmpty())
    }

    @Test fun allgemeine_lebensmittel_bleiben_oben() {
        listOf("hefezopf", "brötch", "brötchen", "croissant", "zopf").forEach { assertTrue(it, Bakery.meant(it)) }
        listOf("käse", "butter", "apfel", "milch", "nuss", "marzipan", "quark", "skyr", "pizza", "ei").forEach { assertFalse(it, Bakery.meant(it)) }
    }

    @Test fun marzipanzopf_ist_geschaetzt_und_zaehlt_in_scheiben() {
        val z = Bakery.named("marzipanzopf")!!
        assertEquals(380.0, z.kcal, 1.0); assertTrue(z.note.isNotEmpty()); assertTrue(Bakery.named("Hefezopf")!!.note.isEmpty())
        val t = QuickLine.portion(z.title, z.per100, QuickLine.usual(z))
        assertEquals("Marzipanzopf, 60 g", t.name); assertEquals(228.0, t.kcal, 1.0)
        val list = Measures.of(z.title, z)
        assertEquals(listOf("Scheibe", "½ Zopf", "ganzer Zopf"), list.map { it.label(1) }); assertEquals(listOf(60, 300, 600), list.map { it.grams.toInt() })
        assertEquals("2 Scheiben", list[0].text(2)); assertEquals("2 ganze Zöpfe", list[2].text(2))
        assertEquals("Marzipanzopf, 120 g", Measures.tap(Amounts(t), list[0], Measures.active(list, 60.0)).name)
        assertEquals(listOf("½ Stück", "Stück"), Measures.of("Zimtschnecke", Bakery.named("Zimtschnecke")).map { it.label(1) })
    }

    @Test fun mehrere_backwaren_werden_gemerkt() {
        val a = Bakery.named("Marzipanzopf")!!; val b = Bakery.named("Zimtschnecke")!!
        assertEquals(listOf(a.name, b.name), OwnFoods.fromPicked(emptyList(), listOf(a, b), setOf(OwnFoods.key(a.name), OwnFoods.key(b.name)), 1).map { it.name })
    }

    @Test fun getippte_zeile_kennt_den_baecker() =
        assertEquals("Marzipanzopf, 60 g", QuickLine.resolve(QuickLine.Part("marzipanzopf", null, null), emptyList(), emptyList())!!.name)
}
