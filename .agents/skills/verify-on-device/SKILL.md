---
name: verify-on-device
description: Visually verify the MetroNavLab app on a connected device or emulator using adb + ui.py. Drives the UI, captures screenshots, and reports what was observed.
allowed-tools: Bash, Read, Grep, Glob
user-invocable: true
---

<!-- Capture screenshots via ${CLAUDE_SKILL_DIR}/scripts/screenshot.sh (downscales to ≤1600px). Raw `adb screencap` PNGs are 1080x2424+ and break the 2000px multi-image API limit. -->


# Verify on Device

Build, install, launch, and then **interact with** the MetroNavLab app via `adb` + `scripts/ui.py` to confirm a feature or flow works end-to-end on a real device or emulator. The build/install/launch part defers to `/run`; this skill's value is the on-device interaction loop afterward.

## When to use

Use when the task is "check that X works in the app" — i.e. the agent should drive the UI like a user, not just compile and trust the type checker. Examples: visually verify a new screen renders, confirm navigation lands on the right destination, reproduce a bug interactively, capture before/after screenshots for a PR.

Do not use for unit tests or instrumented/E2E suites — this skill drives the UI by hand for visual confirmation, not automated regression.

## Prerequisites

Requires `adb` on `PATH` and a connected Android device. If `adb devices` is empty, boot or create an emulator with `/avd`. Everything else (element listing, taps, swipes, screenshots, recording) is implemented in `scripts/ui.py` + `scripts/screenshot.sh` — no MCP servers or external tools needed.

## Companion skills (delegate, don't reinvent)

| Need | Skill |
|---|---|
| Boot or create an emulator | `/avd` |
| Build + install + launch + crash detection | `/run` |

Lean on these instead of inlining gradle, adb-install, or screenshot logic in this skill. If one of them is missing a capability you need, fix it there.

## The app, in one screen

MetroNavLab is a small Pokédex-style experiment app — single Activity, Jetpack Navigation 3, no login, no runtime permissions. The whole surface is **8 screens**:

- **4 bottom-nav tabs** (each owns its own back stack): **Pokédex** (the cold-start start route), **Moves**, **Types**, **Search**.
- **4 detail / leaf screens**, pushed on top of a tab and rendered **without** the bottom nav: Pokémon detail, Move detail, Type detail, Evolution chain.

Navigation: tapping a bottom-nav tab calls `switchTab`; tapping a list item pushes a detail (`goTo`); BACK pops within the current tab's stack. There is **no global nav-map file** — the surface is small enough that one `ui.py summary` after launch shows you everything you need. (If the app grows, suggest adding one in the report's improvements section.)

## Critical rules

### One `act` per verification task — compose upfront, run once

**The whole flow goes into a single `act` script that you write BEFORE running anything.** This is a hard rule, not a default. Multiple short `act` calls with `summary` between them is the failure mode.

- **No mid-flight `summary`** "to see what's there before the next step." Put the next step's `expect` / `wait-for` at the top of the same script. `act` already aborts on the first failed line and reports which line broke; fragmenting buys you nothing and costs 1–2 s per split.
- **`summary` is allowed in exactly two places:** (a) once after launch to read the initial state and identify any blocking dialog (step 3); (b) after an `act` failed, to diagnose why before composing the fix.
- **Compose the whole script first.** Writing the entire flow upfront surfaces bad assumptions before you start.
- **Recovery from a failed `act`:** read the `failed_line` + `reason`, run ONE `summary` to confirm the actual state, then write the corrected full continuation as ONE new `act`. Do not loop into incremental `tap` + `summary` + `tap` mode.

The example in Step 4 shows the *shape* (gating pattern, comments, structure), not a template most tasks will match. Your task's script will be different — but it's still ONE script.

### Discover on the device, don't read source to plan

There is no nav-map and the app sets **no `testTag`s** (see "Where `tap-by-id` works" below), so the source of truth for on-screen labels is the device, not the Kotlin. The failure mode is opening `PokedexListScreen.kt` / `…ViewModel.kt` / `strings.xml` to hunt for a button's exact text, chasing questions raised by the first file, and burning tokens before the first `act` runs.

**Allowed discovery before the first `act`:** one `ui.py summary` after launch (step 3) to read the screen you're actually on. That's it.

**Disallowed:** reading `.kt` / Compose source to find a label / title / row text, or broad `Grep --type=kt` on the app. If a label is unknown for a screen you haven't reached yet, **guess and run** — `act` aborts fast on the first failed line, and a one-line `summary` recovery surfaces the real label. One failed `act` + one-line recovery is cheaper than reading source.

Source reading is reserved for **explaining** an unexpected result in the final report (e.g. why a screen rendered empty) — never for pre-planning labels.

### Prefer dump over screenshot

**Default to `ui.py summary` / `find` for "what's on screen". Screenshot only as a final-gate visual confirmation.**

A screenshot is multi-MB of image bytes flowing through the context window; the dump is ~30 short lines of text. After a tap or `type`, **read the dump to verify** the next element appeared / the text landed. Reserve screenshots for the end-of-flow report or for cases the dump can't answer (icon-only screens, image-rendering/visual regressions — e.g. confirming a Pokémon sprite loaded via Coil).

**Even when you do screenshot, don't `Read` it into context unless the dump can't answer the question.** Title/row assertions, "did the detail open", toggle state — all settled by the dump's text. Save the screenshot as an artifact and link it by path; only `Read` the PNG when you genuinely need pixel inspection.

**Corollary: verify "the screen loaded" before interacting.** Gate on a stable element from the target screen (a title, a list row, a tab) via `wait-for` / `expect` before tapping or typing into it — otherwise the action can fire mid-transition and miss. Don't use `sleep N` as a substitute; `wait-for` is precise.

### Always restart the app to a known state

Do not try to recover from whatever screen the device happens to be on. `/run` builds, installs, and `am start`s — but it does **not** `am force-stop` first, so a stale task can still be resumed, and `/run` reports no launch-kind signal to tell cold from resumed. So always force-stop and relaunch yourself to guarantee a cold start from the Pokédex tab:

```bash
adb -s <device_serial> shell am force-stop com.evartem.metronavlab.debug
adb -s <device_serial> shell am start -n com.evartem.metronavlab.debug/com.evartem.metronavlab.MainActivity
```

Use the explicit `am start -n .../MainActivity` form; the default launcher intent isn't guaranteed to resolve to `MainActivity`.

### Never estimate tap coordinates from a raw screenshot

Screenshots are scaled down from device resolution (a 1080x2400 device produces a ~480x1065 PNG). Coordinates eyeballed from a screenshot are systematically wrong. The correct workflow:

1. Run `ui.py <serial> summary` (or `ui.py <serial> find <query>`) — returns elements with **device-pixel** bounding rects and pre-computed centers.
2. Tap by identifier where possible: `ui.py <serial> tap-by-text|tap-by-desc <value>`. For labelless icons, plug the center into `ui.py <serial> tap-by-coords "x,y"`.
3. Verify the tap landed via `wait-for` / `expect` — not by screenshot.

Use screenshots for **end-of-flow visual confirmation only**, never for deriving coordinates.

### Screenshots must be downscaled to ≤2000px

Anthropic's API rejects any image >2000px on either dimension in multi-image conversations with `An image in the conversation exceeds the dimension limit for many-image requests`. Raw `adb screencap -p` produces ~1080x2424 PNGs on modern phones — over the limit. Once the limit trips, the session is unrecoverable; you cannot retroactively shrink images already in context.

**Rule:** never `adb pull` a raw screencap straight into the workspace — even a "single-shot sanity check" goes into the conversation context and trips the limit for any future multi-image turn. Always use the helper:

```bash
${CLAUDE_SKILL_DIR}/scripts/screenshot.sh <device_serial> <output_path>
```

It captures, pulls, resamples to a 1600px long edge, and only writes the final path on success — if no downscaler is available it exits non-zero rather than leaving an oversized image behind.

### Disable animations before interacting

Step 2 sets `animator_duration_scale`, `transition_animation_scale`, and `window_animation_scale` to `0`. Step 5 restores them to `1` (Android default) before the report. The change persists across reboots on physical devices, so the restore step is what keeps the device usable afterward — don't skip step 5.

**Limitation worth knowing:** these scales only affect the standard Animator framework (View transitions, `ValueAnimator`, most Compose `animateXxxAsState`). **Infinite Compose animations** (`rememberInfiniteTransition`, `infiniteRepeatable` — shimmer/skeleton loaders while a list loads) keep running regardless. If `uiautomator dump` fails with "could not get idle state", that's why; see the error-recovery table.

## Steps

### 1. Build + install + launch via `/run`

Invoke `/run` (or `/run --filter <model>` / `/run --device <serial>` if multiple devices are connected and you need to scope it). `/run` resolves the device itself — do **not** pre-check devices first.

Read the device serial from `/run`'s `DEVICE=<serial>` output line and reuse that value for every `adb -s …` and `ui.py <serial>` call below. If `/run` reports `CRASH_DETECTED=true`, stop and surface that to the user — there's nothing to verify on a crashed app.

### 2. Force-stop + relaunch, then disable animations

`/run`'s `am start` can resume a stale task and gives no cold/resume signal, so always reset to a known cold state, then briefly poll for the activity to resume before listing elements:

```bash
adb -s <device_serial> shell am force-stop com.evartem.metronavlab.debug
adb -s <device_serial> shell am start -n com.evartem.metronavlab.debug/com.evartem.metronavlab.MainActivity
for i in 1 2 3 4 5 6 7 8 9 10; do
  # `ResumedActivity` matches both the older `mResumedActivity:` and the newer
  # `topResumedActivity=` dumpsys formats (API 34+ dropped the `m` prefix).
  adb -s <device_serial> shell dumpsys activity activities | grep -q 'ResumedActivity.*MainActivity' && break
  sleep 0.5
done
```

Then disable animations (restored in step 5; the change persists across reboots on physical devices):

```bash
adb -s <device_serial> shell settings put global animator_duration_scale 0
adb -s <device_serial> shell settings put global transition_animation_scale 0
adb -s <device_serial> shell settings put global window_animation_scale 0
```

This does NOT stop infinite Compose animations (a shimmer/skeleton loader while the Pokédex list fetches) — if `uiautomator dump` later fails with "could not get idle state", that's why. The error-recovery table covers the workaround.

### 3. Drain unexpected dialogs

Run `ui.py <device_serial> summary` once the app is in the foreground. MetroNavLab itself shows no permission prompts or dialogs (no login, no runtime permissions), so usually there's nothing to drain — but a system/OEM dialog can still steal focus. If a blocking overlay is present, dismiss it before proceeding:

| Dialog | Detect by | Dismiss with |
|---|---|---|
| Android permission prompt | Elements from `com.android.permissioncontroller` (or OEM-equivalent); text "Allow" / "Don't allow". Cross-check with `adb -s <device_serial> shell dumpsys window mCurrentFocus`. | Tap the appropriate button (default "Allow" for verification flows). |
| System/OEM dialog ("System UI isn't responding", Play services update) | Foreground package isn't `com.evartem.metronavlab.debug` | Tap the dismiss/close/wait button; fall back to `ui.py <device_serial> press BACK`. |
| Snackbar (transient) | Element near screen bottom, small text, no buttons | Wait 3–4 s; do not tap. |

If you don't recognize the dialog: prefer the visible dismiss/close/cancel button; fall back to `press BACK`; last resort, screenshot and ask the user.

### 4. Navigate and verify

**`ui.py` wraps every primitive the skill needs:** taps, type, key events, swipes, screenshots, screen-recording, plus a multi-step DSL (`act`) that lets a whole flow run in a single shell call. One Python script over `adb`; no MCP servers.

Per the "One `act` per verification task" rule: write the whole flow as a single `act`, then run it. The example below shows the shape — gating pattern, structure, comments — but your task will have different steps.

```bash
cat <<'EOF' | python3 ${CLAUDE_SKILL_DIR}/scripts/ui.py <device_serial> act --script -
# Canonical end-to-end: open a detail, verify it rendered, go back, switch tab.
# Labels here are ILLUSTRATIVE — your run's real labels come from `ui.py summary`.

# --- Cold start lands on the Pokédex list; open the first entry ---
tap-by-text "Bulbasaur"
wait-for "Base stats"               # gate on a stable detail-screen element before asserting
screenshot ./pokedex-detail.png     # evidence at a meaningful waypoint

# --- Back pops within the Pokédex tab's stack, returning to the list ---
back
wait-for "Bulbasaur"                # confirms we're back on the list

# --- Switch tabs via the bottom nav (a tap, NOT BACK) ---
tap-by-text "Moves"                 # bottom-nav tab label
wait-for "Tackle"                   # a Moves-list row confirms the tab switched
EOF
```

**Three things baked into that example, all load-bearing:**

1. **Gate on a screen-loaded element before asserting.** `wait-for "Base stats"` confirms the detail screen rendered before the screenshot. Without the gate, the next line can fire mid-transition.
2. **`back` pops within the current tab's stack** (it maps to `Navigator.goBack`), so from a detail it returns to that tab's list — it does **not** leave the app or switch tabs.
3. **Switching tabs is a tap on the tab, never BACK.** Each tab keeps its own back stack; you move between Pokédex / Moves / Types / Search by tapping the bottom-nav item.

The script is a line-based DSL — one command per line, `#` for comments, arguments shlex-split (quote multi-word strings). Commands: `tap` / `tap-by-{text,desc,id,coords}` / `type` / `clear-and-type <query> <new>` / `key` / `keys K1 K2 ...` / `paste` / `paste-newline` / `back` / `enter` / `expect <q>` / `wait-for <q>` / `sleep <s>` / `screenshot <path>` / `swipe up|down|left|right [distance]` / `scroll-to <q>` / `scroll-to-and-tap <q>` / `long-press x,y [ms]`. Run `ui.py <serial> act --help` for the full reference.

`expect` / `wait-for` poll the dump for an element matching `<q>` in text / desc / id (text-first, then fallback). A failed `expect` aborts the script and reports which line failed. Never `sleep` blindly to wait for a transition.

**Legacy:** `route --spec '[...]'` is the old tap-only chain helper. Kept for backwards compat; prefer `act`.

**Single-hop helpers** (for ad-hoc taps outside a chain):

```bash
ui.py <serial> tap "<query>"          # try text → desc → id; reports which path matched
ui.py <serial> tap-by-text "<text>"   # falls back to desc if no text match
ui.py <serial> tap-by-desc "<desc>"   # falls back to text if no desc match
ui.py <serial> tap-by-coords "540,1200"
```

The `matched_via:` field in the JSON output tells you which path actually matched.

**Read-only / diagnostic:**

```bash
ui.py <serial> summary                 # TOP / CONTENT / BOTTOM, with t:/d:/i: tags per row
ui.py <serial> find <q>                # all matches with bounds (text / desc / id)
ui.py <serial> wait-for <q> [--timeout-s 5]
ui.py <serial> screen                  # "where am I" — activity + TOP + BOTTOM regions
ui.py <serial> dump                    # full raw JSON — only when summary isn't enough
```

Sample `summary` output — each row is prefixed `t:` (text), `d:` (contentDescription), or `i:` (resource-id) so you pick the right `tap-by-*` on the first try:

```
== TOP (2) ==
  t: (540,120)  Pokédex

== CONTENT (3) ==
  t: (270,400)  Bulbasaur
  t: (270,560)  Ivysaur

== BOTTOM (4) ==
  t: (135,2300)  Pokédex
  t: (405,2300)  Moves
  t: (675,2300)  Types
  t: (945,2300)  Search
```

Toggleable elements (`Switch`, `CheckBox`, `RadioButton`) get a `[ON]` / `[OFF]` suffix from the `checked` attribute — verify toggle state from the dump, never by screenshot. When the soft keyboard is up, `summary` prints an `== IME UP ==` banner and suffixes `(behind-IME)` to occluded rows; `back` to dismiss the IME before tapping one.

**Order of preference per hop:**

1. `tap-by-text` with the visible label — primary path here, since the app has no testTags.
2. `tap-by-desc` for icons that have a `contentDescription`.
3. `tap-by-coords` for labelless icons with no text/desc (read the center from `summary`).

After each hop, gate with `expect` / `wait-for` — never blind-`sleep`. Capture a screenshot only at a final-gate verification or for the report, not after every tap.

#### Where `tap-by-id` works — and where it doesn't

`tap-by-id` matches a Compose `testTag` only when the screen enables `Modifier.semantics { testTagsAsResourceId = true }`. **MetroNavLab sets neither `testTag`s nor `testTagsAsResourceId` anywhere today**, so `tap-by-id` will not match — rely on `tap-by-text` / `tap-by-desc`. If a screen would benefit from stable, locale-free taps, the right fix is to add `testTag`s plus the semantics flag at that screen's root composable (scoped, low risk). Flag this in the post-run improvements list (step 6).

### 5. Restore animation scales

Always restore to `1` before reporting — the changes from step 2 persist across reboots on physical devices, so leaving them at 0 means the device has no animations until the user notices.

```bash
adb -s <device_serial> shell settings put global animator_duration_scale 1
adb -s <device_serial> shell settings put global transition_animation_scale 1
adb -s <device_serial> shell settings put global window_animation_scale 1
```

### 6. Report

Summarize what was verified, link to the saved screenshots, and flag anything unexpected (wrong screen, missing element, visual regression, crash). Include the device serial and APK path from step 1 so the user can reproduce.

#### Always end with: **Improvements that would speed up the next run**

This section is mandatory. List every friction point you hit and propose a concrete fix for each — the point is to compound: every run leaves the skill, the scripts, or the app in better shape for the next run.

Sort by impact. For each item, name **what** (file or surface) and **why** (the specific friction, in seconds or steps). Categorize by where the fix lives:

- **Skill (`SKILL.md`)** — guidance, recipes. Lowest risk; draft the change inline.
- **`ui.py` / `screenshot.sh`** — missing primitive, dump filter. Medium risk; smoke-test before claiming done.
- **App code (Compose screen)** — missing `testTag` / `contentDescription`, or a label that's a `Text` without a click handler when the row IS clickable. Higher risk; suggest, do not apply without explicit ask. Prefer narrowly-scoped composable-level edits over root-level Activity changes.

If the run was completely smooth, say so: *"No friction this run — no improvements to suggest."* Don't fabricate work.

## Waiting for screen transitions

After every tap, key event, launch, or swipe, the UI may be animating or loading. The protocol:

1. **Best:** bake the wait into an `act` script with an `expect <target>` line. For ad-hoc taps, run `ui.py <serial> wait-for <target>`.
2. If the target isn't present, retry. Each `uiautomator dump` round-trip is ~1–2 s; `act`'s default `--expect-poll` is 10 attempts (~5 s).
3. If the layout is identical three polls in a row and the target is still missing, the screen is stable and the element is genuinely absent — try scrolling or rethink the path.
4. If still nothing after retries, screenshot and report.

**Loading indicators to keep waiting for:** shimmer/skeleton views, `CircularProgressIndicator` (the lists fetch over Retrofit, so the first frame may be a loader). **Not** loading: empty-state placeholders — the screen has loaded.

### Rough timing budget

| Action | Max attempts |
|---|---|
| App launch to first usable screen | 5 |
| Bottom-nav tab switch | 3 |
| Open a detail screen | 4 |
| List load over network | 8 |
| Dialog appearance | 3 |
| Soft keyboard appearance | 2 |

## Text input workflow

The only text input in the app is the **Search** screen's query field. `adb shell input text` types into whatever has focus — if nothing has focus, the keystrokes go nowhere. Sequence:

1. Switch to the Search tab and **gate on the screen loading** (`wait-for` a stable element of the Search screen). Compose `TextField` placeholders don't surface in `uiautomator dump`, so you can't pre-verify the empty field itself — but verifying the surrounding screen loaded prevents the first keystrokes from firing before the field has focus.
2. Tap the field to focus it if it doesn't auto-focus; the soft keyboard appears.
3. `ui.py <serial> type "<text>"`. Add `--submit` to press ENTER after typing.
4. **Verify via dump, not screenshot** — the field's text surfaces in `ui.py summary` / `find "<your text>"`, and result rows appear as elements.
5. **`BACK` is overloaded:** first BACK dismisses the keyboard, second navigates back. After typing, tap the next target directly rather than pressing BACK — focus leaving the field dismisses the keyboard on its own.

**Replacing pre-populated text:** use `clear-and-type "<field locator>" "<new text>"` — it does focus → MOVE_END → DEL ×N → type in one call. Typing into a pre-populated field otherwise appends/inserts mid-text instead of replacing.

Caveats for `type`:
- **IME autocapitalize.** `input text` goes through the active IME, so Gboard can turn sentence-initial `bought` into `Bought`. If exact case matters, switch to a deterministic IME (`adb shell ime set <id>`) or send each char via `keys`.
- **ASCII only.** Spaces are auto-escaped as `%s`; other non-ASCII depends on the IME layout.

## Finding off-screen elements

The Pokédex / Moves / Types lists are long and scrollable. `uiautomator dump` only reports what's currently rendered, so **default to `scroll-to-and-tap` (or `scroll-to`)** instead of hand-rolling a swipe + dump loop:

```bash
ui.py <serial> scroll-to-and-tap <query>   # find + tap; the common case for a list item
ui.py <serial> scroll-to <query>           # find + position only (no tap)
```

Both swipe up by default (revealing items below), retry up to `--max-scrolls 10`, and stop early when two consecutive dumps are identical (`stop_reason: exhausted` — list bottom hit). In an `act` script: `scroll-to "<query>"` / `scroll-to-and-tap "<query>"`. A failed scroll aborts the script and reports `stop_reason` so you can tell "not in this list" from "budget too low".

Reach for a manual `swipe up` + `find` loop only when you need to inspect every intermediate state or scroll in a non-obvious direction.

## Screen recording (optional)

For PR evidence or bug repros, record via `ui.py record-start` / `record-stop`. Android caps a single recording at 180 seconds (`--max-seconds` default).

```bash
python3 ${CLAUDE_SKILL_DIR}/scripts/ui.py <device_serial> record-start ./verification_recording.mp4 --size 720x1280
# ... drive the app via ui.py ...
python3 ${CLAUDE_SKILL_DIR}/scripts/ui.py <device_serial> record-stop
```

`record-start` spawns `screenrecord` on the device and writes a state file under `$XDG_CACHE_HOME/metronavlab-verify-on-device/`. `record-stop` sends `SIGINT` (the only signal that finalizes a playable MP4 — `SIGKILL` corrupts it), pulls the file locally, and cleans up. Only one recording can be active at a time. For flows over 3 minutes, chain `record-start` / `record-stop` segments back-to-back.

## Fresh install vs upgrade

MetroNavLab has no login flow, so a fresh install (or `pm clear`) lands directly on the Pokédex tab — the same place an upgrade-in-place lands. No special handling is needed either way.

## Diagnostic ADB commands

Reach for these when `ui.py` isn't telling you enough:

| Need | Preferred | Raw adb |
|---|---|---|
| "Where am I" snapshot | `ui.py <serial> screen` (activity + TOP + BOTTOM) | — |
| Wait for an element | `ui.py <serial> wait-for <q> [--timeout-s 5]` | — |
| Current focused window | `ui.py <serial> focus` | `adb -s <serial> shell dumpsys window \| grep mCurrentFocus` |
| Foreground Activity | `ui.py <serial> screen` | `adb -s <serial> shell dumpsys activity top \| head -20` |
| Recent error logs | — | `adb -s <serial> logcat -d '*:E' \| tail -50` (quote `'*:E'` — zsh globs it) |
| Fatal crashes only | — | `adb -s <serial> logcat -d -s AndroidRuntime:E \| tail -50` |
| Force-stop app | — | `adb -s <serial> shell am force-stop com.evartem.metronavlab.debug` |
| Clear app data | — | `adb -s <serial> shell pm clear com.evartem.metronavlab.debug` |

## Available on-device primitives

All on-device interaction lives in `${CLAUDE_SKILL_DIR}/scripts/ui.py` — run `python3 ui.py --help` (or `python3 ui.py <serial> <command> --help`) for the full list. Screenshots go through `${CLAUDE_SKILL_DIR}/scripts/screenshot.sh`, which captures + auto-downscales to ≤1600px (the only safe path; raw `adb screencap -p` can exceed the 2000px multi-image API limit).

## Error recovery

| Symptom | Likely cause / fix |
|---|---|
| `adb devices` empty | No device attached. Start an emulator with `/avd start`, or plug in a physical device and accept the USB-debug prompt. |
| App not in foreground after `/run` | `/run` reports `CRASH_DETECTED=true` separately — check its output first. Otherwise a system/OEM dialog may have stolen focus; re-run step 3. |
| Tap appears to land on the wrong element | You used screenshot coordinates instead of element coordinates. Always go via `ui.py find` / `summary` and tap by text / desc — or use the precomputed centers `summary` shows. |
| Element keeps not appearing | Either still loading (re-poll), off-screen (scroll), or genuinely absent (rethink path). Don't loop forever — 5 polls is the budget. |
| `ui.py type` typed nothing or into the wrong field | The field wasn't focused. Tap it first, confirm focus via `ui.py focus`, then type. |
| `ui.py type` mangled the case ("bought" → "Bought") | Active IME autocapitalized. Switch to a deterministic IME with `adb -s <serial> shell ime set <id>`, or send each char via `keys`. |
| Soft keyboard hiding the target | Tap the target directly — focus leaving the field dismisses the keyboard. Avoid `press BACK`, which is overloaded. |
| `act` script failed at step N | Output includes `failed_line` and `reason`. Common cause: an `expect` query that doesn't match (case-insensitive substring) or the previous step opened the wrong screen. Re-run with `--verbose` to stream per-step JSON to stderr. |
| `tap-by-id` never matches | Expected — the app sets no `testTag`s / `testTagsAsResourceId`. Use `tap-by-text` / `tap-by-desc`. |
| Animations still off after run | You skipped step 5. Restore with `adb -s <serial> shell settings put global animator_duration_scale 1` (also `transition_animation_scale` and `window_animation_scale`). |
| `ui.py` raises "uiautomator dump failed: device never reached idle state" | Something on screen is continuously animating — a shimmer/skeleton loader while a list fetches. `animator_duration_scale=0` only quiets the standard Animator framework; infinite Compose animations keep looping. Take a screenshot, identify the offending element, then wait for the load to finish or navigate away before retrying. |
