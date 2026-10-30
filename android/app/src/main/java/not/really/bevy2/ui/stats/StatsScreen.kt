package not.really.bevy2.ui.stats

import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import not.really.bevy2.R
import not.really.bevy2.ui.common.UiText
import not.really.bevy2.ui.common.asString
import not.really.bevy2.ui.common.eventStatusLabel
import java.util.Locale
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import not.really.bevy2.AppContainer
import not.really.bevy2.data.BevyRepository
import not.really.bevy2.data.model.Chapter
import not.really.bevy2.data.model.Event
import not.really.bevy2.ui.common.DateBadge
import not.really.bevy2.ui.common.EventDate
import not.really.bevy2.ui.common.FullScreenError
import not.really.bevy2.ui.common.FullScreenLoading
import not.really.bevy2.ui.common.ProgressWave
import not.really.bevy2.ui.common.ShapedIcon
import not.really.bevy2.ui.common.UiState
import not.really.bevy2.ui.common.toUiText
import not.really.bevy2.ui.theme.BevyOrganizerTheme
import not.really.bevy2.ui.theme.ExpressiveShapes
import kotlin.math.roundToInt
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Totals across past events that carry attendance counts. */
data class AttendanceSummary(val events: Int, val registered: Int, val checkedIn: Int) {
    val rate: Float get() = if (registered > 0) (checkedIn.toFloat() / registered).coerceIn(0f, 1f) else 0f

    companion object {
        fun of(events: List<Event>): AttendanceSummary {
            val counted = events.filter { it.registeredCount != null }
            return AttendanceSummary(
                events = counted.size,
                registered = counted.sumOf { it.registeredCount ?: 0 },
                checkedIn = counted.sumOf { it.checkinCount ?: 0 },
            )
        }
    }
}

data class StatsData(
    val chapter: Chapter,
    val statusCounter: Map<String, Int>,
    val pastEvents: List<Event>,
    /** Past events failed independently of the chapter stats; shown inline. */
    val pastEventsError: UiText?,
) {
    val attendance: AttendanceSummary = AttendanceSummary.of(pastEvents)
}

class StatsViewModel(private val repo: BevyRepository) : ViewModel() {
    private val _state = MutableStateFlow<UiState<StatsData>>(UiState.Loading)
    val state = _state.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    init { load() }

    fun load(isRefresh: Boolean = false) {
        if (isRefresh) _refreshing.value = true else _state.value = UiState.Loading
        viewModelScope.launch {
            val chapter = async { repo.chapter() }
            val statuses = async { repo.eventStatusCounter() }
            val past = async { repo.pastEvents() }
            val pastResult = past.await()
            chapter.await()
                .onSuccess { c ->
                    _state.value = UiState.Success(
                        StatsData(
                            chapter = c,
                            statusCounter = statuses.await().getOrDefault(emptyMap()),
                            pastEvents = pastResult.getOrDefault(emptyList()),
                            pastEventsError = pastResult.exceptionOrNull()?.toUiText(),
                        ),
                    )
                }
                .onFailure { if (!isRefresh) _state.value = UiState.Error(it.toUiText()) }
            _refreshing.value = false
        }
    }
}

/**
 * Chapter statistics. One scrolling grid on phones and foldables; on expanded
 * windows a two-column dashboard: chapter overview next to past-events
 * attendance, each scrolling on its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(container: AppContainer, expanded: Boolean) {
    val vm: StatsViewModel = viewModel(
        factory = viewModelFactory { initializer { StatsViewModel(container.repository) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()

    when (val s = state) {
        is UiState.Loading -> FullScreenLoading()
        is UiState.Error -> FullScreenError(s.message, onRetry = { vm.load() })
        is UiState.Success -> PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { vm.load(isRefresh = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            if (expanded) StatsDashboard(s.data) else StatsContent(s.data)
        }
    }
}

private data class Kpi(@StringRes val label: Int, val value: String, val icon: ImageVector, val shape: Shape)

@Composable
private fun StatsContent(data: StatsData) {
    val kpis = kpis(data)
    StatsGrid(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)) {
        overviewItems(data, kpis)
        attendanceItems(data)
    }
}

/** Large screens: overview and attendance side by side, so both are visible at once. */
@Composable
private fun StatsDashboard(data: StatsData) {
    val kpis = kpis(data)
    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        val columnPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 32.dp)
        StatsGrid(contentPadding = columnPadding, modifier = Modifier.weight(1f)) { overviewItems(data, kpis) }
        StatsGrid(contentPadding = columnPadding, modifier = Modifier.weight(1f)) { attendanceItems(data) }
    }
}

/** Two-column grid: KPI cards pair up, everything else spans the full width. */
@Composable
private fun StatsGrid(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun kpis(data: StatsData): List<Kpi> {
    val c = data.chapter
    val attendance = data.attendance
    return buildList {
        c.upcomingEventCount?.let { add(Kpi(R.string.stats_upcoming_events, it.toString(), Icons.Outlined.CalendarMonth, ExpressiveShapes.Cookie4)) }
        data.statusCounter["Completed"]?.let { add(Kpi(R.string.stats_events_held, compact(it), Icons.Outlined.EventAvailable, ExpressiveShapes.Clover)) }
        c.totalTicketsSoldLifetime?.let { add(Kpi(R.string.stats_tickets_sold, compact(it), Icons.Outlined.ConfirmationNumber, ExpressiveShapes.Pentagon)) }
        if (attendance.events > 0) {
            val avg = (attendance.checkedIn.toFloat() / attendance.events).roundToInt()
            add(Kpi(R.string.stats_avg_checkins, compact(avg), Icons.Outlined.HowToReg, ExpressiveShapes.Sunny))
        }
    }
}

private fun LazyGridScope.overviewItems(data: StatsData, kpis: List<Kpi>) {
    val c = data.chapter
    item(span = { GridItemSpan(maxLineSpan) }) { MembersHero(c) }

    itemsIndexed(kpis) { index, kpi -> KpiCard(kpi, index) }

    c.monthlyEventsLast12?.let { active ->
        item(span = { GridItemSpan(maxLineSpan) }) { ActiveMonthsCard(active, c.availableMonthsLast12, c.eventActivityPercentageLast12) }
    }

    if (data.statusCounter.values.any { it > 0 }) {
        item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader(stringResource(R.string.stats_pipeline)) }
        item(span = { GridItemSpan(maxLineSpan) }) { StatusBreakdown(data.statusCounter) }
    }
}

private fun LazyGridScope.attendanceItems(data: StatsData) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        SectionHeader(
            stringResource(R.string.stats_past_attendance),
            pluralStringResource(R.plurals.stats_past_attendance_subtitle, data.pastEvents.size, data.pastEvents.size),
        )
    }
    when {
        data.pastEventsError != null -> item(span = { GridItemSpan(maxLineSpan) }) {
            InlineNote(stringResource(R.string.stats_past_error, data.pastEventsError.asString()))
        }
        data.pastEvents.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
            InlineNote(stringResource(R.string.stats_no_completed))
        }
        else -> {
            item(span = { GridItemSpan(maxLineSpan) }) { AttendanceSummaryCard(data.attendance) }
            // One item, so each row can draw its stretch of the timeline into the next one.
            item(span = { GridItemSpan(maxLineSpan) }) { PastEventsTimeline(data.pastEvents) }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(start = 4.dp, top = 16.dp, bottom = 0.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MembersHero(chapter: Chapter) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.stats_community), style = MaterialTheme.typography.labelLarge)
                Text(
                    chapter.membersCount?.let(::compact) ?: "—",
                    style = MaterialTheme.typography.displayLarge,
                )
                Text(stringResource(R.string.stats_members), style = MaterialTheme.typography.titleMedium)
            }
            ShapedIcon(
                Icons.Outlined.Groups,
                container = MaterialTheme.colorScheme.primary,
                content = MaterialTheme.colorScheme.onPrimary,
                size = 88.dp,
                shape = ExpressiveShapes.SoftBurst,
            )
        }
    }
}

/**
 * Event regularity: how many of the last 12 months had at least one event
 * (`monthly_events_last_12`) out of the months the chapter existed for.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActiveMonthsCard(activeMonths: Int, availableMonths: Int?, percentage: Double?) {
    val total = availableMonths?.takeIf { it > 0 } ?: 12
    val share = (percentage?.div(100.0)?.toFloat() ?: (activeMonths.toFloat() / total)).coerceIn(0f, 1f)

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShapedIcon(
                    Icons.Outlined.Insights,
                    container = MaterialTheme.colorScheme.secondary,
                    content = MaterialTheme.colorScheme.onSecondary,
                    size = 48.dp,
                    shape = ExpressiveShapes.Gem,
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$activeMonths", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            pluralStringResource(R.plurals.stats_of_months, total, total),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Text(stringResource(R.string.stats_had_event), style = MaterialTheme.typography.bodyMedium)
                }
                Text("${(share * 100).roundToInt()}%", style = MaterialTheme.typography.headlineSmall)
            }
            // Historical: flat and static.
            LinearWavyProgressIndicator(
                progress = { share },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f),
                amplitude = ProgressWave.Static,
            )
        }
    }
}

@Composable
private fun KpiCard(kpi: Kpi, index: Int) {
    val (container, content, accent, onAccent) = when (index % 3) {
        0 -> listOf(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary,
        )
        1 -> listOf(
            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer,
            MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary,
        )
        else -> listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary,
        )
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShapedIcon(kpi.icon, container = accent, content = onAccent, size = 40.dp, shape = kpi.shape)
            Column {
                Text(kpi.value, style = MaterialTheme.typography.headlineLarge)
                Text(stringResource(kpi.label), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private val STATUS_ORDER = listOf("Live", "Published", "Pending", "Draft", "Completed", "Canceled")

@Composable
private fun statusColor(status: String): Color = when (status) {
    "Live" -> MaterialTheme.colorScheme.tertiary
    "Published" -> MaterialTheme.colorScheme.primary
    "Pending" -> MaterialTheme.colorScheme.secondaryContainer
    "Draft" -> MaterialTheme.colorScheme.outline
    "Completed" -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.error
}

/** Proportional segmented bar of event statuses, with a legend. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun StatusBreakdown(counter: Map<String, Int>) {
    val entries = counter.filterValues { it > 0 }.entries
        .sortedBy { STATUS_ORDER.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                Modifier.fillMaxWidth().height(20.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                entries.forEach { (status, count) ->
                    Box(
                        Modifier
                            .weight(count.toFloat())
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor(status)),
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { (status, count) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(statusColor(status)))
                        Spacer(Modifier.width(6.dp))
                        Text(eventStatusLabel(status) + " ", style = MaterialTheme.typography.bodyMedium)
                        Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AttendanceSummaryCard(summary: AttendanceSummary) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                // Past events: flat and static.
                CircularWavyProgressIndicator(
                    progress = { summary.rate },
                    amplitude = ProgressWave.Static,
                    modifier = Modifier.size(112.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.12f),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${(summary.rate * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.stats_show_up), style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.width(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryLine(Icons.Outlined.HowToReg, compact(summary.registered), stringResource(R.string.stats_registered))
                SummaryLine(Icons.Outlined.EventAvailable, compact(summary.checkedIn), stringResource(R.string.stats_checked_in))
                SummaryLine(Icons.Outlined.CalendarMonth, summary.events.toString(), stringResource(R.string.stats_events_with_data))
            }
        }
    }
}

@Composable
private fun SummaryLine(icon: ImageVector, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Past events as a timeline: no containers, date badges joined by a dashed line. */
@Composable
private fun PastEventsTimeline(events: List<Event>, modifier: Modifier = Modifier) {
    Column(modifier) {
        events.forEachIndexed { index, event ->
            PastEventRow(event, connectsToNext = index < events.lastIndex)
        }
    }
}

private val TimelineRowPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
private val TimelineBadgeSize = 56.dp
/** Breathing room between a badge and the end of the dashed line. */
private val TimelineLineInset = 6.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PastEventRow(event: Event, connectsToNext: Boolean) {
    val registered = event.registeredCount
    val rate = event.checkInRate
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (!connectsToNext) return@drawBehind
                // Badges sit at the same spot in every row, so the line runs from just below
                // this one to just above the next, drawing past this row's bottom edge.
                val top = TimelineRowPadding.calculateTopPadding().toPx()
                val badge = TimelineBadgeSize.toPx()
                val inset = TimelineLineInset.toPx()
                val x = TimelineRowPadding.calculateLeftPadding(layoutDirection).toPx() + badge / 2
                val dash = 4.dp.toPx()
                drawLine(
                    color = lineColor,
                    start = Offset(x, top + badge + inset),
                    end = Offset(x, size.height + top - inset),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 2)),
                )
            }
            .padding(TimelineRowPadding),
    ) {
        DateBadge(EventDate.parse(event.startDate), Modifier.size(TimelineBadgeSize))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Text(
                    event.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (rate != null) {
                    Spacer(Modifier.width(16.dp))
                    Text("${(rate * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
                }
            }
            if (registered == null) {
                Text(
                    stringResource(R.string.stats_no_attendance),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LinearWavyProgressIndicator(
                    progress = { rate ?: 0f },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    trackColor = MaterialTheme.colorScheme.secondaryContainer,
                    stopSize = 0.dp,
                    amplitude = ProgressWave.Static,
                )
                Row {
                    Text(
                        "${event.checkinCount ?: 0}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.checked_in_of, registered),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PastEventsTimelinePreview() {
    BevyOrganizerTheme(dynamicColor = false) {
        Surface {
            PastEventsTimeline(
                listOf(
                    Event(1, "Modern Digital Identity: dall'OIDC alla sicurezza degli agenti", startDate = "2026-10-22T19:00:00+02:00", totalAttendees = 66, checkinCount = 33),
                    Event(2, "Agentic Apps con Google Gemini SDK e TypeScript", startDate = "2026-09-25T19:00:00+02:00", totalAttendees = 122, checkinCount = 51),
                    Event(3, "Angular vs React, dal Talk alla Pratica: costruiamo un'app con entrambi", startDate = "2026-05-27T19:00:00+02:00", totalAttendees = 32, checkinCount = 18),
                    Event(4, "Google I/O Extended 2026 Watch Party Milano", startDate = "2026-05-19T18:00:00+02:00", totalAttendees = 123, checkinCount = 65),
                    Event(5, "Community meetup", startDate = "2026-03-04T19:00:00+01:00"),
                ),
            )
        }
    }
}

@Composable
private fun InlineNote(text: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

/** 1234 → "1.2k" ("1,2k" in Italian). */
private fun compact(n: Int): String = when {
    n >= 1_000_000 -> oneDecimal(n / 1_000_000f) + "M"
    n >= 10_000 -> "${n / 1_000}k"
    n >= 1_000 -> oneDecimal(n / 1_000f) + "k"
    else -> n.toString()
}

/** One decimal in the device's format, dropping a trailing ".0" / ",0". */
private fun oneDecimal(value: Float): String {
    val text = String.format(Locale.getDefault(), "%.1f", value)
    return if (text.endsWith("0") && !text[text.length - 2].isDigit()) text.dropLast(2) else text
}
