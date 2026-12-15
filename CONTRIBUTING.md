# Contributing to NearBy Alert (DestinationAlarm)

Thank you for helping improve stop-alarm reliability for bus commuters.

## Core Non-Negotiable Principles

1. **Offline-First & Route-Independent**: Any pull request must preserve the core guarantee that the alarm fires reliably with zero internet access, a locked screen, and any arbitrary bus route or detour.
2. **Privacy-First**: Live GPS fixes, destinations, and trip histories must **never** leave the device silently. Optional Supabase features must remain strictly opt-in/toggleable.
3. **Pure Domain Logic + Unit Tests First**: Put mathematical, scheduling, deduplication, and trigger logic inside `domain/` Kotlin classes with unit tests before wiring Android services or UI.
4. **No Hardcoded UI/Spoken Strings**: Add all visible and spoken text to `app/src/main/res/values/strings.xml` and `app/src/main/res/values-bn/strings.xml`.
5. **Never Commit Secrets**: API keys, upload keystores, and Supabase credentials belong strictly in gitignored `local.properties` or `keystore.properties`.

## Local Development Workflow

1. Fork or branch from `main` using conventional prefixes (`feat/`, `fix/`, `test/`, `docs/`, `ci/`).
2. Run style, lint, unit tests, and debug build before opening a PR:
   ```bash
   ./gradlew ktlintCheck lintDebug testDebugUnitTest assembleDebug --no-daemon
   ```
   *(Run `./gradlew ktlintFormat` to auto-format Kotlin style.)*
3. If modifying `tools/report.py`, also run:
   ```bash
   python -m unittest discover -s tools -p "test_*.py" -v
   ```
4. Record significant architectural trade-offs in `docs/decisions/` (and `DECISIONS.md`).
5. Fill out `.github/pull_request_template.md` when opening your PR.

## Reporting Bugs or Submitting Field Rides

- Use the GitHub issue templates under `.github/ISSUE_TEMPLATE/`:
  - **Bug Report**
  - **Feature Request**
  - **Field-Test Ride Report** (attach sanitized stats from `docs/FIELD_TEST_PROTOCOL.md`)
