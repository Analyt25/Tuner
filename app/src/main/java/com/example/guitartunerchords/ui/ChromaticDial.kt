package com.example.guitartunerchords.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.PitchClass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun ChromaticDial(midi: Int?, preference: AccidentalPreference) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.size(314.dp), contentAlignment = Alignment.Center) {
        val radius = minOf(maxWidth, maxHeight) * .39f
        Icon(Icons.Outlined.GraphicEq, null, Modifier.size(radius * .55f), tint = colors.primary)
        PitchClass.entries.forEach { pitch ->
            val selected = midi != null && pitch.semitonesFromC == Math.floorMod(midi, 12)
            val angle = pitch.semitonesFromC * PI / 6
            Surface(
                Modifier.offset(radius * sin(angle).toFloat(), -radius * cos(angle).toFloat()).size(radius * .44f),
                shape = CircleShape, color = if (selected) colors.primary else colors.surfaceContainerLow
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(pitch.display(preference), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
