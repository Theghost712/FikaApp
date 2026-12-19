package com.example.fikaapp.driver

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/** Chooses the screen from the driver's state: sign-in, active trip, or home. */
@Composable
fun DriverApp(viewModel: DriverViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val profile = state.profile
    when {
        profile == null -> SignInScreen(
            drivers = state.drivers,
            loading = state.loadingDrivers,
            error = state.error,
            onSignIn = viewModel::signIn,
            onRetry = viewModel::loadDrivers
        )
        state.activeRide != null -> ActiveRideScreen(
            name = profile.name,
            state = state,
            onStart = viewModel::startTrip,
            onComplete = viewModel::completeTrip
        )
        else -> HomeScreen(
            name = profile.name,
            vehicle = "${profile.vehicle} · ${profile.plate}",
            state = state,
            onOnlineChange = viewModel::setOnline,
            onAccept = viewModel::accept,
            onSignOut = viewModel::signOut
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInScreen(
    drivers: List<DriverProfile>,
    loading: Boolean,
    error: String?,
    onSignIn: (DriverProfile) -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Fika Driver") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Sign in as a driver", style = MaterialTheme.typography.titleMedium)
            if (loading) CircularProgressIndicator()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            drivers.forEach { driver ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSignIn(driver) }
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(driver.name, style = MaterialTheme.typography.titleMedium)
                        Text("${driver.vehicle} · ${driver.plate}")
                    }
                }
            }
            if (!loading && drivers.isEmpty()) {
                OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    name: String,
    vehicle: String,
    state: DriverUiState,
    onOnlineChange: (Boolean) -> Unit,
    onAccept: (String) -> Unit,
    onSignOut: () -> Unit
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Hi, $name") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (state.online) "You are online" else "You are offline", style = MaterialTheme.typography.titleMedium)
                        Text(vehicle)
                    }
                    Switch(
                        checked = state.online,
                        enabled = !state.busy,
                        onCheckedChange = onOnlineChange
                    )
                }
            }

            if (!state.locationKnown) {
                Text(
                    "Location not available. Allow location access and turn on GPS.",
                    color = MaterialTheme.colorScheme.error
                )
            }

            when {
                !state.online -> Text("Go online to receive ride requests.")
                state.requests.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.height(24.dp))
                    Spacer(Modifier.height(0.dp))
                    Text("  Waiting for ride requests…")
                }
                else -> state.requests.forEach { request ->
                    RequestCard(request = request, enabled = !state.busy, onAccept = { onAccept(request.ride.id) })
                }
            }

            state.actionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
        }
    }
}

@Composable
private fun RequestCard(request: RideRequest, enabled: Boolean, onAccept: () -> Unit) {
    val ride = request.ride
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${ride.rideType} · TZS ${ride.fareTzs}", style = MaterialTheme.typography.titleMedium)
            Text("Pickup is %.2f km away".format(request.pickupDistanceKm))
            Text("Pickup: ${coords(ride.pickup)}")
            Text("Destination: ${coords(ride.destination)}")
            Button(onClick = onAccept, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text("Accept ride")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveRideScreen(
    name: String,
    state: DriverUiState,
    onStart: () -> Unit,
    onComplete: () -> Unit
) {
    val ride = state.activeRide ?: return
    val (headline, detail) = when (ride.status) {
        "DRIVER_ASSIGNED" -> "Go to the pickup point" to "When the passenger is in the vehicle, start the trip."
        "IN_PROGRESS" -> "Trip in progress" to "Complete the trip when you reach the destination."
        else -> ride.status to ""
    }
    Scaffold(topBar = { TopAppBar(title = { Text("Active ride") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ActiveRideMap(
                me = state.me,
                pickup = ride.pickup,
                destination = ride.destination,
                inProgress = ride.status == "IN_PROGRESS",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(headline, style = MaterialTheme.typography.titleMedium)
                    if (detail.isNotEmpty()) Text(detail)
                    Text("${ride.rideType} · TZS ${ride.fareTzs}")
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pickup", style = MaterialTheme.typography.labelLarge)
                    Text(coords(ride.pickup))
                    Spacer(Modifier.height(8.dp))
                    Text("Destination", style = MaterialTheme.typography.labelLarge)
                    Text(coords(ride.destination))
                }
            }

            when (ride.status) {
                "DRIVER_ASSIGNED" -> Button(onClick = onStart, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Start trip")
                }
                "IN_PROGRESS" -> Button(onClick = onComplete, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Complete trip")
                }
            }

            state.actionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Signed in as $name", color = Color.Gray)
        }
    }
}

private fun coords(p: Point): String = "%.5f, %.5f".format(p.lat, p.lng)
