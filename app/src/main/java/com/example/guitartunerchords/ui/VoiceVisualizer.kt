package com.example.guitartunerchords.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.guitartunerchords.R
import com.example.guitartunerchords.tuner.voicePitch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun VoiceVisualizer(strength: Float, frequency: Double?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.voice_input)
    val amplitude by animateFloatAsState(strength, spring(stiffness = 210f), label = "voice amplitude")
    val pitch by animateFloatAsState(voicePitch(frequency), spring(stiffness = 130f), label = "voice pitch")
    // Stop requesting frames altogether once the mic input falls below the gate.
    val phase = if (strength > 0f) {
        rememberInfiniteTransition(label = "voice").animateFloat(
            initialValue = 0f, targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1440, easing = LinearEasing)), label = "wave"
        )
    } else null

    Canvas(modifier.testTag("voice_visualizer").semantics { contentDescription = label }) {
        val scale = minOf(size.width / 340f, size.height / 220f, 1.45.dp.toPx())
        val volume = amplitude.coerceIn(0f, 1f)
        val time = phase?.value ?: 0f
        val pulse = volume * (0.8f + 0.2f * sin(time))
        val rim = colors.primary
        val disc = lerp(colors.surface, colors.primaryContainer, .45f + .38f * pulse)
        translate(center.x, center.y) {
            // Voice intensity controls the halo. Harmonic spacing follows the measured pitch.
            repeat(2) { index ->
                drawCircle(
                    rim.copy(alpha = .09f + pulse * .16f),
                    (76f + index * 11f + pulse * (8f + index * 10f)) * scale,
                    Offset.Zero, style = Stroke(scale * 1.2f)
                )
            }
            drawCircle(disc, (65f + pulse * 4f) * scale, Offset.Zero)
            for (side in listOf(-1f, 1f)) {
                repeat(11) { i ->
                    val x = side * (78f + i * 8.6f) * scale
                    val wave = .5f + .5f * cos(i * (.65f + 1.2f * pitch) - time * 2f)
                    val envelope = sin((i + 1f) * PI.toFloat() / 12f)
                    val h = (1f + envelope * (4f + volume * (15f + 53f * wave))) * scale
                    drawLine(rim.copy(alpha = .28f + envelope * (.23f + .46f * volume)),
                        Offset(x, -h), Offset(x, h), strokeWidth = 3.8f * scale, cap = StrokeCap.Round)
                }
            }
            drawStudioMic(scale * (1f + .055f * pulse), rim, colors.onPrimary, pulse)
        }
    }
}

private fun DrawScope.drawStudioMic(s: Float, ink: Color, light: Color, pulse: Float) {
    fun point(x: Number, y: Number) = Offset(x.toFloat() * s, y.toFloat() * s)
    fun bar(x: Int, x2: Int, y: Int) =
        drawLine(ink, point(x, y), point(x2, y), 5f * s, StrokeCap.Round)

    drawLine(ink, point(0, 27), point(0, 39), 5f * s)
    bar(-14, 14, 40)
    drawArc(ink, 0f, 180f, false, point(-29, -31), Size(58 * s, 58 * s),
        style = Stroke(5f * s, cap = StrokeCap.Round))
    val body = Brush.linearGradient(
        listOf(lerp(ink, light, .24f + pulse * .15f), ink, lerp(ink, Color.Black, .20f)),
        point(-19, -36), point(19, 17)
    )
    drawRoundRect(body, point(-19, -42), Size(38 * s, 59 * s), CornerRadius(19 * s))
    repeat(4) { row ->
        val width = if (row == 0) 7 else 11
        val y = -31 + row * 7
        drawLine(light.copy(alpha = .9f), point(-width, y), point(width, y), 3f * s, StrokeCap.Round)
    }
    drawCircle(light.copy(alpha = .65f + .35f * pulse), (2.5f + pulse * 1.2f) * s, point(0, 4))
}
