package de.healthbuddy.app

import de.healthbuddy.app.ai.OpenFoodFacts
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.QuickLine
import de.healthbuddy.app.food.Product
import de.healthbuddy.app.food.Products
import de.healthbuddy.app.food.ProductsInfo
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** Kleiner Auszug aus Open Food Facts (ODbL) im Format von scripts/build_products.py, bekannte Produkte zuerst. */
internal object ProductSamples {
    private val rows = """
        20005733|Walnusskerne naturbelassen|Alesto|L|712|15.5|3.7|69.1|3|30|200|
        3017620422003|Nutella|Ferrero||539|6.3|57.5|30.9|56.3|15|450|
        4056489000001|Skyr Vanille|Milbona|L|54|8.8|4.1|0.2|3.3|125|500|
        4056489000002|Skyr Natur|Milbona|L|62|11|4|0.2|4|125|500|
        4061458000001|Skyr|Milsani|A|65|11|4|0.5|4|100|500|
        4337256000001|Skyr Natur|ja!|R|64|11|4|0.2|4|150|150|
        4056489000003|Skyr Heidelbeere|Milbona|L|57|8.9|4.6|0.2|4.1|125|500|
        4337256000002|Zarte Haferflocken|ja!|R|372|13.5|58.7|7|0.7||500|
        4056489000004|Jasminreis|Golden Sun|L|350|7.1|78|0.6|||1000|
        4337256000003|Vollmilch 3,5 %|ja!|R|65|3.4|4.9|3.5|4.9|200|1000|1
        4061458000002|Ofenkäse|Hofburger|A|306|18|1|25.5|0.5||250|
        4056489000005|Lidl-freier Name|Testmarke||100|1|20|1||||
        21400001|Skyr Natur|Milprima|P|63|11|4|0.2|4||500|
        4316268000001|Skyr Pur|Gutes Land|N|62|11|4|0.2|4||500|
        4311501000001|Skyr Kirsche|Gut & Günstig|E|81|8.9|10|0.2|9||500|
        4311501000002|Rosinenzopf|Edeka Herzstücke|E|324|7.1|53|8.5|20||450|
    """.trimIndent().lines().map { it.replace('|', '\t') }

    fun pack(lines: List<String> = rows, count: Int = lines.size): ByteArray = ByteArrayOutputStream().also { o ->
        GZIPOutputStream(o).use { it.write(("#healthbuddy-produkte\t1\t2026-12-29\t$count\tQuelle\n" + lines.joinToString("") { l -> l + "\n" }).toByteArray(Charsets.ISO_8859_1)) }
    }.toByteArray()

    val products by lazy { Products.read(pack().inputStream()) }
}

class ProductsTest {
    private val p = ProductSamples.products
    private fun titles(q: String, limit: Int = 4, shop: String? = null) = p.search(q, limit, shop).map { it.title }

    @Test fun liest_alle_felder() {
        assertEquals(16, p.size); assertEquals("2026-12-29", p.date)
        assertEquals(Product("4337256000003", "Vollmilch 3,5 %", "ja!", listOf("Rewe"), 65.0, 3.4, 4.9, 3.5, 4.9, 200.0, 1000.0, true), p.byCode("04337256000003"))
        assertNull(p.byCode("433725600000")); assertNull(p.byCode(""))
    }

    @Test fun haendler_im_text_oder_als_filter() {
        assertEquals(setOf("Milbona Skyr Vanille", "Milbona Skyr Natur", "Milbona Skyr Heidelbeere"), titles("lidl skyr").toSet())
        assertEquals(listOf("Milsani Skyr"), titles("skyr", shop = "Aldi"))
        assertEquals("Lidl", Products.shopIn("Lidl Skyr")); assertNull(Products.shopIn("lidlose skyr"))
        assertEquals("Penny", Products.shopIn("penny joghurt")); assertEquals("Netto", Products.shopIn("Netto Skyr"))
        assertEquals(listOf("Milprima Skyr Natur"), titles("penny skyr")); assertEquals(listOf("Gutes Land Skyr Pur"), titles("skyr", shop = "Netto"))
        // Händler nur im Namen: kein Treffer für den Filter
        assertTrue(titles("name", shop = "Lidl").isEmpty())
    }

    @Test fun kurze_marke_ist_ein_ganzes_wort() {
        assertTrue(titles("ja", 10).none { "Jasmin" in it })
        assertEquals("ja! Zarte Haferflocken", titles("ja! haferflocken").first())
    }

    @Test fun umlaute_und_wortteile() {
        assertEquals(listOf("Hofburger Ofenkäse"), titles("ofenkäse")); assertEquals(titles("ofenkäse"), titles("OFENKASE"))
        assertEquals(listOf("Hofburger Ofenkäse"), titles("käse"))
        assertEquals("Ferrero Nutella", titles("nut").first())
        assertTrue(titles("skyr pizza").isEmpty()); assertTrue(titles("s").isEmpty()); assertTrue(titles("  ").isEmpty())
    }

    @Test fun marke_steht_nicht_doppelt() {
        fun title(brand: String, name: String) = Product("1", name, brand, emptyList(), 1.0, 1.0, 1.0, 1.0).title
        assertEquals("Lay's Chips", title("Lay's", "Lays Chips"))
        assertEquals("Capri-Sun Orange", title("Capri-Sun", "Capri Sun Orange"))
        assertEquals("Super Tictac Mix", title("Tic Tac", "Super Tictac Mix"))
        assertEquals("Milbona Skyr", title("Milbona", "Skyr"))
        assertEquals("Lay's Playsticks", title("Lay's", "Playsticks"))
        assertEquals("Coca-Cola", title("Coca-Cola", "Coca Cola"))
    }

    @Test fun grenze_wird_eingehalten() = assertEquals(2, titles("skyr", 2).size)

    @Test fun einheiten_von_der_packung() {
        fun units(code: String) = p.byCode(code)!!.units().map { it.singular to it.grams.toInt() }
        assertEquals(listOf("Portion" to 125, "Packung" to 500, "Gramm" to 1), units("4056489000001"))
        // Portion = Packung: nur einmal
        assertEquals(listOf("Packung" to 150, "Gramm" to 1), units("4337256000001"))
        // große Packung ohne Portion: Gramm zuerst, nicht 500 g Haferflocken vorschlagen
        assertEquals(listOf("Gramm" to 1, "Packung" to 500), units("4337256000002"))
        assertEquals("Milliliter", p.byCode("4337256000003")!!.units().last().singular)
    }

    @Test fun gewaehltes_produkt_kommt_naechstes_mal_zuerst() {
        val own = OwnFoods.put(emptyList(), p.byCode("4056489000001")!!.toOwn(1))
        assertEquals("Milbona Skyr Vanille", OwnFoods.search(own, "skyr").single().name)
        assertEquals("4056489000001", OwnFoods.byCode(own, "4056489000001")?.code)
    }

    @Test fun kaputte_dateien_werden_abgelehnt() {
        val ok = ProductSamples.pack()
        assertThrows(Exception::class.java) { Products.read(ok.copyOf(ok.size / 2).inputStream()) }
        assertThrows(IllegalArgumentException::class.java) { Products.read(ProductSamples.pack(count = 13).inputStream()) }
        assertThrows(IllegalArgumentException::class.java) { Products.read(ProductSamples.pack(count = 3).inputStream()) }
        val foreign = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write("<html>\n".toByteArray()) } }.toByteArray()
        assertThrows(IllegalArgumentException::class.java) { Products.read(foreign.inputStream()) }
    }

    @Test fun stand_von_github() {
        val sha = "a".repeat(64)
        assertEquals(ProductsInfo("2026-12-29", 5, 9, sha), ProductsInfo.parse("""{"date":"2026-12-29","count":5,"size":9,"sha256":"$sha"}"""))
        assertNull(ProductsInfo.parse("""{"date":"2026-12-29","count":5,"size":9,"sha256":"kurz"}""")); assertNull(ProductsInfo.parse("<html>"))
    }

    @Test fun gewaehltes_produkt_mit_menge_im_namen() {
        val skyr = p.byCode("4056489000001")!!
        val t = QuickLine.portion(skyr.title, skyr.per100, QuickLine.usual(skyr))
        assertEquals("Milbona Skyr Vanille, 125 g", t.name); assertEquals(67.5, t.kcal, 0.01); assertEquals(11.0, t.proteinG, 0.01)
        // die Menge lässt sich danach am Rad ändern
        assertEquals("Milbona Skyr Vanille, 200 g", Amounts(t).with(200.0).name); assertEquals(108.0, Amounts(t).with(200.0).kcal, 0.01)
    }

    @Test fun gemerkt_wird_nur_was_eingetragen_wird() {
        val a = p.byCode("4056489000001")!!; val b = p.byCode("4056489000002")!!
        val keys = setOf(OwnFoods.key(QuickLine.portion(a.title, a.per100, 150.0).key))
        val saved = OwnFoods.fromPicked(emptyList(), listOf(a, b, a), keys, 7)
        assertEquals(listOf(a.title), saved.map { it.name }); assertEquals(a.code, saved.single().code)
        assertTrue(OwnFoods.fromPicked(saved, listOf(a), keys, 8).isEmpty())
    }

    @Test fun ausgelieferte_datei_ist_in_ordnung() {
        val file = java.io.File("../produkte/produkte.tsv.gz")
        val info = ProductsInfo.parse(java.io.File("../produkte/produkte.json").readText())!!
        assertEquals(info.size, file.length()); assertEquals(info.sha256, de.healthbuddy.app.update.UpdateInfo.sha256(file))
        val all = Products.read(file.inputStream())
        assertEquals(info.count, all.size); assertEquals(info.date, all.date)
        Products.SHOPS.forEach { s -> assertTrue(s, all.search("skyr", 3, s).let { r -> r.size == 3 && r.all { s in it.shops } }) }
        assertTrue(all.search("nutella", 1).single().kcal in 500.0..580.0)
    }

    @Test fun online_nur_mit_vollstaendigen_werten() {
        val full = """{"code":"04056","product_name":"Skyr","product_name_de":"Skyr Natur","brands":"Milbona, Lidl","product_quantity":"500","nutriments":{"energy-kcal_100g":62,"proteins_100g":11,"carbohydrates_100g":4,"fat_100g":0.2}}"""
        val gap = """{"code":"4057","product_name":"Skyr","nutriments":{"energy-kcal_100g":62}}"""
        val r = OpenFoodFacts.parseList(JSONObject("""{"products":[$gap,$full,$full]}""")).single()
        assertEquals("Milbona Skyr Natur", r.title); assertEquals(listOf("Lidl"), r.shops); assertEquals(500.0, r.packG, 0.0); assertEquals("4056", r.code)
    }
}
