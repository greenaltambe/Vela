#!/usr/bin/env python3
"""Turns an icon's SVG file into the path text the app's shape files hold (shared/.../ui/theme/*Shapes.kt).

    python3 tools/icon-path.py house.svg

Every command and number is written apart: Compose's path reader misreads an arc whose flags are written without separators, as most SVG files do.
Only plain <path d="..."> elements are handled; the file's viewBox is the shape's grid.
"""
import re
import sys

ARGS = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7, Z=0)
NUMBER = re.compile(r'[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?')


def spaced(d):
    i, out, cmd = 0, [], None

    def skip():
        nonlocal i
        while i < len(d) and d[i] in " ,\t\r\n":
            i += 1

    while True:
        skip()
        if i >= len(d):
            return " ".join(out)
        if d[i].isalpha():
            cmd, i = d[i], i + 1
        else:
            if not cmd or cmd.upper() == "Z":
                raise ValueError("a number with no command: " + d[i:i + 20])
            cmd = {"M": "L", "m": "l"}.get(cmd, cmd)  # numbers after a move are lines
        out.append(cmd)
        for k in range(ARGS[cmd.upper()]):
            skip()
            if cmd.upper() == "A" and k in (3, 4):  # a flag is one digit, whatever follows it
                if d[i] not in "01":
                    raise ValueError("not an arc flag: " + d[i:i + 20])
                out.append(d[i])
                i += 1
            else:
                m = NUMBER.match(d, i)
                if not m:
                    raise ValueError("not a number: " + d[i:i + 20])
                out.append(m.group())
                i = m.end()


for name in sys.argv[1:]:
    with open(name, encoding="utf-8") as f:
        svg = f.read()
    paths = re.findall(r'<path[^>]*\sd="([^"]+)"', svg)
    other = re.findall(r'<(circle|rect|line|polyline|polygon|ellipse)\b', svg)
    if not paths or other:
        sys.exit(f"{name}: needs plain paths only (found {len(paths)} paths, other shapes: {other})")
    grid = re.search(r'viewBox="0 0 ([\d.]+) [\d.]+"', svg)
    print(f"{name}  grid {grid.group(1) if grid else '?'}")
    print(", ".join(f'"{spaced(d)}"' for d in paths))
