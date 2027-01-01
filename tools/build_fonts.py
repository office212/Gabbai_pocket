#!/usr/bin/env python3
"""Subsets Google Fonts sources (argv[1]) into app/src/main/res/font (argv[2]).
Keeps Hebrew, Latin and Latin-1/Extended-A, punctuation, currency signs and arrows. All fonts are SIL OFL 1.1."""
import sys
from pathlib import Path
from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

src, out = Path(sys.argv[1]), Path(sys.argv[2])
U = [*range(0x20, 0x7F), *range(0xA0, 0x180), *range(0x591, 0x5F5), *range(0x2010, 0x2028), 0x2030, 0x2032, 0x2033,
     0x20A4, 0x20AA, 0x20AC, 0x20BD, 0x2116, 0x2122, 0x2190, 0x2192, 0x2212, 0x200E, 0x200F, *range(0xFB1D, 0xFB50)]
LATIN = [u for u in U if not 0x591 <= u <= 0x5F4 and not 0xFB1D <= u < 0xFB50]
JOBS = {"heebo": ("heebo", U, (400, 800)), "frank_ruhl_libre": ("frank", U, (400, 800)), "rubik": ("rubik", U, (400, 800)),
        "assistant": ("assistant", U, (400, 800)), "david_libre_regular": ("david_r", U, None),
        "david_libre_bold": ("david_b", U, None), "suez_one": ("suez", U, None),
        "cormorant_garamond": ("cormorant", LATIN, (400, 700))}
for name, (s, uni, wght) in JOBS.items():
    f = TTFont(src / f"{s}.ttf")
    o = subset.Options(); o.layout_features = ["kern", "mark", "mkmk", "ccmp", "liga", "tnum", "lnum", "locl", "rlig"]; o.hinting = False
    o.name_IDs = ["*"]; o.notdef_outline = True
    sb = subset.Subsetter(o); sb.populate(unicodes=uni); sb.subset(f)
    if wght: f = instancer.instantiateVariableFont(f, {"wght": wght})
    p = out / f"{name}.ttf"; f.save(p); c = TTFont(p).getBestCmap()
    print(name, p.stat().st_size, "hebrew letters:", sum(0x5D0 <= k <= 0x5EA for k in c), "shekel:", 0x20AA in c)
