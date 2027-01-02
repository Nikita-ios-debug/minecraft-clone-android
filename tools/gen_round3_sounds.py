import math, random, struct, wave, os

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(BASE, "app/src/main/res/raw")
RATE = 22050


def write_wav(name, samples):
    data = b"".join(struct.pack("<h", max(-32767, min(32767, int(s * 32767)))) for s in samples)
    with wave.open(os.path.join(RAW, name + ".wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data)


def zombie():
    # A low groan with a slow wobble.
    out = []
    rnd = random.Random(21)
    total = int(RATE * 0.9)
    for i in range(total):
        t = i / RATE
        f = 120 + 18 * math.sin(2 * math.pi * 3.2 * t)
        env = math.sin(math.pi * i / total) ** 1.5
        s = (math.sin(2 * math.pi * f * t) * 0.5
             + math.sin(2 * math.pi * f * 2.01 * t) * 0.25
             + math.sin(2 * math.pi * f * 3.02 * t) * 0.1)
        s += (rnd.random() - 0.5) * 0.05
        out.append(s * env * 0.5)
    return out


def hurt():
    # A short human grunt: a falling tone with a small noise burst.
    out = []
    rnd = random.Random(23)
    total = int(RATE * 0.28)
    for i in range(total):
        t = i / RATE
        f = 320 - 140 * t
        env = math.exp(-9 * t)
        s = math.sin(2 * math.pi * f * t) * 0.5 + math.sin(2 * math.pi * f * 1.5 * t) * 0.2
        s += (rnd.random() - 0.5) * 0.12
        out.append(s * env * 0.6)
    return out


write_wav("mob_zombie", zombie())
write_wav("player_hurt", hurt())
print("sounds: 2")
