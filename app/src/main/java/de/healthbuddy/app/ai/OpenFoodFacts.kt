package de.healthbuddy.app.ai

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Markenprodukte über Open Food Facts (freie Produktdatenbank, Daten unter ODbL).
 * Nur für Einträge, bei denen die KI eine Marke erkannt hat („Snickers“, „Haribo Goldbären“).
 * Ohne Netz oder ohne Treffer bleibt einfach die bisherige Schätzung.
 */
object OpenFoodFacts {
    const val CITATION = "Open Food Facts (openfoodfacts.org), ODbL"
    private const val UA = "HealthBuddy/0.3 (Android; https://github.com/BioCompNet/HealthBuddy)"

    data class Product(val name: String, val brand: String, val kcal: Double, val protein: Double, val carbs: Double, val fat: Double)

    private val cache = java.util.concurrent.ConcurrentHashMap<String, Product>()
    /** Suchen ohne Treffer (ConcurrentHashMap kann kein null speichern). */
    private val misses = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Sucht ein Produkt; blockierend, also nur im Hintergrund aufrufen. */
    fun search(brand: String, name: String): Product? {
        val q = (if (name.contains(brand, ignoreCase = true)) name else "$brand $name").trim()
        val key = q.lowercase()
        cache[key]?.let { return it }
        if (key in misses) return null
        val url = "https://world.openfoodfacts.org/cgi/search.pl?search_simple=1&action=process&json=1&page_size=10" +
            "&tagtype_0=countries&tag_contains_0=contains&tag_0=germany" +
            "&fields=product_name,product_name_de,brands,nutriments&search_terms=" + URLEncoder.encode(q, "UTF-8")
        val result = runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 5000
            c.readTimeout = 7000
            c.setRequestProperty("User-Agent", UA)
            try {
                if (c.responseCode != 200) return@runCatching null
                pick(JSONObject(c.inputStream.bufferedReader().readText()), brand, name)
            } finally {
                c.disconnect()
            }
        }.getOrNull()
        if (result != null) cache[key] = result else misses += key
        return result
    }

    private var lastFind = 0L

    /**
     * Sucht Produkte zum Aussuchen; null, wenn die Datenbank nicht antwortet. Nur auf ausdrücklichen Tipp
     * aufrufen: höchstens 10 Suchen je Minute, Suchen beim Tippen ist dort verboten. Blockierend.
     */
    @Synchronized
    fun find(query: String): List<de.healthbuddy.app.food.Product>? {
        val wait = lastFind + 6_500 - System.currentTimeMillis()
        if (wait > 0) Thread.sleep(wait.coerceAtMost(6_500))
        lastFind = System.currentTimeMillis()
        val url = "https://world.openfoodfacts.org/cgi/search.pl?search_simple=1&action=process&json=1&page_size=20" +
            "&tagtype_0=countries&tag_contains_0=contains&tag_0=germany" +
            "&fields=code,product_name,product_name_de,brands,stores,nutriments,serving_quantity,product_quantity,product_quantity_unit&search_terms=" +
            URLEncoder.encode(query, "UTF-8")
        return runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 5000
            c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", UA)
            try {
                if (c.responseCode != 200) null else parseList(JSONObject(c.inputStream.bufferedReader().readText()))
            } finally {
                c.disconnect()
            }
        }.getOrNull()
    }

    /** Nur Produkte mit Namen, Barcode und allen vier Hauptwerten. */
    internal fun parseList(json: JSONObject): List<de.healthbuddy.app.food.Product> {
        val arr = json.optJSONArray("products") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val n = o.optJSONObject("nutriments") ?: return@mapNotNull null
            fun v(k: String) = n.optDouble(k, Double.NaN).takeIf { !it.isNaN() && it >= 0 }
            fun g(k: String, max: Double) = o.optDouble(k, 0.0).takeIf { it in 2.0..max } ?: 0.0
            val name = o.optString("product_name_de").ifBlank { o.optString("product_name") }.trim().ifEmpty { return@mapNotNull null }
            val code = o.optString("code").filter { it.isDigit() }.trimStart('0').ifEmpty { return@mapNotNull null }
            val where = (o.optString("brands") + "," + o.optString("stores")).lowercase()
            de.healthbuddy.app.food.Product(
                code, name, o.optString("brands").substringBefore(',').trim(),
                de.healthbuddy.app.food.Products.SHOPS.filter { Regex("\\b${it.lowercase()}\\b") in where },
                v("energy-kcal_100g") ?: v("energy_100g")?.div(4.184) ?: return@mapNotNull null,
                v("proteins_100g") ?: return@mapNotNull null, v("carbohydrates_100g") ?: return@mapNotNull null, v("fat_100g") ?: return@mapNotNull null,
                v("sugars_100g") ?: 0.0, g("serving_quantity", 1000.0), g("product_quantity", 5000.0), o.optString("product_quantity_unit") == "ml",
            )
        }.distinctBy { it.code }.take(8)
    }

    /** Ergebnis eines Barcodes: gefunden (evtl. mit Lücken), unbekannt oder Datenbank nicht erreichbar. */
    sealed interface Lookup {
        data class Found(val item: FoodItem, val complete: Boolean) : Lookup
        data object Unknown : Lookup
        data object Offline : Lookup
    }

    /**
     * Produkt per Barcode (EAN); blockierend. Gibt den Eintrag mit Packungs-Portion zurück
     * (Portionsangabe, sonst ganze Packung bis 250 g, sonst 100 g).
     */
    fun byBarcode(code: String): Lookup {
        val clean = code.filter { it.isDigit() }.ifEmpty { return Lookup.Unknown }
        val url = "https://world.openfoodfacts.org/api/v2/product/$clean.json" +
            "?fields=product_name,product_name_de,brands,nutriments,serving_quantity,product_quantity"
        return runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 5000
            c.readTimeout = 7000
            c.setRequestProperty("User-Agent", UA)
            try {
                when (c.responseCode) {
                    200 -> {
                        val json = JSONObject(c.inputStream.bufferedReader().readText())
                        parseProduct(json)?.let { Lookup.Found(it, isComplete(json)) } ?: Lookup.Unknown
                    }
                    404 -> Lookup.Unknown
                    else -> Lookup.Offline
                }
            } finally {
                c.disconnect()
            }
        }.getOrDefault(Lookup.Offline)
    }

    /** Eiweiß, Kohlenhydrate und Fett sind alle angegeben. */
    internal fun isComplete(json: JSONObject): Boolean {
        val n = json.optJSONObject("product")?.optJSONObject("nutriments") ?: return false
        return listOf("proteins_100g", "carbohydrates_100g", "fat_100g").all { !n.optDouble(it, Double.NaN).isNaN() }
    }

    internal fun parseProduct(json: JSONObject): FoodItem? {
        if (json.optInt("status", 0) != 1) return null
        val o = json.optJSONObject("product") ?: return null
        val n = o.optJSONObject("nutriments") ?: return null
        fun d(k: String) = n.optDouble(k, Double.NaN).let { if (it.isNaN() || it < 0) 0.0 else it }
        val kcal = n.optDouble("energy-kcal_100g", Double.NaN).takeIf { !it.isNaN() && it >= 0 }
            ?: n.optDouble("energy_100g", Double.NaN).takeIf { !it.isNaN() && it > 0 }?.div(4.184)
            ?: return null
        val brand = o.optString("brands").substringBefore(',').trim()
        val pname = o.optString("product_name_de").ifBlank { o.optString("product_name") }.trim()
        val name = when {
            pname.isBlank() -> brand.ifBlank { return null }
            brand.isBlank() || pname.contains(brand, ignoreCase = true) -> pname
            else -> "$brand $pname"
        }
        val serving = o.optDouble("serving_quantity", Double.NaN).takeIf { !it.isNaN() && it in 1.0..1000.0 }
        val pack = o.optDouble("product_quantity", Double.NaN).takeIf { !it.isNaN() && it in 1.0..250.0 }
        val g = serving ?: pack ?: 100.0
        val f = g / 100
        return FoodItem(name, g, kcal * f, d("proteins_100g") * f, d("carbohydrates_100g") * f, d("fat_100g") * f, brand = brand.ifBlank { null }, ref = "Open Food Facts: $name", sugarG = d("sugars_100g") * f)
    }

    /** Erstes Produkt mit kcal-Angabe, dessen Marke passt; Produkte mit passendem Namen zuerst. */
    internal fun pick(json: JSONObject, brand: String, name: String): Product? {
        val arr = json.optJSONArray("products") ?: return null
        val b = brand.lowercase().trim()
        val words = name.lowercase().split(Regex("[^a-zäöüß0-9]+")).filter { it.length > 2 && it != b }
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val n = o.optJSONObject("nutriments") ?: return@mapNotNull null
            val kcal = n.optDouble("energy-kcal_100g", Double.NaN).takeIf { !it.isNaN() && it >= 0 }
                ?: n.optDouble("energy_100g", Double.NaN).takeIf { !it.isNaN() && it > 0 }?.div(4.184)
                ?: return@mapNotNull null
            val brands = o.optString("brands")
            if (!brands.lowercase().contains(b) && !o.optString("product_name").lowercase().contains(b)) return@mapNotNull null
            Product(
                name = o.optString("product_name_de").ifBlank { o.optString("product_name") }.ifBlank { name },
                brand = brands.substringBefore(',').trim().ifBlank { brand },
                kcal = kcal,
                protein = n.optDouble("proteins_100g", 0.0).let { if (it.isNaN()) 0.0 else it },
                carbs = n.optDouble("carbohydrates_100g", 0.0).let { if (it.isNaN()) 0.0 else it },
                fat = n.optDouble("fat_100g", 0.0).let { if (it.isNaN()) 0.0 else it },
            )
        }
        return list.maxByOrNull { p -> words.count { p.name.lowercase().contains(it) } }
    }

    /** Nährwerte eines Markenprodukts übernehmen (Menge bleibt), sonst unverändert. */
    fun apply(item: FoodItem): FoodItem {
        val brand = item.brand?.takeIf { it.isNotBlank() } ?: return item
        if (item.grams <= 0) return item
        val p = search(brand, item.name) ?: return item
        if (item.kcal > 0 && p.kcal > 0) {
            val ratio = (item.kcal / item.grams * 100) / p.kcal
            if (ratio < 0.25 || ratio > 4) return item
        }
        val g = item.grams / 100
        return item.copy(kcal = p.kcal * g, proteinG = p.protein * g, carbsG = p.carbs * g, fatG = p.fat * g, ref = "Open Food Facts: ${p.name} (${p.brand})")
    }
}
