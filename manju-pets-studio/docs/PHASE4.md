# Phase 4 – Admin Application

## What landed

The Admin application (`studio.manjupets.admin`) now provides a 5-tab operational console backed directly by Cloud Firestore and protected by role-checked Firestore Security Rules:

- **Dashboard**: live KPI tiles (total, pending review, active/assigned, completed bookings, customer count, active staff count), completed vs. pipeline revenue summaries, and daily/monthly booking reports computed by `DashboardMetricsCalculator`.
- **Booking Management & Manual Assignment**:
  - Filterable booking queue (`All`, `Pending`, `Active`, `Completed`, `Closed`).
  - Booking detail screen with customer, pet, breed, package, add-ons, address, special instructions, and full `booking_status_history` timeline.
  - Role-checked lifecycle transitions via `BookingLifecycle` (`REQUESTED → UNDER_REVIEW / APPROVED / REJECTED / CANCELLED`, `APPROVED → ASSIGNED / PAYMENT_PENDING`, `IN_PROGRESS → COMPLETED`, etc.).
  - Manual staff assignment that checks active staff, checks existing assignments on the same date/start time, writes a privacy-scoped `booking_assignments/{bookingId}` snapshot for the Staff App, updates the booking status, appends `booking_status_history`, and writes an `admin_audit_logs` record.
  - Rescheduling onto another published `availability_slots` document with history and audit logging.
- **Dynamic Service Catalogue**: create, edit, and activate/deactivate `service_categories`, `services`, `service_packages`, and `service_addons` (with live prices in minor units + 3-letter currency code). Changes reflect in the Customer App immediately without an APK release.
- **Staff & Customer Management**:
  - Invite staff by email with a `StaffJobRole` (`GROOMER`, `WALKER`, `TRAINER`, `BOARDING_CARER`, `SUPERVISOR`).
  - Edit staff profile details and enable/disable staff accounts (updates both `staff/{uid}.active` and `users/{uid}.disabled`).
  - Inspect each staff member's assigned bookings.
  - Browse customers and inspect each customer's profile, pets, saved addresses, and booking history.
- **Studio Operations**: publish/close `availability_slots`, manage `service_areas`, publish/hide `offers`, moderate `reviews`, update `business_profile/studio`, and review recent `admin_audit_logs`.

## Security & Free-Tier Boundaries

- `firebase/firestore.rules` blocks all client roles (including `ADMIN`) from writing `CONFIRMED`, `REFUNDED`, `paymentStatus`, `razorpayOrderId`, or `razorpayPaymentId` on `bookings`. Payment confirmation and refunds remain strictly server-owned.
- `booking_status_history` and `admin_audit_logs` are append-only (`update, delete: if false`).
- `firebase/firestore.indexes.json` defines the composite indexes for bookings, assignments, status history, services, and payments.
- Strict atomic double-booking prevention under concurrent requests and verified Razorpay settlements still require trusted server-side execution (see `FREE_TIER_AND_COSTS.md`).
