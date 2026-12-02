package com.brunofach.brunofast.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brunofach.brunofast.data.AppState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StatsScreen(state: AppState) {
    val profile = state.profile ?: return
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val labels = days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ITALIAN).take(3) }
    val zone = ZoneId.systemDefault()

    // ore di digiuno per giorno (attribuite al giorno di fine)
    val fastHoursByDay = days.map { d ->
        state.fasts.filter {
            Instant.ofEpochMilli(it.endMillis).atZone(zone).toLocalDate() == d
        }.sumOf { it.hours }.toFloat()
    }
    val water = days.map { (state.waterByDay[it.toEpochDay()] ?: 0).toFloat() }
    val steps = days.map { (state.stepsByDay[it.toEpochDay()] ?: 0).toFloat() }

    val last7 = state.fasts.filter {
        !Instant.ofEpochMilli(it.endMillis).atZone(zone).toLocalDate().isBefore(days.first())
    }
    val completed = last7.count { it.completed }
    val avg = if (last7.isNotEmpty()) last7.sumOf { it.hours } / last7.size else 0.0

    // serie di digiuni completati consecutivi (dal più recente)
    var streak = 0
    for (f in state.fasts.reversed()) {
        if (f.completed) streak++ else break
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Stat("$completed/${last7.size}", "completati\n(7 giorni)")
                Stat("${avg.it1()} h", "durata media")
                Stat("$streak", "serie\nconsecutiva")
            }
        }
        SectionCard("Ore di digiuno – ultimi 7 giorni") {
            BarChart(fastHoursByDay, labels, MaterialTheme.colorScheme.primary, goal = state.activePlan().fastHours.toFloat())
            Text("Linea: obiettivo del piano attuale", style = MaterialTheme.typography.bodySmall)
        }
        SectionCard("Acqua (ml)") {
            BarChart(water, labels, WaterBlue, goal = profile.waterGoalMl.toFloat())
        }
        SectionCard("Passi") {
            BarChart(steps, labels, Amber, goal = profile.stepGoal.toFloat())
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}
