package studio.manjupets.staff.walk

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.WalkTrackingRepository
import studio.manjupets.model.WalkMetrics
import studio.manjupets.model.WalkPoint
import studio.manjupets.model.WalkSessionStatus
import javax.inject.Inject

data class ActiveWalkTrackerState(
    val bookingId: String? = null,
    val isTracking: Boolean = false,
    val pointsSent: Int = 0,
    val totalDistanceMeters: Double = 0.0,
    val lastError: String? = null,
)

@AndroidEntryPoint
class LiveWalkTrackingService : Service() {

    @Inject
    lateinit var walkTrackingRepository: WalkTrackingRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var locationManager: LocationManager? = null
    private var activeBookingId: String? = null
    private var activeStaffId: String? = null
    private var lastPoint: WalkPoint? = null
    private var totalDistanceMeters: Double = 0.0
    private var pointsSent: Int = 0
    private var restoredFromStore: Boolean = false

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocation(location)
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val bookingId = intent.getStringExtra(EXTRA_BOOKING_ID).orEmpty()
                val staffId = intent.getStringExtra(EXTRA_STAFF_ID).orEmpty()
                val petName = intent.getStringExtra(EXTRA_PET_NAME).orEmpty()
                if (bookingId.isBlank() || staffId.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                persistSession(bookingId, staffId, petName)
                startTracking(bookingId, staffId, petName)
            }
            ACTION_STOP -> stopTrackingAndFinish()
            else -> {
                val restored = readPersistedSession()
                if (restored != null) {
                    startTracking(restored.bookingId, restored.staffId, restored.petName)
                } else {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }
        return START_STICKY
    }

    private fun startTracking(bookingId: String, staffId: String, petName: String) {
        if (!hasLocationPermission()) {
            _trackerState.value = ActiveWalkTrackerState(
                bookingId = bookingId,
                isTracking = false,
                lastError = "Location permission is required to stream live walk GPS.",
            )
            stopSelf()
            return
        }

        val sameSession = activeBookingId == bookingId && locationManager != null
        activeBookingId = bookingId
        activeStaffId = staffId
        if (!sameSession) {
            lastPoint = null
            totalDistanceMeters = 0.0
            pointsSent = 0
            restoredFromStore = false
        }

        ensureNotificationChannel()
        val notification = buildNotification(petName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        _trackerState.value = ActiveWalkTrackerState(
            bookingId = bookingId,
            isTracking = true,
            pointsSent = pointsSent,
            totalDistanceMeters = totalDistanceMeters,
        )

        if (sameSession) return

        serviceScope.launch {
            if (!restoredFromStore) {
                when (val loaded = walkTrackingRepository.loadWalkSession(bookingId)) {
                    is AppResult.Success -> {
                        val session = loaded.value
                        if (session != null && session.status == WalkSessionStatus.ACTIVE) {
                            lastPoint = session.latestPoint
                            totalDistanceMeters = session.totalDistanceMeters
                            pointsSent = session.points.size
                            restoredFromStore = true
                            _trackerState.value = ActiveWalkTrackerState(
                                bookingId = bookingId,
                                isTracking = true,
                                pointsSent = pointsSent,
                                totalDistanceMeters = totalDistanceMeters,
                            )
                        }
                    }
                    is AppResult.Failure -> {
                        _trackerState.value = _trackerState.value.copy(lastError = loaded.message)
                    }
                }
            }
            Handler(Looper.getMainLooper()).post { requestLocationUpdates() }
        }
    }

    private fun requestLocationUpdates() {
        locationManager?.removeUpdates(locationListener)
        val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationManager = manager
        try {
            val gpsEnabled = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val networkEnabled = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            if (gpsEnabled) {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    MIN_TIME_MS,
                    MIN_DISTANCE_METERS,
                    locationListener,
                    Looper.getMainLooper(),
                )
            }
            if (!gpsEnabled && networkEnabled) {
                manager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    MIN_TIME_MS,
                    MIN_DISTANCE_METERS,
                    locationListener,
                    Looper.getMainLooper(),
                )
            }
            val lastKnown = manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (lastKnown != null && System.currentTimeMillis() - lastKnown.time <= 30_000L) {
                handleLocation(lastKnown)
            }
        } catch (error: SecurityException) {
            _trackerState.value = _trackerState.value.copy(
                isTracking = false,
                lastError = error.message ?: "Location permission denied.",
            )
            stopSelf()
        }
    }

    private fun handleLocation(location: Location) {
        val bookingId = activeBookingId ?: return
        val staffId = activeStaffId ?: return
        if (location.hasAccuracy() && location.accuracy > 80f) return

        val nextPoint = WalkPoint(
            latitude = location.latitude,
            longitude = location.longitude,
            recordedAtMillis = System.currentTimeMillis(),
            accuracyMeters = location.accuracy,
        )

        val prev = lastPoint
        if (prev != null) {
            val delta = WalkMetrics.distanceMeters(
                prev.latitude,
                prev.longitude,
                nextPoint.latitude,
                nextPoint.longitude,
            )
            val timeDelta = nextPoint.recordedAtMillis - prev.recordedAtMillis
            if (delta < 3.0 && timeDelta < 15_000L) return
            if (delta > 250.0 && timeDelta < 20_000L) return
            totalDistanceMeters += delta
        }

        lastPoint = nextPoint
        pointsSent += 1
        val distanceSnapshot = totalDistanceMeters
        val sentSnapshot = pointsSent

        _trackerState.value = ActiveWalkTrackerState(
            bookingId = bookingId,
            isTracking = true,
            pointsSent = sentSnapshot,
            totalDistanceMeters = distanceSnapshot,
        )

        serviceScope.launch {
            when (
                val result = walkTrackingRepository.appendWalkPoint(
                    bookingId = bookingId,
                    staffId = staffId,
                    point = nextPoint,
                    totalDistanceMeters = distanceSnapshot,
                )
            ) {
                is AppResult.Failure -> {
                    _trackerState.value = _trackerState.value.copy(lastError = result.message)
                }
                is AppResult.Success -> Unit
            }
        }
    }

    private fun stopTrackingAndFinish() {
        locationManager?.removeUpdates(locationListener)
        locationManager = null
        clearPersistedSession()
        _trackerState.value = ActiveWalkTrackerState(
            bookingId = null,
            isTracking = false,
            pointsSent = pointsSent,
            totalDistanceMeters = totalDistanceMeters,
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        locationManager?.removeUpdates(locationListener)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun persistSession(bookingId: String, staffId: String, petName: String) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(EXTRA_BOOKING_ID, bookingId)
            .putString(EXTRA_STAFF_ID, staffId)
            .putString(EXTRA_PET_NAME, petName)
            .apply()
    }

    private fun readPersistedSession(): PersistedWalk? {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val bookingId = prefs.getString(EXTRA_BOOKING_ID, null).orEmpty()
        val staffId = prefs.getString(EXTRA_STAFF_ID, null).orEmpty()
        if (bookingId.isBlank() || staffId.isBlank()) return null
        return PersistedWalk(bookingId, staffId, prefs.getString(EXTRA_PET_NAME, "").orEmpty())
    }

    private fun clearPersistedSession() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().clear().apply()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Live Pet Walk Tracking",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows while live GPS coordinates are shared during a pet walk."
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(petName: String): Notification {
        val title = if (petName.isNotBlank()) "Live Walk: $petName" else "Live Pet Walk Active"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("Sharing live GPS route and elapsed time with the pet parent.")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()
    }

    private data class PersistedWalk(
        val bookingId: String,
        val staffId: String,
        val petName: String,
    )

    companion object {
        private const val CHANNEL_ID = "live_walk_tracking"
        private const val NOTIFICATION_ID = 4201
        private const val MIN_TIME_MS = 5_000L
        private const val MIN_DISTANCE_METERS = 5f
        private const val PREFS = "live_walk_tracking"

        const val ACTION_START = "studio.manjupets.staff.walk.START"
        const val ACTION_STOP = "studio.manjupets.staff.walk.STOP"
        const val EXTRA_BOOKING_ID = "booking_id"
        const val EXTRA_STAFF_ID = "staff_id"
        const val EXTRA_PET_NAME = "pet_name"

        private val _trackerState = MutableStateFlow(ActiveWalkTrackerState())
        val trackerState: StateFlow<ActiveWalkTrackerState> = _trackerState.asStateFlow()

        fun start(context: Context, bookingId: String, staffId: String, petName: String) {
            val intent = Intent(context, LiveWalkTrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_BOOKING_ID, bookingId)
                putExtra(EXTRA_STAFF_ID, staffId)
                putExtra(EXTRA_PET_NAME, petName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LiveWalkTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
