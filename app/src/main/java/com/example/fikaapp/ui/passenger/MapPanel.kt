package com.example.fikaapp.ui.passenger

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.fikaapp.data.route.RouteRepository
import com.example.fikaapp.domain.model.GeoPoint
import com.mapbox.geojson.Point
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.extension.compose.annotation.generated.PointAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.mapbox.maps.extension.compose.style.MapStyle
import com.mapbox.maps.Style

/**
 * Map showing the pickup and destination.
 *
 * Tapping the map calls [onMapTap] with the tapped coordinate. The route is the
 * road route from the Mapbox Directions API; while it loads, or if it cannot be
 * loaded, a straight line is drawn instead.
 */
@Composable
fun MapPanel(
    pickup: GeoPoint?,
    destination: GeoPoint?,
    onMapTap: ((GeoPoint) -> Unit)?,
    modifier: Modifier = Modifier,
    driver: GeoPoint? = null
) {
    val context = LocalContext.current
    val routes = remember { RouteRepository(context) }
    var roadRoute by remember { mutableStateOf<List<GeoPoint>?>(null) }

    val viewportState = rememberMapViewportState {
        setCameraOptions {
            center(Point.fromLngLat(39.2833, -6.8)) // Dar es Salaam until a pickup is known
            zoom(12.0)
        }
    }

    // Frame both ends when they are known, so a far destination is not left off screen;
    // otherwise centre on whichever single point we have.
    LaunchedEffect(pickup, destination) {
        if (pickup != null && destination != null) {
            val midLat = (pickup.latitude + destination.latitude) / 2
            val midLng = (pickup.longitude + destination.longitude) / 2
            val spanDeg = Math.max(
                Math.abs(pickup.latitude - destination.latitude),
                Math.abs(pickup.longitude - destination.longitude)
            )
            val zoom = when {
                spanDeg > 0.20 -> 10.0
                spanDeg > 0.08 -> 11.5
                spanDeg > 0.03 -> 12.5
                spanDeg > 0.01 -> 13.5
                else -> 14.0
            }
            viewportState.setCameraOptions {
                center(Point.fromLngLat(midLng, midLat))
                zoom(zoom)
            }
        } else {
            val focus = pickup ?: destination ?: return@LaunchedEffect
            viewportState.setCameraOptions {
                center(Point.fromLngLat(focus.longitude, focus.latitude))
                zoom(14.0)
            }
        }
    }

    // Load the road route whenever both ends are known.
    LaunchedEffect(pickup, destination) {
        roadRoute = null
        if (pickup != null && destination != null) {
            roadRoute = routes.drivingRoute(pickup, destination)
        }
    }

    MapboxMap(
        modifier = modifier,
        mapViewportState = viewportState,
        style = {
            MapStyle(style = Style.STANDARD)
        },
        onMapClickListener = { point ->
            onMapTap?.invoke(GeoPoint(point.latitude(), point.longitude()))
            onMapTap != null
        },
        content = {
            pickup?.let {
                PointAnnotation(point = Point.fromLngLat(it.longitude, it.latitude)) {
                    textField = "Pickup"
                }
            }
            destination?.let {
                PointAnnotation(point = Point.fromLngLat(it.longitude, it.latitude)) {
                    textField = "Destination"
                }
            }
            driver?.let {
                PointAnnotation(point = Point.fromLngLat(it.longitude, it.latitude)) {
                    textField = "Driver"
                }
            }
            if (pickup != null && destination != null) {
                val line = roadRoute ?: listOf(pickup, destination)
                PolylineAnnotation(
                    points = line.map { Point.fromLngLat(it.longitude, it.latitude) }
                )
            }
        }
    )
}
