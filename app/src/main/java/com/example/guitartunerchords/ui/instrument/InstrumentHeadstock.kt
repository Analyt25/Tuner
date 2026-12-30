package com.example.guitartunerchords.ui.instrument

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.GuitarString
import com.example.guitartunerchords.core.music.InstrumentTuning
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun InstrumentHeadstock(
    instrument: InstrumentTuning,
    strings: List<GuitarString>,
    inline: Boolean,
    flats: Boolean,
    selectedNumber: Int?,
    detectedNumber: Int?,
    level: Float,
    onPlay: (GuitarString) -> Unit,
    modifier: Modifier = Modifier
) {
    if (strings.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        if (w <= 0f || h <= 0f) return@BoxWithConstraints
        val layout = remember(instrument.id, strings, inline, flats, w, h) {
            HeadstockLayout(instrument, strings, inline, flats, w, h)
        }
        val active = selectedNumber ?: detectedNumber
        val scope = rememberCoroutineScope()
        val pluck = remember(layout) { Animatable(0f) }
        val play = rememberUpdatedState<(GuitarString) -> Unit> { string ->
            onPlay(string)
            scope.launch {
                pluck.snapTo(1f)
                pluck.animateTo(0f, tween(650, easing = LinearEasing))
            }
        }
        HeadstockDrawing(
            layout, active, if (active == detectedNumber) level else 0f,
            pluck = { pluck.value },
            modifier = Modifier.testTag("tuner_strings").pointerInput(layout) {
                detectTapGestures { point ->
                    layout.stringAt(point.x / density, point.y / density)?.let(play.value)
                }
            }
        )
        for (peg in layout.pegs) {
            val pinned = selectedNumber == peg.string.number
            StringButton(
                peg, layout, pinned, active == peg.string.number,
                onClick = { play.value(peg.string) }
            )
        }
    }
}

@Composable
private fun StringButton(
    peg: TuningPeg,
    layout: HeadstockLayout,
    pinned: Boolean,
    active: Boolean,
    onClick: () -> Unit
) {
    val palette = MaterialTheme.colorScheme
    val (background, text) = when {
        pinned -> palette.primary to palette.onPrimary
        active -> palette.primaryContainer to palette.onPrimaryContainer
        else -> palette.surface to palette.onSurface
    }
    val border = if (active) palette.primary else palette.outline.copy(alpha = .35f)
    val shape = RoundedCornerShape(14.dp)
    val description = stringResource(R.string.string_target, peg.string.number, peg.label)
    val action = stringResource(if (pinned) R.string.replay_string else R.string.play_and_pin_string)
    val fontScale = LocalDensity.current.fontScale
    val noteSize = minOf(19f, layout.buttonWidth / (3.4f * fontScale), layout.buttonHeight * .58f / fontScale)
    Row(
        Modifier.absoluteOffset(peg.buttonX.dp, (peg.buttonY - layout.buttonHeight / 2).dp)
            .width(layout.buttonWidth.dp).height(layout.buttonHeight.dp)
            .testTag("tuner_string_${peg.string.number}")
            .semantics { selected = pinned; contentDescription = description }
            .padding(vertical = 3.dp).clip(shape).background(background)
            .border(if (active) 1.5.dp else 1.dp, border, shape)
            .clickable(onClickLabel = action, role = Role.Button, onClick = onClick),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            peg.string.number.toString(), color = text.copy(alpha = .68f),
            fontSize = (noteSize * .65f).sp, lineHeight = (noteSize * .8f).sp, maxLines = 1
        )
        Text(
            peg.label, modifier = Modifier.padding(start = 6.dp),
            color = text, fontWeight = FontWeight.SemiBold, fontSize = noteSize.sp,
            lineHeight = (noteSize * 1.2f).sp, maxLines = 1
        )
    }
}

@Composable
private fun HeadstockDrawing(
    layout: HeadstockLayout,
    active: Int?,
    level: Float,
    pluck: () -> Float,
    modifier: Modifier
) {
    if (layout.scale <= 0f) return
    val palette = MaterialTheme.colorScheme
    val guide = palette.outline.copy(alpha = .36f)
    val highlight = palette.primary
    val amplitude = animateFloatAsState(level.coerceIn(0f, 1f), tween(100), label = "Pluck strength")
    val phase = if (active != null && level > 0f) {
        rememberInfiniteTransition(label = "Active string").animateFloat(
            0f, (PI * 2).toFloat(),
            infiniteRepeatable(tween(265, easing = LinearEasing)), label = "Vibration"
        )
    } else null

    Canvas(Modifier.fillMaxSize()) {
        val factor = layout.scale * density
        val center = layout.centerX * density
        val top = layout.top * density
        for (peg in layout.pegs) {
            val x = (peg.buttonX + if (peg.left) layout.buttonWidth else 0f) * density
            val y = peg.buttonY * density
            val endX = center + peg.keyX * factor
            val endY = top + peg.postY * factor
            val middle = (x + endX) / 2
            val path = Path().apply {
                moveTo(x, y)
                cubicTo(middle, y, middle, endY, endX, endY)
            }
            drawPath(path, if (peg.string.number == active) highlight else guide, style = Stroke(1.dp.toPx()))
        }
        withTransform({
            translate(center, top)
            scale(factor, factor, Offset.Zero)
        }) {
            drawHeadstock(layout)
        }
    }
    // Sample animation state only in this draw pass. The wood, tuners and labels stay still.
    Canvas(modifier.fillMaxSize()) {
        val factor = layout.scale * density
        val center = layout.centerX * density
        val top = layout.top * density
        val strength = pluck()
        val wave = if (strength > 0f) sin((strength * 6 * PI).toFloat()) * strength
            else phase?.let { sin(it.value) * amplitude.value } ?: 0f
        withTransform({
            translate(center, top)
            scale(factor, factor, Offset.Zero)
        }) {
            drawStrings(layout, active, wave)
        }
    }
}
