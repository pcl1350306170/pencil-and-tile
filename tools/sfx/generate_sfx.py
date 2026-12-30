#!/usr/bin/env python3
"""Synthesised cues for the toy games: shatter, clear, stage, right, wrong.

    python tools/drop/generate_sfx.py

Written from scratch with the standard library only — no samples, no third-party
library — so there is nothing to license and a re-run reproduces the same bytes
(the noise comes from a seeded generator). 16-bit mono at 44100 Hz, about 180 KB
for all five together.

Each one is built the same way: a handful of decaying modes and filtered noise
bursts, summed, doubled with a detuned copy and folded through soft clipping so they
carry some body, then normalised to a target peak so the three sit at a sensible
level against one another. The peaks are deliberately below full scale; a sound
that has to be played over a tablet speaker in a bright room gains nothing from
being clipped.
"""

import math
import os
import random
import struct
import wave

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(SCRIPT_DIR, "..", ".."))
OUT = os.path.join(REPO, "app", "src", "main", "assets", "sfx")

RATE = 44100


def seconds(span):
    return int(span * RATE)


def tone(freq, span, tau, harmonics=((1.0, 1.0),), slide=0.0, attack=0.004):
    """Ring a set of modes at [freq] for [span] seconds, decaying with [tau].

    [slide] stretches the pitch over the note (phase is integrated, so a sweep stays
    continuous), [attack] is a short linear fade in that keeps the onset from clicking.
    Non-integer harmonics are what make a struck bar sound like a bar.
    """
    n = seconds(span)
    ramp = max(1, seconds(attack))
    out = []
    for i in range(n):
        t = i / RATE
        env = math.exp(-t / tau) * min(1.0, i / ramp)
        phase = 2 * math.pi * freq * (t + slide * t * t / 2)
        out.append(env * sum(gain * math.sin(mult * phase) for mult, gain in harmonics))
    return out


def crack(rng, span, tau, high=2, low=None):
    """Noise that dies away fast, brushed [high] times with a differencing filter.

    Plain noise reads as a hiss; each pass of x[n] - x[n-1] tilts the energy up
    towards the treble, which is what a snapping edge actually sounds like. That filter
    peaks at Nyquist though, so [low] tails it back off for anything meant to sit
    under a note rather than cut through the room.
    """
    n = seconds(span)
    out = [rng.uniform(-1.0, 1.0) * math.exp(-i / (seconds(tau) or 1)) for i in range(n)]
    for _ in range(high):
        out = [0.0] + [out[i] - out[i - 1] for i in range(1, n)]
    if low:
        keep = math.exp(-2 * math.pi * low / RATE)
        smoothed = []
        held = 0.0
        for v in out:
            held += (1.0 - keep) * (v - held)
            smoothed.append(held)
        out = smoothed
    return out


def delay(part, span):
    return [0.0] * seconds(span) + part


def scale(part, gain):
    return [v * gain for v in part]


def mix(*parts):
    n = max(len(p) for p in parts)
    out = [0.0] * n
    for part in parts:
        for i, v in enumerate(part):
            out[i] += v
    return out


def unison(freq, span, tau, harmonics, detune=0.006, **kwargs):
    """Two copies a hair apart in pitch. The beating between them is what passes for body
    in a mono effect, and it costs one extra pass over the samples."""
    return mix(
        tone(freq, span, tau, harmonics, **kwargs),
        scale(tone(freq * (1.0 + detune), span, tau, harmonics, **kwargs), 0.6),
    )


def saturate(part, drive):
    """Fold the mix through tanh. A synthesised sound is only as thick as the harmonics it
    was built from, and sines have none; soft clipping conjures the odd ones a real edge
    would put there, which is most of what "thin" and "warm" actually mean."""
    top = math.tanh(drive)
    return [math.tanh(drive * v) / top for v in part]


def fade_tail(part, span):
    tail = min(len(part), seconds(span))
    edge = len(part) - tail
    for j in range(tail):
        part[edge + j] *= 1.0 - j / tail
    return part


def write(name, samples, peak):
    """Normalise to [peak] full scale and drop a 16-bit mono WAV into the assets."""
    top = max(abs(v) for v in samples) or 1.0
    gain = peak / top
    frames = bytearray()
    for v in samples:
        frames += struct.pack("<h", int(round(max(-1.0, min(1.0, v * gain)) * 32767)))
    path = os.path.join(OUT, name)
    with wave.open(path, "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(bytes(frames))
    rms = math.sqrt(sum(v * v for v in samples) / len(samples)) * gain
    print(f"{name:<12} {len(samples) / RATE * 1000:5.0f} ms  peak {peak:.2f}  rms {rms:.3f}  "
          f"{os.path.getsize(path) / 1024:5.1f} KB")


def shatter():
    """A block going out: a knock, a mid-bodied break, bright splinters on top of it.

    Thinness here was the missing middle. A crack is not just treble — the weight of a
    block comes from the 100-400 Hz ringing of the piece itself, so those modes are rung
    alongside the noise, and the whole thing is saturated so they carry harmonics. Each
    mode also runs past five time constants; cutting one off early leaves a click that
    shows up as a spike across every frequency.
    """
    rng = random.Random(7)
    body = mix(
        tone(62, 0.30, 0.055),
        scale(tone(118, 0.28, 0.045), 0.70),
        scale(tone(320, 0.24, 0.038, slide=-1.0), 0.55),
        scale(crack(rng, 0.13, 0.028, low=7500), 1.6),
        scale(crack(rng, 0.09, 0.026, high=1, low=900), 1.4),
        scale(tone(1900, 0.24, 0.022, slide=-1.5), 0.40),
        scale(tone(3650, 0.20, 0.013, slide=-2.5), 0.22),
    )
    bits = mix(
        scale(crack(rng, 0.035, 0.012, low=4000), 0.26),
        scale(delay(crack(rng, 0.030, 0.010, low=4000), 0.035), 0.16),
        scale(delay(crack(rng, 0.025, 0.008, low=3600), 0.070), 0.10),
    )
    return saturate(fade_tail(mix(body, bits), 0.10), 2.1), 0.62


def clear():
    """A stage cleared: three rising notes on a struck bar, A major, with a soft tail.

    Integer harmonics are added to the inharmonic ones and every note is doubled an octave
    below, because a bare bell ring is bright but slight. The notes also ring on longer.
    """
    rng = random.Random(11)
    bell = ((1.0, 1.0), (2.0, 0.52), (2.76, 0.30), (4.07, 0.17), (5.40, 0.10))
    notes = [
        mix(
            unison(f, 0.60, 0.100, bell, attack=0.008),
            scale(tone(f / 2, 0.60, 0.115, ((1.0, 1.0),), attack=0.012), 0.30),
        )
        for f in (440.0, 554.37, 659.26)
    ]
    voice = mix(notes[0], delay(notes[1], 0.12), delay(notes[2], 0.24))
    # The breath under the last note sits inside it rather than after it; in the gap on its
    # own it reads as a separate hiss.
    tail = scale(delay(crack(rng, 0.06, 0.024, high=1, low=2200), 0.26), 0.14)
    return saturate(fade_tail(mix(voice, tail), 0.18), 1.7), 0.56


def stage():
    """A fresh tower dealt: a short rise, quieter than the reward so it stays a prompt.

    It starts high enough to carry on a tablet speaker — a sweep from 240 Hz is mostly
    lost there — and runs under an octave below it so the two thicken each other.
    """
    rng = random.Random(13)
    layers = ((1.0, 1.0), (2.0, 0.45), (3.0, 0.20))
    sweep = mix(
        unison(420.0, 0.46, 0.088, layers, slide=1.8, attack=0.008),
        scale(tone(210.0, 0.46, 0.090, ((1.0, 1.0),), slide=1.8, attack=0.014), 0.40),
    )
    tick = scale(crack(rng, 0.026, 0.008, high=2, low=5200), 0.60)
    return saturate(fade_tail(mix(sweep, tick), 0.12), 1.6), 0.42


def right():
    """A correct tap: two rising notes, short enough to fire again a second later.

    This one plays ten times a round, so it stays quiet and thin — a fanfare on every
    answer would turn a drill into noise.
    """
    bell = ((1.0, 1.0), (2.0, 0.40), (3.01, 0.14))
    notes = [tone(f, 0.17, 0.032, bell, attack=0.006) for f in (659.26, 987.77)]
    voice = mix(notes[0], delay(notes[1], 0.075))
    return saturate(fade_tail(voice, 0.04), 1.5), 0.40


def wrong():
    """A miss: a low, slightly beating pair. Dull rather than harsh, since a child just tried."""
    rng = random.Random(19)
    body = mix(
        tone(196.0, 0.24, 0.045, ((1.0, 1.0), (2.0, 0.18))),
        scale(tone(207.7, 0.24, 0.045, ((1.0, 0.8),)), 0.7),   # a semitone apart: the wobble
        scale(delay(crack(rng, 0.03, 0.012, high=1, low=1400), 0.02), 0.35),
    )
    return saturate(fade_tail(body, 0.06), 1.4), 0.34


def main():
    os.makedirs(OUT, exist_ok=True)
    write("shatter.wav", *shatter())
    write("clear.wav", *clear())
    write("stage.wav", *stage())
    write("right.wav", *right())
    write("wrong.wav", *wrong())
    print(f"\nwrote to {os.path.relpath(OUT, REPO)}")


if __name__ == "__main__":
    main()
