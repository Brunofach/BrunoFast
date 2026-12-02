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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brunofach.brunofast.data.AppState
import com.brunofach.brunofast.data.Repository
import java.time.LocalDate

@Composable
fun TodayScreen(
    state: AppState,
    repo: Repository,
    hasStepSensor: Boolean,
    stepPermissionGranted: Boolean,
    onRequestStepPermission: () -> Unit,
) {
    val today = LocalDate.now().toEpochDay()
    val profile = state.profile ?: return
    val water = state.waterByDay[today] ?: 0
    val steps = state.stepsByDay[today] ?: 0

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard("Acqua") {
            Text(
                "$water / ${profile.waterGoalMl} ml",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = WaterBlue,
            )
            Spacer(Modifier.height(8.dp))
            ProgressBar(water.toFloat() / profile.waterGoalMl, WaterBlue)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(150, 250, 500).forEach { ml ->
                    FilledTonalButton(onClick = { repo.addWater(ml) }, modifier = Modifier.weight(1f)) {
                        Text("+$ml")
                    }
                }
            }
            OutlinedButton(
                onClick = { repo.addWater(-250) },
                enabled = water > 0,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Togli 250 ml") }
            Text(
                "Obiettivo predefinito dai valori EFSA per le bevande (2,0 L uomini, 1,6 L donne). Puoi cambiarlo nelle impostazioni.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        SectionCard("Passi") {
            when {
                !hasStepSensor -> Text("Il tuo telefono non ha un contapassi hardware, quindi i passi non sono disponibili.")
                !stepPermissionGranted -> {
                    Text("Per contare i passi serve il permesso \"Attività fisica\".")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onRequestStepPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Consenti contapassi")
                    }
                }
                else -> {
                    Text(
                        "$steps / ${profile.stepGoal}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(steps.toFloat() / profile.stepGoal, MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "I passi si aggiornano quando apri l'app: quelli fatti con l'app chiusa vengono aggiunti alla riapertura.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
