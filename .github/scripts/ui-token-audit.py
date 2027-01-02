#!/usr/bin/env python3
"""Static audit of the shared design tokens.

Runs without Gradle/Android SDK, so it can gate token changes in environments where the
Kotlin toolchain is unavailable (see docs/ui-review.md R1 and Appendix E).

Checks:
  1. AppSpacing values match the agreed scale (B01 / R11).
  2. Body and label type tiers stay separated and survive the 4-tone scale (B02 / R2).
  3. Feedback tints and the answered-choice border match B03 / R5.
  4. Theme radii stay inside the shared band and stay monotonic (B14 / R4).
  5. Page gutters match B01.
  6. English and Arabic string tables stay at parity.
  7. Raw dp literals outside the theme package never grow past the recorded baseline (B32).

Exit code 1 on any failure so CI and local runs can gate on it.

Usage: python3 .github/scripts/ui-token-audit.py [--repo-root PATH]
"""

from __future__ import annotations

import argparse
import re
import pathlib
import re
import sys

# --- Expected values --------------------------------------------------------------
EXPECTED_SPACING = {
    "section": 10,
    "card": 10,
    "denseCard": 8,
    "content": 6,
    "cardVertical": 8,
    "denseCardVertical": 6,
    "pageSection": 12,
}
EXPECTED_PAGE_PADDING = 12
EXPECTED_TINTS = {
    "correctChoiceTint": 0.16,
    "incorrectChoiceTint": 0.14,
    "selectedChoiceTint": 0.12,
}
# Answer tints are calibrated: NativeContrastTest asserts the resulting fill keeps
# an Oklab distance of >= 0.02 from the question card, and nothing below .12 clears it.
ACCEPTED_TINTS = {key: {value} for key, value in EXPECTED_TINTS.items()}
ANSWER_FEEDBACK_BORDER_DP = 2
RADIUS_BANDS = [8, 10, 12, 20, 20]  # extraSmall, small, medium, large, extraLarge
MIN_BODY_TIER_GAP = 2  # bodyLarge - bodyMedium, bodyMedium - bodySmall
# Literals outside the token home (ui/theme/* plus AppUiPrimitives.kt). B32 lowers this; it must
# never grow. 61 measured on the C1 baseline commit.
RAW_DP_BASELINE = 61

THEME = "app/src/shared/java/com/mukhtabir/android/ui/theme/Theme.kt"
SHAPES = "app/src/shared/java/com/mukhtabir/android/ui/theme/ThemeShapes.kt"
PRIMITIVES = "app/src/shared/java/com/mukhtabir/android/ui/components/AppUiPrimitives.kt"
STRINGS_EN = "app/src/shared/res/values/strings.xml"
STRINGS_AR = "app/src/shared/res/values-ar/strings.xml"

failures: list[str] = []
checks: list[tuple[str, bool, str]] = []


def record(name: str, ok: bool, detail: str) -> None:
    checks.append((name, ok, detail))
    if not ok:
        failures.append(f"{name}: {detail}")


def read(root: pathlib.Path, rel: str) -> str:
    path = root / rel
    if not path.is_file():
        record(rel, False, "file not found")
        return ""
    return path.read_text(encoding="utf-8")


def check_spacing(theme: str) -> None:
    block = re.search(r"data class AppSpacing\((.*?)\n\)", theme, re.S)
    if not block:
        record("spacing", False, "AppSpacing declaration not found")
        return
    found = {
        m.group(1): int(m.group(2))
        for m in re.finditer(r"val (\w+):[^=]+=\s*(\d+)\.dp", block.group(1))
    }
    for key, expected in EXPECTED_SPACING.items():
        actual = found.get(key)
        record(f"spacing.{key}", actual == expected, f"expected {expected}.dp, found {actual}")


def check_typography(theme: str) -> None:
    sizes: dict[str, int] = {}
    for role in ("bodyLarge", "bodyMedium", "bodySmall", "labelMedium", "labelSmall"):
        match = re.search(
            rf"{role} = original\.{role}\.copy\([^)]*?fontSize = (\d+)\.sp", theme
        )
        if match:
            sizes[role] = int(match.group(1))
        else:
            record(f"type.{role}", False, "size not found in base Typography")
    if "bodySmall" in sizes and "labelSmall" in sizes:
        record(
            "type.bodySmall_vs_labelSmall",
            sizes["bodySmall"] != sizes["labelSmall"],
            f"bodySmall {sizes['bodySmall']}sp vs labelSmall {sizes['labelSmall']}sp",
        )
    if {"bodyLarge", "bodyMedium", "bodySmall"} <= sizes.keys():
        gaps = (
            sizes["bodyLarge"] - sizes["bodyMedium"],
            sizes["bodyMedium"] - sizes["bodySmall"],
        )
        record(
            "type.body_tier_separation",
            all(gap >= MIN_BODY_TIER_GAP for gap in gaps),
            f"body tiers {sizes['bodyLarge']}/{sizes['bodyMedium']}/{sizes['bodySmall']} "
            f"have gaps {gaps}; need >= {MIN_BODY_TIER_GAP}sp",
        )


def check_tints(primitives: str) -> None:
    found = {
        m.group(1): float(m.group(2))
        for m in re.finditer(r"const val (\w+) = (\.?\d*\.?\d+)f", primitives)
    }
    for key, accepted in ACCEPTED_TINTS.items():
        actual = found.get(key)
        ok = actual is not None and any(abs(actual - a) < 1e-6 for a in accepted)
        target = " or ".join(f"{a:g}" for a in sorted(accepted))
        record(f"tint.{key}", ok, f"expected one of {target}, found {actual}")


def check_answer_border(primitives: str) -> None:
    match = re.search(r"val answerFeedbackBorderWidth = (\d+)\.dp", primitives)
    actual = int(match.group(1)) if match else None
    record(
        "answerBorder",
        actual == ANSWER_FEEDBACK_BORDER_DP,
        f"expected {ANSWER_FEEDBACK_BORDER_DP}.dp on answered choices, found {actual}",
    )


def check_page_padding(primitives: str) -> None:
    match = re.search(r"val pagePadding = (\d+)\.dp", primitives)
    actual = int(match.group(1)) if match else None
    record(
        "pagePadding",
        actual == EXPECTED_PAGE_PADDING,
        f"expected {EXPECTED_PAGE_PADDING}.dp, found {actual}",
    )


def check_radii(shapes: str) -> None:
    rows = re.findall(r"ThemePreference\.[\w, ]+ -> listOf\(([\d,\s]+)\)", shapes)
    if not rows:
        record("radii", False, "no theme radius rows parsed")
        return
    offenders: list[str] = []
    for raw in rows:
        values = [int(v) for v in raw.replace(" ", "").split(",")]
        if len(values) != len(RADIUS_BANDS):
            offenders.append(f"{values} has {len(values)} roles")
            continue
        for role, (value, cap) in enumerate(zip(values, RADIUS_BANDS)):
            if value > cap:
                offenders.append(f"role {role} = {value}dp > {cap}dp in {values}")
        if values != sorted(values):
            offenders.append(f"{values} is not monotonic")
    record(
        "radii.band",
        not offenders,
        "; ".join(offenders) if offenders else f"{len(rows)} theme rows inside band",
    )


def check_strings(root: pathlib.Path) -> None:
    def names(rel: str) -> set[str]:
        text = read(root, rel)
        return {
            m.group(1)
            for m in re.finditer(r'<string name="([^"]+)"(?![^>]*translatable="false")', text)
        }

    en, ar = names(STRINGS_EN), names(STRINGS_AR)
    missing_ar = sorted(en - ar)
    orphan_ar = sorted(ar - en)
    record(
        "strings.parity",
        not missing_ar and not orphan_ar,
        f"missing in ar: {missing_ar or 'none'}; not in en: {orphan_ar or 'none'}",
    )


def raw_dp_count(root: pathlib.Path) -> int:
    total = 0
    for path in (root / "app/src").rglob("*.kt"):
        # The token home is allowed to declare raw dp values.
        if path.parent.name == "theme" or path.name == "AppUiPrimitives.kt":
            continue
        total += len(re.findall(r"\b\d+\.dp\b", path.read_text(encoding="utf-8")))
    return total


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo-root", default=None)
    args = parser.parse_args()
    root = (
        pathlib.Path(args.repo_root).resolve()
        if args.repo_root
        else pathlib.Path(__file__).resolve().parents[2]
    )

    theme = read(root, THEME)
    primitives = read(root, PRIMITIVES)
    shapes = read(root, SHAPES)

    check_spacing(theme)
    check_typography(theme)
    check_tints(primitives)
    check_answer_border(primitives)
    check_page_padding(primitives)
    check_radii(shapes)
    check_strings(root)

    # C3: the one raised surface a screen may show. Equal to the existing raised value, so
    # adopting AppPanel does not change any screen's elevation.
    m = re.search(r"val panelElevation = ([0-9.]+)\.dp", primitives)
    record(
        "elevation.panel",
        bool(m) and float(m.group(1)) == 2.0,
        f"panelElevation expected 2.dp, found {m.group(1) if m else 'missing'}",
    )

    literals = raw_dp_count(root)
    record(
        "raw_dp.budget",
        literals <= RAW_DP_BASELINE,
        f"{literals} literals outside ui/theme (baseline {RAW_DP_BASELINE}); "
        f"move new ones into AppLayoutTokens",
    )

    width = max(len(name) for name, _, _ in checks)
    for name, ok, detail in checks:
        mark = "PASS" if ok else "FAIL"
        print(f"[{mark}] {name.ljust(width)}  {detail}")

    print()
    if failures:
        print(f"{len(failures)} token check(s) failed.")
        return 1
    print(f"All {len(checks)} token checks passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
