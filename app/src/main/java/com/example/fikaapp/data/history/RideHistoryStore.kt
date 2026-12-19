package com.example.fikaapp.data.history

import android.content.Context
import com.example.fikaapp.domain.model.CompletedTrip
import com.example.fikaapp.domain.model.RideType
import org.json.JSONArray
import org.json.JSONObject

/** Keeps finished trips on this device, newest first. Nothing is sent to a server. */
class RideHistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences("ride_history", Context.MODE_PRIVATE)

    fun load(): List<CompletedTrip> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        // A corrupt entry, or one whose ride type this app version no longer knows,
        // is skipped rather than crashing the whole app at launch.
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            runCatching {
                val o = array.getJSONObject(i)
                CompletedTrip(
                    id = o.getString("id"),
                    destinationName = o.getString("destination"),
                    rideType = RideType.fromWire(o.getString("type")) ?: return@runCatching null,
                    fareTzs = o.getInt("fare"),
                    driverName = o.getString("driver"),
                    completedAtMillis = o.getLong("at"),
                    rating = if (o.isNull("rating")) null else o.getInt("rating")
                )
            }.getOrNull()
        }
    }

    fun add(trip: CompletedTrip) {
        save(listOf(trip) + load().filterNot { it.id == trip.id })
    }

    fun setRating(tripId: String, stars: Int) {
        save(load().map { if (it.id == tripId) it.copy(rating = stars) else it })
    }

    private fun save(trips: List<CompletedTrip>) {
        val array = JSONArray()
        trips.forEach { t ->
            array.put(
                JSONObject()
                    .put("id", t.id)
                    .put("destination", t.destinationName)
                    .put("type", t.rideType.name)
                    .put("fare", t.fareTzs)
                    .put("driver", t.driverName)
                    .put("at", t.completedAtMillis)
                    .put("rating", t.rating ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "trips"
    }
}
