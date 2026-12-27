"""Creates the sound effects of the mod from scratch. Needs numpy and ffmpeg.

Usage: python3 tools/synthesize_sounds.py
"""
import json
import pathlib
import subprocess

import numpy as np

RATE = 44100
ASSETS = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/mechanical_revolution"
NAMESPACE = "mechanical_revolution"


def ring(length, partials, random):
    """Struck metal: a set of inharmonic tones, the high ones fading fastest."""
    time = np.arange(int(RATE * length)) / RATE
    sound = np.zeros_like(time)
    for frequency, strength, decay in partials:
        frequency *= 1 + random.uniform(-0.01, 0.01)
        sound += strength * np.sin(2 * np.pi * frequency * time + random.uniform(0, 6.28)) * np.exp(-time / decay)
    return sound


def knock(length, decay, random, smooth=1):
    """The short burst of noise when two hard things meet."""
    time = np.arange(int(RATE * length)) / RATE
    noise = random.normal(0, 1, time.size)
    if smooth > 1:
        noise = np.convolve(noise, np.ones(smooth) / smooth, mode="same") * smooth ** 0.5
    return noise * np.exp(-time / decay)


def mix(target, sound, start, volume=1.0):
    begin = int(start * RATE)
    end = min(target.size, begin + sound.size)
    target[begin:end] += volume * sound[: end - begin]


def ratchet(seed):
    random = np.random.default_rng(seed)
    result = np.zeros(int(RATE * 0.42))
    clicks = 5 + seed % 2
    for click in range(clicks):
        start = 0.012 + click * random.uniform(0.048, 0.056)
        pawl = ring(0.05, [(2350, 0.5, 0.006), (3900, 0.35, 0.004), (6100, 0.2, 0.003), (980, 0.4, 0.008)], random)
        mix(result, pawl, start, random.uniform(0.7, 1.0))
        mix(result, knock(0.02, 0.0016, random), start, 0.22)
    return result


def clang(seed):
    random = np.random.default_rng(100 + seed)
    result = np.zeros(int(RATE * 0.9))
    base = (590, 640, 555)[seed % 3]
    bell = ring(0.88, [(base, 0.5, 0.20), (base * 2.76, 0.42, 0.13), (base * 5.40, 0.26, 0.07), (base * 8.93, 0.14, 0.035),
                       (base * 1.52, 0.18, 0.10)], random)
    mix(result, bell, 0.004)
    mix(result, knock(0.03, 0.004, random, smooth=3), 0.0, 0.5)
    mix(result, ring(0.12, [(150, 0.8, 0.03)], random), 0.0, 0.6)
    return result


SOUNDS = {"item.wrench.use": ("item/wrench", ratchet, 3), "item.forge_hammer.strike": ("item/forge_hammer", clang, 3)}


def main():
    definitions = {}
    for event, (path, generator, variants) in SOUNDS.items():
        files = []
        for variant in range(variants):
            sound = generator(variant)
            sound = 0.8 * sound / np.abs(sound).max()
            fade = min(sound.size, int(0.02 * RATE))
            sound[-fade:] *= np.linspace(1, 0, fade)
            file = ASSETS / "sounds" / f"{path}{variant + 1}.ogg"
            file.parent.mkdir(parents=True, exist_ok=True)
            samples = (sound * 32767).astype("<i2").tobytes()
            subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-",
                            "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1", str(file)], input=samples, check=True)
            files.append(f"{NAMESPACE}:{path}{variant + 1}")
        definitions[event] = {"subtitle": f"subtitles.{NAMESPACE}.{event}", "sounds": files}
    (ASSETS / "sounds.json").write_text(json.dumps(definitions, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
