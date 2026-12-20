# Firebase setup

Use one Firebase project on the **Spark (free)** plan. Do not upgrade to Blaze for Phase 1.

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

The Google Services Gradle plugin is applied only when the real file is present, so a missing credential does not block the Phase 1 build.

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

`firebase/firestore.rules` currently denies all client reads and writes. That is intentional for Phase 1. Role-based rules are a Phase 2 task and must be deployed before any real customer data is stored.
