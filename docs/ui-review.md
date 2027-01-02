# Mukhtabir Android — Deep UI/UX Review

**Branch:** `arena/0a0fdbcb-quiz-android` · **Date:** 2027-01-02
**Scope:** every UI file in `:app`, `:shared` and `:demo`, plus resources and design-token contract docs.
**Method:** full read of all Compose sources + a quantitative token-usage pass. No emulator run — every claim below is traceable to a file and line you can open. Measurements are static (call counts, token values, colour maths), so they are reproducible, not impressionistic.

---

## 0. What was actually reviewed

| Area | Files | Lines |
|---|---|---|
| `:app` UI (learner, authoring, ops, shell) | 119 | 13,745 |
| `:shared` UI (components, theme, learner screens) | 176 | ~16,600 |
| `:demo` (standalone demo app) | 10 | 1,907 |
| Tests (UI interaction + domain) | 46 | ~9,000 |
| **Total Kotlin** | **339** | **43,863** |

Resources: 1,911 EN strings / 1,910 AR strings (**100% parity** — the only asymmetry is `launcher_name`, intentionally `translatable="false"` and already Arabic), 4 demo question assets (1,995 questions, 3.8 MB), 4 themes.xml variants, 3 startup animators.

Design contracts read: `docs/guides/native-ui.md`, `docs/working-rules.md`, `AGENTS.md`, `docs/verification/checklist.md`.

---

## 1. Scorecard

| Dimension | Score | What drives it |
|---|---|---|
| Consistency / system discipline | **9 / 10** | 101 of 119 UI files consume `AppLayoutTokens`; only 116 raw `.dp` values exist app-wide and 45 of them are inside the token file itself |
| Accessibility & RTL | **9 / 10** | 29 `heading()` markers, live regions on every async status, 48 dp targets preserved through all compact visuals, `directionalIcon()` for chevrons/back, per-paragraph bidi resolution in `NativeTextStyle.kt` |
| **Elegance (visual craft)** | **5.5 / 10** | Page gutter 8 dp, card padding 6/3 dp, section gap 4 dp; one elevation plane; 18 themes that mostly differ by hue, not by composition |
| **Hierarchy (information design)** | **6 / 10** | 75 uses of `bodySmall` vs 28 `bodyMedium`; `headlineSmall` does page titles *and* hero titles; 81 collapsible `AppSection`s give every screen the same visual weight |
| UX / flow clarity | **7 / 10** | Recovery-first Home, frozen results, honest write-unknown states are excellent; loading is a spinner 75 times, permission-denied is raw text 12 times, quiz copy leaks engineering vocabulary |
| **Demo app** | **5 / 10** | Engineering-brilliant (real failure injection, durable recovery), product-thin (shows ~30% of the surface, expires in 17 days, no demo identity) |

**Net:** this is a *well-governed* app whose design system is tuned for density and safety, not for elegance. The gap to a premium feel is not a redesign — it is roughly 14 token values, 3 component decisions, and a demo-content pass.

---

## 2. The one-page verdict

Mukhtabir is built like clinical software: precise, recoverable, bilingual-correct, and quiet. That quietness is simultaneously its greatest asset (nothing shouts, nothing lies about state) and its biggest limiter (nothing leads the eye either).

Three structural causes explain almost every elegance/hierarchy complaint:

1. **The spacing scale bottoms out.** `AppSpacing` is `section = 4.dp`, `card = 6.dp`, `content = 3.dp`, `pageSection = 8.dp`, and page gutters are `8.dp` (`Theme.kt:112`, `AppUiPrimitives.kt:59`). At those values a card is closer to its neighbour than its own text is to its border, so grouping reads as a texture rather than as structure.
2. **The typographic hierarchy is compressed at the top.** Titles are 22/19/17 sp and headlines 34/30/26/… with exactly **4 uses** of any headline role outside a results screen. `headlineSmall` (26 sp) is used for page titles *and* hero titles (`AppLayout.kt:98`, `HomeScreen.kt:329`), so the app's most important card has the same title size as a settings page.
3. **Every surface is the same surface.** 81 `AppSection` + ~50 `AppCard` instances, one border weight (1 dp), and elevation used in exactly two places (`AppHero` 2 dp, `AppActionPanel` 2 dp). Nothing is above anything else, so the eye has no ladder.

Fix those three and the rest of this document becomes polish.

---

## 3. Systemic findings

### S1 — The spacing scale has no air in it (highest leverage)

**Evidence:** `AppSpacing` (`Theme.kt:112-120`), page gutters `pagePadding = 8.dp` / `pageInsets = PaddingValues(8.dp, 6.dp)` (`AppUiPrimitives.kt:58-60`), card insets `6 dp × 3 dp` (`:88-92`).

**Impact:** with 8 dp gutters a 360 dp screen spends 4.4 % on margin; Material guidance is 16 dp (8.9 %). Combined with 3 dp intra-card gaps, dense screens (Question detail, Home, Settings) read as one continuous block of text and chips. This is the single most visible cause of "it feels like a utility, not a product".

**Fix (token-only, no screen edits):**

```kotlin
data class AppSpacing(
    val section: Dp = 12.dp,        // was 4   — gap between items inside a card
    val card: Dp = 12.dp,           // was 6   — horizontal card padding
    val denseCard: Dp = 10.dp,      // was 4
    val content: Dp = 8.dp,         // was 3   — control gap (also used as FlowRow gap)
    val cardVertical: Dp = 10.dp,   // was 3
    val denseCardVertical: Dp = 8.dp, // was 2
    val pageSection: Dp = 16.dp,    // was 8   — gap between cards
)
// AppUiPrimitives.kt
val pagePadding = 16.dp
val pageInsets = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
```

Because 101 files already read these tokens, the entire app re-spaces in one commit. Expect +8–14 % scroll length on list screens; that is the cost of legibility and it is the right trade.

**Watch-outs:** `controlGap` feeds `FlowRow` chip groups — verify chip rows still fit 3-up at fontScale 1.0 on a 360 dp screen; `AppDrawerContent` pins settings above `drawerPinnedMinHeight = 360.dp`, so re-check the drawer on a 640 dp-tall phone afterwards.

---

### S2 — Type hierarchy is inverted: the smallest size carries the most content

**Evidence (call counts over `app/src`):**

| Role | 16 sp+ | Notes |
|---|---|---|
| `bodyLarge` | 12 | under-used |
| `bodyMedium` | 28 | should be the default prose size |
| **`bodySmall`** | **75** | the de-facto body size — 13 sp |
| `labelLarge/Medium/Small` | 8 / 8 / 10 | 15/14/13 sp |
| `titleLarge/Medium/Small` | 14 / 31 / 15 | 22/19/17 sp |
| `headlineSmall` | 4 | page titles + hero titles |
| `headlineMedium`/`headlineLarge` | 3 / 0 | effectively unused |

`bodySmall` (13 sp) and `labelSmall` (13 sp) are the *same size* (`Theme.kt:192`), so metadata and prose are typographically identical — the eye reads every supporting sentence as a caption.

**Fix:**
1. Promote explanatory prose from `bodySmall` → `bodyMedium` in the 20-ish highest-traffic places (Home intro/hints, `EmptyState` message, `AppSection` subtitles, quiz hints, library metadata rows). Leave `bodySmall` for genuine footnotes (timestamps, counts, legal).
2. Give the hero its own heading: `headlineMedium` (30 sp) in `HomeScreen`'s hero title and in `AppPageHeading` when `subtitle == null && action == null`… better: add an explicit `emphasis` parameter rather than inferring.
3. Raise `bodySmall` from 13 → 14 sp so metadata stops colliding with `labelSmall` at 13 sp. Keep `labelSmall` at 13.

---

### S3 — Everything is a card, and all cards are level

**Evidence:** 81 `AppSection` usages, ~50 `AppCard`; `AppCard` is always `AppSurfaces.container` with a 1 dp `outlineVariant` border (`AppLayout.kt:78-92`); only `AppHero` (`shadowElevation = 2.dp`) and `AppActionPanel(ELEVATED)` lift off the page.

**Impact:** On Settings the learner sees 6 identical collapsible cards; on Question detail, 5. Collapsible-everything also hides content that should be seen (explanation, source, associations) and adds a tap to reach it.

**Fix:**
- Introduce a two-level system: `AppCard` (bordered, flat — for list rows and forms) and `AppPanel` (tonal `surfaceVariant` or 1 dp + 2 dp elevation — for the one thing the screen is about). Convert exactly one panel per screen.
- Stop collapsing by default where the content is short: `initiallyExpanded = true` for sections whose body is < ~4 lines (explanation on results, source/associations in editors). Keep collapsing for genuinely long forms.
- Add an elevation ramp so the ladder is explicit: page 0 → card 1 → panel/hero 2 → sheet 8 (`ModalBottomSheet` already supplies its own).

---

### S4 — 18 themes, but only one has a composition

**Evidence:** `ThemePreference` has 18 entries (`AppPreferences.kt:14`); radii span 0–12 dp (CONTRAST) to 12–34 dp (BLOSSOM) in `ThemeShapes.kt`; `SuggestedColors.kt` carries three full palettes named after other product categories (`FOOD_DELIVERY`, `FITNESS_TRACKER`, `WEATHER`); only `WEATHER` gets a non-flat background (`Brush.verticalGradient`, `Theme.kt:203`) and its own feedback palette.

**Correction to my earlier report:** the *user-visible* labels are already good — `theme_food_delivery` renders as **Terracotta**, `theme_fitness_tracker` as **Lime**, `theme_weather` as **Sky** (`shared/res/values/strings.xml:1218-1222`). So learners never see the engineering names. This is a code-clarity issue, not a UX one — rename the enum constants (`TERRACOTTA`, `LIME`, `SKY`, `SAGE`, `PLUM`) with a migration for the stored preference string.

The real UX issue is different: **18 options is a decision tax**, and the default is `IRIS` (`AppPreferences.kt:78-80`) with no `SYSTEM` default, so a learner who never opens Appearance gets a lavender brand they did not choose.

**Fix:**
- Default to `SYSTEM`; let the first launch inherit the OS.
- Curate the picker to 6: `SYSTEM`, `PARCHMENT` (light), `DARK`, `CONTRAST`, plus two accents. Move the rest behind the existing "More themes" `AppSection` (already there — just shrink the core list).
- Give every theme the same *two* identity knobs so they feel authored rather than re-tinted: a background treatment (flat or gradient, as WEATHER has) and a hero treatment. Right now WEATHER is the only theme that cannot be mistaken for a recolour.
- Clamp radii: `AppShapes` should never produce 34 dp containers next to 0 dp buttons; cap the container role at 20 dp and control at 12 dp for all themes.

---

### S5 — Learning feedback is quieter than the thing being learned

**Evidence:** `AppControlTokens` (`AppUiPrimitives.kt:35-45`): `correctChoiceTint = .075f`, `incorrectChoiceTint = .06f`, `selectedChoiceTint = .08f`; `answerFeedbackBorderWidth = 1.dp` while `selectedBorderWidth = 2.dp` (`:104-108`). Choice surfaces are 11 % / 5.5 % blends of background toward text (`Theme.kt:130-138`).

**Impact:** on a warm Stone background, a 7.5 % success tint over an already-warm surface is nearly invisible; the *selected* state is louder than the *correct* state, which inverts the priority of a study app. The `saturatedAnswerBorder()` helper (`QuestionCards.kt`) already boosts saturation by 0.20 — a good idea applied at the wrong weight.

**Fix:**
- `correctChoiceTint` .075 → **.16**, `incorrectChoiceTint` .06 → **.14**, `selectedChoiceTint` .08 → **.12**.
- `answerFeedbackBorderWidth` 1 dp → **2 dp** (equal to selection), and keep the saturated-border treatment.
- Add a 16–20 dp check/cross glyph at the trailing edge of the answered row — colour alone is not a signal for ~8 % of male learners.
- Keep `contrastInk`'s 4.5 ratio audit; the tints are light so ink will stay safe, but re-run the Existing `NativeContrastTest`.

---

### S6 — Four idioms for "something is wrong", and recovery copy is engineer-speak

**Evidence:** `AppStatus` (inline row + icon), `ErrorState` (tinted card + retry), `AppBanner` (5 % tint bar, used in shells), and `AppRecoveryPanel` (`AppPresentation.kt`) all express failure. `RecoveryPanel` currently renders four independent action buttons. Copy examples: *"The refresh response was interrupted. Write a question first."*, *"A lost response leaves the saved change available for recovery."* (`shared/res/values/strings.xml`), `demo_loss_hint`, `author_write_unknown`.

**Impact:** the app's genuine recovery engineering is invisible, because a learner reading "write-unknown" does not know that their answer is safe. The four stacked buttons also produce the widest, least-scannable component on Home.

**Fix:**
- One recovery surface: keep `AppRecoveryPanel` as the *only* panel, and make it say what happened + what is safe + one primary action + one "details" disclosure (not four peer buttons).
- Rewrite the recovery strings in learner language: *"Your last answer is saved on this device. We couldn't confirm it with the server, so it will sync when you're back online."* Keep the technical phrasing behind a "Details" disclosure for operators.
- Retire `AppBanner` from screens that also render `AppStatus`; a single screen should not have two failure chrome elements.
- Route transient successes (`SAVED`, `DELETED`, `rating saved`) through the shell `SnackbarHost` — currently only 9 references to Snackbar app-wide while `AppStatus(SUCCESS)` is used inline in dozens of places, which shifts layout on every save.

---

### S7 — Navigation scale is the biggest unresolved structural risk

**Evidence:** 4 primary destinations (`AppPrimaryNavigation.kt`) + **56 composable routes** (`AppNavGraph.kt`) + a drawer of **~40 destinations in 8 `MoreSection`s** (`AppDestinationCatalog.kt`). On a phone the drawer is: pinned Settings → 8 collapsible headers → rows, with only LEARN and REVIEW expanded by default.

**Impact:** the primary tab bar promises simplicity; the drawer delivers an admin console. For an admin, everything is two taps and fine. For a learner, the drawer is a wall of collapsed folders where *Bookmarks* appears both as a tab and (in some catalogs) as a drawer row — a duplication that makes the tab look redundant.

**Fix:**
- Reduce to 5 sections: **Learn** (Library, Planner, Offline, Knowledge, Cases), **Review** (Mistakes, Fragile, History, Analytics, Activity), **Exams** (Master exams, Notices), **Account** (Profile, Settings, Sessions, About/Help), **Tools** (everything authoring/moderation/admin, collapsed by default and only rendered when the user holds the capability).
- Filter the drawer by capability *before* building sections, so a learner never sees an empty "Admin" folder. `AppDestinationCatalog` already carries the capability model — apply it to the section list.
- Remove Bookmarks from the drawer (it is a tab).
- Add a count badge to Review rows (due now / mistakes open / fragile). `AppDrawerItem` needs one `badge: String?` parameter; the counts already exist in `attemptSummary()` and `srsDueCount()`.

---

### S8 — Permission-denied is a bare `Text` in 12 screens

**Evidence:** the same one-liner appears in `ActiveAccountsScreen.kt:81`, `AdminAccountScreen.kt:61`, `OperatorTools.kt:102`, `ContentManagementScreen.kt:58`, `ManagedContentScreen.kt:72`, `TagManagementScreen.kt:163`, `ExamDraftLibrary.kt:259`, `ExamResultsPicker.kt:25`, `ExamReviewScreen.kt:201`, `AuthoringDraftsScreen.kt:36`, `ExamCsvScreen.kt:51`, `TransferScreen.kt:81`:

```kotlin
if (!canManage) { Text(stringResource(R.string.error_forbidden)); return }
```

**Impact:** unauthorised routes render an unformatted red-less string with no page title, no chrome, no way back other than system back. It is the only place in the app where the design system is bypassed entirely.

**Fix:** one shared `AppDeniedState(title, message, onBack)` built on `AppPageHeading` + `EmptyState(prominent = true)` + a Back action. Replace all 12 call sites; it is a mechanical, low-risk change with visible payoff in operator demos.

---

### S9 — Loading is always a spinner, never a shape

**Evidence:** 75 `AppLoadingIndicator()` calls; 12 `PullToRefresh`; zero skeleton/shimmer components. `AppLoadingIndicator` is a 3-dot pulse (`AppLoadingIndicator.kt`).

**Impact:** on Home (which fans out to 6 services: bookmarks, questions, tips, analytics, planner, notices — `DashboardViewModel`), first paint is greeting + a spinner, so the most-designed screen starts as its least-designed state. On the Library and History lists, a spinner replaces a list that has known geometry.

**Fix:** add `AppSkeletonRow`/`AppSkeletonCard` (a `Modifier.placeholder`-style pulsing `surfaceVariant` block, respecting reduced motion) and use it for exactly three surfaces: Home hero + Today tiles, Library list, History list. Everything else can keep the spinner. This is the single cheapest "premium" upgrade in the app.

---

### S10 — Small consistency debts

| # | Issue | Evidence | Fix |
|---|---|---|---|
| a | Hardcoded rank colours bypass the theme | `GroupsScreen.kt:265-267` — `Color(0xFF996800)`, `Color(0xFF646F7F)`, `Color(0xFF99582C)` | add `AppDataColors.rankGold/Silver/Bronze` and derive with `contrastInk` |
| b | 116 raw `.dp` outside tokens | 45 in `AppUiPrimitives` (fine), 71 scattered across 24 files | sweep the ~20 that are layout-structural (`AppScrollIndicator` 6, `AppLoadingIndicator` 6, `AnalyticsCharts` 6, `EmptyState` 72, `LoginScreen` 96, `AppThemePicker` 72) into the token file |
| c | Selectors use three different idioms | chips (`AppModeSelector`), radio lists (`AppFilterOptions`), and `ExposedDropdownMenu` (`AppSelectField`) | document which idiom maps to which cardinality (±3 chips, 4–8 radios, 9+ sheet/dropdown) in `native-ui.md` and enforce it in review |
| d | 68 confirmation dialogs | app-wide | audit for the ~15 that are `TextButton`-only confirm/cancel; adopt `AppConfirmationButton(destructive=…)` consistently — it exists (`AppUiPrimitives.kt:153`) but is barely used |
| e | `AppSection` title is `titleSmall` inside a `titleSmall` header row | `AppLayout.kt:155-158` | with S2's spacing bump this becomes legible; no code change needed beyond the type promotion |
| f | App background is flat everywhere except WEATHER | `Theme.kt:203` | give LIGHT/DARK a 2 % vertical gradient — cheap depth that makes cards read as raised without shadows |

---

## 4. Screen-by-screen

### 4.1 Launch & auth
`StartupBrand.kt` (650 ms scale 0.92→1 + RTL clip sweep, max 224 dp) is genuinely good and the only "brand moment" in the app. `AppLaunchLayout` (520 dp max form width, IME padding) is correct. `LoginScreen.kt` centres a 96 dp tinted wordmark, tagline, then a form card with 20 dp padding.
**Issues:** the form card's 20 dp padding is the app's only 20 dp value (everything else is 6/8/12/16); the tagline sits on `background` while the card sits on `surface`, so the lockup is slightly disconnected. **Fix:** use `pagePadding` + a `bodyLarge` tagline, and add a 4 dp rise to the card via the new panel elevation.

### 4.2 Home (`HomeScreen.kt`, 528 lines)
Structure is excellent and recovery-first, which is the right product decision: greeting + streak chip + refresh → hero (single CTA, optional 112 dp ring) → secondary text actions → Today metrics (due / mistakes / fragile) → Overview, Exams, Recent, Activity, Tips as collapsible `DashboardCard`s in a 1–2 column `LazyVerticalGrid`.
**Issues:** the hero title changes identity with state (Practice / Study now / Offline / Library / Master exams), so the screen's most prominent word changes meaning; there is no persistent "what is this app for" line. **Fix:** keep a stable hero label ("Today's practice") and move the changing text into the subtitle + CTA; that keeps a recognisable anchor while preserving recovery ordering.
**Also:** the Tips card is loaded via `LaunchedEffect { load(TIPS) }` while Overview is force-expanded — two different eager-load strategies in one screen. Pick one (expand = fetch).

### 4.3 Library & detail (`QuestionLibraryScreen.kt`, `QuestionLibraryComponents.kt`, `QuestionDetailScreen.kt`)
Filter chips → list of `QuestionListCard` (chevron, 3-line clamped markdown, 120 dp image cap, metadata chips) → optional selection footer pinned at ≥420 dp × fontScale → split pane at ≥900 dp. Selection/practice footer is a strong pattern.
**Issues:** `QuestionListCard` shows up to 5 metadata chips (category, difficulty, unverified, context, plus bookmark actions) above a 3-line question — metadata outweighs content. **Fix:** collapse to `category · difficulty` and move unverified into the card's leading edge as a dot. Also `select_question_number` renders a checkbox labelled with the question id above the question text — put selection in the trailing slot instead.

### 4.4 Quiz (`QuizScreen.kt` 476, `QuizViewModel.kt` 1 793, `QuizSetupContent`, `QuizQuestionContent`, `QuizSessionChrome`, `QuizResultsContent`)
The strongest flow in the app: pinned setup/results at ≥420 dp, auto-advance 600 ms gated by preference, recall pre-answer gate, bilingual comparison, confidence (1–3) and reflection captured at reveal, stable-width clock, question map, finish sheet.
**Issues:** Pause is an action-row button competing with Next (it should be a header icon); confidence is three chips inside a collapsible `AppSection` labelled "Confidence prompt" — a *required* step should not live behind a disclosure; setup asks mode → count → scope → source as four collapsible cards, so starting a quiz is up to 6 taps.
**Fix:** confidence → segmented control directly under the choices, always visible, required marked with an asterisk-style hint; Pause → `AppIconButton` in the session header; setup → 2 steps (mode+count, scope) with scope collapsed by default.

### 4.5 Results & review
`LearningPresentation.kt` (277) + `SessionResultReview` + `FrozenQuestionReview`: bold display-small percentage, banding at ≥80 / ≥50, frozen snapshots only, split-pane review at ≥900 dp, bottom-sheet reader below it. Correct and rare — most apps let live data mutate a finished result.
**Issues:** the review §"Session details" is a `AppSection` collapsed by default while the explanation below it is expanded; on a wrong answer the learner most wants *their* answer vs *correct* answer, which is currently two separated chips. **Fix:** merge your-answer/correct-answer into one comparison row above the explanation, and expand details only when a reflection exists.

### 4.6 Bookmarks / Mistakes / Fragile / History
Four near-identical paged list screens (`BookmarksScreen` 350, `MistakesScreen` 197, `FragileScreen` 191, `HistoryScreen` 215) with the same `Load → Empty/Error → List → Pagination` shape and the same `AppPracticeFooter` pattern.
**Issue:** the four screens are separate implementations of one template, and `LearnerSectionSwitcher` (52 lines) already proves the shared-chrome approach works. **Fix:** extract `AppPagedQuestionList` (state holder + list + footer + pagination) and re-point all four; this also fixes the duplicated empty-state copy.

### 4.7 Analytics & Activity (`AnalyticsScreen` 252, `AnalyticsCharts` 214, `ActivityScreen` 138, `AppActivityCalendar` 196)
Charts are drawn on `Canvas` with real RTL mirroring, tap-to-inspect, a TalkBack-equivalent `AppSection` of daily values, and `clearAndSetSemantics` on the geometry. This is best-in-class accessibility for a chart in a Compose app.
**Issues:** chart heights are fixed (120/90/160 dp) regardless of column width, and the inspect hint text ("tap to inspect") permanently occupies a line. **Fix:** derive height from `maxWidth` (aspect-ratio bands), and only render the hint until the first selection.

### 4.8 Planner (`PlannerScreen` 284, `PlannerViewModel` 283)
Draft/conflict/restore handling with value-vs-server comparison cards is exactly right for a plan editor.
**Issue:** the screen is a single `verticalScroll` `Column` where the editor *replaces* the overview in the same column (`if (editing) editorScroll else overviewScroll`), so entering edit mode loses the plan's context entirely, and the primary action sits below the conflict card. **Fix:** keep the plan summary pinned above the editor; move Save to a pinned footer (the same `AppPracticeFooter` idea already used in the Library).

### 4.9 Offline study (`OfflineStudyScreen` 456)
Download selection → pack list → local practice → sync. The frozen-time + receipt model is the most impressive engineering in the repo, and the UI surfaces it honestly (`pendingPacks`, uncertain uploads, `demo_lose_upload` simulation).
**Issue:** the screen's five states (select / downloading / pack list / session / finished) share one visual language, so "you have unsynced answers" looks like a normal list row. **Fix:** give unsynced packs a distinct leading status glyph + a summary banner at the top ("2 packs waiting to sync").

### 4.10 Profile / Settings / About / Manual
`ProfileScreen` (190) — avatar, role chip, stats, admin entries; `LearnerSettings` (89) — Lists/Practice/Feedback/Appearance/Language/Connection as 6 collapsible sections; `ReadingComfortSettings` (143) — live `QuestionTextCard` + `AnswerChoice` preview with a full-screen preview dialog; `FullContent.kt` — HTML manual rendered through `AndroidView` with a search that normalises Arabic (`arabicSearchKey`).
**Issues:** Settings repeats "Appearance" → "Theme" → picker → Reading; three levels for one intent. `AboutScreen` is a flat list of `Text` (7 lines, no cards, no version block styling) — the only unstyled screen in the app. **Fix:** Settings → Appearance merges theme + reading into one section with the live preview inline (delete the extra "Theme" heading); `AboutScreen` gets a brand block (wordmark, version chip, build chip) and `AppCard` rows for Help/Privacy.

### 4.11 Authoring (`QuestionEditorScreen` 331 + 566-line VM, `MarkdownField` 135, `ExamDraftLibrary` 344, `MasterExamEditorScreen` 254 + 674-line VM)
Validation → `DraftValidationUi` → `DraftValidatedField` with bring-into-view and focus request on the first invalid field, repeated submit re-focuses. This is better than most commercial editors. Markdown toolbar (14 actions, horizontally scrollable, memory-only cursor) is well scoped.
**Issues:** the editor is 6+ stacked `AppSection`s with Save/Preview in the heading `action`; at 200 % text the heading action stacks *below* the title (correct) but the Save button then sits far from the last field. **Fix:** pinned footer with Save + unsaved-changes indicator; keep the heading action for Preview only.

### 4.12 Ops / admin (`AdminUsersScreen`, `PermissionsScreen` 401, `ContentManagementScreen` 250, `TagManagementScreen` 251, `ModerationScreen` 248, `OperatorTools` 215, `VerificationStatsScreen` 164, `ManagedContentScreen` 206, `ActiveAccountsScreen` 110, `AdminAccountScreen` 153, `TransferScreen` 484, `ExamCsvScreen` 113, `DeviceSessionsScreen` 91)
Consistent page heading + lazy list + section discipline; `PermissionsScreen`'s role-vs-override capability grouping is a genuine information-design achievement (401 lines of dense policy, still scannable).
**Issues:** all of S8 (bare forbidden text), plus the densest screens in the app are exactly the ones that kept the tightest spacing — with 4 dp section gaps, `PermissionsScreen` and `ContentManagementScreen` are walls. These benefit most from S1.
**Fix:** S1 + S8 + a `AppDenseListRow` for permission rows (label left, state chip right, 48 dp).

### 4.13 Knowledge, Cases, Groups, Categories, Notices
`KnowledgeMapScreen` (204) has filters + mastery bars + progress; `ClinicalCasesScreen` (194) lists cases and their ordered questions; `GroupsScreen` (285) has a leaderboard and the only hardcoded colours (S10a); `CategoriesScreen` (296) has inline icon/colour pickers with live chips; `NoticesScreen` (117) mixes notices with study-reminder controls.
**Issue:** `NoticesScreen` combines two unrelated intents (read announcements / configure reminders) on one page. **Fix:** reminders belong in Settings → Notifications; Notices stays read-only.

---

## 5. Demo app deep dive (`:demo`, 10 files, 1,907 lines)

The demo is a **separate installable APK** (`com.mukhtabir.android.demo`, no `INTERNET` permission — verified by `StandaloneDemoTest`), with a sealed `AtomicFile` store, real failure injection, and its own expiry gate. As an artifact it is impressive. As a *demo of the product* it under-sells badly.

### D1 — ⚠️ It expires in 17 days
`DemoExpiry.lastDay = LocalDate.of(2027, 1, 19)` (`DemoExpiry.kt:6`), cut off at Damascus midnight. Today is 2027-01-02. After that date `DemoActivity` renders a single `AppPageHeading` — "Demo expired" + the last day — with **no reset, no purchase path, no contact, no branding**. Anyone with the APK installed is dead-ended until they reinstall a newer build.
**Action:** bump `lastDay` before any store/TestFlight hand-off, and make the expired screen useful: wordmark + "This preview ended on …" + a primary "Get the current version" action + a secondary "View sample questions" that opens the offline study path.

### D2 — It exercises ~30 % of the product
`DemoShell.kt` maps 14 `Destination`s. Reachable: Home, Library, Question detail, Practice, Bookmarks, History/Mistakes/Fragile (section switcher), Analytics/Activity, Planner, Offline study, Profile, Settings, Demo Connection.
**Unreachable:** Notices, Knowledge map, Clinical cases, Categories, Groups/leaderboard, Master exams (all modes), authoring/editor, drafts, moderation, tags, content management, permissions, admin users, verification stats, device sessions, transfer/CSV, Help/Manual/Privacy/About, change password, server setup, onboarding.
**Action:** seed and enable at least — one assigned master exam with results, one notice, one knowledge object with 3 linked questions, one clinical case, one group with a leaderboard — and surface Help/Manual (the assets already exist in `:shared`). Those five add narrative without adding code paths.

### D3 — The sample history is one day old, so the analytics look broken
`DemoFixtures.seed()` creates exactly one completion (3 questions, 2 correct, 105 s) dated *yesterday*, bookmarks the first 3 questions, and one 4-question offline pack.
Consequences: `DemoAnalytics.streakHistory` returns 1 activity day → the Home heatmap is a single column; `userPerformance` has one point → the line chart is a dot with an axis; `categoryMastery` has 1–3 categories → the mastery card is nearly empty; streak = 1.
**Action:** seed a deterministic 21-day ramp (mixed accuracy 45–85 %, 1–2 sessions some days, 2 rest days, a 6-day current streak) generated from a fixed seed so screenshots and tests stay stable.

### D4 — Two of four question sources lack categories; three lack difficulty
`medicine_year_5.json` and `pretest_psychiatry14.json` carry `category`/`category_name`; `reviewed_questions.json` (547) and `behavioral_and_syrian_board_2026.json` (475) do not. Only `pretest` carries `difficulty`; `DemoFixtures.loadQuestions` forces blank difficulty to `"medium"`, so 1,495 of 1,995 questions are "medium" — the difficulty filter and the difficulty analytics are effectively single-valued. No asset carries `verified`, so the "Unverified" warning chip never appears.
**Action:** back-fill category + difficulty + a sample of `verified=false` on the two flat datasets (a 20-line script over the JSON), otherwise three features look unimplemented in the demo.

### D5 — The demo's best feature is hidden two taps deep
"Demo Connection" (toggle connection; arm a lost read / answer / finish / upload response) is a drawer row under **Account**. This is the single most compelling thing the demo proves — durable recovery — and a reviewer will never find it.
**Action:** put it on Home as a persistent demo strip (chips: `Online ● / Offline`, `Fail next: read · answer · finish · upload`) when `BuildConfig.FLAVOR == demo`, or at minimum add a Home card "Try breaking the app". Also: on Home, the demo passes `onOpenAssignedExam = {}` and `onOpenExam = {}` — those CTAs are dead ends in the demo; hide them when the services are empty.

### D6 — Nothing on screen says "demo"
Every surface is production-faithful, including the top bar (`demo_app_title` = "Mukhtabir Demo" only on the Home tab). Screenshots taken in the demo are indistinguishable from real learner data.
**Action:** a small `Demo` status chip in the drawer header and a thin tinted strip on Home ("Sample data · resets anytime"), plus `demo_app_title` used consistently in the session/results chrome.

### D7 — The demo cannot validate the production drawer
`demoDrawerDestinations` filters `AppDestinationCatalog.moreDestinations` down to 14 mapped routes, so the drawer shows ~3 sections and ~8 rows. The production drawer is 8 sections / ~40 rows with collapsed groups. **The exact screen that most needs UX validation is the one the demo cannot show.** After S7 lands, the demo should mirror the 5-section structure regardless of route mapping (disabled rows for unavailable features, with a "not in demo" hint) so the drawer gets exercised at real scale.

### D8 — Language switch and reset restart the activity
`DemoActivity.restart()` uses `FLAG_ACTIVITY_NEW_TASK or CLEAR_TASK` then `finish()` for both reset and language change, which discards the nav stack and replays the splash. For a language switch that is defensible (locale re-attach); for reset it means the learner lands back on Home with a splash they did not ask for. **Action:** reset should stay put and re-emit state; only locale changes should recreate.

### D9 — No UI test coverage in the demo module
`StandaloneDemoTest.kt` (493 lines) is excellent on domain behaviour (expiry boundary, one-shot failures, receipt idempotency, paused-session continuity, reset semantics) but there is **zero Compose UI test** for `DemoShell`/`DemoActivity`, while `:app` and `:shared` have `ScreenPlatformInteractionTest`, `SharedComponentInteractionTest`, `AppNavigationInteractionTest`, `QuizQuestionInteractionTest`. **Action:** one Robolectric Compose test that opens the drawer, navigates 3 destinations, arms a failure, and asserts the banner + recovery panel appear.

### D10 — Small demo friction
- `DemoSessions.start` throws `409` if *any* session for that mode exists, including a paused one; the demo therefore needs a resume path before a re-start. `QuizSetupContent` does show a resumable card, but the error copy for a 409 mid-demo is generic.
- `studyNow()` builds IDs from `fixtures.byId.keys` (a `HashMap` set) with `review + all`, so question order is non-deterministic between runs.
- `DemoConnections` lets you arm *all four* failures at once; the resulting state (e.g. lost read + lost finish) is very hard to interpret. Consider a single "inject failure" scenario picker instead of four switches.
- The demo reset copy ("Replace your demo progress…") does not say the app will restart.

---

## 6. Prioritised backlog

### P0 — do these first (highest elegance-per-line)
| # | Change | Files | Effort |
|---|---|---|---|
| 1 | Spacing scale bump (S1) | `Theme.kt`, `AppUiPrimitives.kt` | S (2 files, app-wide effect) |
| 2 | Type promotion: prose `bodySmall`→`bodyMedium` in ~20 hot spots; `bodySmall` 13→14 sp; hero title → `headlineMedium` (S2) | `Theme.kt` + ~20 screens | M |
| 3 | Feedback strength: choice tints .16/.14/.12, answer border 2 dp, ✓/✗ glyph (S5) | `AppUiPrimitives.kt`, `QuestionCards.kt` | S |
| 4 | `AppDeniedState` + replace 12 bare forbidden texts (S8) | new component + 12 files | S |
| 5 | Demo: bump `lastDay`, seed 21-day history, back-fill categories/difficulty, surface Demo Connection on Home (D1–D5) | `DemoExpiry.kt`, `DemoFixtures.kt`, assets, `DemoShell.kt` | M |
| 6 | Default theme `SYSTEM`; curate picker to 6 with "More" (S4) | `AppPreferences.kt`, `AppThemePicker.kt` | S |

### P1 — the craft pass
| # | Change | Files | Effort |
|---|---|---|---|
| 7 | Two-level surface system (`AppCard` flat / `AppPanel` raised) + elevation ramp; expand short sections by default (S3) | `AppLayout.kt` + ~10 screens | M |
| 8 | Drawer to 5 capability-filtered sections + review count badges + drop Bookmarks duplication (S7) | `AppDestinationCatalog.kt`, `AppDrawerContent.kt`, `AppDrawer.kt` | M |
| 9 | One recovery surface, one success channel (Snackbar), plain-language copy (S6) | `AppPresentation.kt`, `ErrorState.kt`, strings | M |
| 10 | Skeleton loading for Home / Library / History (S9) | new `AppSkeleton.kt` + 3 screens | S |
| 11 | Quiz: Pause → header icon, confidence → visible segmented control, setup 4 cards → 2 steps | `QuizScreen.kt`, `QuizSetupContent.kt`, `QuizQuestionContent.kt` | M |
| 12 | `AppPagedQuestionList` extraction across Bookmarks/Mistakes/Fragile/History | 4 screens + new component | M |
| 13 | Planner: pinned summary + pinned footer (4.8) | `PlannerScreen.kt` | S |
| 14 | `AboutScreen` brand block + `AppCard` rows | `AboutScreen.kt` | S |

### P2 — polish and identity
| # | Change |
|---|---|
| 15 | Per-theme identity: background treatment for all themes, radii clamped ≤20 dp, rename legacy enum constants (S4) |
| 16 | Brand moments: accent rule under page headings, a signature hero shape, motion on hero entry |
| 17 | Charts: aspect-ratio heights, dismiss the inspect hint after first use (4.7) |
| 18 | `QuestionListCard`: 2 metadata chips, selection into trailing slot (4.3) |
| 19 | Settings: merge Appearance + Theme + Reading; move reminder controls out of Notices (4.10, 4.13) |
| 20 | 3 coach marks on first Home visit (one per recovery type), dismissible and never repeated |

---

## 7. Guardrails — do not lose these in the redesign

1. **Recovery ordering on Home.** Exam recovery → ordinary recovery → completion error → pending packs → study now is a safety contract, not a layout choice.
2. **Frozen results.** `SessionResultReview`/`FrozenQuestionReview` must keep rendering snapshots, never live service data.
3. **Contrast enforcement.** `contrastInk` at 4.5/3.0 and the `NativeContrastTest` are load-bearing; every tint change must re-run them.
4. **48 dp targets under compact visuals.** `secondaryVisualHeight = 36.dp` inside a 48 dp target is the pattern to keep.
5. **Arabic line-height floors** (1.6× body, 1.3× headings) and the `labelMinimumRatio` computed from real font metrics.
6. **Chart semantics.** The `AppSection` of daily values beside every chart is what makes the charts accessible; keep it when heights change.
7. **One scroll owner per surface.** `AppBottomSheet` and the detail panes deliberately establish a single bounded scroll; don't nest.
8. **Write-unknown honesty.** Never optimistically clear a pending write; the demo tests exist to protect this.

---

## 8. How to verify the changes

- `./gradlew :shared:testDebugUnitTest :app:testDebugUnitTest :demo:testDebugUnitTest` — the interaction suites cover 48 dp targets, headings, live regions and RTL mirroring; the spacing bump will surface any layout assumption that breaks.
- Manual matrix after P0: 360×640 @ 1.0 and 2.0 fontScale, AR and EN, light + dark + `CONTRAST`, one phone / one tablet (rail ≥600 dp, split pane ≥900 dp).
- Re-check specifically: drawer pinning at `drawerPinnedMinHeight`, session pinned layout at `sessionPinnedMinHeight`, chip `FlowRow` wrapping at `content = 8.dp`, and `PullToRefresh` threshold after `pageInsets` grows.
- Difficulty filter and analytics after demo back-fill (D4): the difficulty chip row should show three non-zero buckets.

---

## Appendix A — file inventory and verdict

### Theme (9 files)
| File | Verdict |
|---|---|
| `theme/Theme.kt` (226) | Strong palette + contrast engine; **spacing and type scale are the two fixes** |
| `theme/ThemeShapes.kt` (47) | Good semantic mapping; radii unbounded (0–34 dp) |
| `theme/AppFonts.kt` (56) | Variable/static handling is correct; 7 fonts is generous but harmless |
| `theme/SuggestedColors.kt` (93) | Full schemes; legacy product-named constants |
| `theme/PreferenceColors.kt` (48) | Derived containers audited by contrast; good |
| `theme/ReadingComfort.kt` (37) | Size/leading/width/paragraph scaling; excellent |
| `theme/ThemeLabels.kt` (28) | Labels already user-friendly (colour names) |
| `theme/AppDataColors.kt` (28) | Data-viz colours; needs rank gold/silver/bronze (S10a) |
| `theme/NativeContrast.kt` (20) | The reason the app never has unreadable text |

### Components (70 files, 5,330 lines)
Structural, all healthy: `AppLayout`, `AppUiPrimitives`, `AppButtons`, `AppHero`, `AppPresentation`, `LearningPresentation`, `LearningQuestionReader`, `LearningSelectors`, `LearningLabels`, `QuestionCards`, `QuestionListCard`, `QuestionImage`, `QuestionContext`, `BilingualQuestionComparison`, `FrozenQuestionReview`, `SessionResultReview`, `AnswerChoice` path, `AppStatus`, `EmptyState`, `ErrorState`, `AppLoadingIndicator`, `AppProgressBar`, `AppActivityCalendar`, `AnalyticsCharts`, `AppScrollIndicator`, `AppBottomSheet`, `AppMenus`, `AppFilterOptions`, `AppSearchPicker`, `AppTextField`, `MarkdownText`, `MarkdownField`, `MarkdownExtensions`, `AuthoringFields`, `AuthoringQuestionPreview`, `EditorSectionsMenu`, `EditorRecoveryControls`, `OperatorReport`, `AppDrawer`, `AppBackBar`, `AppLaunchLayout`, `AppThemePicker`, `AppMotion`, `AppHaptics`, `AppDateField`, `AppCategoryField`, `CategoryIcons`, `ClinicalCaseContext`, `LocaleChoices`, `DirectionalIcon`, `NativeTextStyle`, `LifecycleState`, `ScreenBusyEffect`, `BlockedBackHandler`, `RefreshOnResume`, `PullToRefresh`, `PagedLearningQuestions`, `PracticeLauncher`, `LearnerSectionSwitcher`, `QuestionLanguageSelector`, `LearningQuestionChips`, `StartupBrand`, `AppWritingText`, `ChoiceVisualState`, `AppSuccessText`, `IconLookup`, `MaterialIcons`, `SharedComponentPreviews` (179 — the design-system reference screen; keep it current).
Needing change: `AppUiPrimitives` (tokens/tints), `AppLayout` (surface levels), `AppPresentation` (recovery panel), `QuestionCards` (feedback), `EmptyState` (message size), `AppThemePicker` (curation), `AppDrawer`/`AppDrawerContent` (sections/badges).

### Learner screens `:shared` (34 files)
Home (528) ● Library (329 + 193 + 295 VM) ● Detail (243 + 147 VM) ● Quiz (476 + 1 793 VM + 284 + 187 + 118 + 131 + 230 + 290 + 84 + 65 + 112 + 88 + 66 + 41) ● Bookmarks (350) ● Mistakes (197) ● Fragile (191) ● History (215 + 197) ● Analytics (252 + 214 + 138 + 113 + 52) ● Planner (284 + 283 + 36 + 31) ● Offline (456 + 383) ● Profile (190 + 101) ● Settings (89 + 143) ● Tips (62) ● Feedback (191 + 161).

### `:app` screens (119 files)
Auth/launch (Login 135, ServerSetup 261, ChangePassword 208, AuthViewModel 225) ● App root (MukhtabirApp 202, MainActivity, Application) ● Navigation (AppNavGraph 620, AppRoutes 44, AppNavigationState 11, AuthenticatedAppShell 142) ● Questions/authoring (Editor 331 + 566 VM, Image 153 + 193 VM, Drafts 92, Translation 49, Association 84, Knowledge creator 97) ● Master exams (Screen 391, Editor 254 + 674 VM, Review 346, Draft library 344, Results picker 64, Target picker 126, CSV 113, Summary 52, Validation 53) ● Admin (Users 173 + 184, Permissions 401, Content 250 + 335, Tags 251, Moderation 248 + 203, Managed 206 + 244, Account 153 + 147, Active accounts 110, Verification 164, Operator tools 215) ● Knowledge (Map 204, Detail 110, Cases 194 + 131, Case stem 123, Reader 41) ● Groups (285) ● Categories (296) ● Notices (117) ● Sessions (91 + 73) ● Transfer (484 + 362 + 59) ● About/manual (47, 126) ● Settings (51 + 83 + 74 + 80) ● Previews (179).

### Demo (10 files)
`DemoActivity` 201 ● `DemoShell` 296 ● `DemoStore` 235 ● `DemoSessions` 190 ● `DemoProgress` 165 ● `DemoCatalog` 146 ● `DemoFixtures` 99 ● `DemoOffline` 65 ● `DemoExpiry` 17 ● `StandaloneDemoTest` 493.

---

## Appendix B — measurements used

| Metric | Value |
|---|---|
| Kotlin files / lines | 339 / 43,863 |
| UI files consuming `AppLayoutTokens` | 101 |
| Raw `.dp` outside the token file | 71 (in 24 files) |
| `AppSection` / `AppCard` / `AppPageHeading` | 81 / ~50 / 43 |
| `AppConfirmationDialog` / `AppBottomSheet` / `AlertDialog` | 68 / 11 / 1 |
| `AppLoadingIndicator` / `PullToRefresh` | 75 / 12 |
| `LazyColumn` / `verticalScroll` / `LazyVerticalGrid` | 39 / 27 / 1 |
| `heading()` semantics | 29 |
| Snackbar references | 9 |
| Typography calls `bodySmall` / `bodyMedium` / `bodyLarge` | 75 / 28 / 12 |
| Typography calls `headlineSmall` / `headlineMedium` / `headlineLarge` | 4 / 3 / 0 |
| Theme variants / shape extremes | 18 / 0–34 dp |
| String parity EN/AR | 1,911 / 1,910 (100 % translated) |
| Demo questions / assets | 1,995 / 3.8 MB |
| Nav routes | 56 |
| Elevation uses | 2 (`AppHero`, `AppActionPanel`) |
