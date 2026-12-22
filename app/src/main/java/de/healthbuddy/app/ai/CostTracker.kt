package de.healthbuddy.app.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Eine Cloud-Anfrage an Gemini mit ihren Kosten. */
data class CostEntry(
    val time: Instant,
    val model: String,
    val kind: String,
    val inputTokens: Int,
    val outputTokens: Int,
    val costUsd: Double,
)

data class CostSummary(
    val todayUsd: Double,
    val monthUsd: Double,
    val monthRequests: Int,
    val limitUsd: Double,
    val recent: List<CostEntry>,
    val usage: UsageStats = UsageStats.from(emptyList()),
) {
    val monthShare: Double get() = if (limitUsd <= 0) 0.0 else monthUsd / limitUsd
}

/**
 * Zählt jede Gemini-Cloud-Anfrage mit den Tokenzahlen aus der Antwort und
 * rechnet sie mit den eingestellten Preisen in US-Dollar um.
 * Lokale Anfragen (Gemini Nano) kosten nichts und werden nicht gezählt.
 */
class CostTracker(context: Context) {
    private val sp = context.getSharedPreferences("healthbuddy_costs", Context.MODE_PRIVATE)

    @Synchronized
    fun record(model: String, kind: String, inputTokens: Int, outputTokens: Int, priceIn: Double, priceOut: Double): Double {
        val cost = inputTokens / 1_000_000.0 * priceIn + outputTokens / 1_000_000.0 * priceOut
        val entries = load().toMutableList()
        entries += CostEntry(Instant.now(), model, kind, inputTokens, outputTokens, cost)
        save(entries.takeLast(MAX_ENTRIES))
        return cost
    }

    fun summary(limitUsd: Double): CostSummary {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val month = YearMonth.now(zone)
        val all = load()
        // Kosten und Anfragen hier nur für Gemini; Lokal und Groq stehen in der Verbrauchs-Statistik
        val monthEntries = all.filter { YearMonth.from(it.time.atZone(zone)) == month && it.source() == AiSource.GEMINI }
        return CostSummary(
            todayUsd = all.filter { it.time.atZone(zone).toLocalDate() == today }.sumOf { it.costUsd },
            monthUsd = monthEntries.sumOf { it.costUsd },
            monthRequests = monthEntries.size,
            limitUsd = limitUsd,
            recent = all.takeLast(20).reversed(),
            usage = UsageStats.from(all, today, zone),
        )
    }

    fun monthUsd(): Double = summary(0.0).monthUsd

    private fun load(): List<CostEntry> {
        val arr = runCatching { JSONArray(sp.getString("entries", "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            CostEntry(
                time = Instant.ofEpochMilli(o.optLong("t")),
                model = o.optString("m"),
                kind = o.optString("k"),
                inputTokens = o.optInt("i"),
                outputTokens = o.optInt("o"),
                costUsd = o.optDouble("c", 0.0),
            )
        }
    }

    private fun save(entries: List<CostEntry>) {
        val arr = JSONArray()
        entries.forEach {
            arr.put(
                JSONObject()
                    .put("t", it.time.toEpochMilli())
                    .put("m", it.model)
                    .put("k", it.kind)
                    .put("i", it.inputTokens)
                    .put("o", it.outputTokens)
                    .put("c", it.costUsd)
            )
        }
        sp.edit().putString("entries", arr.toString()).apply()
    }

    companion object {
        private const val MAX_ENTRIES = 3000
    }
}
