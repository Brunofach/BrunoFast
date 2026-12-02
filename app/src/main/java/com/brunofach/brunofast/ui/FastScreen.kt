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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brunofach.brunofast.data.AppState
import com.brunofach.brunofast.data.Repository
import com.brunofach.brunofast.logic.FastingPlan
import com.brunofach.brunofast.notify.Notifier
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun clock(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(TIME_FMT)

@Composable
fun FastScreen(state: AppState, repo: Repository) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    var showPlanDialog by remember { mutableStateOf(false) }
    var showEndConfirm by remember { mutableStateOf(false) }

    val plan = state.activePlan()
    val result = state.planResult()
    val isManual = state.profile?.manualFastHours != null

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Piano attuale", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "${plan.label}  ·  ${if (isManual) "scelto da te" else "suggerito"}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (result != null && result.kgToLose > 0 && result.daysLeft > 0) {
                        Text(
                            "Ritmo: ${result.kgPerWeek.it2()} kg/sett. · mancano ${result.daysLeft} giorni",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (isManual && result != null && result.suggestedPlan != plan) {
                        Text(
                            "Il piano suggerito per il tuo obiettivo è ${result.suggestedPlan.label}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                TextButton(onClick = { showPlanDialog = true }) { Text("Cambia") }
            }
        }

        result?.warnings?.filter { it.level != com.brunofach.brunofast.logic.WarningLevel.INFO }
            ?.forEach { WarningCard(it) }

        Spacer(Modifier.height(8.dp))

        val start = state.activeFastStart
        if (start != null) {
            val targetMs = state.activeFastTargetHours * 3_600_000L
            val elapsed = now - start
            val progress = elapsed.toFloat() / targetMs
            val done = elapsed >= targetMs
            ProgressRing(progress, if (done) Amber else MaterialTheme.colorScheme.primary) {
                Text("In digiuno", style = MaterialTheme.typography.labelLarge)
                Text(formatDuration(elapsed), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text(
                    if (done) "Obiettivo raggiunto!" else "Mancano ${formatDuration(targetMs - elapsed)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text("Iniziato alle ${clock(start)} · fine prevista alle ${clock(start + targetMs)}")
            Button(
                onClick = {
                    if (done) {
                        repo.endFast(System.currentTimeMillis())
                        Notifier.onFastEnded(context, System.currentTimeMillis(), plan.eatHours)
                    } else showEndConfirm = true
                },
                colors = if (done) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(containerColor = WarnOrange),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (done) "Termina digiuno" else "Termina in anticipo") }
            TextButton(onClick = {
                repo.cancelFast()
                Notifier.cancelFastAlarms(context)
            }) { Text("Annulla (non salvare)") }
        } else {
            val lastEnd = state.lastFastEnd
            val eatMs = plan.eatHours * 3_600_000L
            if (lastEnd != null && now - lastEnd < 48 * 3_600_000L) {
                val elapsed = now - lastEnd
                val over = elapsed >= eatMs
                ProgressRing(elapsed.toFloat() / eatMs, if (over) WarnOrange else Amber) {
                    Text("Finestra alimentare", style = MaterialTheme.typography.labelLarge)
                    Text(formatDuration(elapsed), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (over) "È ora di iniziare il digiuno" else "Chiude tra ${formatDuration(eatMs - elapsed)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                ProgressRing(0f, MaterialTheme.colorScheme.primary) {
                    Text("Pronto", style = MaterialTheme.typography.labelLarge)
                    Text(plan.label, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text("${plan.fastHours} ore di digiuno", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(
                onClick = {
                    val t = System.currentTimeMillis()
                    repo.startFast(t, plan.fastHours)
                    Notifier.onFastStarted(context, t, plan.fastHours)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Inizia digiuno (${plan.fastHours} ore)") }
        }

        val last = state.fasts.takeLast(3).reversed()
        if (last.isNotEmpty()) {
            SectionCard("Ultimi digiuni") {
                last.forEach { f ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(
                            Instant.ofEpochMilli(f.startMillis).atZone(ZoneId.systemDefault()).toLocalDate().format(DATE_IT),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${f.hours.it1()} h / ${f.targetHours} h ${if (f.completed) "✓" else ""}",
                            fontWeight = FontWeight.SemiBold,
                            color = if (f.completed) MaterialTheme.colorScheme.primary else WarnOrange,
                        )
                    }
                }
            }
        }
    }

    if (showEndConfirm) {
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text("Terminare in anticipo?") },
            text = { Text("Il digiuno verrà salvato come non completato.") },
            confirmButton = {
                TextButton(onClick = {
                    showEndConfirm = false
                    repo.endFast(System.currentTimeMillis())
                    Notifier.onFastEnded(context, System.currentTimeMillis(), plan.eatHours)
                }) { Text("Termina") }
            },
            dismissButton = { TextButton(onClick = { showEndConfirm = false }) { Text("Continua") } },
        )
    }

    if (showPlanDialog) {
        PlanDialog(
            current = state.profile?.manualFastHours,
            suggested = result?.suggestedPlan ?: FastingPlan.P16_8,
            onDismiss = { showPlanDialog = false },
            onChoose = { hours ->
                showPlanDialog = false
                repo.update { s -> s.copy(profile = s.profile?.copy(manualFastHours = hours)) }
            },
        )
    }
}

/** hours = null significa "usa il piano suggerito". */
@Composable
private fun PlanDialog(
    current: Int?,
    suggested: FastingPlan,
    onDismiss: () -> Unit,
    onChoose: (Int?) -> Unit,
) {
    // -1 = suggerito, 0 = personalizzato, altrimenti ore preset
    var choice by remember {
        mutableStateOf(
            when {
                current == null -> -1
                FastingPlan.PRESETS.any { it.fastHours == current } -> current
                else -> 0
            }
        )
    }
    var custom by remember { mutableFloatStateOf((current ?: 20).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scegli il piano") },
        text = {
            Column {
                PlanOption(choice == -1, "Suggerito per il mio obiettivo (${suggested.label})") { choice = -1 }
                FastingPlan.PRESETS.forEach { p ->
                    PlanOption(choice == p.fastHours, p.label) { choice = p.fastHours }
                }
                PlanOption(choice == 0, "Personalizzato") { choice = 0 }
                if (choice == 0) {
                    val h = custom.toInt()
                    Text("$h:${24 - h}", fontWeight = FontWeight.Bold)
                    Slider(value = custom, onValueChange = { custom = it }, valueRange = 12f..23f, steps = 10)
                    if (h >= 20) {
                        Text(
                            "Digiuni di 20 ore o più sono impegnativi: interrompi se hai capogiri o malessere.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarnOrange,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onChoose(
                    when (choice) {
                        -1 -> null
                        0 -> custom.toInt()
                        else -> choice
                    }
                )
            }) { Text("Salva") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun PlanOption(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
