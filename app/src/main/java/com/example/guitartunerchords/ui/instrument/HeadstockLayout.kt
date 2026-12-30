package com.example.guitartunerchords.ui.instrument

import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.GuitarString
import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.MusicTheoryService
import kotlin.math.abs

internal enum class HeadstockStyle {
    CLASSIC, EXTENDED, UKULELE, INLINE, BASS;

    val oneSided get() = this == INLINE || this == BASS
}

internal data class TuningPeg(
    val string: GuitarString,
    val label: String,
    val left: Boolean,
    val postX: Float,
    val postY: Float,
    val keyRadius: Float,
    val nutX: Float,
    val buttonX: Float,
    val buttonY: Float
) {
    val side get() = if (left) -1f else 1f
    val keyX get() = postX + side * 38f
    val keyHeight get() = keyRadius * 2.7f
    val windingX get() = postX - side * 6f

    companion object {
        const val POST_RADIUS = 10.4f
    }
}

/** Machine coordinates use a 300-unit drawing. Button coordinates are in layout dp. */
internal class HeadstockLayout(
    instrument: InstrumentTuning,
    strings: List<GuitarString>,
    inline: Boolean,
    flats: Boolean,
    width: Float,
    height: Float
) {
    val style = when {
        instrument.id == InstrumentTunings.standardBass.id ||
            instrument.id == InstrumentTunings.standardFiveStringBass.id -> HeadstockStyle.BASS
        inline && strings.size in 6..8 -> HeadstockStyle.INLINE
        instrument.id == InstrumentTunings.standardUkulele.id -> HeadstockStyle.UKULELE
        strings.size > 6 -> HeadstockStyle.EXTENDED
        else -> HeadstockStyle.CLASSIC
    }

    private val leftCount = if (style.oneSided) strings.size else (strings.size + 1) / 2
    private val rightCount = strings.size - leftCount
    private val preference = if (flats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    private val nutSpan = when {
        strings.size == 1 -> 0f
        strings.size <= 4 -> 48f
        else -> 60f
    }
    val buttonWidth = minOf(80f, width * .215f)
    val buttonHeight = minOf(48f, height / leftCount.coerceAtLeast(1))
    private val drawingWidth = (width - (buttonWidth + 10f) * if (style.oneSided) 1 else 2).coerceAtLeast(0f)
    val scale = minOf(height / HEIGHT, drawingWidth / WIDTH)
    val centerX = width / 2 + if (style.oneSided) buttonWidth / 2 else 0f
    // The neck meets the navigation bar. Drawing, labels and hit testing share this origin.
    val top = (height - HEIGHT * scale).coerceAtLeast(0f)

    // The highest string number is the leftmost slot in the nut. Ordering by pitch
    // would silently exchange strings on a re-entrant ukulele or a custom tuning.
    val pegs = strings.sortedByDescending { it.number }.mapIndexed { index, string ->
        val left = index < leftCount
        val count = if (left) leftCount else rightCount
        val row = if (left) leftCount - index - 1 else index - leftCount
        val position = if (count == 1) .5f else row.toFloat() / (count - 1)
        val firstY = when (count) {
            1, 2 -> 81f
            3 -> 56f
            4 -> 45f
            7, 8 -> 28f
            else -> 35f
        }
        val lastY = when (count) {
            1, 2 -> 174f
            7, 8 -> 210f
            else -> 199f
        }
        val keyRadius = when {
            style == HeadstockStyle.BASS -> 11f
            count == 8 -> 8f
            else -> 9f
        }
        val postY = firstY + (lastY - firstY) * position
        val postX = if (style.oneSided) 31f - 68f * position else if (left) -44f else 44f
        val nutX = nutSpan * (index.toFloat() / strings.lastIndex.coerceAtLeast(1) - .5f)

        // Spread the labels independently of the pegs on short screens, keeping a
        // separate tap target for each key. The guide lines join the same two centers.
        val step = maxOf(buttonHeight, (lastY - firstY) * scale / (count - 1).coerceAtLeast(1))
        val firstButton = (top + firstY * scale).coerceIn(
            buttonHeight / 2,
            maxOf(buttonHeight / 2, height - buttonHeight / 2 - (count - 1) * step)
        )
        val buttonY = if (count == 1) {
            (top + postY * scale).coerceIn(buttonHeight / 2, height - buttonHeight / 2)
        } else firstButton + row * step
        val buttonX = if (left) 0f else width - buttonWidth
        TuningPeg(
            string, MusicTheoryService.noteFromMidi(string.midi).display(preference),
            left, postX, postY, keyRadius, nutX, buttonX, buttonY
        )
    }

    /** Coordinates and the tap tolerance are in dp. Nearest-segment selection gives
     * each string its own region even where the strings converge at the nut. */
    fun stringAt(x: Float, y: Float): GuitarString? {
        if (scale <= 0f) return null
        val px = (x - centerX) / scale
        val py = (y - top) / scale
        val tolerance = 18f / scale
        var best = tolerance * tolerance
        var hit: GuitarString? = null
        for (peg in pegs) {
            // On tablets the rendered key can be larger than the touch tolerance.
            if (abs(px - peg.keyX) <= peg.keyRadius && abs(py - peg.postY) <= peg.keyHeight / 2f) {
                return peg.string
            }
            val dx = px - peg.postX
            val dy = py - peg.postY
            if (dx * dx + dy * dy <= TuningPeg.POST_RADIUS * TuningPeg.POST_RADIUS) return peg.string
            val distance = minOf(
                segmentDistanceSquared(px, py, peg.keyX, peg.postY, peg.postX, peg.postY),
                segmentDistanceSquared(px, py, peg.windingX, peg.postY, peg.nutX, NUT_Y),
                segmentDistanceSquared(px, py, peg.nutX, NUT_Y, peg.nutX, HEIGHT)
            )
            if (distance < best) {
                best = distance
                hit = peg.string
            }
        }
        return hit
    }

    companion object {
        const val WIDTH = 190f
        const val HEIGHT = 300f
        const val NUT_Y = 242f
    }
}

private fun segmentDistanceSquared(
    x: Float, y: Float, x1: Float, y1: Float, x2: Float, y2: Float
): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val t = (((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
    val rx = x - x1 - dx * t
    val ry = y - y1 - dy * t
    return rx * rx + ry * ry
}
