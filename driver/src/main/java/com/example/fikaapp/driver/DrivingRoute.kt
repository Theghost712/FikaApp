package com.example.fikaapp.driver

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Driving route between two points, from the Mapbox Directions API. */
class DrivingRoute(context: Context) {

    private val token = context.getString(R.string.mapbox_access_token)

    /** Road route from [from] to [to], or null if it cannot be loaded (callers then draw a straight line). */
    suspend fun between(from: Point, to: Point): List<Point>? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.mapbox.com/directions/v5/mapbox/driving/" +
                "${from.lng},${from.lat};${to.lng},${to.lat}" +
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
                    Point(pair.getDouble(1), pair.getDouble(0))
                }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }
}
