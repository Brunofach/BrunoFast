package com.brunofach.brunofast.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brunofach.brunofast.logic.HealthWarning
import com.brunofach.brunofast.logic.WarningLevel
import java.util.Locale

fun Double.it1(): String = String.format(Locale.ITALY, "%.1f", this)
fun Double.it2(): String = String.format(Locale.ITALY, "%.2f", this)
fun parseDecimal(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

fun formatDuration(millis: Long): String {
    val totalSec = (millis / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return String.format(Locale.ITALY, "%02d:%02d:%02d", h, m, s)
}

@Composable
fun SectionCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
fun WarningCard(w: HealthWarning) {
    val color = when (w.level) {
        WarningLevel.STRONG -> DangerRed
        WarningLevel.WARNING -> WarnOrange
        WarningLevel.INFO -> MaterialTheme.colorScheme.primary
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(
                if (w.level == WarningLevel.INFO) Icons.Filled.Info else Icons.Filled.Warning,
                contentDescription = null,
                tint = color,
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(w.title, fontWeight = FontWeight.Bold, color = color)
                Text(w.message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    decimal: Boolean = true,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Anello di avanzamento con testo al centro. */
@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    size: Dp = 240.dp,
    stroke: Dp = 18.dp,
    center: @Composable () -> Unit,
) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val inset = sw / 2
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw))
            drawArc(
                color, -90f, 360f * progress.coerceIn(0f, 1f), false,
                Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { center() }
    }
}

/** Barra orizzontale semplice. */
@Composable
fun ProgressBar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(color)
        )
    }
}

/** Grafico a barre con etichette sotto e linea obiettivo opzionale. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    color: Color,
    goal: Float? = null,
    height: Dp = 140.dp,
) {
    val maxV = (values + listOfNotNull(goal)).maxOrNull()?.takeIf { it > 0f } ?: 1f
    val goalColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val n = values.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = slot * 0.6f
            values.forEachIndexed { i, v ->
                val h = size.height * (v / maxV)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
                )
            }
            if (goal != null) {
                val y = size.height * (1 - goal / maxV)
                drawLine(goalColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 3f)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            labels.forEach {
                Text(it, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Grafico a linea per il peso, con linea tratteggiata per l'obiettivo. */
@Composable
fun LineChart(values: List<Double>, target: Double?, color: Color, height: Dp = 160.dp) {
    if (values.size < 2) {
        Text("Registra almeno due pesate per vedere il grafico.", style = MaterialTheme.typography.bodySmall)
        return
    }
    val all = values + listOfNotNull(target)
    val minV = all.min() - 1
    val maxV = all.max() + 1
    val range = (maxV - minV).takeIf { it > 0 } ?: 1.0
    val targetColor = MaterialTheme.colorScheme.secondary
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        fun y(v: Double) = (size.height * (1 - (v - minV) / range)).toFloat()
        val stepX = size.width / (values.size - 1)
        if (target != null) {
            val ty = y(target)
            var x = 0f
            while (x < size.width) {
                drawLine(targetColor, Offset(x, ty), Offset((x + 12f).coerceAtMost(size.width), ty), strokeWidth = 3f)
                x += 24f
            }
        }
        val path = Path()
        values.forEachIndexed { i, v ->
            val px = i * stepX
            val py = y(v)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, color, style = Stroke(width = 5f, cap = StrokeCap.Round))
        values.forEachIndexed { i, v -> drawCircle(color, 7f, Offset(i * stepX, y(v))) }
    }
}
