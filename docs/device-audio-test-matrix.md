# Device audio test matrix

Record one row for each physical device and microphone route. Do not replace measurements with
assumptions from an emulator.

| Device / model | Android API | Profile and source | Rate / PCM | AGC | Noise floor dBFS | Distance | E2 A2 D3 G3 B3 E4 | Latency | Notes |
|---|---:|---|---|---|---:|---|---|---:|---|
| | | | | | | | | | |

Manual procedure: calibrate in silence for 2–3 seconds, pluck each open string at a normal
volume, repeat with sensitivity 0 and 100, and verify the diagnostics gate changes while room
noise never produces a persistent note. Test speakerphone, wired and Bluetooth routes separately.
