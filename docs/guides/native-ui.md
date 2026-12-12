# Native UI/source guide

Production code is under `app/src/main`, standalone demo code under `app/src/demo`, and code and resources compiled by both apps under `app/src/shared`. Paths in the table are relative to each source folder’s `java/com/mukhtabir/android/`. Follow [working rules](../working-rules.md); verification belongs in the [checklist](../verification/checklist.md).

## Source ownership

| Owner | Responsibility |
| --- | --- |
| `core`, `data`, `ui`, `util` | Storage/preferences/navigation; auth/HTTP/domain DTOs; Compose; formatting. |
| `MukhtabirApp.kt`, `ui/navigation/AuthenticatedAppShell.kt` | Startup, authentication, main app routes, capability gates and account banners. More is legacy. |
| `app/src/demo`, `app/src/shared` | Standalone launcher and local services, and the shared learner screens, controllers, storage interfaces and resources. Open the demo from its own launcher. |
| `:shared` `LearnerAppShell.kt`, `AppDestinationCatalog.kt`, `LearnerSettings.kt` | Layout, drawer grouping and labels, navigation controls, and local Settings for both APKs. |
| Question editor State/ViewModel/Screen/Preview | Serializable state, writes, form, previews. Other features similarly separate controllers/state/screens. |
| `QuizSetupController.kt`, `QuizSetupStateStore.kt` | Filters/count jobs; account-checked lightweight restoration. |
| `QuizViewModel.kt`, session chrome | Writes/deadlines/download/sync/recovery; separate lifecycle-collected clock flow. |

Trace route → controller → service/DTO → Django/Vue before contract changes. Runtime `/config/` supplies limits/pagination/roles; optional reads must not block startup. Reuse controls/controllers; avoid abstractions justified only by line counts.

## UI contracts

- Case precedes question. Preserve frozen/withheld results and exam/recall reveal rules in every reader/translation. Revealed choices use 1dp feedback borders plus wrapping text/icons; unrevealed selection stays subdued. No correctness animation. Save overlays avoid layout shifts; navigation owns scroll reset.
- Preserve Arabic/English/RTL, 48dp targets, headings/selection groups, keyboard focus, 200% text and reduced motion. Announce outcomes, never clock ticks. Localize display numbers/dates; keep protocol values unchanged and missing translations/dates explicit.
- Main and Demo use the original fresh-install spacing. Noto Sans Arabic is the Arabic default and Inter is the English default. The API 23–25 regular, medium, semibold and bold faces are static instances of the existing OFL-licensed variable fonts. Other supported variable fonts use Amiri on API 23–25. Preserve explicit font selections, Arabic line-height floors and the 13sp metadata floor. Reading size, spacing, width and reset also apply to Help/Privacy. Coordinate shared palette seeds and keys with Vue and PDF exports.
- Fields preserve cursor/composition, Next/Done and memory-only password visibility. Collapsed sections retain forms. Editors protect dirty targets/exits, reveal/focus invalid fields and preserve drafts through failure; Categories flushes encrypted drafts before exit. See [recovery policy](offline-and-recovery.md).
- Home prioritizes saved-work recovery, then shows mode and question position for one ready ordinary quiz or offers a chooser for several. Continue checks and opens the exact session. The quiz header and system Back share the Pause and leave confirmation, and the dialog offers sync, retry or review when leaving is blocked. Exact-session status checks reconcile uncertain pause and resume without replaying writes. Only fresh planner progress gets a ring. Heatmap includes session-only days; charts retain localized summaries and detailed values. Bookmarks filters apply to the loaded page; library labels explain combined/any-tag restrictions. Import cards retain status/reports/explicit uncertain-outcome review.
- Welcome/login use a scrollable keyboard-aware 520dp cap; server → language, with downloads/retry/help/privacy reachable. Demo learning stays separate from private progress. Personal History is user-scoped; all-user History and authoring/admin actions require their capabilities.

## Adaptive layouts

- Main and demo share the Home, Library, Practice and Bookmarks tabs and rail. Font scale and width choose the rail (600dp base) and the library/results panes (900dp base). The shared shell handles the adaptive layout, screen headers, selected tab, drawer, theme background and busy navigation controls. Each app owns its route registration, capabilities and busy state. Preserve selected detail through resize and keep account/server ownership.
- Practice puts mode and count before optional source filters. Start shows the selected scope and validates against availability/runtime caps. Start pins when height permits. An Analytics category request configures Study after setup and category reads settle, then waits for the learner to start.
- Ordinary Results and the History detail screen share the score headline and frozen review list. Wide review opens the reader beside the list and narrow review opens a full sheet. Keep saved summary and explicit refresh when review is withheld. In assigned attempts, the compact clock and question navigation stay above and below the reader, and a pending current answer makes Save the primary action.
- Downloads leads with saved packs. Manage downloads offers Whole bank, Focused and By IDs with one Download action and persistent progress. Planner shows Today and the last seven server-dated days, with an editor on a separate screen. Settings remains reachable above the main drawer destinations.

## Learner demo

The standalone app appears as **مختبر تجريبي** in the Android launcher and opens on Home. The primary bar and rail expose Home, Library, Practice and Bookmarks. The drawer exposes secondary destinations, including History, the Review notebook, Planner, Analytics with Activity, Profile and downloaded practice. Both apps use the same learner screens, controllers and local Settings. Changes to shared UI appear in both APKs when built from the same revision. For new learner destinations, register the route in both apps when the demo can supply it from local data. The demo saves answers, unfinished sessions, History, bookmarks, planner data and offline packs in app-private storage across restarts. Clearing app data, uninstalling or selecting Reset Demo clears personal progress. Demo Connection controls simulated availability and one-shot failures. Ordinary practice uses the bundled bank even in airplane mode while the simulated connection is enabled.

The demo bank includes 1,995 questions. It contains 547 questions from the canonical Arabic exam collection, 500 bilingual PreTest Psychiatry questions, 473 Arabic MedYear5 questions, 288 Behavioral Psychology questions, and 187 Syrian Board Psychiatry questions from January and April 2026. Choose a source in practice setup or when preparing an offline pack. Select `الطب النفسي – طب سنة 5` to narrow by any of its six topics, or use `jan26` and `apr26` to filter by the corresponding Syrian Board exam tag.

Study, exam and recall allow up to 100 questions per session, with one unfinished session per mode. New exams have a 60-minute timer. Offline packs allow up to 100 selected questions each. Full-bank download, assigned exams, groups, authoring and administration require the main app.

The demo works through January 19, 2027, in Damascus time. At midnight it switches to an expiry screen and retains saved progress on the device. The cutoff uses the device clock. For a future demo release, update `lastDay` in [DemoExpiry.kt](../../app/src/demo/java/com/mukhtabir/android/demo/DemoExpiry.kt) before building the APK. The check and the displayed date use that same value.

The [exam snapshot](../../app/src/demo/assets/reviewed_questions.json) uses the [canonical exam import selection](../../../backend/import_data/import_manifest.json) and keeps its Arabic text and `mmmyy` exam tags. The [PreTest snapshot](../../app/src/demo/assets/pretest_psychiatry14.json) uses the [13 reviewed chapter exports](../../../backend/import_data/extracted_and_reviewed/pretest_psychiatry14_ar/README.md) with Arabic originals, English translations, chapter categories and inline shared cases. The [MedYear5 snapshot](../../app/src/demo/assets/medicine_year_5.json) uses the [reviewed topic exports](../../../backend/import_data/extracted_and_reviewed/medicine_year_5/study_edition/by_topic/README.md), including the 22 supplement questions and three previously revised questions. From the Android root, regenerate it with `python3 app/src/demo/export_medyear5.py` or pass `--check` to verify the bundled bytes. Demo question, category and case IDs use 2⁵² plus the first 13 hexadecimal digits of their UUIDs. The seeded bookmarks, history and offline pack are drawn from the exam snapshot.

The [Behavioral Psychology and 2026 Syrian Board snapshot](../../app/src/demo/assets/behavioral_and_syrian_board_2026.json) keeps the reviewed Arabic wording, answer keys, explanations, source labels, pages and tags. It uses the study exports for [Behavioral Psychology](../../../backend/import_data/extracted_and_reviewed/behavioral_psychology/import/questions.json), [April 2026](../../../backend/import_data/extracted_and_reviewed/syrian_board_april_2026/import/questions.json) and [January 2026](../../../backend/import_data/extracted_and_reviewed/syrian_board_january_2026/import/questions.json).

From the Android root, run `python3 -B app/src/demo/check_demo_assets.py` with the reviewed exports present in the sibling backend checkout. The read-only check compares the files named in `DemoFixtures.kt` with the reviewed exports, verifies question order and metadata, and checks for duplicate IDs across the four files.

Study and exam send queued answers at explicit sync. Recall submits directly. A lost response commits the sample write before reporting failure, so the ordinary recovery controls reconcile saved state. Downloaded practice remains available while disconnected. An explicit upload retry uses the frozen completion ID and data. The standalone demo sources reference no production app, HTTP transport, sign-in, account storage or server configuration.

## Shared design APIs

- `AppButton`: Small/Medium/Large visual heights 32/36/48dp; Filled/Secondary/Outlined/Text; Default/Danger. All retain 48dp targets and wrapping. Primary/secondary aliases use Large, compact/outlined/text Medium. Destructive labels stay explicit.
- `AppScreenBar` shares title/insets/navigation/actions; tabs/rail share the icon pill. `AppSheetSize`: Half/Standard/Full = 50/85/100%, bounded by available height; default Standard, question map Full; constrained sheets scroll actions.
- `AppShapes`/`AppSurfaces` own semantic geometry/fills; keep component-only dimensions local. Titles 22/19/17sp, labels 15/14/13sp, headlines 34/30/26sp; preserve Arabic line-height floors. `SharedComponentPreviews.kt` covers modes, narrow Arabic and large text; source is not rendered evidence.

- `AppDrawerHeader`, `AppDrawerItem`, `AppTopBar`, and the primary navigation bar/rail are composed by the shared shell. Both apps use the shared grouped drawer and Settings shortcut. The demo supplies its branded title, local learner and connection simulation; the main app supplies the account and server controls. `AppDivider` separates Library and moderation rows as well as drawer, Profile and Login content.
- `AppCheckboxRow` accepts a plain label or custom label and supporting content. Keep the checkbox passive inside the 48dp-minimum toggle row. Admin Users and Permissions keep their own selection and enablement rules.
- `EditorSectionsMenu` supplies section navigation for the question and assigned-exam editors. The screens retain their validation and dirty-exit guards. Transfers keeps independent Import and Export scroll positions and retains the drafts and queue across tab changes.
- `AppCategoryField` uses a read-only anchored field and bounded menu. Callers supply the choices, current selection, missing-category label and validation focus. `AppMenuItem` supports standard category rows and compact quiz command rows.
- `AppActionPanel` shares card insets. Use Selection for the tinted library actions and Elevated for the quiz setup summary. Callers choose when and where the panel appears.
- `AppProgressBar` defaults to Standard (4dp). Thin (2dp) and Thick (8dp) are available and are shown alongside Standard in the shared preview. All three share the same colors and range semantics.
- Name measurements by design role even when today’s values match. Keep renderer-specific measurements with their component, such as analytics chart marks, startup artwork and the profile avatar. The shared shell handles insets. Each app supplies navigation callbacks.

### Shared feature presentation

- `AuthoringFields.kt` shares choice text/correct/reorder/remove controls and exact-name tag entry. Editors retain stable choice IDs, validation/focus wrappers, suggestion limits and mutation guards. `AuthoringQuestionPreview.kt` renders authoring/reconciliation case context before the question; active/frozen learner readers retain their own reveal rules.
- `LearningSelectors.kt` shares nullable/required confidence and rating controls; `LocaleChoices.kt` shares app-language choices and exact authoring locale keys. Callers retain selection state, defaults, saves, recovery, app recreation and permissions.
- `AuthoringRecoveryPrompt` is the mandatory Restore/Discard startup decision; `EditorRecoveryControls` remains the inline encrypted-recovery UI. `ScreenBusyEffect` reports a caller-defined lock and clears it on disposal; Back handling and resource cleanup remain local.
- `AppSearchPicker` supplies bounded lazy lookup presentation with search/status/content/action slots. Callers own request drafts, freshness, staging, missing selected targets and action gates. Reuse `AppPagination`, `AppSearchRow`, `AppPageHeading.action` and `AppSwitchRow` rather than rebuilding their geometry/semantics.
- `ExportArtifactActions` presents Save and shares only an already-saved document URI with read grants; file pickers, artifacts and writes remain controller-owned. `AppDateField` opens date-only pickers with caller parsing/formatting and a click-time initial date; exam timezone/DST handling stays in its date/time field. `masterexams/MasterExamSummary.kt` shares list summaries with caller-owned notices/actions and containers.

### Charts and activity

- Analytics charts, planner progress and calendar cells share roles derived from the native theme. Tap a chart to inspect a date and open Daily values for the same data as text. Line points use a ring for selection and bars use a cap. Nonfinite chart points leave gaps.
- Heatmaps use a dash for no activity and one to three bars for increasing activity. A session-only day stays active. Numbered cells show question counts, and both modes offer localized dates and daily counts. Activity identifies the displayed period if changing ranges fails and the previous data remains visible.

### Optional UI priorities

- Evaluate pinning Save and Discard in long editors.

### Future consolidation shortlist

Only with real callers: labelled multi-series chart colors/markers and motion-gated state durations. Main and Demo provide opt-in haptics for ordinary quiz answer selection and confirmed saves. Enabling the preference previews a light pulse. The shared feedback uses Android touch vibration and falls back to view feedback when direct access is unavailable. Preserve defaults and device haptic settings and avoid duplicate announcements.

## Artwork and diagnostics

Both apps use the shared transparent `@mipmap/ic_launcher` PNGs generated from [the square **مُختبِر** calligraphy master](../../artwork/app_icon.png). Run `python3 artwork/generate_launcher_icons.py` with FFmpeg to export all densities with the master’s framing. Verify readability and launcher normalization on a device.

Both system splashes use the original launcher PNG at a larger size on the dark startup background. The shared in-app splash fits the emblem up to 224dp and sweeps right to left with an eased 650 ms reveal and gentle scale-up. Reduced motion shows the full emblem immediately. The sign-in wordmark has its own generator, `python3 artwork/generate_startup_wordmark.py` (Fontconfig/Pango/Cairo).

Device diagnostics when authorized: `adb devices -l`, `adb shell pidof com.mukhtabir.android`, `adb logcat --pid=PID -v threadtime`. Signing stays external; verify minified serialization/navigation before distribution.
