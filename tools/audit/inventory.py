#!/usr/bin/env python3
"""Static inventory of the UI kit, used throughout the UI review.

Runs with the standard library only, from the repository root:

    python3 tools/audit/inventory.py            # summary
    python3 tools/audit/inventory.py --dead     # also list every unreachable item

Why this exists separately from `.github/scripts/symbol-check.py`: the gate is written to
fail a build, so it asserts specific baselines and stops at the first useful answer. This
script never fails; it prints the numbers so a human can see what moved. When a number
here changes, update the matching baseline in the gate.

Every count uses the three call forms that exist in this repository:
  - `Name(`      ordinary call
  - `Name {`     trailing lambda (a Compose component with only a content lambda)
  - `pkg.Name(`  fully qualified, which AppNavGraph uses for several screens
A scan that handles only the first form reports live code as dead. That mistake was made
three times while writing these checks; see tools/notes/gate-lessons.md.
"""

import argparse
import collections
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP_SOURCES = ("app/src/main/java", "app/src/shared/java", "app/src/demo/java")
TEST_SOURCES = ("app/src/test/java", "app/src/androidTest/java")
KIT = "app/src/shared/java/com/mukhtabir/android/ui/components"
CALL_PREFIX = r"(?<![A-Za-z0-9_])(?:[A-Za-z0-9_.]+[ \t]*\.)?[ \t]*"
# `.format` is avoided on purpose: the trailing `[({]` contains a brace, which makes every
# format call raise ValueError. String concatenation is the boring fix.
CALL_SUFFIX = r"[ \t]*[({]"


def read_sources(dirs):
    out = []
    for d in dirs:
        base = ROOT / d
        if not base.exists():
            continue
        for f in sorted(base.rglob("*.kt")):
            out.append((f, f.read_text(encoding="utf-8", errors="replace")))
    return out


def is_declaration_or_import(text, pos):
    """True when the token at `pos` is a declared name or an import, not a call.

    Positional rather than line-based: `fun Fancy() { TextButton { } }` is one line, and
    skipping whole lines hides the call.
    """
    line_start = text.rfind("\n", 0, pos) + 1
    prefix = text[line_start:pos]
    return prefix.strip().startswith("import") or re.search(r"\bfun[ \t]+$", prefix) is not None


def call_sites(name, corpus):
    pattern = CALL_PREFIX + re.escape(name) + CALL_SUFFIX
    hits = []
    for f, t in corpus:
        for m in re.finditer(pattern, t):
            if not is_declaration_or_import(t, m.start()):
                hits.append((f, t[: m.start()].count("\n") + 1))
    return hits


def definitions(pattern, corpus, path_filter=None):
    found = collections.defaultdict(set)
    for f, t in corpus:
        if path_filter and path_filter not in str(f):
            continue
        for m in re.finditer(pattern, t, re.M):
            found[m.group(1)].add(f.name)
    return found


def component_section(app, verbose):
    defs = definitions(r"^fun ([A-Z][A-Za-z0-9_]*)[ \t]*[({]", app, KIT)
    dead = [n for n in sorted(defs) if not call_sites(n, app)]
    print(f"public composables in ui/components : {len(defs)}")
    print(f"  dead (no call site anywhere)      : {len(dead)}")
    if verbose and dead:
        for n in dead:
            print(f"      {n}")
    return dead


def screen_section(app, tests, verbose):
    defs = definitions(r"^fun ([A-Z][A-Za-z0-9_]*(?:Route|Screen))[ \t]*[({]", app, "/ui/")
    unreachable, test_only = [], []
    for name in sorted(defs):
        if not call_sites(name, app):
            if call_sites(name, tests):
                test_only.append(name)
            else:
                unreachable.append(name)
    print(f"public *Route/*Screen composables   : {len(defs)}")
    print(f"  unreachable                       : {len(unreachable)}")
    print(f"  test-only reachability            : {len(test_only)}")
    if verbose:
        for n in unreachable + test_only:
            print(f"      {n}")
    return unreachable + test_only


def button_section(app):
    kit_files = {"AppButtons.kt", "AppUiPrimitives.kt"}
    kit = ROOT / KIT
    primitives = sorted({
        m for f in kit.glob("*.kt") if f.name in kit_files
        for m in re.findall(r"^fun (App\w*Button\w*)[ \t]*\(", f.read_text(encoding="utf-8"), re.M)
    })
    dead = [n for n in primitives if not call_sites(n, app)]
    raw = ("Button", "TextButton", "OutlinedButton", "FilledTonalButton", "ElevatedButton",
           "IconButton", "FilledTonalIconButton", "OutlinedIconButton", "FloatingActionButton")
    leaks = []
    for f, t in app:
        for name in raw:
            for m in re.finditer(r"(?<![A-Za-z0-9_])(?:[A-Za-z0-9_.]+[ \t]*\.)?"
                                 + name + r"[ \t]*[({]", t):
                if f.name not in kit_files and not is_declaration_or_import(t, m.start()):
                    leaks.append(f"{f.name}:{t[:m.start()].count(chr(10)) + 1} {name}(")
    bespoke = collections.Counter()
    for f, t in app:
        for m in re.finditer(r"(?<![A-Za-z0-9_])([A-Z][A-Za-z]*Button)[ \t]*[({]", t):
            if is_declaration_or_import(t, m.start()):
                continue
            n = m.group(1)
            if n.startswith("App") or n in raw or n == "RadioButton":
                continue
            bespoke[n] += 1
    print(f"kit button primitives               : {len(primitives)} (dead: {dead or 'none'})")
    print(f"raw Material button call sites      : {len(leaks)}")
    print(f"bespoke *Button composables         : {dict(bespoke) or 'none'}")
    return leaks, dead, bespoke


def raw_dp_section():
    total, per_file = 0, collections.Counter()
    for d in ("app/src",):
        for f in (ROOT / d).rglob("*.kt"):
            if f.parent.name == "theme" or f.name == "AppUiPrimitives.kt":
                continue
            n = len(re.findall(r"\b\d+\.dp\b", f.read_text(encoding="utf-8", errors="replace")))
            if n:
                total += n
                per_file[str(f.relative_to(ROOT))] = n
    print(f"raw .dp literals outside token home : {total}")
    for f, n in per_file.most_common(5):
        print(f"      {n:3}  {f}")
    return total


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dead", action="store_true", help="list every unreachable item")
    args = ap.parse_args()

    app = read_sources(APP_SOURCES)
    tests = read_sources(TEST_SOURCES)
    print(f"sources scanned: {len(app)} app files, {len(tests)} test files\n")

    component_section(app, args.dead)
    screen_section(app, tests, args.dead)
    button_section(app)
    raw_dp_section()
    return 0


if __name__ == "__main__":
    sys.exit(main())
