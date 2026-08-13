package com.example.guitartunerchords

import com.example.guitartunerchords.audio.YinPitchDetector
import com.example.guitartunerchords.chords.ChordCatalog
import com.example.guitartunerchords.chords.ChordValidator
import com.example.guitartunerchords.core.music.NoteCalculator
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.core.music.nearestString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MusicTheoryTest {
    private val rate = 48_000
    private fun tone(frequency: Double, amplitude: Double = 0.8, dc: Double = 0.0, decay: Boolean = false) = FloatArray(4096) { i -> (dc + amplitude * (if (decay) 1.0 - i / 4096.0 else 1.0) * sin(2 * PI * frequency * i / rate)).toFloat() }
    @Test fun standardFrequenciesMapToExpectedNotes() { listOf(82.41 to "E2",110.0 to "A2",146.83 to "D3",196.0 to "G3",246.94 to "B3",329.63 to "E4",440.0 to "A4").forEach { (frequency, name) -> assertEquals(name, NoteCalculator.fromFrequency(frequency)!!.name) } }
    @Test fun centsAreCorrect() { assertEquals(0.0, NoteCalculator.cents(440.0,440.0),0.001); assertEquals(1200.0,NoteCalculator.cents(880.0,440.0),0.001) }
    @Test fun findsNearestStandardString() { assertEquals("A2", nearestString(110.1,TuningPreset.STANDARD,440.0)!!.note) }
    @Test fun yinDetectsAllGuitarReferenceTones() { val detector = YinPitchDetector(); listOf(82.41,110.0,146.83,196.0,246.94,329.63,440.0).forEach { expected -> val result = detector.detect(tone(expected), rate)!!; assertEquals(expected, result.frequency, 1.4); assertTrue(result.probability > .75) } }
    @Test fun yinHandlesSecondHarmonicAndDcOffset() { val samples=FloatArray(4096) { i -> (0.35*sin(2*PI*110*i/rate)+0.8*sin(2*PI*220*i/rate)+.25).toFloat() }; assertEquals(110.0,YinPitchDetector().detect(samples,rate)!!.frequency,2.0) }
    @Test fun yinHandlesDecayingTone() { assertEquals(196.0,YinPitchDetector().detect(tone(196.0, decay=true),rate)!!.frequency,1.5) }
    @Test fun yinRejectsInvalidAndSilentInput() { val detector=YinPitchDetector(); assertNull(detector.detect(FloatArray(0),rate)); assertNull(detector.detect(FloatArray(20),rate)); assertNull(detector.detect(tone(110.0),0)); assertNull(detector.detect(FloatArray(4096),rate)) }
    @Test fun yinRejectsWhiteNoise() { val random=java.util.Random(7); val noise=FloatArray(4096) { ((random.nextDouble()-0.5)*.8).toFloat() }; assertNull(YinPitchDetector().detect(noise,rate)) }
    @Test fun chordDataIsMusicallyValid() { assertEquals(168,ChordCatalog.all.size); assertTrue(ChordCatalog.validate().isEmpty()); listOf("e-major","f-major","c-major","a-m","a-5").forEach { id -> val chord=ChordCatalog.all.first { it.id == id }; assertTrue(ChordValidator.validate(chord,chord.positions.first()).isEmpty()) } }
    @Test fun cAndFBarresHaveCorrectDisplayedFrets() { val c=ChordCatalog.all.first { it.id=="c-major" }.positions.last(); val f=ChordCatalog.all.first { it.id=="f-major" }.positions.first(); assertEquals(8,c.baseFret); assertEquals(1,f.baseFret); assertTrue(c.barre != null); assertTrue(f.barre != null); assertFalse(c.frets.any { it>5 }) }
}
