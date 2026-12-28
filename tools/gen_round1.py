import math, random, struct, wave, zlib, os

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(BASE, "app/src/main/assets/textures")
RAW = os.path.join(BASE, "app/src/main/res/raw")

def png(path, pixels, size=16):
    raw = b""
    for y in range(size):
        raw += b"\x00"
        for x in range(size):
            r, g, b, a = pixels[y * size + x]
            raw += bytes((r, g, b, a))
    def chunk(tag, data):
        c = struct.pack(">I", len(data)) + tag + data
        return c + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    data = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    with open(path, "wb") as f:
        f.write(data)

def blank():
    return [(0, 0, 0, 0)] * 256

def build(name, fn):
    px = blank()
    rnd = random.Random(sum(ord(c) for c in name) * 7)
    for y in range(16):
        for x in range(16):
            c = fn(x, y, rnd)
            px[y * 16 + x] = (c[0], c[1], c[2], 255)
    png(os.path.join(TEX, name + ".png"), px)

def gravel(x, y, rnd):
    v = 96 + rnd.randint(0, 66)
    return (v, v - 4, v - 9)

def clay(x, y, rnd):
    band = (y // 4) % 2
    v = 150 if band == 0 else 164
    n = rnd.randint(-6, 6)
    return (v + n, v + 5 + n, v + 17 + n)

def ice(x, y, rnd):
    if (x * 3 + y * 5) % 17 == 0:
        return (226, 244, 255)
    if (x + y) % 9 == 0:
        return (188, 226, 250)
    return (166, 212, 242)

def obsidian(x, y, rnd):
    if (x * 7 + y * 11) % 23 == 0:
        return (78, 60, 116)
    if (x * 5 + y * 3) % 19 == 0:
        return (44, 34, 64)
    return (26, 20, 38)

def moss_stone(x, y, rnd):
    n = math.sin(x * 0.7) + math.cos(y * 0.6)
    if n > 0.6:
        return (92, 134, 66)
    if n > 0.1:
        return (110, 124, 96)
    v = 118 + rnd.randint(-8, 8)
    return (v, v, v + 4)

for name, fn in (("gravel", gravel), ("clay", clay), ("ice", ice),
                 ("obsidian", obsidian), ("moss_stone", moss_stone)):
    build(name, fn)

RATE = 22050

def write_wav(path, samples):
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", max(-32767, min(32767, int(s * 32767)))) for s in samples))

def wolf():
    out = []
    rnd = random.Random(7)
    for i in range(int(RATE * 0.55)):
        t = i / RATE
        f = 420 - 180 * t
        env = math.exp(-2.2 * t)
        s = math.sin(2 * math.pi * f * t) * 0.5 + math.sin(2 * math.pi * f * 2 * t) * 0.2
        out.append((s * env + (rnd.random() - 0.5) * 0.04) * 0.55)
    return out

def rabbit():
    out = []
    rnd = random.Random(11)
    for i in range(int(RATE * 0.22)):
        t = i / RATE
        f = 1300 + 2600 * t
        env = math.exp(-7.0 * t)
        s = math.sin(2 * math.pi * f * t) * 0.6
        out.append((s * env + (rnd.random() - 0.5) * 0.05) * 0.5)
    return out

write_wav(os.path.join(RAW, "mob_wolf.wav"), wolf())
write_wav(os.path.join(RAW, "mob_rabbit.wav"), rabbit())
print("done")
