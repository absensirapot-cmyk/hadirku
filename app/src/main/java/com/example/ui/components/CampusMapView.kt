package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

@Composable
fun CampusMapView(
    schoolLat: Double,
    schoolLon: Double,
    schoolName: String,
    radiusMeters: Int,
    userLat: Double? = null,
    userLon: Double? = null,
    withinRadius: Boolean = false,
    allowTapToMoveSchool: Boolean = false,
    onSchoolLocationPicked: ((Double, Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPickCallback by rememberUpdatedState(onSchoolLocationPicked)
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    val schoolMarkerIcon = remember(context) {
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(AndroidColor.rgb(15, 92, 110))
            setStroke(8, AndroidColor.WHITE)
            setSize(52, 52)
        }
    }

    val userMarkerIcon = remember(context, withinRadius) {
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                if (withinRadius) AndroidColor.rgb(21, 128, 61)
                else AndroidColor.rgb(217, 119, 6)
            )
            setStroke(7, AndroidColor.WHITE)
            setSize(42, 42)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapViewRef?.onDetach()
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(22.dp))) {
        AndroidView(
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(16.5)
                    controller.setCenter(GeoPoint(schoolLat, schoolLon))
                    mapViewRef = this
                }
            },
            update = { mapView ->
                mapView.overlays.clear()
                val schoolPoint = GeoPoint(schoolLat, schoolLon)

                if (allowTapToMoveSchool && currentPickCallback != null) {
                    val eventsReceiver = object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                            if (p != null) {
                                currentPickCallback?.invoke(p.latitude, p.longitude)
                                return true
                            }
                            return false
                        }

                        override fun longPressHelper(p: GeoPoint?): Boolean = false
                    }
                    mapView.overlays.add(MapEventsOverlay(eventsReceiver))
                }

                // Geofence radius circle
                val circle = Polygon(mapView).apply {
                    points = Polygon.pointsAsCircle(schoolPoint, radiusMeters.toDouble())
                    fillPaint.color = if (withinRadius) {
                        AndroidColor.argb(48, 21, 128, 61)
                    } else {
                        AndroidColor.argb(45, 15, 92, 110)
                    }
                    outlinePaint.color = if (withinRadius) {
                        AndroidColor.rgb(21, 128, 61)
                    } else {
                        AndroidColor.rgb(15, 92, 110)
                    }
                    outlinePaint.strokeWidth = 4f
                }
                mapView.overlays.add(circle)

                // School center marker
                val schoolMarker = Marker(mapView).apply {
                    position = schoolPoint
                    title = schoolName
                    snippet = "Radius absensi: ${radiusMeters}m"
                    icon = schoolMarkerIcon
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                mapView.overlays.add(schoolMarker)

                // Live user/device GPS marker
                if (userLat != null && userLon != null) {
                    val userPoint = GeoPoint(userLat, userLon)
                    val userMarker = Marker(mapView).apply {
                        position = userPoint
                        title = "Lokasi Anda"
                        snippet = if (withinRadius) "Dalam radius sekolah" else "Di luar radius sekolah"
                        icon = userMarkerIcon
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                    mapView.overlays.add(userMarker)
                }

                mapView.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        SmallFloatingActionButton(
            onClick = {
                mapViewRef?.controller?.animateTo(GeoPoint(schoolLat, schoolLon), 16.8, 500L)
            },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            elevation = FloatingActionButtonDefaults.elevation(2.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.School,
                contentDescription = stringResource(R.string.cd_center_school)
            )
        }
    }
}
