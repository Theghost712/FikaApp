package com.example.fikaapp.domain

import com.example.fikaapp.domain.model.GeoPoint
import com.example.fikaapp.domain.model.RideType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FareCalculatorTest {

    @Test
    fun samePointHasZeroDistance() {
        val p = GeoPoint(-6.8, 39.28)
        assertEquals(0.0, FareCalculator.straightLineKm(p, p), 1e-9)
    }

    @Test
    fun oneDegreeOfLatitudeIsAboutOneHundredElevenKm() {
        val d = FareCalculator.straightLineKm(GeoPoint(0.0, 0.0), GeoPoint(1.0, 0.0))
        assertEquals(111.19, d, 0.1)
    }

    @Test
    fun estimatedDistanceAppliesRoadFactor() {
        val a = GeoPoint(-6.8, 39.28)
        val b = GeoPoint(-6.81, 39.30)
        val straight = FareCalculator.straightLineKm(a, b)
        assertEquals(straight * FareCalculator.ROAD_FACTOR, FareCalculator.estimateDistanceKm(a, b), 1e-9)
    }

    @Test
    fun fareIsBaseFarePlusDistanceTimesRate() {
        // Boda: base 1000 + 4 km * 700 = 3800
        assertEquals(3800, FareCalculator.estimateFareTzs(RideType.BODA, 4.0))
    }

    @Test
    fun zeroDistanceCostsOnlyTheBaseFare() {
        assertEquals(RideType.CAR.baseFareTzs, FareCalculator.estimateFareTzs(RideType.CAR, 0.0))
    }

    @Test
    fun fareIncreasesWithDistance() {
        val short = FareCalculator.estimateFareTzs(RideType.BAJAJ, 2.0)
        val long = FareCalculator.estimateFareTzs(RideType.BAJAJ, 10.0)
        assertTrue(long > short)
    }

    @Test
    fun negativeDistanceIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            FareCalculator.estimateFareTzs(RideType.BODA, -1.0)
        }
    }
}
