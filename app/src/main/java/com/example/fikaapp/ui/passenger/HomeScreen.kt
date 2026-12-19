package com.example.fikaapp.ui.passenger

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.fikaapp.data.location.LocationRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: PassengerViewModel,
    onChooseVehicle: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val locationRepository = remember(context) { LocationRepository(context) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) viewModel.refreshPickup()
    }

    LaunchedEffect(Unit) {
        if (locationRepository.hasLocationPermission()) {
            viewModel.refreshPickup()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fika") },
                actions = { TextButton(onClick = onOpenHistory) { Text("History") } }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            MapPanel(
                pickup = state.pickup,
                destination = state.destination,
                onMapTap = { viewModel.pinDestination(it) },
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = MaterialTheme.shapes.large,
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        state.isLocating -> Text("Finding your location…")
                        state.pickup != null -> Text("Pickup: your current location")
                        else -> Text("Pickup: not available yet")
                    }

                    OutlinedTextField(
                        value = state.query,
                        onValueChange = { viewModel.onQueryChange(it) },
                        label = { Text("Where to?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                    state.searchError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }

                    // Search results while typing.
                    state.suggestions.forEach { suggestion ->
                        TextButton(
                            onClick = { viewModel.selectSuggestion(suggestion) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(suggestion.name)
                                if (suggestion.address.isNotBlank()) {
                                    Text(
                                        suggestion.address,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    // Frequently used destinations when the search box is empty.
                    if (state.query.isBlank() && state.frequentPlaces.isNotEmpty()) {
                        Text("Frequent", style = MaterialTheme.typography.labelMedium)
                        state.frequentPlaces.forEach { place ->
                            AssistChip(
                                onClick = { viewModel.selectFrequentPlace(place) },
                                label = { Text(place.name) }
                            )
                        }
                    }

                    state.destinationError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    state.destination?.let {
                        Text(
                            "Destination: " + (state.destinationName
                                ?: "pinned on the map")
                        )
                    }
                    state.locationMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }

                    if (state.pickup == null && !state.isLocating) {
                        OutlinedButton(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Use my location") }
                    }

                    Button(
                        onClick = onChooseVehicle,
                        enabled = state.pickup != null && state.destination != null,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Choose vehicle") }
                }
            }
        }
    }
}
