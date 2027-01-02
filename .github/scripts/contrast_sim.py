#!/usr/bin/env python3
"""Simulate the app's colour pipeline to check answered-choice contrast.

Parses palettes out of the Kotlin sources (no hand transcription), then replays
MukhtabirTheme -> componentColors -> readingSurfaces -> contrastInk -> answer tint
for every theme x light/dark, and reports the WCAG ratios that the answer-choice
fills and borders actually achieve.

Purpose: answer the question "is raising correctChoiceTint to .16 safe?" without a
Kotlin toolchain. Compose lerp is modelled in three colour spaces, because the
Compose version in use (BOM 2023.10.01) may interpolate in Oklab or sRGB; a
conclusion that holds under all three does not depend on that detail.

Usage: python3 .github/scripts/contrast_sim.py [--tint 0.16]
"""
from __future__ import annotations

import argparse
import colorsys
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
THEME = ROOT / "app/src/shared/java/com/mukhtabir/android/ui/theme"
PREFS = ROOT / "app/src/shared/java/com/mukhtabir/android/core/AppPreferences.kt"

# ---------------------------------------------------------------- colour maths

RGB = tuple[float, float, float]


def parse_color(token: str) -> RGB:
    token = token.strip()
    if token in ("Color.White", "Color(0xFFFFFFFF)"):
        return (1.0, 1.0, 1.0)
    if token == "Color.Black":
        return (0.0, 0.0, 0.0)
    m = re.search(r"0x([0-9A-Fa-f]{8})", token)
    if not m:
        raise ValueError(f"unparsed colour: {token}")
    v = int(m.group(1), 16)
    return (((v >> 16) & 0xFF) / 255, ((v >> 8) & 0xFF) / 255, (v & 0xFF) / 255)


def _linearise(c: float) -> float:
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def _delinearise(c: float) -> float:
    c = min(max(c, 0.0), 1.0)
    return c * 12.92 if c <= 0.0031308 else 1.055 * (c ** (1 / 2.4)) - 0.055


def luminance(c: RGB) -> float:
    r, g, b = (_linearise(x) for x in c)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast(a: RGB, b: RGB) -> float:
    la, lb = luminance(a), luminance(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)


def _oklab(c: RGB) -> tuple[float, float, float]:
    r, g, b = (_linearise(x) for x in c)
    l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
    m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
    s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b
    l_, m_, s_ = (x ** (1 / 3) if x >= 0 else -((-x) ** (1 / 3)) for x in (l, m, s))
    return (
        0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_,
        1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_,
        0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_,
    )


def _oklab_inverse(lab: tuple[float, float, float]) -> RGB:
    L, a, b = lab
    l_ = L + 0.3963377774 * a + 0.2158037573 * b
    m_ = L - 0.1055613458 * a - 0.0638541728 * b
    s_ = L - 0.0894841775 * a - 1.2914855480 * b
    l, m, s = l_ ** 3, m_ ** 3, s_ ** 3
    r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
    g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
    bb = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    return (_delinearise(r), _delinearise(g), _delinearise(bb))


def lerp_srgb(a: RGB, b: RGB, t: float) -> RGB:
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def lerp_linear(a: RGB, b: RGB, t: float) -> RGB:
    la = [_linearise(x) for x in a]
    lb = [_linearise(x) for x in b]
    return tuple(_delinearise(la[i] + (lb[i] - la[i]) * t) for i in range(3))


def lerp_oklab(a: RGB, b: RGB, t: float) -> RGB:
    ka, kb = _oklab(a), _oklab(b)
    return _oklab_inverse(tuple(ka[i] + (kb[i] - ka[i]) * t for i in range(3)))


# Compose lerps colours in Oklab (see ColorKt.lerp); sRGB is kept as the conservative
# bracket and linear-RGB is reported for information only, since nothing lerps that way.
MODES = {"srgb": lerp_srgb, "linear": lerp_linear, "oklab": lerp_oklab}
AUTHORITATIVE = ("srgb", "oklab")


def blend_argb(a: RGB, b: RGB, t: float) -> RGB:
    """ColorUtils.blendARGB — plain sRGB channel mix, independent of Compose lerp."""
    return lerp_srgb(a, b, t)


def contrast_ink(seed: RGB, surfaces: list[RGB], minimum: float) -> RGB:
    if all(contrast(seed, s) >= minimum for s in surfaces):
        return seed
    black, white = (0.0, 0.0, 0.0), (1.0, 1.0, 1.0)
    target = max((black, white), key=lambda ink: min(contrast(ink, s) for s in surfaces))
    for step in range(1, 101):
        cand = blend_argb(seed, target, step / 100)
        if all(contrast(cand, s) >= minimum for s in surfaces):
            return cand
    return target


def oklab_distance(a: RGB, b: RGB) -> float:
    """Perceptual separation, matching NativeContrastTest's Oklab assertion."""
    ka, kb = _oklab(a), _oklab(b)
    return sum((ka[i] - kb[i]) ** 2 for i in range(3)) ** 0.5


def saturate(c: RGB, bump: float = 0.20) -> RGB:
    h, s, v = colorsys.rgb_to_hsv(*c)
    return colorsys.hsv_to_rgb(h, min(s + bump, 1.0), v)


# ------------------------------------------------------------------- parsing

def parse_scheme_block(text: str, start_marker: str) -> dict[str, RGB]:
    i = text.index(start_marker)
    depth, j = 0, text.index("(", i)
    for k in range(j, len(text)):
        if text[k] == "(":
            depth += 1
        elif text[k] == ")":
            depth -= 1
            if depth == 0:
                body = text[j + 1:k]
                break
    roles: dict[str, RGB] = {}
    for m in re.finditer(r"(\w+)\s*=\s*(Color\(0x[0-9A-Fa-f]{8}\)|Color\.White|Color\.Black)", body):
        roles[m.group(1)] = parse_color(m.group(2))
    return roles


def parse_theme_overrides(text: str) -> dict[str, dict[str, RGB]]:
    """PreferenceColors.kt: ThemePreference.X -> base.copy(role = Color(..))"""
    out: dict[str, dict[str, RGB]] = {}
    for m in re.finditer(r"ThemePreference\.(\w+)\s*->\s*base\.copy\(([^\n]+)\)", text):
        roles: dict[str, RGB] = {}
        for r in re.finditer(r"(\w+)\s*=\s*(Color\(0x[0-9A-Fa-f]{8}\)|Color\.White)", m.group(2)):
            roles[r.group(1)] = parse_color(r.group(2))
        out[m.group(1)] = roles
    return out


def parse_suggested(text: str) -> dict[str, dict[str, RGB]]:
    """SuggestedColors.kt: ThemePreference.X -> light|darkColorScheme(...)"""
    out: dict[str, dict[str, RGB]] = {}
    for m in re.finditer(r"ThemePreference\.(\w+)\s*->\s*(?:light|dark)ColorScheme\(", text):
        name = m.group(1)
        rest = text[m.end():]
        # re-parse the balanced parens from this point
        depth, body_start = 1, 0
        for k, ch in enumerate(rest):
            if ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
                if depth == 0:
                    body = rest[:k]
                    break
        roles: dict[str, RGB] = {}
        for r in re.finditer(r"(\w+)\s*=\s*(Color\(0x[0-9A-Fa-f]{8}\)|Color\.White)", body):
            roles[r.group(1)] = parse_color(r.group(2))
        out[name] = roles
    return out


def load() -> tuple[dict, dict, dict, dict, list[str], set[str]]:
    theme_txt = (THEME / "Theme.kt").read_text(encoding="utf-8")
    light = parse_scheme_block(theme_txt, "private val LightColors = lightColorScheme(")
    dark = parse_scheme_block(theme_txt, "private val DarkColors = darkColorScheme(")
    overrides = parse_theme_overrides((THEME / "PreferenceColors.kt").read_text(encoding="utf-8"))
    suggested = parse_suggested((THEME / "SuggestedColors.kt").read_text(encoding="utf-8"))
    prefs = PREFS.read_text(encoding="utf-8")
    enum = re.search(r"enum class ThemePreference \{([^}]+)\}", prefs).group(1)
    themes = [t.strip() for t in enum.split(",") if t.strip()]
    dark_set = set(re.search(r"DARK_THEMES = setOf\(([^)]+)\)", prefs).group(1).replace(
        "ThemePreference.", "").replace(" ", "").split(","))
    return light, dark, overrides, suggested, themes, dark_set


# ------------------------------------------------------------------ pipeline

def resolve(theme: str, system_dark: bool, light, dark, overrides, suggested, dark_set) -> dict[str, RGB]:
    is_dark = system_dark if theme == "SYSTEM" else theme in dark_set
    scheme = dict(dark if is_dark else light)
    if theme in overrides:
        scheme.update(overrides[theme])
    elif theme in suggested:
        base = dict(dark if is_dark else light)
        base.update(suggested[theme])
        scheme = base
    lerp = lerp_oklab  # replaced per-run by the caller via closure below
    return scheme


def reading_surfaces(scheme: dict[str, RGB], lerp) -> dict[str, RGB]:
    is_light = luminance(scheme["background"]) > luminance(scheme["onBackground"])
    dest = scheme["surface"] if is_light else scheme["onBackground"]
    question = lerp(scheme["background"], dest, 0.11)
    choice = lerp(scheme["background"], dest, 0.055)
    border_seed = lerp(scheme["background"], scheme["outline"], 0.45)
    border = contrast_ink(border_seed, [question, choice], 3.0)
    return {"question": question, "choice": choice, "border": border}


def pipeline(theme, system_dark, light, dark, overrides, suggested, dark_set, lerp,
             tint_correct, tint_wrong, tint_selected, keep_alpha=True):
    scheme = resolve(theme, system_dark, light, dark, overrides, suggested, dark_set)
    # componentColors
    scheme = dict(scheme)
    scheme["primaryContainer"] = lerp(scheme["surface"], scheme["primary"], 0.14)
    scheme["secondaryContainer"] = lerp(scheme["surface"], scheme["primary"], 0.09)
    scheme["tertiaryContainer"] = lerp(scheme["surface"], scheme["tertiary"], 0.12)
    scheme["outlineVariant"] = lerp(scheme["surface"], scheme["outline"], 0.30)

    reader = reading_surfaces(scheme, lerp)
    text_surfaces = [scheme[k] for k in
                     ("background", "surface", "surfaceVariant",
                      "primaryContainer", "secondaryContainer", "tertiaryContainer")]
    text_surfaces += [reader["question"], reader["choice"]]

    error = contrast_ink(scheme["error"], text_surfaces + [scheme["errorContainer"]], 4.5)
    is_dark = system_dark if theme == "SYSTEM" else theme in dark_set
    if theme == "WEATHER":
        seed = parse_color("0xFFB6F2CD")
    elif is_dark:
        seed = parse_color("0xFF6BB98D")
    else:
        seed = parse_color("0xFF064126")
    success = contrast_ink(seed, text_surfaces, 4.5)

    fills = {
        "correct": lerp(reader["choice"], success, tint_correct),
        "incorrect": lerp(reader["choice"], error, tint_wrong),
        "selected": lerp(reader["choice"], scheme["primary"], tint_selected),
    }
    borders = {"correct": saturate(success), "incorrect": saturate(error)}
    return {
        "onSurface": scheme["onSurface"],
        "question": reader["question"],
        "choice": reader["choice"],
        "fills": fills,
        "borders": borders,
    }


def run(tint_correct: float, tint_wrong: float, tint_selected: float, verbose: bool) -> int:
    light, dark, overrides, suggested, themes, dark_set = load()
    failures: list[str] = []
    worst = {"text": (99.0, ""), "border": (99.0, ""), "adj": (99.0, "")}
    per_mode = {}
    for mode, lerp in MODES.items():
        mode_fail = 0
        mode_worst = {"text": 99.0, "border": 99.0, "adj": 99.0}
        for theme in themes:
            for sys_dark in (False, True):
                r = pipeline(theme, sys_dark, light, dark, overrides, suggested, dark_set,
                             lerp, tint_correct, tint_wrong, tint_selected)
                ctx = f"{theme} dark={sys_dark}"
                for state, fill in r["fills"].items():
                    t = contrast(r["onSurface"], fill)
                    d = oklab_distance(fill, r["question"])
                    mode_worst["text"] = min(mode_worst["text"], t)
                    mode_worst["adj"] = min(mode_worst["adj"], d)
                    if t < 4.5:
                        mode_fail += 1
                        if mode == "oklab":
                            failures.append(f"text {ctx} {state} {t:.2f} < 4.5")
                    if d < 0.02:
                        mode_fail += 1
                        if mode == "oklab":
                            failures.append(f"separation {ctx} {state} dE={d:.4f} < 0.02")
                for state, border in r["borders"].items():
                    b = contrast(border, r["fills"][state])
                    mode_worst["border"] = min(mode_worst["border"], b)
                    if b < 3.0:
                        mode_fail += 1
                        if mode == "oklab":
                            failures.append(f"border {ctx} {state} {b:.2f} < 3.0")
        per_mode[mode] = (mode_fail, mode_worst)
        note = "" if mode in AUTHORITATIVE else "  (informational — nothing lerps in linear RGB)"
        if verbose or mode == "oklab":
            print(f"  {mode:6} failures={mode_fail:3}  worst text={mode_worst['text']:.2f} "
                  f"border={mode_worst['border']:.2f} dE={mode_worst['adj']:.4f}{note}")
    print()
    for f in failures:
        print("  FAIL", f)
    ok = all(per_mode[m][0] == 0 for m in AUTHORITATIVE)
    print()
    print(f"tints correct={tint_correct} incorrect={tint_wrong} selected={tint_selected}")
    print("RESULT:", "sRGB and Oklab both pass" if ok else "FAILURES in sRGB or Oklab (see above)")
    return 0 if ok else 1


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--correct", type=float, default=0.16)
    ap.add_argument("--incorrect", type=float, default=0.14)
    ap.add_argument("--selected", type=float, default=0.12)
    ap.add_argument("--verbose", action="store_true")
    a = ap.parse_args()
    sys.exit(run(a.correct, a.incorrect, a.selected, a.verbose))
