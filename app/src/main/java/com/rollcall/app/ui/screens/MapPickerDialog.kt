package com.rollcall.app.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rollcall.app.ui.theme.BodyFont
import com.rollcall.app.ui.theme.colors
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import kotlinx.coroutines.launch

/**
 * Full-screen map picker (OpenStreetMap via osmdroid - no API key needed). Tap the map to drop a
 * pin, tune the radius, name it, and save.
 */
@Composable
fun MapPickerDialog(
    initialLat: Double?,
    initialLng: Double?,
    existing: com.rollcall.app.model.AttendanceLocation? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (name: String, lat: Double, lng: Double, radiusMeters: Float) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    val startPoint = when {
        existing != null -> GeoPoint(existing.latitude, existing.longitude)
        initialLat != null && initialLng != null -> GeoPoint(initialLat, initialLng)
        else -> null
    }
    var point by remember { mutableStateOf(startPoint) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var radius by remember { mutableStateOf(existing?.radiusMeters ?: 120f) }
    var mapRef by remember { mutableStateOf<MapView?>(null) }
    val locationProvider = remember { com.rollcall.app.data.geo.LocationProvider(context) }
    val scope = rememberCoroutineScope()

    fun centerOnMe() {
        // Fetch a fix and recenter; used on open (when there is no start point) and via the button.
        scope.launch {
            locationProvider.currentLocation()?.let { loc ->
                mapRef?.controller?.animateTo(GeoPoint(loc.latitude, loc.longitude))
                mapRef?.controller?.setZoom(16.5)
            }
        }
    }

    // If we opened without a known location, actively try to center on the user.
    LaunchedEffect(Unit) { if (startPoint == null) centerOnMe() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (existing != null) "Edit class location" else "Pick class location",
                        fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.ink, fontFamily = BodyFont
                    )
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            MapView(ctx).apply {
                                mapRef = this
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                if (point != null) {
                                    controller.setZoom(16.5)
                                    controller.setCenter(point)
                                } else {
                                    controller.setZoom(4.0)
                                }
                                val receiver = object : MapEventsReceiver {
                                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                        point = p
                                        controller.animateTo(p)
                                        return true
                                    }
                                    override fun longPressHelper(p: GeoPoint): Boolean = false
                                }
                                overlays.add(0, MapEventsOverlay(receiver))
                            }
                        },
                        update = { map ->
                            // Rebuild just the pin + radius circle; keep the tap-events overlay.
                            map.overlays.removeAll { it is Marker || it is Polygon }
                            point?.let { p ->
                                val marker = Marker(map).apply {
                                    position = p
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                }
                                val circle = Polygon(map).apply {
                                    points = Polygon.pointsAsCircle(p, radius.toDouble())
                                    fillPaint.color = AndroidColor.argb(48, 110, 139, 110)
                                    outlinePaint.color = AndroidColor.rgb(110, 139, 110)
                                    outlinePaint.strokeWidth = 4f
                                }
                                map.overlays.add(circle)
                                map.overlays.add(marker)
                            }
                            map.invalidate()
                        },
                        onRelease = { it.onDetach() }
                    )
                    if (point == null) {
                        Surface(
                            color = colors.surface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                        ) {
                            Text(
                                "Tap the map where your class is",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                fontSize = 12.sp, color = colors.inkDim
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { centerOnMe() },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                    ) { Text("Locate me") }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text("Name (e.g. Physics lab)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Radius: ${radius.toInt()} m", fontSize = 12.sp, color = colors.inkDim)
                    Slider(
                        value = radius,
                        onValueChange = { radius = it },
                        valueRange = 50f..500f,
                        steps = 17
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (existing != null && onDelete != null) {
                            OutlinedButton(
                                onClick = onDelete,
                                modifier = Modifier.weight(1f)
                            ) { Text("Delete") }
                        }
                        Button(
                            onClick = { point?.let { onSave(name.trim(), it.latitude, it.longitude, radius) } },
                            enabled = point != null,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (point == null) "Tap the map first" else "Save") }
                    }
                }
            }
        }
    }
}
