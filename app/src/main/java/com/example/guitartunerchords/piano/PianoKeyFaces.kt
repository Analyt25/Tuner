package com.example.guitartunerchords.piano

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.PitchClass

@Composable
internal fun CompactPianoKeyboard(
    firstMidi: Int,
    lastMidi: Int,
    marked: Set<Int>,
    root: PitchClass?,
    flats: Boolean,
    modifier: Modifier,
    selectedMidi: Int? = null,
    onKeyPress: (Int) -> Unit
) {
    val layout = remember(firstMidi, lastMidi) { PianoKeyLayout(firstMidi, lastMidi) }
    val play = rememberUpdatedState(onKeyPress)
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF202423)).padding(3.dp)) {
        Spacer(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF9D343B)))
        BoxWithConstraints(Modifier.fillMaxSize().testTag("compact_piano").pointerInput(layout) {
            // Do not expand individual tap targets into neighbouring keys on small diagrams.
            detectTapGestures { point ->
                layout.noteAt(point.x / size.width, point.y / size.height)?.let(play.value)
            }
        }) {
            PianoKeyFaces(
                layout = layout, preference = if (flats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS,
                pressed = selectedMidi?.let { setOf(it) }.orEmpty(), marked = marked, root = root,
                onClickKey = onKeyPress
            )
        }
    }
}

/** Full and compact pianos share key positions, colours and accessibility descriptions. */
@Composable
internal fun BoxWithConstraintsScope.PianoKeyFaces(
    layout: PianoKeyLayout,
    preference: AccidentalPreference,
    pressed: Set<Int>,
    chosen: Set<Int> = emptySet(),
    marked: Set<Int> = emptySet(),
    root: PitchClass? = null,
    onClickKey: (Int) -> Unit
) {
    val context = LocalContext.current
    val descriptions = remember(layout, preference, context, LocalConfiguration.current) {
        val names = context.resources.getStringArray(R.array.piano_note_names)
        val offset = if (preference == AccidentalPreference.FLATS) 12 else 0
        layout.keys.map { key ->
            val note = MusicTheoryService.noteFromMidi(key.midi)
            "${note.display(preference)}, ${names[key.midi % 12 + offset]}"
        }
    }
    val click = rememberUpdatedState(onClickKey)
    val unit = maxWidth / layout.whiteCount
    // Pass only each key's own state so a changing chord skips all unaffected faces.
    layout.keys.forEachIndexed { index, key ->
        val inDiagram = key.midi in marked
        PianoKeyFace(
            key, unit, descriptions[index], click,
            down = key.midi in pressed,
            chosen = key.midi in chosen,
            inDiagram = inDiagram,
            tonic = inDiagram && key.midi % 12 == root?.semitonesFromC
        )
    }
}

private object KeyStyle {
    val shape = RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp)
    val pressedBlack = Brush.verticalGradient(listOf(Color(0xFF11392F), Color(0xFF238361)))
    val pressedWhite = Brush.verticalGradient(listOf(Color(0xFFB7DCCD), Color(0xFF68D9A9)))
    val goldBlack = Brush.verticalGradient(listOf(Color(0xFF332805), Color(0xFF916A15)))
    val goldWhite = Brush.verticalGradient(listOf(Color(0xFFFFF3D0), Color(0xFFFFDB78)))
    val markedBlack = Brush.verticalGradient(listOf(Color(0xFF0D211C), Color(0xFF155340)))
    val markedWhite = Brush.verticalGradient(listOf(Color(0xFFF2F9F5), Color(0xFFBDEDD7)))
    val black = Brush.verticalGradient(listOf(Color(0xFF080B0C), Color(0xFF303535), Color(0xFF161A1A)))
    val white = Brush.verticalGradient(listOf(Color(0xFFD8D8D5), Color.White, Color(0xFFFFFEFA)))
}

@Composable
private fun PianoKeyFace(
    key: PianoKey,
    unit: Dp,
    description: String,
    click: State<(Int) -> Unit>,
    down: Boolean,
    chosen: Boolean,
    inDiagram: Boolean,
    tonic: Boolean
) {
    val gold = chosen || tonic
    val brush = when {
        down -> if (key.black) KeyStyle.pressedBlack else KeyStyle.pressedWhite
        gold -> if (key.black) KeyStyle.goldBlack else KeyStyle.goldWhite
        inDiagram -> if (key.black) KeyStyle.markedBlack else KeyStyle.markedWhite
        else -> if (key.black) KeyStyle.black else KeyStyle.white
    }
    Box(
        Modifier.absoluteOffset(x = unit * key.left).width(unit * key.width).fillMaxHeight(key.height)
            .padding(horizontal = .5.dp)
            .shadow(if (key.black && !down) 5.dp else 0.dp, KeyStyle.shape)
            .background(if (key.black) Color.Black else Color(0xFFB9BDB9), KeyStyle.shape)
            .padding(bottom = if (down) 1.dp else 5.dp)
            .background(brush, KeyStyle.shape)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                selected = down || gold || inDiagram
                onClick {
                    click.value(key.midi)
                    true
                }
            }
    ) {
        if (inDiagram) {
            val ink = when {
                tonic && key.black -> Color(0xFFFFE596)
                tonic -> Color(0xFF6D4800)
                key.black -> Color(0xFFA6F8D8)
                else -> Color(0xFF12583F)
            }
            Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                .size(minOf(16.dp, unit * .46f))) {
                if (tonic) drawCircle(ink, radius = size.minDimension * .43f, style = Stroke(size.minDimension * .13f))
                drawCircle(ink, radius = size.minDimension * if (tonic) .18f else .33f)
            }
        }
    }
}
