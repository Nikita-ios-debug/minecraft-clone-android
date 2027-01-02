import struct, zlib, os

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(BASE, "app/src/main/assets/textures")
SIZE = 16


def png(path, pixels):
    raw = b""
    for y in range(SIZE):
        raw += b"\x00"
        for x in range(SIZE):
            r, g, b, a = pixels[y * SIZE + x]
            raw += bytes((r, g, b, a))

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    ihdr = struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0)
    data = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    open(path, "wb").write(data)


px = []
for y in range(SIZE):
    for x in range(SIZE):
        n = ((x * 7 + y * 13) % 9) - 4
        px.append((118 + n, 118 + n, 124 + n, 255))

# Stone frame: darker edges, a lighter top line.
for i in range(SIZE):
    for x, y in ((i, 0), (i, SIZE - 1), (0, i), (SIZE - 1, i)):
        px[y * SIZE + x] = (74, 74, 80, 255)
for i in range(1, SIZE - 1):
    px[1 * SIZE + i] = (152, 152, 158, 255)

# Fire opening in the lower half: dark mouth and orange coals.
for y in range(9, 14):
    for x in range(3, 13):
        px[y * SIZE + x] = (38, 34, 36, 255)
for y in range(11, 14):
    for x in range(4, 12):
        px[y * SIZE + x] = (196, 96, 30, 255)
for x in (5, 7, 9):
    px[12 * SIZE + x] = (250, 190, 60, 255)
px[13 * SIZE + 6] = (255, 226, 120, 255)

# Grid over the fire: two thin bars.
for x in range(3, 13):
    px[10 * SIZE + x] = (92, 90, 96, 255)

png(os.path.join(TEX, "furnace.png"), px)
print("furnace texture: ok")
