# MANJU PETS STUDIO

Single-business pet-care platform consisting of three separate Android applications sharing one Firebase project, common Kotlin domain models, Firestore Security Rules, and deploy-ready Razorpay Cloud Functions:

| App | Application ID | Launcher name |
| --- | --- | --- |
| Customer | `studio.manjupets.customer` | Manju Pets |
| Staff | `studio.manjupets.staff` | Manju Pets Staff |
| Admin | `studio.manjupets.admin` | Manju Pets Admin |

This folder sits beside the existing `petcare-platform` Flutter/Nest codebase. That older code is unchanged.

## Phases Implemented

- **Phase 1 (`docs/PHASE1.md`)**: Multi-module Android architecture (`core:model`, `core:common`, `core:ui`, `core:firebase`, `core:auth`, `apps:customer`, `apps:staff`, `apps:admin`), Kotlin, Jetpack Compose, Material 3, Hilt, luxury brand palette (`#171717`, `#F3EBDD`, `#C6A66B`), zero hardcoded catalogue/prices.
- **Phase 2 (`docs/PHASE2.md`)**: Google / Gmail sign-in, strict role gating (`CUSTOMER`, `STAFF`, `ADMIN`), admin-only staff invite activation, and Firestore Security Rules.
- **Phase 3 (`docs/PHASE3.md`)**: Customer Home, dynamic Firestore service catalogue/packages/add-ons, pets, addresses, booking flow, and booking history.
- **Phase 4 (`docs/PHASE4.md`)**: Admin Dashboard & Daily/Monthly reports, Booking lifecycle & manual staff assignment, rescheduling, dynamic Service/Package/Add-on/Slot catalogue CRUD, Staff & Customer management, Service Areas, Offers, Review moderation, Audit logs, and Firestore composite indexes (`firebase/firestore.indexes.json`).
- **Phase 5 (`docs/PHASE5.md`)**: Staff Dashboard & schedule, strict assignment isolation, Accept/Reject jobs, `CONFIRMED → IN_PROGRESS → COMPLETED` job progress, before/after service notes + Cloudinary Free Tier photo uploads, completed history, availability profile, and assignment notifications.
- **Live walk tracking**: After the before-service photo, Staff starts a live walk. A foreground GPS service writes `walk_sessions/{bookingId}`. Customer and Admin see elapsed time, distance, and an OpenStreetMap route.
- **Phase 6 (`docs/PHASE6.md`)**: Deploy-ready Razorpay Cloud Functions (`functions/src/index.ts`, `functions/src/razorpayCrypto.ts` — order creation, HMAC-SHA256 verification, idempotent webhooks, refunds) + Customer/Admin payment history & safe Spark-free gateway boundaries (zero secrets in APKs).
- **Phase 7 (`docs/PHASE7.md`)**: Admin-configurable Memberships (`MONTHLY`/`QUARTERLY`/`YEARLY`), Loyalty points ledger, Referrals, Coupons, Customer review submission & moderation, and in-app notifications.
- **Phase 8 (`docs/PHASE8.md`)**: Cross-module unit test suite, Razorpay crypto unit tests, debug APK generation for all three apps, and release preparation checklist.

## Build & Verify

Requires JDK 17 and an Android SDK with platform 36.

```bat
cd manju-pets-studio
gradlew.bat :core:model:testDebugUnitTest :apps:admin:testDebugUnitTest :apps:staff:testDebugUnitTest :apps:customer:assembleDebug :apps:staff:assembleDebug :apps:admin:assembleDebug
```

Cloud Functions crypto tests:

```bat
cd manju-pets-studio\functions
node --test test/razorpayCrypto.test.mjs
```

Debug APKs:

- `apps/customer/build/outputs/apk/debug/customer-debug.apk`
- `apps/staff/build/outputs/apk/debug/staff-debug.apk`
- `apps/admin/build/outputs/apk/debug/admin-debug.apk`

The apps build without `google-services.json`. Copy each `google-services.json.example` to `google-services.json` only after replacing the placeholders with values from the Firebase console. Real `google-services.json` files are gitignored.

Release builds use R8. Copy `keystore.properties.example` to `keystore.properties` and point `storeFile` at your upload keystore before `assembleRelease`. Never commit the keystore or passwords.

See `docs/` for architecture, Firebase setup, Firestore schema, and Spark free-tier boundaries.
