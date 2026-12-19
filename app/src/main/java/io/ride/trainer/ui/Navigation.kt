package io.ride.trainer.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.ride.trainer.AppViewModel

object Routes {
    const val HOME = "home"
    const val DEVICES = "devices"
    const val HEART_RATE = "heart-rate"
    const val EDIT = "edit/{id}"
    const val RIDE = "ride/{id}"
    const val NEW = "new"
    const val JUST_RIDE = "just-ride"
    const val HISTORY = "history"
    const val HISTORY_RIDE = "history/{id}"
    fun historyRide(id: String) = "history/$id"
    fun edit(id: String) = "edit/$id"
    fun ride(id: String) = "ride/$id"
}

@Composable
fun RideNavHost() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                vm = vm,
                onRide = { nav.navigate(Routes.ride(it)) },
                onEdit = { nav.navigate(Routes.edit(it)) },
                onDevices = { nav.navigate(Routes.DEVICES) },
                onHeartRate = { nav.navigate(Routes.HEART_RATE) },
                onHistory = { nav.navigate(Routes.HISTORY) },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(vm = vm, onOpen = { nav.navigate(Routes.historyRide(it)) }, onBack = { nav.popBackStack() })
        }
        composable(Routes.HISTORY_RIDE) { entry ->
            HistoryDetailScreen(vm = vm, rideId = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
        }
        composable(Routes.DEVICES) {
            DevicesScreen(vm = vm, onBack = { nav.popBackStack() })
        }
        composable(Routes.HEART_RATE) {
            HeartRateScreen(vm = vm, onBack = { nav.popBackStack() })
        }
        composable(Routes.EDIT) { entry ->
            val id = entry.arguments?.getString("id") ?: Routes.NEW
            EditorScreen(vm = vm, programId = id, onDone = { nav.popBackStack() })
        }
        composable(Routes.RIDE) { entry ->
            val id = entry.arguments?.getString("id") ?: Routes.JUST_RIDE
            RideScreen(vm = vm, programId = id, onExit = { nav.popBackStack(Routes.HOME, inclusive = false) })
        }
    }
}
