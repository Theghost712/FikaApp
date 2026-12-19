package com.example.fikaapp.domain

import com.example.fikaapp.domain.model.GeoPoint

/** A destination the passenger has used before, with how often and when. */
data class SavedPlace(
    val name: String,
    val point: GeoPoint,
    val useCount: Int,
    val lastUsedMillis: Long
)

/** Pure rules for the list of frequently used destinations. */
object FrequentPlaces {

    /** Places are the same if their names match ignoring case and spaces at the ends. */
    fun sameName(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

    /**
     * Returns [history] with [name] at [point] counted as one more use.
     * Existing entries with the same name are merged; the newest point is kept.
     */
    fun recordUse(
        history: List<SavedPlace>,
        name: String,
        point: GeoPoint,
        nowMillis: Long
    ): List<SavedPlace> {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "name must not be blank" }
        val existing = history.firstOrNull { sameName(it.name, cleanName) }
        val updated = if (existing != null) {
            existing.copy(point = point, useCount = existing.useCount + 1, lastUsedMillis = nowMillis)
        } else {
            SavedPlace(cleanName, point, useCount = 1, lastUsedMillis = nowMillis)
        }
        return history.filterNot { sameName(it.name, cleanName) } + updated
    }

    /** Most used first; ties go to the most recently used place. */
    fun top(history: List<SavedPlace>, limit: Int): List<SavedPlace> {
        require(limit >= 0) { "limit must not be negative" }
        return history
            .sortedWith(compareByDescending<SavedPlace> { it.useCount }.thenByDescending { it.lastUsedMillis })
            .take(limit)
    }
}
