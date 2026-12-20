# Phase 7 – Memberships, Rewards, Coupons, Reviews & Notifications

## What landed

- **Memberships (`membership_plans`, `memberships`)**:
  - Admin creates and toggles `MONTHLY`, `QUARTERLY`, and `YEARLY` membership plans with member discount percentages, pricing, and birthday perk notes.
  - Customer App loads active plans and displays the customer's active membership and discount perks.
- **Loyalty & Referrals (`loyalty_transactions`, `referrals`)**:
  - Pure `RewardsCalculator` computes loyalty point balance, member discount, coupon eligibility/expiry/minimum order validation, and non-negative final payable amounts (covered by unit tests).
  - Customer App displays loyalty balance, transaction ledger, and referral rewards.
- **Coupons (`coupons`)**:
  - Admin creates and toggles `PERCENT` and `FLAT_MINOR` coupons with minimum order thresholds and expiry dates.
- **Customer Reviews (`reviews`)**:
  - Customers submit 1–5 star studio reviews (stored with `published: false`).
  - Admins publish or hide reviews from the Studio tab; published reviews appear automatically on the Customer Home screen.
- **Notifications (`notifications`)**:
  - In-app notifications feed wired in both Customer App and Staff App, backed by server/admin-created `notifications` records.
  - `firebase/firestore.rules` updated for `loyalty_transactions` and `referrals`.
