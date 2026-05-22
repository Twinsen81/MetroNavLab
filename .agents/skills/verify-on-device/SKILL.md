---
name: verify-on-device
description: Visually verify the MetroNavLab app on a connected device or emulator using mobile-mcp. Drives the UI, captures screenshots, and reports what was observed.
allowed-tools: Bash, Read, Grep, Glob, mcp__mobile-mcp__*
user-invocable: true
---

<!-- Capture screenshots via ${CLAUDE_SKILL_DIR}/scripts/screenshot.sh (downscales to ≤1600px). Never use mobile_save_screenshot for persistent evidence — raw screencap PNGs are 1080x2424+ and break the 2000px multi-image API limit. -->


# Verify on Device

Build, install, launch, and then **interact with** the MetroNavLab app via mobile-mcp to confirm a feature or flow works end-to-end on a real device or emulator. The build/install/launch part defers to `/run`; this skill's value is the on-device interaction loop afterward.

## When to use

Use when the task is "check that X works in the app" — i.e. the agent should drive the UI like a user, not just compile and trust the type checker. Examples: visually verify a new screen renders, confirm a deep link lands on the right entry, reproduce a bug interactively, capture before/after screenshots for a PR.

Do not use for unit tests (`/unit-testing`) or E2E test suites (`/e2e-tests`).

## Prerequisites

This skill depends on the `mobile-mcp` MCP server for on-device interaction. Step 1 below runs `scripts/preflight.sh` which verifies the server is registered and connected; if it isn't, register it:

```bash
claude mcp add mobile-mcp -- npx -y @mobilenext/mobile-mcp@latest
```

See the [mobile-mcp upstream README](https://github.com/mobile-next/mobile-mcp) for alternatives. After registering, restart the Claude Code session so the tools are loaded.

## Companion skills (delegate, don't reinvent)

| Need | Skill |
|---|---|
| Boot or create an emulator | `/avd` |
| Build + install + launch + crash detection | `/run` |

Lean on these instead of inlining gradle, adb-install, or screenshot logic in this skill. If one of them is missing a capability you need, fix it there.

## Critical rules

### Always restart the app to a known state

Do not try to recover from whatever screen the device happens to be on. `/run` builds, installs, and `am start`s — but it does **not** `am force-stop` first, so a stale task can still be resumed. After `/run` returns, force-stop and relaunch yourself to guarantee a cold start:

```bash
adb -s <device_serial> shell am force-stop com.evartem.metronavlab.debug
adb -s <device_serial> shell am start -n com.evartem.metronavlab.debug/com.evartem.metronavlab.MainActivity
```

Do not use `mobile_launch_app` — the default launcher intent is not guaranteed to resolve to `MainActivity`.

### Never estimate tap coordinates from a raw screenshot

Screenshots are scaled down from device resolution (a 1080x2400 device produces a ~480x1065 PNG). Coordinates eyeballed from a screenshot are systematically wrong. The correct workflow:

1. Call `mobile_list_elements_on_screen` — returns elements with **device-pixel** bounding rects.
2. Compute the tap target as the **center** of the rect: `tap_x = x + width/2`, `tap_y = y + height/2`.
3. Call `mobile_click_on_screen_at_coordinates` with those coordinates.
4. Capture via `${CLAUDE_SKILL_DIR}/scripts/screenshot.sh` AFTER the tap to visually confirm.

Use screenshots for **verification only**, never for deriving coordinates.

### Screenshots must be downscaled to ≤2000px

Anthropic's API rejects any image >2000px on either dimension in multi-image conversations with `An image in the conversation exceeds the dimension limit for many-image requests`. Raw `adb screencap` and `mobile_save_screenshot` produce ~1080x2424 PNGs on modern phones — over the limit. Once the limit trips, the session is unrecoverable; you cannot retroactively shrink images already in context.

**Rule:** never use `mobile_save_screenshot` or `mobile_take_screenshot` for anything the agent might read back, and never `adb pull` a raw screencap straight into the workspace. Both produce PNGs whose long edge can exceed 2000px on modern phones — even "single-shot sanity checks" are unsafe because they go into the conversation context and trip the limit for any future multi-image turn. Always use the helper:

```bash
${CLAUDE_SKILL_DIR}/scripts/screenshot.sh <device_serial> <output_path>
```

It captures, pulls, resamples to a 1600px long edge, and only writes the final path on success — if no downscaler is available it exits non-zero rather than leaving an oversized image behind.

### Disable animations before interacting

Animations make element detection flaky mid-transition. Capture the current values so they can be restored in step 7, then zero them out:

```bash
prev_anim=$(adb -s <device_serial> shell settings get global animator_duration_scale | tr -d '\r')
prev_trans=$(adb -s <device_serial> shell settings get global transition_animation_scale | tr -d '\r')
prev_win=$(adb -s <device_serial> shell settings get global window_animation_scale | tr -d '\r')
adb -s <device_serial> shell settings put global animator_duration_scale 0
adb -s <device_serial> shell settings put global transition_animation_scale 0
adb -s <device_serial> shell settings put global window_animation_scale 0
```

On emulators these reset at next boot; on physical devices the change persists, so restoring them at the end of the session matters.

## Steps

### 1. Preflight

Run `${CLAUDE_SKILL_DIR}/scripts/preflight.sh`. It verifies the `mobile-mcp` MCP server is both registered and connected. On non-zero exit, **stop the skill**, surface the message verbatim to the user, and do not attempt any `mobile_*` call or `/run` — the build/install work is wasted if the on-device driver isn't available.

The script can only confirm the server is registered globally — it cannot detect a session whose tool catalog is stale (server added after this session started). Cross-check by confirming `mcp__mobile-mcp__mobile_list_available_devices` is in your current tool catalog. If it isn't, the user must restart Claude Code before this skill can proceed; tell them and stop.

### 2. Build + install + launch via `/run`

Invoke `/run` (or `/run --filter <model>` if multiple devices are connected and you need to scope it). `/run` resolves the device itself — do **not** pre-check devices with `mobile_list_available_devices`, since `/run`'s contract is to handle its own device resolution.

Read the device serial from `/run`'s stdout (`DEVICE=<serial>` line) and reuse that value for every `adb -s …` and mobile-mcp call below. If `/run` reports a crash, stop and surface that to the user before continuing — there is nothing to verify on a crashed app.

### 3. Force-stop + relaunch, then disable animations

`/run`'s `am start` can resume a stale task. Force-stop and relaunch so the run begins from `MainActivity`:

```bash
adb -s <device_serial> shell am force-stop com.evartem.metronavlab.debug
adb -s <device_serial> shell am start -n com.evartem.metronavlab.debug/com.evartem.metronavlab.MainActivity
```

Then capture the current animation scales and zero them out (restored in step 6):

```bash
prev_anim=$(adb -s <device_serial> shell settings get global animator_duration_scale | tr -d '\r')
prev_trans=$(adb -s <device_serial> shell settings get global transition_animation_scale | tr -d '\r')
prev_win=$(adb -s <device_serial> shell settings get global window_animation_scale | tr -d '\r')
adb -s <device_serial> shell settings put global animator_duration_scale 0
adb -s <device_serial> shell settings put global transition_animation_scale 0
adb -s <device_serial> shell settings put global window_animation_scale 0
```

### 4. Drain unexpected dialogs

Call `mobile_list_elements_on_screen` once the app is in the foreground. If a blocking dialog/overlay is present, dismiss it before proceeding. Common categories on Android:

| Dialog | Detect by | Dismiss with |
|---|---|---|
| Android permission prompt | Elements from `com.android.permissioncontroller` (AOSP) or the OEM-equivalent permission package — Samsung/Xiaomi/HMD override this; cross-check with `adb -s <device_serial> shell dumpsys window mCurrentFocus`. Text "Allow" / "Don't allow". | Tap the appropriate button (default to "Allow" for verification flows). |
| App-rating / what's-new | Buttons "Later", "Not now", "Close", or close-icon `contentDescription` | Tap the dismissal button. |
| Snackbar (transient) | Element near screen bottom, small text, no buttons | Wait 3–4s; do not tap. May briefly cover bottom nav. |
| Generic AlertDialog | `android:id/alertTitle` + buttons | Tap the cancel/negative button if dismissal is the intent; otherwise the affirmative. |

If you don't recognize the dialog: prefer the visible dismiss/close/cancel button; fall back to `mobile_press_button BACK`; last resort, take a screenshot and ask the user.

### 5. Navigate and verify

For each step of the flow the user asked you to verify:

1. Call `mobile_list_elements_on_screen` to find the target element. Match by `identifier`/resource-id first (stable across builds), then `contentDescription`, then visible `text`. Compose surfaces test tags as resource IDs when `testTagsAsResourceId` is enabled.
2. Tap at the center of its bounding rect (see Critical Rules).
3. Wait for the screen to stabilize (see "Waiting for screen transitions" below).
4. Verify you landed where expected by inspecting the next element list.
5. Capture a downscaled screenshot via `${CLAUDE_SKILL_DIR}/scripts/screenshot.sh <device_serial> <output_path>` at meaningful waypoints for evidence — not after every tap.

If the expected element isn't in the list, try scrolling before concluding it's missing (see "Finding off-screen elements" below).

### 6. Restore animation scales

Before reporting, write the captured values back so physical devices aren't left with animations permanently off:

```bash
adb -s <device_serial> shell settings put global animator_duration_scale "$prev_anim"
adb -s <device_serial> shell settings put global transition_animation_scale "$prev_trans"
adb -s <device_serial> shell settings put global window_animation_scale "$prev_win"
```

### 7. Report

Summarize what was verified, link to the saved screenshots, and flag anything unexpected (wrong screen, missing element, visual regression, crash). Include the device serial and APK path from step 2 so the user can reproduce.

## Waiting for screen transitions

After every tap, BACK press, launch, or swipe, the UI may be animating or loading. Without the `android` agent CLI, the protocol is:

1. Call `mobile_list_elements_on_screen` after the action.
2. If the expected target isn't present, call it again. Each round-trip is ~1–2s of implicit delay.
3. Repeat up to 5 times.
4. If the layout is identical three calls in a row and the target is still missing, the screen is stable and the element is genuinely absent — try scrolling or rethink the path.
5. If still nothing after retries, take a screenshot and report.

**Loading indicators to keep waiting for:** shimmer/skeleton views, `ProgressBar`, `CircularProgressIndicator`. **Not** loading: empty-state placeholders ("No entries yet" etc.) — the screen has loaded.

### Rough timing budget

| Action | Max attempts |
|---|---|
| App launch to first usable screen | 5 |
| Tab / bottom-nav switch | 3 |
| Open a detail screen | 4 |
| Pull-to-refresh / network reload | 8 |
| Dialog appearance | 3 |
| Soft keyboard appearance | 2 |

## Text input workflow

`mobile_type_keys` types into whatever has focus — if nothing has focus, the keystrokes go nowhere. Sequence:

1. Find the input via `mobile_list_elements_on_screen` (look for `EditText`, `TextField`, hint text, or a known test tag).
2. Tap its center to give it focus; the soft keyboard appears.
3. Re-list elements to confirm focus is on the field.
4. Call `mobile_type_keys` with `submit: false` unless you want to press Enter.
5. Dismiss the keyboard with `mobile_press_button BACK` if it covers the next thing you need. The first BACK only dismisses the keyboard; a second BACK navigates back. Plan accordingly.

## Finding off-screen elements

`mobile_list_elements_on_screen` only reports what's currently rendered. If the target should exist but isn't listed:

1. `mobile_swipe_on_screen` with direction `up` from the screen's center (swipe up = scroll content down).
2. Re-list. New elements should appear at the bottom; previously-top elements drop off.
3. Repeat up to ~10 times. If the same elements keep appearing with no new ones, you've reached the end of the list.
4. To scroll a specific inner container, use that container's center coordinates as the swipe origin.

## Screen recording (optional)

For PR evidence or bug repros, record via adb. Android caps a single recording at 180 seconds.

```bash
adb -s <device_serial> shell "screenrecord --size 720x1280 /sdcard/_agent_rec.mp4" &
# ... drive the app via mobile-mcp ...
adb -s <device_serial> shell "pkill -SIGINT screenrecord"
sleep 2
adb -s <device_serial> pull /sdcard/_agent_rec.mp4 ./verification_recording.mp4
adb -s <device_serial> shell rm /sdcard/_agent_rec.mp4
```

Always stop with `SIGINT` (`pkill -SIGINT` or `pkill -2`) — `pkill -l` lists signal names, it does **not** send one, and `SIGKILL` leaves the MP4 unfinalized and unplayable. For flows longer than 3 minutes, chain segments with `--time-limit 180`.

## Fresh install vs upgrade

MetroNavLab has no login flow, so a fresh install (or `pm clear`) lands directly on the main screen — the same place an upgrade-in-place lands. No special handling is needed either way.

## Diagnostic ADB commands

Reach for these when mobile-mcp isn't telling you enough:

| Command | Purpose |
|---|---|
| `adb -s <device_serial> shell dumpsys activity top \| head -20` | Identify the current foreground Activity/Fragment |
| `adb -s <device_serial> shell dumpsys window \| grep mCurrentFocus` | Current window/dialog in focus |
| `adb -s <device_serial> logcat -d '*:E' \| tail -50` | Recent error logs (quote `'*:E'` — zsh treats `*:E` as a glob) |
| `adb -s <device_serial> logcat -d -s AndroidRuntime:E \| tail -50` | Fatal crashes only |
| `adb -s <device_serial> shell am force-stop com.evartem.metronavlab.debug` | Force-stop the app |
| `adb -s <device_serial> shell pm clear com.evartem.metronavlab.debug` | Clear app data |

## Available mobile-mcp tools

### Device
| Tool | Use for |
|---|---|
| `mobile_list_available_devices` | Sanity check only — `/run` does its own resolution; do not gate on this. |
| `mobile_get_screen_size` | Sanity-check coordinate space |
| `mobile_get_orientation` / `mobile_set_orientation` | Portrait/landscape toggles |

### App lifecycle
| Tool | Use for |
|---|---|
| `mobile_list_apps` | Confirm the debug build is installed |
| `mobile_install_app` / `mobile_uninstall_app` | Only if not using `/run` |
| `mobile_terminate_app` | Force-stop |
| `mobile_launch_app` | Avoid — use the explicit `am start` form for MainActivity |

### Interaction
| Tool | Use for |
|---|---|
| `mobile_list_elements_on_screen` | **Primary tool.** Source of truth for coordinates. |
| `mobile_click_on_screen_at_coordinates` | Tap (device-pixel coords only) |
| `mobile_double_tap_on_screen` | Double-tap gestures |
| `mobile_long_press_on_screen_at_coordinates` | Long-press menus |
| `mobile_swipe_on_screen` | Scroll / page swipe |
| `mobile_type_keys` | Type into focused field |
| `mobile_press_button` | BACK, HOME, ENTER, volume |
| `mobile_open_url` | Deep link smoke test |

### Screenshots
| Tool | Use for |
|---|---|
| `${CLAUDE_SKILL_DIR}/scripts/screenshot.sh` | **Only safe option.** Capture + auto-downscale to ≤1600px. |
| `mobile_take_screenshot` | **Avoid.** Returns raw screencap inline; can exceed the 2000px API limit and kill the session. |
| `mobile_save_screenshot` | **Avoid.** Saves raw 1080x2424+ PNGs that break the multi-image API limit when read back. |

## Error recovery

| Symptom | Likely cause / fix |
|---|---|
| `mcp__mobile-mcp__*` tools unavailable | mobile-mcp not registered or not connected. The step 1 preflight should catch this — if it didn't, re-run `${CLAUDE_SKILL_DIR}/scripts/preflight.sh` and follow its output. |
| `mobile_list_available_devices` empty | Run `adb devices`; if empty, start an emulator with `/avd start`. |
| App not in foreground after `/run` | `/run` reports `CRASH_DETECTED=true` separately — check its output first. Otherwise an unexpected dialog may have stolen focus; re-run step 4. |
| Tap appears to land on the wrong element | You used screenshot coordinates instead of element coordinates. Always go via `mobile_list_elements_on_screen`. |
| Element keeps not appearing | Either still loading (re-poll), off-screen (scroll), or genuinely absent (rethink path). Don't loop forever — 5 polls is the budget. |
| `mobile_type_keys` typed nothing or typed into the wrong field | The field wasn't focused. Tap it first, re-list to confirm, then type. |
| Soft keyboard hiding the target | One BACK press to dismiss; do not double-tap BACK unless you also want to navigate back. |
| Recording MP4 unplayable | Stopped with SIGKILL. Use `pkill -SIGINT screenrecord` and wait 2s before pulling. |
| Animations still off after run | You skipped step 6. Restore with `settings put global …_scale 1` for animator/transition/window. |
