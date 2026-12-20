package com.example.fikaapp.driver

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Point(val lat: Double, val lng: Double)

data class DriverProfile(val id: String, val name: String, val vehicle: String, val plate: String)

data class DriverRide(
    val id: String,
    val status: String,
    val rideType: String,
    val fareTzs: Int,
    val pickup: Point,
    val destination: Point,
    val rating: Int?
)

data class RideRequest(val ride: DriverRide, val pickupDistanceKm: Double)

data class DriverSnapshot(val profile: DriverProfile, val online: Boolean, val activeRide: DriverRide?)

/** Error from the Fika API. The message is safe to show to the driver. */
class DriverApiException(message: String) : IOException(message)

/** Talks to the Fika backend's /api/drivers endpoints. */
class DriverApi(context: Context) {

    private val baseUrl = context.getString(R.string.fika_api_base_url).trimEnd('/')

    suspend fun listDrivers(): List<DriverProfile> = withContext(Dispatchers.IO) {
        val arr = JSONArray(send("GET", "$baseUrl/drivers", null))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            DriverProfile(o.getString("id"), o.getString("name"), o.getString("vehicle"), o.getString("plate"))
        }
    }

    suspend fun snapshot(driverId: String): DriverSnapshot = withContext(Dispatchers.IO) {
        val o = JSONObject(send("GET", "$baseUrl/drivers/$driverId", null))
        DriverSnapshot(
            profile = profileOf(o),
            online = o.getBoolean("online"),
            activeRide = o.optJSONObject("activeRide")?.let(::rideOf)
        )
    }

    suspend fun setOnline(driverId: String, online: Boolean) {
        withContext(Dispatchers.IO) {
            send("POST", "$baseUrl/drivers/$driverId/online", JSONObject().put("online", online))
        }
    }

    suspend fun sendLocation(driverId: String, point: Point) {
        withContext(Dispatchers.IO) {
            send(
                "POST", "$baseUrl/drivers/$driverId/location",
                JSONObject().put("lat", point.lat).put("lng", point.lng)
            )
        }
    }

    suspend fun requests(driverId: String): List<RideRequest> = withContext(Dispatchers.IO) {
        val arr = JSONObject(send("GET", "$baseUrl/drivers/$driverId/requests", null)).getJSONArray("requests")
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RideRequest(rideOf(o), o.getDouble("pickupDistanceKm"))
        }
    }

    /** [action] is one of "accept", "start" or "complete". */
    suspend fun rideAction(driverId: String, rideId: String, action: String): DriverRide =
        withContext(Dispatchers.IO) {
            rideOf(JSONObject(send("POST", "$baseUrl/drivers/$driverId/rides/$rideId/$action", null)))
        }

    private fun profileOf(o: JSONObject) = DriverProfile(
        id = o.getString("id"),
        name = o.getString("name"),
        vehicle = o.getString("vehicle"),
        plate = o.getString("plate")
    )

    private fun rideOf(o: JSONObject) = DriverRide(
        id = o.getString("id"),
        status = o.getString("status"),
        rideType = o.getString("rideType"),
        fareTzs = o.getInt("fareTzs"),
        pickup = pointOf(o.getJSONObject("pickup")),
        destination = pointOf(o.getJSONObject("destination")),
        // has("rating") is true even for an explicit JSON null, which getInt would reject,
        // so guard with isNull too.
        rating = if (o.has("rating") && !o.isNull("rating")) o.getInt("rating") else null
    )

    private fun pointOf(o: JSONObject) = Point(o.getDouble("lat"), o.getDouble("lng"))

    private fun send(method: String, url: String, body: JSONObject?): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val serverMessage = runCatching { JSONObject(text).getString("error") }.getOrNull()
                throw DriverApiException(serverMessage ?: "Server error (HTTP $code)")
            }
            text
        } finally {
            connection.disconnect()
        }
    }
}
