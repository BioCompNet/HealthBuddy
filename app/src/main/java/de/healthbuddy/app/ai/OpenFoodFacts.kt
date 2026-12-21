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
    private const val UA = "HealthBuddy/0.3 (Android; private app)"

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
