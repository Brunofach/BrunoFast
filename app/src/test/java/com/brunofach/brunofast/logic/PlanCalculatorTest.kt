package com.brunofach.brunofast.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanCalculatorTest {

    private val today = LocalDate.of(2026, 12, 2)

    private fun eval(
        current: Double,
        target: Double,
        days: Long,
        age: Int = 30,
        height: Double = 175.0,
    ) = PlanCalculator.evaluate(age, height, current, target, today, today.plusDays(days))

    private fun PlanResult.titles() = warnings.map { it.title }

    @Test
    fun bmi() {
        assertEquals(20.1, PlanCalculator.bmi(58.0, 170.0), 0.05) // esempio OMS
    }

    @Test
    fun ritmoLento_14_10_senzaAvvisi() {
        // 80 kg, -4 kg in 140 giorni = 0,2 kg/sett = 0,25% -> 14:10
        val r = eval(80.0, 76.0, 140)
        assertEquals(FastingPlan.P14_10, r.suggestedPlan)
        assertFalse(r.hasWarnings)
    }

    @Test
    fun ritmoMedio_16_8() {
        // 80 kg, -8 kg in 140 giorni = 0,4 kg/sett = 0,5%... usa 0,5 kg/sett = 0,625%
        val r = eval(80.0, 70.0, 140)
        assertEquals(0.5, r.kgPerWeek, 0.001)
        assertEquals(FastingPlan.P16_8, r.suggestedPlan)
        assertFalse(r.hasWarnings)
    }

    @Test
    fun ritmoAlto_18_6_entroSoglia() {
        // 80 kg, 0,8 kg/sett = 1% -> 18:6, soglia max(1, 0,8) = 1 kg -> nessun avviso
        val r = eval(80.0, 72.0, 70)
        assertEquals(0.8, r.kgPerWeek, 0.001)
        assertEquals(FastingPlan.P18_6, r.suggestedPlan)
        assertFalse(r.hasWarnings)
    }

    @Test
    fun oltreUnKg_avviso() {
        // 80 kg, 1,5 kg/sett -> sopra 1 kg -> avviso normale
        val r = eval(80.0, 65.0, 70)
        assertTrue(r.titles().contains("Ritmo troppo veloce"))
    }

    @Test
    fun obesitaGrave_sogliaPercentuale() {
        // 150 kg: soglia 1,5 kg/sett. 1,4 kg/sett -> nessun avviso
        val ok = eval(150.0, 136.0, 70, height = 175.0)
        assertEquals(1.4, ok.kgPerWeek, 0.001)
        assertFalse(ok.titles().contains("Ritmo troppo veloce"))
        // 2 kg/sett -> avviso normale
        val warn = eval(150.0, 130.0, 70, height = 175.0)
        assertTrue(warn.titles().contains("Ritmo troppo veloce"))
    }

    @Test
    fun oltre2virgola5_avvisoForte() {
        val r = eval(150.0, 120.0, 70) // 3 kg/sett
        assertTrue(r.titles().contains("Ritmo molto rischioso"))
        assertFalse(r.titles().contains("Ritmo troppo veloce"))
    }

    @Test
    fun obiettivoSottopeso() {
        // 175 cm, 50 kg -> BMI 16,3
        val r = eval(70.0, 50.0, 365)
        assertTrue(r.titles().contains("Peso obiettivo troppo basso"))
    }

    @Test
    fun minorenne() {
        val r = eval(80.0, 76.0, 140, age = 16)
        assertTrue(r.titles().contains("Età inferiore a 18 anni"))
    }

    @Test
    fun giaSottopeso() {
        val r = eval(52.0, 50.0, 140) // BMI 17
        assertTrue(r.titles().contains("Sei già sottopeso"))
    }

    @Test
    fun nessunaPerdita_14_10_soloInfo() {
        val r = eval(70.0, 72.0, 60)
        assertEquals(FastingPlan.P14_10, r.suggestedPlan)
        assertFalse(r.hasWarnings)
    }

    @Test
    fun dataPassata() {
        val r = eval(80.0, 75.0, 0)
        assertTrue(r.titles().contains("Data obiettivo non valida"))
    }
}
