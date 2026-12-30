package com.example.guitartunerchords.piano

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PianoKeyboardTest {
    @Test fun diagramsKeepBlackBoundaryKeysWholeAndPlayable() {
        for (root in 60..71) {
            for (end in listOf(root + 12, root + 14)) {
                val layout = PianoKeyLayout(root, end)
                val keys = layout.keys.sortedBy { it.midi }
                assertEquals(false, keys.first().black)
                assertEquals(false, keys.last().black)
                assertEquals((root..end).toList(), keys.map { it.midi }.filter { it in root..end })
                for (key in keys) {
                    val x = (key.left + key.width / 2) / layout.whiteCount
                    assertEquals(key.midi, layout.noteAt(x, if (key.black) .4f else .9f))
                }
            }
        }
    }

    @Test fun everyZoomAndOrientationCanPlayAll88KeysWithReversiblePageTurns() {
        for (wide in listOf(false, true)) {
            for (count in listOf<Int?>(null) + (5..22)) {
                val reachable = mutableSetOf<Int>()
                var previous: Int? = null
                var start = 21
                while (true) {
                    val keyboard = PianoKeyboard.forPlaying(start, wide, count)
                    assertEquals(start, keyboard.first)
                    assertEquals(previous, keyboard.previousStart)
                    if (count != null) assertEquals(count, keyboard.whiteCount)
                    for (key in keyboard.keys) {
                        val x = (key.left + key.width / 2) / keyboard.whiteCount
                        val y = if (key.black) .3f else .8f
                        assertEquals(key.midi, keyboard.noteAt(x, y))
                        reachable += key.midi
                    }
                    val next = keyboard.nextStart ?: break
                    assertTrue(next > start)
                    previous = start
                    start = next
                }
                assertEquals("wide=$wide, whiteKeys=$count", (21..108).toSet(), reachable)
            }
        }
    }

    @Test fun autoReturnsToTheStartOfTheCurrentOctaveAndFollowsScreenWidth() {
        for (wide in listOf(false, true)) {
            val zoomed = PianoKeyboard.forPlaying(65, wide, 5) // F4
            assertEquals(65, zoomed.first)
            val auto = PianoKeyboard.forPlaying(zoomed.first, wide, null)
            assertEquals(4, auto.octave)
            assertEquals(60, auto.first)
            assertEquals(if (wide) 15 else 8, auto.whiteCount)
            assertEquals(48, auto.previousStart)
            assertEquals(72, auto.nextStart)
        }
    }

    @Test fun blackKeysHavePriorityOnlyInTheirVisibleRegion() {
        val keyboard = PianoKeyboard(4, false)
        assertEquals(8, keyboard.whiteCount)
        assertEquals(60, keyboard.noteAt(0f, .5f))
        assertEquals(61, keyboard.noteAt(.12f, .3f))
        assertEquals(60, keyboard.noteAt(.12f, .8f))
        assertEquals(62, keyboard.noteAt(.13f, .8f))
        assertEquals(64, keyboard.noteAt(.37f, .2f)) // No black key between E and F.
        assertEquals(69, keyboard.noteAt(.69f, .9f))
        assertEquals(72, keyboard.noteAt(.99f, .1f))
        assertNull(keyboard.noteAt(-.01f, .5f))
        assertNull(keyboard.noteAt(.2f, 1f))
    }
}
