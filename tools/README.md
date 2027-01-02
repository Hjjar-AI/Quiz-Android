# tools/

Working tools from the UI review and the C0–C11 implementation phase. Nothing here is part of the app build.

**Start with [`../docs/HANDOFF.md`](../docs/HANDOFF.md).** The review itself is [`../docs/ui-review.md`](../docs/ui-review.md).

## `audit/` — standalone analyses

These pair with the gates in `.github/scripts/`, which are the ones that fail a build. The scripts here never fail; they print numbers so you can see what moved. Re-run them after a migration and update the matching baseline in `.github/scripts/symbol-check.py`.

| Script | What it answers | Run |
|---|---|---|
| `audit/inventory.py` | How many public composables are dead, how many screens are unreachable, how many raw Material buttons exist, how many bespoke `*Button`s, how many raw `.dp` literals | `python3 tools/audit/inventory.py [--dead]` |
| `audit/service_call_sites.py` | Does a screen widened to a learner interface call something that interface doesn't declare? | `python3 tools/audit/service_call_sites.py` |
| `audit/palette_nearest.py` | Which surviving palette is nearest each legacy theme, in Oklab | `python3 tools/audit/palette_nearest.py` |

All take no arguments beyond the above, need only Python 3 (no third-party packages), and run from the repository root.

### `inventory.py`

The three call forms matter: `Name(`, `Name {` (trailing lambda) and `pkg.Name(` (fully qualified). A scan handling only the first reports live code as dead. Current output: 130 composables in `ui/components` with 6 dead (all of them signed-off pending adoptions, listed in `symbol-check.py`), 48 screen composables all reachable, 0 raw Material buttons, 61 raw `.dp` literals outside the token home.

### `service_call_sites.py`

This exists because it caught a real compile break with no compiler available: `MasterExamsViewModel` called `service.notices()` after being widened to `LearnerMasterExams`, which did not declare it. That is why `LearnerMasterExams.notices()` exists.

Keep its `WIDENED` table in step with the code — a file missing there is a file nobody checks.

### `palette_nearest.py`

Kept **because it was rejected**. Nearest-colour mapping of 18 stored theme names onto 5 palettes puts six of twelve onto `LIGHT` or `MIDNIGHT`, the two most neutral backgrounds, and one palette (`IRIS`, violet) nearest `CONTRAST`, whose name promises an accessibility property the user never chose.

The shipped mapping is an intent table in `ThemeConsolidation` (`:shared`), pinned by `theme.coverage`, `theme.targets` and `theme.doc-parity` in `symbol-check.py`. Run this only to re-check that judgement if the palettes change — and note that its first version mis-parsed the colour schemes entirely (see `notes/gate-lessons.md`).

## `notes/` — what went wrong

| File | Contents |
|---|---|
| `notes/gate-lessons.md` | Every check that was wrong when written, how it was caught, and the fault-injection rule |

The short version: **five static checks in this repository were confidently wrong, all passed while wrong, and all were caught by injecting a fault rather than by review.** They were wrong in one direction — under-counting call sites and over-reporting defects — which is the direction that gets working code deleted.

## The gates these pair with

```bash
python3 .github/scripts/ui-token-audit.py    # 18 checks: tokens, EN/AR string parity, raw-dp budget
python3 .github/scripts/route-parity.py      # 45 checks: 61 routes, guard parity
python3 .github/scripts/symbol-check.py      # 56 checks: references, overrides, ratchets, parity
python3 .github/scripts/contrast_sim.py      # sRGB + Oklab contrast replay
```

All four exit non-zero on failure and are safe to run in CI. None of them requires the Android toolchain, which is the only reason this branch has any verification at all.
