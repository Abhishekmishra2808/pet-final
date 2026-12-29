package studio.manjupets.model

/**
 * Role-based booking lifecycle state machine.
 *
 * CONFIRMED and REFUNDED are intentionally excluded from client-role transitions:
 * they must only be written by trusted server-side payment/webhook verification.
 */
object BookingLifecycle {
    private val serverOnlyTargets = setOf(
        BookingStatus.REFUNDED,
    )

    fun isServerOnlyTarget(status: BookingStatus): Boolean = status in serverOnlyTargets

    fun allowedNextStatuses(from: BookingStatus, role: AppRole): List<BookingStatus> = when (role) {
        AppRole.CUSTOMER -> when (from) {
            BookingStatus.REQUESTED -> listOf(BookingStatus.CANCELLED)
            else -> emptyList()
        }

        AppRole.STAFF -> when (from) {
            BookingStatus.CONFIRMED -> listOf(BookingStatus.IN_PROGRESS)
            BookingStatus.IN_PROGRESS -> listOf(BookingStatus.COMPLETED)
            else -> emptyList()
        }

        AppRole.ADMIN -> when (from) {
            BookingStatus.REQUESTED -> listOf(
                BookingStatus.UNDER_REVIEW,
                BookingStatus.APPROVED,
                BookingStatus.ASSIGNED,
                BookingStatus.CONFIRMED,
                BookingStatus.REJECTED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.UNDER_REVIEW -> listOf(
                BookingStatus.APPROVED,
                BookingStatus.ASSIGNED,
                BookingStatus.CONFIRMED,
                BookingStatus.REJECTED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.APPROVED -> listOf(
                BookingStatus.ASSIGNED,
                BookingStatus.CONFIRMED,
                BookingStatus.PAYMENT_PENDING,
                BookingStatus.CANCELLED,
            )
            BookingStatus.ASSIGNED -> listOf(
                BookingStatus.CONFIRMED,
                BookingStatus.PAYMENT_PENDING,
                BookingStatus.IN_PROGRESS,
                BookingStatus.CANCELLED,
            )
            BookingStatus.PAYMENT_PENDING -> listOf(
                BookingStatus.CANCELLED,
            )
            BookingStatus.CONFIRMED -> listOf(
                BookingStatus.IN_PROGRESS,
                BookingStatus.CANCELLED,
                BookingStatus.REFUND_PENDING,
            )
            BookingStatus.IN_PROGRESS -> listOf(
                BookingStatus.COMPLETED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.COMPLETED -> listOf(
                BookingStatus.REFUND_PENDING,
            )
            BookingStatus.CANCELLED,
            BookingStatus.REJECTED,
            BookingStatus.REFUND_PENDING,
            BookingStatus.REFUNDED,
            -> emptyList()
        }
    }

    fun canTransition(from: BookingStatus, to: BookingStatus, role: AppRole): Boolean =
        to in allowedNextStatuses(from, role)

    fun requiresReason(to: BookingStatus): Boolean = to in setOf(
        BookingStatus.REJECTED,
        BookingStatus.CANCELLED,
        BookingStatus.REFUND_PENDING,
    )

    fun canAssignStaff(status: BookingStatus): Boolean = status in setOf(
        BookingStatus.REQUESTED,
        BookingStatus.UNDER_REVIEW,
        BookingStatus.APPROVED,
        BookingStatus.ASSIGNED,
        BookingStatus.CONFIRMED,
    )

    fun canReschedule(status: BookingStatus): Boolean = status in setOf(
        BookingStatus.REQUESTED,
        BookingStatus.UNDER_REVIEW,
        BookingStatus.APPROVED,
        BookingStatus.ASSIGNED,
        BookingStatus.PAYMENT_PENDING,
        BookingStatus.CONFIRMED,
    )
}

fun BookingStatus.displayLabel(): String = name
    .lowercase()
    .split('_')
    .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
