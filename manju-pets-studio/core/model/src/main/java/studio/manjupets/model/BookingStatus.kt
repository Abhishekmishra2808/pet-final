package studio.manjupets.model

/**
 * Booking lifecycle from the product spec.
 * Transition rules are enforced in a later phase, not in the apps.
 */
enum class BookingStatus {
    REQUESTED,
    UNDER_REVIEW,
    APPROVED,
    ASSIGNED,
    PAYMENT_PENDING,
    CONFIRMED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    REJECTED,
    REFUND_PENDING,
    REFUNDED,
}
