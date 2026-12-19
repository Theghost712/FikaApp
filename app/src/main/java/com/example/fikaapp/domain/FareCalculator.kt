package com.example.fikaapp.domain

import com.example.fikaapp.domain.model.GeoPoint
import com.example.fikaapp.domain.model.RideType
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Estimates fares in TZS.
 *
 * The distance is the straight-line (haversine) distance multiplied by
 * [ROAD_FACTOR] as a rough stand-in for road distance. This is an estimate
 * only; the real fare must come from the backend's routing and pricing.
 */
object FareCalculator {

    const val ROAD_FACTOR = 1.3

    private const val EARTH_RADIUS_KM = 6371.0

    fun straightLineKm(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
    }

    fun estimateDistanceKm(a: GeoPoint, b: GeoPoint): Double = straightLineKm(a, b) * ROAD_FACTOR

    fun estimateFareTzs(type: RideType, distanceKm: Double): Int {
        require(distanceKm >= 0) { "distanceKm must not be negative" }
        return type.baseFareTzs + (distanceKm * type.perKmTzs).roundToInt()
    }
}
