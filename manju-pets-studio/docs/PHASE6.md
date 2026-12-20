# Phase 6 – Payments (Razorpay Integration & Trusted Server Code)

## What landed

- **Shared Payment Models (`:core:model`)**: `PaymentStatus`, `PaymentRecord`, `RefundRecord`, `RazorpayCheckoutOrder`, and `PaymentEligibility`.
- **Deploy-Ready Cloud Functions (`functions/`)**:
  - `createRazorpayOrder`: authenticates the customer, validates booking ownership & status (`APPROVED`, `ASSIGNED`, `PAYMENT_PENDING`), recalculates final payable amount strictly from Firestore catalogue prices on the server, calls Razorpay Orders API, records `payments/{orderId}`, and updates booking to `PAYMENT_PENDING`.
  - `verifyRazorpayPayment`: verifies `HMAC_SHA256(order_id|payment_id, RAZORPAY_KEY_SECRET)` using constant-time comparison, atomically updates `payments/{orderId}` (`CAPTURED`) and `bookings/{bookingId}` (`CONFIRMED`), updates `booking_assignments`, writes `booking_status_history`, and creates customer & staff notifications.
  - `razorpayWebhook`: verifies `X-Razorpay-Signature` against the raw request body, deduplicates events via `webhook_events/{eventId}`, and handles `payment.captured`, `payment.failed`, and `refund.processed` idempotently.
  - `initiateRazorpayRefund`: admin-only refund creation via Razorpay Refunds API with `refunds/{refundId}` record and `admin_audit_logs` entry.
- **Android Integration**:
  - Customer App: `CustomerPaymentGateway` contract (`SparkFreePaymentGateway` default) + "Pay Now (Razorpay)" trigger on eligible bookings + Payment History viewer.
  - Admin App: `AdminRefundGateway` contract (`SparkFreeRefundGateway` default) + Transactions & Refunds viewer in Payments, Memberships & Coupons.
- **Security Guarantees**:
  - Zero Razorpay secrets in any Android APK or Git repository.
  - Firestore rules (`firebase/firestore.rules`) deny client writes to `payments`, `refunds`, `paymentStatus`, `CONFIRMED`, and `REFUNDED`.

## Enabling Live Razorpay Payments Later

1. Upgrade Firebase to Blaze (or host the `functions/src` handlers on a trusted Node 20 server).
2. Set secrets: `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` (never commit them).
3. Configure the Razorpay Dashboard webhook URL pointing to `razorpayWebhook` for `payment.captured`, `payment.failed`, and `refund.processed`.
4. Add the Razorpay Android Checkout SDK dependency (`com.razorpay:checkout`) and bind a live `CustomerPaymentGateway` + `AdminRefundGateway` implementation calling the deployed endpoints.
