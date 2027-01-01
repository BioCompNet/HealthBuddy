package de.healthbuddy.app.food

import de.healthbuddy.app.ai.NutritionTable
import java.io.InputStream
import java.text.Normalizer
import java.util.zip.GZIPInputStream

/** Ein verpacktes Produkt aus dem Supermarkt; Nährwerte je 100 g oder 100 ml. */
data class Product(
    val code: String,
    val name: String,
    val brand: String,
    /** Händler, falls bekannt (siehe [Products.SHOPS]). */
    val shops: List<String>,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val sugarG: Double = 0.0,
    /** Portion laut Packung, 0 = unbekannt. */
    val servingG: Double = 0.0,
    /** Inhalt der ganzen Packung, 0 = unbekannt. */
    val packG: Double = 0.0,
    val liquid: Boolean = false,
    /** Übliche Größen loser Ware („Scheibe“, „ganzer Zopf“), leer bei Verpacktem. */
    val sizes: List<PortionUnit> = emptyList(),
    /** Woraus die Werte geschätzt sind, leer bei Packungs- und Durchschnittswerten. */
    val note: String = "",
) {
    /** „Milbona Skyr Vanille“; die Marke nur, wenn sie nicht schon im Namen steht. */
    val title: String get() {
        if (brand.isBlank() || Products.fold(name).contains(Products.fold(brand))) return name
        // „Lays Chips“ von „Lay's“ oder „Capri Sun Orange“ von „Capri-Sun“: dieselbe Marke, nur anders geschrieben
        val b = plain(brand); val words = name.split(' ').filter { it.isNotBlank() }
        if (b.isNotEmpty()) for (i in words.indices) for (j in i + 1..minOf(words.size, i + 5)) if (words.subList(i, j).joinToString("") { plain(it) } == b)
            return if (i == 0) (listOf(brand) + words.drop(j)).joinToString(" ") else name
        return "$brand $name"
    }
    val unit: String get() = if (liquid) "ml" else "g"
    internal val per100 get() = NutritionTable.Per100(kcal, proteinG, carbsG, fatG, sugarG)

    /** Was man wohl auf einmal isst: Portion laut Packung oder eine kleine Packung; null, wenn unklar. */
    val usualG: Double? get() = servingG.takeIf { it >= 2 && (it != packG || it <= SMALL_PACK) } ?: packG.takeIf { it in 2.0..SMALL_PACK }

    /** Portion und Packung vom Etikett, dazu Gramm oder Milliliter. Vorne steht, was vorgeschlagen wird. */
    fun units(): List<PortionUnit> {
        val base = if (liquid) PortionUnit("Milliliter", "Milliliter", 1.0) else PortionUnit("Gramm", "Gramm", 1.0)
        if (sizes.isNotEmpty()) return sizes + base
        // Dieselbe Menge nicht zweimal anbieten („1 Portion (500 g)“ bei einem 500-g-Becher)
        val serving = servingG.takeIf { it >= 2 && it != packG }?.let { PortionUnit("Portion", "Portionen", it) }
        val pack = packG.takeIf { it >= 2 }?.let { PortionUnit("Packung", "Packungen", it) }
        // ein Kilo Haferflocken isst niemand auf einmal
        return if (serving == null && packG > SMALL_PACK) listOfNotNull(base, pack) else listOfNotNull(serving, pack, base)
    }

    fun toOwn(id: Long) = OwnFood(id, title, kcal, proteinG, carbsG, sugarG, fatG, code)

    private companion object {
        const val SMALL_PACK = 250.0
        fun plain(s: String) = Products.fold(s).filter { it in 'a'..'z' || it in '0'..'9' }
    }
}

/**
 * Supermarkt-Produkte zum Tippen ohne Internet: Auszug aus Open Food Facts (Lizenz ODbL), gebaut mit
 * scripts/build_products.py. Die Datei liegt getrennt von der App (siehe [ProductStore]) und ist nach
 * Bekanntheit sortiert. Damit das Suchen bei jedem Buchstaben schnell bleibt, liegt alles in zwei
 * Byte-Feldern; ein [Product] entsteht erst für die Treffer.
 */
class Products private constructor(
    /** Stand der Daten, z. B. „2026-12-29“. */
    val date: String,
    private val lines: ByteArray, private val lineAt: IntArray,
    /** Suchtext je Produkt: „\n skyr natur| milbona lidl“, gefaltet, jedes Wort mit Leerzeichen davor. */
    private val index: ByteArray, private val indexAt: IntArray,
) {
    val size: Int get() = lineAt.size - 1

    private fun product(i: Int): Product = parse(String(lines, lineAt[i], lineAt[i + 1] - lineAt[i] - 1, Charsets.ISO_8859_1))

    fun byCode(code: String): Product? {
        val c = code.filter { it.isDigit() }.trimStart('0').ifEmpty { return null }
        val want = "$c\t".toByteArray(Charsets.ISO_8859_1)
        for (i in 0 until size) if (startsWith(lines, lineAt[i], want)) return product(i)
        return null
    }

    /**
     * Treffer beim Tippen, die passendsten zuerst. Jedes Wort muss vorne an ein Wort in Name, Marke oder Händler
     * passen; ab vier Buchstaben auch mitten hinein („käse“ in „Ofenkäse“). [shop] zeigt nur diesen Händler.
     */
    fun search(query: String, limit: Int = 4, shop: String? = null): List<Product> {
        val words = words(query).distinct()
        if (words.sumOf { it.length } < 2) return emptyList()
        val pats = words.map { it.toByteArray(Charsets.ISO_8859_1) }
        val shopPat = shop?.let { "${fold(it)}\n".toByteArray(Charsets.ISO_8859_1) }
        val best = java.util.PriorityQueue<LongArray>(limit + 1, compareBy { it[0] })
        for (i in 0 until size) {
            val from = indexAt[i]; val to = indexAt[i + 1]
            if (shopPat != null && indexOf(shopPat, from, to, true) < 0) continue
            var score = 0
            var mid = -1
            for (w in pats) {
                val at = indexOf(w, from, to, true)
                if (at < 0 && (w.size < 4 || indexOf(w, from, to, false) < 0)) { score = -1; break }
                if (mid < 0) { mid = from; while (index[mid] != BAR) mid++ }
                score += when {
                    at == from + 1 -> 60              // Name beginnt so
                    at in 0 until mid -> 40           // Wort im Namen
                    at >= 0 -> 35                     // Marke oder Händler
                    else -> 15
                }
                // ganzes Wort getippt: „ja“ meint die Marke, nicht „Jasminreis“
                val end = at + w.size
                if (at >= 0 && (end >= to || !isWord(index[end]))) score += 25
                else if (w.size <= 2) { score = -1; break }
            }
            if (score < 0) continue
            score = score / pats.size * 4
            // kurze Namen vor langen, bekannte Produkte vor seltenen
            score -= (mid - from).coerceAtMost(60)
            score -= 32 - Integer.numberOfLeadingZeros(i / 64 + 1) shl 3
            val key = score.toLong() * size - i
            if (best.size < limit) best += longArrayOf(key, i.toLong())
            else if (key > best.peek()!![0]) { best.poll(); best += longArrayOf(key, i.toLong()) }
        }
        return best.sortedByDescending { it[0] }.map { product(it[1].toInt()) }
    }

    private fun startsWith(a: ByteArray, at: Int, p: ByteArray): Boolean {
        if (at + p.size > a.size) return false
        for (k in p.indices) if (a[at + k] != p[k]) return false
        return true
    }

    /** Stelle von [p] in einem Suchtext oder -1; mit [wordStart] nur am Anfang eines Worts. */
    private fun indexOf(p: ByteArray, from: Int, to: Int, wordStart: Boolean): Int {
        val first = p[0]
        var i = from + 1  // davor steht immer ein Leerzeichen
        val last = to - p.size
        while (i <= last) {
            if (index[i] == first && (!wordStart || index[i - 1] == SPACE) && startsWith(index, i, p)) return i
            i++
        }
        return -1
    }

    companion object {
        /** Händler, nach denen man filtern kann. */
        val SHOPS = listOf("Lidl", "Aldi", "Rewe", "Penny", "Netto", "Edeka")
        const val SOURCE = "Open Food Facts"
        private const val MAGIC = "#healthbuddy-produkte\t1\t"
        private val BAR = '|'.code.toByte()
        private const val SPACE = ' '.code.toByte()

        private fun isWord(b: Byte) = b in 'a'.code.toByte()..'z'.code.toByte() || b in '0'.code.toByte()..'9'.code.toByte()

        /** Kleinbuchstaben ohne Akzente: „Käse“ und „kase“ finden dasselbe. */
        fun fold(s: String): String =
            Normalizer.normalize(s.lowercase().replace("ß", "ss"), Normalizer.Form.NFD).filter { it.code < 0x300 }

        private fun words(s: String): List<String> = fold(s).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

        /** Im Suchtext genannter Händler („lidl skyr“), damit der passende Filter schon gewählt ist. */
        fun shopIn(query: String): String? = words(query).let { w -> SHOPS.firstOrNull { it.lowercase() in w } }

        private fun parse(line: String): Product {
            val p = line.split('\t')
            fun d(i: Int) = p.getOrNull(i)?.toDoubleOrNull() ?: 0.0
            return Product(
                p[0], p[1], p[2], SHOPS.filter { it.first() in p[3] }, d(4), d(5), d(6), d(7), d(8), d(9), d(10), p.getOrNull(11) == "1",
            )
        }

        /** Liest die gepackte Datei; wirft bei einer fremden oder abgeschnittenen Datei. */
        fun read(gz: InputStream): Products {
            val all = GZIPInputStream(gz, 64 * 1024).use { it.readBytes() }
            val head = all.indexOf('\n'.code.toByte())
            require(head in 1..200) { "Keine Produktdatei" }
            val h = String(all, 0, head, Charsets.ISO_8859_1)
            require(h.startsWith(MAGIC)) { "Unbekanntes Format" }
            val (date, count) = h.removePrefix(MAGIC).split('\t').let { it[0] to it[1].toInt() }
            val lineAt = IntArray(count + 1)
            val indexAt = IntArray(count + 1)
            var out = ByteArray(all.size)
            var n = 0; var o = 0; var pos = head + 1
            while (pos < all.size) {
                var end = pos
                while (all[end] != '\n'.code.toByte()) end++
                require(n < count) { "Zu viele Zeilen" }
                lineAt[n] = pos; indexAt[n] = o
                val f = String(all, pos, end - pos, Charsets.ISO_8859_1).split('\t')
                val s = buildString {
                    words(f[1]).forEach { append(' ').append(it) }
                    append('|')
                    words(f[2]).forEach { append(' ').append(it) }
                    // je Händler eine eigene Zeile, damit der Filter nur Händler trifft und keine Namen
                    SHOPS.forEach { if (it.first() in f[3]) append(' ').append(it.lowercase()).append('\n') }
                }.toByteArray(Charsets.ISO_8859_1)
                if (o + s.size > out.size) out = out.copyOf(out.size * 3 / 2 + s.size)
                s.copyInto(out, o); o += s.size
                n++; pos = end + 1
            }
            require(n == count && count > 0) { "Datei unvollständig: $n von $count" }
            lineAt[n] = all.size; indexAt[n] = o
            return Products(date, all, lineAt, out.copyOf(o), indexAt)
        }
    }
}
