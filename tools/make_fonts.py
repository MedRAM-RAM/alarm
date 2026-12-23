#!/usr/bin/env python3
"""Cuts the app's two font families down to what an Arabic alarm clock can show.

    pip install fonttools && python3 tools/make_fonts.py <folder with the originals>

The folder holds IBMPlexSansArabic-{Regular,Medium,SemiBold}.ttf and Inter.ttf (the variable one), both under
the SIL Open Font License (see licenses/). The results are renamed, as that license asks of changed fonts.
"""
import sys
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

SRC = Path(sys.argv[1])
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/font"

ARABIC = (
    set(range(0x20, 0x7F)) | set(range(0x621, 0x63B)) | set(range(0x640, 0x653)) | set(range(0x660, 0x66A)) |
    set(range(0x2018, 0x201E)) | set(range(0x200C, 0x2010)) |
    {0xA0, 0xAB, 0xB7, 0xBB, 0xD7, 0x60C, 0x61B, 0x61F, 0x66A, 0x66B, 0x670, 0x671, 0x67E, 0x686, 0x698, 0x6A4, 0x6A9,
     0x6AF, 0x6CC, 0x2013, 0x2014, 0x2026, 0x2212}
)
ARABIC_FEATURES = ["init", "medi", "fina", "isol", "rlig", "liga", "calt", "ccmp", "mark", "mkmk", "kern", "locl"]
DIGITS = {ord(c) for c in "0123456789:+-=%?×−./ "}


def rename(font, family, style):
    names = font["name"]
    for record in list(names.names):
        if record.nameID in (3, 16, 17, 21, 22, 25) or record.nameID > 255:
            names.removeNames(nameID=record.nameID)
    full = f"{family} {style}"
    for i, value in {1: family, 2: "Regular", 3: full, 4: full, 6: f"{family.replace(' ', '')}-{style}"}.items():
        names.setName(value, i, 3, 1, 0x409)
        names.setName(value, i, 1, 0, 0)


def cut(font, characters, features, name):
    options = subset.Options()
    options.layout_features = features
    options.hinting = False
    options.glyph_names = False
    options.name_IDs = ["*"]
    options.name_languages = ["*"]
    options.drop_tables += ["DSIG", "STAT", "MVAR", "HVAR"]
    subsetter = subset.Subsetter(options)
    subsetter.populate(unicodes=characters)
    subsetter.subset(font)
    font.save(OUT / name)


def tabular_clock(font):
    """Digits of one width and the raised colon, straight in the character map, so no OpenType feature is needed."""
    tabular = {}
    gsub = font["GSUB"].table
    for record in gsub.FeatureList.FeatureRecord:
        if record.FeatureTag == "tnum":
            for index in record.Feature.LookupListIndex:
                for table in gsub.LookupList.Lookup[index].SubTable:
                    tabular.update(getattr(getattr(table, "ExtSubTable", table), "mapping", {}))
    for table in font["cmap"].tables:
        if table.isUnicode():
            for code in range(0x30, 0x3A):
                table.cmap[code] = tabular.get(table.cmap[code], table.cmap[code])
            table.cmap[0x3A] = "colon.case"


for style in ("Regular", "Medium", "SemiBold"):
    font = TTFont(SRC / f"IBMPlexSansArabic-{style}.ttf")
    rename(font, "Fajr Arabic", style)
    cut(font, ARABIC, ARABIC_FEATURES, f"fajr_{style.lower()}.ttf")

for style, weight in (("Light", 300), ("SemiBold", 600)):
    font = TTFont(SRC / "Inter.ttf")
    # The largest optical size: these digits are only used big.
    font = instancer.instantiateVariableFont(font, {a.axisTag: weight if a.axisTag == "wght" else a.maxValue for a in font["fvar"].axes})
    tabular_clock(font)
    rename(font, "Fajr Digits", style)
    cut(font, DIGITS, [], f"clock_{style.lower()}.ttf")
