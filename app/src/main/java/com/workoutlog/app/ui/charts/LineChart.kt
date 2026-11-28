package com.workoutlog.app.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.workoutlog.app.ui.fmtDate
import com.workoutlog.app.ui.fmtShortDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

data class ChartPoint(val time: Long, val value: Double)

/** Rounds the axis to friendly steps (1, 2, 5 × 10^n). */
private fun niceStep(range: Double, ticks: Int): Double {
    val raw = (if (range <= 0) 1.0 else range) / ticks
    val mag = 10.0.pow(floor(log10(raw)))
    val n = raw / mag
    return mag * when { n <= 1 -> 1.0; n <= 2 -> 2.0; n <= 5 -> 5.0; else -> 10.0 }
}

/**
 * A single-series line over time. The selected point (last by default) is read out above the
 * plot; tap or drag across the chart to inspect other points.
 */
@Composable
fun LineChart(points: List<ChartPoint>, format: (Double) -> String, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    var selected by remember(points) { mutableIntStateOf(points.lastIndex) }
    val sel = points[selected.coerceIn(0, points.lastIndex)]
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    val axisText = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()

    val lo = points.minOf { it.value }
    val hi = points.maxOf { it.value }
    val step = niceStep(hi - lo, 4)
    val yMin = floor(lo / step) * step - if (hi == lo) step else 0.0
    val yMax = ceil(hi / step) * step + if (hi == lo) step else 0.0
    val tMin = points.first().time
    val tMax = points.last().time
    val spansYears = tMax - tMin > 300L * 24 * 3600 * 1000

    Column(modifier) {
        Text(format(sel.value), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(fmtDate(sel.time), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(
            Modifier.fillMaxWidth().height(220.dp).padding(top = 12.dp)
                .pointerInput(points) {
                    val left = 48.dp.toPx()
                    fun pick(x: Float) {
                        val w = size.width - left - 8.dp.toPx()
                        val t = tMin + ((x - left) / w).coerceIn(0f, 1f) * (tMax - tMin)
                        selected = points.indices.minBy { abs(points[it].time - t.toLong()) }
                    }
                    detectTapGestures { pick(it.x) }
                }
                .pointerInput(points) {
                    val left = 48.dp.toPx()
                    detectHorizontalDragGestures { change, _ ->
                        val w = size.width - left - 8.dp.toPx()
                        val t = tMin + ((change.position.x - left) / w).coerceIn(0f, 1f) * (tMax - tMin)
                        selected = points.indices.minBy { abs(points[it].time - t.toLong()) }
                    }
                },
        ) {
            val left = 48.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 4.dp.toPx()
            val bottom = size.height - 22.dp.toPx()
            fun x(t: Long) = if (tMax == tMin) (left + right) / 2 else left + (t - tMin).toFloat() / (tMax - tMin) * (right - left)
            fun y(v: Double) = bottom - ((v - yMin) / (yMax - yMin)).toFloat() * (bottom - top)

            // Recessive grid with y labels
            var v = yMin
            while (v <= yMax + step / 2) {
                val yy = y(v)
                drawLine(grid, Offset(left, yy), Offset(right, yy), strokeWidth = 1.dp.toPx())
                val label = measurer.measure(format(v), axisText)
                drawText(label, topLeft = Offset(left - label.size.width - 6.dp.toPx(), yy - label.size.height / 2))
                v += step
            }
            // X labels: first, middle, last
            val xLabels = if (points.size > 2) listOf(tMin, (tMin + tMax) / 2, tMax) else listOf(tMin, tMax).distinct()
            xLabels.forEachIndexed { i, t ->
                val label = measurer.measure(fmtShortDate(t, spansYears), axisText)
                val lx = when (i) { 0 -> x(t); xLabels.lastIndex -> x(t) - label.size.width; else -> x(t) - label.size.width / 2 }
                drawText(label, topLeft = Offset(lx.coerceAtLeast(left), bottom + 6.dp.toPx()))
            }

            // Crosshair on the selected point
            val sx = x(sel.time)
            drawLine(grid, Offset(sx, top), Offset(sx, bottom), strokeWidth = 1.dp.toPx())

            // The line: 2dp, rounded joins
            val path = Path()
            points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.time), y(p.value)) else path.lineTo(x(p.time), y(p.value)) }
            drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            // Markers only when sparse enough to read; always on the selected point (with a surface ring).
            if (points.size <= 30) points.forEach { p ->
                drawCircle(surface, 5.dp.toPx(), Offset(x(p.time), y(p.value)))
                drawCircle(line, 4.dp.toPx(), Offset(x(p.time), y(p.value)))
            }
            drawCircle(surface, 7.dp.toPx(), Offset(sx, y(sel.value)))
            drawCircle(line, 5.dp.toPx(), Offset(sx, y(sel.value)))
        }
    }
}
