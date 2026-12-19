package com.example.fikaapp.domain

import com.example.fikaapp.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FrequentPlacesTest {

    private val home = GeoPoint(-6.80, 39.28)
    private val work = GeoPoint(-6.81, 39.29)

    @Test
    fun firstUseCreatesEntryWithCountOne() {
        val result = FrequentPlaces.recordUse(emptyList(), "Nyumbani", home, nowMillis = 100L)
        assertEquals(1, result.size)
        assertEquals(1, result[0].useCount)
        assertEquals(100L, result[0].lastUsedMillis)
    }

    @Test
    fun repeatUseIncrementsCountAndMatchesNameIgnoringCase() {
        val first = FrequentPlaces.recordUse(emptyList(), "Nyumbani", home, 100L)
        val second = FrequentPlaces.recordUse(first, "  nyumbani ", home, 200L)
        assertEquals(1, second.size)
        assertEquals(2, second[0].useCount)
        assertEquals(200L, second[0].lastUsedMillis)
    }

    @Test
    fun topSortsByUseCountThenRecency() {
        var history = FrequentPlaces.recordUse(emptyList(), "Kazini", work, 100L)
        history = FrequentPlaces.recordUse(history, "Nyumbani", home, 200L)
        history = FrequentPlaces.recordUse(history, "Nyumbani", home, 300L)
        history = FrequentPlaces.recordUse(history, "Soko", home, 400L)

        val top = FrequentPlaces.top(history, limit = 2)
        assertEquals(listOf("Nyumbani", "Soko"), top.map { it.name })
    }

    @Test
    fun topRespectsLimit() {
        var history = emptyList<SavedPlace>()
        for (i in 1..5) history = FrequentPlaces.recordUse(history, "Place $i", home, i.toLong())
        assertEquals(3, FrequentPlaces.top(history, 3).size)
    }

    @Test
    fun blankNameIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            FrequentPlaces.recordUse(emptyList(), "   ", home, 0L)
        }
    }
}
