package com.example.fikaapp.data.places

import android.content.Context
import com.example.fikaapp.R
import com.example.fikaapp.domain.model.GeoPoint
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A place offered while the user types. It has no coordinates until [PlaceSearchRepository.retrieve]. */
data class PlaceSuggestion(
    val name: String,
    val address: String,
    val mapboxId: String
)

/** A place with coordinates, ready to be used as a destination. */
data class ResolvedPlace(val name: String, val point: GeoPoint)

/**
 * Mapbox Search Box API client: [suggest] while typing, then [retrieve] for the
 * coordinates of the chosen suggestion. Both calls use one session token so
 * Mapbox groups them for billing.
 */
class PlaceSearchRepository(context: Context) {

    private val accessToken = context.getString(R.string.mapbox_access_token)

    /** Tanzania is the only market, so results are limited to it. */
    private val country = "TZ"

    suspend fun suggest(query: String, sessionToken: String): List<PlaceSuggestion> =
        withContext(Dispatchers.IO) {
            val url = buildUrl(
                "https://api.mapbox.com/search/searchbox/v1/suggest",
                "q" to query,
                "language" to "en",
                "limit" to "5",
                "country" to country,
                "session_token" to sessionToken,
                "access_token" to accessToken
            )
            val json = JSONObject(get(url))
            val items = json.optJSONArray("suggestions") ?: return@withContext emptyList()
            (0 until items.length()).map { i ->
                val item = items.getJSONObject(i)
                PlaceSuggestion(
                    name = item.getString("name"),
                    address = item.optString("full_address", item.optString("place_formatted", "")),
                    mapboxId = item.getString("mapbox_id")
                )
            }
        }

    suspend fun retrieve(suggestion: PlaceSuggestion, sessionToken: String): ResolvedPlace =
        withContext(Dispatchers.IO) {
            val encodedId = URLEncoder.encode(suggestion.mapboxId, "UTF-8")
            val url = buildUrl(
                "https://api.mapbox.com/search/searchbox/v1/retrieve/$encodedId",
                "session_token" to sessionToken,
                "access_token" to accessToken
            )
            val json = JSONObject(get(url))
            val coords = json.getJSONArray("features")
                .getJSONObject(0)
                .getJSONObject("geometry")
                .getJSONArray("coordinates")
            ResolvedPlace(
                name = suggestion.name,
                point = GeoPoint(latitude = coords.getDouble(1), longitude = coords.getDouble(0))
            )
        }

    companion object {
        fun newSessionToken(): String = UUID.randomUUID().toString()

        private fun buildUrl(base: String, vararg params: Pair<String, String>): String =
            base + "?" + params.joinToString("&") { (k, v) ->
                "$k=${URLEncoder.encode(v, "UTF-8")}"
            }

        private fun get(urlString: String): String {
            val connection = URL(urlString).openConnection() as HttpURLConnection
            return try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                val code = connection.responseCode
                if (code !in 200..299) throw PlaceSearchException("Mapbox search failed with HTTP $code")
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
}

class PlaceSearchException(message: String) : Exception(message)
