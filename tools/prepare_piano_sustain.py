"""Print the PianoSustain.kt table for the existing 32 kHz WAV bank using NumPy.

Run after prepare_piano.py. The Kotlin entries go to stdout, the diagnostics to
stderr. All indices are stereo frame positions at the original sample rate.
"""
import sys
import wave
from pathlib import Path

import numpy as np

BANK = Path(__file__).resolve().parents[1] / "app/src/main/assets/piano"
RATE = 32_000
FADE = 1_024
T = np.linspace(0, 1, FADE, endpoint=False)
BLEND = T * T * (3 - 2 * T)


def load(midi):
    with wave.open(str(BANK / f"{midi}.wav"), "rb") as wav:
        if (wav.getframerate(), wav.getnchannels(), wav.getsampwidth()) != (RATE, 2, 2):
            raise ValueError(f"Unexpected WAV format for MIDI {midi}")
        return np.frombuffer(wav.readframes(RATE * 2), "<i2").reshape(-1, 2).astype(float)


def db(power):
    return 10 * np.log10(np.maximum(power, 1e-12))


def level_swing(stereo, start, end):
    # Measure the actual repeated waveform, including the seam, over 32 ms windows.
    mix = stereo[end-FADE:end] * (1 - BLEND[:, None]) + stereo[start:start+FADE] * BLEND[:, None]
    loop = np.vstack((mix, stereo[start+FADE:end-FADE], mix))
    energy = np.cumsum(np.sum(loop**2, axis=1))
    return np.ptp(db((energy[FADE:] - energy[:-FADE])[::128]))


def find_loop(stereo, midi):
    # Delay the loop until after the hammer transient. High notes decay much faster.
    roots = [21, 45, 63, 78, 90, 108]
    first = int(RATE * np.interp(midi, roots, [.38, .33, .28, .19, .12, .068]))
    limit = int(RATE * np.interp(midi, roots, [1.50, 1.12, .87, .79, .64, .53]))
    shortest = int(RATE * (.12 if midi < 93 else .048))
    longest = int(RATE * .46)
    # Compare each channel and their mono sum to avoid phase cancellation on phones.
    audio = np.vstack((stereo[:limit].T, stereo[:limit].mean(axis=1)))
    size = 1 << (limit - 1).bit_length()
    spectrum = np.fft.rfft(audio, size)
    sums = np.cumsum(np.pad(audio**2, ((0, 0), (1, 0))), axis=1)
    power = sums[:, FADE:] - sums[:, :-FADE]
    reference = np.mean(np.sum(stereo[:RATE//8]**2, axis=1)) * FADE
    frequency = 440 * 2**((midi - 69) / 12)
    duration = np.arange(shortest, longest) / RATE
    cycles = duration * frequency
    cents = np.abs(1200 * np.log2(np.round(cycles) / cycles))
    penalty = .01 * np.maximum(0, cents - 1) + .75 * np.maximum(0, .12 - duration)

    best = None
    # Scan starts at 8 ms intervals, but test every possible end sample via correlation.
    for i in range(first, limit - shortest - FADE - 10, 256):
        j = slice(i + shortest, min(i + longest, limit - FADE))
        window = np.fft.rfft(audio[:, i:i+FADE], size)
        dot = np.fft.irfft(spectrum * window.conj(), size)[:, j]
        a, b = power[:, i:i+1], power[:, j]
        corr = dot / np.sqrt(a * b)
        left, right = a[:2].sum(axis=0), b[:2].sum(axis=0)
        gap = np.abs(db(right / left))
        level = db((left + right) / (2 * reference))
        # Favor similar waveforms and levels. Reject quiet tails and penalize pitch drift.
        score = 1 - corr.mean(axis=0) + .15 * (1 - corr.min(axis=0))
        score += .011 * np.abs(db(b / a)).mean(axis=0) + .022 * gap
        score += .018 * np.maximum(0, -level - 11) + .05 * np.maximum(0, -level - 18)
        score += penalty[:len(score)]
        for k in np.argpartition(score, 9)[:10]:
            if best and score[k] >= best[0]:
                continue
            end = i + shortest + k + FADE
            swing = level_swing(stereo, i, end)
            cost = score[k] + .027 * swing
            if not best or cost < best[0]:
                best = cost, i, end, corr[:, k].mean(), gap[k], swing, cents[k]
    if best is None:
        raise ValueError(f"No loop for MIDI {midi}")
    return best[1:]


if __name__ == "__main__":
    print("MIDI start_ms end_ms cycle_ms corr gap_dB swing_dB cents", file=sys.stderr)
    for note in range(21, 109, 3):
        start, end, corr, gap, swing, cents = find_loop(load(note), note)
        print(f"            PianoSustain({start}, {end}), // {note}")
        times = np.array([start, end, end - FADE - start]) * 1000 / RATE
        print(note, *(f"{v:.3f}" for v in (*times, corr, gap, swing, cents)), file=sys.stderr)
