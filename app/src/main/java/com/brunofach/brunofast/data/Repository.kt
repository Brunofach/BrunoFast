package com.brunofach.brunofast.data

import android.content.Context
import android.content.SharedPreferences
import com.brunofach.brunofast.logic.Sex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Tutti i dati restano solo sul telefono (SharedPreferences, in JSON). */
class Repository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("brunofast", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppState> = _state.asStateFlow()

    val current: AppState get() = _state.value

    @Synchronized
    fun update(transform: (AppState) -> AppState) {
        val next = transform(_state.value)
        _state.value = next
        save(next)
    }

    // ---------- azioni ----------

    fun saveProfile(profile: Profile) = update { s ->
        val weights = if (s.weights.isEmpty()) {
            listOf(WeightEntry(LocalDate.now().toEpochDay(), profile.startWeight))
        } else s.weights
        s.copy(profile = profile, weights = weights)
    }

    fun startFast(nowMillis: Long, targetHours: Int) = update {
        it.copy(activeFastStart = nowMillis, activeFastTargetHours = targetHours)
    }

    fun endFast(nowMillis: Long) = update { s ->
        val start = s.activeFastStart ?: return@update s
        s.copy(
            activeFastStart = null,
            lastFastEnd = nowMillis,
            fasts = s.fasts + FastRecord(start, nowMillis, s.activeFastTargetHours),
        )
    }

    fun cancelFast() = update { it.copy(activeFastStart = null) }

    fun addWater(ml: Int, day: Long = LocalDate.now().toEpochDay()) = update { s ->
        val v = ((s.waterByDay[day] ?: 0) + ml).coerceAtLeast(0)
        s.copy(waterByDay = s.waterByDay + (day to v))
    }

    fun addWeight(kg: Double, day: Long = LocalDate.now().toEpochDay()) = update { s ->
        s.copy(weights = (s.weights.filter { it.epochDay != day } + WeightEntry(day, kg)).sortedBy { it.epochDay })
    }

    fun deleteWeight(day: Long) = update { s -> s.copy(weights = s.weights.filter { it.epochDay != day }) }

    /**
     * Il sensore TYPE_STEP_COUNTER dà i passi totali dall'ultimo riavvio.
     * Sommiamo le differenze tra una lettura e l'altra al giorno corrente.
     */
    fun onStepSensor(value: Float, day: Long = LocalDate.now().toEpochDay()) = update { s ->
        val last = s.stepLastSensorValue
        val delta = when {
            last < 0f -> 0f                // prima lettura in assoluto
            value >= last -> value - last
            else -> value                  // il telefono è stato riavviato
        }
        val today = (s.stepsByDay[day] ?: 0) + delta.toInt()
        s.copy(stepLastSensorValue = value, stepsByDay = s.stepsByDay + (day to today))
    }

    fun resetAll() = update { AppState() }

    // ---------- persistenza ----------

    private fun save(s: AppState) {
        prefs.edit().putString(KEY, toJson(s).toString()).apply()
    }

    private fun load(): AppState {
        val raw = prefs.getString(KEY, null) ?: return AppState()
        return try {
            fromJson(JSONObject(raw))
        } catch (e: Exception) {
            AppState()
        }
    }

    private fun toJson(s: AppState): JSONObject {
        val o = JSONObject()
        s.profile?.let { p ->
            o.put("profile", JSONObject().apply {
                put("sex", p.sex.name)
                put("age", p.age)
                put("heightCm", p.heightCm)
                put("startWeight", p.startWeight)
                put("targetWeight", p.targetWeight)
                put("targetDate", p.targetDateEpochDay)
                if (p.manualFastHours != null) put("manualFastHours", p.manualFastHours)
                put("waterGoalMl", p.waterGoalMl)
                put("stepGoal", p.stepGoal)
                put("notif", p.notificationsEnabled)
                put("waterRem", p.waterRemindersEnabled)
            })
        }
        s.activeFastStart?.let { o.put("activeFastStart", it) }
        o.put("activeFastTargetHours", s.activeFastTargetHours)
        s.lastFastEnd?.let { o.put("lastFastEnd", it) }
        o.put("fasts", JSONArray().apply {
            s.fasts.forEach { f ->
                put(JSONObject().apply {
                    put("s", f.startMillis); put("e", f.endMillis); put("t", f.targetHours)
                })
            }
        })
        o.put("weights", JSONArray().apply {
            s.weights.forEach { w -> put(JSONObject().apply { put("d", w.epochDay); put("kg", w.kg) }) }
        })
        o.put("water", mapToJson(s.waterByDay))
        o.put("steps", mapToJson(s.stepsByDay))
        o.put("stepLast", s.stepLastSensorValue.toDouble())
        return o
    }

    private fun fromJson(o: JSONObject): AppState {
        val profile = o.optJSONObject("profile")?.let { p ->
            Profile(
                sex = Sex.valueOf(p.getString("sex")),
                age = p.getInt("age"),
                heightCm = p.getDouble("heightCm"),
                startWeight = p.getDouble("startWeight"),
                targetWeight = p.getDouble("targetWeight"),
                targetDateEpochDay = p.getLong("targetDate"),
                manualFastHours = if (p.has("manualFastHours")) p.getInt("manualFastHours") else null,
                waterGoalMl = p.getInt("waterGoalMl"),
                stepGoal = p.optInt("stepGoal", 8000),
                notificationsEnabled = p.optBoolean("notif", true),
                waterRemindersEnabled = p.optBoolean("waterRem", true),
            )
        }
        val fasts = mutableListOf<FastRecord>()
        o.optJSONArray("fasts")?.let { a ->
            for (i in 0 until a.length()) {
                val f = a.getJSONObject(i)
                fasts += FastRecord(f.getLong("s"), f.getLong("e"), f.getInt("t"))
            }
        }
        val weights = mutableListOf<WeightEntry>()
        o.optJSONArray("weights")?.let { a ->
            for (i in 0 until a.length()) {
                val w = a.getJSONObject(i)
                weights += WeightEntry(w.getLong("d"), w.getDouble("kg"))
            }
        }
        return AppState(
            profile = profile,
            activeFastStart = if (o.has("activeFastStart")) o.getLong("activeFastStart") else null,
            activeFastTargetHours = o.optInt("activeFastTargetHours", 16),
            lastFastEnd = if (o.has("lastFastEnd")) o.getLong("lastFastEnd") else null,
            fasts = fasts,
            weights = weights.sortedBy { it.epochDay },
            waterByDay = jsonToMap(o.optJSONObject("water")),
            stepsByDay = jsonToMap(o.optJSONObject("steps")),
            stepLastSensorValue = o.optDouble("stepLast", -1.0).toFloat(),
        )
    }

    private fun mapToJson(m: Map<Long, Int>) = JSONObject().apply {
        m.forEach { (k, v) -> put(k.toString(), v) }
    }

    private fun jsonToMap(o: JSONObject?): Map<Long, Int> {
        if (o == null) return emptyMap()
        val out = mutableMapOf<Long, Int>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k.toLong()] = o.getInt(k)
        }
        return out
    }

    companion object {
        private const val KEY = "state_v1"

        @Volatile
        private var instance: Repository? = null

        fun get(context: Context): Repository =
            instance ?: synchronized(this) {
                instance ?: Repository(context).also { instance = it }
            }
    }
}
