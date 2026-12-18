#!/usr/bin/env python3
"""Generate the custom status-effect icons (18x18, vanilla mob_effect style).

The icons are hand-drawn pixel maps written in this file; run
    python tools/generate_potion_icons.py [--preview out.png]
to write assets/roadtoloop/textures/mob_effect/<id>.png. Vanilla's gui atlas
picks up textures/mob_effect from every namespace as <ns>:mob_effect/<name>.
"""

from __future__ import annotations

import struct
import sys
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "src" / "main" / "resources" / "assets" / "roadtoloop" / "textures" / "mob_effect"

ICONS = {
    # 念力：向外延伸的箭头（触及距离）
    "reach": {
        "palette": {
            "o": (10, 70, 86, 255),
            "s": (26, 122, 146, 255),
            "d": (79, 199, 232, 255),
            "a": (150, 228, 247, 255),
            "w": (224, 251, 255, 255),
        },
        "rows": [
            "..................",
            "..................",
            "..................",
            "............oo....",
            "...........oaaoo..",
            "..........oaaaao..",
            "....ooooooaaaaaao.",
            "....owwwwwawwwwwo.",
            "....oaaaaaaaaaaao.",
            "..........oaaaao..",
            "...........oaaoo..",
            "............oo....",
            "..dd..dd..dd......",
            ".d..d.d..d.d..d...",
            "..................",
            "..................",
            "..................",
            "..................",
        ],
    },
    # 伪翼：一对展开的白色羽翼
    "fake_wings": {
        "palette": {
            "o": (70, 80, 100, 255),
            "s": (170, 186, 210, 255),
            "l": (225, 233, 245, 255),
            "w": (250, 252, 255, 255),
        },
        "rows": [
            "..................",
            "..................",
            "..oo..........oo..",
            ".olso........oslo.",
            ".ollso......osllo.",
            "..ollso....osllo..",
            "..ollso....osllo..",
            "...ollso..osllo...",
            "...ollso..osllo...",
            "....ollsoosllo....",
            ".....olloollo.....",
            "......oo..oo......",
            "..................",
            "..................",
            "..................",
            "..................",
            "..................",
            "..................",
        ],
    },
    # 危险：红色警示爆发里的感叹号
    "danger": {
        "palette": {
            "o": (90, 14, 14, 255),
            "r": (200, 50, 50, 255),
            "s": (150, 30, 30, 255),
            "w": (255, 224, 138, 255),
            "h": (255, 250, 210, 255),
        },
        "rows": [
            "..................",
            ".......oooo.......",
            ".....oorrrroo.....",
            "....orrrrrrrro....",
            "...orrrrrrrrrro...",
            "..orrrrsrrrrrrro..",
            "..orrrrwwrrrrrro..",
            "..orrrrwhwrrrrro..",
            "..orrrrwwrrrrrro..",
            "...orrrwhwrrrrro..",
            "....orrrwwrrrro...",
            ".....ooorrrooo....",
            ".......orror......",
            ".......whww.......",
            ".......wwww.......",
            "........oo........",
            "..................",
            "..................",
        ],
    },
    # 和平：绿色橄榄枝
    "peace": {
        "palette": {
            "o": (26, 70, 34, 255),
            "s": (62, 130, 56, 255),
            "l": (126, 200, 80, 255),
            "w": (196, 236, 120, 255),
        },
        "rows": [
            "..................",
            "..................",
            "..........oo......",
            ".........olllo....",
            "....oo...ollllo...",
            "...ollwo..ollso...",
            "...olllllo.osso...",
            "....oollsoo.os....",
            "..oo..ossollllo...",
            ".ollwo..oslllllo..",
            ".ollllo..osollso..",
            "..olllllo..osso...",
            "...oollsoo.oso....",
            ".....oosssso......",
            ".......oooo.......",
            "..................",
            "..................",
            "..................",
        ],
    },
    # 标记：紫色瞄准标记
    "mark": {
        "palette": {
            "o": (52, 30, 92, 255),
            "s": (110, 74, 176, 255),
            "l": (157, 107, 255, 255),
            "w": (222, 205, 255, 255),
        },
        "rows": [
            "..................",
            ".......oooo.......",
            ".....oollwoo......",
            "....olloooo.lo....",
            "...oll..oo..llo...",
            "...ol..ollo..lo...",
            "..ool..ollo..loo..",
            "..ool.olwwlo..loo.",
            "..ool..ollo..loo..",
            "..ool..ollo..loo..",
            "...ol..ollo..lo...",
            "...oll..oo..llo...",
            "....oll....llo....",
            ".....oolllloo.....",
            ".......oooo.......",
            "..................",
            "..................",
            "..................",
        ],
    },
}


def write_png(path: Path, pixels: list[list[tuple[int, int, int, int]]]) -> None:
    height = len(pixels)
    width = len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for px in row:
            raw.extend(px)

    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    path.write_bytes(png)


def rasterize(rows: list[str], palette: dict[str, tuple[int, int, int, int]]) -> list[list[tuple[int, int, int, int]]]:
    width = len(rows[0])
    for row in rows:
        assert len(row) == width, f"row length {len(row)} != {width}: {row!r}"
    return [[palette.get(ch, (0, 0, 0, 0)) for ch in row] for row in rows]


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    rasterized = {}
    for name, spec in ICONS.items():
        pixels = rasterize(spec["rows"], spec["palette"])
        assert len(pixels) == 18 and all(len(r) == 18 for r in pixels), name
        rasterized[name] = pixels
        write_png(OUT_DIR / f"{name}.png", pixels)
    print(f"wrote {len(ICONS)} icons to {OUT_DIR}")
    if "--preview" in sys.argv:
        out = Path(sys.argv[sys.argv.index("--preview") + 1])
        scale = 8
        names = list(rasterized)
        width = len(names) * 18 * scale
        height = 18 * scale
        canvas = [[(40, 40, 40, 255) for _ in range(width)] for _ in range(height)]
        for index, name in enumerate(names):
            pixels = rasterized[name]
            for y in range(18):
                for x in range(18):
                    px = pixels[y][x]
                    if px[3] == 0:
                        continue
                    for sy in range(scale):
                        for sx in range(scale):
                            canvas[y * scale + sy][index * 18 * scale + x * scale + sx] = px
        write_png(out, canvas)
        print("preview:", out, names)


if __name__ == "__main__":
    main()
