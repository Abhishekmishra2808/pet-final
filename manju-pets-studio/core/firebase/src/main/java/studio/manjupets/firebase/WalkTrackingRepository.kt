package studio.manjupets.firebase

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import studio.manjupets.common.AppResult
import studio.manjupets.model.WalkPoint
import studio.manjupets.model.WalkSession
import studio.manjupets.model.WalkSessionStatus
import javax.inject.Inject
import javax.inject.Singleton

interface WalkTrackingRepository {
    fun observeWalkSession(bookingId: String): Flow<WalkSession?>

    suspend fun loadWalkSession(bookingId: String): AppResult<WalkSession?>

    suspend fun startWalk(
        bookingId: String,
        customerId: String,
        staffId: String,
        staffName: String,
        petName: String,
        beforePhotoUrl: String,
        initialPoint: WalkPoint? = null,
    ): AppResult<Unit>

    suspend fun appendWalkPoint(
        bookingId: String,
        staffId: String,
        point: WalkPoint,
        totalDistanceMeters: Double,
    ): AppResult<Unit>

    suspend fun endWalk(
        bookingId: String,
        staffId: String,
        totalDistanceMeters: Double,
    ): AppResult<Unit>
}

@Singleton
class FirestoreWalkTrackingRepository @Inject constructor(
    private val firebaseStatus: FirebaseStatus,
) : WalkTrackingRepository {

    override fun observeWalkSession(bookingId: String): Flow<WalkSession?> {
        if (!firebaseStatus.isConfigured() || bookingId.isBlank()) {
            return flowOf(null)
        }
        return callbackFlow {
            val registration = FirebaseFirestore.getInstance()
                .collection(COLLECTION)
                .document(bookingId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(null)
                        return@addSnapshotListener
                    }
                    trySend(snapshot?.toWalkSession())
                }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun loadWalkSession(bookingId: String): AppResult<WalkSession?> = guarded {
        if (bookingId.isBlank()) return@guarded null
        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .document(bookingId)
            .get()
            .await()
            .toWalkSession()
    }

    override suspend fun startWalk(
        bookingId: String,
        customerId: String,
        staffId: String,
        staffName: String,
        petName: String,
        beforePhotoUrl: String,
        initialPoint: WalkPoint?,
    ): AppResult<Unit> = guarded {
        requireSignedInStaff(staffId)
        val ref = FirebaseFirestore.getInstance().collection(COLLECTION).document(bookingId)
        val existing = ref.get().await().toWalkSession()
        if (existing != null) {
            if (existing.staffId != staffId) error("Only the assigned staff member can start this walk.")
            when (existing.status) {
                WalkSessionStatus.ACTIVE -> return@guarded
                WalkSessionStatus.COMPLETED -> error("This walk has already ended.")
                WalkSessionStatus.NOT_STARTED -> Unit
            }
        }
        val nowMillis = System.currentTimeMillis()
        val nowTs = Timestamp.now()
        val initialPoints = if (initialPoint != null) listOf(initialPoint.toMap()) else emptyList()
        val payload = hashMapOf<String, Any>(
            "bookingId" to bookingId,
            "customerId" to customerId,
            "staffId" to staffId,
            "staffName" to staffName,
            "petName" to petName,
            "status" to WalkSessionStatus.ACTIVE.name,
            "beforePhotoUrl" to beforePhotoUrl,
            "startedAtMillis" to nowMillis,
            "endedAtMillis" to 0L,
            "lastUpdatedAtMillis" to nowMillis,
            "totalDistanceMeters" to 0.0,
            "points" to initialPoints,
            "updatedAt" to nowTs,
        )
        if (initialPoint != null) {
            payload["lastLatitude"] = initialPoint.latitude
            payload["lastLongitude"] = initialPoint.longitude
        }
        ref.set(payload).await()
    }

    override suspend fun appendWalkPoint(
        bookingId: String,
        staffId: String,
        point: WalkPoint,
        totalDistanceMeters: Double,
    ): AppResult<Unit> = guarded {
        requireSignedInStaff(staffId)
        val ref = FirebaseFirestore.getInstance().collection(COLLECTION).document(bookingId)
        val session = ref.get().await().toWalkSession() ?: error("Live walk session was not found.")
        if (session.staffId != staffId) error("Only the assigned staff member can update this live walk.")
        if (session.status != WalkSessionStatus.ACTIVE) error("This walk is no longer active.")
        val nextPoints = session.points + point
        val storedPoints = if (nextPoints.size > MAX_STORED_POINTS) {
            studio.manjupets.model.WalkMetrics.downsample(nextPoints, MAX_STORED_POINTS)
        } else {
            nextPoints
        }
        val payload = mutableMapOf<String, Any>(
            "lastLatitude" to point.latitude,
            "lastLongitude" to point.longitude,
            "lastUpdatedAtMillis" to point.recordedAtMillis,
            "totalDistanceMeters" to totalDistanceMeters.coerceAtLeast(session.totalDistanceMeters),
            "updatedAt" to Timestamp.now(),
        )
        if (storedPoints.size == nextPoints.size) {
            payload["points"] = FieldValue.arrayUnion(point.toMap())
        } else {
            payload["points"] = storedPoints.map { it.toMap() }
        }
        ref.update(payload).await()
    }

    override suspend fun endWalk(
        bookingId: String,
        staffId: String,
        totalDistanceMeters: Double,
    ): AppResult<Unit> = guarded {
        requireSignedInStaff(staffId)
        val ref = FirebaseFirestore.getInstance().collection(COLLECTION).document(bookingId)
        val session = ref.get().await().toWalkSession() ?: error("Live walk session was not found.")
        if (session.staffId != staffId) error("Only the assigned staff member can end this live walk.")
        if (session.status == WalkSessionStatus.COMPLETED) return@guarded
        if (session.status != WalkSessionStatus.ACTIVE) error("This walk is not active.")
        val nowMillis = System.currentTimeMillis()
        ref.update(
            mapOf(
                "status" to WalkSessionStatus.COMPLETED.name,
                "endedAtMillis" to nowMillis,
                "lastUpdatedAtMillis" to nowMillis,
                "totalDistanceMeters" to maxOf(totalDistanceMeters, session.totalDistanceMeters),
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
    }

    private suspend fun <T> guarded(block: suspend () -> T): AppResult<T> {
        if (!firebaseStatus.isConfigured()) {
            return AppResult.Failure("Firebase is not configured for live walk tracking.")
        }
        return try {
            AppResult.Success(block())
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Live walk tracking request failed.", error)
        }
    }

    private fun requireSignedInStaff(staffId: String) {
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
            ?: error("Staff sign-in is required for live walk tracking.")
        if (currentUid != staffId) {
            error("Only the assigned staff member can update this live walk.")
        }
    }

    private fun WalkPoint.toMap(): Map<String, Any> = mapOf(
        "lat" to latitude,
        "lng" to longitude,
        "at" to recordedAtMillis,
        "acc" to accuracyMeters.toDouble(),
    )

    private fun DocumentSnapshot.toWalkSession(): WalkSession? {
        if (!exists()) return null
        val status = runCatching {
            WalkSessionStatus.valueOf(getString("status").orEmpty())
        }.getOrDefault(WalkSessionStatus.NOT_STARTED)

        val rawPoints = get("points") as? List<*> ?: emptyList<Any>()
        val parsedPoints = rawPoints.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val lat = (map["lat"] as? Number)?.toDouble() ?: return@mapNotNull null
            val lng = (map["lng"] as? Number)?.toDouble() ?: return@mapNotNull null
            val at = (map["at"] as? Number)?.toLong() ?: 0L
            val acc = (map["acc"] as? Number)?.toFloat() ?: 0f
            WalkPoint(latitude = lat, longitude = lng, recordedAtMillis = at, accuracyMeters = acc)
        }.sortedBy { it.recordedAtMillis }

        return WalkSession(
            bookingId = getString("bookingId").orEmpty().ifBlank { id },
            customerId = getString("customerId").orEmpty(),
            staffId = getString("staffId").orEmpty(),
            staffName = getString("staffName").orEmpty(),
            petName = getString("petName").orEmpty(),
            status = status,
            beforePhotoUrl = getString("beforePhotoUrl").orEmpty(),
            startedAtMillis = getLong("startedAtMillis") ?: 0L,
            endedAtMillis = getLong("endedAtMillis") ?: 0L,
            lastUpdatedAtMillis = getLong("lastUpdatedAtMillis") ?: 0L,
            totalDistanceMeters = getDouble("totalDistanceMeters") ?: 0.0,
            points = parsedPoints,
        )
    }

    companion object {
        const val COLLECTION = "walk_sessions"
        private const val MAX_STORED_POINTS = 800
    }
}
