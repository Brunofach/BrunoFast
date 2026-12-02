package com.brunofach.brunofast.data

import com.brunofach.brunofast.logic.FastingPlan
import com.brunofach.brunofast.logic.PlanCalculator
import com.brunofach.brunofast.logic.PlanResult
import com.brunofach.brunofast.logic.Sex
import java.time.LocalDate

data class Profile(
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val startWeight: Double,
    val targetWeight: Double,
    val targetDateEpochDay: Long,
    /** null = usa il piano suggerito; altrimenti ore di digiuno scelte a mano (12..23). */
    val manualFastHours: Int? = null,
    val waterGoalMl: Int,
    val stepGoal: Int = 8000,
    val notificationsEnabled: Boolean = true,
    val waterRemindersEnabled: Boolean = true,
) {
    val targetDate: LocalDate get() = LocalDate.ofEpochDay(targetDateEpochDay)

    companion object {
        /** EFSA: assunzione adeguata di liquidi da bevande ≈ 2,0 L uomini, 1,6 L donne. */
        fun defaultWaterGoal(sex: Sex): Int = if (sex == Sex.MALE) 2000 else 1600
    }
}

data class FastRecord(val startMillis: Long, val endMillis: Long, val targetHours: Int) {
    val hours: Double get() = (endMillis - startMillis) / 3_600_000.0
    val completed: Boolean get() = hours >= targetHours
}

data class WeightEntry(val epochDay: Long, val kg: Double)

data class AppState(
    val profile: Profile? = null,
    val activeFastStart: Long? = null,
    val activeFastTargetHours: Int = 16,
    val lastFastEnd: Long? = null,
    val fasts: List<FastRecord> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val waterByDay: Map<Long, Int> = emptyMap(),
    val stepsByDay: Map<Long, Int> = emptyMap(),
    val stepLastSensorValue: Float = -1f,
) {
    /** Peso più recente registrato, o quello iniziale del profilo. */
    val currentWeight: Double?
        get() = weights.maxByOrNull { it.epochDay }?.kg ?: profile?.startWeight

    fun planResult(today: LocalDate = LocalDate.now()): PlanResult? {
        val p = profile ?: return null
        val w = currentWeight ?: return null
        return PlanCalculator.evaluate(p.age, p.heightCm, w, p.targetWeight, today, p.targetDate)
    }

    fun activePlan(today: LocalDate = LocalDate.now()): FastingPlan {
        val manual = profile?.manualFastHours
        if (manual != null) return FastingPlan(manual)
        return planResult(today)?.suggestedPlan ?: FastingPlan.P16_8
    }
}
