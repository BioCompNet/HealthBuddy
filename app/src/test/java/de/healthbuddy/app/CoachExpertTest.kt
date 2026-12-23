package de.healthbuddy.app

import de.healthbuddy.app.analysis.SleepNight
import de.healthbuddy.app.coach.ChatMessage
import de.healthbuddy.app.coach.Coach
import de.healthbuddy.app.coach.CoachData
import de.healthbuddy.app.coach.CoachDay
import de.healthbuddy.app.coach.CoachTopic
import de.healthbuddy.app.coach.Expert
import de.healthbuddy.app.coach.Habits
import de.healthbuddy.app.coach.Knowledge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoachExpertTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 12, 23)
    private fun top(q: String) = Knowledge.pick(q).firstOrNull()?.id

    @Test fun thema_erkennen() {
        mapOf(
            "Wie kann ich jetzt noch schnell Routine reinkriegen?" to "routine",
            "Ich kann schlecht schlafen, was sollte ich vermeiden?" to "schlaf",
            "Wie esse ich mehr Protein?" to "protein",
            "Wie werde ich mit wenig Zeit fitter?" to "ausdauer",
            "Was hilft gegen hohen Blutdruck?" to "blutdruck",
            "Warum nehme ich diese Woche nicht ab?" to "abnehmen",
            "Bin ich auf Kurs zu meinem Ziel?" to "abnehmen",
            "Warum nehme ich nicht zu?" to "zunehmen",
            "Was hilft gegen Heißhunger?" to "naschen",
            "Wie oft soll ich Kraft trainieren?" to "kraft",
            "Wie viel Schlaf brauche ich?" to "schlafdauer",
            "Stört Sport am Abend den Schlaf?" to "sport_abends",
            "Wie senke ich meinen Ruhepuls?" to "puls",
            "Was hilft gegen Stress?" to "stress",
            "Was tun bei Rückenschmerzen?" to "ruecken",
            "Wie komme ich morgens in Gang?" to "routine",
            "Was soll ich heute Abend noch essen?" to "gesund_essen",
            "Ist 16:8 gut?" to "fasten",
        ).forEach { (q, id) -> assertEquals(q, id, top(q)) }
        assertNull(top("Wie war meine Woche?"))
        assertNull(top("Wie wird das Wetter morgen?"))
    }

    @Test fun jede_rueckfrage_und_jeder_starter_findet_eine_karte() {
        Knowledge.CARDS.forEach { c ->
            c.chips.forEach { assertTrue(it.question, Knowledge.pick(it.question).isNotEmpty()) }
            assertTrue(c.id, c.sources.isNotEmpty() && c.sources.all { it.url.startsWith("https://") } && c.rules.size >= 3)
        }
        (CoachTopic.entries.map { it } + null).forEach { t ->
            listOf(true, false).forEach { gain ->
                listOf(true, false).forEach { teen ->
                    Coach.starters(t, gain, teen).forEach { q -> assertTrue(q, Knowledge.isReview(q) || Knowledge.pick(q, teen = teen).isNotEmpty()) }
                }
            }
        }
    }

    @Test fun anschlussfrage_und_jugendliche() {
        assertEquals("protein", Knowledge.pick("Und am Wochenende?", listOf("protein")).first().id)
        assertTrue(Knowledge.pick("Warum nehme ich nicht ab?", teen = true).none { it.adultOnly })
        assertTrue(Knowledge.pick("Soll ich fasten?", teen = true).none { it.adultOnly })
    }

    @Test fun warnzeichen() {
        assertNotNull(Expert.urgent("Ich habe seit gestern Brustschmerzen"))
        assertTrue(Expert.urgent("Ich will nicht mehr leben")!!.plain().contains("116 123"))
        assertNull(Expert.urgent("Wie trainiere ich die Brust?"))
        assertNull(Expert.urgent("Was hilft gegen hohen Blutdruck?"))
    }

    @Test fun antwort_lesen_und_speichern() {
        val card = listOf(Knowledge.card("protein")!!)
        val m = Coach.message("```json\n{\"kern\":\"Dir fehlen **72 g**.\",\"titel\":\"Heute\",\"liste\":[\"Skyr\"],\"schritte\":[{\"titel\":\"Frühstück:\",\"text\":\"Mehr Quark.\"}]}\n```", "Groq", card)
        assertEquals("Dir fehlen **72 g**.", m.answer!!.lead)
        assertEquals("Frühstück", m.answer.steps.first().title)
        assertFalse("**" in m.text)
        assertEquals(CoachTopic.NUTRITION, m.coachTopic)
        assertEquals(listOf(m), Coach.fromJson(Coach.toJson(listOf(m))))
        // ein Stern statt zwei wird auch hervorgehoben
        assertEquals("Noch **45 g** und **7 h**.", Expert.parse("{\"kern\":\"Noch *45 g* und **7 h**.\"}")!!.lead)
        // abgebrochenes JSON nie roh zeigen
        val broken = Coach.message("{\"kern\":\"Dir fehlen", "Gemini Nano", card)
        assertEquals(card.first().lead, broken.answer!!.lead)
        // einfacher Text bleibt Text; alte Nachrichten bleiben lesbar
        assertNull(Coach.message("Iss mehr Quark.", "Gemini Nano", card).answer)
        assertEquals("Hallo", Coach.fromJson("[{\"u\":false,\"t\":\"Hallo\",\"at\":1,\"s\":\"Groq\"}]").first().text)
    }

    @Test fun keine_dosierungen() {
        val a = Expert.parse("{\"kern\":\"Magnesium hilft manchen.\",\"schritte\":[{\"titel\":\"Ausprobieren\",\"text\":\"Nimm 200-400 mg abends.\"},{\"titel\":\"Dehnen\",\"text\":\"Abends die Waden dehnen.\"}]}")!!
        assertEquals(listOf("Dehnen", "Menge abklären"), a.steps.map { it.title })
        // Gramm bei Lebensmitteln bleiben
        assertEquals("Dir fehlen 72 g.", Expert.parse("{\"kern\":\"Dir fehlen 72 g.\"}")!!.lead)
    }

    private fun food(name: String, day: Long, h: Int, m: Int, meal: Int, kcal: Double = 300.0, p: Double = 10.0) =
        FoodEntry("", name, kcal, today.minusDays(day).atTime(h, m).atZone(zone).toInstant(), meal, true, p)

    @Test fun kaffee_und_alkohol() {
        listOf("Kaffee mit Milch", "Latte Macchiato", "Cola 0,5 l", "Espresso").forEach { assertTrue(it, Habits.hasCaffeine(it)) }
        listOf("Kaffee entkoffeiniert", "Schokolade", "Chocolate Cookie", "Tomate", "Kaffeekuchen").forEach { assertFalse(it, Habits.hasCaffeine(it)) }
        listOf("Glas Rotwein", "Bier", "Weizenbier", "Aperol Spritz").forEach { assertTrue(it, Habits.hasAlcohol(it)) }
        listOf("Weintrauben", "Schweinebraten", "Bier alkoholfrei", "Weizenbrot").forEach { assertFalse(it, Habits.hasAlcohol(it)) }
    }

    @Test fun fakten_aus_eintraegen() {
        val foods = (1L..6L).flatMap { d ->
            listOf(food("Müsli", d, 7, 10 + d.toInt(), 1, p = 9.0), food("Nudeln", d, 12, 30, 2, p = 25.0), food("Eintopf", d, 20, 15, 3, p = 30.0))
        } + food("Kaffee", 1, 16, 10, 4, 5.0, 0.0) + food("Kaffee", 1, 8, 0, 1, 5.0, 0.0)
        val nights = (0L..9L).map { d ->
            val wake = today.minusDays(d).atTime(if (d % 2 == 0L) 6 else 8, 30)
            SleepNight(wake.toLocalDate(), wake.minusHours(7), wake)
        }
        val f = Habits.from(foods, nights, today, zone, proteinLeft = 72.4, ideas = listOf(Triple("Skyr 200 g", 130.0, 22.0)))
        assertTrue(f.sleep.toString(), f.sleep.any { "1-mal, zuletzt gestern 16:10 Uhr" in it })
        assertTrue(f.sleep.any { "unregelmäßig" in it })
        assertTrue(f.sleep.any { "20:15 Uhr" in it })
        assertTrue(f.protein.any { "72 g" in it } && f.protein.any { "Frühstück 9 g" in it })
        assertTrue(f.anchors.toString(), f.anchors.single().contains("gegen"))
        assertTrue(f.health.any { "Keine Blutdruckwerte" in it })
        // ohne Zahlen: keine kcal
        assertFalse(Habits.from(foods, nights, today, zone, 50.0, listOf(Triple("Skyr", 130.0, 22.0)), noNumbers = true).protein.any { "kcal" in it })
    }

    private val data = CoachData(
        44, "Mann", 182, "Abnehmen", 92.0, 85.0, -0.4, -0.5, 2100, 150, 2650, null,
        (1L..14L).map { CoachDay(today.minusDays(it), 2100.0, 110.0, 8000, 200.0) }, listOf("Müsli (350 kcal)"), 6.6, 1, 2, 95, 70, null,
    )

    @Test fun prompt_passt_zum_thema_und_ins_kleine_modell() {
        val history = List(6) { ChatMessage(it % 2 == 0, "x".repeat(400)) }
        Knowledge.CARDS.forEach { c ->
            val p = Expert.system(listOf(c), false, false) + Coach.user(data, history, "Frage?", topics = setOf(c.topic))
            assertTrue("${c.id}: ${p.length}", p.length < 7000) // Gemini Nano: etwa 4.000 Token samt Antwort
        }
        val sleep = Coach.context(data, topics = setOf(CoachTopic.SLEEP))
        assertFalse("kcal" in sleep)
        val plain = Coach.context(data, topics = setOf(CoachTopic.NUTRITION), noNumbers = true)
        assertFalse("kcal" in plain || " kg" in plain)
    }
}
