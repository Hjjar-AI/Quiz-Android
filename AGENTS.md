# Android: start here

Read [working rules](docs/working-rules.md), then [README.md](README.md) and relevant status/source. Preserve unrelated edits. Support matching post-fix clients only; check current Vue contracts without changing frontend application code unless authorized. Finish implementation before asking for [milestone test approval](docs/working-rules.md#milestone-test-approval) for Android/Python/Vue test-file work or execution; reuse specific approval already granted. Builds/compilation/packaging need explicit confirmation. Avoid recurring/watch-mode/token-intensive checks.

For hosted GitHub Actions work, also read [workflow maintenance rules](.github/AGENTS.md).

## Shared Android workstation

For Android toolchain/build-path work, read [the shared workstation guide](/opt/android-shared/AGENTS.md) and its README before changing configuration. Project rules and explicit session authorization still apply; the guide does not authorize execution. Use the registered common Gradle home and separate per-checkout work directories. Preserve `.idea`, useful downloads, keys and original evidence. Inspect any recreated `.gradle`/`.kotlin` contents before cleanup; their names alone do not establish that everything inside is disposable. Consult current shared records before using historical paths; no automatic cleanup or additional execution authorization is granted.
