package studio.manjupets.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class WalkSessionStatus {
    NOT_STARTED,
    ACTIVE,
    COMPLETED,
}

data class WalkPoint(
    val latitude: Double,
    val longitude: Double,
    val recordedAtMillis: Long,
    val accuracyMeters: Float = 0f,
)

data class WalkSession(
    val bookingId: String,
    val customerId: String,
    val staffId: String,
    val staffName: String = "",
    val petName: String = "",
    val status: WalkSessionStatus = WalkSessionStatus.NOT_STARTED,
    val beforePhotoUrl: String = "",
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val lastUpdatedAtMillis: Long = 0L,
    val totalDistanceMeters: Double = 0.0,
    val points: List<WalkPoint> = emptyList(),
) {
    val latestPoint: WalkPoint?
        get() = points.lastOrNull()

    val isLive: Boolean
        get() = status == WalkSessionStatus.ACTIVE
}

object WalkMetrics {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Double {
        val dLat = Math.toRadians(bLat - aLat)
        val dLng = Math.toRadians(bLng - aLng)
        val radLat1 = Math.toRadians(aLat)
        val radLat2 = Math.toRadians(bLat)
        val sinLat = sin(dLat / 2.0)
        val sinLng = sin(dLng / 2.0)
        val a = sinLat.pow(2.0) + cos(radLat1) * cos(radLat2) * sinLng.pow(2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun totalDistanceMeters(points: List<WalkPoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            total += distanceMeters(prev.latitude, prev.longitude, curr.latitude, curr.longitude)
        }
        return total
    }

    fun elapsedMillis(session: WalkSession, nowMillis: Long): Long {
        if (session.startedAtMillis <= 0L) return 0L
        val end = when (session.status) {
            WalkSessionStatus.ACTIVE -> nowMillis
            WalkSessionStatus.COMPLETED -> if (session.endedAtMillis > 0L) session.endedAtMillis else session.lastUpdatedAtMillis
            WalkSessionStatus.NOT_STARTED -> return 0L
        }
        return (end - session.startedAtMillis).coerceAtLeast(0L)
    }

    fun formatElapsed(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "%02d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatDistance(meters: Double): String {
        val safe = meters.coerceAtLeast(0.0)
        return if (safe >= 1000.0) {
            "%.2f km".format(safe / 1000.0)
        } else {
            "${safe.toInt()} m"
        }
    }

    fun downsample(points: List<WalkPoint>, maxPoints: Int): List<WalkPoint> {
        if (maxPoints < 2 || points.size <= maxPoints) return points
        val sampled = ArrayList<WalkPoint>(maxPoints)
        sampled.add(points.first())
        val innerSlots = maxPoints - 2
        for (slot in 1..innerSlots) {
            val index = ((slot.toLong() * (points.lastIndex)) / (innerSlots + 1)).toInt()
                .coerceIn(1, points.lastIndex - 1)
            val candidate = points[index]
            if (sampled.last() != candidate) sampled.add(candidate)
        }
        if (sampled.last() != points.last()) sampled.add(points.last())
        return sampled
    }
}

fun isWalkServiceName(serviceName: String): Boolean =
    serviceName.contains("walk", ignoreCase = true)
