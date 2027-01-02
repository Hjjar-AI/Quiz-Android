# Remaining repository work

Debug and release compilation, all 381 JVM tests, and six-API captures for both apps passed on `2dcd956`. [Hosted results](verification/checklist.md#2026-12-10-shared-kotlin-compilation-failure)

The [previous coverage run](verification/checklist.md#android-device-and-contract-test-implementation) passed all 377 cases on `3f8bb69`, including the corrected blueprint revocation regression, and generated JaCoCo reports for all three modules. The [hosted release follow-up](verification/checklist.md#lint-cache-and-api-35-radio-preparation) passed production lint, release APK inspection and minified startup on APIs 23 and 35.

## 2027-01-02 Arena UI follow-up

- Compare Home, Library, Question and Results in Main and Demo after the shared spacing, type, corner and answer-feedback changes. Check narrow phones, tablets, Arabic RTL, English, large text, focus and dark themes. Verify that exam/recall selection still withholds correctness.
- Verify fresh-install System language on Arabic, English and unsupported device locales, saved language choices, and the five featured theme tiles with a non-featured theme selected under More themes. Iris is the fresh-install theme.
- The [Arena handoff](https://github.com/Hjjar-AI/Quiz-Android/blob/23e2ea9bdb6a0a70c0cb8d05bd66d009c5c5d142/docs/HANDOFF.md) records the remaining proposals. Demo parity still needs the shared-module move, fake repositories and a complete local master-exam lifecycle. The handoff's expiry remains January 19. Review palette and first-launch default changes alongside the existing Vue and PDF contracts, and adopt panel and semantic button APIs with reachable callers.

## December Android polish and ordinary quiz verification

- Verify the API 35 co-installation capture fix and the Android lint fixes on the next authorized checks. [Latest hosted results](verification/checklist.md#2026-12-13-ordinary-quiz-continuation-and-android-polish)
- Capture the quick pre-change Android and Vue baseline of Home, Library and Question at standard text size and roughly 390 width, starting with Iris, the fresh-install default on both clients. Review all Android themes in the same round and pair Vue equivalents where available. The local ADB daemon could not open its listener.
- Verify exact-session pause and resume in Main and Demo. Include Study, Exam and Recall, single and multiple saved sessions, Back, blocked exit, failed or lost responses, explicit recovery, account switches, process recreation and deadline behavior. Verify both starts and the larger splash on API 23 and API 31+, with motion enabled and disabled.
- Verify the updated components in Arabic RTL and English, 360dp width, tablets, 130% and 200% text, keyboard/TalkBack and theme contrast. Use the existing verification record for actual evidence.
- On physical devices, verify Main and Demo haptics on app opt-in, answer selection and confirmed save. Check that Android touch vibration and the app setting each disable the pulse, including on an older API and API 33 or later.
- Deferred from the UI review: compare medical Markdown tables, blockquotes and question image presentation and pinch-zoom against the existing Vue and Android readers. Evaluate a Home hero gradient in a later pass.

## Learner UI consolidation verification

- Verify the implemented shared controls and learner screens in both main and demo. Check bilingual and RTL navigation, API 23–25 static font rendering, keyboard and TalkBack traversal, and 200% text on a narrow phone and a tablet.
- Exercise Practice, Offline and Master exam reader overlays, timed and withheld results, History and Planner navigation and restoration, and guarded bookmark, download, and Planner changes. Seek scoped approval for compilation and focused tests after the source checks. [Current evidence](verification/checklist.md#2026-12-12-learner-ui-consolidation).

## Git, API and Android test follow-up

- Verify matching Android, Vue and backend behavior for blueprint permission loss, disabled-account offline lock across restart and same-account sign-in, nested validation, explicit question IDs, Excel downloads, and the Android display and privacy corrections. Scope tests at each completed implementation milestone.
- Expand the backend and client contract tests for dynamic paths, ownership/capabilities, response envelopes and file downloads. Cover master lifecycle/attempt/results, offline packs and frozen completions, question choices and translations, history, analytics, planner, admin, and multipart import/export. Include stale reads, withheld results and uncertain writes.
- The [six-API workflow 07 run](verification/checklist.md#android-device-and-contract-test-implementation) passed on both apps. TalkBack traversal, pseudolocales, full visual design review and process-death recovery remain open. [Workflow 07 scope](guides/git-and-github.md#workflow-07-scope).
- Verify scoped cache evidence. Review compatibility and package hashes before accepting the open Dependabot proposals. Use the [speed comparison](guides/git-and-github.md#build-speed-verification) before tuning Gradle or splitting jobs. Keep the Python script test project, Markdown performance, workspace conveniences, project licensing and question-bank rights, signed release controls, and further supply-chain tooling in their deferred scope.

## Standalone demo

- Compare the shared learner shell and Settings on matching debug APKs. Include the grouped drawer, Settings shortcut, Back from History, the Weather background, pagination, Arabic RTL, large text, tablet rail and Downloads. Check demo connection and offline actions after navigating through the shared shell.

- Verify launch and resume on each side of the expiry boundary, an open session crossing midnight, clock changes, and the Arabic and English expiry screen.
- Verify the 100-question session and pack limits, the 60-minute timer for new exams, and retained progress across restart in airplane mode.
- Verify the 473-question MedYear5 source and all six topic filters in practice and Downloads. Check that the added and revised questions appear with their reviewed Arabic answers.
- Verify the 500-question PreTest source and chapter filters in practice and downloads. Check Arabic and English questions, matching choices, case stems and feedback across study, recall, exam review and offline practice. Check existing history, packs and active sessions after updating the demo.
- Verify main sign-in and saved-download behavior against a matching backend. Workflow 07 confirmed both debug APKs launch side by side on all six APIs.
- Confirm the next approved local demo assemble exports the versioned APK to `Desktop/Mukhtabir/demo/debug/`. The hosted producer verifies the same export layout under its runner directory.
- Verify Arabic/English, large text, restoration, failure recovery and upload deduplication. Workflow 06 uploaded separate main and demo APK artifacts. Workflow 07 built and verified the debug APKs for both apps.

## Other Android work

- Verify the original launcher artwork and right-to-left reveal in both apps on API 23 and API 31 or later, in Arabic and English with system animations enabled and disabled. Include main first-run and saved-session startup, and demo cold start and expiry.
- Verify the [learner and operator layouts](verification/checklist.md#learner-and-operator-layout-follow-up) on matching main and demo builds after approval. Keep the existing [screen design evidence](verification/checklist.md#android-screen-design-pass) tied to its recorded revisions.

Application/device/API work remains in the [verification checklist](verification/checklist.md#remaining-checks). The [complete workflow audit](guides/workflow-audit.md) accounts for Aqaqeer 01–15 and Mukhtabir 00; source preparation grants no execution authorization.

- Review, commit, and push remaining source updates when requested. The optional hook is not activated.
- User will add keys later: configure the separate signing environments, four secrets and fingerprint in each, then their repository readiness variables using the [signing setup](guides/git-and-github.md#signing-setup-for-later). Verify workflow 10 with `application=both` and `publication=artifact` after signing setup, including separate package/checksum receipts and installed-update continuity. Publication defaults to artifacts. After separate publication approval, verify an authorized draft’s saved commit target and exact uploaded asset digests. Stored versions stay unchanged; authorize any intended production version increase separately.
- Cleanup previews for 09 and 14 passed. Before any authorized deletion, review the [cleanup scope](guides/git-and-github.md#workflow-09-scope) and retain needed evidence. Automatic deletion remains disabled.
- Confirm Actions/code-scanning and CODEOWNERS eligibility when needed. Visibility, default branch, selected security protections and default workflow permissions were verified through GitHub. [Hosted controls](guides/git-and-github.md#hosted-controls)
- Keep backend/Vue work deferred; the [Git review](guides/git-and-github.md#deferred-backend-and-vue-work) records their evidenced ignore/link gaps and proposed adaptations.
