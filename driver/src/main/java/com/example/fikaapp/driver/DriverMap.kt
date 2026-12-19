package com.example.fikaapp.driver

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.mapbox.geojson.Point as MapPoint
import com.mapbox.maps.Style
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.extension.compose.annotation.generated.PointAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.mapbox.maps.extension.compose.style.MapStyle

/**
 * Map for an active ride. Before the trip starts the route goes from the driver to
 * the pickup; once the trip is in progress it goes from the pickup to the destination.
 * The route follows roads (Mapbox Directions API); a straight line is the fallback.
 */
@Composable
fun ActiveRideMap(
    me: Point?,
    pickup: Point,
    destination: Point,
    inProgress: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val routes = remember { DrivingRoute(context) }
    var route by remember { mutableStateOf<List<Point>?>(null) }
    val from = if (inProgress) pickup else me
    val to = if (inProgress) destination else pickup

    LaunchedEffect(from?.lat, from?.lng, to.lat, to.lng) {
        route = if (from != null) routes.between(from, to) else null
    }

    val viewportState = rememberMapViewportState {
        setCameraOptions {
            center(MapPoint.fromLngLat(pickup.lng, pickup.lat))
            zoom(14.0)
        }
    }

    LaunchedEffect(pickup) {
        viewportState.setCameraOptions {
            center(MapPoint.fromLngLat(pickup.lng, pickup.lat))
            zoom(14.0)
        }
    }

    MapboxMap(
        modifier = modifier,
        mapViewportState = viewportState,
        style = { MapStyle(style = Style.STANDARD) },
        content = {
            PointAnnotation(point = MapPoint.fromLngLat(pickup.lng, pickup.lat)) {
                textField = "Pickup"
            }
            PointAnnotation(point = MapPoint.fromLngLat(destination.lng, destination.lat)) {
                textField = "Destination"
            }
            me?.let {
                PointAnnotation(point = MapPoint.fromLngLat(it.lng, it.lat)) {
                    textField = "You"
                }
            }
            if (from != null) {
                val line = route ?: listOf(from, to)
                PolylineAnnotation(
                    points = line.map { MapPoint.fromLngLat(it.lng, it.lat) }
                )
            }
        }
    )
}
