package com.example.guitartunerchords.ui.instrument

import com.example.guitartunerchords.core.music.GuitarString
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.toGuitarStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class HeadstockLayoutTest {
    @Test
    fun profileControlsPostCountAndArrangement() {
        val profiles = mapOf(
            InstrumentTunings.standardGuitar to (3 to 3),
            InstrumentTunings.standardSevenStringGuitar to (4 to 3),
            InstrumentTunings.standardEightStringGuitar to (4 to 4),
            InstrumentTunings.standardBass to (4 to 0),
            InstrumentTunings.standardFiveStringBass to (5 to 0),
            InstrumentTunings.standardUkulele to (2 to 2),
            InstrumentTunings.voice to (0 to 0)
        )
        for ((instrument, sides) in profiles) {
            val strings = instrument.toGuitarStrings()
            val layout = HeadstockLayout(instrument, strings, false, false, 350f, 300f)
            assertEquals(sides.first, layout.pegs.count { it.left })
            assertEquals(sides.second, layout.pegs.count { !it.left })
            checkWires(layout.pegs)
            checkTouches(layout)
        }
    }

    @Test
    fun sixToEightInlineKeepKeysPostsWiresAndLabelsSeparate() {
        val guitars = listOf(
            InstrumentTunings.standardGuitar,
            InstrumentTunings.standardSevenStringGuitar,
            InstrumentTunings.standardEightStringGuitar
        )
        for (guitar in guitars) {
            val strings = guitar.toGuitarStrings()
            val layout = HeadstockLayout(guitar, strings, true, false, 320f, 48f * strings.size)
            assertEquals(HeadstockStyle.INLINE, layout.style)
            assertEquals(strings, layout.pegs.map { it.string })
            assertEquals(48f, layout.buttonHeight)
            assertTrue(layout.pegs.all { it.left })
            checkWires(layout.pegs)
            checkTouches(layout)
            for ((lower, upper) in layout.pegs.zipWithNext()) {
                assertTrue(lower.buttonY - upper.buttonY >= 47.99f)
                assertTrue(lower.postX < upper.postX)
                val spacing = lower.postY - upper.postY
                assertTrue(spacing > 2 * TuningPeg.POST_RADIUS)
                assertTrue(spacing > (lower.keyHeight + upper.keyHeight) / 2f + 2f)
                // Distance from the next post to the string passing beside it.
                val dx = upper.nutX - upper.windingX
                val dy = HeadstockLayout.NUT_Y - upper.postY
                val gap = abs(dx * spacing - dy * (lower.postX - upper.windingX)) / hypot(dx, dy)
                assertTrue(gap > TuningPeg.POST_RADIUS + 2f)
            }
        }
    }

    @Test
    fun reentrantUkuleleKeepsPhysicalOrderWhenInputOrderDiffers() {
        val ukulele = InstrumentTunings.standardUkulele
        val strings = ukulele.toGuitarStrings().sortedBy { it.midi }
        val layout = HeadstockLayout(ukulele, strings, false, false, 350f, 300f)
        assertEquals(listOf("G4", "C4", "E4", "A4"), layout.pegs.map { it.label })
        assertEquals(listOf(4, 3, 2, 1), layout.pegs.map { it.string.number })
    }

    @Test
    fun labelsReflectCapoAndAccidentalPreference() {
        val guitar = InstrumentTunings.standardGuitar
        val strings = guitar.toGuitarStrings(capoFret = 1)
        fun label(flats: Boolean) = HeadstockLayout(guitar, strings, false, flats, 350f, 300f)
            .pegs.single { it.string.number == 5 }.label
        assertEquals("A♯2", label(false))
        assertEquals("B♭2", label(true))
    }

    @Test
    fun fingerboardReachesBottomPanelAndEveryStringCanBeTappedAtItsEdge() {
        val guitars = listOf(InstrumentTunings.standardGuitar, InstrumentTunings.standardEightStringGuitar)
        for ((width, height) in listOf(250f to 672f, 340f to 408f, 680f to 236f)) {
            for (guitar in guitars) {
                for (inline in listOf(false, true)) {
                    val layout = HeadstockLayout(guitar, guitar.toGuitarStrings(), inline, false, width, height)
                    assertTrue(layout.top >= -.01f)
                    assertEquals(height, layout.top + HeadstockLayout.HEIGHT * layout.scale, .01f)
                    for (peg in layout.pegs) {
                        val x = layout.centerX + peg.nutX * layout.scale
                        assertEquals(peg.string, layout.stringAt(x, height - .5f))
                    }
                    checkButtons(layout, width, height)
                }
            }
        }
    }

    @Test
    fun customTuningsFitCompactAndLargeScreensWithoutOverlappingTargets() {
        val custom = InstrumentTunings.standardGuitar.copy(id = "custom", isUserCreated = true)
        for (size in 1..12) {
            val strings = (1..size).map { GuitarString(it, "A", 57) }
            for ((width, height) in listOf(280f to 180f, 320f to 275f, 350f to 300f, 720f to 580f)) {
                for (inline in listOf(true, false)) {
                    val layout = HeadstockLayout(custom, strings, inline, false, width, height)
                    assertEquals(strings.reversed(), layout.pegs.map { it.string })
                    assertEquals(inline && size in 6..8, layout.style == HeadstockStyle.INLINE)
                    checkWires(layout.pegs)
                    checkTouches(layout)
                    checkButtons(layout, width, height)
                }
            }
        }
    }

    private fun checkButtons(layout: HeadstockLayout, width: Float, height: Float) {
        for (peg in layout.pegs) {
            assertTrue(peg.buttonX >= 0f && peg.buttonX + layout.buttonWidth <= width + .01f)
            assertTrue(peg.buttonY >= layout.buttonHeight / 2 - .01f)
            assertTrue(peg.buttonY <= height - layout.buttonHeight / 2 + .01f)
            val keyEdge = layout.centerX + (peg.keyX + peg.side * peg.keyRadius) * layout.scale
            if (peg.left) assertTrue(peg.buttonX + layout.buttonWidth <= keyEdge)
            else assertTrue(peg.buttonX >= keyEdge)
        }
        for (side in layout.pegs.groupBy { it.left }.values) {
            side.sortedBy { it.postY }.zipWithNext().forEach { (upper, lower) ->
                assertTrue(lower.buttonY - upper.buttonY >= layout.buttonHeight - .01f)
            }
        }
    }

    private fun checkTouches(layout: HeadstockLayout) {
        fun hit(x: Float, y: Float) = layout.stringAt(
            layout.centerX + x * layout.scale, layout.top + y * layout.scale
        )
        assertNull(layout.stringAt(0f, 0f))
        for (peg in layout.pegs) {
            assertEquals(peg.string, hit(peg.keyX, peg.postY))
            assertEquals(peg.string, hit(peg.keyX, peg.postY + .49f * peg.keyHeight))
            assertEquals(peg.string, hit(peg.keyX, peg.postY - .49f * peg.keyHeight))
            assertEquals(peg.string, hit(peg.postX, peg.postY))
            assertEquals(peg.string, hit(peg.postX, peg.postY + .95f * TuningPeg.POST_RADIUS))
            assertEquals(peg.string, hit(peg.windingX, peg.postY))
            assertEquals(peg.string, hit((peg.windingX + peg.nutX) / 2f,
                (peg.postY + HeadstockLayout.NUT_Y) / 2f))
            assertEquals(peg.string, hit(peg.nutX, HeadstockLayout.NUT_Y))
            assertEquals(peg.string, hit(peg.nutX, HeadstockLayout.HEIGHT - 4f))
        }
    }

    private fun checkWires(pegs: List<TuningPeg>) {
        assertEquals(pegs.size, pegs.distinctBy { it.postX to it.postY }.size)
        // The segments are straight. Checking both ends of their common vertical
        // interval is sufficient to rule out crossings anywhere on the headstock.
        fun wireX(peg: TuningPeg, y: Float) = peg.windingX +
            (peg.nutX - peg.windingX) * (y - peg.postY) / (HeadstockLayout.NUT_Y - peg.postY)
        for ((left, right) in pegs.zipWithNext()) {
            assertTrue(left.nutX < right.nutX)
            val y = maxOf(left.postY, right.postY)
            assertTrue(wireX(left, y) < wireX(right, y))
        }
    }
}
