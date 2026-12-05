# Remaining repository work

The [JVM run](verification/checklist.md#library-test-lint-and-release-inspection-fixes) passed all 371 cases. The [hosted follow-up](verification/checklist.md#lint-cache-and-api-35-radio-preparation) passed production lint, release APK inspection and minified startup on APIs 23 and 35.

## Git, API and Android test follow-up

- Verify matching Android, Vue and backend behavior for blueprint permission loss, disabled-account offline lock across restart and same-account sign-in, nested validation, explicit question IDs, Excel downloads, and the Android display and privacy corrections. Scope tests at each completed implementation milestone.
- Verify the JaCoCo instrumentation correction on an approved workflow 03 `jvm-coverage` run. Confirm all three suites and review the per-module coverage reports before establishing a baseline. [Previous run](verification/checklist.md#android-device-and-contract-test-implementation).
- Expand the backend and client contract tests for dynamic paths, ownership/capabilities, response envelopes and file downloads. Cover master lifecycle/attempt/results, offline packs and frozen completions, question choices and translations, history, analytics, planner, admin, and multipart import/export. Include stale reads, withheld results and uncertain writes.
- Verify the [workflow 07 capture corrections](verification/checklist.md#android-device-and-contract-test-implementation) for both apps across APIs 23, 25, 26, 29, 34 and 35 on an approved `api=all`, `checks=device` run. TalkBack traversal, pseudolocales, full visual design review and process-death recovery remain open. [Workflow 07 scope](guides/git-and-github.md#workflow-07-scope).
- Verify scoped cache evidence. Review compatibility and package hashes before accepting the open Dependabot proposals. Use the [speed comparison](guides/git-and-github.md#build-speed-verification) before tuning Gradle or splitting jobs. Keep the Python script test project, Markdown performance, workspace conveniences, project licensing and question-bank rights, signed release controls, and further supply-chain tooling in their deferred scope.

## Standalone demo

- Verify the new JVM demo cases for source-filtered practice and downloads, completed history, offline packs and retired sample sessions. Review Arabic question rendering in both locales on a matching app build.
- Confirm both debug APKs launch side by side via workflow 07. Main sign-in and saved-download behavior still require a matching backend.
- Confirm the next approved local demo assemble exports the versioned APK to `Desktop/Mukhtabir/demo/debug/`. The hosted producer verifies the same export layout under its runner directory.
- Verify Arabic/English, large text, restoration, failure recovery and upload deduplication. Workflow 06 uploaded separate main and demo APK artifacts. Workflow 07 built and verified the debug APKs for both apps.

## Other Android work

- Complete the pending [Android screen design verification](verification/checklist.md#android-screen-design-pass) on matching main and demo builds after approval.

Application/device/API work remains in the [verification checklist](verification/checklist.md#remaining-checks). The [complete workflow audit](guides/workflow-audit.md) accounts for Aqaqeer 01–15 and Mukhtabir 00; source preparation grants no execution authorization.

- Review, commit, and push remaining source updates when requested. The optional hook is not activated. Functional and accessibility follow-up remains open after workflow 07's API 29/35 startup and visual evidence passed.
- User will add keys later: configure the separate signing environments, four secrets and fingerprint in each, then their repository readiness variables using the [signing setup](guides/git-and-github.md#signing-setup-for-later). Verify workflow 10 with `application=both` and `publication=artifact` after signing setup, including separate package/checksum receipts and installed-update continuity. Publication defaults to artifacts. After separate publication approval, verify an authorized draft’s saved commit target and exact uploaded asset digests. Stored versions stay unchanged; authorize any intended production version increase separately.
- Cleanup previews for 09 and 14 passed. Before any authorized deletion, review the [cleanup scope](guides/git-and-github.md#workflow-09-scope) and retain needed evidence. Automatic deletion remains disabled.
- Confirm Actions/code-scanning and CODEOWNERS eligibility when needed. Visibility, default branch, selected security protections and default workflow permissions were verified through GitHub. [Hosted controls](guides/git-and-github.md#hosted-controls)
- Keep backend/Vue work deferred; the [Git review](guides/git-and-github.md#deferred-backend-and-vue-work) records their evidenced ignore/link gaps and proposed adaptations.
