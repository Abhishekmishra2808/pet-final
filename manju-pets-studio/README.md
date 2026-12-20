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

## What Phase 1 does not include

Authentication flows, booking, staff jobs, admin screens, payments, memberships, and notifications. Those start in later phases.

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
