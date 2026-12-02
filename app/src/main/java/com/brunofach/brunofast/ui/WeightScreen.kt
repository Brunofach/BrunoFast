package com.brunofach.brunofast.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brunofach.brunofast.data.AppState
import com.brunofach.brunofast.data.Repository
import com.brunofach.brunofast.logic.HealthWarning
import com.brunofach.brunofast.logic.PlanCalculator
import com.brunofach.brunofast.logic.WarningLevel
import java.time.LocalDate

@Composable
fun WeightScreen(state: AppState, repo: Repository) {
    val profile = state.profile ?: return
    var input by remember { mutableStateOf("") }
    var newWarnings by remember { mutableStateOf<List<HealthWarning>>(emptyList()) }
    var planChanged by remember { mutableStateOf<String?>(null) }

    val current = state.currentWeight ?: profile.startWeight
    val bmi = PlanCalculator.bmi(current, profile.heightCm)
    val lost = profile.startWeight - current
    val totalToLose = profile.startWeight - profile.targetWeight
    val progress = if (totalToLose > 0) (lost / totalToLose).toFloat() else 0f
    val inputV = parseDecimal(input)
    val inputOk = inputV != null && inputV in 30.0..350.0

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard("Peso attuale") {
            Text("${current.it1()} kg", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("BMI ${bmi.it1()} · obiettivo ${profile.targetWeight.it1()} kg entro il ${profile.targetDate.format(DATE_IT)}")
            if (totalToLose > 0) {
                Spacer(Modifier.height(8.dp))
                ProgressBar(progress, MaterialTheme.colorScheme.primary)
                Text(
                    "Persi ${lost.it1()} kg su ${totalToLose.it1()} kg",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        SectionCard("Registra il peso di oggi") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberField(input, { input = it }, "Peso (kg)", modifier = Modifier.weight(1f), isError = input.isNotEmpty() && !inputOk)
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = inputOk,
                    onClick = {
                        val before = state.activePlan()
                        val beforeTitles = state.planResult()?.warnings?.map { it.title }?.toSet() ?: emptySet()
                        repo.addWeight(inputV!!)
                        input = ""
                        val after = repo.current
                        val res = after.planResult()
                        // mostra solo gli avvisi nuovi rispetto a prima della pesata
                        newWarnings = res?.warnings
                            ?.filter { it.level != WarningLevel.INFO && it.title !in beforeTitles }
                            ?: emptyList()
                        val newPlan = after.activePlan()
                        planChanged = if (newPlan != before) {
                            "Il piano si è aggiornato: da ${before.label} a ${newPlan.label}."
                        } else null
                    },
                ) { Text("Salva") }
            }
            planChanged?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }

        SectionCard("Andamento") {
            LineChart(state.weights.takeLast(30).map { it.kg }, profile.targetWeight, MaterialTheme.colorScheme.primary)
            Text("Linea tratteggiata: peso obiettivo", style = MaterialTheme.typography.bodySmall)
        }

        if (state.weights.isNotEmpty()) {
            SectionCard("Storico") {
                state.weights.reversed().take(20).forEach { w ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(LocalDate.ofEpochDay(w.epochDay).format(DATE_IT), modifier = Modifier.weight(1f))
                        Text("${w.kg.it1()} kg", fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { repo.deleteWeight(w.epochDay) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Elimina")
                        }
                    }
                }
            }
        }
    }

    if (newWarnings.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { newWarnings = emptyList() },
            title = { Text("Attenzione al tuo obiettivo") },
            text = {
                Column {
                    newWarnings.forEach {
                        Text("• ${it.title}", fontWeight = FontWeight.Bold)
                        Text(it.message, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Text("Puoi cambiare obiettivo o data dalle impostazioni.")
                }
            },
            confirmButton = { TextButton(onClick = { newWarnings = emptyList() }) { Text("Ho capito") } },
        )
    }
}
