package com.example.fikaapp.ui.passenger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fikaapp.data.history.RideHistoryStore
import com.example.fikaapp.data.location.LocationRepository
import com.example.fikaapp.data.places.FrequentPlacesStore
import com.example.fikaapp.data.places.PlaceSearchRepository
import com.example.fikaapp.data.places.PlaceSuggestion
import com.example.fikaapp.data.ride.RideRepository
import com.example.fikaapp.domain.FareCalculator
import com.example.fikaapp.domain.FrequentPlaces
import com.example.fikaapp.domain.SavedPlace
import com.example.fikaapp.domain.TripMath
import com.example.fikaapp.domain.model.CompletedTrip
import com.example.fikaapp.domain.model.GeoPoint
import com.example.fikaapp.domain.model.Ride
import com.example.fikaapp.domain.model.RideStatus
import com.example.fikaapp.domain.model.RideType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PassengerUiState(
    val pickup: GeoPoint? = null,
    val destination: GeoPoint? = null,
    val destinationName: String? = null,
    val query: String = "",
    val suggestions: List<PlaceSuggestion> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val frequentPlaces: List<SavedPlace> = emptyList(),
    val selectedType: RideType = RideType.BODA,
    val fareEstimates: Map<RideType, Int> = emptyMap(),
    val distanceKm: Double? = null,
    val isLocating: Boolean = false,
    val locationMessage: String? = null,
    val destinationError: String? = null,
    val ride: Ride? = null,
    val driverLocation: GeoPoint? = null,
    val completedTripId: String? = null,
    val requestError: String? = null,
    val isRequesting: Boolean = false,
    val tripError: String? = null,
    val history: List<CompletedTrip> = emptyList()
)

class PassengerViewModel(
    private val locationRepository: LocationRepository,
    private val rideRepository: RideRepository,
    private val placeSearch: PlaceSearchRepository,
    private val frequentStore: FrequentPlacesStore,
    private val historyStore: RideHistoryStore
) : ViewModel() {

    private val _state = MutableStateFlow(
        PassengerUiState(
            frequentPlaces = FrequentPlaces.top(frequentStore.load(), FREQUENT_LIMIT),
            history = historyStore.load()
        )
    )
    val state: StateFlow<PassengerUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var trackingJob: Job? = null
    /** Called once when a driver accepts the ride, so the UI can open the trip screen. */
    private var pendingReady: (() -> Unit)? = null
    private var sessionToken = PlaceSearchRepository.newSessionToken()
    /** Idempotency key for the current booking attempt; a fresh one starts each new booking. */
    private var bookingKey = java.util.UUID.randomUUID().toString()

    /** Called after location permission is granted or when the user taps "Use my location". */
    fun refreshPickup() {
        if (!locationRepository.hasLocationPermission()) {
            _state.value = _state.value.copy(
                locationMessage = "Location permission is required to find your pickup point."
            )
            return
        }
        _state.value = _state.value.copy(isLocating = true, locationMessage = null)
        viewModelScope.launch {
            val point = try {
                locationRepository.currentLocation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            _state.value = if (point != null) {
                _state.value.copy(pickup = point, isLocating = false).withEstimates()
            } else {
                _state.value.copy(
                    isLocating = false,
                    locationMessage = "Could not get your location. Turn on GPS and try again."
                )
            }
        }
    }

    /** Typing in the destination box. Suggestions are fetched after a short pause. */
    fun onQueryChange(text: String) {
        searchJob?.cancel()
        _state.value = _state.value.copy(query = text, searchError = null)
        val trimmed = text.trim()
        if (trimmed.length < 2) {
            _state.value = _state.value.copy(suggestions = emptyList(), isSearching = false)
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            _state.value = _state.value.copy(isSearching = true)
            try {
                val results = placeSearch.suggest(trimmed, sessionToken)
                _state.value = _state.value.copy(suggestions = results, isSearching = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    suggestions = emptyList(),
                    isSearching = false,
                    searchError = "Search failed. Check your internet connection."
                )
            }
        }
    }

    /** The user picked a suggestion from the search results. */
    fun selectSuggestion(suggestion: PlaceSuggestion) {
        searchJob?.cancel()
        viewModelScope.launch {
            try {
                val place = placeSearch.retrieve(suggestion, sessionToken)
                sessionToken = PlaceSearchRepository.newSessionToken()
                setDestinationPoint(place.point, place.name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(searchError = "Could not load that place. Try again.")
            }
        }
    }

    /** The user picked one of their frequent destinations. */
    fun selectFrequentPlace(place: SavedPlace) {
        setDestinationPoint(place.point, place.name)
    }

    /** The user tapped a point on the map. */
    fun pinDestination(point: GeoPoint) {
        setDestinationPoint(point, name = null)
    }

    fun selectRideType(type: RideType) {
        _state.value = _state.value.copy(selectedType = type)
    }

    /** Sends the booking to the server. Calls back on success so the UI can navigate. */
    fun requestRide(onRideReady: () -> Unit) {
        val current = _state.value
        val pickup = current.pickup
        val destination = current.destination
        if (pickup == null || destination == null) {
            _state.value = current.copy(requestError = "Pickup and destination are required.")
            return
        }
        // Guard against a second booking: the Finding-driver screen starts this from a
        // LaunchedEffect that re-runs on rotation, and a retry must not create a new ride.
        if (current.isRequesting || current.ride != null) return
        _state.value = current.copy(isRequesting = true, requestError = null, ride = null)
        viewModelScope.launch {
            try {
                // bookingKey is stable for this booking attempt, so a network retry that
                // actually reached the server does not create a duplicate ride.
                val ride = rideRepository.requestRide(pickup, destination, current.selectedType, bookingKey)
                current.destinationName?.let { name ->
                    val history = frequentStore.recordUse(name, destination)
                    _state.value = _state.value.copy(
                        frequentPlaces = FrequentPlaces.top(history, FREQUENT_LIMIT)
                    )
                }
                _state.value = _state.value.copy(
                    ride = ride,
                    driverLocation = ride.driver?.location,
                    completedTripId = null,
                    tripError = null,
                    isRequesting = false
                )
                pendingReady = onRideReady
                startTracking(ride.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isRequesting = false,
                    requestError = e.message ?: "Booking failed. Check your connection and try again."
                )
            }
        }
    }

    /** Polls the server every second for the driver's position and the trip status. */
    private fun startTracking(rideId: String) {
        trackingJob?.cancel()
        trackingJob = viewModelScope.launch {
            while (true) {
                try {
                    val ride = rideRepository.fetchRide(rideId)
                    _state.value = _state.value.copy(
                        ride = ride,
                        driverLocation = ride.driver?.location ?: _state.value.driverLocation,
                        tripError = null
                    )
                    when (ride.status) {
                        RideStatus.SEARCHING_DRIVER -> Unit
                        RideStatus.CANCELLED -> {
                            pendingReady = null
                            _state.value = _state.value.copy(
                                ride = null,
                                requestError = "No driver accepted your ride. Please try again."
                            )
                            return@launch
                        }
                        else -> pendingReady?.let { callback ->
                            pendingReady = null
                            callback()
                        }
                    }
                    if (ride.status == RideStatus.COMPLETED) {
                        finishTrip(ride)
                        return@launch
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.value = _state.value.copy(tripError = "Lost connection to Fika. Retrying…")
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun finishTrip(ride: Ride) {
        val trip = CompletedTrip(
            id = ride.id,
            destinationName = _state.value.destinationName ?: "Pinned on map",
            rideType = ride.rideType,
            fareTzs = ride.estimatedFareTzs,
            driverName = ride.driver?.name ?: "Driver",
            completedAtMillis = System.currentTimeMillis(),
            rating = null
        )
        historyStore.add(trip)
        _state.value = _state.value.copy(
            completedTripId = trip.id,
            history = historyStore.load()
        )
    }

    /** Sends the 1..5 star rating for the trip that just finished. Rates a trip once. */
    fun rateTrip(stars: Int) {
        val tripId = _state.value.completedTripId ?: return
        if (!TripMath.isValidRating(stars)) return
        // Ignore extra taps once this trip already carries a rating.
        val alreadyRated = _state.value.history.firstOrNull { it.id == tripId }?.rating != null
        if (alreadyRated) return
        viewModelScope.launch {
            try {
                rideRepository.rate(tripId, stars)
                historyStore.setRating(tripId, stars)
                _state.value = _state.value.copy(history = historyStore.load(), tripError = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(tripError = "Could not send your rating. Try again.")
            }
        }
    }

    /** Clears the destination and ride so the user can book again. */
    fun resetBooking() {
        searchJob?.cancel()
        trackingJob?.cancel()
        sessionToken = PlaceSearchRepository.newSessionToken()
        bookingKey = java.util.UUID.randomUUID().toString()
        _state.value = _state.value.copy(
            destination = null,
            destinationName = null,
            query = "",
            suggestions = emptyList(),
            isSearching = false,
            searchError = null,
            destinationError = null,
            fareEstimates = emptyMap(),
            distanceKm = null,
            ride = null,
            driverLocation = null,
            completedTripId = null,
            requestError = null,
            isRequesting = false,
            tripError = null
        )
    }

    private fun setDestinationPoint(point: GeoPoint, name: String?) {
        searchJob?.cancel()
        val pickup = _state.value.pickup
        if (pickup != null &&
            FareCalculator.straightLineKm(pickup, point) > MAX_SERVICE_DISTANCE_KM
        ) {
            _state.value = _state.value.copy(
                destinationError = "This destination is too far for a Fika ride. Choose a closer place."
            )
            return
        }
        _state.value = _state.value.copy(
            destination = point,
            destinationName = name,
            query = name ?: _state.value.query,
            suggestions = emptyList(),
            isSearching = false,
            searchError = null,
            destinationError = null
        ).withEstimates()
    }

    private fun PassengerUiState.withEstimates(): PassengerUiState {
        val pickup = pickup ?: return this
        val destination = destination ?: return this
        val distance = FareCalculator.estimateDistanceKm(pickup, destination)
        return copy(
            distanceKm = distance,
            fareEstimates = RideType.entries.associateWith {
                FareCalculator.estimateFareTzs(it, distance)
            }
        )
    }

    private companion object {
        const val FREQUENT_LIMIT = 5
        /** Rides longer than this are refused. Placeholder limit until the service area is defined. */
        const val MAX_SERVICE_DISTANCE_KM = 100.0
        const val SEARCH_DEBOUNCE_MS = 300L
        const val POLL_INTERVAL_MS = 1_000L
    }
}
