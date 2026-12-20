package io.ride.trainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.navigation.compose.rememberNavController
import io.ride.trainer.AppViewModel
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val EDIT = "edit/{id}"
    const val RIDE = "ride/{id}"
    const val NEW = "new"
    const val JUST_RIDE = "just-ride"
    const val HISTORY_RIDE = "history/{id}"
    fun historyRide(id: String) = "history/$id"
    fun edit(id: String) = "edit/$id"
    fun ride(id: String) = "ride/$id"
}

/** HIST-14: labels for the pager's pages, left to right. */
private val TABS = listOf("Programs", "History", "Calendar", "Devices")
private const val DEVICES_PAGE = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideNavHost() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            // HIST-11: home, history list, history calendar and devices are side-by-side pages.
            val pager = rememberPagerState(pageCount = { TABS.size })
            val scope = rememberCoroutineScope()
            // BIKE-14: which Devices panel is showing; the home status icons (BIKE-15) pick it.
            var panel by rememberSaveable { mutableStateOf(DevicePanel.Bike) }
            val toDevices: (DevicePanel) -> Unit = { panel = it; scope.launch { pager.animateScrollToPage(DEVICES_PAGE) } }
            BackHandler(enabled = pager.currentPage != 0) { scope.launch { pager.animateScrollToPage(0) } }
            Scaffold(
                topBar = {
                    // HIST-14: tabs name the pages and replace their title bars. LOOK-9, LOOK-11: over the skyline.
                    ForestHeader {
                        PrimaryTabRow(
                            selectedTabIndex = pager.currentPage,
                            containerColor = Color.Transparent,
                            contentColor = Palette.text,
                            indicator = {
                                TabRowDefaults.PrimaryIndicator(
                                    Modifier.tabIndicatorOffset(pager.currentPage, matchContentSize = true),
                                    width = Dp.Unspecified,
                                    color = Palette.accentBright,
                                )
                            },
                            divider = { HorizontalDivider(color = Palette.line) },
                        ) {
                            TABS.forEachIndexed { i, label ->
                                Tab(
                                    selected = pager.currentPage == i,
                                    onClick = { scope.launch { pager.animateScrollToPage(i) } },
                                    text = { Text(label, style = MaterialTheme.typography.titleSmall) },
                                    selectedContentColor = Palette.text,
                                    unselectedContentColor = Palette.text,
                                )
                            }
                        }
                    }
                },
            ) { pad ->
                HorizontalPager(
                    state = pager,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.padding(pad).consumeWindowInsets(pad),
                ) { page ->
                    when (page) {
                        0 -> HomeScreen(
                            vm = vm,
                            onRide = { nav.navigate(Routes.ride(it)) },
                            onEdit = { nav.navigate(Routes.edit(it)) },
                            onDevices = { toDevices(DevicePanel.Bike) },
                            onHeartRate = { toDevices(DevicePanel.HeartRate) },
                        )
                        1 -> HistoryScreen(vm = vm, onOpen = { nav.navigate(Routes.historyRide(it)) })
                        2 -> HistoryCalendarScreen(vm = vm, onOpen = { nav.navigate(Routes.historyRide(it)) })
                        else -> DevicesScreen(
                            vm = vm,
                            panel = panel,
                            onPanel = { panel = it },
                            active = pager.currentPage == DEVICES_PAGE,
                        )
                    }
                }
            }
        }
        composable(Routes.HISTORY_RIDE) { entry ->
            HistoryDetailScreen(vm = vm, rideId = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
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
