package com.example.fikaapp.domain.model

/** A geographic point in decimal degrees. */
data class GeoPoint(val latitude: Double, val longitude: Double)

/** Vehicle categories offered to passengers. */
enum class RideType(
    val displayName: String,
    val baseFareTzs: Int,
    val perKmTzs: Int,
    val etaMinutes: Int
) {
    BODA("Fika Boda", baseFareTzs = 1_000, perKmTzs = 700, etaMinutes = 3),
    BAJAJ("Fika Bajaj", baseFareTzs = 1_500, perKmTzs = 900, etaMinutes = 5),
    CAR("Fika Car", baseFareTzs = 3_000, perKmTzs = 1_400, etaMinutes = 7)
}

/** Lifecycle of a booking as seen by the passenger app. */
enum class RideStatus {
    SEARCHING_DRIVER,
    DRIVER_ASSIGNED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED
}

data class Driver(
    val name: String,
    val vehiclePlate: String,
    val vehicleDescription: String,
    val location: GeoPoint? = null
)

data class Ride(
    val id: String,
    val pickup: GeoPoint,
    val destination: GeoPoint,
    val rideType: RideType,
    val estimatedFareTzs: Int,
    val status: RideStatus,
    val driver: Driver? = null
)
