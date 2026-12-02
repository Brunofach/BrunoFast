package com.brunofach.brunofast.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brunofach.brunofast.data.Profile
import com.brunofach.brunofast.logic.PlanCalculator
import com.brunofach.brunofast.logic.Sex
import com.brunofach.brunofast.logic.WarningLevel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

val DATE_IT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)

/** Schermata iniziale con avvertenze sulla salute. */
@Composable
fun DisclaimerScreen(onAccept: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Benvenuto in BrunoFast", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "BrunoFast ti aiuta a seguire il digiuno intermittente, l'acqua, i passi e il peso. " +
                "Non è un dispositivo medico e non sostituisce il parere di un medico."
        )
        SectionCard("Il digiuno intermittente non è raccomandato se:") {
            listOf(
                "hai meno di 18 anni",
                "sei in gravidanza o allatti",
                "hai o hai avuto un disturbo alimentare",
                "sei sottopeso",
                "hai il diabete o prendi farmaci che richiedono pasti regolari (solo con il medico)",
            ).forEach { Text("• $it", modifier = Modifier.padding(vertical = 2.dp)) }
        }
        Text(
            "Se hai capogiri, svenimenti o ti senti male durante il digiuno, interrompilo e contatta un medico.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Fonti: NHS, NICE CG189, OMS, EFSA, healthdirect (governo australiano).",
            style = MaterialTheme.typography.bodySmall,
        )
        Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) { Text("Ho capito, continua") }
    }
}

/** Form per profilo e obiettivo, con anteprima del piano e degli avvisi. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileForm(
    initial: Profile?,
    currentWeightOverride: Double?,
    title: String,
    saveLabel: String,
    onSave: (profile: Profile, currentWeight: Double) -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    var sex by rememberSaveable { mutableStateOf(initial?.sex ?: Sex.MALE) }
    var age by rememberSaveable { mutableStateOf(initial?.age?.toString() ?: "") }
    var height by rememberSaveable { mutableStateOf(initial?.heightCm?.it1() ?: "") }
    var weight by rememberSaveable {
        mutableStateOf((currentWeightOverride ?: initial?.startWeight)?.it1() ?: "")
    }
    var target by rememberSaveable { mutableStateOf(initial?.targetWeight?.it1() ?: "") }
    var targetDay by rememberSaveable {
        mutableStateOf(initial?.targetDateEpochDay ?: LocalDate.now().plusWeeks(12).toEpochDay())
    }
    var showPicker by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    val ageV = age.trim().toIntOrNull()
    val heightV = parseDecimal(height)
    val weightV = parseDecimal(weight)
    val targetV = parseDecimal(target)
    val targetDate = LocalDate.ofEpochDay(targetDay)

    val ageOk = ageV != null && ageV in 10..100
    val heightOk = heightV != null && heightV in 100.0..250.0
    val weightOk = weightV != null && weightV in 30.0..350.0
    val targetOk = targetV != null && targetV in 30.0..350.0
    val dateOk = targetDate.isAfter(LocalDate.now())
    val allOk = ageOk && heightOk && weightOk && targetOk && dateOk

    val result = if (allOk) {
        PlanCalculator.evaluate(ageV!!, heightV!!, weightV!!, targetV!!, LocalDate.now(), targetDate)
    } else null

    fun buildProfile(): Profile = Profile(
        sex = sex,
        age = ageV!!,
        heightCm = heightV!!,
        startWeight = initial?.startWeight ?: weightV!!,
        targetWeight = targetV!!,
        targetDateEpochDay = targetDay,
        manualFastHours = initial?.manualFastHours,
        waterGoalMl = initial?.waterGoalMl ?: Profile.defaultWaterGoal(sex),
        stepGoal = initial?.stepGoal ?: 8000,
        notificationsEnabled = initial?.notificationsEnabled ?: true,
        waterRemindersEnabled = initial?.waterRemindersEnabled ?: true,
    )

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SectionCard("Chi sei") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sex.values().forEach { s ->
                    Row(
                        Modifier
                            .selectable(selected = sex == s, onClick = { sex = s })
                            .padding(end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = sex == s, onClick = { sex = s })
                        Text(if (s == Sex.MALE) "Uomo" else "Donna")
                    }
                }
            }
            NumberField(age, { age = it }, "Età (anni)", decimal = false, isError = age.isNotEmpty() && !ageOk)
            Spacer(Modifier.height(8.dp))
            NumberField(height, { height = it }, "Altezza (cm)", isError = height.isNotEmpty() && !heightOk)
            Spacer(Modifier.height(8.dp))
            NumberField(weight, { weight = it }, "Peso attuale (kg)", isError = weight.isNotEmpty() && !weightOk)
        }

        SectionCard("Il tuo obiettivo") {
            NumberField(target, { target = it }, "Peso obiettivo (kg)", isError = target.isNotEmpty() && !targetOk)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Entro il: ${targetDate.format(DATE_IT)}")
            }
            if (!dateOk) {
                Text("La data deve essere successiva a oggi.", color = DangerRed, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (result != null) {
            SectionCard("Il tuo piano") {
                if (result.kgToLose > 0) {
                    Text("Da perdere: ${result.kgToLose.it1()} kg in ${result.daysLeft} giorni")
                    Text("Ritmo richiesto: ${result.kgPerWeek.it2()} kg/settimana (${result.percentPerWeek.it2()}% del peso)")
                }
                Text("BMI attuale: ${result.currentBmi.it1()} → obiettivo: ${result.targetBmi.it1()}")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Piano suggerito: ${result.suggestedPlan.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Il peso dipende soprattutto dalle calorie: il piano è un suggerimento, non una garanzia.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            result.warnings.forEach { WarningCard(it) }
        }

        Button(
            onClick = {
                if (result != null && result.hasWarnings) showConfirm = true else onSave(buildProfile(), weightV!!)
            },
            enabled = allOk,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(saveLabel) }
        if (onCancel != null) {
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Annulla") }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = targetDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        targetDay = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Annulla") } },
        ) {
            DatePicker(state = state)
        }
    }

    if (showConfirm && result != null) {
        val strong = result.warnings.any { it.level == WarningLevel.STRONG }
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text(if (strong) "Attenzione: obiettivo rischioso" else "Attenzione") },
            text = {
                Column {
                    result.warnings.filter { it.level != WarningLevel.INFO }.forEach {
                        Text("• ${it.title}", fontWeight = FontWeight.Bold)
                        Text(it.message, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Text("Vuoi salvare comunque questo obiettivo?")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    onSave(buildProfile(), weightV!!)
                }) { Text("Salva comunque") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Modifica") }
            },
        )
    }
}
