#!/usr/bin/env python3
"""Nearest surviving palette for each legacy theme, in Oklab.

    python3 tools/audit/palette_nearest.py

This reproduces the measurement in docs/ui-review.md M.2. **The result was rejected.** It is
kept because the rejection is the useful part: nearest-colour puts Material You Light, a soft
lavender, on CONTRAST, the high-contrast blue, and INK, a near-monochrome olive, on CONTRAST
too. The five survivors are not a covering set, so "nearest" is mostly noise -- the spread is
only 0.04 to 0.18 and RUBY -> AMBER beats LIGHT by 0.003.

The shipped mapping is an intent table in `:shared` (`ThemeConsolidation`), pinned by
`symbol-check.py` (`theme.coverage`, `theme.targets`, `theme.doc-parity`). Run this only if
you want to re-check that judgement, or if the palettes change.

Distance is plain Euclidean over Oklab of three roles (primary, background, surface) for each
palette. Do not "improve" it with linear-light RGB or a perceptual delta on a single role:
both were tried and both produce different wrong answers rather than better ones.
"""

import math
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
THEME_DIR = ROOT / "app/src/shared/java/com/mukhtabir/android/ui/theme"
PREFERENCE_COLORS = THEME_DIR / "PreferenceColors.kt"
SUGGESTED_COLORS = THEME_DIR / "SuggestedColors.kt"
THEME = THEME_DIR / "Theme.kt"

SURVIVORS = ["LIGHT", "DARK", "CONTRAST", "AMBER", "MIDNIGHT"]


def srgb_to_linear(c):
    c /= 255.0
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def oklab(hex8):
    r, g, b = (srgb_to_linear(int(hex8[i:i + 2], 16)) for i in (2, 4, 6))
    l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
    m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
    s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b
    l_, m_, s_ = (math.copysign(abs(v) ** (1 / 3), v) for v in (l, m, s))
    return (0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_,
            1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_,
            0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_)


def roles(body):
    found = dict(re.findall(
        r"(primary|background|surface)[ \t]*=[ \t]*(?:Color\()?0x([0-9A-Fa-f]{8})", body))
    return found if len(found) == 3 else None


def collect():
    palettes = {}
    for path in (PREFERENCE_COLORS, SUGGESTED_COLORS):
        text = path.read_text(encoding="utf-8")
        # Slice from each `ThemePreference.X ->` to the next one. A non-greedy match to the
        # first `)\n` cuts into the neighbouring scheme, because a scheme body contains
        # Color(...) calls: that mis-read made MATERIAL_YOU_LIGHT parse as another theme.
        for block in re.split(r"(?=ThemePreference\.[A-Z_]+)", text):
            m = re.match(
                r"ThemePreference\.([A-Z_]+)[ \t]*->[ \t]*"
                r"(?:base\.copy|lightColorScheme|darkColorScheme)", block)
            if not m:
                continue
            found = roles(block)
            if found:
                palettes[m.group(1)] = found
    # LIGHT and DARK are the base schemes in Theme.kt, not entries in the preference tables.
    theme_text = THEME.read_text(encoding="utf-8")
    for name, ctor in (("LIGHT", "lightColorScheme"), ("DARK", "darkColorScheme")):
        # the scheme body contains Colour(...) calls, so stop at the closing paren that
        # starts a line rather than at the first one
        m = re.search(ctor + r"\((.*?)\n\)", theme_text, re.S)
        if m:
            found = roles(m.group(1))
            if found:
                palettes[name] = found
    return palettes


def vector(palette):
    v = []
    for role in ("primary", "background", "surface"):
        v += oklab(palette[role])
    return v


def distance(a, b):
    return math.sqrt(sum((x - y) ** 2 for x, y in zip(a, b)))


def main():
    palettes = collect()
    missing = [s for s in SURVIVORS if s not in palettes]
    if missing:
        print(f"could not parse survivors: {missing}", file=sys.stderr)
        return 1

    rows = []
    for name, palette in sorted(palettes.items()):
        if name in SURVIVORS:
            continue
        v = vector(palette)
        ranked = sorted((distance(v, vector(palettes[s])), s) for s in SURVIVORS)
        rows.append((name, ranked[0][1], ranked[0][0], ranked[1][1], ranked[1][0]))

    print(f"{'legacy':20} {'nearest':10} {'dE':>6}   {'runner-up':10} {'dE':>6}")
    for name, best, best_d, second, second_d in sorted(rows, key=lambda r: -r[2]):
        print(f"{name:20} {best:10} {best_d:6.3f}   {second:10} {second_d:6.3f}")
    print("\nRejected as a mapping: see docs/ui-review.md M.2 and `ThemeConsolidation`.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
