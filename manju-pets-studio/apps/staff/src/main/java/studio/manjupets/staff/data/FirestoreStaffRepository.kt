package studio.manjupets.staff.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.FirebaseStatus
import studio.manjupets.firebase.readSnapshot
import studio.manjupets.model.AppRole
import studio.manjupets.model.AssignmentStatus
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.BookingLifecycle
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.InAppNotification
import studio.manjupets.model.StaffJobRole
import studio.manjupets.model.StaffProfile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreStaffRepository @Inject constructor(
    private val firebaseStatus: FirebaseStatus,
) : StaffRepository {
    override val firebaseConfigured: Boolean
        get() = firebaseStatus.isConfigured()

    override suspend fun loadHome(staffUid: String, fromCache: Boolean): AppResult<StaffHomeSnapshot> = guarded {
        requireStaff(staffUid)
        coroutineScope {
            val profileDeferred = async {
                db().collection("staff").document(staffUid).readSnapshot(fromCache)
                    .toStaffProfile() ?: error("Staff profile not found.")
            }
            val assignmentsDeferred = async {
                db().collection("booking_assignments")
                    .whereEqualTo("staffId", staffUid)
                    .readSnapshot(fromCache)
                    .documents
                    .mapNotNull { it.toAssignment() }
                    .sortedWith(compareBy<BookingAssignment> { it.scheduledDate }.thenBy { it.scheduledStart })
            }
            val notificationsDeferred = async {
                db().collection("notifications")
                    .whereEqualTo("userId", staffUid)
                    .readSnapshot(fromCache)
                    .documents
                    .mapNotNull { it.toNotification() }
                    .sortedByDescending { it.createdAtMillis }
                    .take(30)
            }
            StaffHomeSnapshot(
                profile = profileDeferred.await(),
                assignments = assignmentsDeferred.await(),
                notifications = notificationsDeferred.await(),
            )
        }
    }

    override fun observeHome(staffUid: String): Flow<AppResult<StaffHomeSnapshot>> {
        if (!firebaseConfigured) {
            return flowOf(AppResult.Failure("Unable to load studio data right now. Please try again."))
        }
        return callbackFlow {
            if (FirebaseAuth.getInstance().currentUser?.uid != staffUid) {
                trySend(AppResult.Failure("This account can load only its own staff data."))
                close()
                return@callbackFlow
            }
            var profile: StaffProfile? = null
            var assignments: List<BookingAssignment>? = null
            var notifications: List<InAppNotification>? = null
            fun publish() {
                val currentProfile = profile ?: return
                val currentAssignments = assignments ?: return
                val currentNotifications = notifications ?: return
                trySend(AppResult.Success(StaffHomeSnapshot(currentProfile, currentAssignments, currentNotifications)))
            }
            val listeners = mutableListOf<ListenerRegistration>()
            listeners += db().collection("staff").document(staffUid).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(AppResult.Failure(error.message ?: "Unable to load staff profile."))
                    return@addSnapshotListener
                }
                profile = snapshot?.toStaffProfile()
                if (profile == null) {
                    trySend(AppResult.Failure("Staff profile not found."))
                } else {
                    publish()
                }
            }
            listeners += db().collection("booking_assignments")
                .whereEqualTo("staffId", staffUid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Failure(error.message ?: "Unable to load assigned jobs."))
                        return@addSnapshotListener
                    }
                    assignments = snapshot?.documents.orEmpty().mapNotNull { it.toAssignment() }
                        .sortedWith(compareBy<BookingAssignment> { it.scheduledDate }.thenBy { it.scheduledStart })
                    publish()
                }
            listeners += db().collection("notifications")
                .whereEqualTo("userId", staffUid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(AppResult.Failure(error.message ?: "Unable to load notifications."))
                        return@addSnapshotListener
                    }
                    notifications = snapshot?.documents.orEmpty().mapNotNull { it.toNotification() }
                        .sortedByDescending { it.createdAtMillis }
                        .take(30)
                    publish()
                }
            awaitClose { listeners.forEach { it.remove() } }
        }
    }

    override suspend fun loadAssignment(
        staffUid: String,
        bookingId: String,
        fromCache: Boolean,
    ): AppResult<BookingAssignment> = guarded {
        requireStaff(staffUid)
        val doc = db().collection("booking_assignments").document(bookingId).readSnapshot(fromCache)
        val assignment = doc.toAssignment() ?: error("Assigned booking not found.")
        if (assignment.staffId != staffUid) error("You can only view bookings assigned to you.")
        assignment
    }

    override suspend fun respondToAssignment(
        staffUid: String,
        bookingId: String,
        decision: AssignmentStatus,
        note: String,
    ): AppResult<Unit> = guarded {
        requireStaff(staffUid)
        if (decision == AssignmentStatus.PENDING) error("Choose accept or reject.")
        val trimmedNote = note.trim()
        if (decision == AssignmentStatus.REJECTED && trimmedNote.isEmpty()) {
            error("Provide a short reason when rejecting an assigned job.")
        }
        val ref = db().collection("booking_assignments").document(bookingId)
        val assignment = ref.get().await().toAssignment() ?: error("Assigned booking not found.")
        if (assignment.staffId != staffUid) error("You can only respond to your own assignments.")

        val now = Timestamp.now()
        ref.update(
            mapOf(
                "assignmentStatus" to decision.name,
                "staffResponseNote" to trimmedNote,
                "updatedAt" to now,
            ),
        ).await()

        runCatching {
            db().collection("booking_status_history").add(
                mapOf(
                    "bookingId" to bookingId,
                    "customerId" to assignment.customerId,
                    "staffId" to staffUid,
                    "previousStatus" to assignment.bookingStatus.name,
                    "newStatus" to assignment.bookingStatus.name,
                    "changedBy" to staffUid,
                    "reason" to "Staff ${decision.name.lowercase()} assignment. $trimmedNote".trim(),
                    "createdAt" to now,
                ),
            ).await()
        }
    }

    override suspend fun updateJobStatus(
        staffUid: String,
        bookingId: String,
        newStatus: BookingStatus,
        note: String,
    ): AppResult<Unit> = guarded {
        requireStaff(staffUid)
        val assignRef = db().collection("booking_assignments").document(bookingId)
        val assignment = assignRef.get().await().toAssignment() ?: error("Assigned booking not found.")
        if (assignment.staffId != staffUid) error("You can only update your own assigned bookings.")
        if (assignment.assignmentStatus != AssignmentStatus.ACCEPTED) {
            error("Accept the assignment before updating job progress.")
        }

        val bookingRef = db().collection("bookings").document(bookingId)
        val bookingDoc = bookingRef.get().await()
        val currentStatus = runCatching {
            BookingStatus.valueOf(bookingDoc.getString("status").orEmpty())
        }.getOrNull() ?: error("Booking status could not be read.")

        if (!BookingLifecycle.canTransition(currentStatus, newStatus, AppRole.STAFF)) {
            error(
                "Cannot move job from ${currentStatus.name} to ${newStatus.name}. " +
                    "Bookings must be CONFIRMED before staff can start service.",
            )
        }

        val now = Timestamp.now()
        bookingRef.update(
            mapOf(
                "status" to newStatus.name,
                "updatedAt" to now,
            ),
        ).await()
        assignRef.update(
            mapOf(
                "bookingStatus" to newStatus.name,
                "updatedAt" to now,
            ),
        ).await()
        runCatching {
            db().collection("booking_status_history").add(
                mapOf(
                    "bookingId" to bookingId,
                    "customerId" to assignment.customerId,
                    "staffId" to staffUid,
                    "previousStatus" to currentStatus.name,
                    "newStatus" to newStatus.name,
                    "changedBy" to staffUid,
                    "reason" to note.trim().ifEmpty { "Staff updated job status to ${newStatus.name}." },
                    "createdAt" to now,
                ),
            ).await()
        }
    }

    override suspend fun saveServicePhotoNote(
        staffUid: String,
        bookingId: String,
        isBeforePhoto: Boolean,
        note: String,
    ): AppResult<Unit> = guarded {
        requireStaff(staffUid)
        val trimmed = note.trim()
        if (trimmed.isEmpty()) error("Enter an inspection / photo note before saving.")
        val assignRef = db().collection("booking_assignments").document(bookingId)
        val assignment = assignRef.get().await().toAssignment() ?: error("Assigned booking not found.")
        if (assignment.staffId != staffUid) error("You can only update your own assigned bookings.")
        val field = if (isBeforePhoto) "beforePhotoNote" else "afterPhotoNote"
        assignRef.update(
            mapOf(
                field to trimmed,
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
    }

    override suspend fun saveServicePhotoUrl(
        staffUid: String,
        bookingId: String,
        isBeforePhoto: Boolean,
        photoUrl: String,
    ): AppResult<Unit> = guarded {
        requireStaff(staffUid)
        val trimmed = photoUrl.trim()
        if (!trimmed.startsWith("https://")) error("Invalid photo URL.")
        val assignRef = db().collection("booking_assignments").document(bookingId)
        val assignment = assignRef.get().await().toAssignment() ?: error("Assigned booking not found.")
        if (assignment.staffId != staffUid) error("You can only update your own assigned bookings.")
        val field = if (isBeforePhoto) "beforePhotoUrl" else "afterPhotoUrl"
        assignRef.update(
            mapOf(
                field to trimmed,
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
    }

    override suspend fun updateOwnAvailability(
        staffUid: String,
        phone: String,
        availabilityNote: String,
    ): AppResult<Unit> = guarded {
        requireStaff(staffUid)
        db().collection("staff").document(staffUid).update(
            mapOf(
                "phone" to phone.trim(),
                "availabilityNote" to availabilityNote.trim(),
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
    }

    private suspend fun <T> guarded(block: suspend () -> T): AppResult<T> {
        if (!firebaseConfigured) {
            return AppResult.Failure(
                "Unable to load jobs right now. Please try again.",
            )
        }
        return try {
            AppResult.Success(block())
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Staff request failed.", error)
        }
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    private fun requireStaff(staffUid: String) {
        val current = FirebaseAuth.getInstance().currentUser?.uid ?: error("Staff sign-in is required.")
        if (current != staffUid) error("Staff can only access their own account.")
    }

    private fun DocumentSnapshot.toStaffProfile(): StaffProfile? {
        if (!exists()) return null
        val email = getString("email").orEmpty()
        val role = runCatching { StaffJobRole.valueOf(getString("staffRole").orEmpty()) }
            .getOrDefault(StaffJobRole.GROOMER)
        val specs = (get("specializations") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return StaffProfile(
            uid = id,
            email = email,
            displayName = getString("displayName").orEmpty().ifBlank { email.substringBefore("@") },
            staffRole = role,
            phone = getString("phone").orEmpty(),
            specializations = specs,
            active = getBoolean("active") != false,
            availabilityNote = getString("availabilityNote").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toAssignment(): BookingAssignment? {
        if (!exists()) return null
        val bookingStatus = runCatching {
            BookingStatus.valueOf(getString("bookingStatus").orEmpty())
        }.getOrDefault(BookingStatus.ASSIGNED)
        val assignStatus = runCatching {
            AssignmentStatus.valueOf(getString("assignmentStatus").orEmpty())
        }.getOrDefault(AssignmentStatus.PENDING)
        return BookingAssignment(
            bookingId = getString("bookingId").orEmpty().ifBlank { id },
            customerId = getString("customerId").orEmpty(),
            customerName = getString("customerName").orEmpty(),
            staffId = getString("staffId").orEmpty(),
            staffName = getString("staffName").orEmpty(),
            scheduledDate = getString("scheduledDate").orEmpty(),
            scheduledStart = getString("scheduledStart").orEmpty(),
            serviceName = getString("serviceName").orEmpty(),
            petName = getString("petName").orEmpty(),
            petType = getString("petType").orEmpty(),
            breed = getString("breed").orEmpty(),
            addressSummary = getString("addressSummary").orEmpty(),
            specialInstructions = getString("specialInstructions").orEmpty(),
            bookingStatus = bookingStatus,
            assignmentStatus = assignStatus,
            notes = getString("notes").orEmpty(),
            staffResponseNote = getString("staffResponseNote").orEmpty(),
            beforePhotoNote = getString("beforePhotoNote").orEmpty(),
            afterPhotoNote = getString("afterPhotoNote").orEmpty(),
            beforePhotoUrl = getString("beforePhotoUrl").orEmpty(),
            afterPhotoUrl = getString("afterPhotoUrl").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toNotification(): InAppNotification? {
        if (!exists()) return null
        return InAppNotification(
            id = id,
            userId = getString("userId").orEmpty(),
            title = getString("title").orEmpty(),
            body = getString("body").orEmpty(),
            bookingId = getString("bookingId").orEmpty(),
            read = getBoolean("read") == true,
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }
}
