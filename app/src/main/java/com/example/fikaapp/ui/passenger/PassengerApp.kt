package com.example.fikaapp.ui.passenger

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.fikaapp.data.account.PassengerAccountStore
import com.example.fikaapp.data.history.RideHistoryStore
import com.example.fikaapp.data.location.LocationRepository
import com.example.fikaapp.data.places.FrequentPlacesStore
import com.example.fikaapp.data.places.PlaceSearchRepository
import com.example.fikaapp.data.ride.BackendRideRepository

object Routes {
    const val REGISTER = "register"
    const val HOME = "home"
    const val VEHICLE = "vehicle"
    const val FINDING = "finding"
    const val TRIP = "trip"
    const val HISTORY = "history"
}

@Composable
fun PassengerApp() {
    val context = LocalContext.current.applicationContext
    val viewModel: PassengerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                PassengerViewModel(
                    locationRepository = LocationRepository(context),
                    rideRepository = BackendRideRepository(context),
                    placeSearch = PlaceSearchRepository(context),
                    frequentStore = FrequentPlacesStore(context),
                    historyStore = RideHistoryStore(context)
                )
            }
        }
    )
    val navController = rememberNavController()
    // Registration is shown only when no account is saved on this device.
    val startDestination = remember {
        if (PassengerAccountStore(context).load() == null) Routes.REGISTER else Routes.HOME
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.REGISTER) {
            RegistrationScreen(
                onRegistered = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.REGISTER) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onChooseVehicle = { navController.navigate(Routes.VEHICLE) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) }
            )
        }
        composable(Routes.VEHICLE) {
            VehicleSelectionScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onRequest = {
                    navController.navigate(Routes.FINDING)
                }
            )
        }
        composable(Routes.FINDING) {
            FindingDriverScreen(
                viewModel = viewModel,
                onDriverFound = {
                    navController.navigate(Routes.TRIP) {
                        popUpTo(Routes.HOME)
                    }
                },
                onCancel = { navController.popBackStack() }
            )
        }
        composable(Routes.TRIP) {
            ActiveTripScreen(
                viewModel = viewModel,
                onFinished = {
                    viewModel.resetBooking()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
