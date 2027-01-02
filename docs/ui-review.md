# Mukhtabir Android — Consolidated UI/UX Review

**Branch:** `arena/0a0fdbcb-quiz-android` · **Consolidated:** 2027-01-02
**Sources merged:** **v1** — first-pass review delivered in chat (scores + P0/P1/P2 suggestions) · **v2** — deep file-by-file review (all 339 Kotlin files, resources, demo module).

**Continuing this work?** Read [`HANDOFF.md`](HANDOFF.md) first — build state, what is verified vs merely written, and the traps. Reproducible analyses live in [`../tools/`](../tools/README.md).

This document is the single source of truth. Every finding and every suggestion from both passes appears here exactly once, tagged with where it came from. Where v1 and v2 disagreed, v2 wins and the change is recorded in **Appendix C — Corrections log**.

---

## 0. How to read this document

| Part | What it answers | Use it for |
|---|---|---|
| §1 | Summary + scorecard (v1 → v2 deltas) | Share with stakeholders |
| §2 | What is genuinely strong | Guard against regressions |
| §3 | Three structural causes | Understand *why* it feels the way it does |
| §4 | **Findings register (F/A/B/C/D/E/G, 51 entries)** | The full old + new list, organised by domain |
| §5 | **Master backlog (P0/P1/P2, deduplicated)** | The actual work, in order |
| §6 | Screen-by-screen notes | Per-screen implementation reference |
| §7 | Demo app review (D1–D10) | Demo release prep |
| §8 | Guardrails | What not to break |
| §9 | Verification plan | How to prove it worked |
| App. A | File inventory with verdicts | Coverage proof |
| App. B | Measurements | Reproducible numbers |
| App. C | Corrections & retired claims | v1 claims that v2 fixed |

**Origin tags:** `v1` = first chat review only · `v2` = deep review only · `v1+v2` = both passes, merged · `v1→v2` = v1 raised it, v2 refined/changed it.

**Method (v2):** full read of all Compose sources plus a quantitative token-usage pass. No emulator run — every claim is traceable to a file and line you can open.

**Scope measured:** 339 Kotlin files / 43,863 lines — `:app` 119 UI files (13,745 lines), `:shared` 176 (~16,600), `:demo` 10 (1,907), tests 46. Resources: 1,911 EN / 1,910 AR strings (**100 % translated**), 4 demo assets (1,995 questions, 3.8 MB), 4 `themes.xml` variants, 3 startup animators.

---

## 1. Summary and scorecard

Mukhtabir is built like clinical software: precise, recoverable, bilingual-correct and quiet. That quietness is both its greatest asset (nothing shouts, nothing lies about state) and its biggest limiter (nothing leads the eye either). The distance to a premium feel is not a redesign — it is roughly **14 token values, 3 component decisions, 1 consistency sweep and a demo-content pass**.

### Scorecard: v1 → v2

| Dimension | v1 | v2 | Why it moved |
|---|---|---|---|
| Consistency / system discipline | 9 | **9** | Held. 101 of 119 UI files consume `AppLayoutTokens`; only 71 raw `.dp` outside the token file |
| Accessibility & RTL | 9 | **9** | Held. 29 `heading()` markers, live regions on every async status, 48 dp targets under all compact visuals |
| Elegance (visual craft) | 6 | **5.5** | Down: v2 quantified the compression (`bodySmall` 75 uses vs 28) and found 71 raw dp. Partly offset — v2 found theme *labels* are already good (see App. C) |
| Hierarchy (information design) | 6 | **6** | Held. 81 `AppSection`s, one border weight, elevation used twice in 5,330 lines of components |
| UX / flow clarity | 7 | **7** | Held. Recovery-first Home and frozen results are excellent; spinner 75× and bare-text denials 12× pull it back |
| Demo app | — | **5** | New in v2. Engineering-brilliant, product-thin: 30 % surface, expires in 17 days, no demo identity |

### The three causes (v2 sharpened what v1 described)

1. **The spacing scale bottoms out.** `AppSpacing` = section **4**, card **6/3**, content **3**, pageSection **8**; page gutters **8** (`Theme.kt:112`, `AppUiPrimitives.kt:58`). A card is closer to its neighbour than its text is to its border — grouping reads as texture.
2. **Type is compressed at the top, overloaded at the bottom.** Titles 22/19/17 sp, headlines 34/30/26 sp with **4** uses of any headline role outside a results screen; `bodySmall` (13 sp) does the work of body text **75 times**, and equals `labelSmall` at 13 sp.
3. **Every surface is the same surface.** 81 `AppSection` + ~50 `AppCard`, one 1 dp border, elevation in exactly two places (`AppHero`, `AppActionPanel`). No visual ladder.

---

## 2. Strengths (preserve these)

| # | Strength | Evidence | Origin |
|---|---|---|---|
| S-1 | RTL + Arabic correctness beyond the norm | `directionalIcon()` on every chevron/back; per-paragraph bidi resolution in `NativeTextStyle.kt`; Arabic line-height floors (1.6× body, 1.3× headings) from real font metrics | v1+v2 |
| S-2 | 48 dp targets preserved under compact visuals | `secondaryVisualHeight = 36.dp` inside a 48 dp target (`AppButtons.kt`, `AppUiPrimitives.kt`) | v1+v2 |
| S-3 | Accessibility is load-bearing, not decorative | 29 `heading()`, `liveRegion` on every async status, `stateDescription` on collapsibles/theme tiles, `clearAndSetSemantics` on decorative canvas | v1+v2 |
| S-4 | Recovery-first Home ordering | exam recovery → ordinary recovery → completion error → pending packs → study now (`HomeScreen.kt`) | v1+v2 |
| S-5 | Frozen results / reveal rules | `SessionResultReview` + `FrozenQuestionReview` render snapshots only; recall hides choices until a written answer exists | v1+v2 |
| S-6 | Contract-enforced contrast | `contrastInk` at 4.5/3.0 audited on every derived surface; `NativeContrastTest` guards it | v2 |
| S-7 | Honest write states | `pending`/`uncertain`/`reviewed` flows survive process death; `EditorRecovery`, `SessionDraftStore` | v2 |
| S-8 | Chart accessibility | every chart ships an `AppSection` of equivalent daily values + tap-to-inspect with RTL mirroring (`AnalyticsCharts.kt`) | v2 |
| S-9 | Reading comfort is real | live `QuestionTextCard` + `AnswerChoice` preview with full-screen modal (`ReadingComfortSettings.kt`) | v2 |
| S-10 | Validation ergonomics in authoring | `DraftValidatedField` brings the first invalid field into view and re-focuses it on every failed submit | v2 |
| S-11 | String discipline | 1,911 / 1,910 parity, 100 % translated, the only gap is intentionally `translatable="false"` | v2 |
| S-12 | Demo's failure injection with durable receipts | one-shot failures, idempotent upload receipts, paused-session continuity (`StandaloneDemoTest`) | v2 |

---

## 3. Findings register

51 entries, grouped by domain. Severity: **P0** blocks the "premium" impression · **P1** visible craft damage · **P2** polish. Nothing here is a correctness bug.

### A — Foundations (theme, type, spacing, surfaces)

| ID | Finding | Evidence | Sev | Origin |
|---|---|---|---|---|
| **A01** | Spacing scale too tight; page gutters 8 dp (Material suggests 16), card padding 6/3 dp, section gap 4 dp | `Theme.kt:112-120`, `AppUiPrimitives.kt:58-60` | P0 | v1+v2 |
| **A02** | Type hierarchy inverted: `bodySmall` carries most prose (75 uses vs `bodyMedium` 28, `bodyLarge` 12) | call counts across `app/src` | P0 | v1+v2 |
| **A03** | `bodySmall` (13 sp) and `labelSmall` (13 sp) are the same size — metadata and prose are typographically identical | `Theme.kt:192` | P1 | v1→v2 |
| **A04** | One heading size for two jobs: `headlineSmall` (26 sp) titles both page headings and the Home hero | `AppLayout.kt:98`, `HomeScreen.kt:329` | P0 | v1+v2 |
| **A05** | Headlines effectively unused: 4 `headlineSmall`, 3 `headlineMedium`, 0 `headlineLarge` | call counts | P1 | v2 |
| **A06** | Flat hierarchy: one 1 dp border on every card; elevation exists only on `AppHero` (2 dp) and `AppActionPanel` (2 dp) | `AppLayout.kt:78-92`, `AppHero.kt` | P0 | v1+v2 |
| **A07** | 18 theme variants is a decision tax; default is `IRIS`, so a learner who never opens Appearance gets a brand they did not choose | `AppPreferences.kt:14,78-80` | P1 | v1→v2 |
| **A08** | Radii range 0–12 dp (`CONTRAST`) to 12–34 dp (`BLOSSOM`) — shapes cannot be a shared signature | `ThemeShapes.kt` | P1 | v1+v2 |
| **A09** | Only `WEATHER` gets a compositional identity (vertical gradient background + own feedback palette); the other 17 are recolours | `Theme.kt:203-206` | P2 | v2 |
| **A10** | No single brand accent or signature moment — no rule, glyph or motif that recurs across screens | whole-app read | P2 | v1 |
| **A11** | App background is flat everywhere except one theme; cards therefore rely on borders alone for separation | `Theme.kt:203` | P2 | v2 |

### B — Learning feedback (the study loop)

| ID | Finding | Evidence | Sev | Origin |
|---|---|---|---|---|
| **B01** | Choice feedback too subtle: correct tint .075, incorrect .06, selected .08 | `AppUiPrimitives.kt:39-41` | P0 | v1+v2 |
| **B02** | Answered rows get a 1 dp border while merely *selected* rows get 2 dp — priority inverted | `AppUiPrimitives.kt:104-108` | P1 | v2 |
| **B03** | Answer state is colour-only; no check/cross glyph | `QuestionCards.kt` | P1 | v2 |
| **B04** | On results, "your answer" and "correct answer" sit in separate chips while the generic details section is *expanded* and the explanation is above it | `SessionResultReview.kt` | P1 | v2 |
| **B05** | Confidence is a required step but lives inside a collapsible `AppSection` labelled "Confidence prompt" | `LearningSelectors.kt` | P1 | v1→v2 |
| **B06** | Quiz setup is four collapsible cards (mode → count → scope → source) — up to 6 taps to start | `QuizSetupContent.kt` | P1 | v1→v2 |
| **B07** | Pause competes with Next in the same action row instead of living in the session header | `QuizSessionChrome.kt` | P2 | v1→v2 |

### C — State, feedback and loading

| ID | Finding | Evidence | Sev | Origin |
|---|---|---|---|---|
| **C01** | Four idioms express failure: `AppStatus`, `ErrorState`, `AppBanner`, `AppRecoveryPanel` | `AppStatus.kt`, `ErrorState.kt`, `AppPresentation.kt` | P1 | v2 |
| **C02** | Recovery copy is engineer-speak ("write-unknown", "The refresh response was interrupted") so genuine safety engineering is invisible | `shared/res/values/strings.xml` | P1 | v1→v2 |
| **C03** | `AppRecoveryPanel` renders up to four peer buttons — the widest, least scannable component on Home | `AppPresentation.kt` | P1 | v1→v2 |
| **C04** | Transient successes render inline as `AppStatus(SUCCESS)` (shifting layout) while Snackbar is referenced only 9× app-wide | grep across `app/src` | P2 | v1→v2 |
| **C05** | Loading is a 3-dot spinner 75× with zero skeletons; Home fans out to 6 services and first paint is greeting + spinner | `AppLoadingIndicator.kt`, `DashboardViewModel.kt` | P1 | v1→v2 |
| **C06** | Chart "tap to inspect" hint permanently occupies a line even after the learner has used it | `AnalyticsCharts.kt` | P2 | v2 |

### D — Navigation

| ID | Finding | Evidence | Sev | Origin |
|---|---|---|---|---|
| **D01** | 4 tabs promise simplicity; the drawer delivers 8 sections / ~40 destinations | `AppDestinationCatalog.kt`, `AppDrawerContent.kt` | P0 | v1+v2 |
| **D02** | Bookmarks appears as both a primary tab and a drawer row | `AppDestinationCatalog.kt` | P1 | v1+v2 |
| **D03** | No count badges (due now / mistakes open / fragile) although every count already exists | `AppDrawerItem` has no badge slot | P1 | v1+v2 |
| ~~D04~~ | **WITHDRAWN (v2 was wrong).** Capability filtering already happens upstream in `NavigationCatalog.visibleFor(user)` (5 extra per-route guards), and `AppDrawerContent.kt:78` already skips empty sections (`if (rows.isNotEmpty())`). Empty folders cannot render | `NavigationCatalog.kt:8`, `AppDrawerContent.kt:78` | — | v2 → corrected |
| **D05** | 56 nav routes vs 4 tabs — the mismatch is structural, not cosmetic | `AppNavGraph.kt` | P1 | v2 |

### E — Consistency and idioms

| ID | Finding | Evidence | Sev | Origin |
|---|---|---|---|---|
| **E01** | Permission denied is a bare `Text("Forbidden")` with no page frame in **12 screens** — the only place the design system is bypassed | `ActiveAccountsScreen:81`, `AdminAccountScreen:61`, `OperatorTools:102`, `ContentManagementScreen:58`, `ManagedContentScreen:72`, `TagManagementScreen:163`, `ExamDraftLibrary:259`, `ExamResultsPicker:25`, `ExamReviewScreen:201`, `AuthoringDraftsScreen:36`, `ExamCsvScreen:51`, `TransferScreen:81` | P0 | v2 |
| **E02** | Hardcoded rank colours bypass the theme | `GroupsScreen.kt:265-267` | P2 | v2 |
| **E03** | 116 raw `.dp`; 45 legitimately in the token file, ~71 scattered across 24 files | grep | P2 | v2 |
| **E04** | Three selector idioms coexist (chips / radio lists / exposed dropdown) with no documented rule | `AppModeSelector`, `AppFilterOptions`, `AppSelectField` | P2 | v2 |
| **E05** | 68 confirmation dialogs; `AppConfirmationButton(destructive=…)` exists but is barely used | `AppUiPrimitives.kt:153` | P2 | v2 |
| **E06** | `AppTextButton` is used for real actions *and* dismissals, flattening the action hierarchy | broad usage | P2 | v1 |
| **E07** | `NoticesScreen` mixes reading announcements with configuring study reminders | `NoticesScreen.kt` | P2 | v2 |
| **E08** | `AboutScreen` is 7 unformatted `Text` lines — the only unstyled screen | `AboutScreen.kt` | P2 | v2 |
| **E09** | Settings nests Appearance → Theme → picker → Reading (three levels for one intent) and has no search | `LearnerSettings.kt` | P2 | v1+v2 |

### F — Screen structure

| ID | Finding | Evidence | Sev | Origin |
|---|---|---|---|---|
| **F01** | Home hero label changes with state (Practice / Study now / Offline / Library / Master exams) — the screen's most prominent word changes meaning | `HomeScreen.kt` | P0 | v1+v2 |
| **F02** | Home uses two eager-load strategies (Tips forced, Overview force-expanded) | `HomeScreen.kt` | P2 | v2 |
| **F03** | Bookmarks / Mistakes / Fragile / History are four separate implementations of one paged-list template | 4 files, ~950 lines | P1 | v2 |
| **F04** | Planner edit mode replaces the overview in the same column and Save sits below the conflict card | `PlannerScreen.kt` | P1 | v2 |
| **F05** | `QuestionListCard` shows up to 5 metadata chips above a 3-line question — metadata outweighs content | `QuestionListCard.kt` | P1 | v2 |
| **F06** | Question selection renders as a checkbox labelled with the question id *above* the question text | `QuestionListCard.kt` | P2 | v2 |
| **F07** | Library filters lack an active-count badge; the page subtitle repeats card content | `QuestionLibraryScreen.kt` | P2 | v1 |
| **F08** | Practice setup uses mode chips only; no descriptions or per-mode question counts | `PracticeLauncher.kt` | P2 | v1 |
| **F09** | `EmptyState` uses one generic icon everywhere; no domain icons (library / mistakes / bookmarks / offline) | `EmptyState.kt` | P2 | v1 |
| **F10** | At 200 % text the editor heading action stacks below the title, so Save drifts far from the last field | `QuestionEditorScreen.kt` | P1 | v2 |
| **F11** | Unsynced offline packs are visually identical to normal rows | `OfflineStudyScreen.kt` | P1 | v2 |
| **F12** | The densest screens (Permissions 401, Content management 250, Tag management 251) inherit the tightest spacing — walls of rows | `PermissionsScreen.kt` et al. | P1 | v2 |
| **F13** | Chart heights are fixed (120/90/160 dp) regardless of column width | `AnalyticsCharts.kt` | P2 | v2 |
| **F14** | No onboarding; recovery states appear without ever having been explained | whole app | P2 | v1 |

### G — Demo app (`:demo`, 10 files, 1,907 lines)

| ID | Finding | Evidence | Sev | Origin |
|---|---|---|---|---|
| **G01** | ⚠️ Expires **2027-01-19** — 17 days from today — and the expired screen is a dead end (no reset, no CTA, no branding) | `DemoExpiry.kt:6`, `DemoActivity.kt` | P0 | v2 |
| **G02** | Exercises ~30 % of the product: 14 destinations; no master exams, knowledge, cases, groups, notices, authoring, admin, device sessions, transfer, Help/Manual/About, change password | `DemoShell.kt` | P0 | v2 |
| **G03** | Sample history is one day old (1 completion, 3 questions) so the streak heatmap is one column and the analytics line is a dot | `DemoFixtures.seed()` | P0 | v2 |
| **G04** | 1,495 of 1,995 questions are "medium" (3 of 4 assets lack difficulty), 2 of 4 lack categories, none has `verified` — difficulty filters and analytics look broken | assets + `DemoFixtures.loadQuestions` | P0 | v2 |
| **G05** | The demo's best feature (failure injection) is a drawer row under Account, two taps deep | `DemoShell.kt` | P1 | v2 |
| **G06** | Nothing on screen says "demo"; screenshots are indistinguishable from real learner data | demo strings | P1 | v2 |
| **G07** | `demoDrawerDestinations` filters to 14 routes → ~3 sections, so the demo cannot validate the production drawer (the screen that most needs it) | `DemoShell.kt:73-75` | P1 | v2 |
| **G08** | Reset and language change both recreate the activity with `CLEAR_TASK`, replaying the splash and discarding the nav stack | `DemoActivity.restart()` | P2 | v2 |
| **G09** | Zero Compose UI tests in `:demo` while `:app`/`:shared` have four interaction suites | `app/src/demo/test` | P1 | v2 |
| **G10** | Demo friction: 409 on re-start when a paused session exists; `studyNow()` order is non-deterministic; four failure switches can be armed at once; reset copy doesn't warn about the restart | `DemoSessions`, `DemoCatalog`, `DemoConnections` | P2 | v2 |

---

## 4. Master backlog

Every suggestion from both passes, deduplicated and ordered. Nothing from v1 was dropped; items v2 superseded are marked.

### P0 — highest elegance-per-line

| ID | Action | Covers | Origin | Effort | Files |
|---|---|---|---|---|---|
| **B01** | **Spacing bump** — page 8→16 dp, pageSection 8→16, section 4→12, card 6→12, denseCard 4→10, content 3→8, cardVertical 3→10, denseCardVertical 2→8 | A01 | v1+v2 | S (2 files, app-wide) | `Theme.kt`, `AppUiPrimitives.kt` |
| **B02** | **Type promotion** — prose `bodySmall`→`bodyMedium` in ~20 hot spots; `bodySmall` 13→14 sp; hero + emphasis page titles → `headlineMedium` | A02, A03, A04, A05 | v1+v2 | M | `Theme.kt` + ~20 screens |
| **B03** | **Feedback strength** — correct .075→.16, incorrect .06→.14, selected .08→.12; answer border 1→2 dp; add ✓/✗ glyph | B01, B02, B03 | v1+v2 | S | `AppUiPrimitives.kt`, `QuestionCards.kt` |
| **B04** | **`AppDeniedState`** — one component (page heading + prominent empty state + Back), replace all 12 bare forbidden texts | E01 | v2 | S | new + 12 files |
| **B05** | **Stable Home hero label** — fixed anchor ("Today's practice"), changing text moves to subtitle + CTA | F01 | v1+v2 | S | `HomeScreen.kt` |
| **B06** | **Drawer to 5 capability-filtered sections** — Learn / Review / Exams / Account / Tools(collapsed, capability-gated); drop Bookmarks duplication; add count badges | D01, D02, D03, D04, D05 | v1+v2 | M | `AppDestinationCatalog.kt`, `AppDrawerContent.kt`, `AppDrawer.kt` |
| **B07** | **Demo release readiness** — bump `lastDay`; make the expired screen useful; seed 21-day history; back-fill category/difficulty/verified; surface failure injection on Home; add a demo badge | G01, G02, G03, G04, G05, G06 | v2 | M | `DemoExpiry.kt`, `DemoFixtures.kt`, assets, `DemoShell.kt` |
| **B08** | **Default theme `SYSTEM`**; curate picker to 6 with the existing "More themes" disclosure | A07 | v1→v2 | S | `AppPreferences.kt`, `AppThemePicker.kt` |

### P1 — the craft pass

| ID | Action | Covers | Origin | Effort | Files |
|---|---|---|---|---|---|
| **B09** | **Two-level surfaces** — `AppCard` (flat, bordered) vs `AppPanel` (tonal/raised, one per screen) + explicit elevation ramp page 0 → card 1 → panel/hero 2 → sheet 8 | A06, A11 | v1+v2 | M | `AppLayout.kt` + ~10 screens |
| **B10** | **Expand short sections by default** — anything under ~4 lines (explanations, source, associations); keep collapsing for long forms | A06 (part), B04 | v1→v2 | S | `AppLayout.kt` call sites |
| **B11** | **One recovery surface, one success channel** — single `AppRecoveryPanel` with plain-language copy + a "Details" disclosure; move transient successes to the shell Snackbar | C01, C02, C03, C04 | v1+v2 | M | `AppPresentation.kt`, `ErrorState.kt`, strings |
| **B12** | **Skeleton loading** for Home hero + Today tiles, Library, History; keep the spinner elsewhere; respect reduced motion | C05 | v1→v2 | S | new `AppSkeleton.kt` + 3 screens |
| **B13** | **Claim the hero** — saturated hero container, distinct heading role, one accent rule; a hero-shaped signature | A04, A10 | v1+v2 | S | `AppHero.kt`, `HomeScreen.kt` |
| **B14** | **Radius clamp** — containers ≤20 dp, controls ≤12 dp across all 18 themes | A08 | v1→v2 | S | `ThemeShapes.kt` |
| **B15** | **Quiz flow** — Pause → header icon; confidence → always-visible segmented control; setup 4 cards → 2 steps | B05, B06, B07 | v1→v2 | M | `QuizScreen.kt`, `QuizSetupContent.kt`, `QuizQuestionContent.kt`, `QuizSessionChrome.kt` |
| **B16** | **Answer comparison row** — your answer vs correct answer in one row above the explanation; expand details only when a reflection exists | B04 | v2 | S | `SessionResultReview.kt` |
| **B17** | **`AppPagedQuestionList`** extraction across Bookmarks / Mistakes / Fragile / History | F03 | v2 | M | 4 screens + new component |
| **B18** | **Planner** — keep the plan summary pinned above the editor; Save to a pinned footer | F04 | v2 | S | `PlannerScreen.kt` |
| **B19** | **`QuestionListCard`** — 2 metadata chips (category · difficulty); unverified becomes a leading dot; selection into the trailing slot | F05, F06 | v2 | S | `QuestionListCard.kt` |
| **B20** | **Dense admin rows** — `AppDenseListRow` (label left, state chip right, 48 dp) for Permissions / Content / Tags | F12 | v2 | S | new + 3 screens |
| **B21** | **Editor footer** — pinned Save + unsaved indicator; heading action keeps Preview only | F10 | v2 | S | `QuestionEditorScreen.kt` |
| **B22** | **Offline sync banner** + distinct glyph on unsynced packs | F11 | v2 | S | `OfflineStudyScreen.kt` |
| **B23** | **Demo parity** — mirror the 5-section drawer with disabled "not in demo" rows; add one Compose UI test for the demo shell | G07, G09 | v2 | M | `DemoShell.kt`, new test |

### P2 — polish and identity

| ID | Action | Covers | Origin |
|---|---|---|---|
| **B24** | Limit `AppTextButton` to dismissals/secondary links; real actions become buttons | E06 | v1 |
| **B25** | Domain icons for `EmptyState` (library / mistakes / bookmarks / offline / search) | F09 | v1 |
| **B26** | Library: active-filter count badge; page-only subtitle | F07 | v1 |
| **B27** | Practice setup: mode cards with one-line descriptions and per-mode question counts | F08 | v1 |
| **B28** | Settings: search + merge Appearance/Theme/Reading into one section | E09 | v1+v2 |
| **B29** | Move study-reminder controls from Notices to Settings → Notifications | E07 | v2 |
| **B30** | `AboutScreen` brand block + `AppCard` rows | E08 | v2 |
| **B31** | `AppDataColors.rankGold/Silver/Bronze`; delete hardcoded colours | E02 | v2 |
| **B32** | Token sweep of ~20 structural raw dp (`EmptyState` 72, `LoginScreen` 96, `AppThemePicker` 72, scroll indicator, loading indicator, chart geometry) | E03 | v2 |
| **B33** | Document the selector rule in `native-ui.md` (±3 chips, 4–8 radios, 9+ sheet/dropdown) and enforce in review | E04 | v2 |
| **B34** | Audit the 68 dialogs; adopt `AppConfirmationButton(destructive=…)` consistently | E05 | v2 |
| **B35** | Per-theme composition — background treatment for all themes, not just WEATHER | A09 | v2 |
| **B36** | Brand signature — accent rule under page headings, hero entry motion | A10 | v1 |
| **B37** | Charts — aspect-ratio heights; dismiss the inspect hint after first use | C06, F13 | v2 |
| **B38** | Home — one eager-load strategy (expand = fetch) | F02 | v2 |
| **B39** | 3 coach marks on first Home visit (one per recovery type), dismissible, never repeated | F14 | v1 |
| **B40** | Demo reset keeps its place instead of recreating; single "inject failure" scenario picker; warn about the restart in copy | G08, G10 | v2 |

### Coverage check — every v1 suggestion accounted for

| v1 item | Where it landed |
|---|---|
| P0.1 Bump spacing | **B01** |
| P0.2 Strengthen hero | **B13** (+ A04 in B02) |
| P0.3 Stabilise Home hero label | **B05** |
| P0.4 Simplify drawer 8→5, remove Bookmarks dup, add badges | **B06** |
| P1.1 Cut themes to 6, limit radii | **B08** (themes) + **B14** (radii) |
| P1.2 Single brand accent | **B13** + **B36** |
| P1.3 Elevation scale | **B09** |
| P1.4 Choice tint .12–.15 + 1.5–2 dp border | **B03** (v2 refined to .14–.16 and 2 dp) |
| P1.5 Limit `AppTextButton` | **B24** |
| P1.6 Domain `EmptyState` icons | **B25** |
| P2.1 Practice mode cards w/ descriptions + counts | **B27** |
| P2.2 Quiz Pause icon + confidence segmented control | **B15** |
| P2.3 Library filter badge + page-only subtitle | **B26** |
| P2.4 Settings search + Reading section | **B28** |
| P2.5 Single recovery panel + plain copy + Snackbar | **B11** |
| P2.6 3 coach marks | **B39** |
| P2.7 Skeleton loading for Home | **B12** (extended to Library, History) |

---

## 5. Screen-by-screen

### 5.1 Launch & auth
`StartupBrand` (650 ms scale 0.92→1 + RTL clip sweep, max 224 dp) is the app's only true brand moment and is genuinely good. `AppLaunchLayout` (520 dp form width, IME padding) is correct. `LoginScreen` centres a 96 dp tinted wordmark, tagline, then a card with 20 dp padding — **the app's only 20 dp value**; the tagline sits on `background` while the card sits on `surface`, so the lockup reads slightly disconnected. → B01 + B09.

### 5.2 Home (`HomeScreen.kt`, 528 lines)
Recovery-first structure is right: greeting + streak chip + refresh → hero (single CTA, optional 112 dp ring) → secondary text actions → Today (due / mistakes / fragile) → Overview, Exams, Recent, Activity, Tips as collapsible `DashboardCard`s in a 1–2 column grid.
Issues: hero label instability (F01 → B05); inconsistent eager loading (F02 → B38); first paint is a spinner (C05 → B12).

### 5.3 Library & detail (`QuestionLibraryScreen` 329, `QuestionLibraryComponents` 193, `QuestionDetailScreen` 243)
Filter chips → `QuestionListCard` list (chevron, 3-line clamped markdown, 120 dp image cap, metadata chips) → selection footer pinned at ≥420 dp × fontScale → split pane at ≥900 dp. The selection/practice footer is a strong, reusable pattern.
Issues: metadata density (F05 → B19); checkbox placement (F06 → B19); filter badge + subtitle (F07 → B26).

### 5.4 Quiz (`QuizScreen` 476 + `QuizViewModel` 1 793 + 14 supporting files)
The strongest flow in the app: pinned setup/results at ≥420 dp, 600 ms auto-advance gated by preference, recall pre-answer gate, bilingual comparison, confidence + reflection captured at reveal, stable-width clock, question map, finish sheet.
Issues: confidence hidden behind a disclosure (B05 → B15); up to 6 taps to start (B06 → B15); Pause in the action row (B07 → B15).

### 5.5 Results & review (`LearningPresentation` 277, `SessionResultReview`, `FrozenQuestionReview`)
Frozen snapshots only, split-pane review ≥900 dp, bottom-sheet reader below. The details section is expanded while the answer comparison is scattered (B04 → B16).

### 5.6 Bookmarks / Mistakes / Fragile / History (~950 lines total)
Four implementations of one template: load → empty/error → list → pagination, all with `AppPracticeFooter`. `LearnerSectionSwitcher` (52 lines) proves shared chrome works. → B17.

### 5.7 Analytics & Activity (`AnalyticsScreen` 252, `AnalyticsCharts` 214, `ActivityScreen` 138, `AppActivityCalendar` 196)
Best-in-class chart accessibility (RTL mirroring, tap-to-inspect, parallel daily-values section, decorative canvas hidden from AT). Fixed heights and a permanent hint are the only craft issues (F13, C06 → B37).

### 5.8 Planner (`PlannerScreen` 284, `PlannerViewModel` 283)
Draft/conflict/restore with draft-vs-server comparison is exactly right. Edit mode replacing the overview, and Save below the conflict card, are the problems (F04 → B18).

### 5.9 Offline study (`OfflineStudyScreen` 456)
Frozen-time + receipt model is the most impressive engineering in the repo, surfaced honestly. Unsynced packs look like ordinary rows (F11 → B22).

### 5.10 Profile / Settings / About / Manual
`ProfileScreen` 190, `LearnerSettings` 89 (6 collapsible sections), `ReadingComfortSettings` 143 (live preview + full-screen modal — excellent), `FullContent` (HTML manual through `AndroidView`, Arabic-normalising search).
Settings nests three levels for one intent and has no search (E09 → B28). `AboutScreen` is the only unstyled screen (E08 → B30).

### 5.11 Authoring
`QuestionEditorScreen` 331 + 566-line VM, `MarkdownField` 135 (14 actions, memory-only cursor), `ExamDraftLibrary` 344, `MasterExamEditorScreen` 254 + 674-line VM. Validation ergonomics beat most commercial editors. Save drifting far from the last field at 200 % text is the flaw (F10 → B21).

### 5.12 Ops / admin (13 screens, ~2,400 lines)
`PermissionsScreen` (401 lines of dense policy, still scannable) is a genuine information-design achievement. But all 12 bare-text denials live here (E01 → B04) and the densest screens inherit the tightest spacing (F12 → B20 + B01).

### 5.13 Knowledge / Cases / Groups / Categories / Notices
Knowledge map has filters + mastery bars; cases list their ordered questions; `GroupsScreen` owns the only hardcoded colours (G/E02 → B31); Categories has inline icon/colour pickers with live chips; Notices mixes reading with reminder config (E07 → B29).

---

## 6. Demo app (`:demo`, 10 files, 1,907 lines)

A separate installable APK (`com.mukhtabir.android.demo`, no `INTERNET` permission — verified by test), sealed `AtomicFile` store, real failure injection, own expiry gate. Impressive as an artifact, under-sold as a demo of the product.

| ID | Finding | Action |
|---|---|---|
| **D1** | Expires 2027-01-19 (17 days); expired screen is a dead end | Bump `lastDay`; wordmark + "ended on …" + "Get the current version" + "Browse sample questions" |
| **D2** | ~30 % of the product reachable (14 destinations) | Seed + enable one assigned exam, one notice, one knowledge object, one case, one group; surface Help/Manual (assets already ship) |
| **D3** | One-day sample history → broken-looking analytics | Deterministic 21-day ramp (45–85 % accuracy, 2 rest days, 6-day current streak), fixed seed |
| **D4** | 1,495/1,995 questions "medium"; 2 of 4 assets lack categories; none has `verified` | Back-fill via a small JSON script |
| **D5** | Failure injection hidden under Account | Home demo strip (online/offline + "fail next") gated to the demo flavour; hide `onOpenAssignedExam`/`onOpenExam` dead CTAs |
| **D6** | No demo identity on screen | Demo chip in the drawer header + "Sample data" strip on Home |
| **D7** | Filtered drawer can't validate production scale | Mirror the 5-section structure with disabled "not in demo" rows |
| **D8** | Reset/language both `CLEAR_TASK` to splash | Reset stays in place; only locale recreates |
| **D9** | No Compose UI test in `:demo` | One Robolectric test: open drawer, navigate 3, arm a failure, assert banner + recovery |
| **D10** | 409 on re-start with a paused session; non-deterministic `studyNow()` order; four switches armable at once; reset copy silent on restart | Single scenario picker; deterministic ordering; copy fix |

---

## 7. Guardrails — do not lose these

1. **Recovery ordering on Home** is a safety contract, not a layout choice.
2. **Frozen results** — `SessionResultReview`/`FrozenQuestionReview` must keep rendering snapshots, never live service data.
3. **Contrast enforcement** — `contrastInk` at 4.5/3.0 and `NativeContrastTest` are load-bearing; every tint change re-runs them.
4. **48 dp targets under compact visuals** — `secondaryVisualHeight = 36.dp` inside a 48 dp target is the pattern.
5. **Arabic line-height floors** (1.6× body, 1.3× headings) and `labelMinimumRatio` computed from real font metrics.
6. **Chart semantics** — the parallel daily-values section beside every chart survives any height change.
7. **One scroll owner per surface** — `AppBottomSheet` and detail panes deliberately bound their own scroll.
8. **Write-unknown honesty** — never optimistically clear a pending write; the demo tests exist to protect this.

---

## 8. Verification plan

- `./gradlew :shared:testDebugUnitTest :app:testDebugUnitTest :demo:testDebugUnitTest` — the interaction suites cover 48 dp targets, headings, live regions and RTL mirroring; the spacing bump surfaces any layout assumption that breaks.
- Manual matrix after P0: 360×640 at fontScale 1.0 and 2.0, AR + EN, light + dark + `CONTRAST`, one phone and one tablet (rail ≥600 dp, split ≥900 dp).
- Re-check specifically: drawer pinning at `drawerPinnedMinHeight`, session pinned layout at `sessionPinnedMinHeight`, chip `FlowRow` wrapping now that `content = 8.dp`, and the `PullToRefresh` threshold after `pageInsets` grows.
- Demo after B07: difficulty chips show three non-zero buckets; streak heatmap shows ≥14 columns; expired screen offers a path forward.

---

## Appendix A — File inventory and verdicts

### Theme (9 files)
`Theme.kt` (226) — strong palette + contrast engine; spacing and type scale are the fixes · `ThemeShapes.kt` (47) — good semantic mapping, radii unbounded · `AppFonts.kt` (56) — correct variable/static handling · `SuggestedColors.kt` (93) — full schemes, legacy product-named constants · `PreferenceColors.kt` (48) — derived containers, contrast-audited · `ReadingComfort.kt` (37) — excellent · `ThemeLabels.kt` (28) — labels already user-friendly · `AppDataColors.kt` (28) — needs rank colours · `NativeContrast.kt` (20) — the reason text is never unreadable.

### Components (70 files, 5,330 lines)
Healthy: `AppLayout`, `AppButtons`, `AppHero`, `AppPresentation`, `LearningPresentation`, `LearningQuestionReader`, `LearningSelectors`, `LearningLabels`, `QuestionCards`, `QuestionListCard`, `QuestionImage`, `QuestionContext`, `BilingualQuestionComparison`, `FrozenQuestionReview`, `SessionResultReview`, `AppStatus`, `EmptyState`, `ErrorState`, `AppLoadingIndicator`, `AppProgressBar`, `AppActivityCalendar`, `AppScrollIndicator`, `AppBottomSheet`, `AppMenus`, `AppFilterOptions`, `AppSearchPicker`, `AppTextField`, `MarkdownText`, `MarkdownField`, `MarkdownExtensions`, `AuthoringFields`, `AuthoringQuestionPreview`, `EditorSectionsMenu`, `EditorRecoveryControls`, `OperatorReport`, `AppDrawer`, `AppBackBar`, `AppLaunchLayout`, `AppMotion`, `AppHaptics`, `AppDateField`, `AppCategoryField`, `CategoryIcons`, `ClinicalCaseContext`, `LocaleChoices`, `DirectionalIcon`, `NativeTextStyle`, `LifecycleState`, `ScreenBusyEffect`, `BlockedBackHandler`, `RefreshOnResume`, `PullToRefresh`, `PagedLearningQuestions`, `PracticeLauncher`, `LearnerSectionSwitcher`, `QuestionLanguageSelector`, `LearningQuestionChips`, `StartupBrand`, `AppWritingText`, `ChoiceVisualState`, `IconLookup`, `MaterialIcons`, `SharedComponentPreviews` (179 — the design-system reference screen; keep it current).
Needing change: `AppUiPrimitives` (tokens, tints), `AppLayout` (surface levels), `AppPresentation` (recovery panel), `QuestionCards` (feedback), `EmptyState` (message size, icons), `AppThemePicker` (curation), `AppDrawer` / `AppDrawerContent` (sections, badges).

### Learner screens `:shared` (34 files)
Home 528 · Library 329 + 193 + 295 VM · Detail 243 + 147 VM · Quiz 476 + 1 793 VM + 284 + 187 + 118 + 131 + 230 + 290 + 84 + 65 + 112 + 88 + 66 + 41 · Bookmarks 350 · Mistakes 197 · Fragile 191 · History 215 + 197 · Analytics 252 + 214 + 138 + 113 + 52 · Planner 284 + 283 + 36 + 31 · Offline 456 + 383 · Profile 190 + 101 · Settings 89 + 143 · Tips 62 · Feedback 191 + 161.

### `:app` screens (119 files)
Auth 4 (135 / 261 / 208 / 225) · Root 3 (`MukhtabirApp` 202) · Navigation 4 (`AppNavGraph` 620) · Questions/authoring 7 (331 + 566 VM) · Master exams 9 (391, 254, 674 VM, 346, 344) · Admin 11 (173, 184, 401, 250, 335, 251, 248, 203, 206, 244, 153, 147, 110, 164, 215) · Knowledge/cases 5 (204, 110, 194, 131, 123, 41) · Groups 285 · Categories 296 · Notices 117 · Sessions 2 · Transfer 3 (484 + 362 + 59) · About/manual 2 · Settings 4 · Previews 179.

### Demo (10 files)
`DemoActivity` 201 · `DemoShell` 296 · `DemoStore` 235 · `DemoSessions` 190 · `DemoProgress` 165 · `DemoCatalog` 146 · `DemoFixtures` 99 · `DemoOffline` 65 · `DemoExpiry` 17 · `StandaloneDemoTest` 493 (domain only).

---

## Appendix B — Measurements

| Metric | Value |
|---|---|
| Kotlin files / lines | 339 / 43,863 |
| UI files consuming `AppLayoutTokens` | 101 |
| Raw `.dp` outside the token file | ~71 (in 24 files) |
| `AppSection` / `AppCard` / `AppPageHeading` | 81 / ~50 / 43 |
| `AppConfirmationDialog` / `AppBottomSheet` / `AlertDialog` | 68 / 11 / 1 |
| `AppLoadingIndicator` / `PullToRefresh` | 75 / 12 |
| `LazyColumn` / `verticalScroll` / `LazyVerticalGrid` | 39 / 27 / 1 |
| `heading()` semantics | 29 |
| Snackbar references | 9 |
| `bodySmall` / `bodyMedium` / `bodyLarge` | 75 / 28 / 12 |
| `headlineSmall` / `headlineMedium` / `headlineLarge` | 4 / 3 / 0 |
| Theme variants / shape extremes | 18 / 0–34 dp |
| String parity EN/AR | 1,911 / 1,910 (100 % translated) |
| Demo questions / assets | 1,995 / 3.8 MB |
| Nav routes / primary tabs | 56 / 4 |
| Elevation uses | 2 (`AppHero`, `AppActionPanel`) |

---

## Appendix C — Corrections log (v1 claims revised by v2)

| v1 claim | v2 finding | Resolution |
|---|---|---|
| "17 themes" | `ThemePreference` has **18** entries (incl. `SYSTEM`) | Backlog uses 18; `SYSTEM` becomes the default (B08) |
| "Themes have non-medical names — Food Delivery, Fitness Tracker, Weather" | **False at the UI level.** Labels render as Terracotta (`theme_food_delivery`), Lime (`theme_fitness_tracker`), Sky (`theme_weather`), Sage, Plum (`shared/res/values/strings.xml:1218-1222`). Only the enum constants carry legacy product names | Downgraded from a UX defect to a code-clarity task: rename constants to `TERRACOTTA`/`LIME`/`SKY`/`SAGE`/`PLUM` with a stored-preference migration. Not in the backlog as a UX item |
| "No elevation anywhere" | Elevation exists, exactly twice: `AppHero` and `AppActionPanel`, both 2 dp | Restated as "one elevation plane, used twice in 5,330 lines of components" (A06) |
| "Choice tint .06–.08 → raise to .12–.15, border 1.5–2 dp" | Measured values are correct; the selection border is already 2 dp while the *answer* border is 1 dp | Refined to .14–.16 tints and answer border 2 dp (B03) — the inversion (B02) was the missed finding |
| "Radii should be ~8–20 dp" | Two roles matter: containers and controls | Split: containers ≤20 dp, controls ≤12 dp (B14) |
| "Cut themes to 6" | Agreed, and v2 located the existing "More themes" disclosure that makes it cheap | Kept as B08, effort S not M |
| "Elegance 6/10" | Quantified compression + 71 raw dp | Revised to **5.5/10**, partly offset by the naming correction |
| "Scorecard has 5 dimensions" | Demo app deserves its own | Added a 6th dimension at **5/10** |

**Nothing else from v1 was retracted.** All 16 v1 suggestions map to a backlog item (see the coverage table in §4).

---

## Appendix D — Decision log

Complete — all 40 items decided. Status: **Approved** = build it · **Adjusted** = build with the change noted · **Deferred** = keep documented, not building now · **Skipped** = withdrawn.

| ID | Item | Decision | Note |
|---|---|---|---|
| B01 | Spacing scale | **Adjusted** | Softer bump: page 12, pageSection 12, section 10, card 10/8, content 6 (not 16/16/12/12/8) |
| B02 | Type hierarchy | **Approved** | All three parts: prose→bodyMedium, bodySmall 13→14 sp, hero/emphasis → headlineMedium |
| B03 | Learning feedback | **Approved** | Tints .16/.14/.12, answer border 2 dp, ✓/✗ glyph |
| B04 | Permission denied | **Approved** | Build `AppDeniedState`, replace all 12 call sites |
| B05 | Home hero label | **Adjusted** | Fixed title ("Today's practice"); state moves to subtitle + CTA, not an overline |
| B06 | Drawer restructure | **Approved** | 5 capability-filtered sections + drop Bookmarks duplicate + count badges |
| B07 | Demo readiness | **Adjusted** | Content + discoverability only (21-day seed, asset back-fill, failure injection on Home, demo badge). **Expiry deferred to a release gate** — no demo users today, so `lastDay` must be bumped before any hand-off. Demo work demoted to the end of the execution queue |
| B08 | Theme default + picker | **Approved** | SYSTEM default + curate picker to 6 |
| B09 | Surface levels | **Approved** | `AppPanel` + elevation ramp + one panel per screen |
| B10 | Collapsible sections | **Adjusted** | Targeted call-site expansion of short sections; `AppSection` default unchanged |
| B11 | Failure/success messaging | **Approved** | One panel shape + plain EN/AR copy + Snackbar channel |
| B12 | Skeleton loading | **Approved** | Home + Library + History |
| B13 | Hero identity | **Approved** | Deeper hero surface + recurring accent rule (contrast re-check required) |
| B14 | Radius clamp | **Approved** | All 18 themes: containers ≤ 20 dp, controls ≤ 12 dp |
| B15 | Quiz flow | **Approved** | Pause → header icon, confidence → segmented, setup → 2 steps. Highest regression risk: run full quiz suites |
| B16 | Results comparison row | **Deferred** | Keep in the backlog as a later polish item |
| B17 | Duplicate list screens | **Approved** | Extract `AppPagedQuestionList`, migrate all four |
| B18 | Planner layout | **Approved** | Pinned summary + pinned Save footer |
| B19 | Library card density | **Approved** | 2 chips, unverified dot, selection to trailing slot |
| B20 | Dense admin rows | **Approved** | `AppDenseListRow` on Permissions + Content + Tags |
| B21 | Editor footer | **Approved** | Pinned Save + unsaved indicator; heading keeps Preview |
| B22 | Offline sync visibility | **Approved** | Summary banner + row glyph |
| B23 | Demo parity | **Adjusted — expanded** | Demo becomes a **faithful mirror**: unavailable actions rendered *disabled* rather than absent, drawer 1:1 with production, **substantially expanded test coverage**. Likely needs a broader demo capability set so operator screens render against sample data |
| B24 | Button hierarchy | **Adjusted** | Instead of a doc rule: **more semantic components** — `AppPrimaryButton`, `AppSecondaryButton`, `AppDismissButton`, `AppDestructiveButton`, `AppInlineLink`, `AppFooterActions`; style enums go internal |
| B25 | Empty-state icons | **Approved** | Domain icon set per call site |
| B26 | Library filters | **Approved** | Active-count badge + page-only subtitle |
| B27 | Practice mode cards | **Approved** | Descriptions + per-mode counts; lands with B15 |
| B28 | Settings | **Approved** | Merge Appearance/Theme/Reading + add search |
| B29 | Notices | **Approved** | Reminders move to Settings → Notifications |
| B30 | About screen | **Approved** | Brand block + card rows |
| B31 | Rank colours | **Approved** | `AppDataColors.rankGold/Silver/Bronze` |
| B32 | Raw dp sweep | **Approved** | Full sweep into `AppLayoutTokens` |
| B33 | Selector idioms | **Adjusted** | Document the cardinality rule only; no refactor of existing screens |
| B34 | Dialog audit | **Approved** | Own item (not folded into B24) |
| B35 | Theme composition | **Approved** | All themes get a compositional background treatment |
| B36 | Brand signature | **Adjusted — expanded** | Fuller **signature kit**: accent rule + hero motion + motif on section headings and empty states |
| B37 | Charts | **Approved** | Aspect-ratio heights + retiring hint |
| B38 | Home eager loading | **Approved** | Expand = fetch; remove forced Tips preload and forced Overview expand |
| B39 | Onboarding | **Approved** | Three coach marks (saved answers / unsynced packs / assigned exam) |
| B40 | Demo interaction | **Approved** | In-place reset, single failure-scenario picker, deterministic `studyNow()` order, restart warning in copy |

**Outcome:** 34 approved · 4 adjusted-expanded (B07, B23, B24, B36) · 1 deferred (B16) · 0 skipped. Trainable set = 39 items; demo items (B07 content, B23, B40) execute last.

---

### D.3 Sign-off round three (2027-01-02)

| # | Question | Answer |
|---|---|---|
| 1 | How to break the build blocker | **Keep going without builds.** Specs plus gate-verified additive code only — no migrations, no module moves, no visibility changes. |
| 2 | What gets the first build window | **C11.** It is the only dated item (expiry 2027-01-19, bump last) and the largest, so it needs the most runway. |
| 3 | Which spec while waiting | **C5** state & loading — Appendix O, written and already surfacing two claims that do not reproduce. |
| 4 | Keep adding declared-but-unused components? | **Freeze at six.** Enforced: `components.allowlist-frozen` fails if a seventh appears, so adding one means editing the gate and the signed-off set deliberately. |

Four earlier rounds (R1–R14, the C11 sign-offs, the palette mapping) stand unchanged. The freeze is the first decision in this document that is enforced by a check rather than recorded as intent.

## Appendix E — Execution plan (v2, post-risk-review)

Each row is one reviewable commit on this branch. Test policy: `:shared` + `:app` + `:demo` suites after every commit; `NativeContrastTest` after C1, C3 and C4b; screenshot diffs from C0 after every commit that touches layout.

| Commit | Scope | Items | Risk |
|---|---|---|---|
| **C0 — Visual harness** | Roborazzi: key screens × light/dark/contrast × fontScale 1.0/2.0, committed baselines | R1 | Low — gates everything after it |
| **C1 — Foundations** | Spacing (page 12 / pageSection 12 / section 10 / card 10 / denseCard 8 / **cardVertical 8 / denseCardVertical 6** / content 6), type promotion **scoped to learner surfaces**, bodySmall 13→14 sp, radius clamp, raw-dp sweep | B01, B02, B14, B32 | Medium — every screen re-lays out |
| **C2 — Learn-loop signals** | Feedback tints .16/.14/.12, ✓/✗ glyph, answer border 2 dp, targeted expansion of short sections, **choice-vs-container adjacency assertion in NativeContrastTest** | B03, B10, R9 | Low |
| **C3 — Surfaces** | `AppPanel` + elevation ramp, one panel per screen, theme composition **for the 6 curated themes only** | B09, B35, R4 | Medium |
| **C4a — Semantic buttons** | Add `AppPrimaryButton` / `AppSecondaryButton` / `AppDismissButton` / `AppDestructiveButton` / `AppInlineLink` / `AppFooterActions`; style enums become internal. **the name is now free** — the old 2-site wrapper was deleted (N.2) | B24, N.2 | Low |
| **C4b — Button migration** | Migrate **616 measured call sites** (Appendix N.1); **theme enum rename + preference-migration step 2 driven by `ThemeConsolidation` + delete `MoreDestination.implemented`** | B24, R13, M.2, N.1 | Medium — wide sweep, screenshot-diff each screen |
| **C4c — Legacy removal** | Delete legacy wrappers (`AppOutlinedButton`, `AppTextButton`, `AppDangerTextButton`, …) and the old style enums | B24, R7 | Low once C4b is green |
| **C5 — State & loading** | Three-role messaging (status / banner / panel with `ErrorState` as a panel preset), plain EN+AR recovery copy, Snackbar channel, skeletons (Home/Library/History), offline banner + row glyph | B11, B12, B22, R6 | Medium — bilingual copy |
| **C6 — Navigation** | 5-section drawer + badges + Bookmarks de-duplication, SYSTEM default + 6-theme picker. **Requires the signed-off route-mapping spec first (R10)** | B06, B08 | Medium |
| **C7 — Home & hero (consolidated)** | Hero heading size + surface + accent rule + entry motion + hybrid label (fixed by default, recovery label when recovery pending), expand = fetch, three coach marks + persistence flag | B05, B13, B36, B38, B39, R5, R13 | Medium — guardrail #1 must still hold |
| **C8 — Quiz** | Pause → header icon, compact segmented confidence under choices (stacks <360 dp), setup → 2 steps, practice mode cards with counts | B15, B27, R8 | **High** — most-tested flow |
| **C9 — Lists & editors** | `AppPagedQuestionList`, question card density, dense admin rows, editor pinned footer, planner pinned summary + footer | B17, B18, B19, B20, B21 | Medium |
| **C10 — Screens** | Library filter badge + subtitle, settings merge (**no search**), notices → reminders move, About brand block, selector-rule doc, chart heights | B26, B28, B29, B30, B33, B37, R12 | Low |
| **C11 — Demo milestone** | Tiered parity (nav parity · Tier 1 screens · Tier 2 disabled rows · Tier 3 absent), 21-day seed, asset back-fill, failure injection on Home, demo badge, expanded tests, interaction fixes, **and the expiry bump**. **Signed off as a single unit** — the three learner-service extractions come first (Appendix K), because nine of the Tier-1 screens' dependencies are concrete classes | B07, B23, B40, R3 | Medium on production (data layer), medium on demo |

**Spec deliverables before code:** (1) route-mapping spec — 42 routes → sections, badge sources, 5-vs-6 section recommendation (R10); (2) "the one panel" list for ~10 screens (C3); (3) demo Tier-1 screen list + demo capability set (C11).

**Deferred:** B16 (results comparison row) — tracked, unscheduled.

---

## Appendix F — Risk review and resolutions

Findings from the pre-implementation audit, each resolved. **R1–R2 gate C1; R3 changes what "done" means for the demo; R5, R6, R9 constrain C2/C3/C5.**

| # | Risk / contradiction | Resolution |
|---|---|---|
| **R1** | No visual safety net for C1/C3, which re-lay-out every screen across 18 themes | **Roborazzi harness as C0**, before C1. Robolectric is already a dependency in all three modules; screens × theme × fontScale matrix, baselines committed |
| **R2** | B01 (spacing) and B02 (type) both make screens taller, with no cap | **Prose promotion scoped to learner surfaces only.** Operator/admin/authoring screens are row-based, not prose-based — they keep `bodySmall`. Spacing still applies everywhere |
| **R3** | B07 deferred expiry for "no demo users" while B23 expanded demo investment — both can't be low priority | **Tiered parity shipped as one release-ready demo milestone, expiry bump included.** Tier 1 = Notices, Knowledge map, Clinical cases, Master exams + one result, About/Help/Manual, change password. Tier 2 = admin/moderation/authoring/transfer as disabled rows. Tier 3 = server setup, admin settings (absent). This supersedes B07's expiry deferral |
| **R4** | B08 curates to 6 themes but B35 composed all 18 — 12 themes of work hidden by default | **Compose the 6 curated themes; the other 12 inherit the background treatment only** |
| **R5** | B05's fixed hero label weakens guardrail #1 (recovery-first) | **Hybrid:** "Today's practice" by default; the title becomes the recovery label only when recovery is pending. Anchor most of the time, alarm when it matters |
| **R6** | B11 consolidates messaging, B22 adds a banner back | **Three documented roles:** `AppStatus` inline/transient · `AppBanner` ambient with no action · `AppRecoveryPanel` action required, with `ErrorState` demoted to a page-level preset of it. `AppBanner` is therefore *not* deleted |
| **R7** | B24 adds a third button layer on top of existing enums + legacy wrappers | **Big-bang:** add semantic layer, migrate every call site, delete the legacy wrappers — all in C4 (delivered as three sequential commits, C4a–C4c) |
| **R8** | Always-visible confidence fights the pinned session layout at 200 % text | **Compact segmented control (≤44 dp) under the choices**, stacks below 360 dp × fontScale, scrolls with content |
| **R9** | .16 choice tints + tonal panels + gradient themes stack three colour layers | **Adjacency assertion in `NativeContrastTest`** — answered fill must be distinguishable from its container across the theme × light/dark matrix, not just ink-vs-surface |
| **R10** | B06 makes 42 section-assignment judgment calls inside a diff | **Route-mapping spec first** (sections, badge sources, demo tiers, 5-vs-6 recommendation), signed off before C6 |
| **R11** | B01's softer values left `cardVertical` / `denseCardVertical` unset | **8 / 6** — near-even padding without the full vertical cost |
| **R12** | B28's settings search needs a data-driven row model that doesn't exist | **Drop search, keep the merge.** Six sections with subtitles don't need search; avoids a refactor disguised as a field |
| **R13** | Three orphans: theme enum rename, dead `implemented` field, coach-mark persistence | **Bundled:** rename + migration + dead field → C4b; coach-mark flag → C7 (shown once per user, re-shown by demo reset, not by "reset display settings") |
| **R14** | Hero modified across three commits; C4 unsplittable in review | **Hero consolidated into C7** (size, surface, accent, motion, label, marks). **C4 split** into add → migrate → delete |

### Corrections to the findings register

| Claim | Status |
|---|---|
| **D04** — "sections built before capability filtering, so empty folders can render" | **Withdrawn.** `NavigationCatalog.visibleFor(user)` already filters by capability plus five per-route guards, and `AppDrawerContent` already skips empty sections. B06 is now scoped to sections, badges and de-duplication only |
| `MoreDestination.implemented` (found during this audit) | Dead field, zero usages — deleted in C4b |
| B07 "expiry deferred" | Reversed by R3 — expiry ships with the demo milestone |
| B28 "search" | Withdrawn by R12 |
| B35 "all themes composed" | Narrowed by R4 to the 6 curated themes |




---

## Appendix G — Implementation log

Tracking the execution plan commit by commit. Environment note: this workspace has **no JDK, no Android SDK, and no Maven/Google Maven access**, and CI is `workflow_dispatch`-only on `main` — so nothing here can be compiled or unit-tested locally. See §G.1 for how verification is handled.

### G.1 Verification without a toolchain

| Mechanism | What it covers | State |
|---|---|---|
| `.github/scripts/ui-token-audit.py` | spacing, type tiers, feedback tints, answer border, radius band, page gutters, EN/AR parity, raw-dp budget | **runnable here, 17/17 passing** |
| `.github/scripts/contrast_sim.py` | replays the colour pipeline from the Kotlin palettes: text/border contrast and Oklab separation of every answer fill, all 18 themes × light/dark | **runnable here** — its numbers set the test thresholds |
| `.github/scripts/route-parity.py` | 61 routes: every catalogue entry registered, every drawer guard mirrored by the nav graph | **runnable here, 45/45 passing** |
| `.github/scripts/symbol-check.py` | `R.string` references, token-object members, enum constants, and near-miss imports across every module | **runnable here, 24/24 passing** |
| `ScreenshotMatrixTest` (Roborazzi 1.85.0) | component surfaces × theme × fontScale | written, **needs a first `-Proborazzi.record=true` run** |
| Existing unit + interaction suites | behaviour, semantics, 48 dp targets | require a working Gradle environment |
| Delimiter smoke check | balanced `()[]{}` in every edited file | passing (weak, but catches truncation) |

### G.2 C0 — visual harness (written, unverified)

- `app/build.gradle.kts`: added `roborazzi` + `roborazzi-compose` 1.85.0 as test-only dependencies; `testOptions.unitTests.all` now sets `robolectric.graphicsMode=NATIVE` and forwards `-Proborazzi.record` to `roborazzi.record` / `roborazzi.test.record`. No production or release dependency changed.
- `app/src/test/java/com/mukhtabir/android/ui/ScreenshotMatrixTest.kt`: five captures (light, dark, contrast, light@2.0, dark@2.0) of a component strip covering page heading, hero, card body, collapsible section, three answer-choice states, progress ring, empty state and error state. Uses `font = "device"` so JVM runs never fetch fonts, matching `ContractTestTheme`.
- **First-run task:** `./gradlew :app:testDebugUnitTest -Proborazzi.record=true`, then commit `app/build/outputs/roborazzi/*.png` as baselines. If the dependency fails to resolve, the fallback is the Roborazzi Gradle plugin (`io.github.takahirom.roborazzi`), which also replaces the manual system-property wiring.

### G.3 C1 — foundations (done, minus the dp sweep)

| Item | Change | Verified by |
|---|---|---|
| B01 spacing | `section` 4→10, `card` 6→10, `denseCard` 4→8, `content` 3→6, `cardVertical` 3→8, `denseCardVertical` 2→6, `pageSection` 8→12 | audit `spacing.*` (7 checks) |
| B01 gutters | `pagePadding` 8→12, `pageInsets` vertical 6→8 (32 dp of screen edge, up from 16) | audit `pagePadding` |
| B02 type | `bodyLarge` 16→17/26, `bodyMedium` 14→15/23, `bodySmall` 13/21 (unchanged), `labelSmall` 13→12/18 | audit `type.*` (2 checks) |
| B14 radii | all 18 themes clamped into one band — extraSmall ≤8, small ≤10, medium ≤12, large ≤20, extraLarge ≤20, monotonic | audit `radii.band` |
| B32 dp sweep | **not done** — needs a compiler; 61 literals remain outside the token home | audit `raw_dp.budget` holds at baseline |

**Method correction to B02 (important).** The approved plan was to promote prose from `bodySmall` to `bodyMedium` at ~20 call sites. Auditing every `bodySmall` use showed they are overwhelmingly legitimate metadata — counts, timestamps, axis labels, "matching" badges, "original text" markers — not mis-set prose. The actual defect was **tier compression**: `bodyMedium` 14 / `bodySmall` 13 sit 1 sp apart, and `bodySmall` was identical to `labelSmall` at 13 sp. The fix is therefore four values in `Theme.kt` rather than ~20 call-site edits, which also removes most of C1's regression risk. The 2 sp body separation and the `bodySmall`/`labelSmall` split are now enforced by the audit so the compression cannot silently return.

### G.4 Remaining in C1

- B32 raw-dp sweep (needs compilation).
- Screenshot baseline review once Gradle runs — expected diffs on every screen: taller cards, wider gutters, larger body text, slightly smaller labels, softer corners.

### G.5 C2 — learn-loop signals (done, minus a first test run)

| Item | Change | Evidence |
|---|---|---|
| B03 tints | correct .075→**.16**, incorrect .06→**.14**, selected .08→**.12** | audit `tint.*`; simulated |
| Answer border | `answerFeedbackBorderWidth` 1→**2 dp** | audit `answerBorder` |
| ✓/✗ glyph | **already present** — inline icon beside the status label; nothing to build | inspection |
| R9 adjacency | new `NativeContrastTest` case over all 18 themes × light/dark | written, needs a run |
| B10 expansion | 4 short read-only sections now `initiallyExpanded = true` | inspection; no test referenced them |

**Why the tint numbers are trustworthy.** The risk in raising a tint is not taste, it is that the fill drifts back toward the card it sits on and the border loses contrast against its own fill. `readingSurfaces` only ever checked the border against the *untinted* fills, so nothing guarded this. `contrast_sim.py` replays the real pipeline out of the Kotlin palettes and gives:

| Tints | worst text | worst border | worst Oklab ΔE fill↔question |
|---|---|---|---|
| .075/.06/.08 (before) | 6.2 | 3.9 | **0.006** — invisible |
| .16/.14/.12 (after) | 6.2 | 3.9 | **0.026** |

So the assertion is `ΔE ≥ 0.02` (22% headroom, and it holds under sRGB and Oklab interpolation alike — Compose 1.5 lerps in Oklab). Sentence to keep: **at the old tints, a correct answer's fill sat at 1.007:1 against the question card in `MATERIAL_YOU_DARK`** — effectively no signal at all. B03 was not cosmetic.

**The tint window is now known, not guessed.** Sweeping the same tint across all three states bounds it in both directions:

| tint | worst text | worst border | verdict |
|---|---|---|---|
| .075 | 6.2 | 3.9 | too weak — fill unreadable as a change (dE .006) |
| **.16 / .14 / .12** | **6.2** | **3.9** | **chosen** |
| .24 | 5.5 | 3.2 | still legal, noisier |
| .28 | 5.1 | **2.89** | border fails its own 3:1 |

The binding constraint is not text legibility but *border contrast against the tinted fill the border outlines* — precisely the thing `readingSurfaces` never checked. Both ends are now enforced.

**What C2 changed in production code.** `Theme.kt` gained `feedbackSeeds`, `readingTextSurfaces`, `resolvedFeedback`, `resolvedPalette`, `DefaultLightFeedback` and `WeatherGradientEnd` — a faithful extraction of the inline block in `MukhtabirTheme`, so the test asserts the rendered theme rather than a copy that can drift. `saturatedAnswerBorder` split into pure `saturatedBorderInk` plus a `remember` wrapper.

**Not done in C2.** `NEUTRAL_SELECTED` uses `onSurface` as its tint and was left alone; the ✓/✗ glyph still appears only next to the status label rather than as a trailing affordance. Both are worth a look against screenshots before C3.

---

## Appendix H — C3 specification: the one-panel rule

C3 introduces `AppPanel` and an elevation ramp. This appendix is the sign-off artefact it needs. It was produced by static analysis, so it is a **proposal**, not an audit — the last row explains which parts still need eyes on a screenshot.

### H.1 The rule

1. **One elevated panel per screen.** Exactly one surface per screen may carry the raised role (tonal elevation + `AppPanel`). Everything else is flat: `AppCard` on the page background, or a plain `Column`.
2. **Panels are for the answer, not the furniture.** The panel is whatever the screen exists to show — the current question, the hero, the result summary. Action rows, filters, metadata and navigation never take the raised role.
3. **`AppSection` stays flat.** A panel is not a section; do not nest a panel inside a collapsible section.
4. **Elevation is not the only signal.** If a surface needs attention, use the accent rule or the state ink (C5), not a second raised surface.

### H.2 What is there now (static counts)

51 files carry `AppCard`, `AppActionPanel` or `AppBottomSheet`. Ranked by static surface count, the busiest are `ContentManagementScreen` (2 cards, 10 sections, 4 error branches), `PlannerScreen` (2/5/4), `MasterExamsScreen` (1 card, 7 statuses), `HomeScreen` (hero + card + sheet + 5 error branches), `QuestionEditorScreen` (panel + 7 sections), `OperatorTools` (2 cards, 5 sections).

**Those numbers are counts of code occurrences, not of surfaces on screen at once.** Most of the `ErrorState` hits are alternative branches of a single state machine, and `AppSection` is a collapsible container, not a panel. Only `AppActionPanel` (8 files) and the `Surface` fills inside `AppCard` are genuinely panel-shaped today.

### H.3 Designated panel per learner screen (proposed)

| Screen | Designated panel | Demote to flat |
|---|---|---|
| Home | `AppHero` | tips card, quick-action rows, Today tiles |
| Library / Questions | the list itself (no panel) | filters, count bar |
| Quiz — setup | none (2-step form, B15) | the form cards |
| Quiz — question | the question card | progress chrome, confidence selector |
| Quiz — results | the score summary | per-question breakdown, review list |
| Planner | today's block | remaining lists, filters |
| Profile | **none — signed off** | identity card, activity details, subscription rows |
| Analytics | the primary chart | daily values, totals |
| Clinical cases | the case stem | filters, status |
| Master exams | the exam summary | draft library, authoring sections |
| Bookmarks | no panel — a plain list | — |
| Notices | no panel — a plain list | — |
| Groups | **none — signed off** | board card, period filter, visibility status |
| Offline study | the current question card | help section, sync rows |
| Settings | none — flat rows only | every row |
| About | none — prose only | section headers |

### H.4 Theme composition (R4) — and a contradiction to settle

R4 says compose "the 6 curated themes; the other 12 inherit the background treatment only". Reading `AppThemePicker.kt:49` shows the curated set is not six palettes:

```kotlin
val core = listOf(SYSTEM, LIGHT, DARK, CONTRAST, theme).distinct()   // 4 fixed + current + 6th slot
```

`SYSTEM` is not a palette — it resolves to `LIGHT` or `DARK`, both already in the list. So "compose the 6 curated themes" describes **5 palettes at most**, and the picker's sixth slot is *whatever the user has selected*, i.e. not a fixed list at all. Composition therefore cannot key off the picker's curation.

**Signed off — compose these five** (the palettes guaranteed to be selectable that stress the ramp hardest); everything else inherits:

| Compose | Why |
|---|---|
| `LIGHT`, `DARK` | defaults; every user sees one of them |
| `CONTRAST` | raised surfaces must still separate 3:1 — the case most likely to break |
| `AMBER` | warm mid-tone light, least contrast headroom of the light palettes |
| `MIDNIGHT` | dark palette whose primary is a light lavender; worst case for a raised surface |

Five palettes, not six, and `SYSTEM` is excluded because it has no colours of its own. The remaining 13 palettes inherit the new panel/elevation tokens unchanged and **must not be assumed to have been checked visually**.

### H.5 What still needs a screenshot

Elevation reads differently on a tinted background than on white, and most of the 18 palettes are mid-tone. Once C0's baselines exist, check in this order: `AMBER` and `MATERIAL_YOU_LIGHT` (warm/mid light, least headroom), then `CONTRAST` (a raised surface must stay 3:1 from the page), then `MIDNIGHT` and `ONYX`. If the ramp fails anywhere it will fail there first.

### H.6 Open questions

1. ~~**Panel for Profile and Groups?**~~ **Resolved — no panel for either.** Both stay flat; the one-panel rule is now a rule with no exceptions rather than a rule with two.
2. ~~**The 5-vs-6 palette count in H.4.**~~ **Resolved — five palettes** (`LIGHT`, `DARK`, `CONTRAST`, `AMBER`, `MIDNIGHT`). R4's "6 curated themes" wording is superseded: `SYSTEM` is excluded because it owns no colours, and the picker's sixth slot is user-chosen, so it cannot drive composition.
3. ~~**`AppSection` inside a panel.**~~ **Resolved — no panel anywhere.** `QuestionEditorScreen`, `ContentManagementScreen` and `OperatorTools` all stay flat sections, and the editor gets no panel despite being the one screen where "the thing you are writing" would have been an obvious candidate. The rule is now unconditional: **a screen built out of sections has no panel.** This also means C3 has fewer surfaces to touch than H.3 assumed.

---

## Appendix I — Route-mapping spec (R10 prerequisite for C6)

Produced by static analysis of `AppNavGraph.kt`, `AppRoutes.kt`, `AppDestinationCatalog.kt`, `NavigationCatalog.kt` and `LearnerAppShell.kt`, and now enforced by `.github/scripts/route-parity.py` (45 checks, exit 1 on drift).

### I.1 Inventory

**61 registered routes**, which decompose exactly:

| Group | Count | Examples |
|---|---|---|
| Drawer catalogue destinations | 42 | `more/questions`, `history`, `more/admin/flags` |
| Shell roots | 2 | `home`, `more` |
| Detail / alias routes (reached from a list, never from the drawer) | 17 | `more/questions/{questionId}`, `more/cases/{caseKey}/stem`, `more/activity` |

Three catalogue routes are *also* primary tabs (`more/questions`, `quizzes`, `bookmarks`). `history` is both a catalogue entry and a shell root. The earlier figure of "56 routes" was a count of `composable(...)` **call sites**; four of those are `listOf(...).forEach` loops that expand into nine routes.

Primary navigation is four destinations — `HOME`, `LIBRARY` (`more/questions`), `PRACTICE` (`quizzes`), `BOOKMARKS` — with the drawer opened from the top bar.

### I.2 Guard parity: clean

Every one of the 42 catalogue destinations is registered in the graph, and the capability that hides it from the drawer is the same one that stops the graph registering it. Sixteen use the `capability` field, seven use a `NavigationCatalog` predicate (`canExportExamResults`, `canUseAuthoringDrafts`, `mayManageContent(kind)`, `admin.database || admin.seed`, the three master-exam capabilities), and the rest are intentionally ungated. `ManagedKind.capability` resolves to `groups.admin` / `admin.blueprints`, matching the catalogue.

So there are **no dead drawer rows and no over-permissive deep links** today. That is worth stating plainly because it was the main risk R10 was protecting against.

### I.3 What C6 actually has left

The plan assumed four pieces of work. Reading the code, two of them are already done:

| C6 item | Reality |
|---|---|
| Bookmarks de-duplication | **Already done.** `LearnerAppShell.kt:76` — `secondaryDestinations = drawerDestinations.filterNot { it.route in primaryRoutes.values }` |
| 5-section drawer | **Effectively done for learners.** `AppDrawerContent.kt:78` skips empty sections, so a learner sees exactly 5: Learn (6 items), Review (2), Master exams (1), Account (5), Help & information (3). The 8-value `MoreSection` enum is a superset that only operators traverse |
| `SYSTEM` default theme | **Not done.** `AppPreferences.kt:79-80` defaults to `ThemePreference.IRIS` |
| 6-theme picker | **Partly done.** `AppThemePicker.kt:49` shows SYSTEM, LIGHT, DARK, CONTRAST + the current theme, with everything else under "More themes" |

**Recommendation — C6 shrinks to:** set `SYSTEM` as the default with a stored-preference migration (users who never chose keep following the system, users who chose keep their choice), and put two character themes in the visible row instead of "current + 4". Badges and the enum tidy-up stay. The section regroup is cosmetic, and doing it risks the tab bar (see I.4).

### I.4 Fragility the regroup could trigger

`LearnerAppShell.kt:77` builds the tab bar from the **drawer catalogue**:

```kotlin
val primaryItems = primaryRoutes.keys.filter { item ->
    item == AppPrimaryDestination.HOME || drawerDestinations.any { it.route == primaryRoutes[item] }
}
```

So if a catalogue entry for `bookmarks`, `quizzes` or `more/questions` is ever removed or renamed, the corresponding **tab silently disappears** — no compile error, no test failure. `primaryRoutes` also hardcodes `"home"`, `"more/questions"`, `"quizzes"`, `"bookmarks"` as string literals instead of using `AppRoutes` constants. Any C6 work that touches the catalogue must either keep those four entries or invert this dependency so the tabs own their own list.

`MoreDestination.implemented` is dead: declared with a default of `true`, never read, never set. R13 already schedules its deletion for C4b.

### I.5 Unset preferences now follow the device (resolved)

The asymmetry is gone. Both defaults moved together in `AppPreferences.kt`:

| | Before | After |
|---|---|---|
| Theme (`readTheme`) | `IRIS` | **`SYSTEM`** — resolves to the platform light/dark palette |
| Language (`_language`, `wrapContext`) | `Arabic` | **`LANGUAGE_SYSTEM`** — resolves to the platform locale |

**Stored choices are never overwritten**: the defaults only apply when no value has been persisted, so anyone who picked a theme or a language keeps it. The accepted consequence is that an install which never chose a language will switch to its device language on the next launch — deliberate, since that is what "follow the device" means.

Two details that had to change with it: `wrapContext` (the pre-composition locale wrapper) carries the same default, or the first frame would render in a different language than the composition that follows; and `PreferencesAndRemindersTest:49` asserted the `IRIS` fallback for a retired theme name, so it now asserts `SYSTEM`. The `assertions at :69` for `"en"` and `:68` for `MIDNIGHT` follow explicit `set*` calls and are unaffected.

---

## Appendix J — Demo Tier-1 spec and capability set (C11 prerequisite)

Read from `app/src/demo` (a separate Gradle module `:demo`, projectDir `app/src/demo`, depending on `:shared` only) and the production services the Tier-1 screens consume.

### J.1 What the demo is today

| | |
|---|---|
| Destinations registered | **14** (`HomeScreen`, library, quizzes, bookmarks, history, mistakes, fragile, analytics, activity, planner, offline, profile, settings, connection) |
| Production routes | 61 (Appendix I) — so **47 have no demo counterpart** |
| Data layer | 12 `Learner*` interfaces + `LearnerStorage`, all implemented; 14 methods deliberately return 403 via `unsupportedDemoAction()` |
| Test suite | 16 tests in `StandaloneDemoTest` (493 lines) — genuinely strong: expiry, selection caps, bilingual reveal rules, reopen-after-loss, offline idempotency, planner staleness |
| Demo user | `capabilities = ["tests.start", "tests.view_own_history"]`, role `member` |
| Assets | 4 question banks, 3.8 MB; **no `content/` directory** |

### J.2 Tier 1 (from R3) against reality

R3 fixed the Tier-1 list as: Notices · Knowledge map · Clinical cases · Master exams + one result · About/Help/Manual · change password. **None of the six is reachable in the demo today.** The cost of each is not what C11 assumed:

| Tier-1 screen | Data path | Demo blocker | Cost |
|---|---|---|---|
| Notices | `LearnerNotices` — interface **already exists** | `DemoActivity:191` returns an empty DTO **and** the screen lives in `:app` | data + **module move** |
| About / Help / Manual | static JSON assets | the three screens are in `:app`, so the demo cannot call them at all; assets live in `app/src/main/assets` (179 KB) | **module move + asset move + version substitution** |
| Change password | `AuthRepository` | no auth in the demo and no interface to fake | interface or Tier 2 |
| Knowledge map | `QuestionService.knowledgeMap()` | **concrete class** — `LearnerQuestions` has no knowledge methods | **interface extraction in production** |
| Clinical cases | `QuestionService.cases()` / `caseDetail()` | same | **interface extraction in production** |
| Master exams + result | `MasterExamService` | concrete class; results also need `canExportExamResults` (any of 4 caps) | **interface extraction + capability + seed data** |

**This corrects C11's effort estimate.** "Low on production" holds for three of the six; the other three need three narrow interfaces extracted from `QuestionService` and `MasterExamService` — otherwise the demo has to fake an `ApiClient`, which is impossible by design (the demo ships without the Internet permission, and a test asserts that).

**Signed off: C11 stays a single unit**, so the extractions are the first thing it does, not a later shipment. The internal order is fixed because everything else depends on it: **(1)** extract the three learner interfaces (Appendix K) and widen two parameter types; **(2)** build the demo fakes from the existing 3.8 MB question bank; **(3)** add the six Tier-1 screens plus the `content/` assets and notices seed; **(4)** Tier-2 disabled rows via the catalogue-driven drawer (J.5); **(5)** badge, failure injection, expanded tests; **(6)** the expiry bump last, immediately before the release build.

Note that step 1 also makes these screens testable against fakes for the first time — they currently demand concrete services, which is why no existing test drives them.

### J.3 Demo capability set (proposed)

```kotlin
capabilities = listOf(
    "tests.start",                  // practice, already present
    "tests.view_own_history",       // history, already present
    "master_exams.view_results_own" // one master-exam result (Tier 1) via canExportExamResults
)
```

Nothing else. `admin.*`, `questions.*`, `groups.*` and `master_exams.create/manage_*` stay absent so Tier 2 rows render disabled and Tier 3 never appears. Note `canExportExamResults` accepts any of four capabilities; use the narrowest (`view_results_own`) so the demo cannot create or manage exams.

### J.4 Asset plumbing: share, don't copy

`app/src/main/assets/content/{manual,privacy}.{ar,en}.json` belong to `:app`. Copying them into `app/src/demo/assets/content/` would duplicate 179 KB in two places and guarantee drift.

**Recommendation:** move `content/` into `:shared` assets. Library assets merge into every consuming APK, so `:app` keeps reading `content/manual.en.json` unchanged and `:demo` gains it from the same single copy. Verify on the first build that the Demo APK actually contains the merged path — this is the kind of merge that silently produces an empty Manual screen rather than a build error.

### J.5 Nav parity is translation, and that will bite

The demo declares its own 14 route strings (`library`, `mistakes`, `fragile`, `analytics`, `offline`, `profile`, `settings`, `connection`) and maps each to a production identity through `Destination.shellRoute`. That is how it reuses `LearnerAppShell` chrome without registering 61 routes.

Adding six Tier-1 routes grows a second, hand-maintained route vocabulary that nothing checks. **Recommendation:** drive the demo drawer from `AppDestinationCatalog` filtered by the demo capability set — which is exactly Tier 2's requirement anyway (unsupported rows rendered *disabled* rather than absent). Then `route-parity.py` (Appendix I) covers the demo for free, and "demo row exists but navigates nowhere" becomes a build-time failure instead of a manual check.

### J.6 The expiry is 17 days away

`DemoExpiry.kt:8` — `lastDay = LocalDate.of(2027, 1, 19)`. Today is 2027-01-02. The demo expires in **17 days**, and C11's expiry bump is scheduled after C3–C10. Whatever happens to that schedule, the date must be bumped before any release build, and `StandaloneDemoTest` asserts relative to `lastDay` so bumping it alone keeps the suite green.

Two related notes: the cutoff is computed in Damascus time (`ZoneOffset.ofHours(3)`) so it expires at a predictable instant regardless of device time-zone rules; and `DemoActivity` re-checks on `ACTION_TIME_CHANGED`, so winding the clock past the date does expire the app mid-session.

### G.6 Third and fourth gates

Since C2 touched production symbols and referenced them from a test, two more offline checks were added, both negative-tested against injected faults:

- **`route-parity.py`** (45 checks) — see Appendix I. It took four attempts to make honest: it first could not see loop-expanded or multi-line registrations, then extracted no capabilities at all (so every guard check passed vacuously), then matched `admin.flags` as a substring of `admin.flagsX`. Each version *looked* green. Only the negative tests showed it was decorative.
- **`symbol-check.py`** (24 checks) — resolves `R.string` against the resource XML, token-object members against their declarations, enum constants against the enum heads, and flags imports that do not exist but are within edit distance 2 of something that does. That last one is a typo detector rather than a resolver: a true resolver produces ~177 false positives (`R`, `BuildConfig`, nested members), which is worse than no check.

Both gates cover the specific risk of this environment — work written without a compiler. `symbol-check.py` in particular would have caught a mistyped `AppControlTokens.correctChoiceTint` or a renamed `saturatedBorderInk` import before the first Gradle run.

---

## Appendix K — C11 step 1: learner-service extraction spec

Three Tier-1 screens cannot be mirrored in the demo because they take concrete service classes. This is the exact extraction, harvested from the call sites rather than guessed. Everything below is signature-level: it can be reviewed now and typed mechanically once a compiler is available.

### K.1 The three interfaces

Declare these next to the existing `Learner*` family in `LearnerServices.kt`, and have the concrete services implement them. **Do not extract wholesale** — `MasterExamService` is referenced in 16 files including the authoring, management and CSV-export screens; only the learner attempt subset moves.

```kotlin
/** Read side of the knowledge map; the write and association-editing calls stay on QuestionService. */
interface LearnerKnowledge {
    suspend fun knowledgeMap(): KnowledgeMapDto
    suspend fun knowledgeDetail(id: Long): KnowledgeDetailDto
    suspend fun knowledgeAssociations(search: String): KnowledgeAssociationListDto
}

/** Read side of clinical cases. */
interface LearnerCases {
    suspend fun cases(search: String, page: Int = 1, size: Int = 20): ClinicalCaseListDto
    suspend fun caseDetail(key: String): ClinicalCaseDetailDto
}

/** Learner exam participation. Authoring and result export stay on MasterExamService. */
interface LearnerMasterExams {
    suspend fun list(): MasterExamListDto
    suspend fun detail(id: Long): MasterExamDto
    suspend fun status(id: Long): MasterExamStatusDto
    suspend fun question(id: Long): SessionQuestionPageDto
    suspend fun results(id: Long): JsonObject
    suspend fun acknowledge(id: Long)
    suspend fun start(id: Long)
    suspend fun answer(id: Long, request: MasterExamAnswerRequest)
    suspend fun goto(id: Long, questionId: Long, sessionId: String, currentId: Long?)
    suspend fun finish(id: Long): MasterExamAttemptDto
    suspend fun flag(id: Long, questionId: Long, reason: String)
}
```

`MasterExamService` already implements `LearnerNotices` for `notices()`; notification seeding is therefore a demo-side data problem, not an interface problem.

### K.2 Call sites to change

| Screen | Now | Becomes |
|---|---|---|
| `KnowledgeMapRoute` / detail / association picker | `QuestionService` | `LearnerKnowledge` |
| `ClinicalCasesRoute` / case detail / stem reader | `QuestionService` | `LearnerCases` (writes left behind) |
| `MasterExamsRoute` | `MasterExamService` | `LearnerMasterExams` |
| `MasterExamsRoute(images:)` | `ImageRepository` | **`LearnerImages`** — `ImageRepository` already implements it, and the demo already provides one |
| `MasterExamsRoute(draftStore:)` | `SessionDraftStore` | unchanged — it is a local `context`-only store, so the demo can construct a real one |

Four production files change, plus the nav graph wiring. That is the whole blast radius.

### K.3 What the demo fakes must answer

The Master-exams screen is not a list — `MasterExamsViewModel` drives a full attempt lifecycle (`start`, `answer`, `goto`, `finish`, `flag`, `acknowledge`). For "Master exams + one result" the demo needs:

- **readable:** `list`, `detail`, `status`, `question`, `results` — enough to browse a seeded exam and open one finished attempt's result;
- **403 via the existing `unsupportedDemoAction()` pattern:** every mutation. That is already how 14 demo methods behave, so it is a known shape rather than a new idea — and it gives `AppRecoveryPanel` (C5) a real demo case to render.
- **one seeded finished attempt**, or "one result" is unreachable even read-only.

**Resolved: the demo ships a fully sittable exam.** Every method on `LearnerMasterExams` is faked for real, including `start`, `answer`, `goto`, `finish` and `flag` — no 403s on the exam path.

That is the largest single item in C11 and it carries a specific risk worth naming: a hand-written attempt state machine in the demo can drift from the server's, and nothing in the current test suite would notice, because `StandaloneDemoTest` exercises the demo against itself. Two mitigations are worth building with it rather than after it: drive the fake from the same DTOs (`MasterExamStatusDto`, `SessionQuestionPageDto`, `MasterExamAttemptDto`) so a contract change breaks the demo at compile time, and add a demo test that walks start → answer → goto → finish and asserts the same invariants the real client relies on (one durable completion per attempt, monotonic question index, frozen answers after finish).

### K.4 Assets, notices, and the one thing that can fail silently

- `content/` (`manual`/`privacy` × `ar`/`en`, 179 KB) moves into **`:shared` assets** so `:app` and `:demo` both get one copy. Verify after the first build that the Demo APK actually contains the merged path: an asset merge that fails produces an *empty Manual screen*, not a build error.
- Notices: `DemoActivity:191` currently returns an empty `MasterExamNoticesDto()`. Tier 1 needs two or three seeded notices.
- Change password: no auth exists in the demo and no interface to fake. Under the signed-off single-unit C11 this becomes a **Tier-2 disabled row**, not a new extraction.

### K.5 Ordering (from J.2), with this spec as step 1

1. Interfaces above + widen the two parameter types → compiles on production alone, no demo change yet.
2. Demo fakes over the existing question bank.
3. Six Tier-1 screens, `content/` assets, notices seed.
4. Catalogue-driven demo drawer so Tier 2 renders as disabled rows (J.5) — this is also what makes `route-parity.py` cover the demo.
5. Badge, Home failure injection, expanded tests.
6. Expiry bump last (user decision: the bump ships inside C11, so `lastDay = 2027-01-19` stands until then).

### K.6 Status of step 1

**Done and machine-verified:** the three interfaces are declared in `:shared` and implemented by `QuestionService` (`LearnerKnowledge`, `LearnerCases`) and `MasterExamService` (`LearnerMasterExams`) — 16 members, every one `override`d. `symbol-check.py` compares each interface signature against the concrete class (parameter types and return type) and asserts the `override` keyword is present; dropping one override fails the gate, as does changing a parameter type.

Two details worth recording because they decide whether this compiles:

1. **No defaults are declared on the new interfaces.** Kotlin forbids an override from restating a supertype's default values, so declaring `page: Int = 1` on `LearnerCases.cases` would force the defaults off `QuestionService.cases` — which would then break `QuestionEditorViewModel:307`, the one call site that relies on them (`questions.cases(query.trim())`). Leaving defaults on the concrete classes keeps every existing call site compiling and costs only that interface-typed callers must pass all arguments, which they already do.
2. **The interfaces cannot live in `:app`.** All the DTOs (`MasterExamListDto`, `SessionQuestionPageDto`, `KnowledgeMapDto`, …) are already in `:shared`, but the service *classes* are in `:app` and `:demo` depends on `:shared` alone — so a `:app`-side interface would be invisible to the demo. `LearnerServices.kt` in `:shared` is the only workable home.

**Still to do (step 1b), deliberately left for a compiler:** widen the parameter types on four screens and their ViewModel factories — `KnowledgeMapRoute`, `ClinicalCasesRoute`, `MasterExamsRoute` (`service` → the new interfaces, `images: ImageRepository` → `LearnerImages`). That half is pure type-widening: the compiler either accepts it or does not, and nothing about it can be usefully checked by reading.

### K.7 Change password — resolved as a fourth interface

R3 lists change password in Tier 1, and the demo has no auth at all. Rather than a dead row, `ChangePasswordScreen` now depends on a narrow interface:

```kotlin
interface LearnerAccount {
    suspend fun changePassword(currentPassword: String, newPassword: String)
    suspend fun currentUser(): UserDto
}
```

Exactly the two calls the screen makes (`ChangePasswordScreen.kt:92` and `:176`) — no more, so a demo can satisfy it without an HTTP stack. `AuthRepository` implements it; the screen's parameter widened from `AuthRepository` to `LearnerAccount`, and both call sites (`MukhtabirApp:163`, `AppNavGraph:450`) pass an `AuthRepository`, which satisfies the interface unchanged.

This one is **complete and machine-verified**: `symbol-check.py` compares both signatures against `AuthRepository` and asserts the `override`s, the same check that guards the other three extractions.

The demo's fake can therefore show a working form that validates and reports success without touching storage — worth stating plainly in the demo's own copy so an evaluator is not misled into thinking the password changed on a server.

### K.8 Status: what exists now

| Item | State |
|---|---|
| `LearnerKnowledge`, `LearnerCases`, `LearnerMasterExams`, `LearnerAccount` | **declared in `:shared`, implemented, verified** (19 interface members, all overridden) |
| `ChangePasswordScreen` on `LearnerAccount` | **done** — the only call site widened so far |
| Theme + language defaults follow the device | **done** — `AppPreferences.kt`, with the fallback assertion updated |
| Step 1b: widen `KnowledgeMapRoute`, `ClinicalCasesRoute`, `MasterExamsRoute` (`service`, plus `images: ImageRepository` → `LearnerImages`) | **pending a compiler** — pure type-widening |
| Demo fakes: notices seed, `content/` assets, `LearnerAccount` fake | pending |
| Demo fake: **fully sittable master exam** (11 methods + seeded attempt + state-machine tests) | pending — largest single C11 item |
| Catalogue-driven demo drawer, badge, Home failure injection | pending |
| Expiry bump | last, per the earlier decision |

---

## Appendix L — The module boundary is the real cost of C11

Appendix J concluded that four of six Tier-1 screens needed interface extraction and the rest was asset and data plumbing. The interfaces were necessary but they are **not the bigger half**. Checking module by module:

| Tier-1 screen | Files | Module |
|---|---|---|
| Notices | `NoticesScreen`, `NoticesViewModel` | **`:app`** |
| About / Help / Manual | `AboutScreen`, `FullContent`, `LearnerInformation` | **`:app`** |
| Knowledge map | `KnowledgeMapScreen`, `KnowledgeDetailScreen` | **`:app`** |
| Clinical cases | `ClinicalCasesScreen` | **`:app`** |
| Master exams | `MasterExamsScreen`, `MasterExamsViewModel`, `MasterExamSummary` | **`:app`** |
| Change password | `ChangePasswordScreen` | **`:app`** |

`:demo` depends on `:shared` only, so **the demo cannot call a single one of the six screens.** Every Tier-1 row in J.2 is wrong in the same direction: the interface was the prerequisite, not the fix.

### L.1 The complete blocker list (smaller than it looks)

Measured by walking every `com.mukhtabir` import in the twelve files. Everything not listed is already in `:shared` — `LearnerSavedState`, `MasterExamRecovery`, `KeepSessionScreenOn`, `userMessage`, all DTOs, all UI primitives, and now all four learner interfaces.

| Blocker | Files affected | Fix |
|---|---|---|
| `com.mukhtabir.android.R` | all 12 | → `com.mukhtabir.android.shared.R` (all strings already live in `:shared/res`) |
| `BuildConfig.VERSION_NAME/CODE/BUILD_TYPE` | `AboutScreen` only | take a version label as a parameter, or read `PackageManager` at runtime |
| `SessionDraftStore` (in `:app`) | `MasterExamsScreen`, `MasterExamsViewModel` | move to `:shared`; it is a `context`-only local store |
| `StudyReminders` (in `:app`) | `NoticesScreen` | move to `:shared`; same shape |
| `MasterExamService` in notices | `NoticesScreen`, `NoticesViewModel` | **done** — both now take `LearnerNotices` |
| `AuthRepository` import | `ChangePasswordScreen` | **done** — dropped, the parameter is already `LearnerAccount` |
| `content/*.json` assets | `FullContent` | move to `:shared/assets` alongside `font_licenses` |

That is 12 file moves, two store moves, one asset move, twelve import swaps, and one `BuildConfig` substitution. Package names stay identical, so no `:app` import needs rewriting — which is what keeps it tractable.

### L.2 Why this was not applied blind

Moving files between Gradle modules fails in ways none of the four offline gates can see: a resource that only existed in `:app`'s merged `R`, an `internal` symbol that stops being visible across the new boundary, or an asset that is no longer packaged. The asset case is the worst, because it does not fail — `FullContent` would render an **empty Manual screen**.

Concretely: `:shared/assets/font_licenses/` exists, which suggests library assets are packaged, but **no Kotlin in the repository reads that path** — so nothing proves the mechanism works at runtime here. The move needs one build with the Manual screen opened, not a review.

### L.3 What this does to C11's order

Unchanged in sequence, changed in weight: the interface extraction (done) still comes first, because after the move the screens reference `LearnerKnowledge` / `LearnerCases` / `LearnerMasterExams` / `LearnerNotices` / `LearnerAccount` rather than `:app` classes. The module move is the second step and it is the largest single piece of C11 — larger than the fully sittable exam fake, and unlike the fake it is mostly mechanical.

---

## Appendix M — Preference migration numbering, and why the theme mapping is not mechanical

R13 bundles the theme enum rename with a stored-preference migration into C4b. That migration needs a numbering scheme before it needs a table, because the failure it prevents is silent: a renamed enum constant turns the value in `mukhtabir_preferences` into garbage, `ThemePreference.valueOf` throws, `readTheme` falls back to `SYSTEM`, and the user's chosen palette is gone with no error anywhere.

### M.1 The contract, now in `AppPreferences`

`prefs_version` holds an integer; `PREFS_VERSION` is **defined as `MIGRATIONS.size`**, so it cannot drift from the list. The rules, from the KDoc:

- the list index is the version its step produces — steps **append**, and versions are never renumbered or reordered, because a renumber silently skips steps for every user already holding the old marker;
- a step must be **idempotent**, because a process death between a step and the marker write replays it;
- a step must never rewrite a value **a later step still needs to read**.

That third rule is already load-bearing on the first step. v1 repairs the language key — a stored code outside `SUPPORTED_LANGUAGES` (for instance `fr` from an older build) is written to `system`, since the app cannot produce such a value itself. It deliberately leaves `theme` **alone**, because legacy theme names are precisely the input C4b's mapping needs. Repairing them to `system` now would be tidy and would destroy the mapping.

`wrapContext` runs before any `AppPreferences` instance exists (it wraps the context at `attachBaseContext`), so validation also happens on read via `resolveLanguage`. Both entry points now share it; nothing else in the repository reads the `language` key.

### M.2 The mapping table is not a nearest-neighbour problem

The obvious way to consolidate 18 palettes into the 5 composed ones (LIGHT, DARK, CONTRAST, AMBER, MIDNIGHT) is nearest neighbour. The palettes are all in `PreferenceColors`/`SuggestedColors`, so this is computable — and it produces **bad answers**. Measured in Oklab over each palette's primary, background and surface:

| legacy | nearest | ΔE | runner-up | ΔE |
|---|---|---|---|---|
| WEATHER | MIDNIGHT | 0.320 | DARK | 0.333 |
| FITNESS_TRACKER | DARK | 0.228 | MIDNIGHT | 0.365 |
| ONYX | MIDNIGHT | 0.204 | DARK | 0.205 |
| MATERIAL_YOU_DARK | MIDNIGHT | 0.194 | DARK | 0.210 |
| RUBY | LIGHT | 0.192 | AMBER | 0.225 |
| INK | LIGHT | 0.174 | AMBER | 0.190 |
| BLOSSOM | LIGHT | 0.161 | AMBER | 0.220 |
| LAGOON | LIGHT | 0.155 | CONTRAST | 0.186 |
| MATERIAL_YOU_LIGHT | LIGHT | 0.136 | AMBER | 0.143 |
| SLATE | CONTRAST | 0.127 | LIGHT | 0.151 |
| FOOD_DELIVERY | AMBER | 0.122 | LIGHT | 0.131 |
| IRIS | CONTRAST | 0.117 | LIGHT | 0.223 |

Recomputed with `tools/audit/palette_nearest.py` after fixing its parser. **An earlier revision of this table was wrong in two ways**, both worth recording because they are the ordinary failure modes of this kind of measurement:

- The parser matched from a scheme to the first `)\n`, which cuts inside a neighbouring scheme because a Compose colour scheme contains `Color(...)` calls. `MATERIAL_YOU_LIGHT` was therefore measured as another theme's colours entirely.
- The prose said Material You Light "is a soft lavender light theme". Read from the code it is **green** — `primary 0xFF285E2F`, background `0xFFBDDCAA`. That description came from the name, not the palette, and it was the example used to justify rejecting the whole approach.

With the corrected numbers the rejection still holds, for a better-chosen reason: nearest-neighbour and the signed intent table **agree on only 5 of the 12**, and where they disagree the nearest answer collapses toward the extremes — six of the twelve land on `LIGHT` or `MIDNIGHT`, the two palettes with the most neutral backgrounds. Distances of 0.117 to 0.320 mean no survivor is actually near anything: five palettes do not cover eighteen.

One divergence deserves its own note. `IRIS` (violet, `0xFF503194`) is nearer `CONTRAST` (deep blue, `0xFF003891`) than `LIGHT`, and the signed table sends it to `LIGHT`. That is still the right call, because `CONTRAST` is not only a colour: its name promises an accessibility property, and a user who picked violet never asked for a high-contrast palette. A semantic name must not become a dumping ground for "the nearest saturated one".

**Signed off: map by intent, not distance.** The table below is implemented as `ThemeConsolidation` (`:shared`, `core/`) and pinned by three checks — full coverage of the enum, every target a survivor, and code-vs-document parity. C4b's step 2 becomes `ThemeConsolidation.resolve` over each stored value instead of a fresh decision:

| legacy | → | why |
|---|---|---|
| MATERIAL_YOU_LIGHT, IRIS, INK | LIGHT | neutral light; IRIS loses its violet, which is unavoidable with no violet survivor |
| BLOSSOM, RUBY, FOOD_DELIVERY | AMBER | warm light |
| LAGOON, SLATE | CONTRAST | cool light with a strong primary |
| MATERIAL_YOU_DARK, WEATHER | DARK | conventional dark |
| ONYX, FITNESS_TRACKER | MIDNIGHT | deepest dark |
| SYSTEM, LIGHT, DARK, CONTRAST, AMBER, MIDNIGHT | unchanged | survivors |

An unmapped stored value must stay untouched and keep falling back to `SYSTEM` — the mapping is a whitelist, not a default. That also makes the table append-only in the same way the migrations are.

The table is **inert until the rename ships**, deliberately: mapping a user's palette today would move them twice, once now and again in C4b. Keys are stored strings rather than enum constants for the same reason the migration is numbered — after the rename the constant no longer exists to key on. Fault-injected both ways: dropping `INK` from the table fails coverage, and editing `LIGHT` to `AMBER` in this appendix alone fails doc parity.

### M.3 Drawer tiers are now data, not a second vocabulary

J.5's recommendation is implemented as `DemoParity` in `:shared`: `availability(destination, capabilities)` returns `ABSENT` / `DISABLED` / `AVAILABLE`, Tier 3 wins over capability, and `DEMO_CAPABILITIES` is the demo user's real capability set. The demo's own route vocabulary can then be deleted rather than extended, which is what makes `route-parity.py` cover the demo route-for-route.

Measured over the 42 catalogue destinations with the demo capability set: **29 available, 12 disabled, 1 absent**. Four checks now pin it, and both were fault-injected to prove they bite: the catalogue must hold exactly 42 rows, every Tier-3 route must exist in the catalogue, every Tier-1 route must exist, and **no Tier-1 row may carry a capability** — a screen the demo fakes but the drawer hides is a silently missing feature. Gating `more/knowledge_map` on `knowledge.view` and deleting a catalogue row both fail the gate.

---

## Appendix N — The C4 baseline, and two things the audit changed

C4 is a semantic *rename*, not a repair: C4a adds the semantic layer, C4b repoints every call site, C4c deletes the legacy wrappers. An earlier draft of this appendix described C4 as a migration of raw Material buttons and concluded it should be cancelled. **That was wrong and is retracted** — the raw-Material question was never what C4 asked, and R7's big-bang stands. What the measurement does give is C4b's exact scope.

### N.1 The baseline C4b has to move

Measured across `app/src` (main, shared, demo, test):

| legacy wrapper | call sites | proposed semantic target (C4a) |
|---|---|---|
| `AppOutlinedButton` | 262 | `AppSecondaryButton` |
| `AppTextButton` | 191 | `AppDismissButton` / `AppInlineLink` |
| `AppButton` | 79 | `AppPrimaryButton` |
| `AppDangerTextButton` | 34 | `AppDestructiveButton` |
| `AppIconButton` | 24 | unchanged — icon-only, no semantic split |
| `AppDangerOutlinedButton` | 20 | `AppDestructiveButton` (outlined variant) |
| `AppConfirmationButton` | 3 | `AppFooterActions` |
| **total** | **613** | |

Raw Material button call sites outside the kit: **0**. Material3 button imports outside the kit: **0**. So the migration surface is entirely inside the kit's own vocabulary, which is the good news for a big-bang: 616 mechanical edits, no behavioural discovery.

### N.2 A name C4a proposes already exists with a different meaning
`AppSecondaryButton` **used to exist** as a current primitive with 2 apparent call sites, while C4a proposes that name for the target of 262 `AppOutlinedButton` sites. Measurement resolved it in C4a's favour rather than by renaming:

- `AppSecondaryButton` was `AppButton(size = LARGE, style = SECONDARY)` — one real call site, the offline open action in `AppLaunchLayout`, and the second "site" was its own definition. It has been **deleted** and that call site now uses the base overload with named arguments, so the name is free for C4a.
- `AppCompactButton` was `AppButton(size = MEDIUM)` with the default style — the same geometry as `AppOutlinedButton` minus the border. It had **zero** call sites, definition included. Deleted.

Both were legacy-geometry wrappers duplicating the base overload, which is precisely what C4c exists to remove; deleting the two now costs one edited line and shrinks C4b's surface from 616 to **613**. `AppIconButton` and `AppConfirmationButton` need no semantic split, and C4a's list should say so explicitly so C4c does not delete them by accident.

### N.3 The real inconsistency is selectable controls, not buttons

Five bespoke implementations, three of them private near-duplicates in one file, a few lines from the public primitive that already does the job:

| composable | sites | where |
|---|---|---|
| `SelectableButton` | 1 | `QuizControls.kt` — the real primitive, already public |
| `ModeButton` | 3 | `QuizSetupContent.kt` (private) |
| `SourceButton` | 4 | `QuizSetupContent.kt` (private) |
| `DifficultyButton` | 4 | `QuizSetupContent.kt` (private) |
| `SetupLanguageButton` | 2 | `ServerSetupScreen.kt` (private; Tier 3, so it simply goes) |

That is a B24 win of the kind B24 actually wanted — *more components, fewer bespoke copies* — but it has a visual outcome, so it waits for a build.

### N.4 The ratchet, worth more than either

Because "no raw Material buttons" already holds, it is locked for free:

- **`buttons.no-raw-material`** — zero raw Material button call sites outside `AppButtons.kt` / `AppUiPrimitives.kt`, imports and fully-qualified calls included.
- **`buttons.ratchet`** — bespoke `*Button` composables are a baseline that may shrink and never grow: `SourceButton` 4, `DifficultyButton` 4, `ModeButton` 3, `SetupLanguageButton` 2, `SelectableButton` 1.
- **`buttons.no-dead-primitive`** — all 8 kit primitives must have at least one call site. This is the check that would have caught `AppCompactButton`: shipped, never called, and invisible to both eye and compiler.

The first attempt at the leak check **failed its own test**: a raw `TextButton` on the same line as a `fun` declaration slipped through, because the scan skipped any line containing `fun `. It is positional now — a token is skipped only when the token itself is the declared name or an import — and the fault is caught at `QuizSetupContent.kt:249`. That is the second gate this session found vacuous by fault injection rather than review, which is why the injection step is not optional.

### N.5 The whole kit, and a scan that lied twice

`buttons.no-dead-primitive` generalised to every public composable in `ui/components`: **124 public composables, all called.** No second `AppCompactButton` exists. One check now pins it, and it was fault-injected with a fresh unused composable.

Getting that answer required fixing the scan twice, and both fixes are the kind of thing that only surfaces by running the check against a known answer:

1. The first version required the name to *end* in `Button`, so `AppButtonIcon` was invisible — it reported "7 primitives" when the kit has 8.
2. The second version counted only `Name(` call sites, so **trailing-lambda calls were invisible**. That produced two false positives — `AppHero` and `StartupLogoScreen` both appeared dead, and both are live (`HomeScreen:304`, `LearningPresentation:153`, `MainActivity:78`, `DemoActivity:118`). In Compose, a component that takes only a content lambda is called as `Name { ... }`, which is a large fraction of this kit, so the omission was structural rather than incidental.

The scan now counts `Name(` and `Name {` in every source set (main, shared, demo, test, androidTest) and is positional about declarations. Composable call sites that pass no arguments are the norm here, which is why a parentheses-only scan was the wrong default to assume.

Two API-surface notes, reported and not "fixed": `AppScreenBar` and `AppToggleRow` are public but used only inside their own files. Narrowing them to `private` would be safe, but the kit is deliberately growing (B24), so hiding members is the wrong direction to take unverified — they are recorded here rather than changed.

### N.6 Reachability: 48 screen composables, none orphaned

The obvious follow-on to the dead-composable check is the one that matters more: a screen that exists, compiles, and is wired to nothing. All **48 public `*Route` / `*Screen` composables** in `ui/` are reachable from main, shared or demo sources. `ui.no-orphan-screen` now pins that, and fails on a screen whose only caller is a test — the same defect wearing a greener colour, and invisible to every other check in the suite.

It took three corrections to produce that number, and the wrong answers are more instructive than the right one:

1. **Fully-qualified calls.** `AppNavGraph` registers several screens as `com.mukhtabir.android.ui.notices.NoticesRoute(...)`. A pattern anchored on a bare name rejects those, and the first run reported **14 unreachable screens** — including `NoticesRoute` and `MasterExamsRoute`, which are registered about twenty lines apart in the same file.
2. **Trailing-lambda calls** (`N.5`) — the same omission that made `AppHero` look dead.
3. **Test-only reachability**, which needed separating rather than folding into "reachable".

Fourteen live screens were one commit away from being declared dead, by a check whose purpose was to protect them. The pattern that now works accepts an optional dotted qualifier, both call forms, and treats a declaration or import positionally. This is the third gate in this session whose first version was confidently wrong, and all three were wrong in the same direction: they under-counted call sites and therefore over-reported defects.

Standing conclusion for this appendix: a static check that reports a defect has to be proven against a *known-live* case before anyone acts on it. Green checks and red checks both need fault injection, for opposite reasons.

### H.7 What of C3 has landed, and what has not

**Landed (additive, nothing adopted yet):**

- `AppPanel` in `AppLayout.kt`, beside `AppActionPanel`. It is the same surface construction with **no style parameter** — `AppActionPanel` can be asked for the flat variant, which is exactly what H.1 rule 1 forbids: a panel that is not raised is a card and should be `AppCard`. With no style parameter that mistake cannot be written. A check pins it: re-adding `style:` to the signature fails the gate.
- `AppLayoutTokens.panelElevation = 2.dp`, **equal to the existing `actionPanelElevation`** on purpose — adopting `AppPanel` therefore changes no screen's elevation. Pinned by `elevation.panel` in the token audit.

**Not landed, deliberately:** no screen was migrated to `AppPanel`. H.3 designates a panel per learner screen, and moving Home's hero or the question card onto it is a visual change that needs a screenshot — the exact class of work that has to wait for a build. The elevation is identical, so the diff should be geometry-only, but "should be" is not a review.

**A gate had to change to allow this.** `components.no-dead-public` refuses a public composable with no call sites, and by construction the first commit of C3 adds one. Rather than weaken the rule, the gate now carries a **two-way** allowlist: `AppPanel` is listed as pending adoption, and the list is checked in both directions — a component that gains a call site while still listed **fails**, so the exemption cannot quietly become permanent. Adopting `AppPanel` anywhere now fails with `ADOPTED, remove from the list: ['AppPanel']`, which is the intended way to retire the entry.

That check's first version crashed instead of failing: `call_sites` was defined *after* the check that called it, and a generator short-circuit hid the `NameError` until the one case the check exists to catch — an allowlisted component becoming adopted. The helper is now hoisted above both checks that use it. This is the fourth gate this session that was wrong first and right only after a fault was injected, and the first one that failed by *crashing* rather than by lying.

### N.7 C4a: three names landed, three cannot be renames

C4a as planned adds six semantic names. Three of them are faithful renames and are now in the kit; the other three are not renames at all, and pretending otherwise is how C4b would quietly restyle screens.

**Landed — `AppPrimaryButton`, `AppSecondaryButton`, `AppDismissButton`** (additive, no call site migrated):

| semantic | geometry | legacy it replaces | sites C4b will move |
|---|---|---|---|
| `AppPrimaryButton` | LARGE, FILLED, DEFAULT | `AppButton` (no-size overload) | 79 |
| `AppSecondaryButton` | MEDIUM, OUTLINED, DEFAULT | `AppOutlinedButton` | 262 |
| `AppDismissButton` | MEDIUM, TEXT, DEFAULT | `AppTextButton` | 191 |

`components.semantic-geometry` reads the delegation line inside each wrapper and compares size/style/tone against the legacy counterpart, so "a rename, not a redesign" is enforced rather than stated. Both fault directions were tested: promoting `AppSecondaryButton` to LARGE, and switching `AppDismissButton` to OUTLINED, each fail with the exact tuple difference.

**Signed off and landed since — two destructive names, not one:**

| semantic | geometry | legacy it replaces | sites |
|---|---|---|---|
| `AppDestructiveTextButton` | MEDIUM, TEXT, DANGER | `AppDangerTextButton` | 34 |
| `AppDestructiveOutlinedButton` | MEDIUM, OUTLINED, DANGER | `AppDangerOutlinedButton` | 20 |

One `AppDestructiveButton` was rejected: it would have restyled 34 or 20 sites whichever variant won, which is a redesign dressed as a rename. Both new wrappers are covered by `components.semantic-geometry`, and the tone was the field most worth guarding — dropping `AppButtonTone.DANGER` from one of them is caught as `('MEDIUM','OUTLINED','DEFAULT') != legacy ('MEDIUM','OUTLINED','DANGER')`.

**Reserved, not built — `AppInlineLink`.** Signed off as: decide it during C4b. It would be drawn from the same 191 `AppTextButton` sites as `AppDismissButton` with nothing in the code to distinguish them, so its shape has to come from a real call site rather than from a guess. The name is reserved in a comment beside the wrappers and in this appendix; no code exists.

**The rest of the earlier list, now narrowed to one:**

- **`AppFooterActions`** replaces `AppConfirmationButton` (3 sites), small enough to defer to whichever call site migrates first.

### N.8 "Style enums become internal" has a blocker

C4a also plans to make `AppButtonSize` / `AppButtonStyle` / `AppButtonTone` internal. Two files outside the kit use them, and one is fatal:

- `AppLaunchLayout.kt` — `:shared`, inside the kit's own module. Fine.
- **`SharedComponentPreviews.kt` — lives in `app/src/main/java`, so `:app`.** It is a deliberate component matrix: `for (size in AppButtonSize.values()) for (style in AppButtonStyle.values())`. Making the enums internal breaks `:app` at compile time.

**Signed off: deferred until a build.** The move is right — `SharedComponentPreviews.kt` previews `:shared` components, sits in package `ui.components`, and is the one legitimate consumer of the raw enums, which an `internal` enum keeps visible inside `:shared` — but a module move plus a visibility change is precisely the class of edit that needs a compiler to trust. **The enums stay public until then**, and that is now the reason C4c's "old style enums go away" cannot finish before C4a's internalisation does.

---

## Appendix O — C5 specification: three messaging roles, and two claims that do not reproduce

C5 is planned as "three-role messaging (status / banner / panel with `ErrorState` as a panel preset), plain EN+AR recovery copy, Snackbar…". Measured against the code, two of those three clauses are wrong, and the third is a one-file change rather than the wide sweep the row implies.

### O.1 What is actually there

| Component | Sites | Files |
|---|---|---|
| `ErrorState` | **101** | 55 |
| `AppStatus` | **98** | 47 |
| `AppRecoveryPanel` | **28** | 15 |
| `AppBanner` | **5** | 3 |
| `AppLoadingIndicator` | **74** | 57 |
| `PullToRefresh` | 11 | 10 |
| `AppProgressBar` | 13 | 9 |

`AppStatusKind` is `INFO / SUCCESS / WARNING / ERROR`, defaulting to **ERROR** — a default worth revisiting on its own, since a caller that omits the kind gets an error's colour for an informational message.

### O.2 Correction: the recovery copy is already plain

C02 (v1) called the copy engineer-speak, citing "write-unknown" and "The refresh response was interrupted". Neither string exists in the repository — not in `strings.xml`, not in Kotlin. What is there reads well:

- `error_no_connection` — "Cannot reach the server. Check your connection."
- `error_conflict` — "The item was changed elsewhere. Reload and retry."
- `bookmark_recovery_required` — "Refresh the bookmark list before another change. The previous request may have succeeded."
- `master_force_finish` — "This attempt was finished automatically by the server."

So **C5's copy work is not a rewrite**; it is a review of the handful of dense survivors (`help_recovery_body`, `session_recovery_required`, `privacy_*`). That is hours, not a milestone, and the Arabic side needs the same review rather than a translation pass.

### O.3 Correction: the snackbar is not under-used, it is effectively unused

C04 recorded "Snackbar referenced only 9×". Counting call sites rather than plumbing: `SnackbarHostState` is constructed once (`MukhtabirApp:89`), hosted twice (`MukhtabirApp:156`, `AuthenticatedAppShell:112`), and `showSnackbar` is called **exactly once in the entire app** — for session expiry (`MukhtabirApp:98`).

So the choice is not "use the snackbar more" but "use it or delete it". **Recommendation: keep it, and reserve it for transient confirmations only** — the class of message that today renders as inline `AppStatus(SUCCESS)` and shifts layout. One message per action, never for errors that need a retry (those belong to the recovery panel), never for anything the learner must read twice. Delete the host if that class turns out to be empty after C9's editor work.

### O.4 A contradiction to settle: R6 says `ErrorState` becomes a panel preset, but the panel already contains it

`AppRecoveryPanel` currently renders `throwable?.let { ErrorState(throwable = it) }` inline — the dependency runs **panel → error state**. Implementing R6 literally would invert a working direction and touch 101 call sites to satisfy a sentence.

**Recommendation: keep the direction, and treat R6 as a statement about roles rather than components.** Concretely:

| Role | Component | Use for |
|---|---|---|
| Inline state | `AppStatus` | one line inside a screen that otherwise works — validation, "saved", "3 matching" |
| Persistent notice | `AppBanner` | a condition that outlives the action and affects the whole screen — offline, read-only, demo expiry |
| Recovery | `AppRecoveryPanel` | something failed and the learner must choose (retry / discard / check status) |

`ErrorState` stays the message-and-retry primitive that the panel composes. It must **not** become an `AppPanel`: H.1 rule 4 says a surface that needs attention uses the accent rule or state ink, never a second raised surface, and `ErrorState` appears 101 times across 55 files — many of them several per screen, which is exactly the case the one-panel rule exists to prevent.

The one thing worth changing is structural and costs a single file: `AppRecoveryPanel` should pass its `throwable` through the same `userMessage` mapping that `ErrorState` documents, so a raw exception cannot reach the learner through the panel path. That is a contract, not a migration, and it needs a build.

### O.5 Loading is the only part of C5 that is a real milestone

74 `AppLoadingIndicator` sites across 57 files, no skeletons anywhere. **Recommendation: skeletons for the six screens whose first paint is a blank spinner over known-shape content** — Home, Library, Analytics, Planner, Notices, Master exams — and the plain indicator everywhere else, including every short-lived inline fetch. C05's "Home fans out to six services" is the case worth solving first, and it is a screen-level layout task, so it waits for screenshots.

### O.6 What C5 therefore is

| Piece | Size | Blocked? |
|---|---|---|
| Copy review (EN + AR) | hours, ~6 strings | no — but needs eyes, not a gate |
| Snackbar policy | a decision plus at most 3 call sites | no |
| `AppStatusKind` default | 1 line, plus 98 call sites read | yes — compile |
| Panel `userMessage` contract | 1 file | yes — compile |
| Skeletons | 6 screens | yes — screenshots |

Only the first two are doable without a toolchain, and both are review work rather than code. That is the honest size of C5: **it is the smallest row in the plan after C4a**, not a milestone, and the review's framing of it overstated the copy problem while understating that the snackbar barely exists.
