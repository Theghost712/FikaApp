package com.example.fikaapp.driver

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DriverUiState(
    val drivers: List<DriverProfile> = emptyList(),
    val loadingDrivers: Boolean = false,
    val profile: DriverProfile? = null,
    val online: Boolean = false,
    val activeRide: DriverRide? = null,
    val requests: List<RideRequest> = emptyList(),
    val locationKnown: Boolean = false,
    val me: Point? = null,
    val busy: Boolean = false,
    /** Connection/load status, refreshed by polling. */
    val error: String? = null,
    /** A failed action (accept, start, complete, go online). Kept until the next action. */
    val actionError: String? = null
)

class DriverViewModel(application: Application) : AndroidViewModel(application) {

    private val api = DriverApi(application)
    private val location = DriverLocation(application)

    private val _state = MutableStateFlow(DriverUiState())
    val state: StateFlow<DriverUiState> = _state.asStateFlow()

    private var stateJob: Job? = null
    private var locationJob: Job? = null

    init {
        loadDrivers()
    }

    fun loadDrivers() {
        viewModelScope.launch {
            _state.update { it.copy(loadingDrivers = true, error = null) }
            try {
                val drivers = api.listDrivers()
                _state.update { it.copy(drivers = drivers, loadingDrivers = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(loadingDrivers = false, error = e.message ?: "Could not reach Fika.")
                }
            }
        }
    }

    /** Signs in as [profile] and starts polling the server for requests and trip changes. */
    fun signIn(profile: DriverProfile) {
        stopSession()
        _state.value = DriverUiState(drivers = _state.value.drivers, profile = profile)
        stateJob = viewModelScope.launch {
            while (true) {
                refresh(profile.id)
                delay(POLL_MS)
            }
        }
        locationJob = viewModelScope.launch {
            while (true) {
                val point = location.currentLocation()
                _state.update { it.copy(locationKnown = point != null, me = point ?: it.me) }
                if (point != null) {
                    try {
                        api.sendLocation(profile.id, point)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // The next poll shows the connection problem.
                    }
                }
                delay(LOCATION_MS)
            }
        }
    }

    fun signOut() {
        stopSession()
        _state.value = DriverUiState(drivers = _state.value.drivers)
    }

    fun setOnline(online: Boolean) = act { id -> api.setOnline(id, online) }

    fun accept(rideId: String) = act { id -> api.rideAction(id, rideId, "accept") }

    fun startTrip() {
        val rideId = _state.value.activeRide?.id ?: return
        act { id -> api.rideAction(id, rideId, "start") }
    }

    fun completeTrip() {
        val rideId = _state.value.activeRide?.id ?: return
        act { id -> api.rideAction(id, rideId, "complete") }
    }

    private fun act(block: suspend (String) -> Unit) {
        val id = _state.value.profile?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, actionError = null) }
            try {
                block(id)
                // Only refresh on success; refresh clears [error], which would otherwise
                // wipe the message from a failed action before the driver could read it.
                _state.update { it.copy(busy = false) }
                refresh(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(busy = false, actionError = e.message ?: "Something went wrong. Try again.")
                }
            }
        }
    }

    private suspend fun refresh(driverId: String) {
        try {
            val snapshot = api.snapshot(driverId)
            val requests = if (snapshot.online && snapshot.activeRide == null) {
                api.requests(driverId)
            } else {
                emptyList()
            }
            _state.update {
                it.copy(
                    profile = snapshot.profile,
                    online = snapshot.online,
                    activeRide = snapshot.activeRide,
                    requests = requests,
                    error = null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = "Lost connection to Fika. Retrying…") }
        }
    }

    private fun stopSession() {
        stateJob?.cancel()
        locationJob?.cancel()
        stateJob = null
        locationJob = null
    }

    private companion object {
        const val POLL_MS = 3_000L
        const val LOCATION_MS = 5_000L
    }
}
