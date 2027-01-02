package studio.manjupets.staff.data

import kotlinx.coroutines.flow.Flow
import studio.manjupets.common.AppResult
import studio.manjupets.model.AssignmentStatus
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.InAppNotification
import studio.manjupets.model.StaffProfile

data class StaffHomeSnapshot(
    val profile: StaffProfile,
    val assignments: List<BookingAssignment>,
    val notifications: List<InAppNotification>,
)

interface StaffRepository {
    val firebaseConfigured: Boolean

    suspend fun loadHome(staffUid: String, fromCache: Boolean = false): AppResult<StaffHomeSnapshot>
    fun observeHome(staffUid: String): Flow<AppResult<StaffHomeSnapshot>>
    suspend fun loadAssignment(staffUid: String, bookingId: String, fromCache: Boolean = false): AppResult<BookingAssignment>
    suspend fun respondToAssignment(
        staffUid: String,
        bookingId: String,
        decision: AssignmentStatus,
        note: String,
    ): AppResult<Unit>
    suspend fun updateJobStatus(
        staffUid: String,
        bookingId: String,
        newStatus: BookingStatus,
        note: String,
    ): AppResult<Unit>
    suspend fun saveServicePhotoNote(
        staffUid: String,
        bookingId: String,
        isBeforePhoto: Boolean,
        note: String,
    ): AppResult<Unit>
    suspend fun saveServicePhotoUrl(
        staffUid: String,
        bookingId: String,
        isBeforePhoto: Boolean,
        photoUrl: String,
    ): AppResult<Unit>
    suspend fun updateOwnAvailability(
        staffUid: String,
        phone: String,
        availabilityNote: String,
    ): AppResult<Unit>
}
