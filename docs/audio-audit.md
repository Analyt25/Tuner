# Audio pipeline audit

## Previous failure

`AndroidAudioRecorder` used a fixed `rms >= 0.001` pre-detector gate. That gate ran before
the value persisted by the sensitivity slider could have any effect. A quiet, otherwise valid
signal was therefore discarded before YIN. It also analysed only 4096 samples and configured
YIN from 60 Hz, which left too few periods and no margin for low tunings.

## Current path

`SettingsScreen` → DataStore `SettingsRepository` → `TunerViewModel` →
`AudioCaptureConfig` → `AndroidAudioRecorder` → `AudioSignalAnalyzer` → YIN.

The 0–100 setting is persisted as `sensitivity`. It maps monotonically to a 18–5 dB SNR
margin. The effective gate is `max(noiseFloorDbfs + snrMarginDb, -84 dBFS)`; a 2 dB release
hysteresis prevents flicker. No PCM value is multiplied until that gate has accepted the
window. Only an analysis copy is then normalised (maximum gain 12×, output capped below full
scale), and the original levels remain available for diagnostics.

The Diagnostics card measures room noise for 2.5 seconds, skips the first 300 ms, and stores
the median of the remaining RMS dBFS readings in DataStore. Resetting the calibration restores
the adaptive estimate. Calibration and tuning share one capture worker implementation and a
mutex held until AudioRecord is released. Cancelling either session requests a stop to
unblock the read. A new session waits up to 1.5 seconds for the previous owner.

## Capture and DSP changes

* `AudioInputFactory` tries one mono input at a time: unprocessed (when the device advertises
  pro-audio), voice recognition, MIC, then default. It prefers 48 kHz/44.1 kHz and float PCM
  with a 16-bit fallback, verifies initialisation, and releases every failed input.
* Raw, Sensitive, Compatibility, and Auto profiles are persisted. AGC is only created after
  the record session exists, is never created in Raw, and is released with the recorder.
* The stream uses a 6144-sample ring-buffer analysis window with a 1024-sample hop. RMS, peak,
  clipping, noise-floor calibration and the gate use the unmodified raw PCM window. A separate
  preallocated copy receives DC removal and bounded normalization. The Hann taper was removed
  because it biased low notes sharp. YIN covers 27–1500 Hz, filters and decimates 44.1/48 kHz
  inputs by two, and stops at the first qualifying local minimum.
* RMS/peak dBFS, adaptive noise floor, SNR, gate, detector confidence, clipping, actual format,
  rate, input buffer and DSP window are available in the last tuner measurement.

## Verification

`AudioSignalAnalyzerTest` proves that exactly the same -62 dBFS signal above a -70 dBFS floor
is rejected at sensitivity 0 and accepted at sensitivity 100. It also checks the absolute noise
floor, that loud strings do not contaminate the noise estimate, and YIN detection of all six
standard strings including E2. On 2026-08-05, `compileDebugKotlin` and the clean
`testDebugUnitTest assembleDebug lintDebug` verification both completed successfully.

## Device limits

The phone microphone, routing, Android vendor audio processing, acoustic environment, distance,
and whether unprocessed capture is genuinely implemented all affect usable SNR. Calibration and
on-device validation are still required before promising a particular quiet-string distance.
