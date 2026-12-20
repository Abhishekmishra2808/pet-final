# Phase 8 – Testing, Verification & Release Preparation

## Verification Commands

Run all Android unit tests and assemble debug APKs for all three applications from `manju-pets-studio/`:

```bash
./gradlew :core:model:testDebugUnitTest :apps:admin:testDebugUnitTest :apps:staff:testDebugUnitTest
./gradlew :apps:customer:assembleDebug :apps:staff:assembleDebug :apps:admin:assembleDebug
```

Run Cloud Functions Razorpay HMAC-SHA256 signature verification tests from `manju-pets-studio/functions/`:

```bash
node --test test/razorpayCrypto.test.mjs
```

## APK Outputs (Separate Application IDs)

| App | Application ID | Debug APK Output |
| --- | --- | --- |
| Customer | `studio.manjupets.customer` | `apps/customer/build/outputs/apk/debug/customer-debug.apk` |
| Staff | `studio.manjupets.staff` | `apps/staff/build/outputs/apk/debug/staff-debug.apk` |
| Admin | `studio.manjupets.admin` | `apps/admin/build/outputs/apk/debug/admin-debug.apk` |

## Pre-Release Checklist

1. Add real `google-services.json` files (ignored by Git) into `apps/customer/`, `apps/staff/`, and `apps/admin/`.
2. Enable Firebase Auth **Google** sign-in on your Spark project and register SHA-1/SHA-256 for all three apps.
3. Deploy `firebase/firestore.rules` and `firebase/firestore.indexes.json` (`firebase deploy --only firestore`).
4. Bootstrap the first `ADMIN` user in Firebase Auth + Firestore `users/{uid}` (`role: "ADMIN"`, `disabled: false`).
5. Copy `keystore.properties.example` to `keystore.properties` and configure the upload keystore (never commit keystores or passwords) before running `assembleRelease`.
6. Add `cloudinary.cloudName` and `cloudinary.uploadPreset` to `local.properties` before testing staff photo uploads and live walks.
7. When ready for live online payments, follow `docs/PHASE6.md` and `docs/FREE_TIER_AND_COSTS.md`. Razorpay still needs a trusted server; Spark cannot deploy Cloud Functions.
