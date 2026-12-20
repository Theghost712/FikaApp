package com.example.fikaapp.domain

import com.example.fikaapp.domain.model.RideStatus
import com.example.fikaapp.domain.model.RideType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Guards the forward-compatible parsing of server enum values. An unknown status or
 * ride type must never crash the client; this reproduces the old `valueOf` crash as a
 * passing-after-fix test.
 */
class RideWireTest {

    @Test
    fun knownStatusParsesToItsEntry() {
        assertEquals(RideStatus.IN_PROGRESS, RideStatus.fromWire("IN_PROGRESS"))
        assertEquals(RideStatus.COMPLETED, RideStatus.fromWire("COMPLETED"))
    }

    @Test
    fun unknownStatusBecomesUnknownInsteadOfThrowing() {
        assertEquals(RideStatus.UNKNOWN, RideStatus.fromWire("ARRIVING_SOON"))
        assertEquals(RideStatus.UNKNOWN, RideStatus.fromWire(""))
        assertEquals(RideStatus.UNKNOWN, RideStatus.fromWire(null))
    }

    @Test
    fun knownRideTypeParsesToItsEntry() {
        assertEquals(RideType.BODA, RideType.fromWire("BODA"))
        assertEquals(RideType.CAR, RideType.fromWire("CAR"))
    }

    @Test
    fun unknownRideTypeIsNullSoCallersCanFallBack() {
        assertNull(RideType.fromWire("HELICOPTER"))
        assertNull(RideType.fromWire(null))
    }
}
