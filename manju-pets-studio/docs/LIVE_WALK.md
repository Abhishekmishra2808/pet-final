# Live pet walk tracking

Walking jobs share a live route without Google Maps billing.

## Flow

1. Staff uploads the before-service photo.
2. Staff taps **Start Live Walk**. The booking moves to `IN_PROGRESS` if it was `CONFIRMED`.
3. The Staff app starts a location foreground service and writes GPS points to `walk_sessions/{bookingId}`.
4. Customer and Admin listen to that document and show elapsed time, distance, and an OpenStreetMap route.
5. Staff taps **End Live Walk**, then uploads the after photo and marks the job completed.

## Free services used

- Android `LocationManager` for GPS
- Cloud Firestore snapshot listeners for live updates
- OpenStreetMap tiles through `osmdroid` (no API key)

## Permissions

The Staff app requests location and, on Android 13+, notification permission. A persistent notification stays visible while GPS is shared.
