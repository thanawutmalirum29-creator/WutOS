"""Render the Wut mark once at build time, with no host fonts or image libraries."""

import math
import struct
import sys
import zipfile
import zlib

SIZE = 200
FRAMES = 14
MARK = [(20, 29), (36, 72), (50, 41), (64, 72), (80, 29)]
MINT = (118, 242, 202)
LILAC = (171, 163, 255)


def chunk(name, data):
    return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))


def png(data):
    header = struct.pack(">IIBBBBB", SIZE, SIZE, 8, 2, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) +
            chunk(b"IDAT", zlib.compress(data, 9)) + chunk(b"IEND", b""))


def mark_pixels():
    """Rasterize a round 10-unit stroke. Retain only visible pixels."""
    for row in range(SIZE):
        y = (row + 0.5) * 100 / SIZE
        for col in range(SIZE):
            x = (col + 0.5) * 100 / SIZE
            distance = math.inf
            for (sx, sy), (ex, ey) in zip(MARK, MARK[1:]):
                dx, dy = ex - sx, ey - sy
                dot = (x - sx) * dx + (y - sy) * dy
                t = min(1, max(0, dot / (dx * dx + dy * dy)))
                distance = min(distance, math.hypot(x - sx - t * dx, y - sy - t * dy))
            alpha = min(1, max(0, (5 - distance) * SIZE / 100 + 0.5))
            if alpha:
                u = (x - 14) / 72
                color = tuple(alpha * (a + u * (b - a)) for a, b in zip(MINT, LILAC))
                yield row * (3 * SIZE + 1) + 1 + col * 3, u, color


def render(path):
    pixels = list(mark_pixels())
    with zipfile.ZipFile(path, "w") as archive:
        def put(name, data):
            # Stored entries are mmap-friendly. ZipInfo uses a fixed 1980 timestamp.
            archive.writestr(zipfile.ZipInfo(name), data)

        # p parts can stop immediately at boot completion. Hold a single still frame.
        put("desc.txt", f"{SIZE} {SIZE} 24\np 1 0 part0\np 0 12 part1\n")
        for step in range(FRAMES):
            data = bytearray(SIZE * (SIZE * 3 + 1))
            for offset, u, color in pixels:
                glow = min(1, max(0, step * 2 / (FRAMES - 1) - u))
                brightness = 0.2 + 0.8 * glow * glow * (3 - 2 * glow)
                data[offset:offset + 3] = bytes(round(channel * brightness) for channel in color)
            name = f"part0/{step:03d}.png" if step < FRAMES - 1 else "part1/000.png"
            put(name, png(data))


if __name__ == "__main__":
    render(sys.argv[1])
