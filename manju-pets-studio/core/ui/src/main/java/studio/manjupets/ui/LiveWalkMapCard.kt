package studio.manjupets.ui

import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import studio.manjupets.model.WalkMetrics
import studio.manjupets.model.WalkPoint
import studio.manjupets.model.WalkSession
import studio.manjupets.model.WalkSessionStatus
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft
import java.io.File

@Composable
fun LiveWalkSummaryCard(
    session: WalkSession,
    modifier: Modifier = Modifier,
    mapHeight: Dp = 260.dp,
    onOpenFullMap: (() -> Unit)? = null,
) {
    val distanceMeters = if (session.totalDistanceMeters > 0.0) {
        session.totalDistanceMeters
    } else {
        WalkMetrics.totalDistanceMeters(session.points)
    }

    StudioSurfaceCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (session.isLive) "Live Pet Walk" else "Walk Route Summary",
                style = MaterialTheme.typography.titleMedium,
            )
            StudioStatusPill(
                text = if (session.isLive) "Live GPS" else session.status.name,
                highlighted = session.isLive,
            )
        }

        if (session.petName.isNotBlank() || session.staffName.isNotBlank()) {
            Text(
                text = listOfNotNull(
                    session.petName.takeIf { it.isNotBlank() }?.let { "Pet: $it" },
                    session.staffName.takeIf { it.isNotBlank() }?.let { "Walker: $it" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
            )
        }

        LiveWalkMetricsRow(session = session, distanceMeters = distanceMeters)

        if (session.points.isEmpty()) {
            Text(
                text = if (session.isLive) {
                    "Walk started. Waiting for the first GPS fix from the walker's device..."
                } else {
                    "No GPS points were recorded during this walk."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Gold,
            )
        } else {
            OsmLiveWalkMap(
                points = session.points,
                isLive = session.isLive,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mapHeight),
            )
            Text(
                text = "Map data © OpenStreetMap contributors",
                style = MaterialTheme.typography.labelSmall,
                color = InkSoft,
            )
        }

        if (onOpenFullMap != null) {
            OutlinedButton(
                onClick = onOpenFullMap,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (session.isLive) "Open Full-Screen Live Map" else "Open Full-Screen Route")
            }
        }
    }
}

@Composable
private fun LiveWalkMetricsRow(
    session: WalkSession,
    distanceMeters: Double,
) {
    var nowMillis by remember(session.bookingId, session.status) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(session.status, session.startedAtMillis, session.endedAtMillis) {
        while (session.status == WalkSessionStatus.ACTIVE) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
        nowMillis = System.currentTimeMillis()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StudioMetricTile(
            label = "Elapsed",
            value = WalkMetrics.formatElapsed(WalkMetrics.elapsedMillis(session, nowMillis)),
            modifier = Modifier.weight(1f),
            accent = session.isLive,
        )
        StudioMetricTile(
            label = "Distance",
            value = WalkMetrics.formatDistance(distanceMeters),
            modifier = Modifier.weight(1f),
        )
        StudioMetricTile(
            label = "GPS Points",
            value = session.points.size.toString(),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun OsmLiveWalkMap(
    points: List<WalkPoint>,
    isLive: Boolean,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var recenterTrigger by remember { mutableIntStateOf(0) }
    var followLatest by remember { mutableStateOf(true) }
    val mapHolder = remember { arrayOfNulls<MapView>(1) }
    val released = remember { booleanArrayOf(false) }
    val displayPoints = remember(points) { WalkMetrics.downsample(points, maxPoints = 250) }
    val routeKey = remember(displayPoints, isLive) {
        val last = displayPoints.lastOrNull()
        "${displayPoints.size}:${last?.recordedAtMillis}:${last?.latitude}:${last?.longitude}:$isLive"
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val view = mapHolder[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapHolder[0]?.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapHolder[0]?.onPause()
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(14.dp))) {
        AndroidView(
            factory = { ctx ->
                released[0] = false
                configureOsmdroid(ctx)
                MapView(ctx).apply {
                    // Compose can detach and reattach Android views during layout.
                    // The default osmdroid destroy-on-detach path nulls the repository,
                    // and the next Marker/Polyline constructor then crashes.
                    setDestroyMode(false)
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(17.5)
                    setOnTouchListener { touched, event ->
                        touched.parent?.requestDisallowInterceptTouchEvent(true)
                        if (event.actionMasked == MotionEvent.ACTION_MOVE ||
                            event.actionMasked == MotionEvent.ACTION_POINTER_DOWN
                        ) {
                            followLatest = false
                        }
                        if (event.actionMasked == MotionEvent.ACTION_UP ||
                            event.actionMasked == MotionEvent.ACTION_CANCEL
                        ) {
                            touched.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }
                    mapHolder[0] = this
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                if (released[0]) return@AndroidView
                val appliedKey = "$routeKey:$recenterTrigger:$followLatest"
                if (view.getTag(OVERLAY_KEY_TAG) == appliedKey) {
                    return@AndroidView
                }
                val applyOverlays = {
                    if (!released[0]) {
                        view.setTag(OVERLAY_KEY_TAG, appliedKey)
                        bindWalkOverlays(
                            view = view,
                            displayPoints = displayPoints,
                            isLive = isLive,
                            followLatest = followLatest,
                        )
                    }
                }
                if (view.isAttachedToWindow) {
                    applyOverlays()
                } else {
                    view.post { applyOverlays() }
                }
            },
            onRelease = { view ->
                released[0] = true
                if (mapHolder[0] === view) {
                    mapHolder[0] = null
                }
                view.onPause()
                view.onDetach()
            },
        )

        if (points.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    followLatest = true
                    recenterTrigger += 1
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            ) {
                Text("Recenter")
            }
        }
    }
}

private const val OVERLAY_KEY_TAG = 0x4D505701

private fun configureOsmdroid(context: Context) {
    val prefs = context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
    Configuration.getInstance().load(context, prefs)
    val baseDir = File(context.cacheDir, "osmdroid").apply { mkdirs() }
    val tileDir = File(baseDir, "tiles").apply { mkdirs() }
    Configuration.getInstance().apply {
        userAgentValue = context.packageName
        osmdroidBasePath = baseDir
        osmdroidTileCache = tileDir
    }
}

private fun bindWalkOverlays(
    view: MapView,
    displayPoints: List<WalkPoint>,
    isLive: Boolean,
    followLatest: Boolean,
) {
    view.overlays.clear()
    if (displayPoints.isEmpty()) {
        view.invalidate()
        return
    }
    val geoPoints = displayPoints.map { GeoPoint(it.latitude, it.longitude) }
    if (geoPoints.size >= 2) {
        val routeLine = Polyline(view).apply {
            setPoints(geoPoints)
            outlinePaint.color = AndroidColor.parseColor("#B68A3E")
            outlinePaint.strokeWidth = 10f
        }
        view.overlays.add(routeLine)
    }

    view.overlays.add(
        Marker(view).apply {
            position = geoPoints.first()
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = "Walk Started"
        },
    )

    val latest = geoPoints.last()
    view.overlays.add(
        Marker(view).apply {
            position = latest
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = if (isLive) "Pet is here (Live)" else "Walk Ended"
        },
    )

    if (followLatest) {
        view.controller.animateTo(latest)
    }
    view.invalidate()
}
