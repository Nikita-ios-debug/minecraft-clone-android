import math, random, struct, zlib, os

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(BASE, "app/src/main/assets/textures")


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


def build(name, fn):
    px = [(0, 0, 0, 255)] * 256
    rnd = random.Random(sum(ord(c) for c in name) * 13)
    for y in range(16):
        for x in range(16):
            c = fn(x, y, rnd)
            px[y * 16 + x] = (c[0], c[1], c[2], 255)
    png(os.path.join(TEX, name + ".png"), px)


def stone_brick(x, y, rnd):
    row = y // 4
    offset = 0 if row % 2 == 0 else 4
    if y % 4 == 0 or (x + offset) % 8 == 0:
        return (88, 88, 92)
    v = 132 + rnd.randint(-10, 10)
    return (v, v, v + 4)


def carved_stone(x, y, rnd):
    if 4 <= x <= 11 and 4 <= y <= 11:
        if x in (4, 11) or y in (4, 11):
            return (96, 96, 100)
        if x in (7, 8) or y in (7, 8):
            return (150, 150, 156)
    v = 126 + rnd.randint(-8, 8)
    return (v, v, v + 3)


def wool(base):
    def fn(x, y, rnd):
        n = rnd.randint(-10, 10)
        r, g, b = base
        return (max(0, min(255, r + n)), max(0, min(255, g + n)), max(0, min(255, b + n)))
    return fn


def hay(x, y, rnd):
    if y % 8 == 0:
        return (150, 110, 40)
    if (x * 3 + y * 5) % 11 == 0:
        return (196, 164, 60)
    n = rnd.randint(-8, 8)
    return (206 + n, 172 + n, 66 + n)


def bookshelf(x, y, rnd):
    if y in (0, 1, 7, 8, 14, 15):
        return (150, 112, 62)
    if x in (0, 15):
        return (132, 96, 52)
    book = (x + (y // 7) * 3) % 4
    colors = [(178, 52, 48), (46, 96, 160), (60, 132, 66), (168, 132, 44)]
    if x % 4 == 0:
        return (110, 78, 40)
    return colors[book]


def snow_block(x, y, rnd):
    if (x * 5 + y * 3) % 13 == 0:
        return (222, 236, 250)
    n = rnd.randint(-4, 4)
    return (248 + n, 250 + n, 255)


def dirt_path(x, y, rnd):
    n = rnd.randint(-12, 12)
    if (x * 7 + y * 5) % 17 == 0:
        return (150, 132, 100)
    return (156 + n, 128 + n, 88 + n)


def mossy_cobble(x, y, rnd):
    sx, sy = x % 8, y % 8
    gap = sx in (0, 7) or sy in (0, 7)
    moss = math.sin(x * 0.6) + math.cos(y * 0.5) > 0.7
    if moss:
        return (86, 126, 62)
    v = 78 if gap else 126 + rnd.randint(-16, 16)
    return (v, v, v + 4)


def basalt(x, y, rnd):
    if x % 5 == 0:
        return (44, 40, 44)
    if (x * 3 + y * 7) % 19 == 0:
        return (86, 78, 84)
    v = 62 + rnd.randint(-8, 8)
    return (v, v - 2, v + 2)


def anvil(x, y, rnd):
    if 2 <= y <= 4:
        if 1 <= x <= 14:
            return (86, 86, 92) if y == 4 else (110, 110, 118)
    if 5 <= y <= 7:
        if 5 <= x <= 10:
            return (74, 74, 80)
    if 8 <= y <= 13:
        if 3 <= x <= 12:
            return (66, 66, 72) if x in (3, 12) else (96, 96, 104)
    n = rnd.randint(-6, 6)
    return (58 + n, 58 + n, 64 + n)


items = {
    "stone_brick": stone_brick,
    "carved_stone": carved_stone,
    "wool_white": wool((238, 238, 232)),
    "wool_red": wool((176, 50, 46)),
    "wool_blue": wool((52, 78, 168)),
    "wool_yellow": wool((226, 196, 62)),
    "wool_black": wool((40, 40, 44)),
    "hay": hay,
    "bookshelf": bookshelf,
    "snow_block": snow_block,
    "dirt_path": dirt_path,
    "mossy_cobble": mossy_cobble,
    "basalt": basalt,
    "anvil": anvil,
}

for name, fn in items.items():
    build(name, fn)

print("textures:", len(items))
