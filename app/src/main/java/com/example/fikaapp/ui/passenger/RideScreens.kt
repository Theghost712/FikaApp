package com.example.fikaapp.ui.passenger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fikaapp.domain.model.CompletedTrip
import com.example.fikaapp.domain.model.RideStatus
import com.example.fikaapp.domain.model.RideType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleSelectionScreen(
    viewModel: PassengerViewModel,
    onBack: () -> Unit,
    onRequest: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Choose vehicle") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RideType.entries.forEach { type ->
                val selected = state.selectedType == type
                Card(
                    onClick = { viewModel.selectRideType(type) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            type.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Text("Arrives in about ${type.etaMinutes} min")
                        Text(
                            state.fareEstimates[type]?.let { "Estimated fare: TZS $it" }
                                ?: "Estimated fare: unavailable"
                        )
                    }
                }
            }

            Text(
                "Fares are estimates. The final fare is set by the server.",
                style = MaterialTheme.typography.bodySmall
            )

            state.requestError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = onRequest,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Request ${state.selectedType.displayName}") }

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Back") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindingDriverScreen(
    viewModel: PassengerViewModel,
    onDriverFound: () -> Unit,
    onCancel: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    // Start the request once when this screen opens.
    LaunchedEffect(Unit) {
        viewModel.requestRide(onRideReady = onDriverFound)
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Finding driver") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.requestError == null) {
                CircularProgressIndicator(modifier = Modifier.size(48.dp))
                Text("Looking for a ${state.selectedType.displayName} driver near you…")
            } else {
                Text(state.requestError!!, color = MaterialTheme.colorScheme.error)
                Button(
                    onClick = { viewModel.requestRide(onRideReady = onDriverFound) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Try again") }
            }
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Cancel") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveTripScreen(
    viewModel: PassengerViewModel,
    onFinished: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val ride = state.ride
    val completed = state.completedTripId != null

    Scaffold(topBar = { TopAppBar(title = { Text("Your trip") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (ride == null) {
                Text("No active trip.")
            } else {
                MapPanel(
                    pickup = ride.pickup,
                    destination = ride.destination,
                    onMapTap = null,
                    driver = state.driverLocation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                )

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            when (ride.status) {
                                RideStatus.SEARCHING_DRIVER -> "Searching for a driver"
                                RideStatus.DRIVER_ASSIGNED -> "Driver is on the way to you"
                                RideStatus.IN_PROGRESS -> "On the way to your destination"
                                RideStatus.COMPLETED -> "You have arrived"
                                RideStatus.CANCELLED -> "Trip cancelled"
                                RideStatus.UNKNOWN -> "Updating…"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("Fare: TZS ${ride.estimatedFareTzs}")
                    }
                }

                ride.driver?.let { driver ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Driver: ${driver.name}")
                            Text("Vehicle: ${driver.vehicleDescription}")
                            Text("Plate: ${driver.vehiclePlate}")
                        }
                    }
                }

                state.tripError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }

                if (completed) {
                    RatingCard(
                        onRate = { viewModel.rateTrip(it) },
                        currentRating = state.history.firstOrNull { it.id == state.completedTripId }?.rating
                    )
                }
            }

            Button(
                onClick = onFinished,
                enabled = ride == null || completed,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (completed) "Done" else "Trip in progress…") }
        }
    }
}

@Composable
private fun RatingCard(onRate: (Int) -> Unit, currentRating: Int?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (currentRating == null) "Rate your driver" else "Thanks! You rated $currentRating/5",
                style = MaterialTheme.typography.titleMedium
            )
            // Once a rating is recorded the stars are disabled, so a trip is rated once.
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..5).forEach { stars ->
                    TextButton(onClick = { onRate(stars) }, enabled = currentRating == null) {
                        Text(if (currentRating != null && stars <= currentRating) "★" else "☆")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: PassengerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("Trip history") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.history.isEmpty()) {
                Text("No trips yet. Your completed trips will appear here.")
            }
            state.history.forEach { trip -> HistoryRow(trip) }

            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}

@Composable
private fun HistoryRow(trip: CompletedTrip) {
    val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH).format(Date(trip.completedAtMillis))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(trip.destinationName, style = MaterialTheme.typography.titleMedium)
            Text("${trip.rideType.displayName} · TZS ${trip.fareTzs}")
            Text("Driver: ${trip.driverName} · $date")
            Text(
                trip.rating?.let { "Your rating: $it/5" } ?: "Not rated",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
