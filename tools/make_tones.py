#!/usr/bin/env python3
"""Synthesizes the app's original alarm tones. No samples, everything below is maths.

    pip install numpy && python3 tools/make_tones.py [name ...]

Writes Ogg/Opus loops into app/src/main/res/raw (needs ffmpeg). Every tone ends in
silence, so MediaPlayer can loop it without an audible seam.
"""
import subprocess
import sys
import wave
from pathlib import Path

import numpy as np

SR = 48_000
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
rng = np.random.default_rng(5)


def hz(midi):
    """MIDI note to frequency. Fractions are quarter tones, for the maqam tones."""
    return 440.0 * 2 ** ((midi - 69) / 12)


def t(seconds):
    return np.arange(int(seconds * SR)) / SR


def silence(seconds):
    return np.zeros(int(seconds * SR))


def put(track, start, sound, gain=1.0):
    i = max(0, int(start * SR))
    n = min(len(sound), len(track) - i)
    if n > 0:
        track[i:i + n] += sound[:n] * gain


def band(x, low, high):
    """Brick-wall-ish band pass with soft edges, done in the frequency domain."""
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    edge = 1 / (1 + (low / np.maximum(f, 1)) ** 6) / (1 + (f / high) ** 6)
    return np.fft.irfft(spec * edge, len(x))


def reverb(x, seconds=1.8, wet=0.25, bright=6000):
    n = int(seconds * SR)
    tail = rng.standard_normal(n) * np.exp(-6.0 * np.arange(n) / n)
    tail[: int(0.012 * SR)] = 0
    tail = band(tail, 250, bright)
    tail /= np.sqrt(np.sum(tail ** 2))
    size = len(x) + n
    wetted = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(tail, size), size)[: len(x)]
    return x + wet * wetted


def struck(freq, seconds, partials, decay, attack=0.002):
    """A struck object: each partial is (ratio, level, relative damping)."""
    x = t(seconds)
    out = np.zeros_like(x)
    for ratio, level, damping in partials:
        if freq * ratio < SR * 0.45:
            out += level * np.sin(2 * np.pi * freq * ratio * x + ratio) * np.exp(-x * decay * damping)
    return out * np.minimum(1, x / attack)


GLASS = [(1, 1, 1), (2.76, .55, 1.5), (5.4, .3, 2.4), (8.93, .14, 3.8)]
KALIMBA = [(1, 1, 1), (2.0, .16, 1.6), (5.43, .22, 5), (9.1, .06, 9)]
MARIMBA = [(1, 1, 1), (3.93, .32, 3.2), (9.2, .1, 7)]
BRASS_BELL = [(1, 1, 1), (1.506, .5, 1.2), (2.0, .62, 1.4), (2.74, .5, 1.8), (3.76, .42, 2.3), (5.1, .3, 3), (6.7, .18, 4)]


def pluck(freq, seconds, bright=0.55, damp=0.996):
    """Karplus-Strong string, tuned with an all-pass so quarter tones land exactly."""
    n = int(seconds * SR)
    period = SR / freq - 0.5
    size = int(period)
    frac = period - size
    c = (1 - frac) / (1 + frac)
    line = rng.uniform(-1, 1, size)
    line = bright * line + (1 - bright) * np.roll(line, 1)
    pick = max(2, int(size * 0.13))
    line = line - np.roll(line, pick)
    out = np.zeros(n)
    # The loop filter spans at most one period, so whole periods can be computed at once.
    prev_in = prev_out = 0.0
    last = 0.0
    pos = 0
    while pos < n:
        shifted = np.concatenate(([last], line[:-1]))
        averaged = damp * 0.5 * (line + shifted)
        last = line[-1]
        tuned = np.empty_like(averaged)
        a, b = prev_in, prev_out
        for i, v in enumerate(averaged.tolist()):
            b = c * v + a - c * b
            a = v
            tuned[i] = b
        prev_in, prev_out = a, b
        take = min(size, n - pos)
        out[pos:pos + take] = line[:take]
        line = tuned
        pos += size
    return out * np.minimum(1, (n - np.arange(n)) / (0.05 * SR))


def pad(freqs, seconds, attack=1.6, release=2.2):
    x = t(seconds)
    env = np.minimum(1, x / attack) * np.minimum(1, (seconds - x) / release)
    out = np.zeros_like(x)
    for f in freqs:
        for detune in (-0.0016, 0, 0.0019):
            w = 2 * np.pi * f * (1 + detune) * x + rng.uniform(0, 6)
            out += np.sin(w) + 0.34 * np.sin(2 * w) + 0.16 * np.sin(3 * w)
    return out * env ** 1.4 / len(freqs) / 3


# --- tones -----------------------------------------------------------------


def dawn():
    """Warm pads under a slow kalimba line, D major."""
    out = silence(24)
    for start, chord in [(0, (50, 57, 62, 66)), (5.4, (55, 59, 62, 69)), (10.8, (47, 54, 62, 66)), (16.2, (57, 61, 64, 69))]:
        put(out, start, pad([hz(m + 12) for m in chord], 7.2), 0.34)
    tune = [(0.9, 74), (1.8, 78), (2.7, 81), (4.5, 83), (5.4, 81), (6.3, 79), (7.2, 78), (9.0, 74), (9.9, 76), (10.8, 78),
            (11.7, 83), (12.6, 86), (14.4, 85), (15.3, 81), (16.2, 83), (17.1, 81), (18.0, 78), (19.8, 76), (20.7, 74)]
    for start, note in tune:
        put(out, start, struck(hz(note), 3.2, KALIMBA, 2.2), 0.5)
        put(out, start + 0.45, struck(hz(note - 12), 2.4, KALIMBA, 2.8), 0.2)
    return reverb(out, 2.6, 0.5), -17


def chime():
    """Glass bells climbing a bright lydian arpeggio."""
    out = silence(16)
    step = 0.3
    phrase = [72, 76, 79, 83, 86, 83, 79, 76, 74, 78, 81, 85, 88, 85, 81, 78]
    for bar in range(3):
        for i, note in enumerate(phrase):
            start = bar * 4.8 + i * step
            put(out, start, struck(hz(note + 12), 2.0, GLASS, 3.4), 0.42 if i % 4 else 0.62)
        put(out, bar * 4.8, struck(hz(60), 3, GLASS, 1.6), 0.4)
        put(out, bar * 4.8 + 2.4, struck(hz(62), 3, GLASS, 1.6), 0.4)
    return reverb(out, 1.8, 0.35, 9000), -15


def bell():
    """Mechanical twin-bell clock: a hammer alternating between two brass bells."""
    out = silence(12)
    for ring in range(4):
        for i in range(34):
            start = ring * 3 + i * 0.062 + rng.normal(0, 0.0012)
            freq = 1245 if i % 2 else 1480
            hit = struck(freq, 0.7, BRASS_BELL, 7, 0.0006)
            put(out, start, hit, rng.uniform(0.78, 1))
            put(out, start, band(rng.standard_normal(int(0.012 * SR)), 1500, 8000) * np.linspace(1, 0, int(0.012 * SR)), 0.5)
    return reverb(out, 0.7, 0.12, 9000), -13


def birds():
    """Dawn chorus: three invented songbirds over a light breeze."""
    seconds = 22
    out = silence(seconds)

    def chirp(f0, f1, dur, bend=0.0, trill=0.0, rate=38):
        x = t(dur)
        p = x / dur
        f = f0 + (f1 - f0) * p + bend * np.sin(np.pi * p) + trill * np.sin(2 * np.pi * rate * x)
        w = 2 * np.pi * np.cumsum(f) / SR
        env = np.sin(np.pi * p) ** 0.7
        return (np.sin(w) + 0.12 * np.sin(2 * w)) * env

    def robin(at, gain):
        for i in range(rng.integers(4, 7)):
            f = rng.uniform(2600, 3900)
            put(out, at, chirp(f, f * rng.uniform(.8, 1.3), rng.uniform(.09, .2), rng.uniform(-500, 700)), gain)
            at += rng.uniform(.14, .26)

    def warbler(at, gain):
        for i in range(9):
            put(out, at + i * .085, chirp(4600 - i * 110, 3800 - i * 90, .07), gain * (.5 + i / 14))

    def thrush(at, gain):
        f = rng.choice([1850, 2100, 2350])
        put(out, at, chirp(f, f * 1.02, .34, 90), gain)
        put(out, at + .42, chirp(f * 1.26, f * 1.2, .26, 0, 160, 26), gain)
        put(out, at + .74, chirp(f * 1.5, f * 1.12, .42, 200), gain)

    for at in np.arange(0.4, 19, 3.1):
        thrush(at + rng.uniform(0, .3), .8)
    for at in np.arange(1.9, 19.5, 2.6):
        robin(at + rng.uniform(0, .5), .62)
    for at in np.arange(3.2, 20, 4.1):
        warbler(at, .5)
    x = t(seconds)
    breeze = band(rng.standard_normal(len(x)), 300, 1100) * (0.6 + 0.4 * np.sin(2 * np.pi * x / 11)) * np.sin(np.pi * x / seconds) ** .5
    return reverb(out, 2.2, 0.55, 7000) + breeze * 0.05, -16


# Rast on C: the third and seventh sit a quarter tone flat, which is what makes it a maqam.
RAST = [60, 62, 63.5, 65, 67, 69, 70.5, 72, 74, 75.5, 77, 79]


def qanun():
    """Plucked qanun phrase in maqam rast."""
    out = silence(19)
    beat = 0.33
    # (scale degree, length in beats); None is a rest
    phrase = [(4, 1), (5, 1), (6, 1), (7, 2), (6, 1), (5, 1), (4, 2), (3, 1), (4, 1), (5, 1), (4, 1), (3, 1), (2, 2), (None, 1),
              (2, 1), (3, 1), (4, 1), (5, 1), (4, 1), (3, 1), (2, 1), (1, 1), (0, 3), (None, 1),
              (7, 1), (8, 1), (9, 1), (8, 1), (7, 1), (6, 1), (7, 2), (5, 1), (6, 1), (4, 2), (2, 1), (1, 1), (0, 4)]
    at = 0.05
    for degree, beats in phrase:
        if degree is not None:
            note = RAST[degree] + 12
            put(out, at, pluck(hz(note), 1.9, .75), 0.8)
            put(out, at + 0.012, pluck(hz(note) * 1.0015, 1.9, .7), 0.5)
            put(out, at, pluck(hz(note - 12), 1.8, .5), 0.35)
            if beats >= 2:  # tremolo on held notes, as a qanun player would
                for k in range(1, int(beats * 3)):
                    put(out, at + k * beat / 3, pluck(hz(note), 1.0, .7), 0.42)
        at += beats * beat
    return reverb(out, 1.5, 0.3, 7500), -14


def ney():
    """Breathy reed flute, long tones in nahawand."""
    seconds = 22
    out = silence(seconds)
    tune = [(0.2, 1.7, 74), (1.8, .8, 76), (2.5, 2.4, 77), (5.0, .7, 76), (5.6, .7, 74), (6.2, 2.4, 81), (8.9, .7, 79), (9.5, .7, 77),
            (10.1, 2.0, 79), (12.3, .6, 77), (12.8, .6, 76), (13.3, 1.9, 77), (15.4, .7, 76), (16.0, .7, 73), (16.6, 3.4, 74)]
    for start, dur, note in tune:
        x = t(dur + .25)
        p = x / x[-1]
        vibrato = 0.006 * np.minimum(1, x / .7) * np.sin(2 * np.pi * 5.1 * x)
        scoop = -0.03 * np.exp(-x * 18)
        w = 2 * np.pi * np.cumsum(hz(note) * (1 + vibrato + scoop)) / SR
        env = np.minimum(1, x / .11) * np.minimum(1, (x[-1] - x) / .22) * (0.8 + 0.2 * np.sin(np.pi * p))
        tone = np.sin(w) + .42 * np.sin(2 * w) + .3 * np.sin(3 * w) + .09 * np.sin(4 * w)
        air = band(rng.standard_normal(len(x)), hz(note) * 1.6, 5200)
        put(out, start, (tone + air * 0.22) * env, .5)
    drone = pad([hz(50), hz(57), hz(62)], seconds, 3, 4)
    return reverb(out, 2.8, 0.55, 6000) + drone * 0.16, -15


def drops():
    """Dew: marimba over rising water-drop blips, pentatonic."""
    out = silence(17)
    scale = [67, 69, 72, 74, 76, 79, 81, 84]
    pattern = [0, 3, 2, 5, 4, 7, 5, 3, 1, 4, 3, 6, 5, 7, 6, 4]
    for bar in range(4):
        for i, degree in enumerate(pattern):
            start = 0.05 + bar * 3.84 + i * 0.24
            put(out, start, struck(hz(scale[degree]), 1.2, MARIMBA, 6), 0.75 if i % 2 == 0 else 0.5)
            if (i + bar) % 3 == 0:
                x = t(.16)
                f = hz(scale[degree] + 12) * (0.75 + 0.9 * (x / .16) ** 1.6)
                put(out, start + .12, np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-x * 24) * np.minimum(1, x / .003), .5)
    return reverb(out, 1.6, 0.3, 7000), -14


def pulse():
    """Synth pulse that opens up over sixteen seconds."""
    seconds, beat = 16, 0.5
    out = silence(seconds)
    roots = [57, 57, 53, 55]
    for i in range(int((seconds - .6) / (beat / 2))):
        start = i * beat / 2
        rise = start / seconds
        note = roots[int(start // 4) % 4] + [12, 24, 19, 24, 15 if roots[int(start // 4) % 4] == 57 else 16, 24, 19, 27 if roots[int(start // 4) % 4] == 57 else 28][i % 8]
        x = t(.32)
        w = 2 * np.pi * hz(note) * x
        voice = sum(np.sin(k * w) / k * np.exp(-x * k * (6 - 4.6 * rise)) for k in range(1, 12))
        put(out, start, voice * np.minimum(1, x / .003) * np.exp(-x * 7), .35 + .5 * rise)
        if i % 2 == 0:
            y = t(.22)
            put(out, start, np.sin(2 * np.pi * np.cumsum(70 + 260 * np.exp(-y * 40)) / SR) * np.exp(-y * 16), .3 + .5 * rise)
        elif rise > .45:
            put(out, start, band(rng.standard_normal(int(.05 * SR)), 5000, 14000) * np.exp(-t(.05) * 70), .5 * rise)
    return reverb(out, .9, 0.16, 9000), -13


def alert():
    """For heavy sleepers: urgent double-pitch beeps with square-wave bite."""
    out = silence(8)
    for group in range(8):
        for i in range(4):
            x = t(.1)
            env = np.minimum(1, x / .003) * np.minimum(1, (x[-1] - x) / .006)
            f = 2093 if i % 2 == 0 else 2637
            tone = sum(np.sin(2 * np.pi * f * k * x) / k for k in (1, 3, 5))
            low = sum(np.sin(2 * np.pi * f / 2 * k * x) / k for k in (1, 3))
            put(out, group + i * .13, (tone + .5 * low) * env)
    return out, -11


TONES = {f.__name__: f for f in (dawn, chime, bell, birds, qanun, ney, drops, pulse, alert)}


def master(x, target_rms_db):
    """Match loudness on the audible parts, then soft-limit so nothing clips on a phone speaker."""
    x = band(x, 90, 16_000)
    frames = x[: len(x) // 4800 * 4800].reshape(-1, 4800)
    level = np.sqrt((frames ** 2).mean(axis=1))
    loud = np.sqrt((level[level > level.max() * 0.15] ** 2).mean())
    x = np.tanh(x * 10 ** (target_rms_db / 20) / loud) * 0.9
    fade = int(0.02 * SR)
    x[-fade:] *= np.linspace(1, 0, fade)
    x[: 48] *= np.linspace(0, 1, 48)
    return x


def main(names):
    OUT.mkdir(parents=True, exist_ok=True)
    for name in names or TONES:
        samples = master(*TONES[name]())
        assert np.isfinite(samples).all() and abs(samples).max() < 1, name
        wav = Path("/tmp") / f"tone_{name}.wav"
        with wave.open(str(wav), "wb") as f:
            f.setnchannels(1)
            f.setsampwidth(2)
            f.setframerate(SR)
            f.writeframes((samples * 32767).astype("<i2").tobytes())
        target = OUT / f"tone_{name}.ogg"
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-map_metadata", "-1", "-fflags", "+bitexact",
                        "-c:a", "libopus", "-b:a", "24k", "-vbr", "constrained", "-frame_duration", "60", target], check=True)
        print(f"{name:7} {len(samples) / SR:5.1f}s  {target.stat().st_size / 1024:6.1f} KB")


if __name__ == "__main__":
    main(sys.argv[1:])
