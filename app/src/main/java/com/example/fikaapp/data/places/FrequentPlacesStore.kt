package com.example.fikaapp.data.places

import android.content.Context
import com.example.fikaapp.domain.FrequentPlaces
import com.example.fikaapp.domain.SavedPlace
import com.example.fikaapp.domain.model.GeoPoint
import org.json.JSONArray
import org.json.JSONObject

/** Keeps the destinations the passenger uses on this device. Nothing is sent to a server. */
class FrequentPlacesStore(context: Context) {

    private val prefs = context.getSharedPreferences("frequent_places", Context.MODE_PRIVATE)

    fun load(): List<SavedPlace> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        val array = JSONArray(raw)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            SavedPlace(
                name = o.getString("name"),
                point = GeoPoint(o.getDouble("lat"), o.getDouble("lng")),
                useCount = o.getInt("count"),
                lastUsedMillis = o.getLong("last")
            )
        }
    }

    /** Records one use of [name] at [point] and returns the updated history. */
    fun recordUse(name: String, point: GeoPoint, nowMillis: Long = System.currentTimeMillis()): List<SavedPlace> {
        val updated = FrequentPlaces.recordUse(load(), name, point, nowMillis)
        save(updated)
        return updated
    }

    private fun save(places: List<SavedPlace>) {
        val array = JSONArray()
        places.forEach { p ->
            array.put(
                JSONObject()
                    .put("name", p.name)
                    .put("lat", p.point.latitude)
                    .put("lng", p.point.longitude)
                    .put("count", p.useCount)
                    .put("last", p.lastUsedMillis)
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "places"
    }
}
