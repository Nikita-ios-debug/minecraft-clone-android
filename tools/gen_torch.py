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


px = [(0, 0, 0, 0)] * (SIZE * SIZE)

# Wooden stick in the middle.
for y in range(8, 16):
    px[y * SIZE + 7] = (122, 86, 48, 255)
    px[y * SIZE + 8] = (96, 66, 36, 255)

# Flame: orange body with a yellow middle and a bright tip.
flame = {
    7: [(7, 8)],
    6: [(6, 9)],
    5: [(6, 9)],
    4: [(6, 9)],
    3: [(7, 8)],
    2: [(7, 8)],
}
for y, span in flame.items():
    for x in range(span[0][0], span[0][1] + 1):
        px[y * SIZE + x] = (238, 150, 40, 255)
for y in (4, 5, 6, 7):
    px[y * SIZE + 7] = (255, 220, 90, 255)
    px[y * SIZE + 8] = (246, 190, 60, 255)
px[6 * SIZE + 7] = (255, 250, 210, 255)

png(os.path.join(TEX, "torch.png"), px)
print("torch texture: ok")
