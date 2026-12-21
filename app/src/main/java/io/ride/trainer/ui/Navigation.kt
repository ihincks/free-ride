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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.height
import androidx.navigation.compose.rememberNavController
import io.ride.trainer.AppViewModel
import io.ride.trainer.ride.RideStatus
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val EDIT = "edit/{id}"
    const val RIDE = "ride/{id}"
    const val RIDE_PLAN = "ride-plan/{run}/{key}"
    const val NEW = "new"
    const val FREE_RIDE = "free-ride"
    const val HISTORY_RIDE = "history/{id}"
    const val PLAN = "plan/{id}"
    const val PLAN_DRAFT = "plan-draft"
    const val PLAN_EDIT = "plan-edit"
    const val PLAN_WORKOUT = "plan-workout/{week}/{day}/{new}"
    const val GENERATE = "generate/{from}"
    const val PREVIEW = "preview"
    fun historyRide(id: String) = "history/$id"
    fun edit(id: String) = "edit/$id"
    fun ride(id: String) = "ride/$id"
    /** RIDE-20: [key] is the plan day's key (PLAN-28). */
    fun ridePlan(run: String, key: String) = "ride-plan/$run/$key"
    fun plan(id: String) = "plan/$id"
    fun planWorkout(week: Int, day: Int, new: Boolean) = "plan-workout/$week/$day/$new"
    fun generate(from: String?) = "generate/${from ?: "none"}"
}

/** HOME-2: labels for the pager's pages, left to right. */
private val TABS = listOf("Home", "Plan", "Calendar", "Stats", "Devices")
private const val PLANS_PAGE = 1
private const val DEVICES_PAGE = 4
private val TAB_LABEL_PADDING = 4.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideNavHost() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    val rideDay: (String, String) -> Unit = { run, key -> nav.navigate(Routes.ridePlan(run, key)) }
    // PLAN-32: a tapped reminder opens the day's preview, or Home.
    val reminderTap by vm.reminderTap.collectAsState()
    var toHome by remember { mutableStateOf(false) }
    LaunchedEffect(reminderTap) {
        val tap = reminderTap ?: return@LaunchedEffect
        vm.reminderTap.value = null
        // A ride in progress isn't left for the reminder.
        val status = vm.session.state.value.status
        if (status == RideStatus.Running || status == RideStatus.Paused) return@LaunchedEffect
        val preview = vm.openReminder(tap)
        nav.popBackStack(Routes.HOME, inclusive = false)
        if (preview) nav.navigate(Routes.PREVIEW) else toHome = true
    }
    // RIDE-37: a new activity (after the picture-in-picture window closed it) goes back to a ride still on.
    // The ride screen only starts a ride when none is on, so the route's id doesn't matter here.
    LaunchedEffect(Unit) {
        if (vm.rideShowing && nav.currentDestination?.route == Routes.HOME) nav.navigate(Routes.ride(Routes.FREE_RIDE))
    }
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            // HOME-2: home, plans, history, stats and devices are side-by-side pages.
            val pager = rememberPagerState(pageCount = { TABS.size })
            val scope = rememberCoroutineScope()
            // BIKE-14: which Devices panel is showing; the home status icons (BIKE-15) pick it.
            var panel by rememberSaveable { mutableStateOf(DevicePanel.Bike) }
            val toDevices: (DevicePanel) -> Unit = { panel = it; scope.launch { pager.animateScrollToPage(DEVICES_PAGE) } }
            BackHandler(enabled = pager.currentPage != 0) { scope.launch { pager.animateScrollToPage(0) } }
            LaunchedEffect(toHome) { if (toHome) { pager.scrollToPage(0); toHome = false } } // PLAN-32
            Scaffold(
                topBar = {
                    // HOME-2: tabs name the pages and replace their title bars. LOOK-9, LOOK-11: over the skyline.
                    val tabStyle = MaterialTheme.typography.titleSmall
                    val measurer = rememberTextMeasurer()
                    val density = LocalDensity.current
                    val tabLabelWidths = remember(tabStyle, density) {
                        TABS.map { with(density) { measurer.measure(it, tabStyle, maxLines = 1).size.width.toDp() } }
                    }
                    ForestHeader {
                        PrimaryTabRow(
                            selectedTabIndex = pager.currentPage,
                            containerColor = Color.Transparent,
                            contentColor = Palette.text,
                            indicator = {
                                // LOOK-9: as wide as the label. Material's matchContentSize assumes its own 16 dp
                                // label padding, which five tabs don't have room for, so the width is measured here.
                                TabRowDefaults.PrimaryIndicator(
                                    Modifier.tabIndicatorOffset(pager.currentPage, matchContentSize = false),
                                    width = tabLabelWidths.getOrElse(pager.currentPage) { Dp.Unspecified },
                                    color = Palette.accentBright,
                                )
                            },
                            divider = { HorizontalDivider(color = Palette.line) },
                        ) {
                            TABS.forEachIndexed { i, label ->
                                // HOME-2: five tabs share the width; tight padding keeps each label on one line.
                                Tab(
                                    selected = pager.currentPage == i,
                                    onClick = { scope.launch { pager.animateScrollToPage(i) } },
                                    modifier = Modifier.height(48.dp),
                                    selectedContentColor = Palette.text,
                                    unselectedContentColor = Palette.text,
                                ) {
                                    Text(
                                        label,
                                        style = tabStyle,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = TAB_LABEL_PADDING),
                                    )
                                }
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
                            onFreeRide = { nav.navigate(Routes.ride(Routes.FREE_RIDE)) },
                            onRide = { nav.navigate(Routes.ride(it)) },
                            onEdit = { nav.navigate(Routes.edit(it)) },
                            onPlanDay = rideDay,
                            onPreview = { nav.navigate(Routes.PREVIEW) },
                            onPlans = { scope.launch { pager.animateScrollToPage(PLANS_PAGE) } },
                            onGenerate = { nav.navigate(Routes.generate(null)) },
                            onNewBlank = { vm.editPlan(null); nav.navigate(Routes.PLAN_EDIT) },
                            onDevices = { toDevices(DevicePanel.Bike) },
                            onHeartRate = { toDevices(DevicePanel.HeartRate) },
                        )
                        1 -> PlansScreen(
                            vm = vm,
                            onOpenPlan = { nav.navigate(Routes.plan(it)) },
                            onRideDay = rideDay,
                            onGenerate = { nav.navigate(Routes.generate(null)) },
                            onNewBlank = { vm.editPlan(null); nav.navigate(Routes.PLAN_EDIT) },
                            onPreview = { nav.navigate(Routes.PREVIEW) },
                        )
                        2 -> HistoryTab(
                            vm = vm, onOpen = { nav.navigate(Routes.historyRide(it)) }, onRideDay = rideDay,
                            onPreview = { nav.navigate(Routes.PREVIEW) },
                        )
                        3 -> StatsScreen(vm = vm) // STAT-1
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
            EditorScreen(existing = vm.workouts.get(id), onSave = vm.workouts::save, onDone = { nav.popBackStack() })
        }
        composable(Routes.RIDE) { entry ->
            val id = entry.arguments?.getString("id") ?: Routes.FREE_RIDE
            RideScreen(
                vm = vm,
                start = { vm.session.start(if (id == Routes.FREE_RIDE) null else vm.workouts.get(id)) },
                onExit = { nav.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.RIDE_PLAN) { entry ->
            val run = entry.arguments?.getString("run").orEmpty()
            val key = entry.arguments?.getString("key").orEmpty()
            // RIDE-20
            RideScreen(vm = vm, start = { vm.startPlanDay(run, key) }, onExit = { nav.popBackStack(Routes.HOME, inclusive = false) })
        }
        composable(Routes.PLAN) { entry ->
            PlanDetailScreen(
                vm = vm,
                planId = entry.arguments?.getString("id").orEmpty(),
                onBack = { nav.popBackStack() },
                onEdit = { id -> vm.editPlan(vm.plans.get(id)); nav.navigate(Routes.PLAN_EDIT) },
                onMakeAgain = { id -> nav.navigate(Routes.generate(id)) },
                onRideDay = rideDay,
                onPreview = { nav.navigate(Routes.PREVIEW) },
            )
        }
        composable(Routes.PLAN_DRAFT) {
            // PLAN-14: a generated plan, before it's saved.
            PlanDetailScreen(
                vm = vm,
                planId = null,
                onBack = { nav.popBackStack() },
                onEdit = {},
                onMakeAgain = {},
                onRideDay = rideDay,
                onPreview = { nav.navigate(Routes.PREVIEW) },
                onChangeAnswers = { nav.popBackStack() },
                onSaved = { id ->
                    nav.popBackStack(Routes.HOME, inclusive = false)
                    nav.navigate(Routes.plan(id))
                },
            )
        }
        composable(Routes.GENERATE) { entry ->
            val from = entry.arguments?.getString("from")?.let { vm.plans.get(it)?.answers }
            GeneratorScreen(vm = vm, from = from, onMade = { nav.navigate(Routes.PLAN_DRAFT) }, onBack = { nav.popBackStack() })
        }
        composable(Routes.PREVIEW) {
            WorkoutPreviewScreen(
                vm = vm,
                onRide = rideDay,
                onRideWorkout = { nav.navigate(Routes.ride(it)) }, // HOME-5
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.PLAN_EDIT) {
            PlanEditorScreen(
                vm = vm,
                onEditDay = { w, d, new -> nav.navigate(Routes.planWorkout(w, d, new)) },
                onDone = { nav.popBackStack() },
            )
        }
        composable(Routes.PLAN_WORKOUT) { entry ->
            // PLAN-13: the workout editor on one day's own copy (PLAN-2).
            val w = entry.arguments?.getString("week")?.toIntOrNull() ?: 0
            val d = entry.arguments?.getString("day")?.toIntOrNull() ?: 0
            val new = entry.arguments?.getString("new") == "true"
            val existing = if (new) null else vm.planDraft.value?.weeks?.getOrNull(w)?.day(d)
            EditorScreen(
                existing = existing,
                onSave = { workout -> vm.planDraft.value = vm.planDraft.value?.withDay(w, d, workout) },
                onDone = { nav.popBackStack() },
            )
        }
    }
}
