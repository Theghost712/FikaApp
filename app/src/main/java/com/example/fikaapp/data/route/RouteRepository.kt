package com.example.fikaapp.data.route

import android.content.Context
import com.example.fikaapp.R
import com.example.fikaapp.domain.model.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Driving route between two points, from the Mapbox Directions API. */
class RouteRepository(context: Context) {

    private val token = context.getString(R.string.mapbox_access_token)

    /**
     * Returns the road route from [from] to [to], or null if it cannot be loaded.
     * Callers fall back to a straight line when this is null.
     */
    suspend fun drivingRoute(from: GeoPoint, to: GeoPoint): List<GeoPoint>? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.mapbox.com/directions/v5/mapbox/driving/" +
                "${from.longitude},${from.latitude};${to.longitude},${to.latitude}" +
                "?geometries=geojson&overview=full&access_token=$token"
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                if (connection.responseCode !in 200..299) return@runCatching null
                val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                val coords = json.getJSONArray("routes").getJSONObject(0)
                    .getJSONObject("geometry")
                    .getJSONArray("coordinates")
                List(coords.length()) { i ->
                    val pair = coords.getJSONArray(i)
                    GeoPoint(pair.getDouble(1), pair.getDouble(0))
                }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }
}
