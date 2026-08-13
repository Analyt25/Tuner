package com.example.guitartunerchords.audio

interface PitchDetector { fun detect(samples: FloatArray, sampleRate: Int): PitchResult? }
data class PitchResult(val frequency: Double, val probability: Double)
