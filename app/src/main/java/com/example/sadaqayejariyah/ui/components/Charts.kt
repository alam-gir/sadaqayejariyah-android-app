package com.example.sadaqayejariyah.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Simple, dependency-free bar chart. */
@Composable
fun SimpleBarChart(
    values: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
) {
    val maxVal = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().height(140.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            values.forEach { v ->
                val fraction = v.toFloat() / maxVal.toFloat()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .fillMaxHeight(fraction.coerceIn(0.02f, 1f))
                        .background(barColor, shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            labels.forEach { l ->
                Text(l, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** Simple line chart (submissions over time / growth). */
@Composable
fun SimpleLineChart(
    values: List<Int>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(140.dp)) {
        if (values.isEmpty()) return@Canvas
        val maxVal = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val points = values.mapIndexed { i, v ->
            Offset(i * stepX, size.height - (v.toFloat() / maxVal) * size.height * 0.9f - size.height * 0.05f)
        }
        for (i in 0 until points.size - 1) {
            drawLine(lineColor, points[i], points[i + 1], strokeWidth = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        points.forEach { drawCircle(lineColor, radius = 5f, center = it) }
    }
}

/** GitHub-style activity heatmap for the last N days. `data` maps epochDay -> intensity 0..4. */
@Composable
fun ActivityHeatmap(
    days: List<Long>,
    intensityFor: (Long) -> Int, // 0..4
    modifier: Modifier = Modifier,
) {
    val weeks = days.chunked(7)
    val colors = listOf(
        MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
        MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
        MaterialTheme.colorScheme.primary,
    )
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        weeks.forEach { week ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                week.forEach { day ->
                    val intensity = intensityFor(day).coerceIn(0, 4)
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(colors[intensity], shape = androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}
