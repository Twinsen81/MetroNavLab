---
name: avd
description: "AVD lifecycle management. Create, start, stop, and tear down Android emulators for development and testing."
allowed-tools: Bash, Read
---

# AVD Lifecycle Management

Wraps `uitests/scripts/avd_setup.sh` for emulator management.

## Invocations

| Command | Maps to |
|---------|---------|
| `/avd` or `/avd status` | `uitests/scripts/avd_setup.sh status` |
| `/avd setup [phone\|tablet]` | `uitests/scripts/avd_setup.sh setup [--type ...]` |
| `/avd setup [phone\|tablet] apiN` | `uitests/scripts/avd_setup.sh setup [--type ...] --api-level N` |
| `/avd start [phone\|tablet] [N]` | `uitests/scripts/avd_setup.sh start [--type ...] [--count N]` |
| `/avd start [phone\|tablet] apiN` | `uitests/scripts/avd_setup.sh start [--type ...] --api-level N` |
| `/avd stop` | `uitests/scripts/avd_setup.sh stop` |
| `/avd teardown` | `uitests/scripts/avd_setup.sh teardown` |

Parse `apiN` (e.g. `api33`, `api34`) or `androidN` (e.g. `android9`, `Android 14`) from the user's command. Resolve to a numeric API level using `.agents/scripts/resolve_api_level.sh` and pass as `--api-level N`. This supports arbitrary API levels — if the level isn't defined in `devices.json`, the script synthesizes a device config with sensible defaults (pixel_7 for phone, pixel_c for tablet).

## Steps

1. Parse the user's command to determine the action, optional type, and optional API level
2. Run the corresponding `avd_setup.sh` subcommand
3. Report the output to the user

If prerequisites are missing (`sdkmanager`, `avdmanager`, etc.), explain how to install them:
```
brew install --cask android-commandlinetools
# or ensure ANDROID_HOME is set and SDK tools are installed
```

## Device Definitions

Device specs live in `uitests/devices.json`. The setup script reads this to determine which
AVDs to create (phone vs tablet, API level, screen size). Arbitrary API levels are also supported
via `--api-level` — if the level isn't in `devices.json`, defaults are used.
