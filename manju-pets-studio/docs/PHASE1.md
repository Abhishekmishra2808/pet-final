# Phase 1 status

## Done

- Repository inspected. Existing work is the Flutter/Nest marketplace in `petcare-platform`.
- New Android project added at `manju-pets-studio` without removing the old apps.
- Three application modules with separate IDs and names.
- Shared Kotlin/Compose/Hilt modules.
- Firebase dependency structure without secrets.
- Free-tier limits documented.

## Not in this phase

- Login, Firestore reads, catalogue UI, booking, staff workflow, admin tools, payments.

## Build environment notes

- JDK 17 is required.
- `compileSdk` is 36 because this environment has Android SDK platforms through 36. Compose BOM is pinned to `2026.06.01` so the build does not require API 37.
- Firebase credentials are optional for the Phase 1 compile.
