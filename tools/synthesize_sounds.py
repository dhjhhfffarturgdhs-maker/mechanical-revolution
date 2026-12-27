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


def band(length, low, high, random):
    """Noise that only contains frequencies between two limits."""
    size = int(RATE * length)
    spectrum = np.fft.rfft(random.normal(0, 1, size))
    frequency = np.fft.rfftfreq(size, 1 / RATE)
    spectrum *= np.exp(-(np.maximum(0, low - frequency) / (0.25 * low + 1)) ** 2 - (np.maximum(0, frequency - high) / (0.25 * high)) ** 2)
    sound = np.fft.irfft(spectrum, size)
    return sound / np.abs(sound).max()


def swell(size, attack, release):
    """Volume curve that fades in and out."""
    curve = np.ones(size)
    up, down = int(attack * RATE), int(release * RATE)
    curve[:up] = np.linspace(0, 1, up) ** 1.5
    curve[-down:] = np.linspace(1, 0, down) ** 1.5
    return curve


def snap(seed):
    random = np.random.default_rng(200 + seed)
    result = np.zeros(int(RATE * 0.6))
    mix(result, knock(0.08, 0.008, random), 0.0, 1.0)
    mix(result, ring(0.5, [(870, 0.4, 0.09), (1430, 0.3, 0.06), (2750, 0.2, 0.03)], random), 0.004, 0.7)
    for _ in range(5):
        mix(result, ring(0.08, [(random.uniform(1500, 4200), 0.4, 0.012)], random), random.uniform(0.08, 0.4), random.uniform(0.2, 0.6))
    return result


def overload(seed):
    random = np.random.default_rng(300 + seed)
    time = np.arange(int(RATE * 0.9)) / RATE
    pitch = 210 * np.exp(-time * 1.7) + 45
    phase = 2 * np.pi * np.cumsum(pitch) / RATE
    result = (np.sin(phase) + 0.5 * np.sin(2.02 * phase) + 0.3 * np.sign(np.sin(phase * 0.5))) * np.exp(-time / 0.45) * 0.5
    mix(result, ring(0.3, [(180, 0.8, 0.05), (420, 0.4, 0.04)], random), 0.0, 1.0)
    mix(result, knock(0.05, 0.01, random, smooth=4), 0.0, 0.7)
    return result


def steam(seed):
    random = np.random.default_rng(400 + seed)
    sound = band(1.1, 1800, 9000, random)
    return sound * swell(sound.size, 0.08, 0.7)


def chuff(seed):
    random = np.random.default_rng(500 + seed)
    sound = band(0.32, 180, 2600, random)
    time = np.arange(sound.size) / RATE
    result = sound * np.exp(-time / 0.07) * swell(sound.size, 0.012, 0.1)
    mix(result, ring(0.2, [(75, 0.7, 0.05)], random), 0.0, 0.6)
    return result


def engine(seed):
    random = np.random.default_rng(600 + seed)
    result = np.zeros(int(RATE * 0.36))
    for stroke in range(6):
        start = stroke * 0.05 + random.uniform(0, 0.003)
        mix(result, ring(0.07, [(82, 0.9, 0.018), (164, 0.5, 0.012), (331, 0.25, 0.008)], random), start, random.uniform(0.8, 1.0))
        mix(result, band(0.04, 200, 1800, random) * np.exp(-np.arange(int(RATE * 0.04)) / RATE / 0.01), start, 0.35)
    return result * swell(result.size, 0.01, 0.05)


def strike(seed):
    random = np.random.default_rng(700 + seed)
    result = np.zeros(int(RATE * 0.7))
    mix(result, ring(0.5, [(62, 1.0, 0.09), (118, 0.6, 0.06), (247, 0.35, 0.05)], random), 0.0, 1.2)
    mix(result, ring(0.6, [(690, 0.25, 0.10), (1330, 0.16, 0.07), (2210, 0.1, 0.04)], random), 0.004, 0.6)
    mix(result, knock(0.05, 0.007, random, smooth=5), 0.0, 0.7)
    return result


def grind(seed):
    random = np.random.default_rng(800 + seed)
    sound = band(0.8, 90, 900, random) + 0.4 * band(0.8, 1500, 3200, random)
    time = np.arange(sound.size) / RATE
    rumble = 0.65 + 0.35 * np.sin(2 * np.pi * 17 * time + seed)
    result = sound * rumble
    for _ in range(9):
        mix(result, knock(0.03, 0.004, random, smooth=6), random.uniform(0, 0.7), random.uniform(0.2, 0.5))
    return result * swell(result.size, 0.1, 0.2)


def saw(seed):
    random = np.random.default_rng(900 + seed)
    sound = band(0.7, 900, 5200, random)
    time = np.arange(sound.size) / RATE
    teeth = 0.55 + 0.45 * np.sign(np.sin(2 * np.pi * (118 + 9 * seed) * time))
    whine = 0.3 * np.sin(2 * np.pi * 1180 * time) + 0.2 * np.sin(2 * np.pi * 2350 * time)
    return (sound * teeth + whine) * swell(sound.size, 0.06, 0.15)


def clunk(seed):
    random = np.random.default_rng(1000 + seed)
    result = np.zeros(int(RATE * 0.3))
    mix(result, ring(0.2, [(210, 0.8, 0.025), (540, 0.4, 0.02), (1180, 0.2, 0.012)], random), 0.0)
    mix(result, knock(0.02, 0.003, random, smooth=3), 0.0, 0.5)
    mix(result, ring(0.1, [(330, 0.4, 0.015), (890, 0.2, 0.01)], random), 0.09, 0.5)
    return result


def horn(seed):
    """Three reeds in a chord that take a moment to find their pitch, with the breath of the compressed air."""
    random = np.random.default_rng(1100 + seed)
    size = int(RATE * 1.5)
    time = np.arange(size) / RATE
    result = np.zeros(size)
    for index, tone in enumerate((311.1, 370.0, 466.2)):
        pitch = tone * (1 - 0.05 * np.exp(-time / 0.06)) * (1 + 0.002 * np.sin(2 * np.pi * 5.5 * time + index))
        phase = 2 * np.pi * np.cumsum(pitch) / RATE
        for partial, strength in ((1, 1.0), (2, 0.62), (3, 0.45), (4, 0.22), (5, 0.13), (6, 0.07)):
            result += strength * np.sin(partial * phase + random.uniform(0, 6.28))
    air = band(1.5, 1200, 5200, random)
    result += 0.25 * result.std() * air / max(1e-9, air.std())
    return result * swell(size, 0.07, 0.35)


def clack(seed):
    """Two axles that roll over a joint, one shortly after the other."""
    random = np.random.default_rng(1200 + seed)
    result = np.zeros(int(RATE * 0.42))
    for start, volume in ((0.0, 1.0), (0.14, 0.8)):
        mix(result, ring(0.2, [(185, 0.9, 0.03), (430, 0.4, 0.022), (1320, 0.22, 0.02), (2870, 0.1, 0.014)], random), start, volume)
        mix(result, knock(0.05, 0.006, random, smooth=5), start, 0.6 * volume)
    return result


def tape(seed):
    """A strip of tape is pulled off its roll and torn, then a flap of cardboard falls shut."""
    random = np.random.default_rng(1300 + seed)
    result = np.zeros(int(RATE * 0.62))
    pull = band(0.34, 1700, 7600, random)
    time = np.arange(pull.size) / RATE
    # The glue lets go in jerks that follow each other faster and faster.
    jerks = 0.55 + 0.45 * np.sin(2 * np.pi * (70 * time + 95 * time ** 2) + random.uniform(0, 6.28))
    mix(result, pull * jerks * (0.35 + 1.6 * time) * swell(pull.size, 0.02, 0.03), 0.0, 0.8)
    mix(result, knock(0.03, 0.003, random), 0.34, 0.5)
    mix(result, knock(0.14, 0.022, random, smooth=14), 0.42, 0.6)
    mix(result, ring(0.12, [(165, 0.7, 0.025), (290, 0.3, 0.015)], random), 0.42, 0.6)
    return result


def screw(seed):
    """A powered screwdriver: the motor speeds up, the clutch slips three times, then the bit leaves the screw."""
    random = np.random.default_rng(1400 + seed)
    size = int(RATE * 0.5)
    time = np.arange(size) / RATE
    pitch = (150 + 14 * seed) * (0.45 + 0.55 * np.clip(time / 0.12, 0, 1)) * (1 - 0.35 * np.clip((time - 0.3) / 0.1, 0, 1))
    phase = 2 * np.pi * np.cumsum(pitch) / RATE
    motor = sum(strength * np.sin(partial * phase + partial) for partial, strength in ((1, 0.5), (3, 0.35), (6, 0.3), (9, 0.18), (14, 0.1)))
    result = motor * swell(size, 0.03, 0.16) + 0.12 * band(0.5, 900, 4200, random) * swell(size, 0.05, 0.15)
    for slip in range(3):
        mix(result, ring(0.06, [(1850, 0.5, 0.007), (3300, 0.3, 0.005), (620, 0.5, 0.01)], random), 0.29 + 0.045 * slip, 0.8)
    mix(result, ring(0.08, [(980, 0.4, 0.012), (2400, 0.2, 0.008)], random), 0.44, 0.7)
    return result


def hum(seed):
    """Coils that are heated: the even overtones of the mains, a little buzz and a soft crackle."""
    random = np.random.default_rng(1500 + seed)
    size = int(RATE * 0.75)
    time = np.arange(size) / RATE
    base = 100 + 0.6 * seed
    tone = sum(strength * np.sin(2 * np.pi * base * partial * time + 1.3 * partial) for partial, strength in ((1, 0.6), (2, 0.42), (3, 0.2), (4, 0.16), (6, 0.1), (9, 0.05)))
    result = tone * (1 + 0.12 * np.sin(2 * np.pi * 7 * time)) * swell(size, 0.12, 0.3) + 0.05 * band(0.75, 2000, 6000, random) * swell(size, 0.1, 0.3)
    for _ in range(4):
        mix(result, ring(0.03, [(2700 + 900 * random.random(), 0.3, 0.004)], random), 0.1 + 0.5 * random.random(), 0.25)
    return result


SOUNDS = {"entity.train.horn": ("entity/horn", horn, 1), "entity.train.clack": ("entity/clack", clack, 3), "item.wrench.use": ("item/wrench", ratchet, 3), "item.forge_hammer.strike": ("item/forge_hammer", clang, 3),
          "block.part.break": ("block/part_break", snap, 2), "block.network.overload": ("block/overload", overload, 1),
          "block.boiler.steam": ("block/steam", steam, 2), "block.steam_engine.stroke": ("block/chuff", chuff, 3),
          "block.engine.run": ("block/engine", engine, 3), "block.press.strike": ("block/press", strike, 3),
          "block.machine.grind": ("block/grind", grind, 3), "block.saw.cut": ("block/saw", saw, 3),
          "block.machine.clunk": ("block/clunk", clunk, 3), "block.packer.tape": ("block/tape", tape, 3),
          "block.assembler.screw": ("block/screw", screw, 3), "block.electric.hum": ("block/hum", hum, 3)}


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
                            "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(file)], input=samples, check=True)
            files.append(f"{NAMESPACE}:{path}{variant + 1}")
        definitions[event] = {"subtitle": f"subtitles.{NAMESPACE}.{event}", "sounds": files}
    (ASSETS / "sounds.json").write_text(json.dumps(definitions, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
