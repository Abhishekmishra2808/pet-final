package studio.manjupets.ui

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
import androidx.compose.ui.platform.LocalContext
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
                text = if (session.isLive) "LIVE GPS" else session.status.name,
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var recenterTrigger by remember { mutableIntStateOf(0) }
    var followLatest by remember { mutableStateOf(true) }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    val displayPoints = remember(points) { WalkMetrics.downsample(points, maxPoints = 250) }
    val routeKey = remember(displayPoints, isLive) {
        val last = displayPoints.lastOrNull()
        "${displayPoints.size}:${last?.recordedAtMillis}:${last?.latitude}:${last?.longitude}:$isLive"
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val view = mapView
        if (view == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> view.onResume()
                    Lifecycle.Event.ON_PAUSE -> view.onPause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                view.onPause()
                view.onDetach()
            }
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(14.dp))) {
        AndroidView(
            factory = { ctx ->
                val baseDir = File(ctx.cacheDir, "osmdroid").apply { mkdirs() }
                val tileDir = File(baseDir, "tiles").apply { mkdirs() }
                Configuration.getInstance().apply {
                    userAgentValue = ctx.packageName
                    osmdroidBasePath = baseDir
                    osmdroidTileCache = tileDir
                }
                MapView(ctx).apply {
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
                    mapView = this
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                val appliedKey = view.tag as? String
                if (appliedKey == "$routeKey:$recenterTrigger:$followLatest") {
                    return@AndroidView
                }
                view.tag = "$routeKey:$recenterTrigger:$followLatest"
                view.overlays.clear()
                if (displayPoints.isNotEmpty()) {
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
                }
                view.invalidate()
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
