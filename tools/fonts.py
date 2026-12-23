#!/usr/bin/env python3
"""The fonts of Customize > Font, cut down for the app: four weights (two for the narrow titles), Latin letters, no hinting.

    python3 tools/fonts.py <folder>

<folder> holds the variable fonts from https://github.com/google/fonts (ofl/<name>), saved as archivo.ttf, atkinson.ttf, inter.ttf, literata.ttf,
nunito.ttf and roboto.ttf. Needs the Python package fonttools. Phones before Android 8 cannot read variable fonts, so each weight is a file.
Figtree's files are older and are not made here; the letters kept are the ones Figtree has.
"""
import os
import sys

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "shared", "src", "commonMain", "composeResources", "font")
WEIGHTS = {"regular": 400, "medium": 500, "semibold": 600, "bold": 700}
TITLE_WEIGHTS = {"semibold": 600, "bold": 700}
# Nunito is drawn lighter than the others: each of its weights is taken a step heavier.
NUNITO_WEIGHTS = {"regular": 440, "medium": 560, "semibold": 680, "bold": 800}
# file name -> (source, name inside the font, fixed axes, weights)
FONTS = {
    "roboto": ("roboto", "Roboto", {"wdth": 100}, WEIGHTS),
    "inter": ("inter", "Inter", {"opsz": 16}, WEIGHTS),
    "nunito": ("nunito", "Nunito", {}, NUNITO_WEIGHTS),
    "atkinson": ("atkinson", "Atkinson Hyperlegible Next", {}, WEIGHTS),
    "literata": ("literata", "Literata", {"opsz": 16}, WEIGHTS),
    "archivo_condensed": ("archivo", "Archivo Condensed", {"wdth": 75}, TITLE_WEIGHTS),
}
FEATURES = ["ccmp", "locl", "kern", "mark", "mkmk", "liga", "calt", "tnum", "pnum", "frac", "numr", "dnom", "rvrn", "rlig"]


def main(folder):
    letters = set(TTFont(os.path.join(OUT, "figtree_regular.ttf")).getBestCmap())
    for file, (source, family, axes, weights) in FONTS.items():
        for style, weight in weights.items():
            font = instancer.instantiateVariableFont(TTFont(os.path.join(folder, source + ".ttf")), {**axes, "wght": weight})
            options = subset.Options()
            options.layout_features = FEATURES
            options.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14]
            options.hinting = False
            options.notdef_outline = True
            cut = subset.Subsetter(options)
            cut.populate(unicodes=letters)
            cut.subset(font)
            word = {"semibold": "SemiBold"}.get(style, style.capitalize())
            full, postscript = f"{family} {word}", f"{family.replace(' ', '')}-{word}"
            names = {1: full, 2: "Regular", 3: postscript, 4: full, 6: postscript}
            for record in list(font["name"].names):
                if record.nameID in names:
                    font["name"].setName(names[record.nameID], record.nameID, record.platformID, record.platEncID, record.langID)
            font["OS/2"].usWeightClass = WEIGHTS[style]
            font.save(os.path.join(OUT, f"{file}_{style}.ttf"))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
