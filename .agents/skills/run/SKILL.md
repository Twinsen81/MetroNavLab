---
name: run
description: "Build, install, and launch the debug app on a connected device or emulator."
allowed-tools: Bash, Read
---

# Build, Install, Launch

Builds the debug APK, installs it on a connected device or emulator, and launches the app. Includes crash detection with automatic recovery.

## Invocations

| Command | Behavior |
|---------|----------|
| `/run` | Auto-detect device, build debug, install, launch |
| `/run --device <serial>` | Use specific device |
| `/run --filter pixel` | Fuzzy-match device by model/product (e.g., "pixel", "sam") |
| `/run --emulator phone` | Boot a phone emulator, build, install, launch |
| `/run --emulator tablet` | Boot a tablet emulator, build, install, launch |
| `/run --emulator phone android9` | Boot an API 28 phone emulator (resolves Android version) |
| `/run --emulator phone api33` | Boot an API 33 phone emulator |
| `/run --force` | Force rebuild (ignore APK cache) |
| `/run --skip-launch` | Build + install only |
| `/run --clear` | Clear app data before launch |
| `/run list` | Show all devices and AVDs in a formatted table |

Flags can be combined: `/run --emulator phone --force --clear`

## Steps

1. Parse the user's command for flags
2. Map natural-language invocations to flags:
   - `/run list` or `/run list devices` → run `.agents/scripts/list_devices.sh --list` and display the table
   - `/run emu` or `/run emulator` → `--emulator phone`
   - `/run tablet` → `--emulator tablet`
   - `/run pixel` → `--filter pixel`
   - `/run android9`, `/run Android 9` → resolve via `.agents/scripts/resolve_api_level.sh` → `--emulator phone --api-level 28`
   - `/run emu api33` → `--emulator phone --api-level 33`
   - `/run tablet android14` → `--emulator tablet --api-level 34`
   When the user specifies an Android version or API level, resolve it to a numeric API level using `resolve_api_level.sh` and pass `--api-level <N>`. If no emulator type is specified, default to `phone`.
3. Tell the user what's about to happen (e.g., "Building and deploying to Pixel 6...")
4. Run the script with `run_in_background: true`:
   ```bash
   .agents/skills/run/scripts/run.sh [args]
   ```
5. Report result: device used, whether build ran or was skipped, launch status, crash detection result
6. If an emulator was used, explicitly tell the user whether it was started for this run or reused, and that it remains running
7. If `STARTED_BY_SCRIPT=true`, tell the user they can stop it with:
   ```bash
   .agents/scripts/stop_managed_emulator.sh
   ```

## Device Selection

Do NOT check devices before running. Run the script immediately.
If it fails with "Multiple devices connected", list devices and ask the user to pick one.
Remember the serial for subsequent invocations.

### Fallback: agent-level inference on script failure

The scripts (`resolve_device.sh`, `ensure_emulator.sh`, `list_devices.sh`) use exact or simple fuzzy matching, which can miss what the user actually means. **If a script fails to find a device, do not immediately give up.** Instead:

1. Run `.agents/scripts/list_devices.sh` to get the structured device list (serial, family, model, characteristics)
2. **Reason about the user's intent** against the output:
   - "google's phone" → likely a Pixel device (model contains `Pixel`)
   - "samsung" → model contains `samsung` or `SM-`
   - "the big one" → probably a tablet or the device with the larger screen
   - "api 34" → AVD name contains `34`
3. If you can confidently identify the target, pass `--device <serial>` explicitly and retry
4. If ambiguous, list the candidates and ask the user to pick

The scripts are helpers, not gatekeepers — use your judgment to bridge the gap between natural language and device identifiers.

## Crash Detection

After launching the app, the script waits 3 seconds by default (override with `CRASH_CHECK_DELAY_SECONDS=<n>`) and checks if the app is in the foreground via `dumpsys activity activities`. If the app is not in the foreground, it reads logcat and only reports a crash when it finds actual crash evidence:

**Downgrade crash** (`CRASH_REASON=downgrade`, exit 0): Auto-recovers by clearing data and relaunching. Report to the user that a downgrade was detected and data was cleared.

**Other crash** (`CRASH_REASON=unknown`, exit 2): Does NOT auto-clear. Show the crash logs to the user and ask:
- Whether they want to clear data and reinstall (might indicate a missing migration)
- Or investigate the crash first (NPE, missing migration, etc.)

**No crash evidence found** (`CRASH_DETECTED=false`, exit 0): The app left the foreground, but there was no fatal/AndroidRuntime evidence in logcat. Do not treat this as a crash automatically.

This distinction matters — a random NPE shouldn't silently clear the user's app state, and a permission/auth flow shouldn't be misreported as a crash.

**Recovery failed** (exit 1): App didn't come back even after clearing. Inform the user.

## Script Output

The script emits structured KEY=VALUE lines on stdout:
- `DEVICE=<serial>`
- `EMULATOR_USED=true|false`
- `EMULATOR_REUSED=true|false`
- `STARTED_BY_SCRIPT=true|false`
- `MANAGED_EMULATOR=true|false`
- `AVD_NAME=<name>`
- `APP_APK=<path>`
- `LAUNCHED=true|false`
- `CRASH_DETECTED=true|false`
- `CRASH_REASON=none|downgrade|unknown`
- `RECOVERY=success|failed|not_needed|awaiting_user`
- `CRASH_LOGS<<__CRASH_LOGS_END__ ... __CRASH_LOGS_END__` (multi-line, only if crash detected)
