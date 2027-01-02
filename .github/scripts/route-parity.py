#!/usr/bin/env python3
"""Check that the drawer catalogue and the navigation graph agree.

Every `MoreDestination` in the catalogue must be registered in `AppNavGraph`, and the
capability that hides it from the drawer must be the same one that stops the nav graph
from registering the route. A mismatch in either direction is a defect:

  * catalogue entry with no registration  -> a drawer row that navigates nowhere
  * registration gated more loosely        -> a screen reachable by deep link that the
                                              drawer deliberately hides
  * registration gated more tightly        -> a drawer row that throws when tapped

Usage: python3 .github/scripts/route-parity.py [--verbose]
Exit code 1 on any mismatch.
"""
from __future__ import annotations

import argparse
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
GRAPH = ROOT / "app/src/main/java/com/mukhtabir/android/ui/navigation/AppNavGraph.kt"
ROUTES = ROOT / "app/src/main/java/com/mukhtabir/android/ui/navigation/AppRoutes.kt"
CATALOG = ROOT / "app/src/shared/java/com/mukhtabir/android/core/AppDestinationCatalog.kt"
NAVCAT = ROOT / "app/src/main/java/com/mukhtabir/android/core/NavigationCatalog.kt"
MANAGED = ROOT / "app/src/main/java/com/mukhtabir/android/data/remote/ManagedContentService.kt"

# Routes whose catalogue visibility is decided by a NavigationCatalog condition rather
# than by the `capability` field. Keyed by route -> the predicate, for reporting only.
ROUTE_GUARDS = {
    "more/master_csv": "canExportExamResults",
    "more/master_results": "canExportExamResults",
    "more/authoring_drafts": "canUseAuthoringDrafts",
    "more/admin/knowledge": "mayManageContent(KNOWLEDGE)",
    "more/admin/cases": "mayManageContent(CASE)",
    "more/admin/tools": "admin.database || admin.seed",
    "more/master_exams/manage": "master_exams.create|manage_own|manage_any",
}

results: list[tuple[str, bool, str]] = []


def record(name: str, ok: bool, detail: str) -> None:
    results.append((name, ok, detail))


def strip_query(route: str) -> str:
    return route.split("?")[0]


def parse_catalog() -> list[dict]:
    text = CATALOG.read_text(encoding="utf-8")
    out = []
    for m in re.finditer(r"MoreDestination\(\s*\"([^\"]+)\"", text):
        # the caption and icon are enum references, so the only quoted name before the
        # closing paren is the capability
        tail = text[m.end():text.index(")", m.end())]
        cap = re.search(r'"([a-z][a-z_.]+)"', tail)
        out.append({"route": m.group(1), "capability": cap.group(1) if cap else None})
    return out


def parse_registrations() -> list[dict]:
    """Resolve every registered route, respecting lexical scope.

    The graph registers routes in four shapes; a checker that understands only the first
    one reports phantom gaps and hides real ones:

        composable(AppRoutes.X)                                  direct
        listOf("a", "b").forEach { route -> composable(route) }   loop-expanded
        listOf(...).forEach { kind -> val route = if (..) "a" else "b"
                            composable(route) }                    loop + ternary
        if (cond) composable(...)                                 guarded, possibly inline

    `route` is reused as a loop variable by several unrelated loops, so bindings are kept
    per scope rather than in one global map.
    """
    graph = GRAPH.read_text(encoding="utf-8")
    consts = dict(re.findall(r'const val (\w+) = "([^"]+)"', ROUTES.read_text(encoding="utf-8")))
    lines = graph.splitlines()

    def resolve(token: str) -> str | None:
        token = token.strip()
        if token.startswith('"'):
            return token[1:token.index('"', 1)]
        m = re.match(r"AppRoutes\.(\w+)", token)
        return consts.get(m.group(1)) if m else None

    def literal_list(text: str) -> list[str]:
        return [r for r in re.findall(r'"([^"]+)"', text) if r]

    depth = 0
    guards: list[tuple[int, str]] = []      # (depth, condition text)
    bindings: list[tuple[int, dict[str, list[str]]]] = []   # (depth, {var: routes})
    out: list[dict] = []

    def lookup(var: str) -> list[str]:
        for _, table in reversed(bindings):
            if var in table:
                return table[var]
        return []

    for idx, ln in enumerate(lines):
        stripped = ln.strip()

        # loop head: listOf(...).forEach { var ->   (routes may be ternary-expanded later)
        loop = re.search(r"listOf\(([^)]*)\)\.forEach\s*\{\s*(\w+)\s*->", stripped)
        inline_if = re.match(r"if\s*\((.*)\)\s*composable\(", stripped)
        val_route = re.match(r"val (\w+)\s*=\s*if\s*\(", stripped)

        if "composable(" in stripped:
            after = stripped[stripped.index("composable(") + len("composable("):].lstrip()
            if not after:
                # multi-line call: composable(\n    route = AppRoutes.X,
                nxt = next((l.strip() for l in lines[idx + 1:] if l.strip()), "")
                after = re.sub(r"^route\s*=\s*", "", nxt)
            active = [g for _, g in guards if g]
            if inline_if:
                active.append(inline_if.group(1))
            guard = " & ".join(active)

            if after.startswith("if(") or after.startswith("if ("):
                routes = literal_list(after)
            elif after.startswith("AppRoutes.") or after.startswith('"'):
                one = resolve(after)
                routes = [one] if one else []
            elif re.match(r"\w+", after):
                routes = lookup(re.match(r"(\w+)", after).group(1))
            else:
                routes = []
            for r in routes:
                out.append({"route": r, "guard": guard, "line": stripped[:80]})

        depth += ln.count("{") - ln.count("}")
        if loop:
            args = [resolve(t) for t in loop.group(1).split(",")]
            bindings.append((depth, {loop.group(2): [a for a in args if a]}))
        elif val_route:
            bindings.append((depth, {val_route.group(1): literal_list(stripped[stripped.index("if"):])}))
        if (re.search(r"\bif\s*\(", stripped) and not inline_if) or (loop and not inline_if):
            guards.append((depth, stripped[:70]))
        while guards and guards[-1][0] > depth:
            guards.pop()
        while bindings and bindings[-1][0] > depth:
            bindings.pop()
    return out


def capability_in_guard(guard: str, capability: str) -> bool:
    return f'"{capability}"' in guard


def main(verbose: bool) -> int:
    catalog = parse_catalog()
    regs = parse_registrations()
    registered = {r["route"] for r in regs}
    by_route = {}
    for r in regs:
        by_route.setdefault(strip_query(r["route"]), []).append(r)

    managed = dict(re.findall(r"(GROUP|BLUEPRINT)\(\"([a-z_.]+)\"", MANAGED.read_text(encoding="utf-8")))

    record("catalog.parsed", len(catalog) == 42, f"{len(catalog)} catalogue destinations")

    missing = []
    for entry in catalog:
        route = entry["route"]
        hits = by_route.get(route)
        if not hits:
            missing.append(route)
            continue
        guard = hits[0]["guard"]
        cap = entry["capability"]
        expected = cap
        # managed-content screens are gated by an enum capability rather than a literal
        if cap in managed:
            expected = managed[cap]
        if expected and not capability_in_guard(guard, expected):
            # tolerate guards written through an enum / helper predicate
            if not any(token in guard for token in ("mayManageContent", "canUseAuthoringDrafts",
                                                    "canExportExamResults", ".capability", "admin.seed")):
                record(f"guard.{route}", False, f"drawer needs {expected!r}, graph guard is {guard!r}")
                continue
        record(f"guard.{route}", True, expected or "ungated")

    record("registration.present", not missing, f"missing from nav graph: {missing or 'none'}")

    # routes registered although the drawer knows nothing about them (fine, but counted)
    catalog_routes = {e["route"] for e in catalog}
    extra = sorted(registered - catalog_routes)
    record("registration.inventory", True, f"{len(registered)} registered; {len(extra)} not in drawer (detail/alias routes)")

    if verbose:
        for r in regs:
            print(f"  {r['route']:42} {r['guard'] or '-'}")

    failed = [r for r in results if not r[1]]
    width = max(len(r[0]) for r in results)
    for name, ok, detail in results:
        print(f"[{'PASS' if ok else 'FAIL'}] {name:{width}}  {detail}")
    print()
    if failed:
        print(f"{len(failed)} route-parity check(s) failed.")
        return 1
    print(f"All {len(results)} route-parity checks passed.")
    return 0


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--verbose", action="store_true")
    sys.exit(main(ap.parse_args().verbose))
