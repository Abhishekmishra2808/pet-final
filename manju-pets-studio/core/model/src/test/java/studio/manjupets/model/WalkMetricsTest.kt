package studio.manjupets.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkMetricsTest {
    @Test
    fun distanceMeters_computesHaversineAccurately() {
        // ~111.19 meters per 0.001 degree latitude near the equator
        val dist = WalkMetrics.distanceMeters(0.0, 0.0, 0.001, 0.0)
        assertTrue("Expected ~111m, got $dist", dist in 110.0..112.5)
    }

    @Test
    fun totalDistanceMeters_sumsConsecutiveSegments() {
        val points = listOf(
            WalkPoint(12.9716, 77.5946, 1000L),
            WalkPoint(12.9726, 77.5946, 6000L),
            WalkPoint(12.9736, 77.5946, 11000L),
        )
        val total = WalkMetrics.totalDistanceMeters(points)
        assertTrue("Expected ~222m, got $total", total in 220.0..225.0)
    }

    @Test
    fun elapsedMillis_usesNowForActiveAndEndedAtForCompleted() {
        val active = WalkSession(
            bookingId = "b1",
            customerId = "c1",
            staffId = "s1",
            status = WalkSessionStatus.ACTIVE,
            startedAtMillis = 10_000L,
        )
        assertEquals(65_000L, WalkMetrics.elapsedMillis(active, nowMillis = 75_000L))

        val completed = active.copy(
            status = WalkSessionStatus.COMPLETED,
            endedAtMillis = 40_000L,
        )
        assertEquals(30_000L, WalkMetrics.elapsedMillis(completed, nowMillis = 90_000L))
    }

    @Test
    fun formatElapsed_andFormatDistance_matchExpectedStrings() {
        assertEquals("01:05", WalkMetrics.formatElapsed(65_000L))
        assertEquals("01:01:05", WalkMetrics.formatElapsed(3_665_000L))
        assertEquals("450 m", WalkMetrics.formatDistance(450.4))
        assertEquals("1.25 km", WalkMetrics.formatDistance(1250.0))
    }

    @Test
    fun downsample_keepsStartAndEndAndRespectsCap() {
        val points = (0 until 40).map { index ->
            WalkPoint(12.97 + index * 0.0001, 77.59, index * 1000L)
        }
        val sampled = WalkMetrics.downsample(points, maxPoints = 10)
        assertEquals(points.first(), sampled.first())
        assertEquals(points.last(), sampled.last())
        assertTrue(sampled.size <= 10)
        assertTrue(isWalkServiceName("Evening Dog Walk"))
        assertTrue(!isWalkServiceName("Full Grooming"))
    }
}
