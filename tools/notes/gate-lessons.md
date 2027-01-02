# Session notes — gate lessons

Written for whoever continues this work: `docs/HANDOFF.md` is the plan, this file is the scar tissue.

Every static check in `.github/scripts/` was wrong at least once. All of them passed while wrong. The ones that matter were caught by deliberately injecting a fault, never by re-reading the code.

## The rule

**After adding or changing a check, inject a fault and confirm it fails. Then confirm it passes on a case you know is live.**

Green checks and red checks both need proof, for opposite reasons:

- A check that passes vacuously costs you a missing check, and you don't notice for weeks.
- A check that fails wrongly spends working code. It also trains a reflex to delete, which is how `AppHero` came within one commit of being removed from the app's home screen.

## The five that were wrong

### 1. Names ending in `Button`

`AppButtonIcon` was invisible because the pattern required the name to end in `Button`. Reported "7 kit primitives, all called" when the kit had 8.

**Fix:** `App\w*Button\w*` — `Button` anywhere in the name.

### 2. Trailing-lambda calls

A Compose component that takes only a content lambda is called as `AppHero { ... }`, not `AppHero(...)`. A parentheses-only scan reported `AppHero` and `StartupLogoScreen` **dead**. Both are live: `HomeScreen:304`, `LearningPresentation:153`, `MainActivity:78` (the splash), `DemoActivity:118`.

That is a large fraction of the component kit, so the omission was structural, not a corner case.

**Fix:** count `Name(` and `Name {`. Then re-check every baseline, because `SelectableButton` turned out to have 2 sites, not 1.

### 3. Fully-qualified calls

`AppNavGraph` registers several screens as `com.mukhtabir.android.ui.notices.NoticesRoute(...)`. A pattern anchored on a bare name rejects those and reported **14 unreachable screens** — including two registered twenty lines apart in the same file.

**Fix:** allow an optional dotted qualifier before the name.

### 4. Line-scoped declaration skipping

`if "fun " in line: continue` skipped the whole line, so `fun Fancy() { TextButton { } }` hid a raw `TextButton` from the leak scan. The check passed its own negative test because the fault was on one line.

**Fix:** decide positionally — skip the token only when the token itself is the declared name or an import.

### 5. A helper defined after its caller

`components.pending-adoption` called `call_sites()`, which was defined further down. A generator short-circuit meant the `NameError` never fired — until the one case the check existed to catch (an allowlisted component becoming adopted). It crashed instead of failing.

**Fix:** hoist shared helpers above every check that uses them. If a check can crash, it will crash on the interesting input.

## Non-gate mistakes worth knowing

- **`str.format` and character classes.** A regex containing `[({]` breaks every `.format()` call with `ValueError: expected '}' before end of string`. Use concatenation.
- **`\n\n` as a block delimiter.** Parsing `fun X(...)` up to a blank line fails for the last function in a file. Use a delimiter that exists: `(?=\n@|\nfun |\n//|\Z)`.
- **Non-greedy parse into a nested call.** Matching a Compose colour scheme to the first `)\n` cuts inside the scheme, because the body contains `Color(...)`. One palette was measured as a completely different theme, and the resulting wrong table drove a design recommendation for several commits. Slice on a stable marker (`ThemePreference.`) instead.
- **Describing code from its name.** "Material You Light is a soft lavender" was written from the constant's name; read from the palette it is **green** (`0xFF285E2F`). Names in this codebase are not evidence.

## The two-way allowlist pattern

When a component must be declared before the commit that adopts it, list it by name and check **both** directions:

- a component that is dead but **not** listed → fail;
- a component that is listed but **now has a call site** → fail with "ADOPTED, remove from the list".

That way the exemption retires itself, and `components.allowlist-frozen` keeps the set from growing without a deliberate edit. Six entries are signed off (2027-01-02); adding a seventh is a decision, not a side effect.

## What this cost

Roughly: five wrong checks, one wrong design recommendation (palette mapping), one wrong problem statement (C4's raw-Material migration, which `symbol-check.py` proved was already complete), and one long detour on a "dead code" report that would have deleted the splash screen.

The pattern in all of them: **the check under-counted and over-reported.** When a static analysis tells you code is unused, that is a hypothesis, not a finding — prove it against a case you know is alive before acting.
