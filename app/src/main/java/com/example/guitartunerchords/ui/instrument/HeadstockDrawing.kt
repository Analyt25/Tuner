package com.example.guitartunerchords.ui.instrument

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.example.guitartunerchords.ui.instrument.HeadstockLayout.Companion.HEIGHT
import com.example.guitartunerchords.ui.instrument.HeadstockLayout.Companion.NUT_Y
import kotlin.math.min

private val chrome = listOf(
    Color(0xFF677073), Color(0xFFE7EDED), Color.White,
    Color(0xFF9AA5A5), Color(0xFF697374), Color(0xFFD8DFDE)
)
private val ivory = Color(0xFFFAEFD4)
private val ebony = Color(0xFF231C1B)
private val shadow = Color(0x55000000)

/** Every outline meets the same fingerboard. The post, tuner and winding share one
 * coordinate system so no tuning needs a separate image or manual string offsets. */
private fun outline(style: HeadstockStyle) = Path().apply {
    moveTo(-36f, NUT_Y)
    if (style.oneSided) {
        cubicTo(-39f, 226f, -66f, 223f, -55f, 192f)
        lineTo(14f, 24f)
        cubicTo(30f, -13f, 81f, 5f, 81f, 40f)
        cubicTo(81f, 86f, 48f, 80f, 49f, 125f)
        cubicTo(50f, 180f, 72f, 195f, 46f, 220f)
        quadraticTo(36f, 229f, 36f, NUT_Y)
    } else {
        cubicTo(-36f, 227f, -59f, 225f, -59f, 205f)
        when (style) {
            HeadstockStyle.EXTENDED -> {
                lineTo(-63f, 21f)
                quadraticTo(-63f, 15f, -56f, 14f)
                lineTo(55f, 3f)
                quadraticTo(63f, 2f, 63f, 10f)
            }
            HeadstockStyle.UKULELE -> {
                lineTo(-60f, 67f)
                cubicTo(-60f, -8f, 60f, -8f, 60f, 67f)
            }
            else -> {
                cubicTo(-58f, 150f, -54f, 84f, -65f, 25f)
                quadraticTo(-67f, 13f, -54f, 15f)
                cubicTo(-20f, 19f, -19f, 4f, 0f, 4f)
                cubicTo(19f, 4f, 20f, 19f, 54f, 15f)
                quadraticTo(67f, 13f, 65f, 25f)
                cubicTo(54f, 84f, 58f, 150f, 59f, 205f)
            }
        }
        lineTo(59f, 205f)
        cubicTo(59f, 225f, 36f, 227f, 36f, NUT_Y)
    }
    close()
}

internal fun DrawScope.drawHeadstock(layout: HeadstockLayout) {
    val style = layout.style
    for (peg in layout.pegs) drawKey(peg)

    val shape = outline(style)
    val (dark, light) = when (style) {
        HeadstockStyle.CLASSIC -> Color(0xFF3A211C) to Color(0xFF965835)
        HeadstockStyle.EXTENDED -> Color(0xFF151D1C) to Color(0xFF48413A)
        HeadstockStyle.UKULELE -> Color(0xFF613326) to Color(0xFFBE7443)
        else -> Color(0xFFA56531) to Color(0xFFF4CB89)
    }
    drawPath(shape, Brush.horizontalGradient(listOf(dark, light, dark), -73f, 83f))
    clipPath(shape) {
        // Deterministic, fine-grained wood veins. They stay stationary while tuning.
        repeat(40) { index ->
            val x = index * 3.8f - 67f
            val bend = index % 7 - 3f
            val grain = Path().apply {
                moveTo(x, 0f)
                cubicTo(x + bend * 4, 87f, x - 6, 121f, x + bend * 2, NUT_Y)
            }
            drawPath(grain, if (index % 3 == 0) Color(0x18FFEEE3) else Color(0x190E0803),
                style = Stroke(.7f + (index % 4) * .28f))
        }
        drawPath(shape, ebony.copy(alpha = .55f), style = Stroke(9f))
        drawPath(shape, ivory.copy(alpha = .7f), style = Stroke(6f))
    }
    drawPath(shape, dark, style = Stroke(2.4f))
    if (!style.oneSided) {
        val inlay = Path().apply {
            moveTo(0f, 20f)
            lineTo(6f, 30f)
            lineTo(0f, 40f)
            lineTo(-6f, 30f)
            close()
        }
        drawPath(inlay, ivory, style = Stroke(1.6f))
        drawCircle(ivory, 1.8f, Offset(0f, 30f))
    }
    for (peg in layout.pegs) {
        val center = Offset(peg.postX, peg.postY)
        drawCircle(shadow, 11f, center + Offset(0f, 1.7f))
        drawCircle(Brush.linearGradient(chrome, center - Offset(8f, 8f), center + Offset(8f, 8f)),
            TuningPeg.POST_RADIUS, center)
        drawCircle(ebony, 7.3f, center)
        drawCircle(Brush.horizontalGradient(chrome, peg.postX - 6f, peg.postX + 6f), 6f, center)
        drawCircle(Color(0xFF51585A), 2f, center)
    }

    val fretboard = Brush.horizontalGradient(listOf(ebony, Color(0xFF51382D), ebony), -36f, 36f)
    drawRect(fretboard, Offset(-36f, NUT_Y), Size(72f, HEIGHT - NUT_Y))
    drawRect(Brush.verticalGradient(chrome, 282f, 286f), Offset(-36f, 282f), Size(72f, 4f))
    drawRoundRect(Brush.verticalGradient(listOf(ivory, Color(0xFFCAB598)), NUT_Y - 4f, NUT_Y + 4f),
        Offset(-37f, NUT_Y - 4f), Size(74f, 8f), CornerRadius(1.5f))
}

private fun DrawScope.drawKey(peg: TuningPeg) {
    val x = peg.keyX
    val y = peg.postY
    val radius = peg.keyRadius
    drawRect(Brush.verticalGradient(chrome, y - 4f, y + 4f),
        Offset(min(x, peg.postX), y - 4f), Size(38f, 8f))
    val top = Offset(x - radius, y - peg.keyHeight / 2f)
    val size = Size(radius * 2f, peg.keyHeight)
    val corner = CornerRadius(radius * .72f)
    drawRoundRect(shadow, top + Offset(0f, 1.5f), size, corner)
    drawRoundRect(Brush.linearGradient(chrome, top, top + Offset(size.width, size.height)),
        top, size, corner)
    drawRoundRect(Color(0x88555B5A), top, size, corner, style = Stroke(.85f))
}

internal fun DrawScope.drawStrings(layout: HeadstockLayout, active: Int?, wave: Float) {
    val accent = if (layout.style.oneSided) Color(0xFF007156) else Color(0xFF72FFD0)
    for (peg in layout.pegs) {
        val highlighted = peg.string.number == active
        val gauge = 1.05f + ((67 - peg.string.midi) / 22f).coerceIn(0f, 2.1f)
        val wire = Path().apply {
            moveTo(peg.windingX, peg.postY)
            lineTo(peg.nutX, NUT_Y)
            // Only the speaking length vibrates. Its endpoints stay in the nut slots.
            quadraticTo(peg.nutX + if (highlighted) wave * 4f else 0f,
                (NUT_Y + HEIGHT) / 2f, peg.nutX, HEIGHT)
        }
        val metal = if (peg.string.midi < 55) Color(0xFFFFDB9D) else Color(0xFFF2F6F6)
        drawPath(wire, Color(0xA62B1A10), style = Stroke(gauge + 1.25f))
        if (highlighted) {
            drawCircle(accent, 12f, Offset(peg.postX, peg.postY), style = Stroke(2.4f))
            drawPath(wire, accent.copy(alpha = .28f), style = Stroke(gauge + 5f))
        }
        drawPath(wire, if (highlighted) accent else metal,
            style = Stroke(if (highlighted) gauge + 1.2f else gauge))
    }
}
