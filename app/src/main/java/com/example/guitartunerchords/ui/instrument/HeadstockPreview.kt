package com.example.guitartunerchords.ui.instrument

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.toGuitarStrings

/** The surrounding style button owns the label, touch target and selected state. */
@Composable
internal fun HeadstockPreview(inline: Boolean, modifier: Modifier = Modifier, count: Int = 6) {
    val layout = remember(inline, count) {
        val guitar = when (count) {
            7 -> InstrumentTunings.standardSevenStringGuitar
            8 -> InstrumentTunings.standardEightStringGuitar
            else -> InstrumentTunings.standardGuitar
        }
        HeadstockLayout(
            instrument = guitar, strings = guitar.toGuitarStrings(), inline = inline, flats = false,
            width = HeadstockLayout.WIDTH, height = HeadstockLayout.HEIGHT
        )
    }
    Canvas(modifier.size(width = 100.dp, height = 80.dp)) {
        val factor = minOf(size.width / HeadstockLayout.WIDTH, size.height / HeadstockLayout.HEIGHT)
        if (factor <= 0f) return@Canvas
        val origin = Offset(center.x, center.y - HeadstockLayout.HEIGHT * factor / 2f)
        withTransform({
            translate(origin.x, origin.y)
            scale(factor, factor, Offset.Zero)
        }) {
            drawHeadstock(layout)
            drawStrings(layout, active = null, wave = 0f)
        }
    }
}
