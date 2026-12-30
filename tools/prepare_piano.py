"""Rebuild the offline Yamaha C5 bank with Python 3, numpy, scipy and soundfile.

Source and licensing are documented in app/src/main/assets/piano/CREDITS.txt.
This is a maintainer tool. The app and its Gradle build never download audio.
"""
from fractions import Fraction
from pathlib import Path
from urllib.parse import quote
from urllib.request import urlretrieve

import numpy as np
from scipy import signal
import soundfile as sf

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / "app/build/piano-assets"
OUT = ROOT / "app/src/main/assets/piano"
REVISION = "3382bf9496bba2486f5ab0de55a264d1dfc38404"
SOURCE = f"https://raw.githubusercontent.com/sfzinstruments/SalamanderGrandPiano/{REVISION}/Samples/"
RATE = 32000
# Measured offsets from equal temperament. Use the strongest low partials in
# the bass and the attack for the short, stretched upper strings.
CENTS = (
    -23, -22, -15, -10, -7, -10, -9, -5, -6, -3.5,
    -1.6, -4, 0.9, -0.5, 1, -3, 1, 4, 3.3, 4.6,
    7.1, 8.8, 10.5, 13.7, 11, 20.5, 16.2, 26.7, 37, 97,
)


def prepare(midi, cents):
    key = ("C", "D#", "F#", "A")[midi % 12 // 3] + str(midi // 12 - 1)
    source = CACHE / f"{key}v10.flac"
    if not source.exists():
        urlretrieve(SOURCE + quote(source.name), source)
    audio, rate = sf.read(source)
    assert rate == 48000 and audio.shape[1] == 2
    # Keep the hammer strike while removing leading recording silence.
    peak = np.max(np.abs(audio))
    onset = np.argmax(np.max(np.abs(audio), axis=1) > peak * 0.015)
    start = max(0, onset - int(0.002 * rate))
    seconds = float(np.interp(midi, [21, 60, 84, 108], [11, 9, 5, 2.5]))
    audio = audio[start:start + int(seconds * rate)]
    cutoff = float(np.interp(midi, [21, 60, 84, 108], [18, 45, 120, 450]))
    audio = signal.sosfilt(signal.butter(2, cutoff, "highpass", fs=rate, output="sos"), audio, axis=0)
    # Check mono compatibility for phones. Align the microphone channels by
    # at most 1 ms when their initial sum loses more than 3 dB.
    first = audio[:rate // 2]
    if np.mean(first.mean(axis=1)**2) < 0.5 * np.mean(first**2):
        corr = signal.correlate(first[:, 0], first[:, 1], mode="same")
        mid = len(corr) // 2
        lag = int(np.argmax(corr[mid-48:mid+49])) - 48
        if lag > 0:
            audio = np.column_stack((audio[lag:, 0], audio[:-lag, 1]))
        elif lag < 0:
            audio = np.column_stack((audio[:lag, 0], audio[-lag:, 1]))
    ratio = Fraction(RATE / rate * 2**(cents / 1200)).limit_denominator(3500)
    audio = signal.resample_poly(audio, ratio.numerator, ratio.denominator, axis=0)
    # Even out strikes without removing the natural decay of each register.
    rms = np.sqrt(np.mean(audio[:RATE // 4]**2))
    audio *= min(0.84 / np.max(np.abs(audio)), 0.174 / rms)
    audio[:24] *= np.linspace(0, 1, 24)[:, None]
    fade = min(RATE * 2, len(audio) // 4)
    audio[-fade:] *= np.cos(np.linspace(0, np.pi / 2, fade))[:, None] ** 2
    sf.write(OUT / f"{midi}.wav", audio, RATE, subtype="PCM_16")


if __name__ == "__main__":
    CACHE.mkdir(parents=True, exist_ok=True)
    OUT.mkdir(parents=True, exist_ok=True)
    for index, cents in enumerate(CENTS):
        prepare(21 + 3 * index, cents)
