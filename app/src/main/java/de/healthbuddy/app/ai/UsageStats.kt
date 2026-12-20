package de.healthbuddy.app.ai

import java.time.LocalDate
import java.time.ZoneId

/** Welche KI eine Anfrage beantwortet hat. */
enum class AiSource(val label: String) { LOCAL("Lokal"), GROQ("Groq"), GEMINI("Gemini") }

fun CostEntry.source(): AiSource = when {
    model.startsWith("groq/") -> AiSource.GROQ
    model.startsWith("nano") -> AiSource.LOCAL
    else -> AiSource.GEMINI
}

data class DayUsage(val date: LocalDate, val tokens: Map<AiSource, Int>, val requests: Int) {
    val total get() = tokens.values.sum()
}

/** Verbrauch für die Statistik in den Einstellungen. */
data class UsageStats(
    val days: List<DayUsage>,                 // letzte 14 Tage, älteste zuerst
    val todayRequests: Int,
    val todayTokens: Int,
    val weekRequests: Int,
    val weekTokens: Int,
    val monthRequests: Int,
    val monthTokens: Int,
    val bySource: Map<AiSource, Int>,         // Anfragen im Monat
    val textMeals: Int,                       // Monat
    val photoMeals: Int,
    val avgTokensPerMeal: Int,
    val groqToday: Int,
    val groqTokensToday: Int,
    val monthUsd: Double,
) {
    companion object {
        const val GROQ_REQUESTS_PER_DAY = 1000
        const val GROQ_TOKENS_PER_DAY = 200_000

        fun from(entries: List<CostEntry>, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): UsageStats {
            fun day(e: CostEntry) = e.time.atZone(zone).toLocalDate()
            fun tok(l: List<CostEntry>) = l.sumOf { it.inputTokens + it.outputTokens }
            val todayE = entries.filter { day(it) == today }
            val week = entries.filter { !day(it).isBefore(today.minusDays(6)) }
            val month = entries.filter { day(it).year == today.year && day(it).month == today.month }
            val days = (13 downTo 0).map { k ->
                val d = today.minusDays(k.toLong())
                val l = entries.filter { day(it) == d }
                DayUsage(d, AiSource.entries.associateWith { s -> tok(l.filter { it.source() == s }) }, l.size)
            }
            val groq = todayE.filter { it.source() == AiSource.GROQ }
            return UsageStats(
                days = days,
                todayRequests = todayE.size, todayTokens = tok(todayE),
                weekRequests = week.size, weekTokens = tok(week),
                monthRequests = month.size, monthTokens = tok(month),
                bySource = AiSource.entries.associateWith { s -> month.count { it.source() == s } },
                textMeals = month.count { it.kind == "Text" },
                photoMeals = month.count { it.kind == "Foto" },
                avgTokensPerMeal = if (month.isEmpty()) 0 else tok(month) / month.size,
                groqToday = groq.size, groqTokensToday = tok(groq),
                monthUsd = month.sumOf { it.costUsd },
            )
        }
    }
}
