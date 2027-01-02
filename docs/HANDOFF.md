# Handoff — Mukhtabir Android UI review, implementation phase

**Branch:** `arena/0a0fdbcb-quiz-android` · **Base:** `8e445102c51f5c500ed7ab0a000ec0fccde2b7a5` of `main`
**Written:** 2027-01-02 · **Last commit at handoff:** see `git log -1`
**Read this first, then `docs/ui-review.md`.** That document is the deliverable and the source of truth for every decision; this page is how to pick the work up without re-deriving anything.

---

## 1. The one thing you must know

**Nothing in this branch has ever been compiled or run.** The sandbox that produced it had no JDK, no Android SDK, and no access to Maven (`./gradlew` cannot work, and neither can downloading dependencies). Every commit is therefore *statically verified only*: by inspection, by four Python gates, and by fault-injection of those gates.

That constraint was an explicit user decision ("do the inspectable work now; you compile before component work"), not an oversight. Your first job is to break it:

```bash
./gradlew :shared:compileDebugKotlin :app:compileDebugKotlin :demo:compileDebugKotlin
./gradlew :app:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests '*NativeContrastTest*'
python3 .github/scripts/ui-token-audit.py
python3 .github/scripts/route-parity.py
python3 .github/scripts/symbol-check.py
python3 .github/scripts/contrast_sim.py
```

**Likely first failures, in order of probability** (these are the riskiest unverified edits):

1. **`Theme.kt` refactor from C2** — `feedbackSeeds`, `readingTextSurfaces`, `resolvedFeedback`, `resolvedPalette`, `DefaultLightFeedback`, `WeatherGradientEnd` were extracted from an inline block in `MukhtabirTheme`. Most likely place for a missed import or a `@Composable` context error.
2. **`NativeContrastTest`'s Oklab math** — written against `contrast_sim.py`'s formulas, never executed under JVM.
3. **The 19 `override`s across `QuestionService`, `MasterExamService`, `AuthRepository`** — mechanical, but Kotlin is strict about override signatures matching a supertype exactly.
4. **`AppPanel` / the five semantic button wrappers** — additive and small, but unverified.

Run `symbol-check.py` first: it is the only gate that catches cross-file reference errors, and it is fast.

---

## 2. What is done

| Item | State | Where |
|---|---|---|
| C0 Roborazzi harness | written, **never run** | `app/src/test/java/com/mukhtabir/android/ui/ScreenshotMatrixTest.kt`; Roborazzi 1.85.0 pinned in `app/build.gradle.kts:172-173` |
| C1 foundations | **done** minus the raw-`.dp` sweep | spacing/type/radius in `Theme.kt`; layout tokens are `object AppLayoutTokens` inside `ui/components/AppUiPrimitives.kt` (there is no `AppLayoutTokens.kt`) |
| C2 learn-loop signals | **done** minus a first test run | `Theme.kt` feedback extraction, tints `.16/.14/.12`, 2 dp answer border |
| C3 surfaces | `AppPanel` + `panelElevation` landed; **0 of 15 screens adopted** | `AppLayout.kt`, Appendix H |
| C4a semantic buttons | 5 wrappers landed; enum internalisation deferred | `AppButtons.kt`, Appendix N.7/N.8 |
| C11 step 1 | interfaces extracted, screens widened, prefs migration numbered, demo parity as data | Appendices K, L, M |
| Tooling | 4 gates, 56 + 18 checks, all fault-injected | `.github/scripts/` |

Detail lives in Appendix G (implementation log) and Appendices H–O (specs).

---

## 3. Decisions already signed — do not re-litigate

Four rounds, all recorded in `docs/ui-review.md`:

- **R1–R14** (Appendix F) — e.g. Roborazzi not Paparazzi, prose promotion scoped to learner surfaces, tiered demo parity as one milestone, three messaging roles, big-bang C4, compact segmented confidence, `cardVertical` 8 / `denseCardVertical` 6.
- **C11 sign-offs** (Appendix J/K) — expiry stays `2027-01-19` until C11's last step; C11 stays one unit with a fixed 6-step internal order; **no panel anywhere** (one-panel rule has no exceptions); **5 composed palettes** LIGHT/DARK/CONTRAST/AMBER/MIDNIGHT; **the demo ships a fully sittable master exam**; language and theme both follow the device when unset; change-password gets a fake auth interface.
- **Palette mapping** (Appendix M.2) — intent table, not nearest-colour, implemented in `ThemeConsolidation`.
- **Sign-off round three** (Appendix D.3) — no builds for now (superseded by this handoff), **C11 first**, C5 spec next, **freeze on new unadopted components** (enforced by `components.allowlist-frozen`).

If you disagree with one, say so and change the appendix in the same commit. Do not silently deviate: the whole value of this branch is that decisions are recorded.

---

## 4. What remains, in the order the plan demands

### 4.1 C11 — the demo milestone (the only dated work)

`demo/DemoExpiry.kt` last day is **2027-01-19**. C11's final step bumps it. If C11 does not land, the demo app stops working mid-January 2027.

Internal order is signed and must not be reordered:

1. interfaces + widened screens — **done**
2. demo fakes over the 3.8 MB question bank — with a **fully sittable** master exam: drive the fake from the real DTOs (`MasterExamStatusDto`, `SessionQuestionPageDto`, `MasterExamAttemptDto`) so contract drift is a compile error, and add a demo test walking start → answer → goto → finish asserting *one* durable completion, a monotonic question index, and frozen answers after finish
3. six Tier-1 screens + `content/` assets + notices seed — **this needs the module move below**
4. Tier-2 disabled rows — `DemoParity` already implements the rule; the demo drawer must consume it and delete its own route vocabulary
5. badge, Home failure injection, expanded tests
6. **expiry bump, last**

### 4.2 The module move — the largest single piece, and the reason C11 is big

**All six Tier-1 screens live in `:app`; `:demo` depends on `:shared` only, so the demo cannot call any of them.** This was discovered late and is recorded in Appendix L. The full blocker list is small:

| Blocker | Files | Fix |
|---|---|---|
| `com.mukhtabir.android.R` | all 12 | → `com.mukhtabir.android.shared.R` (all strings already live in `:shared/res`) |
| `BuildConfig.VERSION_*` | `AboutScreen` only | pass a version label in, or read `PackageManager` |
| `SessionDraftStore` (in `:app`) | `MasterExamsScreen`, `MasterExamsViewModel` | move to `:shared` (context-only local store) |
| `StudyReminders` (in `:app`) | `NoticesScreen` | move to `:shared` |
| `content/*.json` assets | `FullContent` | move to `:shared/assets` |
| ~~`MasterExamService` in notices~~ | — | **done** — both take `LearnerNotices` |

Package names stay identical, so no `:app` import needs rewriting — that is what keeps it tractable.

**A trap:** moving the assets can fail *silently*. `FullContent` reads `assets.open("content/manual.en.json")`; if library assets are not packaged as expected, the Manual screen renders empty instead of crashing. `:shared/assets/font_licenses/` exists but **no Kotlin reads it**, so nothing in the repo proves the mechanism works at runtime. Open the Manual screen in a built app before trusting the move.

### 4.3 The rest

- **C3 adoption**: 15 screens, one designated panel each (Appendix H.3). Visual, needs screenshots.
- **C4b**: 613 call sites → semantic names, then **C4c** deletes the legacy wrappers. **C4c cannot finish before C4a's enum internalisation**, which needs `SharedComponentPreviews.kt` moved from `:app` into `:shared` first (Appendix N.8).
- **C5**: spec written (Appendix O) and smaller than it looked — copy review, snackbar decision, `AppStatusKind` default, skeletons on six screens.
- **C6–C10**: not started; C6 has its route map (Appendix I, 61 routes).

---

## 5. The gates — and why you must not trust them unexamined

Four scripts, all exit-code driven, all runnable with plain Python 3 (no dependencies):

| Gate | Checks | Notes |
|---|---|---|
| `.github/scripts/ui-token-audit.py` | 18 | token values, string parity EN/AR, raw-`.dp` budget |
| `.github/scripts/route-parity.py` | 45 | 61 routes vs guard parity |
| `.github/scripts/symbol-check.py` | 56 | references, overrides, parity, ratchets |
| `.github/scripts/contrast_sim.py` | — | sRGB + Oklab contrast replays |

**Five of these checks were wrong when first written, and every one was caught by fault injection, not review.** The pattern is consistent and worth internalising:

- They under-counted call sites and therefore **over-reported defects**. A scan that missed trailing-lambda calls (`AppHero { ... }`) declared `AppHero` and `StartupLogoScreen` dead — both are live, one is the app's splash screen.
- One missed fully-qualified calls (`com.mukhtabir...NoticesRoute(...)`) and reported **14 live screens unreachable**.
- One required a name to end in `Button`, hiding `AppButtonIcon`.
- One called a helper defined *after* it, and a short-circuit hid the `NameError` until exactly the case the check existed to catch.

**Rule for this codebase: after adding or changing any check, inject a fault and confirm it fails.** Then also confirm it passes on a case you know is live. Green and red both need proof, for opposite reasons. `tools/notes/gate-lessons.md` has the full list with reproductions.

---

## 6. Traps specific to this repository

- **Kotlin forbids an override restating a supertype's default.** That is why the four learner interfaces declare **no** parameter defaults; `QuestionService.cases` keeps `page = 1, size = 20` and interface-typed callers must pass every argument.
- **The interfaces must live in `:shared`**, not `:app` — the demo cannot see `:app`.
- **Do not model Compose `lerp` as linear-light RGB** (24 spurious failures). Use `srgb` + `oklab`, ΔE ≥ 0.02.
- **Feedback tints** are in `ui/components/AppUiPrimitives.kt`, not `ui/theme/`.
- **`NavigationCatalog.kt` is in `:app`** (`app/src/main/.../core/`), not `:shared`.
- **Do not build a general import resolver** (~177 false positives); edit-distance-2 near-miss is the precision ceiling.
- **`route-parity.py` works only because loops are pre-expanded and the count is asserted at 61.** Do not "improve" it.
- **CI will not run this branch**: 14 workflows are `workflow_dispatch` only, gated on `confirm=true` and a non-default branch.
- Heredocs and f-strings bit repeatedly; prefer `write_file` or a quoted `<<'PY'` heredoc with no `.format` (a `[({]` character class contains a brace and every `.format` call raises `ValueError`).

---

## 7. Tools in this repository

`tools/audit/` holds standalone versions of the analyses that produced the numbers in the review. They never fail a build; they print, so a human can see movement. When a number changes, update the matching baseline in `.github/scripts/symbol-check.py`.

| Tool | Answers |
|---|---|
| `tools/audit/inventory.py` | component/route/screen/button/raw-`.dp` counts in one pass (`--dead` lists offenders) |
| `tools/audit/service_call_sites.py` | does a widened screen call a member its interface lacks? (this caught a real break) |
| `tools/audit/palette_nearest.py` | nearest surviving palette per legacy theme; kept *because it was rejected* |

`tools/notes/gate-lessons.md` — the fault-injection log and the mistakes worth repeating to yourself.

---

## 8. Suggested first hour

1. `./gradlew :shared:compileDebugKotlin` — if that alone fails, fix it before touching anything else. Nothing downstream is meaningful until `:shared` compiles.
2. `.github/scripts/symbol-check.py` — the only gate that catches cross-file breakage.
3. Fix the first failing compile, commit, repeat. Do **not** batch: each of the risky edits (Theme extraction, Oklab test, overrides) is independent and easier to diagnose alone.
4. When the app builds, **run the Roborazzi harness and look at the diffs** before doing C3 or C4b. C1 and C2 changed spacing, type and tints across every screen; those baselines do not exist yet, so the first run *is* the review of C1/C2.
5. Then C11 step 2 (the exam fake) — it is the biggest unblocked win and the only dated one.

---

## 9. Honest assessment for whoever picks this up

The static review is thorough and the decision log is genuinely useful, but **the branch is unverified**, and several of its own claims turned out to be wrong when measured a second time (the "engineer-speak copy" that was already plain; the snackbar "used 9×" that is used once; the palette table computed by a parser that mis-read its input; a C4 "migration" for code that was already migrated).

Expect to find one or two more of those in the first day. When you do: correct the appendix in the same commit as the fix, and say plainly that it was wrong. That habit is the only reason the rest of this document is worth trusting.
