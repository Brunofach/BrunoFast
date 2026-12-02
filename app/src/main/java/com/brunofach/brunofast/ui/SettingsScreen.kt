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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.brunofach.brunofast.data.AppState
import com.brunofach.brunofast.data.Repository
import com.brunofach.brunofast.notify.Notifier

@Composable
fun SettingsScreen(
    state: AppState,
    repo: Repository,
    onEditProfile: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
) {
    val context = LocalContext.current
    val profile = state.profile ?: return
    var water by remember(profile.waterGoalMl) { mutableStateOf(profile.waterGoalMl.toString()) }
    var stepGoal by remember(profile.stepGoal) { mutableStateOf(profile.stepGoal.toString()) }
    var confirmReset by remember { mutableStateOf(false) }

    val waterV = water.trim().toIntOrNull()
    val stepV = stepGoal.trim().toIntOrNull()
    val goalsOk = waterV != null && waterV in 500..6000 && stepV != null && stepV in 500..50000

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard("Profilo e obiettivo") {
            Text("Età ${profile.age} · ${profile.heightCm.it1()} cm · obiettivo ${profile.targetWeight.it1()} kg")
            Text("Entro il ${profile.targetDate.format(DATE_IT)}")
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onEditProfile, modifier = Modifier.fillMaxWidth()) { Text("Modifica profilo e obiettivo") }
        }

        SectionCard("Obiettivi giornalieri") {
            NumberField(water, { water = it }, "Acqua (ml al giorno)", decimal = false)
            Spacer(Modifier.height(8.dp))
            NumberField(stepGoal, { stepGoal = it }, "Passi al giorno", decimal = false)
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = goalsOk,
                onClick = {
                    repo.update { s -> s.copy(profile = s.profile?.copy(waterGoalMl = waterV!!, stepGoal = stepV!!)) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Salva obiettivi") }
        }

        SectionCard("Notifiche") {
            SwitchRow("Inizio e fine digiuno", profile.notificationsEnabled) { on ->
                repo.update { s -> s.copy(profile = s.profile?.copy(notificationsEnabled = on)) }
                if (on) onRequestNotificationPermission()
                Notifier.rescheduleAll(context)
            }
            SwitchRow("Promemoria acqua (ogni ~2 ore, 9–21)", profile.waterRemindersEnabled) { on ->
                repo.update { s -> s.copy(profile = s.profile?.copy(waterRemindersEnabled = on)) }
                if (on) onRequestNotificationPermission()
                Notifier.scheduleWaterReminders(context)
            }
        }

        SectionCard("Fonti delle soglie") {
            listOf(
                "Perdita di peso: NHS e NICE CG189, 0,5–1 kg a settimana; circa 1% del peso a settimana. Avviso sopra max(1 kg, 1%).",
                "Avviso forte sopra 2,5 kg/sett.: oltre la media (1,5–2,5 kg) delle diete drastiche sotto controllo medico (NIH, JAMA 1993).",
                "Sottopeso: BMI sotto 18,5 (OMS).",
                "Acqua da bevande: 2,0 L uomini, 1,6 L donne (EFSA).",
                "Digiuno sconsigliato sotto i 18 anni, in gravidanza/allattamento, con disturbi alimentari (healthdirect, BHF).",
                "L'obiettivo passi (8.000 di default) non viene da una linea guida: è modificabile.",
            ).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp)) }
        }

        Button(
            onClick = { confirmReset = true },
            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Cancella tutti i dati") }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Cancellare tutti i dati?") },
            text = { Text("Profilo, digiuni, peso, acqua e passi verranno eliminati da questo telefono. Non si può annullare.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    Notifier.cancelFastAlarms(context)
                    repo.resetAll()
                    Notifier.scheduleWaterReminders(context)
                }) { Text("Cancella", color = DangerRed) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
