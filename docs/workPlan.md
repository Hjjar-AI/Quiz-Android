# Remaining repository work

## Standalone demo

- Verify the reviewed bank after a demo build. Check the 547-question Library, seven source titles and counts, source-filtered practice and downloads, Arabic question display in both locales, and upgrade handling for completed history, offline packs and retired sample sessions.
- Verify both debug APKs side by side and check the merged demo manifest. Confirm that the standalone demo opens on Home and that the main app still reaches server setup, sign-in, and saved downloads.
- Verify that the next local demo assemble exports the versioned APK to `Desktop/Mukhtabir/demo/debug/`.
- Verify Arabic/English, large text, restoration, failure recovery and upload deduplication. After explicit approval, verify workflow 06 with `application=both`.

## Other Android work

- Complete the pending [Android screen design verification](verification/checklist.md#android-screen-design-pass) on matching main and demo builds after approval.

Application/device/API work remains in the [verification checklist](verification/checklist.md#remaining-checks). The [complete workflow audit](guides/workflow-audit.md) accounts for Aqaqeer 01–15 and Mukhtabir 00; source preparation grants no execution authorization.

- Review/commit/push remaining source updates when requested. The optional hook is not activated. Once the workflow 07 summary fix reaches `main`, verify the final hosted verdict with `api=both` after approval. Verify `api=23` separately for Android 6 font scaling and restoration. In each run, confirm the producer receipt, both apps’ terminal evidence and cleanup, demo heading growth and different screenshot hashes, and the uploaded verdict. The [hosted handoff](verification/checklist.md#hosted-handoff) records the completed compile/JVM runs and the retained API 29/35 captures.
- User will add keys later: configure the separate signing environments, four secrets and fingerprint in each, then their repository readiness variables using the [signing setup](guides/git-and-github.md#signing-setup-for-later). Verify workflow 10 with `application=both` and `publication=artifact` after signing setup, including separate package/checksum receipts and installed-update continuity. Publication defaults to artifacts. After separate publication approval, verify an authorized draft’s saved commit target and exact uploaded asset digests. Stored versions stay unchanged; authorize any intended production version increase separately.
- Verify hosted demo dependency resolution (02), the release compilation and three independent artifacts of workflow 03’s `operation=all` selection, lint XML summaries (04), and CodeQL coverage (05). The separate 03 debug and JVM selections already passed, with reports for all three JVM modules. Confirm APK/compile retry diagnostics if a qualifying dependency HTTP 429 occurs. Instrumentation/coverage expansion and workflow 07's missing behavioral regression selection require separately explicit test-file scope; existing JVM cases are not emulator instrumentation. The [07 scope](guides/git-and-github.md#workflow-07-scope) distinguishes capture from functional acceptance.
- Verify workflow 08 with `api=both` after approval. Check actual merged manifest/resources/permissions/assets/alignment and confirm API 23/35 use the same inspected APK, reach minified main-app startup, retain one process for 30 seconds and complete owned cleanup.
- Workflow 09 remains manual, preview-first; automatic seven-day deletion is not enabled. Workflow 14 separately previews/cleans marker-owned published debug Releases/tags with age/keep guards. Neither was queried or executed; review the [cleanup scope](guides/git-and-github.md#workflow-09-scope) and retain needed evidence before authorizing deletion.
- Workflow 12's configuration-cache/dry-run checks, 13's production-history scan and 15's newer-pin patch proposal remain unexecuted. Applying proposed pin/version changes is separate from preparing the proposal workflow.
- Verify live repository visibility/default branch, Actions/code-scanning eligibility, private vulnerability reporting, CODEOWNERS eligibility and desired server-side controls; no settings were changed.
- Keep backend/Vue work deferred; the [Git review](guides/git-and-github.md#deferred-backend-and-vue-work) records their evidenced ignore/link gaps and proposed adaptations.
