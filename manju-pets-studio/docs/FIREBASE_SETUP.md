# Firebase setup

Use one Firebase project on the **Spark (free)** plan. Do not upgrade to Blaze for Phase 2.

## Android apps to register

Register three Android apps in that project:

1. `studio.manjupets.customer`
2. `studio.manjupets.staff`
3. `studio.manjupets.admin`

Download each `google-services.json` and place it in the matching app folder:

- `apps/customer/google-services.json`
- `apps/staff/google-services.json`
- `apps/admin/google-services.json`

Those files are gitignored. The committed `google-services.json.example` files are placeholders only. They are not valid credentials.

The Google Services Gradle plugin is applied only when the real file is present, so a missing credential does not block the build. Without that file the apps show that Firebase is not configured. They do not simulate a successful login.

Enable **Google** sign-in in Firebase Authentication before signing in. Add each app's SHA-1 and SHA-256 fingerprints in the Firebase console. Deploy `firebase/firestore.rules` before storing real data.

## Products used later, on the free plan

- Firebase Authentication
- Cloud Firestore, within Spark quotas
- Firebase Cloud Messaging

## Not configured in this repository

- Service-account JSON
- Razorpay key secret
- Razorpay webhook secret

Do not commit those values. Payment secrets belong only in a trusted server environment, and that server path is documented in `FREE_TIER_AND_COSTS.md`.

## Security rules

`firebase/firestore.rules` contains the Phase 2 role rules and the Phase 3 customer catalogue and booking rules. Deploy them before storing real data. See `docs/PHASE2.md` for the first-admin bootstrap and `docs/PHASE3.md` for the catalogue documents the customer app reads.
