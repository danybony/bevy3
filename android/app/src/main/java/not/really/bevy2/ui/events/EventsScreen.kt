package not.really.bevy2.ui.events

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import not.really.bevy2.R
import not.really.bevy2.ui.common.UiText
import not.really.bevy2.ui.common.asString
import not.really.bevy2.ui.common.eventStatusLabel
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import coil.request.ImageRequest
import not.really.bevy2.AppContainer
import not.really.bevy2.data.BevyRepository
import not.really.bevy2.data.model.Event
import not.really.bevy2.ui.attendees.AttendeesScreen
import not.really.bevy2.ui.common.CardImageCorners
import not.really.bevy2.ui.common.HeroImageCorners
import not.really.bevy2.ui.common.eventBannerCacheKey
import not.really.bevy2.ui.common.sharedEventImage
import not.really.bevy2.ui.common.sharedEventTitle
import not.really.bevy2.ui.common.DateBadge
import not.really.bevy2.ui.common.EmptyState
import not.really.bevy2.ui.common.EventDate
import not.really.bevy2.ui.common.FullScreenError
import not.really.bevy2.ui.common.FullScreenLoading
import not.really.bevy2.ui.common.ListDetailPanes
import not.really.bevy2.ui.common.LocalSharedTransitionScope
import not.really.bevy2.ui.common.ShapedIcon
import not.really.bevy2.ui.common.ProgressWave
import not.really.bevy2.ui.common.UiState
import not.really.bevy2.ui.common.animateCountFromZero
import not.really.bevy2.ui.common.animateFillFromZero
import not.really.bevy2.ui.common.toUiText
import not.really.bevy2.ui.theme.ExpressiveShapes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EventsViewModel(private val repo: BevyRepository) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<Event>>>(UiState.Loading)
    val state = _state.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    private val serverCanCreate = MutableStateFlow(false)

    /** The role allows it and the chapter grants `event.add`: shows the new-event button. */
    val canCreate = combine(repo.chapterRole, serverCanCreate) { role, server -> role?.canManageEvents == true && server }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        load()
        viewModelScope.launch {
            repo.myPermissions().onSuccess { perms -> serverCanCreate.value = "add" in perms["event"].orEmpty() }
        }
    }

    fun load(isRefresh: Boolean = false) {
        if (isRefresh) _refreshing.value = true else _state.value = UiState.Loading
        viewModelScope.launch {
            repo.events(checkinOnly = true)
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { if (!isRefresh) _state.value = UiState.Error(it.toUiText()) }
            _refreshing.value = false
        }
    }
}

/**
 * Check-in events. On phones a tap opens the attendee list full screen ([onEventClick]);
 * on large screens ([wide]) it's a list-detail with the attendees of [selectedEventId]
 * next to the list.
 *
 * The new-event button opens the form full screen on phones ([onCreateEvent]); on large
 * screens the form takes the detail pane while [creatingEvent]. Editing works the same
 * way, from the attendee header: [onEditEvent] on phones, [editingEventId] in the pane.
 * [refreshKey] changes when an event was created or edited elsewhere.
 */
@Composable
fun EventsScreen(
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
    refreshKey: Int,
    message: UiText?,
    onMessageShown: () -> Unit,
) {
    val vm: EventsViewModel = viewModel(
        factory = viewModelFactory { initializer { EventsViewModel(container.repository) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val canCreate by vm.canCreate.collectAsStateWithLifecycle()
    val events = (state as? UiState.Success)?.data
    val selected = events?.firstOrNull { it.id == selectedEventId }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    // Folded (or resized down) with an event in the detail pane: carry on in the full-screen
    // attendee list, and in its edit form if that was open (the form state is kept).
    LaunchedEffect(wide, selected) {
        if (!wide && selected != null) {
            val editing = editingEventId == selected.id
            onSelectEvent(null)
            onEditingEventChange(null)
            onEventClick(selected)
            if (editing) onEditEvent(selected.id)
        }
    }
    LaunchedEffect(refreshKey) { if (refreshKey > 0) vm.load(isRefresh = true) }
    // Same for a half-filled new event: it continues full screen (the form state is kept).
    LaunchedEffect(wide, creatingEvent) {
        if (!wide && creatingEvent) {
            onCreatingEventChange(false)
            onCreateEvent()
        }
    }
    LaunchedEffect(message) {
        message?.let {
            onMessageShown()
            snackbar.showSnackbar(it.asString(resources))
        }
    }

    val showCreateButton = canCreate && events != null && !(wide && creatingEvent)
    val list: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) {
            when (val s = state) {
                is UiState.Loading -> FullScreenLoading()
                is UiState.Error -> FullScreenError(s.message, onRetry = { vm.load() })
                is UiState.Success -> EventList(
                    events = s.data,
                    selectedId = if (wide && !creatingEvent) selectedEventId else null,
                    refreshing = refreshing,
                    onRefresh = { vm.load(isRefresh = true) },
                    onEventClick = if (wide) {
                        { event -> onCreatingEventChange(false); onEditingEventChange(null); onSelectEvent(event.id) }
                    } else {
                        onEventClick
                    },
                    // Room for the button below the last card.
                    bottomPadding = if (showCreateButton) 104.dp else 24.dp,
                )
            }
            // In the list itself, so on large screens it stays clear of the detail pane's buttons.
            if (showCreateButton) {
                MediumExtendedFloatingActionButton(
                    onClick = { if (wide) { onEditingEventChange(null); onCreatingEventChange(true) } else onCreateEvent() },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.events_new)) },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (!wide) {
                list()
            } else {
                // Card and pane show the same event side by side, so no shared-element morph here.
                CompositionLocalProvider(LocalSharedTransitionScope provides null) {
                    ListDetailPanes(
                        list = list,
                        detail = {
                            val paneModifier = Modifier.padding(end = 16.dp, top = 8.dp, bottom = 16.dp)
                            when {
                                creatingEvent -> EventFormScreen(
                                    container = container,
                                    eventId = null,
                                    embedded = true,
                                    onClose = { onCreatingEventChange(false) },
                                    onSaved = { title ->
                                        onCreatingEventChange(false)
                                        scope.launch { snackbar.showSnackbar(draftSavedMessage(title).asString(resources)) }
                                    },
                                    modifier = paneModifier,
                                )
                                selected != null && editingEventId == selected.id -> EventFormScreen(
                                    container = container,
                                    eventId = selected.id,
                                    embedded = true,
                                    onClose = { onEditingEventChange(null) },
                                    onSaved = { title ->
                                        onEditingEventChange(null)
                                        // New title / date on the card and the attendee header.
                                        vm.load(isRefresh = true)
                                        scope.launch { snackbar.showSnackbar(changesSavedMessage(title).asString(resources)) }
                                    },
                                    modifier = paneModifier,
                                )
                                selected == null -> EmptyState(
                                    title = stringResource(R.string.events_select_title),
                                    message = stringResource(R.string.events_select_message),
                                    icon = Icons.Outlined.TouchApp,
                                )
                                // Fresh screen state (header, sheets) per event.
                                else -> key(selected.id) {
                                    AttendeesScreen(
                                        container = container,
                                        eventId = selected.id,
                                        eventTitle = selected.title,
                                        bannerUrl = selected.croppedBannerUrl,
                                        onBack = null,
                                        modifier = paneModifier,
                                        onEdit = { onCreatingEventChange(false); onEditingEventChange(selected.id) },
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventList(
    events: List<Event>,
    selectedId: Long?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onEventClick: (Event) -> Unit,
    bottomPadding: Dp,
) {
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (events.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = stringResource(R.string.events_empty_title),
                        message = stringResource(R.string.events_empty_message),
                        icon = Icons.Outlined.EventBusy,
                        modifier = Modifier.height(360.dp),
                    )
                }
            }
            items(events, key = { it.id }) { event ->
                EventCard(event, selected = event.id == selectedId, onClick = { onEventClick(event) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EventCard(event: Event, selected: Boolean, onClick: () -> Unit) {
    val date = EventDate.parse(event.startDate)
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        // Selection only exists in the list-detail layout.
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(144.dp)
                .padding(8.dp)
                .sharedEventImage(event.id, own = CardImageCorners, other = HeroImageCorners)
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            if (event.croppedBannerUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(event.croppedBannerUrl)
                        .memoryCacheKey(eventBannerCacheKey(event.id))
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ShapedIcon(
                    Icons.Outlined.Event,
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                    size = 72.dp,
                    shape = ExpressiveShapes.SoftBurst,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            event.status?.let { StatusPill(it, Modifier.align(Alignment.TopEnd).padding(10.dp)) }
        }

        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DateBadge(date)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    event.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedEventTitle(event.id),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (event.isVirtual) {
                        Icon(
                            Icons.Outlined.Videocam,
                            contentDescription = stringResource(R.string.events_virtual),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        listOfNotNull(event.eventTypeTitle, date?.time).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val registered = event.registeredCount
            if (registered != null) {
                // Live check-in progress: counts up, fills from zero and keeps a moving wave.
                val checkedIn = animateCountFromZero(event.checkinCount ?: 0)
                val fill = animateFillFromZero(event.checkInRate ?: 0f)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "$checkedIn",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            stringResource(R.string.checked_in_of, registered),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                    LinearWavyProgressIndicator(
                        progress = { fill },
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = MaterialTheme.colorScheme.secondaryContainer,
                        amplitude = ProgressWave.Live,
                    )
                }
            }
            // Expressive button: the shape morphs from round to square-ish on press.
            FilledTonalButton(
                onClick = onClick,
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            ) {
                Text(stringResource(R.string.events_check_in_attendees), style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight))
                Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
                )
            }
        }
    }
}

/** Event lifecycle status; "Live" gets a pulsing dot. */
@Composable
private fun StatusPill(status: String, modifier: Modifier = Modifier) {
    val live = status.equals("Live", ignoreCase = true)
    val container = if (live) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHighest
    val content = if (live) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface
    Surface(shape = CircleShape, color = container, contentColor = content, modifier = modifier) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (live) {
                val pulse by rememberInfiniteTransition(label = "live").animateFloat(
                    initialValue = 1f,
                    targetValue = 0.25f,
                    animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
                    label = "pulse",
                )
                Box(Modifier.size(8.dp).alpha(pulse).clip(CircleShape).background(content))
                Spacer(Modifier.width(6.dp))
            }
            Text(eventStatusLabel(status).uppercase(), style = MaterialTheme.typography.labelMedium)
        }
    }
}
