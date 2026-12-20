# Free tier and paid dependencies

The product requirement is a completely free system. Phase 1 does not enable Blaze, paid Storage, Cloud Functions, or Razorpay.

## Can stay on the Spark free plan, within quotas

| Capability | Notes |
| --- | --- |
| Firebase Authentication | Email or phone sign-in is subject to Spark Auth quotas. Phone auth can have separate limits; confirm the current Firebase pricing page before relying on SMS. |
| Cloud Firestore | Free daily read/write/delete quotas. A busy booking system can exceed them. |
| Cloud Messaging | FCM itself is free. Sending from a trusted server still needs a backend. |

## Cannot be done on the free plan, or cannot be done safely without a paid or external server

| Feature | Why it is blocked on a free-only setup |
| --- | --- |
| Cloud Functions | Deployment requires the Blaze billing plan. Phase 1 does not create or deploy functions. |
| Razorpay order creation | The Razorpay key secret must never ship in an Android app. Creating orders needs a trusted server. The usual Firebase path is a Cloud Function, which needs Blaze. |
| Payment signature verification and webhooks | Must run on a trusted server. Same Blaze / server gap as order creation. |
| Refunds | Razorpay Refund API must be called with the secret from a trusted server. |
| Photo uploads | Cloud Storage for Firebase on newer projects generally requires Blaze. Before/after photos, pet photos, and reference photos cannot be assumed free. |
| Server-side double-booking prevention | Needs a trusted transaction runner. Client-only checks can be bypassed. Cloud Functions need Blaze. |
| Admin-only trusted operations | Security Rules help, but payment and booking confirmation still need server checks. |

## Decision for later phases

Do not silently turn on Blaze. If a later phase needs Cloud Functions, Storage, or a payment server, stop and document the cost before enabling it. Until then, those features stay unimplemented rather than faked on the device.
