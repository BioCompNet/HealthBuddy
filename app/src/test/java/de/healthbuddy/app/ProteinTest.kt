package de.healthbuddy.app

import de.healthbuddy.app.food.Protein
import de.healthbuddy.app.food.ProteinLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProteinTest {
    @Test
    fun levelsNeedShareAndAmount() {
        assertEquals(ProteinLevel.HIGH, Protein.level(164.0, 34.8)) // Hähnchenbrust 150 g
        assertEquals(ProteinLevel.HIGH, Protein.level(96.0, 15.5)) // Skyr 150 g
        assertEquals(ProteinLevel.SOME, Protein.level(209.0, 7.9)) // Haferflocken 60 g
        assertEquals(ProteinLevel.SOME, Protein.level(53.0, 5.4)) // Brokkoli: hoher Anteil, wenig Gramm
        assertEquals(ProteinLevel.LOW, Protein.level(246.0, 5.5)) // Reis: genug Gramm, kleiner Anteil
        assertEquals(ProteinLevel.LOW, Protein.level(79.0, 1.3)) // Banane
    }

    @Test
    fun thresholdsAreInclusive() {
        assertEquals(ProteinLevel.HIGH, Protein.level(200.0, 10.0))
        assertEquals(ProteinLevel.SOME, Protein.level(200.0, 9.9))
        assertEquals(ProteinLevel.LOW, Protein.level(100.0, 4.9))
    }

    @Test
    fun missingProteinHasNoLevel() = assertNull(Protein.level(300.0, 0.0))

    @Test
    fun usualPortionUsesTheMainWord() {
        assertEquals(250.0, Protein.usualGrams("Speisequark Magerstufe, Magerquark < 10 % Fett i. Tr."), 0.0)
        assertEquals(100.0, Protein.usualGrams("Nusskranz (Quark-Öl-Teig)"), 0.0)
        assertEquals(100.0, Protein.usualGrams("Quark-Plunder"), 0.0)
        assertEquals(60.0, Protein.usualGrams("Weizenbrötchen mit Quark"), 0.0)
        assertEquals(200.0, Protein.usualGrams("Körniger Frischkäse"), 0.0)
    }

    @Test
    fun mealTargetIsAQuarterOfTheDay() = assertEquals(32.5, Protein.mealTarget(130), 0.0)
}
