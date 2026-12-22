package de.healthbuddy.app

import de.healthbuddy.app.sport.Intensity
import de.healthbuddy.app.sport.SportSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SportSpeechTest {
    private fun key(s: String) = SportSpeech.detect(s)?.sport?.key

    @Test fun erkenntSport() {
        val a = SportSpeech.detect("30 Minuten Schwimmen")!!
        assertEquals("schwimmen", a.sport.key)
        assertEquals(30L, a.minutes)
        assertEquals("volleyball", key("Ich habe eine Stunde Volleyball gespielt, war hart"))
        assertEquals(60L, SportSpeech.detect("eine Stunde Volleyball")!!.minutes)
        assertEquals(Intensity.HARD, SportSpeech.detect("Volleyball war hart")!!.intensity)
        assertEquals("crosstrainer", key("20 min Crosstrainer"))
        assertEquals("gym", key("Gym"))
        assertEquals("gymnastik", key("Gymnastik am Morgen"))
        assertEquals("laufen", key("5 km gejoggt"))
        assertEquals(90L, SportSpeech.detect("anderthalb Stunden Radfahren")!!.minutes)
        assertEquals(30L, SportSpeech.detect("eine halbe Stunde spazieren")!!.minutes)
        assertEquals("sonstiges", key("Training"))
    }

    @Test fun essenBleibtEssen() {
        assertNull(SportSpeech.detect("2 Brötchen mit Salami"))
        assertNull(SportSpeech.detect("Hähnchenbrust mit Reis"))
        assertNull(SportSpeech.detect("ein Sportlerriegel"))
        assertNull(SportSpeech.detect("nach dem Schwimmen ein Eis gegessen"))
        assertNull(SportSpeech.detect("Brötchen mit Mett"))
    }
}

class UnitsTest {
    private fun u(s: String) = de.healthbuddy.app.food.Units.short(s)
    @Test fun fluessigInMl() {
        listOf("Milchshake Vanille", "Kaffee", "Kaffee mit Milch", "Tomatensuppe", "Hühnerbrühe", "Cola", "Orangensaft",
            "Heiße Schokolade", "Latte Macchiato", "Bier", "Grüner Tee", "Vollmilch").forEach { assertEquals(it, "ml", u(it)) }
    }
    @Test fun festInGramm() {
        listOf("Cheeseburger", "Müsli mit Milch", "Milchreis", "Milchschokolade", "Weintrauben", "Wassermelone",
            "Teewurst", "Kaffeekuchen", "Brötchen mit Mett").forEach { assertEquals(it, "g", u(it)) }
    }
}

class PortionFitTest {
    private val P = de.healthbuddy.app.food.Portions
    private fun item(n: String, g: Double, k: Double) = de.healthbuddy.app.ai.FoodItem(n, g, k)

    @Test fun broetchenMitMett() {
        val r = P.fitToSpoken(listOf(item("Mett", 50.0, 125.0), item("Brötchen", 100.0, 270.0), item("Senf", 5.0, 10.0)), "Brötchen mit Mett und Senf")
        assertEquals(60.0, r[1].grams, 0.1)   // 1 Brötchen
        assertEquals(162.0, r[1].kcal, 0.5)
        assertEquals(50.0, r[0].grams, 0.1)   // Mett bleibt in Gramm
        assertEquals(5.0, r[2].grams, 0.1)    // Senf unverändert
    }

    @Test fun zweiBroetchen() {
        val r = P.fitToSpoken(listOf(item("Brötchen", 100.0, 270.0), item("Mett", 60.0, 150.0)), "ich habe zwei Brötchen mit Mett gegessen")
        assertEquals(120.0, r[0].grams, 0.1)
        assertEquals(100.0, r[1].grams, 0.1)  // Standard: 50 g Mett pro Brötchen
        assertEquals(2.0, P.spokenCount("2 große Brötchen", "brötchen")!!, 0.0)
        assertEquals(null, P.spokenCount("Brötchen mit Mett", "mett"))
    }
}

class AmountAndPlausibilityTest {
    private val P = de.healthbuddy.app.food.Portions
    @Test fun gesagteMengen() {
        assertEquals(300.0, P.spokenAmount("300 ml Milch", "milch")!!, 0.0)
        assertEquals(200.0, P.spokenAmount("200g Magerquark mit Beeren", "magerquark")!!, 0.0)
        assertEquals(250.0, P.spokenAmount("250 Milliliter fettarme Milch", "milch")!!, 0.0)
        assertEquals(500.0, P.spokenAmount("einen halben Liter Milch", "milch")!!, 0.0)
        assertEquals(500.0, P.spokenAmount("0,5 l Milch", "milch")!!, 0.0)
        assertEquals(null, P.spokenAmount("Brötchen mit Mett", "mett"))
        val r = P.fitToSpoken(listOf(de.healthbuddy.app.ai.FoodItem("Quark", 250.0, 170.0)), "150 g Quark")
        assertEquals(150.0, r[0].grams, 0.1)
        assertEquals(102.0, r[0].kcal, 0.5)
    }

    @Test fun plausibilitaet() {
        val milch = de.healthbuddy.app.ai.Plausibility.fix(de.healthbuddy.app.ai.FoodItem("Milch", 250.0, 6000.0))
        assertEquals(160.0, milch.kcal, 1.0)
        val kakao = de.healthbuddy.app.ai.Plausibility.fix(de.healthbuddy.app.ai.FoodItem("Eiskaffee Spezial", 300.0, 3000.0))
        assert(kakao.kcal <= 360.0)
        val ok = de.healthbuddy.app.ai.FoodItem("Cheeseburger", 200.0, 500.0)
        assertEquals(ok, de.healthbuddy.app.ai.Plausibility.fix(ok))
    }

    @Test fun sorten() {
        assertEquals(4, de.healthbuddy.app.food.Variants.forName("Quark").size)
        assertEquals(null, de.healthbuddy.app.food.Variants.matching("Quark"))
        assertEquals("Magerquark", de.healthbuddy.app.food.Variants.matching("Magerquark")!!.name)
        assertEquals("Fettarme Milch 1,5 %", de.healthbuddy.app.food.Variants.matching("fettarme Milch")!!.name)
        assertEquals(0, de.healthbuddy.app.food.Variants.forName("Milchreis").size)
        assertEquals(0, de.healthbuddy.app.food.Variants.forName("Erdnussbutter").size)
    }
}

class ToppingTest {
    private val P = de.healthbuddy.app.food.Portions
    private fun item(n: String, g: Double, k: Double) = de.healthbuddy.app.ai.FoodItem(n, g, k)

    @Test fun belag() {
        assertEquals(5.0, P.toppingGrams("Butter", "Toast mit Butter")!!, 0.0)
        assertEquals(20.0, P.toppingGrams("Butter", "zwei Brötchen mit Butter und Käse")!!, 0.0)
        assertEquals(90.0, P.toppingGrams("Käse", "zwei Brötchen mit Butter und Käse")!!, 0.0)
        assertEquals(15.0, P.toppingGrams("Marmelade", "Scheibe Brot mit Marmelade")!!, 0.0)
        assertEquals(null, P.toppingGrams("Toast", "Toast mit Butter"))
        assertEquals(null, P.toppingGrams("Butter", "Nudeln mit Butter"))
        val r = P.fitToSpoken(listOf(item("Toast", 50.0, 132.0), item("Butter", 20.0, 148.0)), "Toast mit Butter")
        assertEquals(25.0, r[0].grams, 0.1)
        assertEquals(5.0, r[1].grams, 0.1)
        assertEquals(37.0, r[1].kcal, 0.5)
    }
}

class EvalFixesTest {
    private val P = de.healthbuddy.app.food.Portions
    private fun item(n: String, g: Double, k: Double) = de.healthbuddy.app.ai.FoodItem(n, g, k)

    @Test fun tafelUndStueck() {
        assertEquals(100.0, P.fitToSpoken(listOf(item("Schokolade", 6.0, 32.0)), "eine Tafel Schokolade")[0].grams, 0.1)
        assertEquals(150.0, P.fitToSpoken(listOf(item("Pizza Salami", 400.0, 1000.0)), "zwei Stück Pizza Salami")[0].grams, 0.1)
    }

    @Test fun ganzeWurstIstKeinBelag() {
        assertEquals(null, P.toppingGrams("Bratwurst", "Bratwurst im Brötchen mit Senf"))
        assertEquals(null, P.toppingGrams("Leberkäse", "Leberkäsbrötchen"))
    }

    @Test fun belagNurAufEinem() {
        val t = "zwei Brötchen, eins mit Käse und eins mit Marmelade"
        assertEquals(45.0, P.toppingGrams("Käse", t)!!, 0.1)
        assertEquals(25.0, P.toppingGrams("Marmelade", t)!!, 0.1)
        assertEquals(50.0, P.toppingGrams("Salami", "2 Brötchen mit Salami")!!, 0.1)
    }

    @Test fun zuNiedrigeDichteWirdKorrigiert() {
        val o = de.healthbuddy.app.ai.Plausibility.fix(item("Orangensaft", 200.0, 36.0))
        assertEquals(90.0, o.kcal, 1.0)
        // Milch darf fettarm sein
        assertEquals(126.0, de.healthbuddy.app.ai.Plausibility.fix(item("Milch", 300.0, 126.0)).kcal, 0.5)
    }
}

class EnergyCostTest {
    private val C = de.healthbuddy.app.sport.SportCatalog
    private val E = de.healthbuddy.app.sport.EnergyCost
    private val S = de.healthbuddy.app.sport.SportSpeech

    @Test fun laufbandMitTempoUndSteigung() {
        val sp = S.detect("10 Minuten Laufbahn mit 9 km/h und 3 % Steigung")!!
        assertEquals("laufband", sp.sport.key)
        assertEquals(10L, sp.minutes)
        assertEquals(9.0, sp.detail.speedKmh!!, 0.01)
        assertEquals(3.0, sp.detail.inclinePct!!, 0.01)
        val b = E.estimate(sp.sport, de.healthbuddy.app.sport.Intensity.MEDIUM, 10, 98.0, sp.detail)
        // ACSM: 0,2×150 + 0,9×150×0,03 + 3,5 = 37,55 ml/kg/min → 10,7 MET, aktiv ≈ 167 kcal
        assertEquals(10.7, b.met, 0.1)
        assertEquals(167.0, b.activeKcal, 3.0)
    }

    @Test fun kmProStundeIstKeineStunde() {
        val sp = S.detect("Laufband 30 min 10,5 km pro Stunde")!!
        assertEquals(30L, sp.minutes)
        assertEquals(10.5, sp.detail.speedKmh!!, 0.01)
    }

    @Test fun streckeGibtTempo() {
        val sp = S.detect("5 km in 30 Minuten gejoggt")!!
        assertEquals("laufen", sp.sport.key)
        assertEquals(5.0, sp.detail.distanceKm!!, 0.01)
        assertEquals(10.0, E.speed(sp.detail, 30)!!, 0.01)
        // draußen 10 km/h mit 1 % Luftwiderstand ≈ 10,95 MET
        assertEquals(10.95, E.estimate(sp.sport, de.healthbuddy.app.sport.Intensity.MEDIUM, 30, 80.0, sp.detail).met, 0.1)
    }

    @Test fun schwimmenBahnenUndLage() {
        val sp = S.detect("40 Bahnen Brust in 30 Minuten geschwommen")!!
        assertEquals(1.0, sp.detail.distanceKm!!, 0.001)
        assertEquals(de.healthbuddy.app.sport.Stroke.BREAST, sp.detail.stroke)
        // 33 m/min ist Freizeit-Brust: 5,3 MET
        assertEquals(5.3, E.estimate(sp.sport, de.healthbuddy.app.sport.Intensity.MEDIUM, 30, 70.0, sp.detail).met, 0.01)
    }

    @Test fun ergometerWatt() {
        val sp = S.detect("45 Minuten Ergometer 150 Watt")!!
        assertEquals(150, sp.detail.watts)
        val b = E.estimate(sp.sport, de.healthbuddy.app.sport.Intensity.MEDIUM, 45, 80.0, sp.detail)
        // ACSM: 1,8×918/80 + 7 = 27,7 ml/kg/min ≈ 7,9 MET
        assertEquals(7.9, b.met, 0.1)
    }

    @Test fun ruheumsatzWirdAbgezogen() {
        val yoga = C.byKey("yoga")!!
        val ohne = E.estimate(yoga, de.healthbuddy.app.sport.Intensity.MEDIUM, 60, 80.0).activeKcal
        // 3 MET: 3 × 1,4 kcal/min × 60 = 252 brutto, minus 1 MET (84) = 168
        assertEquals(168.0, ohne, 1.0)
        val mitProfil = E.estimate(yoga, de.healthbuddy.app.sport.Intensity.MEDIUM, 60, 80.0, restKcalPerDay = 1700.0).activeKcal
        assertEquals(252.0 - 1700.0 / 24, mitProfil, 1.0)
    }

    @Test fun essenMitPunktZahl() {
        // „2.5 km“ darf durch das Entfernen von Satzzeichen nicht kaputtgehen
        assertEquals(2.5, S.detect("2.5 km spazieren")!!.detail.distanceKm!!, 0.01)
    }
}

class BlsTest {
    private val B = de.healthbuddy.app.ai.Bls
    private fun item(n: String, g: Double, k: Double, s: String? = null) = de.healthbuddy.app.ai.FoodItem(n, g, k, search = s)

    init { B.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence()) }

    @Test fun geladen() = assertEquals(true, B.size > 7000)

    @Test fun alltagswoerter() {
        assertEquals("Weizenbrötchen", B.lookup("Brötchen")!!.name)
        assertEquals("Apfel roh", B.lookup("Apfel")!!.name)
        assertEquals("Hühnerei gekocht", B.lookup("Ei")!!.name)
        assertEquals("Teigwaren eifrei, gekocht", B.lookup("Spaghetti")!!.name)
        assertEquals("Gemüsepaprika rot, roh", B.lookup("Paprika")!!.name)
    }

    @Test fun suchnameDerKi() {
        assertEquals("Kartoffel geschält, gekocht", B.lookup("Kartoffeln", "Kartoffel gekocht")!!.name)
        assertEquals("Bratwurst gebraten", B.lookup("Bratwurst")!!.name)
        assertEquals("Schweineschnitzel paniert, gebraten", B.lookup("Schnitzel", "Schweineschnitzel paniert gebraten")!!.name)
    }

    @Test fun keineFalschenTreffer() {
        assertEquals(null, B.lookup("Hamburger Bowl"))
        assertEquals(null, B.lookup("Burgersoße"))
        assertEquals("Eierteigwaren mit Bologneser Sauce", B.lookup("Spaghetti Bolognese")!!.name)
    }

    @Test fun uebernimmtNaehrwerte() {
        val r = B.apply(item("Brötchen", 60.0, 150.0))
        assertEquals("Weizenbrötchen", r.ref)
        assertEquals(168.0, r.kcal, 0.5)
        // Weicht die KI extrem ab, ist der Treffer vermutlich falsch: KI-Wert bleibt
        assertEquals(null, B.apply(item("Banane", 120.0, 600.0)).ref)
        // Butter ist eine eindeutige Sorte: Tabellenwert statt falscher KI-Schätzung
        assertEquals(74.0, B.apply(item("Butter", 10.0, 20.0)).kcal, 0.5)
        // Milch ohne Angabe: Sorte wählt man im Dialog
        assertEquals(null, B.apply(item("Milch", 200.0, 128.0)).ref)
    }
}

class StueckzahlTest {
    private val P = de.healthbuddy.app.food.Portions
    private fun item(n: String, g: Double, k: Double) = de.healthbuddy.app.ai.FoodItem(n, g, k)

    @Test fun macaronsInStueck() {
        // KI schreibt die Stückzahl als Gramm
        val r = P.fitToSpoken(listOf(item("Macaron", 3.0, 12.0)), "3 Macaron")[0]
        assertEquals(45.0, r.grams, 0.1)
        assertEquals(180.0, r.kcal, 1.0)
        assertEquals(15.0, P.fitToSpoken(listOf(item("Macaron", 1.0, 4.0)), "1 Macaron")[0].grams, 0.1)
    }

    @Test fun unbekanntesStueckMitKcalFuerAlles() {
        // 3 „Zimtschnecken-Bites“: 3 g, aber 270 kcal für alle → Gewicht aus kcal
        val r = P.fitToSpoken(listOf(item("Zimtbites", 3.0, 270.0)), "3 Zimtbites")[0]
        assertEquals(270.0, r.kcal, 0.1)
        assertEquals(true, r.grams > 50)
    }

    @Test fun echteGrammBleiben() {
        assertEquals(30.0, P.fitToSpoken(listOf(item("Macaron", 30.0, 120.0)), "2 Macarons")[0].grams, 0.1)
    }
}

class AmountEditTest {
    private val e = de.healthbuddy.app.food.AmountEdit

    @org.junit.Test fun grammImNamen_wirdStueck() {
        val a = e.forEntry("Brötchen, 120 g", 324.0, 11.0, 63.0, 2.0)
        org.junit.Assert.assertEquals("Brötchen", a.base)
        org.junit.Assert.assertTrue(a.realGrams)
        val u = a.units[a.unitIndex]
        org.junit.Assert.assertEquals(2.0, a.count, 0.01)
        org.junit.Assert.assertEquals(324.0, a.per.kcal * a.count * u.grams / 100, 1.0)
        org.junit.Assert.assertEquals("Brötchen, 3 ${u.plural}", e.label(a.base, 3.0, u))
    }

    @org.junit.Test fun stueckImNamen() {
        val a = e.forEntry("Käse, 2 Scheiben", 216.0, 15.0, 0.0, 17.0)
        org.junit.Assert.assertEquals(2.0, a.count, 0.01)
        org.junit.Assert.assertEquals("Scheibe", a.units[a.unitIndex].singular)
    }

    @org.junit.Test fun ohneMenge_portionen() {
        val a = e.forEntry("Lasagne", 640.0, 32.0, 48.0, 34.0)
        org.junit.Assert.assertFalse(a.realGrams)
        org.junit.Assert.assertEquals(1.0, a.count, 0.01)
        org.junit.Assert.assertEquals(960.0, a.per.kcal * 1.5 * 100 / 100, 1.0)
        org.junit.Assert.assertEquals("Lasagne, 1,5 Portionen", e.label(a.base, 1.5, a.units[0]))
        org.junit.Assert.assertEquals("Lasagne", e.label(a.base, 1.0, a.units[0]))
        val b = e.forEntry("Lasagne, 1,5 Portionen", 960.0, 48.0, 72.0, 51.0)
        org.junit.Assert.assertEquals(1.5, b.count, 0.01)
        org.junit.Assert.assertEquals(640.0, b.per.kcal, 1.0)
    }

    @org.junit.Test fun milchInMl() {
        val a = e.forEntry("Milch, 300 ml", 192.0, 10.0, 14.0, 10.0)
        org.junit.Assert.assertTrue(a.units[a.unitIndex].grams <= 1.0 || a.count > 0)
        org.junit.Assert.assertEquals(192.0, a.per.kcal * a.count * a.units[a.unitIndex].grams / 100, 1.0)
    }
}

class CustomPieceTest {
    @org.junit.Test fun zimtsterneAlsStueck() {
        val p = de.healthbuddy.app.food.Portions
        p.loadCustom("")
        val r = p.fitToSpoken(listOf(de.healthbuddy.app.ai.FoodItem("Zimtstern", 50.0, 237.0)), "2 Zimtsterne")
        org.junit.Assert.assertEquals(20.0, r[0].grams, 0.1)
        org.junit.Assert.assertEquals(2.0, r[0].count!!, 0.01)
    }

    @org.junit.Test fun eigenesStueckgewicht() {
        val p = de.healthbuddy.app.food.Portions
        p.loadCustom("")
        p.setCustomPiece("Lebkuchenherz", 35.0)
        org.junit.Assert.assertEquals(35.0, p.countUnit("Lebkuchenherzen")!!.grams, 0.01)
        val r = p.fitToSpoken(listOf(de.healthbuddy.app.ai.FoodItem("Lebkuchenherz", 60.0, 230.0)), "3 Lebkuchenherzen")
        org.junit.Assert.assertEquals(105.0, r[0].grams, 0.1)
        p.setCustomPiece("Zimtstern", 12.0)
        org.junit.Assert.assertEquals(12.0, p.countUnit("Zimtstern")!!.grams, 0.01)
        org.junit.Assert.assertEquals("Zimtstern", p.countUnit("Zimtstern")!!.singular)
        val t = p.customText(); p.loadCustom(t)
        org.junit.Assert.assertEquals(t, p.customText())
        p.loadCustom("")
    }
}

class BlsSuggestTest {
    init { de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence()) }

    @org.junit.Test fun vorschlaege() {
        val a = de.healthbuddy.app.ai.Bls.suggest("apfel").map { it.name }
        println("apfel -> $a")
        org.junit.Assert.assertEquals("Apfel roh", a.first())
        val z = de.healthbuddy.app.ai.Bls.suggest("zimt").map { it.name }
        println("zimt -> $z")
        org.junit.Assert.assertTrue(z.isNotEmpty())
        val b = de.healthbuddy.app.ai.Bls.suggest("bröt").map { it.name }
        println("bröt -> $b")
        org.junit.Assert.assertEquals("Weizenbrötchen", b.first())
    }
}

class ReadinessTest {
    private fun nights(hrv: Double, rhr: Int, h: Double): List<de.healthbuddy.app.analysis.SleepNight> {
        val today = java.time.LocalDate.of(2026, 12, 20)
        return (0..20).map { b ->
            val d = today.minusDays(b.toLong()); val wake = d.atTime(7, 0)
            de.healthbuddy.app.analysis.SleepNight(d, wake.minusMinutes(((if (b == 0) h else 7.5) * 60).toLong()), wake,
                restingHr = if (b == 0) rhr else 55 + b % 3, hrvMs = if (b == 0) hrv else 50.0 + (b % 5) * 2)
        }
    }

    @org.junit.Test fun ampel() {
        val d = java.time.LocalDate.of(2026, 12, 20)
        val g = de.healthbuddy.app.analysis.ReadinessAnalysis.compute(nights(54.0, 55, 7.8), emptyList(), emptyMap(), 7.5, d)!!
        org.junit.Assert.assertEquals(de.healthbuddy.app.analysis.Light.GREEN, g.light)
        val r = de.healthbuddy.app.analysis.ReadinessAnalysis.compute(nights(30.0, 65, 5.0), emptyList(), emptyMap(), 7.5, d)!!
        org.junit.Assert.assertEquals(de.healthbuddy.app.analysis.Light.RED, r.light)
        org.junit.Assert.assertTrue(r.sickHint)
        println("grün ${g.score}, rot ${r.score}")
    }
}

class IllnessTest {
    private val today = java.time.LocalDate.of(2026, 12, 20)
    private fun nights(hrv: Double, rhr: Int, br: Double) = (0..20).map { b ->
        val d = today.minusDays(b.toLong()); val wake = d.atTime(7, 0)
        de.healthbuddy.app.analysis.SleepNight(d, wake.minusMinutes(450), wake,
            restingHr = if (b == 0) rhr else 55 + b % 3,
            hrvMs = if (b == 0) hrv else 50.0 + (b % 5) * 2,
            breathsPerMin = if (b == 0) br else 14.0 + (b % 3) * 0.2)
    }

    @Test fun normalNightNoWarning() {
        assertNull(de.healthbuddy.app.analysis.IllnessAnalysis.check(nights(52.0, 56, 14.2), emptyList(), emptyList(), emptyList(), today))
    }

    @Test fun oneSignalIsNotEnough() {
        assertNull(de.healthbuddy.app.analysis.IllnessAnalysis.check(nights(52.0, 64, 14.2), emptyList(), emptyList(), emptyList(), today))
    }

    @Test fun threeSignalsStrongWarning() {
        val w = de.healthbuddy.app.analysis.IllnessAnalysis.check(nights(31.0, 64, 16.5), emptyList(), emptyList(), emptyList(), today)!!
        assertEquals(3, w.signals.size)
        assertEquals(2, w.level)
    }
}

class FitnessTest {
    @Test fun fasterAtSameHeartRateCounts() {
        val r = de.healthbuddy.app.analysis.SportAnalysis.analyze(AnalysisSamples.workouts(), AnalysisSamples.resting(), emptyList(), 45, AnalysisSamples.today)
        val f = r.fitness!!
        val pace = f.metrics.first { it.label.startsWith("Tempo") }
        assertEquals(true, pace.better)
        assertEquals(true, f.improved >= 2)
    }
}

class HydrationTest {
    private val H = de.healthbuddy.app.analysis.Hydration
    @Test fun goals() {
        assertEquals(2000, H.goalMl(de.healthbuddy.app.goal.Sex.MALE, 45, 0))
        assertEquals(1600, H.goalMl(de.healthbuddy.app.goal.Sex.FEMALE, 40, 0))
        assertEquals(2500, H.goalMl(de.healthbuddy.app.goal.Sex.MALE, 45, 60))
    }
    @Test fun logRoundTrip() {
        val d = java.time.LocalDate.of(2026, 12, 20)
        val s = H.format(mapOf(d to 750, d.minusDays(1) to 1500), d)
        assertEquals(mapOf(d to 750, d.minusDays(1) to 1500), H.parse(s))
    }
    @Test fun waterWeight() {
        val d = java.time.LocalDate.of(2026, 12, 20)
        assertNull(H.waterWeightHint(listOf(d.minusDays(1) to 86.4, d to 86.7), d))
        assertEquals(true, H.waterWeightHint(listOf(d.minusDays(1) to 86.4, d to 87.2), d) != null)
    }
}

class WeekTest {
    @Test fun deficitBecomesFat() {
        val t = java.time.LocalDate.of(2026, 12, 20)
        val ds = (0L..13L).map { t.minusDays(it) }
        val r = de.healthbuddy.app.analysis.WeekAnalysis.build(
            t, ds.associateWith { 1700.0 }, ds.associateWith { 150.0 }, ds.associateWith { 9000L },
            emptyMap(), emptyMap(), emptyMap(), emptyList(), emptyMap(),
            2200, 150, 10000, 8.0, 2000, false,
        )!!
        assertEquals(7, r.loggedDays)
        assertEquals(3500.0, r.balanceKcal, 0.1)
        assertEquals(true, r.tiles.first { it.label == "Eiweiß" }.good)
    }
}
