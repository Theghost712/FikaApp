package com.example.fikaapp.domain

import com.example.fikaapp.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripMathTest {

    private val a = GeoPoint(-6.0, 39.0)
    private val b = GeoPoint(-7.0, 40.0)

    @Test
    fun interpolateAtStartAndEnd() {
        assertEquals(a.latitude, TripMath.interpolate(a, b, 0.0).latitude, 1e-9)
        assertEquals(b.longitude, TripMath.interpolate(a, b, 1.0).longitude, 1e-9)
    }

    @Test
    fun interpolateHalfway() {
        val mid = TripMath.interpolate(a, b, 0.5)
        assertEquals(-6.5, mid.latitude, 1e-9)
        assertEquals(39.5, mid.longitude, 1e-9)
    }

    @Test
    fun fractionIsClamped() {
        assertEquals(b.latitude, TripMath.interpolate(a, b, 3.0).latitude, 1e-9)
        assertEquals(a.latitude, TripMath.interpolate(a, b, -1.0).latitude, 1e-9)
    }

    @Test
    fun ratingMustBeOneToFive() {
        assertTrue(TripMath.isValidRating(1))
        assertTrue(TripMath.isValidRating(5))
        assertFalse(TripMath.isValidRating(0))
        assertFalse(TripMath.isValidRating(6))
    }
}
