"""Generate BranchWorld's original animal cues (a wolf's howl, a rabbit's alarm thump, the scuffle of a catch).

Deterministic from fixed seeds, made from sine partials and filtered noise; original to BranchWorld. Writes 22.05 kHz
mono 16-bit WAVs into the shared sounds folder. Run: python3 assets/audio/branchworld/generate_life.py
"""

from pathlib import Path
import numpy as np
import wave

RATE = 22_050
DESTINATION = Path(__file__).resolve().parents[3] / 'shared/src/commonMain/composeResources/files/sounds'


def envelope(n, attack, release):
    t = np.arange(n) / RATE
    rise = np.clip(t / attack, 0, 1)
    fall = np.clip((n / RATE - t) / release, 0, 1)
    return np.minimum(rise, fall) ** 1.5


def lowpass(signal, hz):
    a = 1 - np.exp(-2 * np.pi * hz / RATE)
    out = np.empty_like(signal)
    value = 0.0
    for i, s in enumerate(signal):
        value += a * (s - value)
        out[i] = value
    return out


def echo(signal, delays, gains):
    out = signal.copy()
    for delay, gain in zip(delays, gains):
        shift = int(delay * RATE)
        out[shift:] += signal[:-shift] * gain
    return out


def howl():
    rng = np.random.default_rng(41)
    seconds = 3.6
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    # The pitch rises into the call, holds with a slow waver, and falls away at the end.
    pitch = 360 + 170 * np.clip(t / 0.9, 0, 1) ** 0.6 - 120 * np.clip((t - 2.4) / 1.2, 0, 1) ** 1.4
    pitch *= 1 + 0.012 * np.sin(2 * np.pi * 5.2 * t)
    phase = 2 * np.cumsum(pitch) * np.pi / RATE
    voice = np.sin(phase) + 0.32 * np.sin(2 * phase) + 0.12 * np.sin(3 * phase)
    breath = lowpass(rng.uniform(-1, 1, n), 1800) * 0.18
    call = (voice + breath) * envelope(n, 0.45, 1.1)
    call = echo(call, [0.23, 0.47, 0.81], [0.28, 0.16, 0.08])
    return call


def thump():
    rng = np.random.default_rng(7)
    n = int(0.32 * RATE)
    t = np.arange(n) / RATE
    body = np.sin(2 * np.pi * (95 - 40 * t / 0.32) * t) * np.exp(-t * 22)
    tap = lowpass(rng.uniform(-1, 1, n), 900) * np.exp(-t * 60) * 0.9
    one = body + tap
    # Two quick stamps, as a rabbit gives.
    out = np.zeros(int(0.5 * RATE))
    out[:n] += one
    gap = int(0.16 * RATE)
    out[gap:gap + n] += one * 0.8
    return out


def scuffle():
    rng = np.random.default_rng(13)
    n = int(0.55 * RATE)
    t = np.arange(n) / RATE
    rustle = lowpass(rng.uniform(-1, 1, n), 2600) - lowpass(rng.uniform(-1, 1, n), 300)
    bursts = 0.55 + 0.45 * np.sin(2 * np.pi * 11 * t) ** 2
    return rustle * bursts * envelope(n, 0.02, 0.3)


def write(name, signal, peak_db):
    signal = signal / np.max(np.abs(signal)) * 10 ** (peak_db / 20)
    data = (np.clip(signal, -1, 1) * 32767).astype('<i2').tobytes()
    with wave.open(str(DESTINATION / name), 'wb') as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(data)
    print(name, len(signal) / RATE, 's')


if __name__ == '__main__':
    # Levels set against the ambience (measured 2026-12-01): the sunlit bed sits near -31 dBFS RMS and rain near -28.
    # Each cue's loudest 50 ms lands about -22 to -24 dBFS: clear over the island, not over the music or the interface.
    write('wolf-howl.wav', howl(), -16.5)
    write('rabbit-thump.wav', thump(), -16.0)
    write('catch-scuffle.wav', scuffle(), -14.0)
