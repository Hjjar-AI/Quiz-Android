# Verification status and remaining checks

Current evidence and pending verification only. Reusable implementation guidance stays in the [native UI](../guides/native-ui.md) and [offline/recovery](../guides/offline-and-recovery.md) guides.

## 2027-01-02 Arena UI review

Applied the shared spacing and corner scale, larger body text, stronger choice feedback, three default-open read-only sections, and removal of the unused compact button wrapper. Compact labels retain their existing sizes. Reference accordions remain collapsed because they can render full Markdown objectives in library cards. Neutral exam and recall selection retains its existing tint.

The branch's source gates passed, including the symbol gate that missed the illegal Kotlin override declaring default arguments. The reviewed tint simulation included the Weather gradient stop and the selected-choice border. Minimum modeled Oklab fill separation rose from 0.0060 to 0.0256, with a minimum 6.22:1 text ratio and 3.94:1 border ratio for the proposed values. This is source-level modeling. [Device and visual verification](../workPlan.md#2027-01-02-arena-ui-follow-up) remains pending.

On `07498a601026086ba4b6a7c0ad3564c54dcf9213`, hosted [Repository Integrity](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/53287750216) passed. [Debug compilation](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/53287746797/attempts/2) passed on attempt 2 with `confirm=true` and `operation=compile-debug`. Attempt 1 timed out during checkout before Gradle ran. The [baseline emulator run](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/53289409957) was created at 11:13:35 UTC on the same commit, attempt 1, with `confirm=true`, `api=both` and `checks=device`. Both app verdicts passed on APIs 29 and 35.

The preferences follow-up uses the primary device locale for Arabic and English, with Arabic as the fallback. Saved explicit language choices take precedence. The shared picker features Iris, System, Light, Dark and Contrast in a fixed order, with all other themes available under More themes. Repository Integrity and diff whitespace checks passed locally. Fresh-install locale behavior, picker interaction and compilation are pending verification.

The [preferences JVM workflow](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/53291826563) passed on `5c40a4073ea67537a01e07a269f8dfbd482d42cf` with `operation=jvm` and `confirm=true`. The [emulator run](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/53292383079) on the same commit, attempt 1, built both apps with `confirm=true`, `api=both` and `checks=device`. Both Main startup hierarchies showed the English server connection action. The scripted check assumed initial Arabic and aborted before Demo device verification. The capture now accepts either initial language and switches through the app controls for the same bilingual assertions.

## 2026-12-13 Ordinary quiz continuation and Android polish

Main and Demo share the visible pause confirmation, exact-session recovery and Home continuation. The shared UI now uses the fresh-install spacing, locale defaults and derived control colours. Results, category icons, the drawer and startup were updated. The app splash fits the larger emblem and eases its right-to-left reveal and scale. The bundled static Inter and Noto Sans Arabic faces were instantiated from the existing OFL-licensed assets using HarfBuzz 12.3.2, with each non-weight axis pinned to its default.

Kotlin PSI parsed 50 changed production files. Source checks covered 438 string references in both languages and their indexed placeholders, 92 cached Compose icon imports, eight static font weights, seven byte-identical launcher PNGs, splash mask geometry and diff whitespace. ADB could not open its local listener for the quick baseline. [Remaining checks](../workPlan.md#december-android-polish-and-ordinary-quiz-verification)

Updated the Main, Shared and Demo JVM regressions for the retired Compact preference, pause confirmation, lost pause and resume responses, exact session restoration, older Android font weights and selected-state colours.

Quiz haptics now use touch-classified vibration in Main and Demo when opted in, and enabling the preference previews a pulse. Kotlin PSI parsed the three changed Kotlin files. Source manifest and bilingual resource checks passed. Physical-device vibration is pending.

On `d7d15e4a84634e04691bafeb3a8aadda2d01baae`, attempt 1 on `main`, all three runs stopped at `:shared:compileDebugKotlin` on a nullable `syncConflict` access in the pause dialog. The JVM run (`operation=jvm`) and production lint started at 01:38:25 and 01:38:27 Damascus time. The emulator run (`api=all`, `checks=device`) started at 01:38:29. Each used `confirm=true`. The APK producer failed, so all emulator jobs were skipped. The follow-up uses the checked conflict snapshot. [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49035472873) · [Lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49035476271) · [Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49035479446)

On `284b9fb33260805b2213faba31a2c0cde593d3c5`, attempt 1 on `main`, `compile-debug` started at 10:21:51 Damascus time with `confirm=true`. Shared and Demo compiled. Main reached `:app:compileDebugKotlin` and failed because the leaderboard called the internal Shared contrast helper. The helper is now public for that caller. [Debug compilation](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49081398005)

The corrected revision `a5a389f4ec8f34a73efd284930f7a17135b16423` passed debug compilation. All runs used attempt 1 on `main` and `confirm=true`. Times below are Damascus local time. [Debug compilation](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49081681712)

| Workflow | Start | Inputs | Retained result |
| --- | --- | --- | --- |
| [03 JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49081977131) | 10:28:38 | `operation=jvm` | 400 passing tests with zero failures, errors or skips. Main passed 307, Shared 77 and Demo 16. |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49081980205) | 10:28:41 | `confirm=true` | Zero errors and 107 warnings across Main, Shared and Demo. |
| [07 Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49081983179) | 10:28:43 | `api=all`, `checks=device` | Both APKs built. Eleven of 12 app/API combinations passed. API 35 Demo captured both text scales and passed both navigation checks and Settings rotation. ADB failed while pulling the co-installed Main APK for byte verification. A separate ADB failure during cleanup obscured the original error in the provenance report. |

Both packaged APKs declare vibration permission. Comparing the API 34 launch recordings at 360 × 640, the app emblem measured about 181 pixels across versus 116 pixels in the previous run. Android animation scales were zero in both captures. Verify the animated reveal with system animations enabled and verify vibration on a physical device.

The API 35 capture helper now hashes the installed APK on the device and compares the digest with the producer receipt. It can recheck ownership after a transport interruption before retrying an observation, and retains the original error alongside any cleanup error. Local fixes cover preference writes, manifest and backup configuration, app-bundle language resources, Markdown clicks, wordmark sizing and the reported production Kotlin compiler warnings. Kotlin parsing, XML and Python syntax, workflow policy and diff checks passed. Hosted compilation, JVM, lint and API 35 device verification remain pending for these changes.

On `f8574a89cc056865eb95d38ed98e594b34baa760`, all three runs used attempt 1 on `main` and `confirm=true`. Each reported the same Main Kotlin compiler error in question-image draft restoration, which still referenced the old context name. The JVM run (`operation=jvm`) started at 11:03:08 Damascus time. Shared passed 77 tests and Demo passed 16. Main produced no test report. Production lint started at 11:03:10 and produced partial reports with zero errors and 36 warnings across Shared and Demo. The emulator run (`api=35`, `checks=device`) started at 11:03:12. The APK producer failed before the device job. [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49084984983) · [Lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49084988352) · [Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49084991853)

Draft restoration now passes the retained application context to the image decoder. The lint follow-up declares the Demo backup policy for older Android versions and documents why the Shared locale switch and Markdown touch delegation satisfy the app-level requirements.

On `1e988cbcebb0bb00e4af70d4e638fad2d81a860d`, attempt 1 on `main`, [debug compilation](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49086355745) passed before the blocked checks were dispatched. All runs used `confirm=true`. Times below are Damascus local time.

| Workflow | Start | Inputs | Retained result |
| --- | --- | --- | --- |
| [03 JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49087001615) | 11:25:47 | `operation=jvm` | 399 of 400 tests passed. The Main manifest test expected each host to share a data element with the scheme. |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49087005153) | 11:25:49 | `confirm=true` | Zero errors and 64 warnings. Main reported 31, Shared 19 and Demo 14. |
| [07 Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49087008349) | 11:25:51 | `api=35`, `checks=device` | Both APKs built. The final verdict confirmed both apps passed, including Demo co-installation. |

The manifest test now reads the scheme and host declarations within each intent filter, matching Android's routing behavior. It still requires exactly the questions and exams hosts and rejects a filter for the scheme that has no host. The [JVM rerun](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49088153454) on `984c1504d85c481c33c6ce373255639e2866015d` started at 11:38:27 Damascus time, attempt 1 on `main`, with `operation=jvm` and `confirm=true`. The retained XML confirms all 400 cases passed with zero failures, errors or skips. Main passed 307, Shared 77 and Demo 16. The corrected manifest test passed.

## 2026-12-12 Learner UI consolidation

Implemented shared spacing, semantic shapes, Amiri Bold headings, selection and status treatments, and common navigation, picker, reader and result components. Updated the main and demo learner shell and the Home, Practice, Library, Bookmarks, History, Analytics, Planner, Downloads, Profile and Settings flows. Main server setup, sign-in and assigned exams use the same controls. The Light tile previews a warm native border, and reading surfaces use the shared light/dark contrast derivation.

Production Kotlin syntax, bilingual string references and placeholders, font identity and checksum, and diff whitespace were checked locally. Compilation, focused JVM suites, and device/accessibility verification are pending approval. Verify both apps at Default and Compact density, in Arabic RTL and English, at 200% text and across phone and tablet widths. Include restored routes, guarded writes, offline and exam completion, frozen and withheld reviews, and reading-surface contrast. Compare the Home spacing and Light border candidate on device before wider adoption.

Updated JVM regressions for font weights, reader contrast, Home totals, the drawer and review navigation, searchable filters, chart labels, History and Planner recovery, and Offline download scope and map dismissal. Updated the hosted emulator scenario for Library tab navigation and the shared Practice footer.

- On `4c3381e`, debug compilation passed. The JVM run passed 389 of 391 cases. The failures were a duplicate row after filtering the searchable picker and stale demo bank assertions. The emulator workflow built both APKs, then all six capture jobs stopped on a launcher-label lookup. [Compilation](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48994330303) · [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48995942435) · [Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48995963848)
- Keyed picker rows by option ID, updated the demo inventory assertions for MedYear5, and made the emulator check use the localized in-app title. Static checks confirmed 1,520 unique question IDs, nine sources, 19 categories, and both locales of the capture labels.
- On `f464aeb227f0ef8f89f4885036602c0a2c7f7c3c`, attempt 1 on `main`, the JVM run started at 19:40:05 Damascus time with `confirm=true`, `operation=jvm`. It passed 390 of 391 cases, including all 15 demo and 73 shared cases. The picker test still saw Cardiology after entering “Neuro”. The emulator run started at 19:40:19 with `confirm=true`, `api=all`, `checks=device`. Both APKs built and all six main app reports passed. Demo stopped on an ADB font-scale read timeout (API 23), the Library title after closing the drawer (API 29), or the keyboard focus search (APIs 25, 26, 34 and 35). [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48998938931) · [Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48998967332)
- The local picker now reads the query when constructing its lazy rows, and its test checks the typed text and waits for exactly one matching row. The emulator script allows a longer bounded keyboard traversal, checks that the shell reappears after the drawer closes, and retries timed-out font-scale observations.
- On `8dd67f9eb656c5f8f2b7d8c1fb0211e965417045`, attempt 1 on `main`, the JVM run started at 20:11:59 Damascus time with `confirm=true`, `operation=jvm`. Main unit-test compilation failed at the chained picker assertion. The shared and demo suites hit HTTP 429 responses during Robolectric runtime downloads. The emulator run started at 20:12:00 with `confirm=true`, `api=all`, `checks=device`. Both APKs built and all six main app reports passed. Demo passed Arabic navigation, English keyboard navigation and Settings rotation on five APIs, then resumed Settings during the co-installation check. API 25's large-font relaunch timed out after a native zygote crash in the emulator. [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49002228191) · [Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49002230639)
- Split the picker test's text action and assertion, configured hosted Robolectric downloads to use `repo.maven.apache.org`, and made Demo relaunch checks wait for Home after a fresh start. The API 25 relaunch can retry once when the logs identify a zygote fork crash for that launch.
- On `b4c8ec749528a1353490ccb7192f2c6c08a61be0`, attempt 1 on `main`, the JVM run started at 20:44:14 Damascus time with `confirm=true`, `operation=jvm`. Unit tests compiled and 88 of 391 passed. HTTP 429 on the alternate Maven Central endpoint blocked the other 303 at Robolectric initialization. The emulator run started at 20:44:15 with `confirm=true`, `api=all`, `checks=device`. Both APKs built and the retained verdict confirmed all 12 app/API combinations passed. [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49005582380) · [Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49005583530)
- Hosted JVM jobs now verify and cache five pinned Robolectric runtime JARs before starting the suites. On `71445101e1658dfaf14ab52ab498a5a1815b32f4`, attempt 1 on `main`, the JVM run started at 22:05:53 Damascus time with `confirm=true`, `operation=jvm`. It saved the verified runtime cache and passed 390 of 391 cases. The picker accepted the typed query but timed out waiting for the filtered result rows. [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49013991927)
- On `02b80e9853771f0b8d5a98df70bb7e8b4d61f844`, attempt 1 on `main`, the JVM run started at 22:23:49 Damascus time with `confirm=true`, `operation=jvm`. It passed 390 of 391 cases. The picker still exposed Cardiology after entering “Neuro” with the scroll reset. [JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/49015845729)
- The local picker keeps the search input in place and replaces the result list when the normalized query changes. The regression checks input focus, the exact filtered result, and both retained selections. A hosted JVM rerun is pending.

## 2026-12-10 Shared Kotlin compilation failure

Both runs used `main` at `ec6f4114d12ea4a9305f25c663d7db7ca6f16413`, attempt 1. The retained Gradle logs identify an unresolved `SessionResultItemDto` in `ResultBreakdowns` as the first error in each failed job.

- **Compilation.** Workflow 03 failed in `:shared:compileDebugKotlin` and `:shared:compileReleaseKotlin`. [Workflow 03](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48434767393)
- **JVM.** The same debug compilation error blocked all three module suites. No JVM reports were produced. [JVM job](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48434767393/job/148770505071)
- **Emulator.** The main debug APK build failed at shared compilation. The demo build and all six API captures were skipped. The verdict recorded the missing producer receipt and capture reports. [Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48434835823)

Restored the import in [QuizResultsContent.kt](../../app/src/shared/java/com/mukhtabir/android/ui/quiz/QuizResultsContent.kt). On `bedded8d5cdd2015d3f0f9f8c33cff0f56ab7d7f`, attempt 1, [workflow 03](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48501461633) compiled shared Kotlin in debug and release. Main Kotlin compilation failed in both variants because `ModerationRoute` called `AppActionRow` without opting in to `ExperimentalLayoutApi`. The main JVM suite was blocked. Shared passed all 72 tests and demo passed all 15, with zero skipped. [Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48501558593) hit the same main compilation error before the six-API matrix started.

Added the layout opt-in in `ModerationRoute` on `main` at `2dcd95634dd8892c694aaf135e6ee516fa0f3ade`. Both reruns passed on attempt 1. Times are Damascus local time on 2026-12-10.

| Run | Created | Inputs | Result |
| --- | --- | --- | --- |
| [03 Compilation and JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48502831672) | 11:15:03 | `confirm=true`, `operation=all` | Debug and release compilation passed. JVM XML confirmed 381 passes with zero failures, errors or skips. Main passed 294, shared 72 and demo 15. |
| [07 Emulator with visual evidence](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/48503444670) | 11:18:58 | `confirm=true`, `api=all`, `checks=capture` | Both debug APKs built. The final verdict passed all 12 app/API combinations across APIs 23, 25, 26, 29, 34 and 35. |

All 12 emulator reports matched the producer receipt and confirmed installed APK bytes and package cleanup. Capture mode verified main startup and the demo's normal and enlarged text captures.

## 2026-12-10 Shared learner shell and Settings

Main and demo now use the same [Compose shell](../../app/src/shared/java/com/mukhtabir/android/ui/navigation/LearnerAppShell.kt), [drawer catalog](../../app/src/shared/java/com/mukhtabir/android/core/AppDestinationCatalog.kt) and [learner settings](../../app/src/shared/java/com/mukhtabir/android/ui/settings/LearnerSettings.kt). The demo uses the main app's default list page size and displays its simulated connection status in the shared banner. The two apps supply their own routes, stores, account or sample data, and connection controls.

Kotlin PSI parsed 11 production files. Checked all 44 main drawer entries and their permission filter, 14 existing demo route identities and two parameterized routes, 246 localized resource references across Arabic and English, and diff whitespace. Application compilation, JVM tests and [side-by-side device verification](../workPlan.md#standalone-demo) are pending.

## 2026-12-10 Original launcher artwork on the splash

Both system splash layouts reference the same untinted PNG as the launcher. The main and demo share the in-app right-to-left reveal over a dark background. Checked all seven launcher PNGs byte for byte, the system mask geometry, the reveal direction, reduced motion and demo expiry routing in source. APK and device rendering checks remain pending. [Remaining checks](../workPlan.md#other-android-work).

## 2026-12-07 Android launcher, splash and demo limits

Both apps use one launcher asset set and show the same calligraphy on their splash screens. The demo allows 100 questions per session or pack and gives new exams 60 minutes. Checked the seven moved PNGs against their original bytes, splash XML and mask geometry, demo limits and local storage paths in production source, and diff whitespace. APK builds, automated suites and device rendering remain unverified. [Remaining checks](../workPlan.md).

The demo remains available through January 19, 2027, in Damascus time. The activity and local store enforce the same cutoff, and the expiry screen uses the release date from `DemoExpiry.kt`. Checked the boundary immediately before, at and after midnight, the production call sites, and the Arabic and English XML. APK builds and device checks, including a foreground session crossing the cutoff, remain pending.

## 2026-12-05 GitHub run handoff

All 14 runs finished with five passes and nine failures. They used `Hjjar-AI/Quiz-Android` `main`, commit `b69a10173dab919e76c9f22928ecb4a0014c6eff`, with `confirm=true` wherever the workflow defines that input. A duplicate `@Synchronized` on `clearTransportSession()` in [ApiClient.kt](../../app/src/main/java/com/mukhtabir/android/data/remote/ApiClient.kt#L150) blocked main-app debug and release compilation.

| Run | Other inputs | Dispatch UTC | Attempt | Result |
| --- | --- | --- | --- | --- |
| [00 Workflow syntax](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505810964) | — | 09:44:45 | 1 | Passed. Actionlint and policy checked 16 workflow definitions. |
| [01 Repository integrity](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505814201) | — | 09:44:47 | 1 | Passed. Checked 411 text files and 83 repository-local links. |
| [02 Dependency review](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505842687) | — | 09:45:06 | 1 | Gradle resolved all four classpaths, including demo. OSV checked 262 coordinates and failed on 15 unexcepted coordinates, all in the buildscript classpath. |
| [03 Compilation and JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505819638) | `operation=all` | 09:44:51 | 1 | Both compile jobs failed in main Kotlin. All three diagnostics artifacts were retained. Shared passed 69 JVM cases and demo passed nine, with zero skipped. Main JVM stopped at compilation. |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505854054) | — | 09:45:13 | 1 | Main compilation blocked its lint report. Shared and demo reported zero errors, with 20 and four warnings respectively. |
| [05 CodeQL](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505858052) | — | 09:45:15 | 1 | Main compilation blocked Java/Kotlin extraction. Python and Actions passed with zero SARIF results. |
| [06 Debug APKs](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505846624) | `application=both` | 09:45:09 | 1 | The standalone demo APK job passed and uploaded its artifact. The main APK job failed. |
| [07 Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505839071) | `api=both` (29/35) | 09:45:04 | 1 | Main debug compilation blocked the APK producer. Both emulator selections were skipped. The uploaded verdict reports a missing receipt and all four captures missing. |
| [08 Release inspection and startup](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505850289) | `api=both` (23/35) | 09:45:11 | 1 | Main release compilation stopped the APK producer. APK inspection and both startup selections await a successful build. |
| [09 Run/log cleanup preview](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505822898) | `dry_run=true`, `scope=all-workflows`, `older_than_days=7` | 09:44:53 | 1 | Passed. Preview listed eight eligible runs. |
| [12 Build tooling](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505861554) | — | 09:45:17 | 1 | Failed before Gradle. [The build-tooling helper](../../.github/scripts/check-build-tooling.py#L18) called `preflight()` without the required `operation` argument. |
| [13 Production-history scan](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505826373) | — | 09:44:56 | 1 | Passed. Zero findings in the scanned scope. |
| [14 Debug Release cleanup preview](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505829384) | `preview=true`, `older_than_days=30`, `keep=5` | 09:44:58 | 1 | Passed. Preview recorded zero errors. |
| [15 Actionlint proposal](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47505832109) | — | 09:45:00 (retry 09:46:48) | 2 | Both attempts hit GitHub's unauthenticated API rate limit. Authenticated read-back independently matched the current actionlint version and SHA-256 to upstream stable `v1.7.12`. |

The earlier `13c1f50167a3cc337bde4298d4a0f3eeb93f98f3` [03 all run](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47428183724) passed all three jobs and retained three artifacts. The [07 API 29/35 run](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47428184611) passed the producer, both emulator jobs and the summary, with an uploaded verdict. These are earlier-revision results.

The first Dependabot proposals are open. [CI Python](https://github.com/Hjjar-AI/Quiz-Android/pull/3) targets the pinned requirements, [GitHub Actions](https://github.com/Hjjar-AI/Quiz-Android/pull/4) targets workflow and composite action pins, and [Gradle](https://github.com/Hjjar-AI/Quiz-Android/pull/5) combines library updates with a major wrapper upgrade. Compatibility remains unverified. Signing workflows 10/11 await the readiness flags and signing setup.

### Local fixes after the GitHub batch

Removed the duplicate synchronization annotation while retaining the lock. Workflow 12 now supplies `build-tooling` to its preflight. Workflow 15 authenticates the upstream API request with the read-only workflow token.

Pinned Gradle 8.14.8, AGP 8.5.2, Kotlin/Compose compiler/serialization 2.4.21, and R8 9.1.57. Raised affected buildscript dependencies to patched versions, including aligned Netty and Bouncy Castle releases, and added the settings classpath to the inventory. OSV returned zero matches for the 19 checked replacement coordinates. Python syntax, policy for 16 workflows, 86 local links, and diff whitespace passed. The full resolved scan, compilation, JVM, lint, packaging, and device checks await verification. App version, SDK levels and JVM target were preserved. The already installed Gradle distribution under `/opt/android-shared` has a completion marker and an archive that matches the wrapper checksum.

### Hosted verification of the fixes

The table records completed runs on `main` commit `b33d7248596f5748efa87e220959e6c4f4f6babc`, `confirm=true`, all attempt 1.

| Run | Other inputs | Dispatch UTC | Result |
| --- | --- | --- | --- |
| [02 Dependency review](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47526489256) | — | 13:42:49 | Passed. OSV found zero advisories across 259 resolved Maven coordinates. |
| [03 Compilation and JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47526504393) | `operation=all` | 13:43:01 | Shared Kotlin compilation failed in both variants. All three diagnostics artifacts were retained. No JVM module reports were generated. |
| [12 Build tooling](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47526512997) | — | 13:43:06 | Passed. Gradle reused the configuration cache, completed the packaging dry-run, and preserved the app version. |
| [15 Actionlint proposal](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47526519322) | — | 13:43:10 | Passed. The retained report shows current and upstream `1.7.12`. The proposed patch is empty. |

Corrected both compiler diagnostics in shared production source at `28c8b14317b5249a8d9722f947ea763779c6386d`. Error display calls `stringResource` directly for its mapped resource IDs. Markdown highlights declare the common `CharacterStyle` span type. Source checks confirmed 21 English and Arabic resource references and repository integrity.

#### Runs on the corrected Kotlin source

All runs below finished on `main` commit `28c8b14317b5249a8d9722f947ea763779c6386d`, `confirm=true`, attempt 1.

| Run | Other inputs | Dispatch UTC | Result |
| --- | --- | --- | --- |
| [03 Compilation and JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47527419412) | `operation=all` | 13:53:10 | Debug and release compilation passed on their first Gradle attempts. JVM passed 290/293 main, 69/69 shared and 9/9 demo, with zero skipped. Stored app version preserved. |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47527901841) | — | 13:58:44 | Failed. The lint analyzer logged a Kotlin metadata mismatch (expects 2.0.0, receives 2.4.0) and reported four `RememberReturnType` errors. Main had 19 warnings, shared 20 and demo four. |
| [05 CodeQL](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47527904678) | — | 13:58:46 | Passed. Java/Kotlin, Python and Actions SARIF each contained zero results. |
| [06 Debug APKs](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47527907567) | `application=both` | 13:58:49 | Main passed and uploaded its APK. The demo runner failed to resolve `org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21` during configuration. Both apps packaged in 07 at the same SHA. |
| [07 Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47527899002) | `api=both` (29/35) | 13:58:42 | Passed. The uploaded verdict and four terminal reports match the producer receipt and installed APK hashes. Cleanup passed. Demo headings grew from 293 × 120 to 375 × 156 on both APIs with different screenshot hashes and restoration to font scale 1.0. |
| [08 Release inspection and startup](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47527910210) | `api=both` (23/35) | 13:58:51 | R8 failed during minification because Tink references missing `com.google.errorprone.annotations.Immutable`. APK inspection and both emulator startup jobs were skipped. |

The main JVM reports contain a Robolectric null-pointer failure in the `NetworkMonitorTest` validation/loss case and two 5-second `QuizEngineTest` timeouts, one in blueprint revocation and one in stale source-book filters. The four lint errors point to `remember` calls in `FullContent.kt`, `PagedLearningQuestions.kt`, `QuestionLibraryScreen.kt`, and `Theme.kt`. The inspected calls each return a value in source. Workflow 07's evidence covers debug startup, demo rendering and font-scale restoration. Device functionality, accessibility and live API checks remain open.

#### Follow-up fixes

- Workflow 06 attempt 2 retried only demo at `17:16:49 UTC` on `28c8b14`. It restored the same older `unsigned-demo` cache and again failed during Kotlin plugin resolution. Workflow 06 now shares `unsigned-debug` for both apps. The main and demo APK artifacts retain their separate scopes.
- The Robolectric fixture now marks the default network inactive before `onLost`. The two quiz cases advance the test scheduler through the count debounce and retain their state and request assertions.
- Lint selects the 8.13.2 analyzer through AGP's lint override. The release shrinker applies Tink's narrow rule for the optional Error Prone `Immutable` annotation. [Lint override](https://developer.android.com/develop/ui/compose/tooling/lint) · [Tink rule](https://github.com/tink-crypto/tink-java/issues/7).

Pushed the follow-up fixes at `cd76997a080aed9ac2d184415d46e30a75170bb5`. Workflow policy, repository integrity and diff whitespace checks passed. The following GitHub runs finished on `main` with `confirm=true`, attempt 1.

| Run | Other inputs | Dispatch UTC | Result |
| --- | --- | --- | --- |
| [03 JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47547482337) | `operation=jvm` | 17:22:37 | Main 292/293, shared 69/69 and demo 9/9, with zero skipped. All three corrected cases passed. The remaining failure was a 5-second timeout in the superseded Library read case. |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47547491548) | — | 17:22:42 | Failed. The 8.13.2 analyzer expects Kotlin metadata 2.2.0 and the project emits 2.4.0. The same four `RememberReturnType` errors remain. |
| [06 Demo APK](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47547495702) | `application=demo` | 17:22:45 | Passed on the first Gradle attempt. The runner restored the `unsigned-debug` cache, uploaded the demo APK bundle and saved the new cache key. |
| [08 Release inspection and startup](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47547487009) | `api=both` (23/35) | 17:22:40 | Gradle assembled and minified the APK. The subsequent inspection rejected the merged permission set and both startup jobs were skipped. The checker reads the main manifest, while the shared source manifest declares `VIBRATE`. The exact merged list was unavailable because inspection failed before writing its report. |

#### Library test, lint and release inspection fixes

- The Library regression now holds a non-cooperative page-one read, loads page two, then delivers page one and waits for the canceled job to finish before checking the displayed items and error state.
- Lint selects the 9.5.3 analyzer. Its published compiler JAR identifies itself as `2.4.20-dev-6724-for-lint`. The Gradle wrapper, AGP, app Kotlin and stored app version retain their pins.
- The release verifier checks permissions declared by the main and shared manifests and reports exact discrepancies. Source inspection confirmed four main declarations and shared `VIBRATE`. The generated receiver permission still requires signature protection.

Python syntax, workflow policy, repository integrity and diff whitespace passed.

Pushed `7ce1c669fb298eddc27e4279f270f50a4bc9870d` to `main`. The following runs finished with `confirm=true`, attempt 1.

| Run | Other inputs | Dispatch UTC | Result |
| --- | --- | --- | --- |
| [03 JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47551684220) | `operation=jvm` | 18:06:10 | Passed all 371 cases. Main 293/293, shared 69/69 and demo 9/9. Zero skips. |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47551693141) | — | 18:06:15 | No lint dependency cache was restored. Gradle failed during configuration while resolving `org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21`. Lint did not run and no module reports were generated. |
| [08 Release inspection and startup](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47551688726) | `api=both` (23/35) | 18:06:12 | APK inspection passed, including merged permissions, alignment and 12 public assets. Both AVDs used the inspected unsigned APK and verified their signed installed bytes and cleanup. API 23 reached startup and retained one process for 30 seconds. API 35 stopped before launch because Wi-Fi was off but mobile data still read `1`. |

#### Lint cache and API 35 radio preparation

- Default-branch lint can restore the `release-check` cache for the same runner and Gradle configuration when its own exact key is missing. GitHub reported that the matching release cache had been saved on `main` after the failed lint setup. A successful lint run saves under the `lint` key.
- Release API 35 enables airplane mode through Android's connectivity service and disables Wi-Fi and mobile data. Two consecutive matching settings readings are required before launch. Requests and observations are recorded in the existing provenance report.

Python syntax, policy for all 16 workflows, repository integrity and diff whitespace passed before dispatch.

Pushed `eda0edcdad6adacd0d5b683aebd0687c02209a3d` to `main` and confirmed both dispatches with `confirm=true`.

| Run | Other inputs | Dispatch UTC | Attempt | Result |
| --- | --- | --- | --- | --- |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47561268271) | — | 19:43:56 | 1 | Passed. Restored the configuration-matched `release-check` cache and saved the `lint` cache. All three reports had zero fatal findings and errors. Warnings were 64 app, 26 shared and 15 demo. Stored version remained unchanged. |
| [08 Release inspection and startup](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47561263926) | `api=both` | 19:43:53 | 1 | Passed APK inspection and minified startup on APIs 23 and 35. Both AVDs used the same inspected APK, verified installed bytes, retained one process for 30 seconds and confirmed package cleanup. API 35 confirmed two matching radio readings after the first disable request. |

## 2026-12-05 Android regression sources

Added 46 test methods in 13 Kotlin files covering the selected transport and offline behavior, foundations, and quiz-engine scenarios. Updated stale demo test fixtures to use IDs from the packaged bank. Inspected coverage and verified locale placeholders, Help/Privacy section identity, and fixture shape against current source. Kotlin parsing and diff whitespace are source checks. The focused run and its Kotlin compilation still require approval. [Coverage and run command](../../app/src/test/README.md#android-transport-foundations-and-quiz-follow-up)

Added 41 further feature/service and screen/platform cases. Checked Kotlin syntax, manifest and privacy XML, search translations, packaged Privacy headings, and mocked request/response shapes against current source. Focused JVM execution and compilation await approval. Device rotation, actual process death, TalkBack, real notification and sharing flows, and deployed server behavior remain unverified. [Coverage](../../app/src/test/README.md#feature-and-screen-follow-up) · [Run command](../../app/src/test/README.md#feature-and-screen-run)

### Android device and contract test implementation

Added regression coverage for late blueprint counts after permission loss, ordered and empty question-ID payloads with an exact source title, matching demo practice/download filters, preserved history and offline packs on upgrade, and the API 25/26 font boundary. Workflow 03 can run the suites with per-module JaCoCo reports. Workflow 07 can select all six API images and validate Arabic/English UI, mirrored navigation, 48 dp navigation targets, keyboard focus, validation, text growth, rotation and co-installation. The demo producer verifies the byte-identical versioned export path under the runner's Desktop override. [Workflow 07 scope](../guides/git-and-github.md#workflow-07-scope).

Kotlin PSI, Python and Groovy syntax, workflow policy, repository integrity and diff checks passed. TalkBack, deployed API behavior and local Desktop export remain separate verification.

Both hosted runs completed on `main` at `27040f4074693102153ddb6d78d9ff1dc120eec2`. Both dispatches used `confirm=true` and ran on attempt 1.

| Run | Other inputs | Dispatch UTC | Result |
| --- | --- | --- | --- |
| [03 JVM suites and JaCoCo](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47567263315) | `operation=jvm-coverage` | 2026-12-05 20:45:28 | Passed all 377 tests (294 main, 72 shared, 11 demo) with zero skips. Gradle completed in 3m 32s. |
| [07 Android device checks](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47567259186) | `api=all`, `checks=device` | 2026-12-05 20:45:25 | Both debug APKs built. The main app passed on APIs 29, 34 and 35. All six emulator jobs and the final verdict failed. |

The JaCoCo XML reports show line and branch coverage of 1.62% and 1.05% for main, 4.43% and 2.86% for shared, and 0.00% for both demo measures. The demo JVM suite ran all 11 tests. Check what the instrumentation records before using these figures as a coverage baseline.

| API | First failing check |
| --- | --- |
| 23 | The main app passed bilingual startup, rotation and keyboard focus in the server address field. The capture script timed out looking for **Continue to sign-in**. Demo checks did not run. |
| 25, 26 | `svc wifi disable` exited 137 during emulator setup. Logcat shows the Wi-Fi service denied `CHANGE_WIFI_STATE` to the shell user. Demo checks did not run. |
| 29, 34, 35 | The demo capture script expected one node to carry both the Arabic navigation label and the click action. The saved UI hierarchy shows the label on a child and the click action on its parent. |

The follow-up enables JaCoCo probes for Robolectric-loaded Mukhtabir classes and flags module reports with zero line hits. The emulator helper scrolls within the visible form, resolves demo navigation to the clickable control, and uses temporary root for radio requests on the owned API 25 and 26 AOSP emulators. Python and Groovy syntax, workflow policy and repository checks passed.

Both follow-up runs completed on `main` at `79d6b529345e91db70ac839f8899d2e962822eda`. Both dispatches used `confirm=true` and ran on attempt 1.

| Run | Other inputs | Dispatch UTC | Result |
| --- | --- | --- | --- |
| [03 JVM suites and JaCoCo](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47574219762) | `operation=jvm-coverage` | 2026-12-05 21:58:57 | All 377 tests passed with zero skips. Gradle completed in 3m 49s and all three reports recorded coverage. |
| [07 Android device checks](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47574233486) | `api=all`, `checks=device` | 2026-12-05 21:59:06 | Both debug APKs built. Main passed on API 23. All six emulator jobs and the final verdict failed. |

| Module | JaCoCo lines | JaCoCo branches |
| --- | --- | --- |
| Main | 2,445/11,329 (21.58%) | 2,110/17,390 (12.13%) |
| Shared | 771/10,788 (7.15%) | 693/16,796 (4.13%) |
| Demo | 475/944 (50.32%) | 451/901 (50.06%) |

| API | Follow-up device evidence |
| --- | --- |
| 23 | Main passed all device checks, including invalid-address validation. Demo passed Arabic navigation and reached the English menu, then timed out waiting for keyboard focus on that control. |
| 25, 26, 29, 34, 35 | Main reached the submit button with the invalid address entered. Its clickable bounds ended at y=1082, while the visible scroll area ended at y=1019. The scripted tap at y=1032 landed outside the form, and the expected validation message never appeared. Demo checks did not run. APIs 25 and 26 confirmed both radios off and shell UID restoration. API 25 also reported that `screenrecord` was unavailable. |

The capture helper now taps within the intersection of the submit button and the form viewport. The saved hierarchies reproduce a tap at y=1001 on the five affected APIs and preserve the passing API 23 tap at y=1045. The English demo check uses directional keys to reach the menu, records keyboard focus and requires keyboard activation before checking Library. API 25 uses the emulator console to retain a time-limited WebM. Python syntax, workflow YAML and policy, repository integrity and diff checks passed. Hosted verification is pending.

[Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47688119729) was dispatched at 2026-12-06 18:54:34 UTC on `main` at `c7172a8612d8c47dbf674addd2484320634d6191`, attempt 1, with `confirm=true`, `api=all`, and `checks=device`. The run failed. Both APKs built, and main passed on all six APIs, including API 25 WebM recording. Demo passed Arabic navigation on APIs 23, 26, 29, 34 and 35, then timed out on English menu focus. The captured keyboard hierarchies show focus remaining in Home content. On API 25, the demo APK install timed out before startup.

The demo now lays out the measured toolbar before content so Tab reaches the menu in visual order. API 25 uses a bounded non-streaming ADB install for both packages, including the co-installation check. Kotlin and Python syntax, workflow policy, repository integrity and diff checks passed. The prior API 25 WebM was confirmed to contain 20 seconds of VP9 video.

[Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47690724694) was dispatched at 2026-12-06 19:19:27 UTC on `main` at `0a4ec11e28f3117d5c547d7be2d2d5051e5a5df6`, attempt 1, with `confirm=true`, `api=all`, and `checks=device`. Both APKs built. Main and demo passed on APIs 29 and 34. On APIs 23, 25 and 26, main passed and demo reached keyboard focus on the English menu, then failed to open the drawer with D-pad Center. API 25 installed the demo and reached the same keyboard check. API 35 returned to portrait but failed the rotation-settings readback, so demo did not run on that API. The final verdict failed.

The follow-up keeps the focus assertion, activates the menu with keyboard Enter and checks for the drawer's Home row before retaining the drawer hierarchy and opening Library. Rotation restoration now allows bounded settling, reissues only mismatched values once, and records the original settings and observations. Python syntax, workflow policy, repository integrity and diff checks passed. Hosted verification is pending.

[Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47693196086) was dispatched at 2026-12-06 19:43:35 UTC on `main` at `ced3516997f987bda3994845362886868befaa4d`, attempt 1, with `confirm=true`, `api=all`, and `checks=device`. Both APKs built and main passed on all six APIs. API 35 confirmed both original rotation settings on two reads. All demo jobs timed out on the new Arabic drawer Home-row assertion. The API 29 failure screenshot shows the drawer open with Home selected and Library visible. The English keyboard step was not reached in this run.

The follow-up uses the localized Library row to confirm the drawer opened and saves the last observed hierarchy on a timeout. English activation uses Enter on APIs 23, 25 and 26 and retains the D-pad Center path previously verified on APIs 29 and 34. Hosted verification is pending.

[Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47695289333) was dispatched at 2026-12-06 20:04:14 UTC on `main` at `22f75f9efb661677e81d36ee73111ff39bd1220f`, attempt 1, with `confirm=true`, `api=all`, and `checks=device`. Both APKs built. Main passed on every API, and demo passed on APIs 29, 34 and 35. On APIs 23, 25 and 26, demo passed Arabic navigation. The English menu took focus, but the saved hierarchies show Home and the still-focused menu after Enter. The drawer stayed closed and the final verdict failed.

The demo menu now handles activation keys on the focused button before IME processing and through Compose preview dispatch. A completed, uncancelled key press invokes the existing drawer action. Repeats, focus loss and route-busy state cannot activate the button. Workflow 07 still requires both observed focus and the Library row after keyboard activation. Kotlin syntax, workflow policy, repository integrity and diff checks passed.

[Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47697992106) was dispatched at 2026-12-06 20:29:58 UTC on `main` at `be3ad024219f7707e1a1f9a90ee75d1239d6988d`, attempt 1, with `confirm=true`, `api=all`, and `checks=device`. Both APKs built. Both apps passed on APIs 29, 34 and 35. Main passed on APIs 23 and 26, while demo timed out after reaching focus on the English menu. Android logged both Tab events and neither Enter event. API 25 launched main successfully, but a Contacts Storage crash dialog covered the app. The final verdict failed.

The legacy Android `input` command rejects a single key when a source prefix is supplied and exits after printing usage. The helper now uses bare `input keyevent` for Enter on APIs 23, 25 and 26 and checks the command's output. The demo uses the standard menu button for activation. Startup recovery on an owned API 25 AVD matches the system dialog title and Close app resource, records its hierarchy and dismisses it once. The original screen checks remain required. Python syntax, workflow policy, repository integrity and diff checks passed.

[Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47700540521) was dispatched at 2026-12-06 20:54:35 UTC on `main` at `7ef95c65b17c1252b0c5454612b35a3253712bf8`, attempt 1, with `confirm=true`, `api=all`, and `checks=device`. Both APKs built and both apps passed on APIs 23, 25, 26, 29 and 34. API 35 went offline in ADB while the helper read back the installed main APK. This blocked startup, demo and the final verdict.

API 35 now waits for three spaced boot checks before installation. If ADB disconnects during installed-APK readback, the helper waits for the transport, verifies the owned AVD and the original package identity, and retries the read once. APK hash and cleanup checks still apply. Python syntax, workflow policy, repository integrity and diff checks passed.

[Workflow 07](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47702705900) was dispatched at 2026-12-06 21:15:10 UTC on `main` at `0c69ba33ff2d1eff7f26c60679414fec38111e80`, attempt 1, with `confirm=true`, `api=all`, and `checks=device`. Both debug APKs built and the final verdict passed all 12 app/API combinations across APIs 23, 25, 26, 29, 34 and 35. Each report matched the same-run APK receipt, confirmed installed-byte verification and reported package cleanup. The retained UI hierarchies independently confirm bilingual startup, keyboard focus and validation, the populated demo Library in both languages, rotation, and both apps launching during co-installation. Saved heading dimensions increased about 28–31% with large text. API 35 finished without using the installed-APK readback retry.

Independent artifact checks matched both downloaded APK hashes and the demo Desktop export checksum to the producer receipt. All 24 PNGs had valid headers and dimensions, all 12 demo screenshot hashes matched their reports, and all 12 launch recordings contained a video stream with positive duration. Visual inspection sampled the two API 35 large-text screenshots.

The [previous workflow 03 JVM and JaCoCo result](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47574219762) passed 377 tests on `79d6b529345e91db70ac839f8899d2e962822eda`. [Workflow 03](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47706205757) was dispatched at 2026-12-06 21:48:58 UTC on `main` at the device-verified revision `0c69ba33ff2d1eff7f26c60679414fec38111e80`, attempt 1, with `confirm=true` and `operation=jvm-coverage`. It finished with 376 passes, one failure and zero skips. Main passed 293 of 294 cases. Before revoking permission, the blueprint regression expected the count request to carry ID `5` and found no `blueprint_id` in the request it inspected.

Shared passed all 72 cases and reported 7.15% line and 4.13% branch coverage. Demo passed all 11 cases and reported 50.11% line and 50.06% branch coverage. The failed main suite did not produce a JaCoCo report. TalkBack traversal, pseudolocales, full visual review, process-death recovery and live backend behavior remain separate verification.

The blueprint regression now waits for the startup bank count before changing sources. Its HTTP fixture returns distinct counts for the startup bank, the blueprint and the filtered bank after revocation. It checks the count requests within each phase and verifies that the ordinary difficulty filter survives revocation.

[Workflow 03](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47708296195) passed on `main` at `3f8bb69e4b1a350728716b460b6ba80938fae1c3` on 2026-12-07 at 01:14 Damascus time. The first attempt with `confirm=true` and `operation=jvm-coverage` passed all 377 tests with no failures or skips. The downloaded XML confirmed the blueprint revocation regression passed. All three JaCoCo reports were present. Main passed 294 tests with 21.6% line and 12.1% branch coverage, shared passed 72 with 7.1% and 4.1%, and demo passed 11 with 50.1% and 50.1%.

## 2026-12-05 workflow and Android API follow-up

- Static route analysis matched **163 concrete Android route samples** and **194 verb/path combinations** across 156 service call sites plus five transport calls, including dynamic builders and inherited Django view methods. Compared the master delete query fields, explicit master answer/navigation baselines, attempt/result fields, offline pack and frozen completion identities, question choices and translations, history, planner, admin writes, import file parts and streamed exports. Android's activity calendar uses Analytics streak history. The Excel export path resolved but failed the POST handler's format check, so ordinary Android exports now map Excel to the `excel` route while state packages use `xlsx`.
- Source changes align blueprint access across all three repos, retain encrypted offline work when a disabled account is confirmed, and improve validation and native display/recovery behavior. Runtime proof is pending for these changes. [Learning contract](../../../backend/docs/contracts/learningConsistency.md#selection-activity-and-concepts) · [Recovery contract](../../../backend/docs/contracts/writeRecovery.md)
- GitHub read-back confirmed Android is public on `main`, with read-only default workflow permissions. Secret scanning, push protection, Dependabot alerts and private vulnerability reporting were enabled and verified. Both GitHub documentation destinations were verified. No hosted workflow was dispatched.
- Workflow policy passed for 16 definitions. Repository integrity checked 411 text files and 83 local links with zero problems. Kotlin PSI parsed 22 source files and Gradle scripts without syntax errors. YAML parsing, shell syntax, Python AST, bilingual resource XML and Vue syntax checks passed for the changed source. Approval is pending for JVM/Python/Vue regressions, compilation, emulator and hosted validation. [Remaining work](../workPlan.md#git-api-and-android-test-follow-up)

## Main app launcher bitmap

Exported the transparent **مُختبِر** calligraphy master with `python3 artwork/generate_launcher_icons.py`. Checked dimensions and alpha for the master, all seven launcher densities, and the foreground reference. The source manifest references the density-specific `@mipmap/ic_launcher` resources. APK packaging and device checks for launcher normalization and readability are pending.

## Learner and operator layout follow-up

The main and demo source now share primary navigation. Home can prioritize unresolved assigned-exam recovery. Assigned attempts keep the clock and navigation in view, Downloads surfaces saved packs before download management, and Practice puts mode and count before optional filters. Compact Library rows use an explicit selection mode. Results and History share a frozen reader, and Planner and Analytics link progress to the next task. The editors have section menus, moderation groups actions with the selection count, and Transfers has separate Import and Export tabs.

Check matching main and demo builds for the following paths. Include Arabic RTL, English, 200% font scale, TalkBack, narrow and wide layouts, and keyboard-open states where relevant.

| Area | Device acceptance |
| --- | --- |
| Assigned exam and Home | Read a long case in a short window with the countdown and question position visible. Choose and save an answer, confirm navigation and Finish gates, and recover a pending answer or finish from Home after restart. |
| Practice and Library | Start a default session and a targeted category session from Analytics. Retain the requested category through a failed metadata read. Select across pages, resize with a selected detail, and verify rating and review actions. |
| Review and Downloads | Open a long result in the list and reader on phone and tablet, then verify withheld review and retained scores. Open, continue, review and upload packs. Check Back from Manage downloads and a Library-prefilled download. |
| Planner and operator flows | Verify seven days around server midnight. Open each editor section, save with the keyboard open, retain a draft after failure, apply a batch after scrolling, and switch Import/Export with a queued file or unsaved artifact. |

Kotlin syntax parsing passed for 30 changed production files. Arabic and English XML checks covered 745 string references and 20 new label pairs. Diff whitespace and documentation anchors passed. Compilation, suites, device rendering, TalkBack, and live API verification remain pending for this follow-up.

## Android screen design pass

Updated the main and demo learner screens, startup forms, content readers, editors, reports, and admin feedback. Downloads keeps route-owned Back. Library has one Practice action per selection state. Quiz results and the two long editors use height-aware action panels. Setup and CSV exam selection use bounded or lazy lists. Help and Privacy expand search matches while retaining ordinary expansion state. Existing controllers still own permissions, draft preservation, and write recovery.

Source checks passed for 47 Kotlin files, 1,120 referenced strings, and 38 new English/Arabic entries. Hosted compile failures on `1175fc6` were traced to missing Compose opt-ins. On `c078293`, [debug compilation passed](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47421170046), [JVM verification](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47421720109) reported 224/224 main and 52/54 shared cases with two bitmap failures and no demo report, and [emulator capture](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47421711652) was blocked by Maven Central HTTP 429. The follow-up selects native graphics for the two bitmap cases, lets the other JVM modules finish after a module failure, separates the wrapper and dependency caches, and retries qualified compile/APK downloads through Sonatype’s alternate HTTPS endpoint.

### Hosted handoff

The first three runs below target `Hjjar-AI/Quiz-Android`, ref `main`, source `a4e123dd2cbbc5c6e2ea829a91a4962e5ba0e385`, attempt 1, with `confirm=true`.

| Run | Input | Dispatch UTC | Result |
| --- | --- | --- | --- |
| [03 Debug compile](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47423426505) | `operation=compile-debug` | `2026-12-04T20:55:12Z` | Passed main, shared, and demo on the first attempt in 243.4 seconds using two workers and a 4 GiB heap. Stored version unchanged. |
| [03 JVM](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47424317195) | `operation=jvm` | `2026-12-04T21:00:41Z` | Passed on the first attempt in 294.2 seconds. All 284 cases passed (224 main, 54 shared, 6 demo), including both previously failing bitmap cases. Zero skipped. Stored version unchanged. |
| [07 Emulator](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47424314881) | `api=both` | `2026-12-04T21:00:40Z` | APK producer and both emulator jobs passed. The final summary job failed before validating the reports or uploading a verdict. |

The workflow 07 summary failed with `FileNotFoundError` because the fresh runner lacked the `ci-output` parent. The verdict upload consequently found no files. The [reporting helper](../../.github/scripts/emulator_evidence.py#L109) now creates missing parents and still rejects an existing summary directory. Offline review matched all four terminal reports to the producer APK receipt and confirmed installed-byte matching, recorded startup and demo captures, and package cleanup. Both demo reports recorded heading growth from 293 × 120 to 375 × 156 pixels at font scale 1.3, different screenshot hashes, and restoration to 1.0. The hosted verdict remains incomplete. This evidence covers startup and visual capture. Functional device, accessibility, and live API checks remain pending.

Local checks for the summary fix passed for missing-parent creation, rejection of an existing summary directory, workflow policy, repository links, and diff whitespace.

The following runs used `main` at `13c1f50167a3cc337bde4298d4a0f3eeb93f98f3`, attempt 1, with `confirm=true`.

| Run | Dispatch UTC | Result |
| --- | --- | --- |
| [04 Production lint](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47428242345) | `2026-12-04T21:24:01Z` | Maven Central returned HTTP 429 while Gradle resolved lint tooling for `:shared:extractDebugAnnotations` and `:shared:lintAnalyzeDebug`. All three module reports were missing. |
| [07 Emulator, API 23](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47428248442) | `2026-12-04T21:24:04Z` | APK producer, emulator job, and final verdict passed. The retained verdict confirmed terminal capture for main and demo at API 23. |
| [05 CodeQL](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47428556270) | `2026-12-04T21:25:58Z` | All three jobs passed. The retained GitHub Actions, Java/Kotlin, and Python SARIF reports each contained zero results. |

Production lint shares the bounded dependency retry used for hosted compile and packaging. The retry recognizes Gradle’s `Required by:` dependency chains in the retained log.

[Workflow 04 on `5ee0d2608153c3790b51f9e1bf658f4b7c51a420`](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47493241502) resolved dependencies and reported two missing `VIBRATE` permission findings and one direct `StateFlow.value` read during composition in shared. Shared now declares the optional fallback permission for the main app, demo removes it during manifest merging, and the fallback checks permission before vibrating. The existing Compose helper now delegates to the lifecycle-aware AndroidX collector.

[Workflow 04 on `e654a5e196889612173a23ec55046550ccf1ae94`](https://github.com/Hjjar-AI/Quiz-Android/actions/runs/47494460293) passed on `main` with `confirm=true`, attempt 1, dispatched at `2026-12-05T07:31:16Z`. All three XML reports showed zero fatal findings or errors. App had 19 warnings, shared had 20, and demo had four. The stored app version was unchanged. The final API 29/35 emulator verdict remains pending.

- In both apps, verify Library selection across pages, Downloads Back within and outside a collection, long quiz results, and retained ratings or review content after a failed read.
- In the main app, verify Notices refresh after a successful empty load, Help/Privacy search and clear, editor Save with the keyboard open, and a long exam CSV list. Check localized permission labels and review controls using an authorized admin fixture.
- Repeat the changed paths in English and Arabic RTL, at normal and 200% text, with narrow and wide layouts, Compact spacing, dark/high-contrast themes, reduced motion, and TalkBack.

## Android charts and visual review

Source review covered seven Kotlin files, 87 string references in English and Arabic, and five changed or new labels with matching format placeholders. Shared display roles, chart tap geometry, exact daily values, and retained activity ranges were checked in source. The available demo APK predates the changes and the ADB daemon could not start in the workspace sandbox. Current builds, device rendering and TalkBack remain unverified.

Use matching main and demo builds for the same English/Arabic comparison. Include RTL, 200% text, Compact density, and dark and high-contrast themes.

| Target | Device acceptance |
| --- | --- |
| Both apps | Tap the first, middle and last chart positions, then compare the displayed day and count with Daily values. Confirm RTL order and TalkBack access to the list. Check heatmap marks for a quiet day, a session-only day, and increasing question counts. Compare planner progress and category mastery with their text values. |
| Demo | Simulate a read failure after data loads, switch the activity period, and confirm the previous range remains identified with a Retry action. |
| Main app | Open both editors’ category fields at 200% text. Confirm the menu scrolls, selection persists, and validation focuses the field. In Admin Users, use TalkBack to select the name/checkbox in one action and confirm disabled rows stay disabled. |
| Component preview or device harness | Compare 2dp, 4dp and 8dp progress tracks at the same value in dark and high contrast, including label and range semantics. |

## Android component and token consolidation

The main app and demo share drawer and top-bar presentation. Shared controls cover the admin checkbox rows, editor category fields, menu density, dividers, and library/quiz action panels. Progress bars support 2dp, 4dp and 8dp, with 4dp as the existing-screen default. [Native UI contracts](../guides/native-ui.md#shared-design-apis).

Reviewed production callers, enablement and recovery boundaries, checked 280 referenced string keys in both locales, and checked the final diff for whitespace. Compilation, lint, automated tests, preview rendering, and device and accessibility verification were outside this milestone.

## Standalone Android demo

### 2026-12-12 MedYear5

Bundled 473 reviewed Arabic questions with six topic categories under `الطب النفسي – طب سنة 5`, bringing the demo to 1,520 questions. Offline verification matched the question payloads and categories to the reviewed exports and verified UUID-derived IDs, including the three latest fixes. APK and device verification for source selection, topic filters and offline practice remains pending. [Demo data and regeneration](../guides/native-ui.md#learner-demo)

### 2026-12-10 PreTest Psychiatry 14

The demo bank now includes 500 bilingual PreTest questions alongside the 547 existing exam questions. Offline asset checks matched chapter counts, question UUIDs, answer positions and bilingual choices to the reviewed exports and verified 13 chapter categories, 25 shared cases and 1,047 unique question IDs. The exam asset and seeded progress inputs are unchanged. Test execution, compilation, and device checks for source and chapter filtering, bilingual feedback and offline practice remain pending.

The test follow-up covers the expanded bank, chapter-filtered practice and frozen offline packs, bilingual feedback, the 60-minute exam timer, the 100-question limits and the Damascus expiry boundary. Navigation tests use the shared category setup target. Emulator capture uses the current Library action and checks that the top-bar Settings shortcut opens the Settings page before and after rotation. GitHub JVM and emulator execution are pending.

### 2026-12-05 reviewed question bank

The standalone demo now uses 547 canonical Arabic exam questions for fresh installs and resets. Offline checks matched all eight selected JSON deliveries to their companion CSVs and confirmed source coverage, answer positions and unique question identities. The July 2019 pair matched its collection-level validation hashes. Existing completed results and separately saved offline packs keep their snapshots when the demo loads progress from an earlier install. Retired catalogue references are removed from active demo state. The current asset and source have not been built or exercised on a device.

Moved shared learner screens, controllers and resources to `app/src/shared`. Added the separate launcher, local sample services, persistent progress, reset and connection simulation under `app/src/demo`. Both app modules reference the shared library. Hosted capture selects the standalone APK and verifies that its packaged manifest omits Internet permission. Release startup capture selects the main APK.

Checked production Kotlin syntax, resource references, bilingual demo keys, source manifests and dependency boundaries, and changed Python syntax. APK builds, merged manifests, suites and device acceptance are pending. At the user’s request, removed the main app’s Try Demo entry points, retired the embedded demo and its three test classes, and set Home as the standalone start screen. Hosted capture now checks the Home screen. Verify server setup, sign-in and access to saved downloads after the cutover. See the [remaining work](../workPlan.md#standalone-demo).

The Android JVM tests now follow module ownership. Seven existing classes moved to the shared module, main-app integration tests still exercise the production routes and storage, and six standalone demo cases cover isolation, persistence and simulated recovery. Workflow 03 collects separate reports for `app`, `shared`, and `demo` on the `jvm` and `all` selections. Test compilation and execution are pending on GitHub.

## 2026-12-04 Android workflow enhancements

Workflow 07 now builds main/demo once, verifies current-run APK receipts and requires terminal capture and cleanup evidence across selected APIs. It includes API 23 and checks rendered demo heading growth after font-scale relaunch. Workflow 08 adds API 23 startup from the inspected release APK. Workflows 10/11 verify published Release state, source and asset digests after creation. Workflow 03 separates debug compilation, release compilation and JVM reports.

The local policy and repository checks, Python/YAML/shell parsing and whitespace checks passed. Offline probes accepted matching APK receipts and rejected changed APKs, incomplete captures and mismatched Release digests. Mocked read-back covered a tagless draft and a tagged prerelease. Hosted workflows, Gradle, suites, emulators and actual publication were not run. [Remaining hosted and publication checks](../workPlan.md).

## 2026-11-24 standalone demo and hosted workflows

The user built the demo debug APK locally. APK metadata reports `com.mukhtabir.android.demo`, version `0.1.14.20261023` (code 15). The Desktop copy matches the build output byte for byte. The shared Gradle export now includes demo APKs under `Mukhtabir/demo/<variant>/`; the new task wiring still needs a build to verify.

Workflows 06 and 10 select main, demo or both and retain separate APK artifacts. Signing verifies package, SDK, stored version, checksum and certificate. Demo signing also checks absence of Internet permission. Artifact-only is the default. Explicit publication verifies selected bundles together. Workflows 02–05 include demo debug runtime, compilation, lint and Java/Kotlin extraction. Workflow 07 can select API 29, API 35 or both.

Hosted JVM and lint summaries report per-module counts and missing reports. Confirmed dependency-resolution HTTP 429 can trigger bounded retries in compilation-only and APK operations, with each attempt retained. The workflow policy accepted all 16 definitions. Repository integrity checked 403 text files and 64 local links with zero problems. Five Python helpers parsed and 24 shell steps across eight changed workflows passed syntax checks. Whitespace checks passed. Hosted execution, APK builds, suites, signing, publication and emulator verification remain pending. [Pending checks](../workPlan.md).

## 2026-11-15 Git/GitHub adaptation

Rechecked all 15 current Aqaqeer workflow definitions, their job dependencies and helper contracts against current Mukhtabir source. [The complete audit](../guides/workflow-audit.md) accounts for each reference workflow and intentional differences; [the repository guide](../guides/git-and-github.md) owns commands/signing setup and deferred backend/Vue suggestions. Repository foundations include attributes/editor/ignore rules, source integrity checks, optional pre-push hook, review templates/CODEOWNERS/security guidance and grouped Actions dependency proposals. No backend/Vue application or repository files were changed.

Mukhtabir has 16 manual definitions (00 plus 01–15). The final recheck added 12 configuration-cache/version checks, 14 marker-owned debug Release/tag cleanup and 15 newer actionlint pin proposals; strengthened 08 with packaged identity/SDK/manifest/network-policy/permissions/assets/alignment/native-library inspection and dependent API 35 throwaway-signed minified startup/demo capture; restored 10/11's explicit draft/prerelease/release choices with artifact-only default; restored CodeQL extended queries; added 03's combined production/JVM selection. Existing versions remain unchanged. Aqaqeer's flavors/ABI splits/KSP/crypto vectors and remote version-reservation mechanism were not invented for this client.

Workflow 07 is a serial API 29/35 startup/demo/large-text visual-capture selection, with bounded recording, source/signer/installed-byte/UID/AVD provenance and ownership-checked cleanup. It is not Aqaqeer's instrumentation regression coverage; that remains pending explicitly scoped Mukhtabir test work. The same capture helper supports 08's inspected, temporary-signed release copy and a 30-second process observation; no permanent signing key is required for either emulator definition. Captures are evidence for review, not human visual/accessibility or full functional acceptance.

Signing definitions gate builds on declared readiness and isolate step-scoped secrets in dedicated environments without Gradle/cache use. User will add keys later; no keys/environments/readiness/fingerprint values were configured or inspected. Publication verifies current run/attempt/source/checksum receipts and refuses existing Releases/tags. Debug modes never become latest; only regular production Release can. Workflow 09 previews completed-run cleanup by default and preserves active/current runs, Releases/tags/source/caches; automatic scheduling stays disabled. Workflow 14 separately preserves drafts/production/unmarked/immutable Releases and at least five newest owned debug distributions, checks fresh asset/tag/source identity and confirms mutations without destructive replay. No GitHub inventory, signing, publication or deletion was executed.

Final source checks: `python3 .github/scripts/check-repository.py` passed **384 text files / 58 local links / zero problems**; 20 external/workstation and two excluded links remain unverified. `python3 .github/scripts/check-ci-policy.py` passed **16 workflows / zero problems**, including complete 00–15 inventory, resolved job dependencies, action pins/composites, permissions, publication/signing/cleanup boundaries and serial AVD controls. All 21 YAML files parsed with duplicate-key rejection, all 39 embedded shell bodies passed `bash -n`, literal helper references/publication input bindings resolved, Python AST checks passed and `git diff --check` passed. Earlier shell syntax checks for the hook and actionlint installer remain valid. These are source checks, not actionlint or hosted acceptance.

Existing CRLF-conversion warning for `gradlew.bat` remains; no mass renormalization. No Gradle/build/compilation/packaging, suite-file inspection/execution, scanner download/execution, tool installation, version change, device/emulator operation, hook activation, agent-issued commit/push or GitHub setting mutation accompanied this work. Actual runner/setup/cache/task/OSV/CodeQL/media/signing/update/concurrency/cleanup behavior remains unverified.

## 2026-11-04 question content limits

Updated ordinary/translated question editors, case editor, embedded master drafts and public-config defaults to the matching backend limits: question/explanation/case 4,000 characters, choice 500, 2–15 choices. Shared `QuestionContentLimits.kt` constants count Unicode code points for field validation. Embedded master drafts now validate and focus explanation overflow through the existing error controls. [Shared contract](../../../backend/docs/contracts/questionContentLimits.md).

Eight changed/new Kotlin source files pass lexical delimiter/import checks; English/Arabic resource XML and changed-message placeholders match. Ten protected unrelated Android file hashes remain unchanged. No Gradle, compilation, packaging, suite/test-file work, installation or version changes were performed for this milestone; existing demo changes and their separate prepared test scope below are preserved.

Remaining: authorized focused boundary coverage; matching backend-first rollout and Android rebuild under separate permission; device editing/answering with options 10–15, 4,000-character bilingual/RTL content, case translations, focus/error recovery and actual import/display behavior. Source checks do not establish compilation or device behavior.

## 2026-11-03 main learner demo expansion

User requested a more representative demo limited to the main app flows, with fake repositories/data/connections. Expanded setup with mode/pool/category/tag/count filters; added required learning confidence, question ratings, latest-answer mistakes/uncertainty lists, mode-filtered History and categorized navigation. Library paging/filters, planner drafts and scroll survive navigation. Planner categories/start/end/target feed Home and matching progress; Profile uses the real presentation with a sample user. A simulated connection controls online starts/writes and failed refresh/retry while keeping loaded content. A seeded collection supports offline study and retained pending completions; explicit simulated upload adds each completion once to History/planner/analytics. [Ownership and limits](../guides/native-ui.md#learner-demo).

Production-source checks: six demo Kotlin files passed lexical delimiter and direct API/account-storage dependency checks; 184 referenced string keys exist in both locales; 40 demo XML keys/placeholders match. Whitespace and documentation links checked. No Gradle/compilation/packaging/installation, dependency/version changes or other-client application changes in this milestone. Earlier build/test/install evidence below predates this expansion.

After test-file approval, user explicitly requested **updates only, no execution or compilation for now**. Added **21 source cases**: ten repository, three session and eight UI cases. The focused selection now contains **56 cases**: DemoRepositoryTest 24, DemoSessionTest 13 and DemoScreenInteractionTest 19. Updated existing target-bound, confidence-before-finish and empty-recall cases. Coverage includes confidence/navigation locks, empty/intersected sources and localized counts, paging/restoration, planner drafts/date/category progress, connection failure/explicit retry, retained offline completion/upload deduplication, pending limits/retention, sample profile/exit and rating persistence/locks. Kotlin lexical delimiters, unique case names, 53 bilingual resource references, documentation links and whitespace passed source checks. These changes have not been compiled or executed.

The embedded demo and this focused selection were retired during the standalone cutover.

## 2026-11-03 debug assembly and installation

User requested debug assembly and installation. System-wide preflight found no active competing build and about 4.9 GiB available RAM; installed JDK 21/SDK 34 and cached Gradle 8.7 were available. Ran offline with version reservation disabled:

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:assembleDebug :app:installDebug -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain > /tmp/mukhtabir-android-debug-install.log 2>&1
```

**BUILD SUCCESSFUL in 4m 31s**, 39 tasks, seven executed/32 up-to-date; installed on the single connected PPA-LX2 (Android 10). Device package inspection confirms `com.mukhtabir.android`, `DEBUGGABLE`, version **0.1.14.20261023 (code 15)**. APK: account checkout cache `build/app/outputs/apk/debug/app-debug.apk`; exported copy: `~/Desktop/Mukhtabir/debug/Mukhtabir-0.1.14.20261023-app-debug.apk`. Existing Gradle-deprecation warning remains; task-owned build/test runners exited. No version/dependency changes, app launch, device behavior/accessibility checks or test rerun in this step. Installation does not establish the pending device/API scenarios below.

## 2026-11-03 component consolidation

Implemented all reviewed opportunities: shared choice/tag editors, authoring previews, mandatory recovery prompt, confidence/rating/app-language/translation-locale selectors, searchable picker presentation, export Save/Share actions, exam summaries and date-only pickers. Adopted shared pagination/adaptive heading/search/switch controls and screen-busy effects. Existing controllers retain validation, stable IDs, focus/reveal wrappers, staged/missing selections, permissions, deadlines, drafts and uncertain-write recovery. Authoring previews now consistently show case context before the question; the public shared previews include the new fields/selectors. [Ownership and APIs](../guides/native-ui.md#shared-feature-presentation).

Production-source checks passed: lexical delimiters/strings and whitespace for 57 changed/new Kotlin files; 1,068 referenced resource keys available in English/Arabic; local component imports/callers, documentation file links and `git diff --check`.

After user approval, added 15 focused Compose cases for stable choice IDs/removal and disabled controls, exact tags/clear confirmation, confidence/rating/locales, recovery permissions, failed-read picker selections/paging/scrolling, export locks/URI grants, busy-effect disposal, click-time dates and case-before-question previews. Ran these with the four existing quiz and two offline interaction cases: **21/21 passed, zero failures/errors/skips**. App and all JVM test-source compilation succeeded; the broader suite was not executed.

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest --tests '*.SharedComponentInteractionTest' --tests '*.QuizQuestionInteractionTest' --tests '*.OfflineStudyScreenInteractionTest' -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain >> /tmp/mukhtabir-android-components-tests.log 2>&1
```

Initial run: 20/21 passed; the date-dialog test asserted before its queued callback arrived. Moved that assertion to the next idle callback, preserving the actual positive-button click and selected-date check; no production correction was needed. Complete selected rerun: **BUILD SUCCESSFUL in 1m 59s**, 28 tasks, two executed/26 up-to-date. JUnit XML confirms 15 shared-component, four quiz and two offline cases. Log: `/tmp/mukhtabir-android-components-tests.log`; reports under the account checkout cache `build/app/test-results/testDebugUnitTest/`. Used installed JDK 21, SDK 34, cached Gradle 8.7 and Robolectric API 33 offline after system-wide build/memory preflight. Task-owned Gradle/test runners exited. Existing unused shadow-parameter/Gradle-deprecation warnings remain. No APK assembly/installation, migration, dependency/version or other-client application changes.

Device checks remain: Arabic/English/RTL, TalkBack/keyboard/200% text/themes/density, validation focus, retained drafts/selections after failed reads, picker height/scrolling, date selection across midnight and saved-document sharing through an actual provider/receiving app. JVM UI/intent assertions do not establish device, accessibility, encryption or deployed HTTP/concurrency behavior. Existing deployment/recovery gates below remain.

## 2026-10-23 broader Android regression suites prepared

User requested continuing comprehensive Android test-file work. Added **167 source cases across 17 classes**, plus a shared bounded HTTP/ViewModel harness. The later component milestone brings the JVM source total to **313 cases across 32 classes**. Coverage includes server connections/profile authentication/imported slots; account-bound editor/session/master recovery; saved navigation; bounded validation/image handling; localization/reveal guards; authoring translation/tag inputs; auth restore/profile deferral; History filters/details/pagination; planner validation/revisions/uncertain saves; device revocation/reconciliation; and theme-derived contrast. See the [suite coverage map, fixture limits and commands](../../app/src/test/README.md).

Lightweight source checks passed for the 18 new Kotlin files: lexical delimiters, unique case names, whitespace and 23 static JSON fixtures. No production application files, dependencies, versions, backend or frontend source changed in that milestone. **These 167 cases compiled in the 2026-11-03 run but remain unexecuted.** Previous passing selections below predate these files and do not validate their behavior. Device/encryption/deployed HTTP/concurrency remain unverified; major remaining automated areas are listed in the suite coverage map.

User approved one full Android JVM suite run, including app/test compilation. Toolchain preflight passed: installed JDK 21, SDK 34 and the readable pinned Gradle 8.7 launcher. Execution was deferred before invoking Gradle because system-wide checks found an active ShiftReport Gradle build throughout two spaced rechecks; available RAM declined from 2.8 GiB to 2.3 GiB. No unrelated process was stopped. Approval remains valid for this suite once the machine is available. No APK assembly or installation. Approved version-preserving command:

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain > /tmp/mukhtabir-android-regression-tests.log 2>&1
```

## 2026-10-23 DTO, screen/navigation and offline-sync coverage verified

User requested filling the Android coverage gaps and approved the pinned dependency download, compilation and test run. Added and ran **68 cases across nine new test classes: 68 passed, zero failures/errors/skips**:

- DtoContractTest (16): production ApiClient decoding of 12 synthetic, source-reviewed analytics/admin/moderation/groups/planner payloads, fractions/nulls/exact tags, capability denial/reset, revisions and outgoing planner/moderation/visibility/import-unlock service contracts. Fixture provenance and limits: `app/src/test/resources/contracts/README.md`.
- NavigationContractTest (5) and SessionPresentationTest (7): segment/query/draft identity, capability gates, confidence/recall/navigation/pause guards and draft acknowledgement/baselines.
- DownloadedSessionSyncTest (8): real QuizViewModel/session-store/services, restore with no automatic requests, preconditioned answer confirmation, lost committed answer response reconciled without another POST, explicit conflicts/foreign identity, failed pause, local study completion versus exam restrictions.
- OfflineStudyFlowTest (11): real offline controller/store/services, no-connection local practice/restoration, answer/completion freeze, explicit sync, lost-response retry with identical frozen body, acknowledgement identity, upload denial, failed local persistence without answer loss or HTTP replay, account/expiry/server isolation and corrupt-file handling.
- AppNavigationInteractionTest (4), DemoScreenInteractionTest (11), QuizQuestionInteractionTest (4) and OfflineStudyScreenInteractionTest (2): rendered Compose screens and real navigation stack operations, save/restore, library/reset/bookmarks, study/exam/recall, pause/history/exit confirmation, RTL/200% text, wide rail, case-before-question, 48dp answer targets, production reader feedback locks and local-only offline-screen completion without HTTP.

Compose test support follows the existing BOM (1.5.4 UI artifacts): `testImplementation(ui-test-junit4)` plus debug-only `ui-test-manifest`. The approved one-time online run cached the missing pinned Compose UI-test binaries and transitives; subsequent runs succeeded offline using Gradle 8.7, installed JDK 21, SDK 34 and Robolectric API 33. App and test compilation succeeded without version upgrades or default toolchain changes. Helpers substitute AndroidKeyStore preferences and encrypted-file I/O only inside JVM tests; real storage checksums/indexes/ownership/controllers run, but encryption is not verified.

The first 68-case run passed 61 and exposed seven demo test-harness failures. Corrected selectors to distinguish displayed controls from duplicate closed-drawer labels and editable search text from results. Text-field dialog cases now use Robolectric's default width to avoid its documented [custom-width dialog idle loop](https://github.com/robolectric/robolectric/issues/8460); explicit RTL/200%-text and wide-screen qualifiers remain on their respective cases. No production application changes were needed. Focused reruns resolved the failures, followed by the complete 68-case selection below.

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest --tests '*.DtoContractTest' --tests '*.NavigationContractTest' --tests '*.ui.quiz.*' --tests '*.ui.offline.*' --tests '*.ui.navigation.*' --tests '*.DemoScreenInteractionTest' -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain
```

Final run: **BUILD SUCCESSFUL in 1m 6s**, 28 tasks, one executed/27 up-to-date. Nine JUnit XML reports under the account checkout cache `build/app/test-results/testDebugUnitTest/` confirm all 68 cases. Log (initial failures, focused corrections and final successful selection): `/tmp/mukhtabir-android-coverage-tests.log`. Existing Gradle-deprecation warnings remain. Task-owned Gradle/test runners exited; no watcher or recurring work remains.

Source/fixture/whitespace checks passed. No APK assembly, device connection, release dependency/version change or frontend modification. Saved-state/RTL/size/semantics assertions are JVM UI tests, not actual process death, TalkBack, hardware encryption, deployed HTTP/proxy or production concurrency evidence. DTO fixtures are synthetic and source-reviewed, not a live backend serialization run. The previous 63-case Android suite and backend/Vue results below predate these additions; this milestone ran the 68 new cases only and does not establish complete app coverage.

## 2026-10-23 complete Android unit suite

User-authorized full `:app:testDebugUnitTest` selection passes **63/63**, zero failures/errors/skips: ApiClientTest 22, ApiErrorContractTest 8, PersistentCookieJarTest 9, DemoRepositoryTest 14 and DemoSessionTest 10. Initial full run: 62 passed/one failed because the newly prepared interrupted-export test had not consumed its two expected requests before checking for extra traffic. Corrected the test to validate the CSRF GET and export POST, then assert no additional request; production code and cleanup/no-replay assertions are unchanged. Complete rerun: **BUILD SUCCESSFUL in 1m**, 28 tasks, two executed/26 up-to-date. App compilation up-to-date; test Kotlin recompiled successfully.

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain
```

Used installed/cached Gradle 8.7, JDK 21, SDK 34 and Robolectric API 33 offline; no versions, dependencies, defaults or caches changed. Log (initial failure followed by successful rerun): `/tmp/mukhtabir-android-full-tests.log`. JUnit XML reports under the account checkout cache `build/app/test-results/testDebugUnitTest/` confirm all five class totals. No APK assembly, device instrumentation, live HTTP, encryption or UI/accessibility evidence. No device-test suite currently exists. The subsequent verified coverage above adds 68 DTO and screen/navigation/offline-sync cases; the earlier 63 cases were not rerun in that selection. Passing the existing suite does not establish complete app coverage.

## 2026-10-23 representative offline learner demo

Implemented the four learner tabs and a drawer/large-screen rail with local fake repository state: searchable/category-filtered library, details/case-before-question, bookmarks, study/exam/recall setup, pause/discard/resume, seeded and newly finished History with review, derived accuracy/activity, editable daily target and sample Profile. Finish records once; active work cannot be overwritten by another start/review. Demo state is saved only through the public saved-state registry, separate from API/account/download/preferences stores. Confirmed exit resets sample changes. Existing Arabic/English, theme/reading controls and shared presentation components remain in use.

Source checks passed: demo Kotlin lexical delimiters/resource references, bilingual XML/unique keys/placeholders, direct dependency isolation and documentation links. After explicit milestone approval, added and ran **24/24 demo unit tests**, zero failures/errors/skips: DemoRepositoryTest (14; 6.337s) and DemoSessionTest (10; 0.439s). Covers finish deduplication/frozen history/cross-screen totals, bookmark-based selection, invalid/empty selection, paused-session protection, stale updates/discard, daily targets, bounded history, fresh-demo isolation, study/recall/exam answer and deadline guards, and a saver round trip through Android Bundle/Parcel.

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest --tests 'com.mukhtabir.android.ui.demo.*' -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain
```

**BUILD SUCCESSFUL in 4m 42s**; 28 tasks, 15 executed/13 up-to-date. App and unit-test Kotlin compilation succeeded. Existing Gradle 8.7/JDK 21/SDK 34 and cached Robolectric API 33 were used offline; no dependency/version/default changes or downloads. Log: `/tmp/mukhtabir-demo-tests.log`; XML reports under the account checkout cache `build/app/test-results/testDebugUnitTest/`. Existing unused shadow-parameter and Gradle-deprecation warnings remain. Task-owned Gradle/test Java processes exited.

No APK assembly/installation, broader test run or device verification. Pending device: airplane-mode entry and absence of demo-triggered connections, search/category/empty-filter controls, exit/reset, rotation/process restoration, exam resume/timeout, Arabic/RTL/TalkBack/200% text and rail/keyboard layouts. The later user-authorized complete-suite run above also includes the API/persistence tests.

## 2026-10-23 additional lifecycle/persistence coverage prepared

Added seven ApiClient transport cases for response loss after request receipt, interrupted export cleanup, successful-login cookie/token rotation, confirmed versus failed logout, cancellation and non-JSON proxy 401 handling. Added nine PersistentCookieJar cases for stale-generation reads/writes, persistence round trips, host/path/HTTPS restrictions, expired replacement, recognized session names, server-change clearing, path identity and corrupt storage. Android selection is now 39 source cases across ApiClientTest (22), ApiErrorContractTest (8) and PersistentCookieJarTest (9).

Prepared 13 backend database-backed API cases in `tests/api/test_android_persistence_contracts.py` for real session ownership/discard, POST user-deletion safeguards, login/CSRF/account-switch persistence and exact category/comma-tag agreement across list/count/catalog/start/JSON export. Existing test factories and isolated test settings are reused. SQLite outcomes will not establish production row-lock/concurrency behavior.

Python AST, Kotlin lexical delimiters and whitespace checks passed. All 16 additional Android lifecycle/cookie cases now pass in the complete 63-test Android run above. The 13 database-backed backend cases execute in the user-authorized full backend suite; see [current backend results](../../../backend/docs/verification/pythonTests.md). No production application code, frontend source, migrations, versions or caches changed in this milestone. The earlier 23/23 Android API and 32/32 backend results below describe the narrower preceding selections.

## 2026-10-23 build-JDK preflight alignment

The build helper now accepts installed JDK 17 or 21 and reports the selected runtime, matching the documented Gradle setup. Java/Kotlin compilation targets remain 17. Updated README/build guidance to distinguish build runtime from compilation targets and Android compatibility; no JDK installation, default changes, versions or frontend application changes.

`python3 build.py --check` passed on the current JDK 21 with SDK platform 34 and wrapper files available; Python AST, documentation links and whitespace checks passed. No Gradle command, compilation, packaging or test rerun was performed for this helper/documentation correction. The earlier 23/23 Android results below remain the latest test evidence; device/deployed gates remain.

## 2026-10-23 compatibility and test milestone

Updated agent policies across Android/backend/Vue: matching post-fix versions only, scoped milestone test approval and no recurring/watch-mode verification. Frontend application source remains unchanged. Typed `CSRF_FAILED` is the only CSRF retry signal; formats still used by current Vue callers remain supported.

Focused Android run: **23/23 passed, zero failures/errors/skips** (eight ApiErrorContractTest cases; 15 ApiClientTest cases). Covers typed CSRF refresh/retry limits, non-retryable permission/uncertain failures, expiry/login behavior, app-language headers/native messages, export artifact cleanup, bodyless discard and opaque string session revocation. The successful cached run took **37s**; JUnit case totals: 0.019s helpers and 7.259s transport. Log: `/tmp/mukhtabir-android-api-tests.log`; reports under the account checkout cache `build/app/reports/tests/testDebugUnitTest/`.

Command from Android (authorized test compilation/execution):

```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest --tests com.mukhtabir.android.data.remote.ApiErrorContractTest --tests com.mukhtabir.android.data.remote.ApiClientTest -Pmukhtabir.autoVersion=false -Pkotlin.compiler.execution.strategy=in-process --max-workers=1 --no-parallel --no-daemon --offline --console=plain
```

Used existing Gradle 8.7/SDK 34 and JDK 21; Java/Kotlin targets remain 17. No JDK installation, system-default changes, dependency/version changes or cache deletion. A preceding online resolution populated the missing pinned native-runtime dependency; Robolectric also cached its API 33 runtime. Initial compilation caught/corrected the centralized revocation builder's Long-versus-String handle mismatch. The first executing run passed eight helpers but failed all 15 transports because JVM tests have no AndroidKeyStore; test-only shadows now substitute encrypted preference creation while exercising real ApiClient/CookieJar behavior. Android resources are enabled for actual bilingual resource checks. Production encryption is unchanged and not established by these tests. Harmless unused shadow-parameter and existing Gradle-deprecation warnings remain.

Backend focused contracts pass **32/32**, including 29 new behavioral cases; they exposed/corrected missing password-attempt throttling on POST user deletion and omitted offline-tag default validation. [Shared evidence](../../../backend/docs/workDone.md#2026-10-23-focused-androidbackend-regression-run). No database/schema setup, migrations, full suites, APK assembly, installation, frontend application changes or live device/proxy/concurrency verification. Build/test workers exited; no recurring runner was left. Stored-data encryption, real database locks and deployed HTTP remain manual/integration gates.

## 2026-10-23 API contract corrections

Centralized all API paths and mapped stable backend reasons through 159 new bilingual strings, including direct exception displays. Retained bounded reason tokens; CSRF retry uses typed rejection for requests/exports. DELETE identifiers/options move to query parameters; administrator deletion uses the matching password-authorized POST route. JSON arrays preserve category/tag selections across bodies/query/export filters, including commas in tag names. Existing in-app locale headers, shared local-time activity data, group/blueprint management and admin latest-exam fields were confirmed in source.

Backend Android contract checks passed **3/3** (registry routes, inline-path guard, directly identifiable verbs; no database setup). Lexical delimiters/resource references passed for 17 Kotlin files; XML/duplicates and 159 new bilingual keys/placeholders passed. Python AST and whitespace checks passed. No Android build/compilation/suite/device or deployed HTTP/proxy verification. [Shared changes and command](../../../backend/docs/workDone.md#2026-10-23-android-api-findings).

Pending device/deployed verification: matching backend-first rollout; English/Arabic field errors and language changes; CSRF rotation/login/write/export retry versus ordinary permission failures; proxy host/port/scheme/trusted origins; query/POST deletions and uncertain-write review; JSON filters, comma-containing tags and legacy web requests. Unmapped dynamic Arabic validation messages use localized general guidance for English users. Existing deployment/device/build gates remain.

## 2026-10-23 review corrections

Fixed analytics formatting/bidi, heatmap latest-week positioning, username autocorrect, Unicode code-point initials, filtered-empty Reset and bilingual required-confidence guidance. Source/XML/whitespace checks passed; no build, suites or device verification.

Pending: authorized compilation; LTR/RTL heatmap scrolling/resizing, locale/IME behavior, avatar initials, empty-filter recovery and confidence guidance with TalkBack/200% text. [Optional UI priorities](../guides/native-ui.md#optional-ui-priorities).

## Shared debug signing

Configured ignored `.signing/debug.keystore` from the existing `mhmmd` key; `developer` group includes `mhmmd`/`work`, directory 2750, key 0640. Certificate/copy identity, path permissions, Git exclusion and source/whitespace checked. Gradle execution and installation remain unverified; installed-app signer is unknown. [Configuration](../guides/build-and-setup.md#shared-debug-signing).

## Current evidence

- Shared-cache path corrected to `/opt/android-shared/gradle/dependency-seeds/mukhtabir-v1`, replacing the inaccessible work-home seed. Published 1,493 files from the existing shared cache after unchanged source/copy size/mtime checks; `android-dev` read permissions and local selection checked. No Gradle command/build/download run; cache completeness remains unverified.

- Supplied user-run `./gradlew assembleDebug`: **0.1.12.20261022 (code 13)**, **10m 12s**, 38 tasks executed; configuration cache stored. This predates the 2026-10-23 changes. No device/suite/live-API result; Gradle deprecations unspecified.
- Prior source checks: 1,817 bilingual resource keys/placeholders; 17-theme native calculations reached 4.5:1 for checked feedback/error ink and 3:1 for unselected question/choice borders. These are historical source measurements, not current rendered/disabled/selected/image results.
- Code-13 build selected installed Gradle 8.7 and the persistent 331 MB read-only dependency snapshot (metadata 2.106). Earlier launcher shell/version checks passed. Selection/resolution does not establish zero downloads, complete cache coverage or future offline success.
- Documentation consolidated into existing guides; completed-review narratives removed. Current UI behavior belongs in the [native guide](../guides/native-ui.md); cache procedures belong in [build/setup](../guides/build-and-setup.md#dependency-snapshot-setup).

## Remaining checks

| Area | Required scenarios |
| --- | --- |
| Build follow-up | Current app/test compilation and the 68-case offline selection passed. Deprecation diagnostics with `--warning-mode all` remain unrun. Follow build policy for future commands or changed dependencies. |
| Startup/access | Transparent emblem on API 23/current launchers/file explorers, including themed/normalized icons and refreshed caches. Airplane-mode demo; splash/welcome/login/server Back and keyboard; connection files; downloads after failed saved-login reads; rotation/process restoration; profile isolation and actual HTTP/HTTPS/CSRF configuration. |
| Learning | Study/exam/recall setup filters/counts, shared/targeted practice, flags/bookmarks/maps and bilingual reading; withheld feedback/results. Measure timer recomposition, deadlines/local finish, master grace and overlapping exams. |
| Failure/recovery | Lost answer/start/pause/Finish/sync responses; failed reads/storage/review; duplicate/late writes; draft revisions, category exit flush and permission target changes. Retain drafts/selections/confirmed success/frozen identities; no replay or exit after failed pause. |
| Offline/accounts | Permissions/budgets/checkpoints, legacy/text-only copies/omitted images, titles/dates/rename, local completion/sync; logout/expiry/account/server isolation and no duplicate History/learning credit. |
| Accessibility/layout | Arabic/English/RTL, 48dp targets, 200% text, keyboard/TalkBack groups/headings/status, password reveal/reset/Next/Done and repeated validation focus. Themes/densities/contrast/gaps, API 23–25 font fallback/API 26+ weights, short-height/IME sheets/setup, rail/pane resizing/reader retention and drawer capability gates. Never announce timer ticks. |
| Reading/media | Reading preferences/reset, Help/Privacy, Markdown/code/tables/selection, explanations, haptics/reduced motion, invalid/bounded images and zoom/pan/sliders/reset/close, launcher on API 23/current device. |
| Server/content | Planner midnight/overlapping evidence, imports/partial outcomes/review, merges/editor conflicts/destructive labels, exports/admin permissions and large-bank/import performance. Matching schema/setup requires its own authorized scope. |

## Verification workflow

Follow [agent policy](../working-rules.md#efficient-verification) and the [build guide](../guides/build-and-setup.md#verification-workflow): use installed tools/persistent caches, preserve versions, check contention/RAM and ask before installing missing requirements. Documentation-only edits need link/consistency checks.

Replace superseded results with exact command/scenario, outcome and revision/environment when known. Keep remaining gates explicit; compilation does not establish device, accessibility, storage races or HTTP/concurrency behavior. Do not append bulk logs or recreate separate review histories.

## Shared workstation paths — 2026-11-14

[The shared Android guide](/opt/android-shared/AGENTS.md) and [current layout](/opt/android-shared/README.md) own workstation paths. All five projects select their pinned wrappers, common Gradle home, JDK 21 and registered future work directories; helpers retain portable CI defaults. Project-local `.gradle`/`.kotlin` caches and two stale old-account JDK configuration files were removed after retention/verification; `.idea`, current project build outputs, exports, credentials, signing and version counters remain unchanged. Aqaqeer's pinned 9.8.2 distribution was downloaded with authorization, verified against the official/project SHA-256 and prepared without invoking Gradle.

The separately authorized retained-data consolidation verified 4,977 dependency files and four extracted distribution trees as byte-identical to their canonical active-cache copies, then removed redundant copies and regeneratable caches (97,856 readable files, 11,478,857,070 bytes). No artifacts were missing and no identity conflicts were found; binary resolver/cache metadata was never merged. Keystores, configuration and original verification/APK outputs are preserved privately under `maintenance/organization-20261114/retained-consolidation/preserved`. The current result/administrator receipt there records the remaining old-account daemon cleanup status. Public dependency hashes, wrapper/cache paths, distribution availability, document references and whitespace are checked separately from runtime. No Gradle/build/test/lint/device command accompanied this maintenance; compilation, IDE sync, cache reuse and runtime behavior remain unverified. Earlier stage inventories are historical; removed regeneratable caches are no longer available for byte-for-byte rollback.
