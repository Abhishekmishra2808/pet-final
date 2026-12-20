# Phase 3 customer app

## What landed

The customer app now has a signed-in shell with home, catalogue, pets, addresses, booking, and booking history.

- Home shows brand, search, book appointment, featured services, offers, popular packages, published reviews, and studio contact.
- Catalogue, packages, add-ons, and prices are read from Firestore. The app does not ship a priced service list.
- Pets store name, type, breed, age, and vaccination notes. Addresses store the service location.
- Booking collects pet type, pet, breed, service, package, add-ons, a published time slot, address, and special instructions. A successful Firestore write returns the real booking ID and status `REQUESTED`.
- History lists only the signed-in customer's bookings. A requested booking can be cancelled by that customer.

If Firebase is not configured, or a read fails, the screen shows a loading, empty, or error state. It does not invent a catalogue, a price, or a successful booking.

## Firestore documents the customer app reads

Admin writes, from a later phase or the Firebase console:

- `service_categories/{id}`: `name`, `sortOrder`, `active`
- `services/{id}`: `name`, `description`, `categoryId`, `petTypes`, `durationMinutes`, `priceMinorUnits`, `currencyCode`, `active`, `featured`
- `service_packages/{id}`: `name`, `description`, `serviceIds`, `priceMinorUnits`, `currencyCode`, `active`, `popular`
- `service_addons/{id}`: `name`, `serviceIds`, `priceMinorUnits`, `currencyCode`, `active`
- `availability_slots/{id}`: `date` (`YYYY-MM-DD`), `startTime`, `endTime`, `serviceId` optional, `active`
- `offers/{id}`: `title`, `description`, `active`
- `reviews/{id}`: `customerName`, `comment`, `rating`, `published`, `customerId`
- `business_profile/studio`: `studioName`, `phone`, `email`, `address`, `supportNote`

`priceMinorUnits` is the price in the smallest currency unit, for example paise. A service without a numeric price and currency is not shown.

Until those documents exist, the customer screens stay empty. That is expected.

## Still blocked

- Real catalogue and booking need Firebase credentials, deployed rules, a customer account, and published catalogue documents.
- Pet photos and booking reference photos are not uploaded. Cloud Storage is not enabled on the free plan.
- Payment is not collected. Razorpay and Cloud Functions stay off.
- Slot capacity and double-booking are not enforced by a trusted server. The customer can book only a slot document that an admin published.
- The booking amount is a snapshot of the catalogue price at submit time. Admin review still happens in a later phase.
