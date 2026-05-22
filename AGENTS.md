# Instructions

This file provides guidance to coding agents when working with code in this repository.

## About this project

MetroNavLab is an Android architecture experiment validating that a consumer Android app can be built on **Metro DI + Jetpack Navigation 3 + Compose**, single-Activity, no Fragments, Kotlin-only. Features are split into per-feature Gradle modules with `:api` + `:impl` separation, and navigation is type-safe and driven from ViewModels.

This is an experiment, not a product. The goal is to validate that the architecture pieces compose cleanly.

## General approach to assisting me

Do not simply affirm my statements or assume conclusions are correct. Your goal is to be an intellectual sparring partner, not just an agreeable assistant.

- Analyze my assumptions. What am I taking for granted that might not be true?
- Provide counterpoints. What would an intelligent, well-informed skeptic say in response?
- Offer alternative perspectives. How else might this idea be framed, interpreted, or challenged?
- Test my reasoning. Does my logic hold up under scrutiny, or are there flaws or gaps I haven't considered?
- Prioritize truth over agreement. If I am wrong or my logic is weak, I need to know. Correct me clearly and explain why.
- Maintain a constructive but rigorous approach. Push me towards greater clarity, accuracy, and intellectual honesty.
- Treat me as an expert Android developer. Don't give me too many details — just the overview an expert understands.
- Always give me an overview of the solution before diving into implementation (unless explicitly asked to implement right away).

## Architecture overview

**Stack**: Kotlin, Jetpack Compose, Metro DI (`dev.zacsweers.metro`), Jetpack Navigation 3, Coil, Retrofit, Gradle version catalogs (`.kts`).

**Package**: `com.evartem.metronavlab` (debug build: `com.evartem.metronavlab.debug`)

**Main Activity**: `com.evartem.metronavlab.MainActivity`

**Module layout** (built up incrementally):

| Module | Responsibility |
|---|---|
| `:app` | Single Activity (`MainActivity`), `AppGraph`, start route |
| `:core:navigation` | `Navigator`, `EntryProviderInstaller`, adaptive nav scene decorators |
| `:core:design` | Shared composables, design tokens |
| `:core:network` | Retrofit + API services |
| `:feature:<name>:api` | Public types: `NavKey`s, repositories, public composables/state |
| `:feature:<name>:impl` | Feature implementation: `ViewModel`s, screens, Metro contributions |

A feature's `:impl` is consumed by `:app` only as a Gradle dependency — **no symbol references**. Cross-feature dependencies go through `:api` modules.

## Git operations (CRITICAL)

- **NEVER commit without explicit permission** — even if the change seems complete or obvious. This applies to ALL files including skills, scripts, and config files.
- **NEVER push without explicit permission** — even after committing.
- **NEVER create a PR without explicit permission.**
- When I ask you to "fix" or "update" something, that does NOT imply permission to commit/push.
- Always wait for explicit "commit", "push", or "create PR" commands.

## File management

- When creating new files, append an empty blank line at the end of the file.
- Use `trash` instead of `rm` when deleting files or folders. No flags needed for directories.

## Comments

- Do not add comments for trivial logic.
- Do not add comments to classes/functions/fields when the name is descriptive enough.
- When comments are warranted, explain WHY, not WHAT.

## Build commands

```bash
./gradlew :app:assembleDebug          # build debug APK
./gradlew :app:installDebug           # install on connected device
./gradlew :app:lintDebug              # Android Lint
```

## GitHub commands

- Use `gh` for working with PRs (review, comment).
- Use `PAGER=cat gh ...` to avoid pager prompts:
  - `PAGER=cat gh pr list` — open PRs
  - `PAGER=cat gh pr view <N>` — PR description
  - `PAGER=cat gh pr view <N> --comments` — comments
  - `PAGER=cat gh pr diff <N>` — code changes
- Never commit or push without explicit instruction (see "Git operations" above).

## Skills

Always load the appropriate skill BEFORE starting work. Skills contain critical patterns and workflows. Skills live in `.agents/skills/` (also exposed at `.claude/skills/`).

When I say any of the trigger phrases below (or variations of them), load the corresponding skill using the Skill tool before proceeding.

| Skill | Trigger phrases / scenarios |
|---|---|
| `avd` | "avd", "emulator", "start emulator", "setup emulator", "stop emulator", "teardown emulator" |
| `run` | "run app", "deploy", "install app", "launch app", "run on device", "run on emulator" |
| `verify-on-device` | "verify on device", "check that X works in the app", "visually verify", "drive the UI" |

Skill dependencies:
- `/run` uses `/avd` (boots an emulator if needed).
- `/verify-on-device` uses `/run` (build/install/launch) and `/avd` (emulator), then drives the UI via `mobile-mcp`.
