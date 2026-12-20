# Architecture

MANJU PETS STUDIO is a single-business pet-care system, not a multi-vendor marketplace. The business owns the catalogue, prices, staff, and bookings.

## Modules

```
apps/customer   studio.manjupets.customer
apps/staff      studio.manjupets.staff
apps/admin      studio.manjupets.admin
core/model      shared domain types
core/common     shared result types
core/ui         Compose theme and the Phase 1 screen
core/firebase   Hilt boundary for Firebase
core/auth       Email/password auth, role gate, shared sign-in UI
```

Each app is a separate install with its own application ID, launcher name, and icon. All three depend on the same core modules.

## Layers

- UI: Jetpack Compose and Material 3. Activities are entry points only.
- Dependency injection: Hilt. Each app has an `@HiltAndroidApp` Application.
- Navigation: each app opens the shared auth gate, then that app's home screen only when the Firestore role matches. The customer app then uses Navigation Compose for home, catalogue, pets, bookings, and account.
- Data: `core:auth` handles sign-in. The customer app reads catalogue, pets, addresses, slots, and bookings from Firestore. Client role checks choose the screen. Firestore rules decide whether data can be read or written.

## Coexistence

The repository already contains `petcare-platform` (Flutter apps, NestJS, PostgreSQL). Phase 1 does not modify or delete that code. The two systems are separate until a later decision replaces or retires the old marketplace.
