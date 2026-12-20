# Phase 2 authentication

## What landed

- Customer app: email/password sign-up and sign-in. New accounts are stored as `CUSTOMER`.
- Staff app: sign-in, plus activation of an admin invite. Staff cannot self-register without an invite.
- Admin app: sign-in, plus a staff-invite form that writes `staff_invites/{email}`.
- Each app opens its home screen only when the Firestore role matches that app.
- Firestore rules deny access unless the signed-in role and document ownership match.

The apps do not simulate a successful login. If `google-services.json` is missing, the screen says Firebase is not configured.

## Exact setup

1. Keep the Firebase project on the Spark free plan.
2. Enable **Authentication → Sign-in method → Email/Password**.
3. Register the three Android package names and place each real `google-services.json` in the matching app folder.
4. Deploy `firebase/firestore.rules` from the Firebase console or `firebase deploy --only firestore:rules`.
5. Create the first admin outside the apps:
   - Create the admin user in Firebase Authentication.
   - In Firestore, create `users/{uid}` with `role: "ADMIN"`, `disabled: false`, and the admin email.
   - The apps cannot create an ADMIN role. That is intentional.
6. Sign in to the admin app and save a staff invite.
7. In the staff app, activate that email with a new password.

Phone/SMS auth is not enabled. Email/password stays within the free Auth product and does not require Blaze.

Staff invite document IDs are lowercase emails. Staff booking reads succeed only when `booking_assignments/{bookingId}` names that staff UID. Assignment screens themselves are a later phase.

## Still blocked

- Real sign-in cannot be verified until the three `google-services.json` files and Email/Password auth exist.
- Staff invitation from the admin app needs those same credentials and deployed rules.
- Cloud Functions, Cloud Storage, and Razorpay remain off.
