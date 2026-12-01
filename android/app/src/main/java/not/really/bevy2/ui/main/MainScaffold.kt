package not.really.bevy2.ui.main

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.annotation.StringRes
import not.really.bevy2.ui.common.UiText
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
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
import not.really.bevy2.ui.events.EventFormScreen
import not.really.bevy2.ui.events.EventsScreen
import not.really.bevy2.ui.events.changesSavedMessage
import not.really.bevy2.ui.events.draftSavedMessage
import not.really.bevy2.ui.stats.StatsScreen
import not.really.bevy2.ui.team.TeamScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// Type-safe routes (navigation-compose + kotlinx.serialization).
@Serializable object EventsRoute
@Serializable object TeamRoute
@Serializable object StatsRoute
@Serializable object HomeRoute
@Serializable object CreateEventRoute
@Serializable data class EditEventRoute(val eventId: Long)
@Serializable data class AttendeesRoute(val eventId: Long, val eventTitle: String, val bannerUrl: String? = null)

private data class TopDest(
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    @StringRes val label: Int,
    val route: Any,
    val routeName: String,
)

/** Results the edit form leaves on the attendee screen's back-stack entry (the saved title). */
private const val EVENT_TITLE_KEY = "eventTitle"
private const val SAVED_TITLE_KEY = "savedTitle"

// NavHost transition lambdas aren't composable, so read the expressive scheme directly.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val Motion = MotionScheme.expressive()

/**
 * Root: the tabbed home and the attendee detail, inside one SharedTransitionLayout
 * so the event image morphs from its card into the detail header. The detail sits
 * outside the tab scaffold, so the bars don't jump mid-transition.
 *
 * On large screens the attendee list is instead the detail pane of the events tab
 * (see [isWideLayout]); [selectedEventId] is that pane's selection. The new-event
 * and edit forms work the same way: root destinations on phones, the detail pane
 * while [creatingEvent] / [editingEventId] on large screens.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MainScaffold(container: AppContainer) {
    val rootNav = rememberNavController()
    val wide = isWideLayout()
    var selectedEventId by rememberSaveable { mutableStateOf<Long?>(null) }
    var creatingEvent by rememberSaveable { mutableStateOf(false) }
    var editingEventId by rememberSaveable { mutableStateOf<Long?>(null) }
    /** One-off snackbar for the events tab (e.g. after creating an event full screen). */
    var eventsMessage by remember { mutableStateOf<UiText?>(null) }
    /** Bumped after an edit on a phone, so the events list shows the new title / date. */
    var eventsRefreshKey by remember { mutableStateOf(0) }
    val role by container.repository.chapterRole.collectAsStateWithLifecycle()
    val chapter by container.repository.activeChapter.collectAsStateWithLifecycle()

    // The role can change after sign-in, so re-read it whenever the app comes back. Here at
    // the root because full-screen destinations replace the tabs.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, chapter?.id) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { container.repository.refreshChapterRole() }
    }
    // The role can change while the app is in use: close any event form it no longer allows.
    LaunchedEffect(role) {
        if (role?.canManageEvents != false) return@LaunchedEffect
        creatingEvent = false
        editingEventId = null
        val destination = rootNav.currentBackStackEntry?.destination ?: return@LaunchedEffect
        if (destination.hasRoute<CreateEventRoute>() || destination.hasRoute<EditEventRoute>()) rootNav.popBackStack()
    }

    // Unfolded (or resized) while on a full-screen attendee list or new-event form: show it
    // in the events list-detail instead. The way back (folding) is handled by EventsScreen.
    LaunchedEffect(wide) {
        val entry = rootNav.currentBackStackEntry ?: return@LaunchedEffect
        if (!wide) return@LaunchedEffect
        when {
            entry.destination.hasRoute<AttendeesRoute>() -> {
                selectedEventId = entry.toRoute<AttendeesRoute>().eventId
                rootNav.popBackStack()
            }
            entry.destination.hasRoute<CreateEventRoute>() -> {
                creatingEvent = true
                rootNav.popBackStack()
            }
            // Home → attendees → edit: both become the pane's selection + edit form.
            entry.destination.hasRoute<EditEventRoute>() -> {
                val id = entry.toRoute<EditEventRoute>().eventId
                selectedEventId = id
                editingEventId = id
                rootNav.popBackStack<HomeRoute>(inclusive = false)
            }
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
                            creatingEvent = creatingEvent,
                            onCreatingEventChange = { creatingEvent = it },
                            onCreateEvent = { rootNav.navigate(CreateEventRoute) },
                            editingEventId = editingEventId,
                            onEditingEventChange = { editingEventId = it },
                            onEditEvent = { rootNav.navigate(EditEventRoute(it)) },
                            eventsRefreshKey = eventsRefreshKey,
                            eventsMessage = eventsMessage,
                            onEventsMessageShown = { eventsMessage = null },
                        )
                    }
                }
                composable<CreateEventRoute> {
                    EventFormScreen(
                        container = container,
                        eventId = null,
                        embedded = false,
                        onClose = { rootNav.popBackStack() },
                        onSaved = { title ->
                            eventsMessage = draftSavedMessage(title)
                            rootNav.popBackStack()
                        },
                    )
                }
                composable<EditEventRoute> { entry ->
                    EventFormScreen(
                        container = container,
                        eventId = entry.toRoute<EditEventRoute>().eventId,
                        embedded = false,
                        onClose = { rootNav.popBackStack() },
                        onSaved = { title ->
                            // The attendee screen below shows the new title and the confirmation.
                            rootNav.previousBackStackEntry?.savedStateHandle?.apply {
                                set(EVENT_TITLE_KEY, title)
                                set(SAVED_TITLE_KEY, title)
                            }
                            eventsRefreshKey++
                            rootNav.popBackStack()
                        },
                    )
                }
                composable<AttendeesRoute> { entry ->
                    val route = entry.toRoute<AttendeesRoute>()
                    val title by entry.savedStateHandle.getStateFlow(EVENT_TITLE_KEY, route.eventTitle).collectAsStateWithLifecycle()
                    val savedTitle by entry.savedStateHandle.getStateFlow<String?>(SAVED_TITLE_KEY, null).collectAsStateWithLifecycle()
                    CompositionLocalProvider(LocalRootVisibilityScope provides this) {
                        AttendeesScreen(
                            container = container,
                            eventId = route.eventId,
                            eventTitle = title,
                            bannerUrl = route.bannerUrl,
                            onBack = { rootNav.popBackStack() },
                            onEdit = { rootNav.navigate(EditEventRoute(route.eventId)) },
                            message = savedTitle?.let(::changesSavedMessage),
                            onMessageShown = { entry.savedStateHandle[SAVED_TITLE_KEY] = null },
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
    creatingEvent: Boolean,
    onCreatingEventChange: (Boolean) -> Unit,
    onCreateEvent: () -> Unit,
    editingEventId: Long?,
    onEditingEventChange: (Long?) -> Unit,
    onEditEvent: (Long) -> Unit,
    eventsRefreshKey: Int,
    eventsMessage: UiText?,
    onEventsMessageShown: () -> Unit,
) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val chapter by container.repository.activeChapter.collectAsStateWithLifecycle()
    val chapterInfo by container.repository.chapterInfo.collectAsStateWithLifecycle()
    val memberships by container.repository.memberships.collectAsStateWithLifecycle()
    // On more than one chapter team: the logo and chapter name open the chapter switcher.
    val canSwitchChapter = memberships.size > 1
    var showChapters by rememberSaveable { mutableStateOf(false) }
    val switchChapterLabel = stringResource(R.string.chapter_switch)
    val openChapters = Modifier.clickable(
        enabled = canSwitchChapter,
        onClickLabel = switchChapterLabel,
        role = Role.Button,
    ) { showChapters = true }
    // Chapter details (logo) for the top bar; failures just keep the initials.
    LaunchedEffect(chapter?.id) { if (chapter != null) container.repository.chapter() }
    val role by container.repository.chapterRole.collectAsStateWithLifecycle()
    // Until the role is known, only what every role can see.
    val seesTeam = role?.seesTeam == true
    val seesStats = role?.seesStats == true

    val eventsTab = TopDest(Icons.AutoMirrored.Outlined.EventNote, Icons.AutoMirrored.Filled.EventNote, R.string.tab_events, EventsRoute, EventsRoute::class.qualifiedName!!)
    val tabs = buildList {
        add(eventsTab)
        if (seesTeam) add(TopDest(Icons.Outlined.Groups, Icons.Filled.Groups, R.string.tab_team, TeamRoute, TeamRoute::class.qualifiedName!!))
        if (seesStats) add(TopDest(Icons.Outlined.Insights, Icons.Filled.Insights, R.string.tab_stats, StatsRoute, StatsRoute::class.qualifiedName!!))
    }

    val backStack by nav.currentBackStackEntryAsState()
    val currentDest = backStack?.destination
    val currentTab = tabs.firstOrNull { tab -> currentDest?.hierarchy?.any { it.route == tab.routeName } == true } ?: tabs.first()
    // Left on a tab the role no longer includes (restored state, or the role just changed).
    val onHiddenTab = currentDest != null && tabs.none { tab -> currentDest.hierarchy.any { it.route == tab.routeName } }
    LaunchedEffect(onHiddenTab) { if (onHiddenTab) nav.popBackStack<EventsRoute>(inclusive = false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    // Phones and foldables keep the bottom bar; expanded windows get a rail on the start side.
    val rail = isExpandedLayout()
    // With a single tab there's nothing to switch to.
    val showTabs = tabs.size > 1
    val onTabClick = { tab: TopDest ->
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showChapters) {
        ChapterSwitcherSheet(
            memberships = memberships,
            activeChapterId = chapter?.id,
            onSelect = { m -> scope.launch { container.repository.selectChapter(m.chapter.id, m.chapter.title) } },
            onDismiss = { showChapters = false },
        )
    }

    Row {
        if (rail && showTabs) {
            WideNavigationRail {
                tabs.forEach { tab ->
                    val selected = tab == currentTab
                    WideNavigationRailItem(
                        railExpanded = false,
                        selected = selected,
                        onClick = { onTabClick(tab) },
                        icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                // The rail already pads for the start inset.
                .then(if (rail && showTabs) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier),
            topBar = {
                MediumFlexibleTopAppBar(
                    title = { Text(stringResource(currentTab.label)) },
                    subtitle = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clip(MaterialTheme.shapes.small).then(openChapters),
                        ) {
                            Text(
                                chapter?.title ?: stringResource(R.string.app_name),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (canSwitchChapter) Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                    },
                    navigationIcon = {
                        ChapterLogo(
                            name = chapterInfo?.title ?: chapter?.title.orEmpty(),
                            logoUrl = chapterInfo?.logo?.best,
                            size = 40.dp,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .clip(CircleShape)
                                .then(openChapters)
                                .padding(4.dp),
                        )
                    },
                    actions = {
                        IconButton(onClick = { scope.launch { container.repository.logout() } }) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = stringResource(R.string.sign_out))
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = {
                if (!rail && showTabs) {
                    ShortNavigationBar {
                        tabs.forEach { tab ->
                            val selected = tab == currentTab
                            ShortNavigationBarItem(
                                selected = selected,
                                onClick = { onTabClick(tab) },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.label)) },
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
                        creatingEvent = creatingEvent,
                        onCreatingEventChange = onCreatingEventChange,
                        onCreateEvent = onCreateEvent,
                        editingEventId = editingEventId,
                        onEditingEventChange = onEditingEventChange,
                        onEditEvent = onEditEvent,
                        refreshKey = eventsRefreshKey,
                        message = eventsMessage,
                        onMessageShown = onEventsMessageShown,
                    )
                }
                composable<TeamRoute> { if (seesTeam) TeamScreen(container, wide = wide) }
                composable<StatsRoute> { if (seesStats) StatsScreen(container, expanded = rail) }
            }
        }
    }
}
