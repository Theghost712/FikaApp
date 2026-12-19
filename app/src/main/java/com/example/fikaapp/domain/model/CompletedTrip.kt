package com.example.fikaapp.domain.model

/** A finished trip shown in the ride history. [rating] is 1..5, or null if not rated yet. */
data class CompletedTrip(
    val id: String,
    val destinationName: String,
    val rideType: RideType,
    val fareTzs: Int,
    val driverName: String,
    val completedAtMillis: Long,
    val rating: Int?
)
