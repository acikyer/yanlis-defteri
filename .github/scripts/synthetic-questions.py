"""Kitap içeriği olmayan, birbirine benzemeyen uydurma soru sayfaları (PNG, yalnız standart kitaplık)."""
import random
import struct
import sys
import zlib

WIDTH, HEIGHT = 1500, 2000
GLYPH_W, GLYPH_H, STROKE = 22, 34, 6


def fill(page, left, top, width, height):
    for y in range(top, top + height):
        page[y][left:left + width] = bytes([30]) * width


# Her harf sol gövdeye bağlıdır: tek parça leke olur.
def glyph(page, rng, x, y):
    fill(page, x, y, STROKE, GLYPH_H)
    bars = rng.sample([0, 14, GLYPH_H - STROKE], rng.randint(1, 3))
    for bar in bars:
        fill(page, x, y + bar, GLYPH_W, STROKE)
    if rng.random() < 0.5:
        fill(page, x + GLYPH_W - STROKE, y + min(bars), STROKE, GLYPH_H - min(bars))


def line(page, rng, x, y, end):
    while x < end:
        for _ in range(rng.randint(2, 7)):
            if x >= end:
                return
            glyph(page, rng, x, y)
            x += GLYPH_W + 8
        x += 22


def sheet(seed):
    rng = random.Random(seed)
    page = [bytearray([250]) * WIDTH for _ in range(HEIGHT)]
    y = 140
    for _ in range(rng.randint(4, 11)):
        line(page, rng, 100, y, rng.randint(450, 1360))
        y += 64
    # Her sayfada yeri ve boyu değişen dolu bloklar: algısal özet bunlarla ayrışır.
    left = rng.randint(100, 800)
    for _ in range(rng.randint(2, 4)):
        width = rng.randint(60, 420)
        height = rng.randint(40, 200)
        fill(page, min(left + rng.randint(0, 500), 1380 - width), y + rng.randint(0, 20), width, STROKE * 2)
        fill(page, left, y + 20, STROKE * 2, height)
        y += rng.randint(30, 90)
        left = rng.randint(100, 800)
    y += 30
    for _ in range(rng.randint(3, 5)):
        line(page, rng, 160, y, rng.randint(260, 900))
        y += 64
    return page


def png(page):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    header = struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 0, 0, 0, 0)
    rows = b"".join(b"\0" + bytes(row) for row in page)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


folder, count = sys.argv[1], int(sys.argv[2])
for number in range(1, count + 1):
    with open(f"{folder}/soru-{number:02d}.png", "wb") as out:
        out.write(png(sheet(number)))
