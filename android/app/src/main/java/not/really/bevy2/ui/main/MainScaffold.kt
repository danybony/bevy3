package not.really.bevy2.ui.main

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import not.really.bevy2.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import not.really.bevy2.AppContainer
import not.really.bevy2.data.model.Event
import not.really.bevy2.ui.attendees.AttendeesScreen
import not.really.bevy2.ui.common.ChapterLogo
import not.really.bevy2.ui.common.LocalRootVisibilityScope
import not.really.bevy2.ui.common.LocalSharedTransitionScope
import not.really.bevy2.ui.common.isExpandedLayout
import not.really.bevy2.ui.common.isWideLayout
import not.really.bevy2.ui.events.EventsScreen
import not.really.bevy2.ui.stats.StatsScreen
import not.really.bevy2.ui.team.TeamScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// Type-safe routes (navigation-compose + kotlinx.serialization).
@Serializable object EventsRoute
@Serializable object TeamRoute
@Serializable object StatsRoute
@Serializable object HomeRoute
@Serializable data class AttendeesRoute(val eventId: Long, val eventTitle: String, val bannerUrl: String? = null)

private data class TopDest(
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val label: String,
    val route: Any,
    val routeName: String,
)

// NavHost transition lambdas aren't composable, so read the expressive scheme directly.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val Motion = MotionScheme.expressive()

/**
 * Root: the tabbed home and the attendee detail, inside one SharedTransitionLayout
 * so the event image morphs from its card into the detail header. The detail sits
 * outside the tab scaffold, so the bars don't jump mid-transition.
 *
 * On large screens the attendee list is instead the detail pane of the events tab
 * (see [isWideLayout]); [selectedEventId] is that pane's selection.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MainScaffold(container: AppContainer) {
    val rootNav = rememberNavController()
    val wide = isWideLayout()
    var selectedEventId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Unfolded (or resized) while on the full-screen attendee list: show it in the
    // events list-detail instead. The way back (folding) is handled by EventsScreen.
    LaunchedEffect(wide) {
        val entry = rootNav.currentBackStackEntry ?: return@LaunchedEffect
        if (wide && entry.destination.hasRoute<AttendeesRoute>()) {
            selectedEventId = entry.toRoute<AttendeesRoute>().eventId
            rootNav.popBackStack()
        }
    }

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavHost(
                navController = rootNav,
                startDestination = HomeRoute,
                // Plain crossfade: the shared image carries the motion.
                enterTransition = { fadeIn(Motion.defaultEffectsSpec()) },
                exitTransition = { fadeOut(Motion.defaultEffectsSpec()) },
                popEnterTransition = { fadeIn(Motion.defaultEffectsSpec()) },
                popExitTransition = { fadeOut(Motion.defaultEffectsSpec()) },
                // The default predictive-back exit is scaleOut(0.7) with no fade, which shrinks
                // the whole detail screen over the home while the shared image morphs. Crossfade
                // instead so the image alone tracks the back gesture.
                predictivePopEnterTransition = { fadeIn(Motion.defaultEffectsSpec()) },
                predictivePopExitTransition = { fadeOut(Motion.defaultEffectsSpec()) },
            ) {
                composable<HomeRoute> {
                    CompositionLocalProvider(LocalRootVisibilityScope provides this) {
                        HomeTabs(
                            container = container,
                            wide = wide,
                            selectedEventId = selectedEventId,
                            onSelectEvent = { selectedEventId = it },
                            onEventClick = { event ->
                                rootNav.navigate(AttendeesRoute(event.id, event.title, event.croppedBannerUrl))
                            },
                        )
                    }
                }
                composable<AttendeesRoute> { entry ->
                    val route = entry.toRoute<AttendeesRoute>()
                    CompositionLocalProvider(LocalRootVisibilityScope provides this) {
                        AttendeesScreen(
                            container = container,
                            eventId = route.eventId,
                            eventTitle = route.eventTitle,
                            bannerUrl = route.bannerUrl,
                            onBack = { rootNav.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeTabs(
    container: AppContainer,
    wide: Boolean,
    selectedEventId: Long?,
    onSelectEvent: (Long?) -> Unit,
    onEventClick: (Event) -> Unit,
) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val chapter by container.repository.activeChapter.collectAsStateWithLifecycle()
    val chapterInfo by container.repository.chapterInfo.collectAsStateWithLifecycle()
    // Chapter details (logo) for the top bar; failures just keep the initials.
    LaunchedEffect(chapter?.id) { if (chapter != null) container.repository.chapter() }

    val tabs = listOf(
        TopDest(Icons.AutoMirrored.Outlined.EventNote, Icons.AutoMirrored.Filled.EventNote, "Events", EventsRoute, EventsRoute::class.qualifiedName!!),
        TopDest(Icons.Outlined.Groups, Icons.Filled.Groups, "Team", TeamRoute, TeamRoute::class.qualifiedName!!),
        TopDest(Icons.Outlined.Insights, Icons.Filled.Insights, "Stats", StatsRoute, StatsRoute::class.qualifiedName!!),
    )

    val backStack by nav.currentBackStackEntryAsState()
    val currentDest = backStack?.destination
    val currentTab = tabs.firstOrNull { tab -> currentDest?.hierarchy?.any { it.route == tab.routeName } == true } ?: tabs.first()

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    // Phones and foldables keep the bottom bar; expanded windows get a rail on the start side.
    val rail = isExpandedLayout()
    val onTabClick = { tab: TopDest ->
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Row {
        if (rail) {
            WideNavigationRail {
                tabs.forEach { tab ->
                    val selected = tab == currentTab
                    WideNavigationRailItem(
                        railExpanded = false,
                        selected = selected,
                        onClick = { onTabClick(tab) },
                        icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                // The rail already pads for the start inset.
                .then(if (rail) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier),
            topBar = {
                MediumFlexibleTopAppBar(
                    title = { Text(currentTab.label) },
                    subtitle = {
                        Text(chapter?.title ?: stringResource(R.string.app_name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    navigationIcon = {
                        ChapterLogo(
                            name = chapterInfo?.title ?: chapter?.title.orEmpty(),
                            logoUrl = chapterInfo?.logo?.best,
                            size = 40.dp,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    },
                    actions = {
                        IconButton(onClick = { scope.launch { container.repository.logout() } }) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Sign out")
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = {
                if (!rail) {
                    ShortNavigationBar {
                        tabs.forEach { tab ->
                            val selected = tab == currentTab
                            ShortNavigationBarItem(
                                selected = selected,
                                onClick = { onTabClick(tab) },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = nav,
                startDestination = EventsRoute,
                modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
                enterTransition = {
                    fadeIn(Motion.defaultEffectsSpec()) +
                        scaleIn(Motion.defaultSpatialSpec(), initialScale = 0.94f)
                },
                exitTransition = { fadeOut(Motion.fastEffectsSpec()) },
                popEnterTransition = { fadeIn(Motion.defaultEffectsSpec()) },
                popExitTransition = { fadeOut(Motion.fastEffectsSpec()) },
            ) {
                composable<EventsRoute> {
                    EventsScreen(
                        container = container,
                        wide = wide,
                        selectedEventId = selectedEventId,
                        onSelectEvent = onSelectEvent,
                        onEventClick = onEventClick,
                    )
                }
                composable<TeamRoute> { TeamScreen(container, wide = wide) }
                composable<StatsRoute> { StatsScreen(container, expanded = rail) }
            }
        }
    }
}
