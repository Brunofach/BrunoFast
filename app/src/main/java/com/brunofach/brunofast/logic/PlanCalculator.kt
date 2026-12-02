package com.brunofach.brunofast.logic

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max

enum class Sex { MALE, FEMALE }

/** Piano di digiuno: ore di digiuno + ore della finestra alimentare = 24. */
data class FastingPlan(val fastHours: Int) {
    val eatHours: Int get() = 24 - fastHours
    val label: String get() = "$fastHours:$eatHours"

    companion object {
        val P14_10 = FastingPlan(14)
        val P16_8 = FastingPlan(16)
        val P18_6 = FastingPlan(18)
        val PRESETS = listOf(P14_10, P16_8, P18_6)
    }
}

enum class WarningLevel { INFO, WARNING, STRONG }

data class HealthWarning(val level: WarningLevel, val title: String, val message: String)

data class PlanResult(
    val currentWeight: Double,
    val targetWeight: Double,
    val daysLeft: Long,
    val kgToLose: Double,
    val kgPerWeek: Double,
    val percentPerWeek: Double,
    val currentBmi: Double,
    val targetBmi: Double,
    val suggestedPlan: FastingPlan,
    val warnings: List<HealthWarning>,
) {
    val hasWarnings: Boolean get() = warnings.any { it.level != WarningLevel.INFO }
}

/**
 * Soglie usate (concordate con l'utente, da fonti ufficiali):
 * - NHS / NICE CG189: perdita di peso consigliata al massimo 0,5–1 kg a settimana.
 * - Approccio percentuale: circa 0,5–1% del peso corporeo a settimana.
 *   Avviso sopra max(1 kg, 1% del peso).
 * - Diete ipocaloriche drastiche sotto controllo medico (NIH Task Force, JAMA 1993):
 *   media 1,5–2,5 kg a settimana. Avviso forte sopra 2,5 kg.
 * - OMS: BMI < 18,5 = sottopeso.
 * - Digiuno intermittente non raccomandato sotto i 18 anni (healthdirect, BHF).
 */
object PlanCalculator {

    const val UNDERWEIGHT_BMI = 18.5
    const val MIN_AGE = 18
    const val BASE_MAX_KG_PER_WEEK = 1.0
    const val MAX_PERCENT_PER_WEEK = 1.0
    const val STRONG_KG_PER_WEEK = 2.5

    fun bmi(weightKg: Double, heightCm: Double): Double {
        val m = heightCm / 100.0
        return if (m <= 0) 0.0 else weightKg / (m * m)
    }

    /** Soglia di avviso in kg/settimana: max(1 kg, 1% del peso attuale). */
    fun warningThresholdKgPerWeek(currentWeight: Double): Double =
        max(BASE_MAX_KG_PER_WEEK, currentWeight * MAX_PERCENT_PER_WEEK / 100.0)

    /** Piano suggerito in base alla % di peso da perdere a settimana. */
    fun suggestPlan(percentPerWeek: Double): FastingPlan = when {
        percentPerWeek <= 0.5 -> FastingPlan.P14_10
        percentPerWeek <= 0.75 -> FastingPlan.P16_8
        else -> FastingPlan.P18_6
    }

    fun evaluate(
        age: Int,
        heightCm: Double,
        currentWeight: Double,
        targetWeight: Double,
        today: LocalDate,
        targetDate: LocalDate,
    ): PlanResult {
        val warnings = mutableListOf<HealthWarning>()
        val daysLeft = ChronoUnit.DAYS.between(today, targetDate)
        val kgToLose = currentWeight - targetWeight
        val weeks = if (daysLeft > 0) daysLeft / 7.0 else 0.0
        val kgPerWeek = if (kgToLose > 0 && weeks > 0) kgToLose / weeks else 0.0
        val percentPerWeek = if (currentWeight > 0) kgPerWeek / currentWeight * 100.0 else 0.0
        val currentBmi = bmi(currentWeight, heightCm)
        val targetBmi = bmi(targetWeight, heightCm)

        if (age in 1 until MIN_AGE) {
            warnings += HealthWarning(
                WarningLevel.STRONG,
                "Età inferiore a 18 anni",
                "Il digiuno intermittente non è raccomandato per bambini e adolescenti, " +
                    "che hanno bisogno di energia per crescere. Parlane con un medico."
            )
        }
        if (currentBmi > 0 && currentBmi < UNDERWEIGHT_BMI) {
            warnings += HealthWarning(
                WarningLevel.STRONG,
                "Sei già sottopeso",
                "Il tuo BMI attuale è ${fmt1(currentBmi)} (sotto 18,5 secondo l'OMS). " +
                    "Il digiuno intermittente non è indicato per chi è sottopeso."
            )
        }
        if (kgToLose > 0 && targetBmi < UNDERWEIGHT_BMI) {
            warnings += HealthWarning(
                WarningLevel.STRONG,
                "Peso obiettivo troppo basso",
                "Con ${fmt1(targetWeight)} kg il tuo BMI sarebbe ${fmt1(targetBmi)}: " +
                    "sotto 18,5 l'OMS lo classifica come sottopeso."
            )
        }
        if (daysLeft <= 0) {
            warnings += HealthWarning(
                WarningLevel.WARNING,
                "Data obiettivo non valida",
                "La data obiettivo deve essere successiva a oggi."
            )
        }
        if (kgToLose <= 0) {
            warnings += HealthWarning(
                WarningLevel.INFO,
                "Nessun peso da perdere",
                "Il peso obiettivo non è inferiore al peso attuale: ti suggerisco il piano più leggero (14:10)."
            )
        } else if (daysLeft > 0) {
            val threshold = warningThresholdKgPerWeek(currentWeight)
            if (kgPerWeek > STRONG_KG_PER_WEEK) {
                warnings += HealthWarning(
                    WarningLevel.STRONG,
                    "Ritmo molto rischioso",
                    "Servirebbero ${fmt2(kgPerWeek)} kg a settimana: è più della perdita media " +
                        "(1,5–2,5 kg/sett.) ottenuta con diete drastiche sotto controllo medico. " +
                        "Valuta una data più lontana o parlane con un medico."
                )
            } else if (kgPerWeek > threshold) {
                warnings += HealthWarning(
                    WarningLevel.WARNING,
                    "Ritmo troppo veloce",
                    "Servirebbero ${fmt2(kgPerWeek)} kg a settimana (${fmt2(percentPerWeek)}% del peso). " +
                        "Per te la soglia consigliata è ${fmt2(threshold)} kg/sett. " +
                        "(NHS/NICE: 0,5–1 kg; circa 1% del peso a settimana)."
                )
            }
        }

        val plan = if (kgToLose <= 0 || daysLeft <= 0) FastingPlan.P14_10 else suggestPlan(percentPerWeek)

        return PlanResult(
            currentWeight = currentWeight,
            targetWeight = targetWeight,
            daysLeft = daysLeft,
            kgToLose = kgToLose,
            kgPerWeek = kgPerWeek,
            percentPerWeek = percentPerWeek,
            currentBmi = currentBmi,
            targetBmi = targetBmi,
            suggestedPlan = plan,
            warnings = warnings,
        )
    }

    fun fmt1(v: Double): String = String.format(Locale.ITALY, "%.1f", v)
    fun fmt2(v: Double): String = String.format(Locale.ITALY, "%.2f", v)
}
