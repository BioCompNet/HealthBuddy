package de.healthbuddy.app.update

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** Wann die App nachsieht und wann sie von sich aus fragt. */
object UpdateRules {
    /** So lange gilt eine geglückte Abfrage; danach sieht die App beim nächsten Öffnen wieder nach. */
    const val FRESH_MS = 10 * 60_000L

    /** [lastOk] = 0: noch nie geglückt. Eine verstellte Uhr darf die Abfrage nicht dauerhaft sperren. */
    fun due(now: Long, lastOk: Long): Boolean = lastOk <= 0 || abs(now - lastOk) >= FRESH_MS

    /** Je Version wird genau einmal von selbst gefragt. */
    fun shouldAsk(code: Long, installed: Long, asked: Long): Boolean = code > installed && code > asked

    /** „Zuletzt nachgesehen: heute 22:31“, bei Fehlern mit Hinweis; null, solange es nichts zu sagen gibt. */
    fun lastCheckText(lastOk: Long, lastFail: Long, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String? {
        fun at(ms: Long): String {
            val t = Instant.ofEpochMilli(ms).atZone(zone)
            val time = t.format(DateTimeFormatter.ofPattern("HH:mm"))
            return when (t.toLocalDate()) {
                today -> "heute $time"
                today.minusDays(1) -> "gestern $time"
                else -> t.format(DateTimeFormatter.ofPattern("dd.MM. ")) + time
            }
        }
        return when {
            lastFail > lastOk -> "Nachsehen hat zuletzt nicht geklappt (${at(lastFail)})" + if (lastOk > 0) ", davor ${at(lastOk)}" else ""
            lastOk > 0 -> "Zuletzt nachgesehen: ${at(lastOk)}"
            else -> null
        }
    }
}
