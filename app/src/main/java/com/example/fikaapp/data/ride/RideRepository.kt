package com.example.fikaapp.data.ride

import android.content.Context
import com.example.fikaapp.R
import com.example.fikaapp.data.account.PassengerAccountStore
import com.example.fikaapp.domain.model.Driver
import com.example.fikaapp.domain.model.GeoPoint
import com.example.fikaapp.domain.model.Ride
import com.example.fikaapp.domain.model.RideStatus
import com.example.fikaapp.domain.model.RideType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Source of ride bookings. The passenger UI depends only on this interface. */
interface RideRepository {
    /**
     * Books a ride. [idempotencyKey] is stable for one booking attempt, so a retried
     * request that already reached the server returns the same ride instead of a new one.
     */
    suspend fun requestRide(
        pickup: GeoPoint,
        destination: GeoPoint,
        type: RideType,
        idempotencyKey: String
    ): Ride
    suspend fun fetchRide(rideId: String): Ride
    suspend fun rate(rideId: String, stars: Int)
}

/** Error from the Fika API. [message] is safe to show to the passenger. */
class RideApiException(message: String) : IOException(message)

/**
 * Talks to the Fika backend (see FikaBackend/). The base URL comes from the
 * `fika_api_base_url` resource, which defaults to the host machine as seen from
 * the Android emulator.
 */
class BackendRideRepository(context: Context) : RideRepository {

    private val appContext = context.applicationContext
    private val baseUrl = context.getString(R.string.fika_api_base_url).trimEnd('/')

    override suspend fun requestRide(
        pickup: GeoPoint,
        destination: GeoPoint,
        type: RideType,
        idempotencyKey: String
    ): Ride =
        withContext(Dispatchers.IO) {
            val passengerId = PassengerAccountStore(appContext).load()?.id
                ?: throw RideApiException("Please create your account first")
            val body = JSONObject()
                .put("passengerId", passengerId)
                .put("pickup", point(pickup))
                .put("destination", point(destination))
                .put("rideType", type.name)
                .put("idempotencyKey", idempotencyKey)
            parseRide(send("POST", "$baseUrl/rides", body))
        }

    override suspend fun fetchRide(rideId: String): Ride = withContext(Dispatchers.IO) {
        parseRide(send("GET", "$baseUrl/rides/$rideId", null))
    }

    override suspend fun rate(rideId: String, stars: Int) {
        withContext(Dispatchers.IO) {
            send("POST", "$baseUrl/rides/$rideId/rating", JSONObject().put("stars", stars))
        }
    }

    private fun point(p: GeoPoint): JSONObject =
        JSONObject().put("lat", p.latitude).put("lng", p.longitude)

    private fun parseRide(json: JSONObject): Ride {
        val driverJson = json.optJSONObject("driver")
        val driver = driverJson?.let {
            val loc = it.getJSONObject("location")
            Driver(
                name = it.getString("name"),
                vehiclePlate = it.getString("plate"),
                vehicleDescription = it.getString("vehicle"),
                location = GeoPoint(loc.getDouble("lat"), loc.getDouble("lng"))
            )
        }
        return Ride(
            id = json.getString("id"),
            pickup = json.getJSONObject("pickup").toGeoPoint(),
            destination = json.getJSONObject("destination").toGeoPoint(),
            // fromWire tolerates values a future backend might add, so an unknown
            // ride type or status never crashes the tracking loop.
            rideType = RideType.fromWire(json.optString("rideType")) ?: RideType.BODA,
            estimatedFareTzs = json.getInt("fareTzs"),
            status = RideStatus.fromWire(json.optString("status")),
            driver = driver
        )
    }

    private fun JSONObject.toGeoPoint() = GeoPoint(getDouble("lat"), getDouble("lng"))

    private fun send(method: String, url: String, body: JSONObject?): JSONObject {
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
                throw RideApiException(serverMessage ?: "Server error (HTTP $code)")
            }
            if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }
}
