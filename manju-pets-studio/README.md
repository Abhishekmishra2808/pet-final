# MANJU PETS STUDIO

Phase 1 foundation for three Android apps that share one Firebase project:

| App | Application ID | Launcher name |
| --- | --- | --- |
| Customer | `studio.manjupets.customer` | Manju Pets |
| Staff | `studio.manjupets.staff` | Manju Pets Staff |
| Admin | `studio.manjupets.admin` | Manju Pets Admin |

This folder sits beside the existing `petcare-platform` Flutter/Nest marketplace. That older code is unchanged.

## What Phase 1 includes

- Kotlin, Jetpack Compose, Material 3, Hilt, Navigation Compose
- Shared modules: `core:model`, `core:common`, `core:ui`, `core:firebase`
- Brand colours: black `#171717`, cream `#F3EBDD`, gold `#C6A66B`
- Firebase wiring for Auth, Firestore, and Cloud Messaging, without secrets
- No service catalogue and no prices in the apps

## Phase 2

Customer, staff, and admin email/password authentication, role checks, and Firestore rules are in `docs/PHASE2.md`.

## Phase 3

The customer app home, Firestore catalogue, pets, addresses, booking, and history are in `docs/PHASE3.md`. Prices are loaded from Firestore. Admin tools, staff jobs, payments, and notifications are still later phases.

## Build

Requires JDK 17 and an Android SDK with platform 36.

```bat
cd manju-pets-studio
gradlew.bat :apps:customer:assembleDebug :apps:staff:assembleDebug :apps:admin:assembleDebug :core:model:testDebugUnitTest
```

Debug APKs:

- `apps/customer/build/outputs/apk/debug/customer-debug.apk`
- `apps/staff/build/outputs/apk/debug/staff-debug.apk`
- `apps/admin/build/outputs/apk/debug/admin-debug.apk`

The apps build without `google-services.json`. Copy each `google-services.json.example` to `google-services.json` only after replacing the placeholders with values from the Firebase console. Real `google-services.json` files are gitignored.

See `docs/` for architecture, Firebase setup, the planned Firestore schema, and free-tier limits.
