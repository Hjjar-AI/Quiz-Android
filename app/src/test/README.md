# Android regression suites

The regression sources follow the three Android modules. Main-app tests remain under `app/src/test`, shared tests live under [`app/src/shared/test`](../shared/test), and standalone demo tests live under [`app/src/demo/test`](../demo/test). The [recorded hosted JVM run](../../../docs/verification/checklist.md#library-test-lint-and-release-inspection-fixes) passed all 371 cases at its recorded revision. The [verification checklist](../../../docs/verification/checklist.md) records the newer cases awaiting execution.

GitHub Actions workflow **03 – Checks – Compilation and JVM** runs all three suites with `operation=jvm` and `confirm=true`. `operation=jvm-coverage` adds AGP’s opt-in JaCoCo reports with per-module line and branch counts. Reports and JUnit XML are retained separately for each module. The `all` option adds compilation to the standard JVM run.

## Coverage map

| Area | Classes | New cases | Scenarios |
| --- | --- | ---: | --- |
| Connection files and server profiles | ServerConnectionFileTest, ServerSettingsTest | 19 | URL restrictions/private HTTP, IPv6, BOM, file byte limits, public identity metadata, authentication gates, known-profile restoration, explicit address aliases, no merging distinct profiles, stale authentication callbacks, imported-slot bounds/replacement |
| Private storage and recovery | SessionDraftStoreTest, EditorRecoveryTest, MasterExamRecoveryTest | 30 | Authenticated binding, UUID/account changes, expiry/logout, retained drafts, invalid bounds/capacity without data loss, editor keys, corrupt recovery, explicit restore/discard, frozen master attempt/question/answer identities, finish markers, independent ordinary/master drafts |
| Saved navigation | LearnerSavedStateTest | 7 | Account isolation, destination keys, applied versus draft filters, page clamps, expanded identity, immutable saved snapshots |
| Validation and images | ApiValidationDetailsTest, QuestionImageDataTest | 19 | Allowed fields/locales/indices, nested-depth/message limits, control characters, machine reasons, byte bounds despite incorrect content length, cancellation, base64 and bitmap scaling |
| Read-only localization | QuestionLocalizationTest | 13 | Regional fallback, complete question/options applied together, malformed/partial translations, answer/feedback reveal guards, confirmed feedback precedence, independent case fields and original snapshot preservation |
| Authoring input | QuestionTranslationDraftTest, ModerationTagDraftTest | 17 | Stable choice identities across reorder/add/remove, surplus stored translations, partial translation validation, locale shape, exact comma-containing tags, Unicode code-point limits and contradictory tag mutations |
| Authentication | AuthViewModelTest | 14 | No-cookie startup, credential submission/failure, duplicate-login guard, saved-session read failure/retry/denial, profile ownership and deferred permission updates, forced-password gate, forget and failed logout |
| Personal/all-user History | HistoryViewModelTest | 15 | Account query scope, submitted versus draft filters, validation, pagination reconciliation, page-size clamps, failed reads preserving rows, detail identity/retry/collapse, cancellation of pending detail, saved filters and duplicate reads |
| Planner | PlannerValidationTest, PlannerViewModelTest | 17 | Strict Gregorian dates, local validation, tags/categories, revision preconditions, dirty drafts, uncertain writes, accepted save followed by failed read, stale deletion, explicit conflict resolution, stored recovery without replay and duplicate-write guard |
| Device sessions | DeviceSessionsViewModelTest | 13 | Read failure versus empty state, preflight absence/failure, confirmed/current revocation, password guards/clearing, lost response, explicit read and acknowledgement before replay, failed reconciliation and refresh, negative acknowledgement and duplicate reads |
| Native theme contrast | NativeContrastTest | 5 | Opaque ink, light/dark and multiple surfaces, derived error ink for all theme preferences, system versus fixed theme selection |
| Shared Compose components | SharedComponentInteractionTest | 15 | Stable choice IDs/removal, disabled edits, exact tags/clear confirmation, confidence/rating/locales, recovery permissions, failed-read picker selections/paging/scrolling, export action locks/URI grants, busy-effect disposal, click-time dates and case-before-question previews |
| Standalone demo | StandaloneDemoTest | 15 | Launcher and permission isolation, Damascus expiry boundary, connection and one-shot reads, bilingual PreTest and chapter filtering, recall/exam reveal, translated study feedback, lost answer/Finish receipts, persistence/reset, 100-question limits, stale planner writes, and downloaded upload deduplication across History/planner/analytics |
| Existing transport and DTO suites | ApiClientTest, ApiErrorContractTest, PersistentCookieJarTest, DtoContractTest | — | CSRF, error reasons, cookies, cancellation, uncertain transport, export cleanup, decoding and outgoing service contracts |
| Existing learner and rendered UI suites | NavigationContractTest, SessionPresentationTest, DownloadedSessionSyncTest, OfflineStudyFlowTest, AppNavigationInteractionTest, QuizQuestionInteractionTest, OfflineStudyScreenInteractionTest | — | Navigation/capability gates, study/exam/recall, downloaded answer sync, local completion, restoration, case order, feedback locks, RTL/large text and answer targets |

### Android transport, foundations and quiz follow-up

The follow-up adds 46 JVM cases across the main, shared and demo modules. The main module covers app-link round trips, typed inactive-account transport and persisted offline lock, quiz-start request bodies, Excel downloads, redaction, localized errors, preferences, reminders, manifests, resource/Help/Privacy parity, and navigation. The quiz cases cover recall reveal, answer/confidence/reflection, book and blueprint setup, pause, countdown and overtime, local navigation, sync conflicts, and lost answer and Finish responses. The shared module covers setup restoration, capabilities, formatting, content limits, Arabic search, explicit request IDs, and theme palette opacity. The demo cases validate the packaged bank and source-filtered quiz starts. Existing demo cases now obtain question identities from the current packaged bank.

### Feature and screen follow-up

The follow-up adds 41 JVM cases across the three modules:

| Area | Cases | Scenarios |
| --- | ---: | --- |
| Features and services | 23 | Question creation receipts, exam drafts and their ownership, master exam lifecycle/eligibility and answer slots, import preview/commit and unlock recovery, export permissions/artifacts, partial moderation, account administration, dashboard stale sections, analytics ranges, History cancellation, planner revisions, Library selection and cancelled reads, rating recovery, group visibility, notices, and session/CSRF cookie behavior. Both main and demo exercise stale planner revisions. |
| Screens and platform | 18 | Shared loading/empty/error/content states, Markdown scripts and literal code, Android app-link resolution, Privacy search and storage rules, resume refresh and saved-state restoration, reading preferences and font weights, chart dates/descriptions, share failure, private localized notifications, validated network callbacks, language changes, Arabic RTL, large text, focus, touch targets and polite announcements. |

These classes are part of the standard JVM selection. Use the [focused JVM command](#feature-and-screen-run) when a later change calls for a targeted rerun.

### Android device and contract follow-up

New JVM cases cover pending blueprint counts after permission loss, exact source data and explicitly empty question IDs on the wire, a shared demo practice/download selection, reopening old demo history and offline packs, and the API 25/26 font fallback boundary. Workflow 07 uses the packaged apps for Arabic and English navigation, keyboard access, validation, rotation, text growth and side-by-side installation. [Workflow 07 scope](../../../docs/guides/git-and-github.md#workflow-07-scope).

### Learner UI consolidation

Updated font and contrast checks for the bundled Amiri weights and the actual reader surfaces. Added regression coverage for consolidated navigation and restoration, applied-filter removal, searchable multi-select, labeled chart ranges and daily values, learner-only Home totals, History Back, Planner conflict choices, the offline question map, and whole-bank versus focused download scope. The hosted demo device check opens Library from the primary tab after verifying that the drawer opens.

## Test architecture and fixtures

JUnit 4, Robolectric API 33, the existing Compose test artifacts and MockWebServer remain pinned to the project dependencies. The shared and demo modules reuse the project’s existing dependency pins. HTTP ViewModel suites instantiate real ViewModels, services and ApiClient. `testing/HttpViewModelTest.kt` owns their ViewModelStores, local HTTP server and Main dispatcher; bounded response gates exercise busy guards without timing sleeps. Teardown releases held responses, clears ViewModels and closes the server/dispatcher.

The existing `TransportMasterKeysShadow`/`TransportPreferencesShadow` substitute encrypted preference creation only. These suites exercise real storage policies and recovery code, but do not verify AndroidKeyStore or ciphertext. New fixtures are synthetic and checked against current Android DTOs/services, not captured from a deployed server. Existing DTO fixture provenance remains in [contracts/README.md](resources/contracts/README.md). No frontend or backend contract changes are included.

## Run commands and approval

[Project policy](../../../docs/working-rules.md#milestone-test-approval) requires explicit approval before running these commands, including their compilation work. Run once after checking the installed/cached toolchain, system-wide active builds and available memory using the [verification workflow](../../../docs/guides/build-and-setup.md#verification-workflow). Keep output in one local log. These commands preserve versions and use the existing caches; do not fill cache misses or change dependencies without separate authorization.

Full suite, including all newly prepared classes and existing regression classes:

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest :shared:testDebugUnitTest :demo:testDebugUnitTest -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain > /tmp/mukhtabir-android-regression-tests.log 2>&1
```

For a focused run, select one module task and add its `--tests` filter. Use `:shared:testDebugUnitTest` for shared validation, theme contrast, and session presentation. Use `:demo:testDebugUnitTest --tests '*.StandaloneDemoTest'` for the standalone app. The remaining examples also include main-app packages:

- Storage/connections/navigation: `--tests 'com.mukhtabir.android.core.*'`
- Transport/DTO/localization/image limits: `--tests 'com.mukhtabir.android.data.remote.*'`
- Authentication: `--tests 'com.mukhtabir.android.ui.auth.*'`
- History: `--tests 'com.mukhtabir.android.ui.history.*'`
- Planner: `--tests 'com.mukhtabir.android.ui.planner.*'`
- Device sessions: `--tests 'com.mukhtabir.android.ui.sessions.*'`
- Authoring inputs: `--tests '*.QuestionTranslationDraftTest' --tests '*.ModerationTagDraftTest'`
- Existing learner/UI regression: `--tests '*.ui.quiz.*' --tests '*.ui.offline.*' --tests '*.ui.navigation.*'`
- Theme contrast: `--tests 'com.mukhtabir.android.ui.theme.*'`

Approved component milestone selection (15 shared-component cases plus six existing quiz/offline interaction cases):

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest --tests '*.SharedComponentInteractionTest' --tests '*.QuizQuestionInteractionTest' --tests '*.OfflineStudyScreenInteractionTest' -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain > /tmp/mukhtabir-android-components-tests.log 2>&1
```

Each module’s JVM task discovers its test classes. Package filters provide focused suites without aggregate JUnit classes that could run cases twice during full discovery. Test counts above count methods; table-driven boundary cases add multiple assertions within individual methods.

Focused command for the three follow-up groups, subject to approval for test execution and compilation:

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew \
  :app:testDebugUnitTest --tests '*.AppLinksTest' --tests '*.ApiClientTest' --tests '*.DtoContractTest' \
  --tests '*.OfflineStudyFlowTest' --tests '*.AndroidResourcesContractTest' --tests '*.PreferencesAndRemindersTest' \
  --tests '*.NavigationContractTest' --tests '*.QuizEngineTest' --tests '*.DownloadedSessionSyncTest' \
  :shared:testDebugUnitTest --tests '*.LearningPrimitivesTest' --tests '*.QuizSetupStateStoreTest' --tests '*.NativeContrastTest' \
  :demo:testDebugUnitTest --tests '*.StandaloneDemoTest' \
  -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain \
  > /tmp/mukhtabir-android-follow-up-tests.log 2>&1
```

### Feature and screen run

The focused command includes the new and existing cases in these classes. It requires approval for JVM execution and the associated compilation.

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew \
  :app:testDebugUnitTest --tests '*.OperatorFeatureFlowTest' --tests '*.LearnerFeatureFlowTest' \
  --tests '*.HistoryViewModelTest' --tests '*.PlannerViewModelTest' --tests '*.PersistentCookieJarTest' \
  --tests '*.ScreenPlatformInteractionTest' --tests '*.AppLinksTest' --tests '*.AndroidResourcesContractTest' \
  --tests '*.NetworkMonitorTest' --tests '*.PreferencesAndRemindersTest' \
  :shared:testDebugUnitTest --tests '*.MarkdownAndChartTest' --tests '*.AppFontsTest' \
  :demo:testDebugUnitTest --tests '*.StandaloneDemoTest' \
  -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain \
  > /tmp/mukhtabir-android-feature-screen-tests.log 2>&1
```

## Remaining coverage limits

Remaining automated gaps include category exit flushing, master-exam deadlines and full participation, batch import failures, further admin and editor operations, charts under varied screen sizes, and additional screen-state and cancellation combinations. Line and branch coverage remain unmeasured.

Device rotation, actual process death, API 23 behavior, AndroidKeyStore/encrypted files, real provider/camera handling, TalkBack/keyboard/contrast for every rendered state, reminders/notification permissions, deployed proxy/HTTP/HTTPS behavior and backend concurrency remain separate checks in the verification checklist.
