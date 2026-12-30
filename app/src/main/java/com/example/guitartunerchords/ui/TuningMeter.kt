package com.example.guitartunerchords.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.guitartunerchords.R
import com.example.guitartunerchords.tuner.meterPositionFraction
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val METER_SPAN = 100f
private const val TAPER_START = 30f
private const val TAPER_RADIUS = 24f
// Leave space past ±50 so the elliptical ends keep 55% of their height at the outer ticks.
private const val END_MARGIN = (TAPER_START + TAPER_RADIUS - METER_SPAN / 2f) / METER_SPAN

internal fun meterHeightFactor(cents: Float): Float {
    val u = ((abs(cents) - TAPER_START) / TAPER_RADIUS).coerceIn(0f, 1f)
    return sqrt(1f - u * u)
}

@Composable
internal fun TuningMeter(cents: Double?, tolerance: Int, modifier: Modifier = Modifier) {
    val reading = cents?.takeIf { it.isFinite() }
    // Let brief pitch dropouts pass without forcing the spring back through zero.
    var needleTarget by remember { mutableStateOf(reading) }
    LaunchedEffect(reading) {
        if (reading == null) delay(160)
        needleTarget = reading
    }
    val target = needleTarget
    val position = target?.let {
        animateFloatAsState(
            meterPositionFraction(it),
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 230f, visibilityThreshold = .0008f),
            label = "tuner needle"
        )
    }
    val colors = MaterialTheme.colorScheme
    val accent = if (target == null || abs(target) <= tolerance) colors.primary else colors.tertiary
    val label = reading?.let { stringResource(R.string.meter_description, it.roundToInt()) }
        ?: stringResource(R.string.waiting_signal)
    val paint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
    }
    val arrow = remember { Path() }
    Canvas(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 150.dp)
            .testTag("tuner_meter").semantics { contentDescription = label }
    ) {
        paint.textSize = minOf(13.sp.toPx(), 17.dp.toPx())
        val labelWidth = maxOf(paint.measureText("−50"), paint.measureText("+50"))
        val margin = maxOf(14.dp.toPx(), labelWidth / 2 + 3.dp.toPx(), size.width * END_MARGIN)
        val length = size.width - 2f * margin
        val top = 9.dp.toPx()
        val baseline = size.height - paint.descent() - 3.dp.toPx()
        val bottom = baseline + paint.ascent() - 10.dp.toPx()
        if (length <= 0f || bottom <= top) return@Canvas
        val height = bottom - top
        val y = top + height / 2f
        val pixelsPerCent = length / METER_SPAN
        val radiusX = TAPER_RADIUS * pixelsPerCent
        val inset = margin - length * END_MARGIN
        drawRoundRect(
            colors.surfaceContainerHighest, Offset(inset, top),
            Size(size.width - 2f * inset, height), CornerRadius(radiusX, height / 2f)
        )
        val toleranceWidth = length * tolerance.coerceIn(0, 50) / 50f
        drawRoundRect(
            colors.primary.copy(alpha = .21f), Offset(center.x - toleranceWidth / 2f, top),
            Size(toleranceWidth, height), CornerRadius(minOf(toleranceWidth / 2, 14.dp.toPx()))
        )

        // Keep the 2.5-cent subdivisions. On narrow screens label every 25 cents instead of 10.
        val labelStep = if (length / 10f >= labelWidth + 6.dp.toPx()) 4 else 10
        for (index in -20..20) {
            val tickCents = index * 2.5f
            val x = center.x + tickCents * pixelsPerCent
            val major = index % labelStep == 0
            val halfTick = height * meterHeightFactor(tickCents) * when {
                index == 0 -> .42f
                major -> .32f
                index % 2 == 0 -> .21f
                else -> .11f
            }
            val stroke = when {
                index == 0 -> 3.5.dp
                major -> 2.5.dp
                index % 2 == 0 -> 2.dp
                else -> 1.5.dp
            }
            val color = when {
                index == 0 -> colors.primary
                major -> colors.onSurfaceVariant
                index % 2 == 0 -> colors.onSurfaceVariant.copy(alpha = .76f)
                else -> colors.onSurfaceVariant.copy(alpha = .5f)
            }
            drawLine(color, Offset(x, y - halfTick), Offset(x, y + halfTick), stroke.toPx(), StrokeCap.Round)
            if (major) {
                val value = tickCents.toInt()
                val tickLabel = when {
                    value < 0 -> "−${-value}"
                    value > 0 -> "+$value"
                    else -> "0"
                }
                paint.color = color.toArgb()
                drawContext.canvas.nativeCanvas.drawText(tickLabel, x, baseline, paint)
            }
        }
        if (position != null) {
            val needleCents = (position.value.coerceIn(0f, 1f) - .5f) * METER_SPAN
            val x = center.x + needleCents * pixelsPerCent
            val halfNeedle = height * meterHeightFactor(needleCents) / 2f
            val start = Offset(x, y - halfNeedle)
            val end = Offset(x, y + halfNeedle)
            // Separate the moving pointer from the stationary ticks, even when they line up.
            drawLine(colors.background, start, end, 8.dp.toPx(), StrokeCap.Round)
            drawLine(accent, start, end, 4.dp.toPx(), StrokeCap.Round)
            arrow.apply {
                reset()
                moveTo(x - 9.dp.toPx(), start.y - 8.dp.toPx())
                lineTo(x + 9.dp.toPx(), start.y - 8.dp.toPx())
                lineTo(x, start.y + 5.dp.toPx())
                close()
            }
            drawPath(arrow, accent)
        }
    }
}
