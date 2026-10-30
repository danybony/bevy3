package not.really.bevy2.ui.attendees

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import not.really.bevy2.R
import not.really.bevy2.ui.common.UiText
import not.really.bevy2.ui.common.asString
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import coil.request.ImageRequest
import not.really.bevy2.AppContainer
import not.really.bevy2.data.model.Attendee
import not.really.bevy2.ui.checkin.QrScannerSheet
import not.really.bevy2.ui.common.CardImageCorners
import not.really.bevy2.ui.common.Corners
import not.really.bevy2.ui.common.EmptyState
import not.really.bevy2.ui.common.FullScreenError
import not.really.bevy2.ui.common.FullScreenLoading
import not.really.bevy2.ui.common.InitialsAvatar
import not.really.bevy2.ui.common.ProgressWave
import not.really.bevy2.ui.common.ShapedIcon
import not.really.bevy2.ui.common.animateCountFromZero
import not.really.bevy2.ui.common.animateFillFromZero
import not.really.bevy2.ui.common.eventBannerCacheKey
import not.really.bevy2.ui.common.sharedEventImage
import not.really.bevy2.ui.common.sharedEventTitle
import not.really.bevy2.ui.theme.ExpressiveShapes

/**
 * Attendees of one event. [onBack] is null when shown as the detail pane of the
 * events list-detail (large screens): no back button, no status-bar inset, and
 * rounded top corners on the header. [onEdit] opens the event form (shown with
 * the `event:change` permission); [message] is a one-off snackbar, e.g. after an edit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendeesScreen(
    container: AppContainer,
    eventId: Long,
    eventTitle: String,
    bannerUrl: String?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    message: UiText? = null,
    onMessageShown: () -> Unit = {},
) {
    val vm: AttendeesViewModel = viewModel(
        key = "attendees-$eventId",
        factory = viewModelFactory { initializer { AttendeesViewModel(container.repository, eventId) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var scanning by remember { mutableStateOf(false) }
    var addingAttendee by rememberSaveable { mutableStateOf(false) }

    // Close the add form after each successful add.
    LaunchedEffect(state.addedCount) { if (state.addedCount > 0) addingAttendee = false }

    LaunchedEffect(message) {
        message?.let {
            onMessageShown()
            snackbar.showSnackbar(it.asString(resources))
        }
    }

    LaunchedEffect(state.lastMessage) {
        state.lastMessage?.let {
            snackbar.showSnackbar(it.asString(resources))
            vm.consumeMessage()
        }
    }

    AttendeesLayout(
        eventId = eventId,
        eventTitle = eventTitle,
        bannerUrl = bannerUrl,
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onEdit = onEdit?.takeIf { state.canEdit },
        onScan = { scanning = true },
        onAdd = { vm.clearAddError(); addingAttendee = true },
        onQueryChange = vm::onQueryChange,
        onToggle = vm::toggleCheckIn,
        onRetry = vm::load,
        onRefresh = vm::refresh,
        modifier = modifier,
    )

    state.pendingUndo?.let { attendee ->
        AlertDialog(
            onDismissRequest = vm::dismissUndo,
            icon = { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null) },
            title = { Text(stringResource(R.string.attendees_cancel_checkin_title)) },
            text = { Text(stringResource(R.string.attendees_cancel_checkin_text, attendee.displayName)) },
            confirmButton = {
                TextButton(
                    onClick = vm::confirmUndo,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.attendees_cancel_checkin_confirm)) }
            },
            dismissButton = { TextButton(onClick = vm::dismissUndo) { Text(stringResource(R.string.attendees_keep)) } },
        )
    }

    if (addingAttendee) {
        AddAttendeeSheet(
            adding = state.adding,
            error = state.addError,
            onDismiss = { addingAttendee = false },
            onSubmit = vm::addAttendee,
        )
    }

    if (scanning) {
        QrScannerSheet(
            onDismiss = { scanning = false },
            onScanned = { code ->
                vm.checkInFromQr(code)
                scanning = false
            },
        )
    }
}

/** Stateless body of the attendee screen: collapsing event header, progress, sticky search, list. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AttendeesLayout(
    eventId: Long,
    eventTitle: String,
    bannerUrl: String?,
    state: AttendeesUiState,
    snackbar: SnackbarHostState,
    onBack: (() -> Unit)?,
    onEdit: (() -> Unit)?,
    onScan: () -> Unit,
    onAdd: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggle: (Attendee) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Secondary action above the primary scan button.
                if (state.canAdd && !state.loading) {
                    FloatingActionButton(
                        onClick = onAdd,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = stringResource(R.string.attendees_add))
                    }
                }
                MediumExtendedFloatingActionButton(
                    onClick = onScan,
                    icon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                    text = { Text(stringResource(R.string.attendees_scan_ticket)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { padding ->
        // Collapsing header: the hero shrinks to a compact bar before the list scrolls,
        // and expands again once the list is back at the top.
        val density = LocalDensity.current
        // As a pane the header sits below the app bar, away from the status bar.
        val statusTop = if (onBack == null) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val header = remember(density, statusTop) {
            CollapsingHeaderState(
                maxPx = with(density) { HeroExpandedHeight.toPx() },
                minPx = with(density) { (statusTop + HeroCollapsedBarHeight).toPx() },
            )
        }
        val headerHeight = with(density) { header.heightPx.toDp() }
        val refreshState = rememberPullToRefreshState()
        // Pull-to-refresh wraps the collapsing column, so a downward pull first expands the
        // header (inner nested-scroll connection) and only then starts a refresh.
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            state = refreshState,
            enabled = !state.loading && state.error == null,
            modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = refreshState,
                    isRefreshing = state.refreshing,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = headerHeight),
                )
            },
        ) {
            // The hero runs edge-to-edge under the status bar, so only the bottom inset is applied.
            Column(
                Modifier
                    .fillMaxSize()
                    .nestedScroll(header.connection),
            ) {
                EventHero(
                    eventId = eventId,
                    title = eventTitle,
                    bannerUrl = bannerUrl,
                    height = headerHeight,
                    collapse = header.fraction,
                    checkedIn = state.checkedInCount,
                    total = state.all.size,
                    onBack = onBack,
                    onEdit = onEdit,
                )
                Box(Modifier.fillMaxSize()) {
                    when {
                        state.loading -> FullScreenLoading()
                        state.error != null -> FullScreenError(state.error, onRetry = onRetry)
                        else -> {
                            val visible = state.visible
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 168.dp),
                                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                            ) {
                                // Scrolls away with the list; the collapsed hero keeps a compact count.
                                item(key = "progress") {
                                    CheckInProgressCard(
                                        checkedIn = state.checkedInCount,
                                        total = state.all.size,
                                        modifier = Modifier.padding(bottom = 6.dp),
                                    )
                                }
                                // Search stays pinned while scrolling through attendees.
                                stickyHeader(key = "search") {
                                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                                        TextField(
                                            value = state.query,
                                            onValueChange = onQueryChange,
                                            placeholder = { Text(stringResource(R.string.attendees_search)) },
                                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                            singleLine = true,
                                            shape = CircleShape,
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent,
                                            ),
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        )
                                    }
                                }
                                if (visible.isEmpty()) {
                                    item(key = "empty") {
                                        EmptyState(
                                            title = stringResource(if (state.query.isBlank()) R.string.attendees_empty else R.string.attendees_no_matches),
                                            message = if (state.query.isBlank()) null else stringResource(R.string.attendees_nobody_matches, state.query),
                                            icon = Icons.Outlined.PersonSearch,
                                            modifier = Modifier.height(320.dp),
                                        )
                                    }
                                }
                                itemsIndexed(visible, key = { _, a -> a.id }) { index, attendee ->
                                    AttendeeRow(
                                        attendee = attendee,
                                        submitting = attendee.id in state.submittingIds,
                                        shapes = ListItemDefaults.segmentedShapes(index, visible.size),
                                        onClick = { onToggle(attendee) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val HeroExpandedHeight = 232.dp
private val HeroCollapsedBarHeight = 64.dp

/**
 * Exit-until-collapsed header: upward scrolls shrink the header before the list
 * moves; downward scrolls expand it only once the list is back at its top.
 */
@Stable
private class CollapsingHeaderState(private val maxPx: Float, private val minPx: Float) {
    /** 0 (expanded) … -(maxPx - minPx) (collapsed). */
    private var offset by mutableFloatStateOf(0f)
    private val range get() = (maxPx - minPx).coerceAtLeast(0f)

    val heightPx: Float get() = maxPx + offset

    /** 0 = expanded, 1 = collapsed. */
    val fraction: Float get() = if (range == 0f) 0f else -offset / range

    private fun consume(dy: Float): Offset {
        val new = (offset + dy).coerceIn(-range, 0f)
        val used = new - offset
        offset = new
        return Offset(0f, used)
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (available.y < 0f) consume(available.y) else Offset.Zero

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0f) consume(available.y) else Offset.Zero
    }
}

/**
 * Full-bleed event image the card's banner morphs into (shared element), with
 * the title over a scrim and a back button. As [collapse] goes 0 → 1 it shrinks
 * into a compact bar: title on one line next to the back button, plus a small
 * check-in count.
 */
@Composable
private fun EventHero(
    eventId: Long,
    title: String,
    bannerUrl: String?,
    height: Dp,
    collapse: Float,
    checkedIn: Int,
    total: Int,
    onBack: (() -> Unit)?,
    onEdit: (() -> Unit)?,
) {
    val bottomCorner = lerp(32.dp, 20.dp, collapse)
    // Full-bleed on its own screen; a rounded card top as a pane.
    val topCorner = if (onBack == null) bottomCorner else 0.dp
    Box(
        Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .sharedEventImage(
                    eventId,
                    own = Corners(topCorner, topCorner, bottomCorner, bottomCorner),
                    other = CardImageCorners,
                )
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            if (bannerUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(bannerUrl)
                        .placeholderMemoryCacheKey(eventBannerCacheKey(eventId))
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
                    size = 88.dp,
                    shape = ExpressiveShapes.SoftBurst,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { alpha = 1f - collapse },
                )
            }
            // Scrim so the title and back button stay legible on any photo;
            // darker when collapsed, where the text sits mid-image.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.35f),
                            0.35f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.6f),
                        ),
                    )
                    .background(Color.Black.copy(alpha = 0.4f * collapse)),
            )
        }
        if (onBack != null) {
            FilledTonalIconButton(
                onClick = onBack,
                modifier = Modifier.statusBarsPadding().padding(8.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
        // Fades out as the header collapses: the check-in count takes that corner.
        if (onEdit != null && collapse < 0.5f) {
            FilledTonalIconButton(
                onClick = onEdit,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (onBack != null) Modifier.statusBarsPadding() else Modifier)
                    .padding(8.dp)
                    .graphicsLayer { alpha = 1f - collapse * 2 },
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.attendees_edit_event))
            }
        }
        Text(
            title,
            style = lerp(MaterialTheme.typography.headlineSmall, MaterialTheme.typography.titleLarge, collapse),
            color = Color.White,
            maxLines = if (collapse > 0.5f) 1 else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    // Collapsed, the title moves next to the back button (if any).
                    start = lerp(20.dp, if (onBack != null) 64.dp else 20.dp, collapse),
                    end = lerp(20.dp, 96.dp, collapse),
                    bottom = lerp(20.dp, 18.dp, collapse),
                )
                .sharedEventTitle(eventId),
        )
        // Compact count, so progress stays visible once the progress card has scrolled away.
        if (total > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .graphicsLayer { alpha = collapse },
            ) {
                Text(
                    "$checkedIn/$total",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CheckInProgressCard(checkedIn: Int, total: Int, modifier: Modifier = Modifier) {
    val target = if (total > 0) checkedIn.toFloat() / total else 0f
    // Live: fills / counts up on open, then springs with each check-in.
    val progress = animateFillFromZero(target)
    val shownCount = animateCountFromZero(checkedIn)
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$shownCount", style = MaterialTheme.typography.displayMedium)
                Text(
                    stringResource(R.string.checked_in_of, total),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp).weight(1f),
                )
                Text(
                    "${(target * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            LinearWavyProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                amplitude = ProgressWave.Live,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AttendeeRow(
    attendee: Attendee,
    submitting: Boolean,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val checkedIn = attendee.isCheckedIn
    val sub = listOfNotNull(attendee.ticketTitle, attendee.company).joinToString(" · ")
    val leading: @Composable () -> Unit = {
        InitialsAvatar(
            attendee.displayName,
            container = if (checkedIn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
            content = if (checkedIn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    val supporting: (@Composable () -> Unit)? =
        if (sub.isNotBlank()) ({ Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis) }) else null
    val trailing: @Composable () -> Unit = { CheckInStatus(submitting = submitting, checkedIn = checkedIn) }
    val headline: @Composable () -> Unit = {
        Text(attendee.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    // Tap checks in; tapping a checked-in row asks to undo it. Locked while a request is in flight.
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        modifier = modifier,
        enabled = !submitting,
        leadingContent = leading,
        supportingContent = supporting,
        trailingContent = trailing,
        colors = ListItemDefaults.segmentedColors(
            containerColor = if (checkedIn) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer,
        ),
        content = headline,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CheckInStatus(submitting: Boolean, checkedIn: Boolean) {
    val status = when {
        submitting -> 1
        checkedIn -> 2
        else -> 0
    }
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = status,
        transitionSpec = { (scaleIn(spatial, initialScale = 0.4f) + fadeIn(effects)).togetherWith(fadeOut(effects)) },
        label = "checkin-status",
    ) { st ->
        when (st) {
            1 -> LoadingIndicator(Modifier.size(32.dp))
            2 -> Icon(
                Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.attendees_checked_in),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            else -> Icon(
                Icons.Outlined.RadioButtonUnchecked,
                contentDescription = stringResource(R.string.attendees_not_checked_in),
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
