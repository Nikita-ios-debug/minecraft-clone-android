import math, random, struct, wave, os

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(BASE, "app/src/main/res/raw")
RATE = 22050


def write_wav(name, samples):
    path = os.path.join(RAW, name + ".wav")
    data = b"".join(struct.pack("<h", max(-32767, min(32767, int(s * 32767)))) for s in samples)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data)


def birds():
    # Short chirps over a quiet wind bed.
    out = []
    rnd = random.Random(3)
    total = int(RATE * 4.0)
    chirps = []
    for _ in range(7):
        start = rnd.randint(0, total - 4000)
        f0 = rnd.uniform(2200, 3600)
        length = rnd.randint(900, 2000)
        chirps.append((start, length, f0))
    for i in range(total):
        t = i / RATE
        s = (rnd.random() - 0.5) * 0.01
        for start, length, f0 in chirps:
            if start <= i < start + length:
                tt = (i - start) / RATE
                f = f0 * (1.0 + 0.35 * math.sin(2 * math.pi * 9 * tt))
                env = math.sin(math.pi * (i - start) / length) ** 2
                s += math.sin(2 * math.pi * f * tt) * 0.18 * env
        out.append(s * 0.6)
    return out


def crickets():
    out = []
    rnd = random.Random(5)
    total = int(RATE * 4.0)
    for i in range(total):
        t = i / RATE
        pulse = (math.sin(2 * math.pi * 24 * t) > 0.6)
        s = math.sin(2 * math.pi * 4200 * t) * 0.05 if pulse else 0.0
        s += (rnd.random() - 0.5) * 0.006
        out.append(s)
    return out


def drip():
    # A cave drop: quick falling tone and a small echo.
    out = []
    total = int(RATE * 1.2)
    for i in range(total):
        t = i / RATE
        s = 0.0
        for delay, gain in ((0.0, 1.0), (0.28, 0.45), (0.5, 0.2)):
            tt = t - delay
            if 0 <= tt < 0.25:
                f = 900 - 500 * tt
                s += math.sin(2 * math.pi * f * tt) * math.exp(-18 * tt) * gain
        out.append(s * 0.25)
    return out


def wind():
    out = []
    rnd = random.Random(9)
    total = int(RATE * 4.0)
    low = 0.0
    for i in range(total):
        t = i / RATE
        low = low * 0.995 + (rnd.random() - 0.5) * 0.08
        env = 0.6 + 0.4 * math.sin(2 * math.pi * 0.15 * t)
        out.append(low * env * 0.5)
    return out


def melody(notes, length, gain):
    out = [0.0] * int(RATE * length)
    step = length / len(notes)
    for n, note in enumerate(notes):
        if note == 0:
            continue
        start = int(n * step * RATE)
        dur = int(step * RATE)
        for i in range(dur):
            t = i / RATE
            env = math.sin(math.pi * i / dur) ** 2
            s = (math.sin(2 * math.pi * note * t) * 0.6
                 + math.sin(2 * math.pi * note * 2 * t) * 0.2
                 + math.sin(2 * math.pi * note * 0.5 * t) * 0.2)
            out[start + i] += s * env * gain
    return out


def music_day():
    # Calm pentatonic tune, 10 seconds.
    notes = [392, 440, 523, 587, 523, 440, 392, 349]
    return melody(notes, 10.0, 0.16)


def music_night():
    # Slower, lower tune for the night.
    notes = [262, 294, 330, 262, 220, 247, 262, 196]
    return melody(notes, 12.0, 0.14)


write_wav("ambient_birds", birds())
write_wav("ambient_crickets", crickets())
write_wav("ambient_drip", drip())
write_wav("ambient_wind", wind())
write_wav("music_day", music_day())
write_wav("music_night", music_night())
print("sounds: 6")
