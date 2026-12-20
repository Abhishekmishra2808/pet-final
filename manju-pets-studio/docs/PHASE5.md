# Phase 5 – Staff Application

## What landed

The Staff application (`studio.manjupets.staff`) now serves invited employees and groomers with strict data isolation:

- **Role & Invite Protection**: only accounts invited by an admin and active in `staff/{uid}` can sign in and access data.
- **Schedule & Dashboard**: KPI counters (`New Invites`, `Upcoming`, `In Progress`, `Completed`) and filterable queue of only the signed-in staff member's own `booking_assignments`.
- **Job Detail**: customer name, pet profile snapshot (name, type, breed), service, date/time, service location, customer instructions, and admin notes — without granting read access to unrelated customer `pets` or `addresses` documents.
- **Accept / Reject Assignments**: pending assignments can be accepted or rejected (with required reason) and recorded in `booking_status_history`.
- **Job Status Updates**: once accepted and booking status reaches `CONFIRMED`, staff can transition `CONFIRMED → IN_PROGRESS → COMPLETED` (enforced both by `BookingLifecycle` and `firebase/firestore.rules`).
- **Before / After Service Documentation**: staff can record before-service and after-service inspection notes immediately on the Spark free plan, with a clean `ServicePhotoUploader` Hilt boundary (`SparkFreePhotoUploader` default) ready to bind Cloud Storage when Blaze/object storage is enabled.
- **Completed History, Profile & Notifications**: dedicated history tab, self-editable phone & availability note, and read-only assignment notifications feed.
