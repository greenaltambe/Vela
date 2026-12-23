#!/usr/bin/env python3
"""Builds every Vela icon file from one mark: a sailing boat (white), on the brand red.

  packaging/icon/vela-icon.svg, vela-icon-round.svg, vela-adaptive-foreground.svg   the sources, written here
  packaging/icon/vela-icon-1024.png, vela-icon.ico, packaging/icon/vela-icon-512.png         rendered from them
  packaging/linux/vela.png        the app-list icon of the .deb and .rpm (jpackage takes it from there)
  androidApp/src/main/res: adaptive background / foreground / monochrome vectors, the notification mark, the legacy mipmap PNGs
  desktopApp/src/main/resources/icons/vela-{256,128,64,48}.png
The red is the icon's own, a little brighter than the sail red of the default scheme (ui/theme/OpenWaterColorSchemes.kt). ui/look/VelaMark.kt draws the same boat.
Run: python3 tools/make-icon.py   (needs ImageMagick's `magick` with SVG support)
"""
import shutil
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "androidApp/src/main/res"
RED = "#BB1614"
# The mark in a 512-unit square: a sailing boat's sails (a curved main sail that also reads as a play button, and a smaller jib) on a mast, over its hull.
# Elements: ("fill", path), ("stroke", path, width). The box is x 140..402, y 57..392.
SAIL = "M242,76C328,128 394,216 402,312C402,318 398,320 392,320L252,320C246,320 242,316 242,310Z"
JIB = "M202,154C176,204 162,260 158,312C158,318 162,320 168,320L202,320Z"
MAST = "M222,66L222,316"
HULL = "M140,336L394,336C386,372 356,392 324,392L200,392C170,392 150,372 140,336Z"
ELEMENTS = [("fill", SAIL), ("fill", JIB), ("stroke", MAST, 17), ("fill", HULL)]
CX, CY = 266.0, 229.0    # the point that is put in the middle of the icon
LAUNCHER = 0.155         # units of the 108-unit adaptive icon to one unit of the mark (also in ui/look/StartupSplash.kt)
PLAIN = LAUNCHER * 512 / 72    # the same size in the icons that are not adaptive: a launcher shows the middle 72 of the 108 units

def svg_mark(scale, color="#FFFFFF"):
    inner = ""
    for e in ELEMENTS:
        if e[0] == "fill": inner += f'<path d="{e[1]}" fill="{color}"/>'
        else: inner += f'<path d="{e[1]}" fill="none" stroke="{color}" stroke-width="{e[2]}" stroke-linecap="round"/>'
    return f'<g transform="translate(256 256) scale({scale}) translate({-CX} {-CY})">{inner}</g>'

def write_svgs():
    d = ROOT / "packaging/icon"; d.mkdir(exist_ok=True)
    (d / "vela-icon.svg").write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><rect width="512" height="512" rx="128" fill="{RED}"/>{svg_mark(PLAIN)}</svg>\n')
    (d / "vela-icon-round.svg").write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><circle cx="256" cy="256" r="256" fill="{RED}"/>{svg_mark(PLAIN)}</svg>\n')
    (d / "vela-adaptive-foreground.svg").write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">{svg_mark(LAUNCHER * 512 / 108)}</svg>\n')

def render(svg, px, out):
    out.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["magick", "-background", "none", "-density", "600", str(svg), "-resize", f"{px}x{px}", str(out)], check=True)

# ---- Android vectors (108 x 108 viewport; the adaptive safe zone is the middle 66)
import re

def convert(d, k, size):
    c = size / 2
    out = []
    for cmd, args in re.findall(r"([MLCZ])([^MLCZ]*)", d):
        nums = [float(n) for n in re.findall(r"-?\d+\.?\d*", args)]
        pts = [(round(c + (nums[i] - CX) * k, 2), round(c + (nums[i + 1] - CY) * k, 2)) for i in range(0, len(nums), 2)]
        out.append(cmd + " ".join(f"{x},{y}" for x, y in pts))
    return "".join(out)

def vector(size_dp, viewport, k, color, strokes=True):
    head = ('<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{size_dp}dp" android:height="{size_dp}dp" android:viewportWidth="{viewport}" android:viewportHeight="{viewport}">\n')
    body = ""
    for e in ELEMENTS:
        path = convert(e[1], k, viewport)
        if e[0] == "fill": body += f'  <path android:pathData="{path}" android:fillColor="{color}"/>\n'
        elif strokes: body += f'  <path android:pathData="{path}" android:strokeColor="{color}" android:strokeWidth="{round(e[2] * k, 2)}" android:strokeLineCap="round"/>\n'
    return head + body + "</vector>\n"

def background():
    return ('<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            f'  <path android:pathData="M0,0 H108 V108 H0 Z" android:fillColor="#FF{RED[1:]}"/>\n</vector>\n')

if __name__ == "__main__":
    write_svgs()
    (RES / "drawable").mkdir(parents=True, exist_ok=True); (RES / "drawable-v24").mkdir(exist_ok=True)
    (RES / "drawable/ic_launcher_background.xml").write_text(background())
    (RES / "drawable-v24/ic_launcher_foreground.xml").write_text(vector(108, 108, LAUNCHER, "#FFFFFFFF"))
    (RES / "drawable/ic_launcher_monochrome.xml").write_text(vector(108, 108, LAUNCHER, "#FFFFFFFF"))
    (RES / "drawable/ic_stat_vela.xml").write_text(vector(24, 24, 0.062, "#FFFFFFFF"))
    d = ROOT / "packaging/icon"
    render(d / "vela-icon.svg", 1024, d / "vela-icon-1024.png")
    render(d / "vela-icon.svg", 512, d / "vela-icon-512.png")
    shutil.copyfile(d / "vela-icon-1024.png", ROOT / "packaging/linux/vela.png")
    for dens, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        render(d / "vela-icon.svg", px, RES / f"mipmap-{dens}/ic_launcher.png")
        render(d / "vela-icon-round.svg", px, RES / f"mipmap-{dens}/ic_launcher_round.png")
    desk = ROOT / "desktopApp/src/main/resources/icons"
    for px in (256, 128, 64, 48): render(d / "vela-icon.svg", px, desk / f"vela-{px}.png")
    subprocess.run(["magick", str(d / "vela-icon-1024.png"), "-define", "icon:auto-resize=256,128,64,48,32,16", str(d / "vela-icon.ico")], check=True)
    print("wrote the icon sources, launcher vectors, notification mark, mipmaps, desktop icons and the ico")
