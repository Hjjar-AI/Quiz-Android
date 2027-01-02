#!/usr/bin/env python3
"""Resolve Kotlin symbols that a compiler would catch, without a compiler.

This repository is edited in environments where Gradle cannot run, so the cheapest
class of mistake — a renamed or mistyped symbol — otherwise survives until someone
builds. The checker resolves:

  * `R.string.x` / `R.plurals.x` / `R.array.x`  -> res/values/*.xml (and values-ar)
  * `AppControlTokens.x`, `AppLayoutTokens.x`, `AppIconSize.x`, `AppAdaptiveTokens.x`
  * `AppTheme.spacing.x`, `AppShapes.x`, `AppBorders.x`, `AppSurfaces.x`
  * `MoreSection.X`, `ThemePreference.X`, `ChoiceVisualState.X`
  * top-level functions/vals referenced across files in the theme package

It is deliberately narrower than the compiler: it does not type-check, and it only
knows the declarations it is told about. A pass means "these names exist", not
"this compiles".

Usage: python3 .github/scripts/symbol-check.py [--verbose]
Exit code 1 on any unresolved reference.
"""
from __future__ import annotations

import argparse
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]

# Components declared one commit before the migration that adopts them. Two-way: a name that
# gains a call site while still listed fails, so an exemption cannot become permanent.
SIGNED_OFF_ALLOWLIST = {"AppPanel", "AppPrimaryButton", "AppSecondaryButton",
                        "AppDismissButton", "AppDestructiveTextButton", "AppDestructiveOutlinedButton"}

PENDING_ADOPTION = {
    "AppPanel": "C3 — adopted by the one-panel migration",
    "AppPrimaryButton": "C4a — adopted by the C4b migration",
    "AppSecondaryButton": "C4a — adopted by the C4b migration",
    "AppDismissButton": "C4a — adopted by the C4b migration",
    "AppDestructiveTextButton": "C4a — adopted by the C4b migration",
    "AppDestructiveOutlinedButton": "C4a — adopted by the C4b migration",
}
SOURCES = [ROOT / "app/src/shared/java", ROOT / "app/src/main/java",
           ROOT / "app/src/demo/java", ROOT / "app/src/shared/test",
           ROOT / "app/src/test", ROOT / "app/src/demo/test"]
RES_DIRS = [ROOT / "app/src/shared/res", ROOT / "app/src/main/res",
            ROOT / "app/src/demo/res"]

# objects whose members are declared as `val name` / `const val name` / `fun name(`
TOKEN_OBJECTS = {
    "AppControlTokens": "app/src/shared/java/com/mukhtabir/android/ui/components/AppUiPrimitives.kt",
    "AppLayoutTokens": "app/src/shared/java/com/mukhtabir/android/ui/components/AppUiPrimitives.kt",
    "AppIconSize": "app/src/shared/java/com/mukhtabir/android/ui/components/AppUiPrimitives.kt",
    "AppAdaptiveTokens": "app/src/shared/java/com/mukhtabir/android/ui/components/AppUiPrimitives.kt",
}

results: list[tuple[str, bool, str]] = []


def record(name: str, ok: bool, detail: str) -> None:
    results.append((name, ok, detail))


def kotlin_files() -> list[pathlib.Path]:
    out = []
    for root in SOURCES:
        if root.exists():
            out += list(root.rglob("*.kt"))
    return out


def declared_strings() -> tuple[set[str], set[str], set[str]]:
    """(all names in the default locale, names in ar, non-string resources)"""
    default, arabic, other = set(), set(), set()
    for res in RES_DIRS:
        if not res.exists():
            continue
        for xml in res.rglob("*.xml"):
            text = xml.read_text(encoding="utf-8", errors="ignore")
            is_ar = "values-ar" in str(xml)
            for kind, name in re.findall(r'<(string|plurals|string-array|array|bool|integer|color|dimen)\s+name="([^"]+)"', text):
                if kind in ("string", "plurals"):
                    (arabic if is_ar else default).add(name)
                else:
                    other.add(name)
    return default, arabic, other


def object_members(path: pathlib.Path, obj: str) -> set[str]:
    """Members declared inside `object <obj> { ... }`, brace-matched."""
    text = path.read_text(encoding="utf-8")
    m = re.search(rf"object\s+{re.escape(obj)}\s*\{{", text)
    if not m:
        return set()
    depth, start = 1, m.end()
    for i in range(start, len(text)):
        if text[i] == "{":
            depth += 1
        elif text[i] == "}":
            depth -= 1
            if depth == 0:
                body = text[start:i]
                return set(re.findall(r"\b(?:const\s+val|val|var|fun)\s+(\w+)", body))
    return set()


def enum_constants(enum_name: str, files: list[pathlib.Path]) -> set[str]:
    for f in files:
        text = f.read_text(encoding="utf-8")
        m = re.search(rf"enum class {re.escape(enum_name)}[^{{]*\{{", text)
        if not m:
            continue
        depth, start = 1, m.end()
        for i in range(start, len(text)):
            if text[i] == "{":
                depth += 1
            elif text[i] == "}":
                depth -= 1
                if depth == 0:
                    head = text[start:i]
                    consts = set(re.findall(r"\b([A-Z][A-Z0-9_]*)\b", head.split(";")[0]))
                    # `values`/`valueOf` are generated, and the companion may add helpers
                    consts |= {"values", "valueOf"}
                    consts |= set(re.findall(r"\bfun\s+(?:[\w.]+\.)?(\w+)", head))
                    return consts
    return set()


def object_of_file(files: list[pathlib.Path], obj: str) -> set[str]:
    for f in files:
        if re.search(rf"object\s+{re.escape(obj)}\b", f.read_text(encoding="utf-8")):
            return object_members(f, obj)
    return set()


def main(verbose: bool) -> int:
    files = kotlin_files()
    strings_default, strings_ar, other_res = declared_strings()

    # package-level declarations, used for cross-file helper references
    top_level: set[str] = set()
    for f in files:
        text = f.read_text(encoding="utf-8")
        # `fun Color.saturatedBorderInk(` is an extension: keep the receiver optional
        top_level |= set(re.findall(
            r"^(?:internal |private |public )?(?:fun|val|var)\s+(?:[\w.]+\.)?(\w+)", text, re.M))
        top_level |= set(re.findall(r"^data class (\w+)", text, re.M))

    unresolved: list[tuple[str, str, int]] = []

    # 1. string resources
    missing_strings = set()
    for f in files:
        text = f.read_text(encoding="utf-8")
        for kind, name in re.findall(r"\bR\.(string|plurals)\.(\w+)", text):
            pool = strings_default if kind == "string" else other_res
            if name not in pool:
                line = text[:text.index(f"R.{kind}.{name}")].count("\n") + 1
                missing_strings.add((str(f.relative_to(ROOT)), name, line))
    record("r.string.resolves", not missing_strings,
           f"{len(missing_strings)} unresolved" if missing_strings else "all references exist")
    for m in sorted(missing_strings)[:10]:
        unresolved.append(("string", f"{m[0]}:{m[2]} R.string.{m[1]}", m[2]))

    # 2. token objects
    for obj, rel in TOKEN_OBJECTS.items():
        path = ROOT / rel
        members = object_members(path, obj) if path.exists() else set()
        bad = []
        for f in files:
            text = f.read_text(encoding="utf-8")
            for name in set(re.findall(rf"\b{obj}\.(\w+)", text)):
                if name not in members:
                    bad.append(f"{f.relative_to(ROOT)} -> {obj}.{name}")
        record(f"{obj}.members", not bad, f"{len(members)} declared; unresolved: {bad or 'none'}")

    # 3. spacing / shapes / borders / surfaces
    theme_files = list((ROOT / "app/src/shared/java/com/mukhtabir/android/ui/theme").rglob("*.kt"))
    spacing_members = set(re.findall(r"val (\w+):", extract_object(theme_files, "AppSpacing")))
    for obj in ("AppShapes", "AppBorders", "AppSurfaces"):
        members = object_of_file(theme_files, obj)
        bad = []
        for f in files:
            text = f.read_text(encoding="utf-8")
            for name in set(re.findall(rf"\b{obj}\.(\w+)", text)):
                if name not in members:
                    bad.append(f"{obj}.{name}")
        record(f"{obj}.members", not bad, f"{len(members)} declared; unresolved: {sorted(set(bad)) or 'none'}")

    bad_spacing = []
    for f in files:
        for name in set(re.findall(r"\bAppTheme\.spacing\.(\w+)", f.read_text(encoding="utf-8"))):
            if name not in spacing_members:
                bad_spacing.append(f"{f.relative_to(ROOT)} -> AppTheme.spacing.{name}")
    record("AppSpacing.members", not bad_spacing,
           f"{len(spacing_members)} declared; unresolved: {bad_spacing or 'none'}")

    # 4. enums used across files
    for enum in ("MoreSection", "ThemePreference", "ChoiceVisualState", "AppPrimaryDestination"):
        consts = enum_constants(enum, files)
        if not consts:
            record(f"enum.{enum}", False, "enum declaration not found")
            continue
        bad = []
        for f in files:
            for name in set(re.findall(rf"\b{enum}\.(\w+)", f.read_text(encoding="utf-8"))):
                if name not in consts:
                    bad.append(f"{f.relative_to(ROOT)} -> {enum}.{name}")
        record(f"enum.{enum}", not bad, f"{len(consts)} constants; unresolved: {bad or 'none'}")

    # 5. near-miss imports. Checking every import against declarations produces mostly
    #    noise (R, BuildConfig and nested members are generated or missed by any regex),
    #    so this only flags an import whose leaf does NOT exist but is within edit
    #    distance 2 of something that does. That is a typo detector, not a resolver.
    declared_names: set[str] = set()
    for f in files:
        text = f.read_text(encoding="utf-8")
        declared_names |= set(re.findall(
            r"^\s*(?:internal |private |public |abstract |sealed |open |data |enum |value )*"
            r"(?:class|interface|object|fun|val|var|typealias)\s+(?:[\w.]+\.)?(\w+)",
            text, re.M))

    def close(a: str, b: str) -> bool:
        if a == b:
            return True
        if abs(len(a) - len(b)) > 2:
            return False
        prev = list(range(len(b) + 1))
        for i, ca in enumerate(a, 1):
            cur = [i]
            for j, cb in enumerate(b, 1):
                cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (ca != cb)))
            prev = cur
        return prev[-1] <= 2

    near_misses = []
    for f in files:
        text = f.read_text(encoding="utf-8")
        for line in re.findall(r"^import\s+(com\.mukhtabir\.[\w.]+)(?:\s+as\s+\w+)?", text, re.M):
            # wildcard imports capture as a trailing dot
            if line.endswith("."):
                continue
            leaf = line.rsplit(".", 1)[-1]
            if not leaf or leaf in declared_names or leaf in ("R", "BuildConfig"):
                continue
            suggestions = [d for d in declared_names if close(leaf, d)]
            if suggestions:
                near_misses.append(f"{leaf} (did you mean {sorted(suggestions)[:3]}?)")
    record("imports.near_miss", not near_misses,
           f"{len(near_misses)} suspicious: {sorted(set(near_misses))[:5] or 'none'}")

    # 6. every method declared on the extracted learner interfaces must already exist on
    #    the concrete service with the same parameter types, otherwise making the class
    #    implement the interface will not compile.
    def signatures(text: str, scope: str | None = None) -> dict[str, tuple[list[str], str]]:
        if scope:
            m = re.search(rf"(?:class|interface)\s+{re.escape(scope)}\b", text)
            if not m:
                return {}
            depth, start, end = 0, m.end(), len(text)
            started = False
            for i in range(start, len(text)):
                if text[i] == "{":
                    depth += 1
                    started = True
                elif text[i] == "}":
                    depth -= 1
                    if started and depth == 0:
                        end = i
                        break
            text = text[start:end]
        out = {}
        for m in re.finditer(r"(?:suspend\s+)?fun\s+(?:[\w.]+\.)?(\w+)\s*\(([^)]*)\)\s*(?::\s*([\w<>., ?]+))?", text):
            params = []
            for raw in m.group(2).split(","):
                raw = raw.strip()
                if not raw:
                    continue
                raw = raw.split("=")[0].strip()
                if ":" not in raw:
                    continue
                params.append(raw.split(":", 1)[1].strip())
            ret = (m.group(3) or "").strip()
            out.setdefault(m.group(1), (params, ret))
        return out

    learner_services = ROOT / "app/src/shared/java/com/mukhtabir/android/data/remote/LearnerServices.kt"
    ls_text = learner_services.read_text(encoding="utf-8")
    pairs = [("LearnerKnowledge", "QuestionService"),
             ("LearnerCases", "QuestionService"),
             ("LearnerMasterExams", "MasterExamService"),
             ("LearnerAccount", "AuthRepository")]
    for iface, impl in pairs:
        wanted = signatures(ls_text, iface)
        target_file = next((f for f in files if re.search(
            rf"^class\s+{impl}\b", f.read_text(encoding="utf-8"), re.M)), None)
        if not wanted or target_file is None:
            record(f"extract.{iface}", False,
                   f"interface or {impl} not found")
            continue
        have = signatures(target_file.read_text(encoding="utf-8"), impl)
        problems = []
        for name, (params, ret) in wanted.items():
            if name not in have:
                problems.append(f"{name} missing on {impl}")
                continue
            tparams, tret = have[name]
            if [q.replace(" ", "") for q in params] != [q.replace(" ", "") for q in tparams]:
                problems.append(f"{name} params {params} != {tparams}")
            elif ret and tret and ret.replace(" ", "") != tret.replace(" ", ""):
                problems.append(f"{name} returns {ret} != {tret}")
        record(f"extract.{iface}", not problems,
               f"{len(wanted)} methods on {impl}; {problems or 'all match'}")

        # once the interface is implemented, every member needs `override` — a missing one
        # is "class must be declared abstract or implement abstract member", a misplaced
        # one is "override is not applicable". Both are pure compile failures.
        if not problems:
            raw = target_file.read_text(encoding="utf-8")
            declares = re.search(rf"^class\s+{impl}\b[^{{]*\b{re.escape(iface)}\b",
                                 raw, re.M)
            offenders = []
            for name in wanted:
                if not declares:
                    continue
                if not re.search(rf"\boverride\s+(?:suspend\s+)?fun\s+{re.escape(name)}\s*\(",
                                 raw):
                    offenders.append(f"{name} lacks override")
            record(f"extract.{iface}.override", not offenders,
                   f"implemented={bool(declares)}; {offenders or 'every member overridden'}")

    # 7. a screen widened to an interface must not still call a member the interface
    #    lacks. This is the check that catches a real compile break: MasterExamsViewModel
    #    calls service.notices(), which sits on LearnerNotices, not on the exam interface.
    widened = {
        "app/src/main/java/com/mukhtabir/android/ui/knowledge/KnowledgeMapScreen.kt": "LearnerKnowledge",
        "app/src/main/java/com/mukhtabir/android/ui/knowledge/ClinicalCasesScreen.kt": "LearnerCases",
        "app/src/main/java/com/mukhtabir/android/ui/knowledge/KnowledgeDetailScreen.kt": "LearnerKnowledge",
        "app/src/main/java/com/mukhtabir/android/ui/masterexams/MasterExamsScreen.kt": "LearnerMasterExams",
        "app/src/main/java/com/mukhtabir/android/ui/masterexams/MasterExamsViewModel.kt": "LearnerMasterExams",
        "app/src/main/java/com/mukhtabir/android/ui/notices/NoticesViewModel.kt": "LearnerNotices",
        "app/src/main/java/com/mukhtabir/android/ui/notices/NoticesScreen.kt": "LearnerNotices",
    }
    for rel, iface in widened.items():
        path = ROOT / rel
        if not path.exists():
            record(f"screen.{iface}", False, f"{rel} missing")
            continue
        members = signatures(ls_text, iface)
        text = path.read_text(encoding="utf-8")
        calls = set(re.findall(r"\bservice\.(\w+)\s*[(<]", text))
        extra = sorted(calls - set(members))
        record(f"screen.{path.stem}", not extra,
               f"calls {sorted(calls)}; {('MISSING ' + str(extra)) if extra else 'all on the interface'}")

    # 8. demo parity (R3) must classify every catalogue destination exactly once, and the
    #    Tier-1 rows must be reachable without any capability — a screen the demo fakes but
    #    the drawer hides is a silently missing feature.
    catalog = (ROOT / "app/src/shared/java/com/mukhtabir/android/core/AppDestinationCatalog.kt").read_text(encoding="utf-8")
    routes = re.findall(r'MoreDestination\("([^"]+)",\s*R\.string\.[a-z_]+,\s*[A-Za-z.]+(?:,\s*"([^"]+)")?', catalog)
    parity = (ROOT / "app/src/shared/java/com/mukhtabir/android/core/DemoParity.kt").read_text(encoding="utf-8")
    demo_capabilities = set(re.findall(r'"([a-z_.]+)"', parity.split("DEMO_CAPABILITIES")[1])) if "DEMO_CAPABILITIES" in parity else set()
    tier3 = set(re.findall(r'"([^"]+)"', parity.split("TIER3_ROUTES")[1].split(")")[0])) if "TIER3_ROUTES" in parity else set()
    tier1 = set(re.findall(r'"([^"]+)"', parity.split("TIER1_ROUTES = setOf(")[1].split(")")[0])) if "TIER1_ROUTES = setOf(" in parity else set()
    route_names = {r[0] for r in routes}
    record("demo.catalog", len(routes) == 42, f"{len(routes)} catalogue destinations")
    record("demo.tier3.known", tier3 <= route_names, f"tier3 {sorted(tier3)} {'all in the catalogue' if tier3 <= route_names else 'MISSING ' + str(sorted(tier3 - route_names))}")
    record("demo.tier1.known", tier1 <= route_names, f"tier1 {len(tier1)} routes {'all in the catalogue' if tier1 <= route_names else 'MISSING ' + str(sorted(tier1 - route_names))}")
    gated = {route: cap for route, cap in routes if cap and route in tier1}
    record("demo.tier1.ungated", not gated, f"capability-gated tier1 rows: {gated or 'none'}")
    classified = {route: ("ABSENT" if route in tier3 else "DISABLED" if cap and cap not in demo_capabilities else "AVAILABLE") for route, cap in routes}
    unclassified = [r for r, t in classified.items() if t not in ("ABSENT", "DISABLED", "AVAILABLE")]
    counts = {t: sum(1 for v in classified.values() if v == t) for t in ("AVAILABLE", "DISABLED", "ABSENT")}
    record("demo.classification", not unclassified and sum(counts.values()) == len(routes),
           f"{len(routes)} routes -> {counts}")

    # 9. the palette consolidation must cover every stored name exactly once, and the table
    #    must not drift from the sign-off recorded in the appendix.
    tc = (ROOT / "app/src/shared/java/com/mukhtabir/android/core/ThemeConsolidation.kt").read_text(encoding="utf-8")
    pref = (ROOT / "app/src/shared/java/com/mukhtabir/android/core/AppPreferences.kt").read_text(encoding="utf-8")
    enum = re.search(r"enum class ThemePreference \{([^}]*)\}", pref).group(1)
    constants = [c.strip() for c in enum.split(",") if c.strip()]
    survivors = set(re.findall(r"ThemePreference\.([A-Z_]+)", tc.split("SURVIVORS")[1].split(")")[0]))
    mapping = dict(re.findall(r'"([A-Z_]+)" to ThemePreference\.([A-Z_]+)', tc))
    unmapped = sorted(set(constants) - survivors - set(mapping) - {"SYSTEM"})
    ghosts = sorted(set(mapping) - set(constants))
    record("theme.coverage", not unmapped and not ghosts,
           f"{len(constants)} constants = {len(survivors)} survivors + {len(mapping)} mapped + SYSTEM"
           + (f"; UNCOVERED {unmapped}" if unmapped else "") + (f"; NOT A CONSTANT {ghosts}" if ghosts else ""))
    bad_targets = sorted({v for v in mapping.values() if v not in survivors})
    record("theme.targets", not bad_targets, f"every target is a survivor ({bad_targets or 'ok'})")
    doc = (ROOT / "docs/ui-review.md").read_text(encoding="utf-8")
    rows = re.findall(r"^\| ((?:[A-Z_]+, )*[A-Z_]+) \| (?:\*\*)?([A-Z_]+)(?:\*\*)? \| ", doc, re.M)
    # Only the signed-off intent table counts: its rows group names with commas, while the
    # nearest-colour table above it is one name per row and is not a decision.
    intent_block = doc.split("**Signed off: map by intent, not distance.**")[-1]
    rows = re.findall(r"^\| ((?:[A-Z_]+, )+[A-Z_]+) \| (?:\*\*)?([A-Z_]+)(?:\*\*)? \| ",
                      intent_block, re.M)
    doc_pairs = {name: target for names, target in rows for name in names.split(", ")}
    mismatched = {k: (v, doc_pairs[k]) for k, v in mapping.items() if doc_pairs.get(k) != v}
    record("theme.doc-parity", not mismatched, f"{len(mapping)} mappings match M.2" + (f"; DRIFT {mismatched}" if mismatched else ""))

    # Calls are counted in both forms, with an optional dotted qualifier: AppNavGraph
    # registers some screens fully qualified, and a content-lambda component is called as
    # `Name { ... }`. A bare `Name(` scan misses both and over-reports defects.
    def call_sites(name, corpus):  # also used by the component check above via closure
        pattern = (r"(?<![A-Za-z0-9_])(?:[A-Za-z0-9_.]+[ \t]*\.)?[ \t]*"
                   + re.escape(name) + r"[ \t]*[({]")
        n = 0
        for f, t in corpus:
            for m in re.finditer(pattern, t):
                if not declaration_or_import(t, m.start()):
                    n += 1
        return n

    app_sources = [(f, f.read_text(encoding="utf-8", errors="replace"))
                   for root in ("app/src/main/java", "app/src/shared/java", "app/src/demo/java")
                   for f in (ROOT / root).rglob("*.kt")]
    test_sources = [(f, f.read_text(encoding="utf-8", errors="replace"))
                    for root in ("app/src/test/java", "app/src/androidTest/java")
                    for f in (ROOT / root).rglob("*.kt")]
    # 10. button kit ratchet. The repository already has zero raw Material buttons outside the
    #     kit, so this locks a property that holds today instead of asking for a migration that
    #     was never needed. Bespoke *Button composables are a baseline that may shrink, not grow.
    kit_files = {
        "app/src/shared/java/com/mukhtabir/android/ui/components/AppButtons.kt",
        "app/src/shared/java/com/mukhtabir/android/ui/components/AppUiPrimitives.kt",
    }
    material_buttons = ("Button", "TextButton", "OutlinedButton", "FilledTonalButton",
                        "ElevatedButton", "IconButton", "FilledTonalIconButton",
                        "OutlinedIconButton", "FloatingActionButton")
    # Measured call sites today. A Material control that is not a button in this sense
    # (RadioButton ships no kit wrapper and should not get one) is exempt rather than bespoke.
    # Counts all three call forms now (`Name(`, `Name {`, `pkg.Name(`). SelectableButton read
    # 1 before because its second call site is a trailing-lambda call, which the earlier scan
    # missed -- the same blind spot that once reported AppHero dead.
    baseline = {"SourceButton": 4, "DifficultyButton": 4, "ModeButton": 3,
                "SetupLanguageButton": 2, "SelectableButton": 2}
    not_bespoke = {"RadioButton"}
    def declaration_or_import(text, pos):
        """True when the token at `pos` is the declared name or an import, not a call.
        Positional on purpose: a line can hold `fun Fancy() { TextButton{} }`, and skipping
        the whole line would hide the call."""
        line_start = text.rfind("\n", 0, pos) + 1
        prefix = text[line_start:pos]
        return prefix.strip().startswith("import") or re.search(r"\bfun\s+$", prefix) is not None

    leaks, bespoke = [], {}
    for root in ("app/src/main/java", "app/src/shared/java", "app/src/demo/java", "app/src/test/java"):
        for f in (ROOT / root).rglob("*.kt"):
            rel = str(f.relative_to(ROOT))
            text = f.read_text(encoding="utf-8", errors="replace")
            for name in material_buttons:
                # bare calls and fully-qualified `androidx.compose.material3.X(` both leak
                for m in re.finditer(r"(?<![\w.])(?:[\w.]+\.)?" + name + r"\s*\(", text):
                    line_no = text[:m.start()].count("\n") + 1
                    if rel in kit_files or declaration_or_import(text, m.start()):
                        continue
                    leaks.append(f"{rel}:{line_no} {name}(")
            for m in re.finditer(r"(?<![A-Za-z0-9_])([A-Z][A-Za-z]*Button)[ \t]*[({]", text):
                line_no = text[:m.start()].count("\n") + 1
                if declaration_or_import(text, m.start()):
                    continue
                name = m.group(1)
                if name.startswith("App") or name in material_buttons or name in not_bespoke:
                    continue
                bespoke[name] = bespoke.get(name, 0) + 1
    record("buttons.no-raw-material", not leaks,
           f"{len(leaks)} raw Material button call sites outside the kit" + (f": {leaks[:4]}" if leaks else ""))
    grown = {n: (c, baseline.get(n, 0)) for n, c in bespoke.items() if c > baseline.get(n, 0)}
    unknown = sorted(set(bespoke) - set(baseline))
    record("buttons.ratchet", not grown and not unknown,
           f"bespoke {bespoke} against baseline {baseline}"
           + (f"; GREW {grown}" if grown else "") + (f"; NEW {unknown}" if unknown else ""))

    # 11. every public button primitive in the kit must have at least one call site. This is
    #     what would have caught AppCompactButton: a wrapper identical to the base overload,
    #     shipped, never called, and therefore never noticed by eye or by compiler.
    kit_sources = [ROOT / "app/src/shared/java/com/mukhtabir/android/ui/components/AppButtons.kt",
                   ROOT / "app/src/shared/java/com/mukhtabir/android/ui/components/AppUiPrimitives.kt"]
    primitives = sorted({m for f in kit_sources for m in
                         re.findall(r"^fun (App\w*Button\w*)\s*\(", f.read_text(encoding="utf-8"), re.M)})
    dead = []
    for name in primitives:
        uses = 0
        for root in ("app/src/main/java", "app/src/shared/java", "app/src/demo/java", "app/src/test/java"):
            for f in (ROOT / root).rglob("*.kt"):
                t = f.read_text(encoding="utf-8", errors="replace")
                for m in re.finditer(r"(?<![A-Za-z0-9_.])" + name + r"[ \t]*[({]", t):
                    if not declaration_or_import(t, m.start()):
                        uses += 1
        if uses == 0:
            dead.append(name)
    dead_primitives = [n for n in dead if n not in PENDING_ADOPTION]
    primitives_adopted = [n for n in PENDING_ADOPTION if n in primitives and n not in dead]
    record("buttons.no-dead-primitive", not dead_primitives and not primitives_adopted,
           f"{len(primitives)} kit primitives; dead {dead_primitives or 'none'}"
           f"; pending {sorted(n for n in PENDING_ADOPTION if n in primitives) or 'none'}"
           + (f"; ADOPTED, remove from the list: {primitives_adopted}" if primitives_adopted else ""))

    # 12. no public composable in the component kit may be dead. Calls are counted in both
    #     forms on purpose: a trailing-lambda call (`AppHero { ... }`) is invisible to a
    #     `Name(` scan, and the first version of this check reported two live components dead.
    util = (ROOT / "app/src/shared/java/com/mukhtabir/android/ui/components").glob("*.kt")
    public_defs = {}
    for f in util:
        for m in re.finditer(r"^fun ([A-Z][A-Za-z0-9_]*)[ \t]*[({]", f.read_text(encoding="utf-8", errors="replace"), re.M):
            public_defs.setdefault(m.group(1), set()).add(f.name)
    sources = [(f, f.read_text(encoding="utf-8", errors="replace"))
               for root in ("app/src/main/java", "app/src/shared/java", "app/src/demo/java",
                            "app/src/test/java", "app/src/androidTest/java")
               for f in (ROOT / root).rglob("*.kt")]
    dead_components = []
    for name in sorted(public_defs):
        calls = 0
        for f, t in sources:
            for m in re.finditer(r"(?<![A-Za-z0-9_.])" + name + r"[ \t]*[({]", t):
                if not declaration_or_import(t, m.start()):
                    calls += 1
        if calls == 0:
            dead_components.append(name)
    # A component may be declared one commit before the migration adopts it, but only by
    # name, and only while it is still unadopted: once an allowlisted component gains a call
    # site it must be removed here, so this list cannot rot into a permanent exemption.
    pending = PENDING_ADOPTION
    dead_set = set(dead_components)
    newly_dead = sorted(dead_set - set(pending))
    adopted = sorted(n for n in pending if n not in dead_set and call_sites(n, sources) > 0)
    record("components.no-dead-public", not newly_dead,
           f"{len(public_defs)} public composables; dead {newly_dead or 'none'}"
           f"; pending adoption {sorted(pending) or 'none'}")
    # C4a: a semantic name must be a rename, not a redesign. Each new wrapper has to delegate to
    # the exact size/style/tone its legacy counterpart used, or C4b silently restyles screens.
    buttons_src = (ROOT / "app/src/shared/java/com/mukhtabir/android/ui/components/AppButtons.kt").read_text(encoding="utf-8")

    def geometry(fn_name):
        body = re.search(r"fun " + fn_name + r"\((.*?)(?=\n@|\nfun |\n//|\Z)", buttons_src, re.S)
        if not body:
            return None
        text = body.group(1)
        size = re.search(r"AppButtonSize\.([A-Z]+)", text)
        style = re.search(r"AppButtonStyle\.([A-Z]+)", text)
        tone = re.search(r"AppButtonTone\.([A-Z]+)", text)
        return (size.group(1) if size else None,
                style.group(1) if style else "FILLED",
                tone.group(1) if tone else "DEFAULT")

    semantic_pairs = [("AppPrimaryButton", "AppButton"), ("AppSecondaryButton", "AppOutlinedButton"),
                      ("AppDismissButton", "AppTextButton"),
                      ("AppDestructiveTextButton", "AppDangerTextButton"),
                      ("AppDestructiveOutlinedButton", "AppDangerOutlinedButton")]
    drift = {}
    for semantic_name, legacy_name in semantic_pairs:
        a, b = geometry(semantic_name), geometry(legacy_name)
        if a is None or b is None:
            drift[semantic_name] = f"could not read geometry ({a}, {b})"
        elif a != b:
            drift[semantic_name] = f"{a} != legacy {legacy_name} {b}"
    record("components.semantic-geometry", not drift,
           f"{len(semantic_pairs)} semantic wrappers match their legacy geometry"
           + (f"; DRIFT {drift}" if drift else ""))

    layout_src = (ROOT / "app/src/shared/java/com/mukhtabir/android/ui/components/AppLayout.kt").read_text(encoding="utf-8")
    panel_sig = next((l for l in layout_src.splitlines() if l.startswith("fun AppPanel(")), "")
    record("components.panel-no-style", bool(panel_sig) and "style" not in panel_sig,
           "AppPanel exposes no style parameter, so a flat panel cannot be expressed"
           if panel_sig and "style" not in panel_sig else f"STYLE PARAMETER: {panel_sig.strip()[:80]}")

    # New unadopted code is frozen by decision: the set of declared-but-unused components may not
    # grow until something on it is adopted. Adding a name therefore means editing this file and
    # the signed-off set above, which is the intended friction.
    record("components.allowlist-frozen", set(PENDING_ADOPTION) == SIGNED_OFF_ALLOWLIST,
           f"{len(PENDING_ADOPTION)} pending adoptions"
           + ("" if set(PENDING_ADOPTION) == SIGNED_OFF_ALLOWLIST
              else f"; UNEXPECTED {sorted(set(PENDING_ADOPTION) - SIGNED_OFF_ALLOWLIST)}"
                   f" MISSING {sorted(SIGNED_OFF_ALLOWLIST - set(PENDING_ADOPTION))}"))

    record("components.pending-adoption", not adopted,
           (f"still pending: {sorted(set(pending) - set(adopted))}" if not adopted
            else f"ADOPTED, remove from the list: {adopted}"))

    # 13. no screen may be unreachable. A composable named *Route/*Screen that nothing in
    #     main, shared or demo calls is a screen nobody can open; one that only a test calls is
    #     the same defect with a greener colour. Qualified calls count: AppNavGraph registers
    #     some screens as `com.mukhtabir.android.ui.notices.NoticesRoute(...)`, which a
    #     bare-name scan misses entirely.
    screens = {}
    for f, t in app_sources:
        if "/ui/" not in str(f):
            continue
        for m in re.finditer(r"^fun ([A-Z][A-Za-z0-9_]*(?:Route|Screen))[ \t]*[({]", t, re.M):
            screens[m.group(1)] = str(f.relative_to(ROOT))
    orphaned = [n for n in sorted(screens) if call_sites(n, app_sources) == 0]
    test_only = [n for n in orphaned if call_sites(n, test_sources) > 0]
    record("ui.no-orphan-screen", not orphaned,
           f"{len(screens)} screen composables, all reachable"
           + (f"; UNREACHABLE {orphaned}" if orphaned else "")
           + (f"; TEST-ONLY {test_only}" if test_only else ""))

    # 14. helpers this work added, referenced from other files
    for helper in ("feedbackSeeds", "readingTextSurfaces", "resolvedFeedback", "resolvedPalette",
                   "saturatedBorderInk", "DefaultLightFeedback", "WeatherGradientEnd",
                   "previewThemeColors", "readingSurfaces", "contrastInk"):
        declared = helper in top_level
        record(f"symbol.{helper}", declared, "declared" if declared else "NOT DECLARED at top level")

    width = max(len(r[0]) for r in results)
    for name, ok, detail in results:
        print(f"[{'PASS' if ok else 'FAIL'}] {name:{width}}  {detail}")
    if verbose:
        for kind, ref, _ in unresolved:
            print(f"  unresolved {kind}: {ref}")
    failed = [r for r in results if not r[1]]
    print()
    if failed:
        print(f"{len(failed)} symbol check(s) failed.")
        return 1
    print(f"All {len(results)} symbol checks passed.")
    return 0


def extract_object(files: list[pathlib.Path], obj: str) -> str:
    """Body of `object <obj> { ... }`, or the constructor of a bodyless data class."""
    for f in files:
        text = f.read_text(encoding="utf-8")
        ctor = re.search(rf"data class {re.escape(obj)}\s*\(", text)
        if ctor:
            depth, start = 1, ctor.end()
            for i in range(start, len(text)):
                if text[i] == "(":
                    depth += 1
                elif text[i] == ")":
                    depth -= 1
                    if depth == 0:
                        body = text[start:i]
                        # only report when there is no `{ ... }` class body
                        if not re.match(r"\s*\{", text[i + 1:]):
                            return body
                        break
        m = re.search(rf"(?:object|class|data class)\s+{re.escape(obj)}\s*(?:\([^)]*\))?\s*\{{", text)
        if not m:
            continue
        depth, start = 1, m.end()
        for i in range(start, len(text)):
            if text[i] == "{":
                depth += 1
            elif text[i] == "}":
                depth -= 1
                if depth == 0:
                    return text[start:i]
    return ""


if __name__ == "__main__":
    sys.exit(main(argparse.ArgumentParser().parse_args() is not None and "--verbose" in sys.argv))
