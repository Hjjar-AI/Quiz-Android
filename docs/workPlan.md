# Remaining repository work

The [current GitHub results](verification/checklist.md#runs-on-the-corrected-kotlin-source) confirm debug/release compilation, CodeQL and debug emulator capture on Gradle 8.14.8. JVM, lint, the standalone demo build in workflow 06, and release minification still have failures.

## Git, API and Android test follow-up

- Verify matching Android, Vue and backend behavior for blueprint permission loss, disabled-account offline lock across restart and same-account sign-in, nested validation, explicit question IDs, Excel downloads, and the Android display and privacy corrections. Scope tests at each completed implementation milestone.
- Android transport/offline, foundational, quiz-engine, feature/service and screen/platform test sources are prepared. Run the focused [transport and quiz](../app/src/test/README.md#run-commands-and-approval) and [feature and screen](../app/src/test/README.md#feature-and-screen-run) JVM selections after approval. Use an opt-in AGP JaCoCo pilot to identify remaining coverage gaps across main, shared and demo behavior.
- Expand the backend and client contract tests for dynamic paths, ownership/capabilities, response envelopes and file downloads. Cover master lifecycle/attempt/results, offline packs and frozen completions, question choices and translations, history, analytics, planner, admin, and multipart import/export. Include stale reads, withheld results and uncertain writes.
- Target Android emulator APIs 23, 25, 26, 29, 34 and 35 by feature, including the 25/26 font boundary, locale switching and pseudolocales, large text, accessibility, restoration, and workflow 08's minified release APK. Emulator startup capture and functional or accessibility verification require separate evidence.
- Verify scoped cache evidence. Review compatibility and package hashes before accepting the open Dependabot proposals. Use the [speed comparison](guides/git-and-github.md#build-speed-verification) before tuning Gradle or splitting jobs. Keep the Python script test project, Markdown performance, workspace conveniences, project licensing and question-bank rights, signed release controls, and further supply-chain tooling in their deferred scope.

## Standalone demo

- Verify the reviewed bank after a demo build. Check the 547-question Library, seven source titles and counts, source-filtered practice and downloads, Arabic question display in both locales, and upgrade handling for completed history, offline packs and retired sample sessions.
- Verify both debug APKs side by side and check the merged demo manifest. Confirm that the standalone demo opens on Home and that the main app still reaches server setup, sign-in, and saved downloads.
- Verify that the next local demo assemble exports the versioned APK to `Desktop/Mukhtabir/demo/debug/`.
- Verify Arabic/English, large text, restoration, failure recovery and upload deduplication. Workflow 06 uploaded its main APK. Verify the standalone demo job after the shared debug dependency-cache change. Workflow 07 built and verified the debug APKs for both apps.

## Other Android work

- Complete the pending [Android screen design verification](verification/checklist.md#android-screen-design-pass) on matching main and demo builds after approval.

Application/device/API work remains in the [verification checklist](verification/checklist.md#remaining-checks). The [complete workflow audit](guides/workflow-audit.md) accounts for Aqaqeer 01–15 and Mukhtabir 00; source preparation grants no execution authorization.

- Review, commit, and push remaining source updates when requested. The optional hook is not activated. Functional and accessibility follow-up remains open after workflow 07's API 29/35 startup and visual evidence passed.
- User will add keys later: configure the separate signing environments, four secrets and fingerprint in each, then their repository readiness variables using the [signing setup](guides/git-and-github.md#signing-setup-for-later). Verify workflow 10 with `application=both` and `publication=artifact` after signing setup, including separate package/checksum receipts and installed-update continuity. Publication defaults to artifacts. After separate publication approval, verify an authorized draft’s saved commit target and exact uploaded asset digests. Stored versions stay unchanged; authorize any intended production version increase separately.
- Verify the three JVM fixture corrections and lint analyzer upgrade on GitHub. Instrumentation coverage and workflow 07 behavioral regression coverage require separately explicit test-file scope. See the [07 scope](guides/git-and-github.md#workflow-07-scope).
- Verify the Tink shrinker rule with workflow 08, `api=both`. Check actual merged manifest/resources/permissions/assets/alignment and confirm API 23/35 use the same inspected APK, reach minified main-app startup, retain one process for 30 seconds and complete owned cleanup.
- Cleanup previews for 09 and 14 passed. Before any authorized deletion, review the [cleanup scope](guides/git-and-github.md#workflow-09-scope) and retain needed evidence. Automatic deletion remains disabled.
- Confirm Actions/code-scanning and CODEOWNERS eligibility when needed. Visibility, default branch, selected security protections and default workflow permissions were verified through GitHub. [Hosted controls](guides/git-and-github.md#hosted-controls)
- Keep backend/Vue work deferred; the [Git review](guides/git-and-github.md#deferred-backend-and-vue-work) records their evidenced ignore/link gaps and proposed adaptations.
