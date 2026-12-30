package com.example.guitartunerchords

import com.example.guitartunerchords.chords.ChordCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordFingeringTest {
    @Test fun noDuplicateShapesOrFingersPressingDifferentFrets() {
        ChordCatalog.all.forEach { chord ->
            val shapes = chord.positions.map { it.baseFret to it.frets }
            assertEquals(chord.id, shapes.size, shapes.distinct().size)
            chord.positions.forEach { position ->
                position.frets.forEachIndexed { index, fret ->
                    assertEquals(chord.id, fret > 0, position.fingers[index] > 0)
                }
                for (finger in 1..4) {
                    val pressed = position.frets.filterIndexed { i, _ -> position.fingers[i] == finger }
                    assertTrue(chord.id, pressed.distinct().size <= 1)
                }
            }
        }
    }

    @Test fun barreNeverCoversOpenOrMutedStrings() {
        ChordCatalog.all.forEach { chord ->
            chord.positions.forEach { position ->
                if (chord.suffix == "5") assertNull(chord.id, position.barre)
                position.barre?.let { bar ->
                    val indices = bar.firstString..bar.lastString
                    assertTrue(chord.id, indices.all { position.frets[it] >= bar.fret })
                    assertTrue(chord.id, indices.count { position.frets[it] == bar.fret } >= 2)
                    assertTrue(chord.id, indices.all { (position.fingers[it] == 1) == (position.frets[it] == bar.fret) })
                }
            }
        }
    }
}
