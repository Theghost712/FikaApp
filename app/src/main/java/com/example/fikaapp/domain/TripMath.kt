package com.example.fikaapp.domain

import com.example.fikaapp.domain.model.GeoPoint

/** Pure helpers for simulated trip movement and rating. */
object TripMath {

    /** Linear interpolation between [from] and [to]. [fraction] is clamped to 0..1. */
    fun interpolate(from: GeoPoint, to: GeoPoint, fraction: Double): GeoPoint {
        val t = fraction.coerceIn(0.0, 1.0)
        return GeoPoint(
            latitude = from.latitude + (to.latitude - from.latitude) * t,
            longitude = from.longitude + (to.longitude - from.longitude) * t
        )
    }

    /** A valid rating is a whole number of stars from 1 to 5. */
    fun isValidRating(stars: Int): Boolean = stars in 1..5
}
