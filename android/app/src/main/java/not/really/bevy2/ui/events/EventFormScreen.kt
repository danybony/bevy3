package not.really.bevy2.ui.events

import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import not.really.bevy2.R
import not.really.bevy2.ui.common.UiText
import not.really.bevy2.ui.common.asString
import not.really.bevy2.ui.common.uiText
import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import not.really.bevy2.AppContainer
import not.really.bevy2.data.BevyRepository
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import not.really.bevy2.data.model.CreateEventRequest
import not.really.bevy2.data.model.EventDetail
import not.really.bevy2.data.net.ApiFactory
import not.really.bevy2.data.model.EventStatus
import not.really.bevy2.data.model.EventType
import not.really.bevy2.ui.common.toUiText
import not.really.bevy2.ui.theme.BevyOrganizerTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Snackbar text after creating an event. */
fun draftSavedMessage(title: String): UiText = uiText(R.string.form_draft_saved, title)

/** Snackbar text after editing an event. */
fun changesSavedMessage(title: String): UiText = uiText(R.string.form_changes_saved, title)

/** How people attend; [apiValue] is Bevy's `audience_type`. */
enum class EventFormat(val apiValue: String, @StringRes val label: Int) {
    InPerson("IN_PERSON", R.string.form_format_in_person),
    Online("VIRTUAL", R.string.form_format_online),
    Hybrid("HYBRID", R.string.form_format_hybrid),
    ;

    val hasVenue: Boolean get() = this != Online
    val hasOnlineLink: Boolean get() = this != InPerson
}

/** Event type slug whose registration happens on another site. */
private const val EXTERNAL_REGISTRATION = "external-registration"
/** Default type for new events: what the chapter uses almost always. */
private const val FREE_REGISTRATION = "free-registration"

/**
 * The event form. Dates are kept as the UTC midnight the date picker works with
 * plus minutes of the day, and only become instants in [timeZoneId] (the device's
 * for a new event, the event's own when editing).
 */
@Stable
class EventDraft(eventTypeId: Int? = null, val timeZoneId: String = TimeZone.getDefault().id) {
    var title by mutableStateOf("")
    var eventTypeId by mutableStateOf(eventTypeId)
    var descriptionShort by mutableStateOf("")
    var description by mutableStateOf("")
    var startDay by mutableLongStateOf(localDayInUtc(daysFromToday = 14))
    var startMinutes by mutableIntStateOf(18 * 60 + 30)
    var endDay by mutableLongStateOf(startDay)
    var endMinutes by mutableIntStateOf(20 * 60 + 30)
    var format by mutableStateOf(EventFormat.InPerson)
    var venueName by mutableStateOf("")
    var venueAddress by mutableStateOf("")
    var venueCity by mutableStateOf("")
    var venueZip by mutableStateOf("")
    var venueCountry by mutableStateOf(Locale.getDefault().country.ifBlank { "IT" })
    var hideLocation by mutableStateOf(false)
    var onlineLink by mutableStateOf("")
    var registrationUrl by mutableStateOf("")
    var capacity by mutableStateOf("")
    var registrationRequired by mutableStateOf(true)
    var hidden by mutableStateOf(false)
    var tags by mutableStateOf(emptySet<String>())

    val startEpoch: Long get() = epochIn(timeZoneId, startDay, startMinutes)
    val endEpoch: Long get() = epochIn(timeZoneId, endDay, endMinutes)

    fun isExternal(types: List<EventType>) = types.firstOrNull { it.id == eventTypeId }?.slug == EXTERNAL_REGISTRATION

    // Validation: the message to show, or null when the field is fine.
    @get:StringRes val titleError: Int? get() = if (title.isBlank()) R.string.form_error_title else null
    @get:StringRes val typeError: Int? get() = if (eventTypeId == null) R.string.form_error_type else null
    @get:StringRes val endError: Int? get() = if (endEpoch <= startEpoch) R.string.form_error_end else null
    @get:StringRes val capacityError: Int? get() =
        if (capacity.isNotBlank() && (capacity.toIntOrNull() ?: 0) <= 0) R.string.form_error_capacity else null
    @StringRes fun registrationUrlError(types: List<EventType>): Int? =
        if (isExternal(types) && !registrationUrl.trim().startsWith("http")) R.string.form_error_registration_link else null
    @get:StringRes val countryError: Int? get() =
        if (format.hasVenue && venueCountry.isNotBlank() && venueCountry.trim().length != 2) R.string.form_error_country else null

    fun isValid(types: List<EventType>) =
        listOf(titleError, typeError, endError, capacityError, registrationUrlError(types), countryError).all { it == null }

    fun toRequest(chapterId: Long, types: List<EventType>): CreateEventRequest {
        val external = isExternal(types)
        return CreateEventRequest(
            chapter = chapterId,
            eventType = checkNotNull(eventTypeId),
            status = EventStatus.DRAFT,
            title = title.trim(),
            startDate = isoIn(timeZoneId, startEpoch),
            endDate = isoIn(timeZoneId, endEpoch),
            eventTimezone = timeZoneId,
            audienceType = format.apiValue,
            registrationRequired = registrationRequired,
            isHidden = hidden,
            descriptionShort = descriptionShort.trim().ifBlank { null },
            description = description.trim().ifBlank { null }?.let(::plainTextToHtml),
            tags = tags.toList().sorted().ifEmpty { null },
            venueName = venueName.venueValue(),
            venueAddress = venueAddress.venueValue(),
            venueCity = venueCity.venueValue(),
            venueZipCode = venueZip.venueValue(),
            venueCountry = venueCountry.venueValue()?.uppercase(),
            hideLocation = hideLocation.takeIf { format.hasVenue },
            virtualVenueLink = onlineLink.trim().ifBlank { null }?.takeIf { format.hasOnlineLink },
            totalCapacity = capacity.toIntOrNull(),
            useExternalTicketing = true.takeIf { external },
            customTicketsUrl = registrationUrl.trim().takeIf { external },
        )
    }

    private fun String.venueValue(): String? = trim().ifBlank { null }?.takeIf { format.hasVenue }

    companion object {
        /** The form filled with an existing event, in the event's own time zone. */
        fun from(event: EventDetail): EventDraft {
            val zone = event.eventTimezone?.takeIf { it.isNotBlank() } ?: TimeZone.getDefault().id
            return EventDraft(event.eventType, zone).apply {
                title = event.title
                descriptionShort = event.descriptionShort.orEmpty()
                description = event.description?.let(::plainTextFromHtml).orEmpty()
                dayAndMinutes(event.startDate, zone)?.let { (day, minutes) -> startDay = day; startMinutes = minutes }
                dayAndMinutes(event.endDate, zone)?.let { (day, minutes) -> endDay = day; endMinutes = minutes }
                format = EventFormat.entries.firstOrNull { it.apiValue == event.audienceType } ?: EventFormat.InPerson
                venueName = event.venueName.orEmpty()
                venueAddress = event.venueAddress.orEmpty()
                venueCity = event.venueCity.orEmpty()
                venueZip = event.venueZipCode.orEmpty()
                venueCountry = event.venueCountry.orEmpty()
                hideLocation = event.hideLocation
                onlineLink = event.virtualVenueLink.orEmpty()
                registrationUrl = event.customTicketsUrl.orEmpty()
                capacity = event.totalCapacity?.toString().orEmpty()
                registrationRequired = event.registrationRequired
                hidden = event.isHidden
                tags = event.tags.toSet()
            }
        }
    }
}

data class EventFormUiState(
    /** Editing an existing event (vs creating a draft). */
    val editing: Boolean = false,
    val loading: Boolean = true,
    val types: List<EventType> = emptyList(),
    val tags: List<String> = emptyList(),
    val loadError: UiText? = null,
    /** The event's description has formatting the plain-text field can't keep. */
    val richDescription: Boolean = false,
    val saving: Boolean = false,
    val saveError: UiText? = null,
    /** Field errors show up after the first save attempt, not while typing. */
    val showErrors: Boolean = false,
    /** Title of the event just saved, until the screen reacts to it. */
    val saved: String? = null,
)

/**
 * Fields of [draft] that differ from [original], as a PATCH body. Both sides go through
 * the same conversion, so an untouched field (the description's HTML included) never
 * shows up. Status, chapter and event type are never sent.
 */
internal fun eventChanges(original: EventDetail, draft: EventDraft, types: List<EventType>): JsonObject =
    eventChanges(baselineOf(original, types), draft, types)

/** [original] as it would be sent: what [eventChanges] compares against. */
internal fun baselineOf(original: EventDetail, types: List<EventType>): JsonObject =
    ApiFactory.json.encodeToJsonElement(EventDraft.from(original).toRequest(0, types)).jsonObject

/**
 * Same, against a precomputed [baseline]. This one only reads [draft], so it's safe to
 * call while composing (building a draft writes Compose state, which would recompose
 * forever there).
 */
internal fun eventChanges(baseline: JsonObject, draft: EventDraft, types: List<EventType>): JsonObject {
    if (draft.eventTypeId == null) return JsonObject(emptyMap())
    val old = baseline
    val new = ApiFactory.json.encodeToJsonElement(draft.toRequest(0, types)).jsonObject
    return buildJsonObject {
        for (key in (old.keys + new.keys) - setOf("chapter", "status", "event_type")) {
            val was = old[key]
            val now = new[key]
            if (was == now) continue
            when {
                now != null -> put(key, now)
                // A cleared field is left out of the request; tell the server to empty it.
                was is JsonArray -> put(key, JsonArray(emptyList()))
                was is JsonPrimitive && was.isString -> put(key, "")
                was is JsonPrimitive && was.booleanOrNull != null -> Unit // only sent when it applies
                else -> put(key, JsonNull)
            }
        }
    }
}

/** Creates a draft when [eventId] is null, otherwise edits that event. */
class EventFormViewModel(private val repo: BevyRepository, private val eventId: Long?) : ViewModel() {
    var draft by mutableStateOf(EventDraft())
        private set

    /** The event as loaded, for edits: what discard goes back to. */
    private var original: EventDetail? = null
    /** [original] as a request body, computed once per load: what [changes] compares against. */
    private var baseline: JsonObject? = null

    private val _ui = MutableStateFlow(EventFormUiState(editing = eventId != null))
    val ui = _ui.asStateFlow()

    private var loaded = false

    /** Called each time the form is shown: loads once, and reloads an edit nobody has touched yet. */
    fun open() {
        if (!loaded || (eventId != null && !hasChanges() && !_ui.value.saving)) load()
    }

    fun load() {
        _ui.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            val tags = async { repo.eventTags().getOrDefault(emptyList()) }
            val event = eventId?.let { id -> async { repo.eventDetail(id) } }
            val types = repo.eventTypes()
            val detail = event?.await()
            val failure = types.exceptionOrNull() ?: detail?.exceptionOrNull()
            if (failure != null) {
                _ui.update { it.copy(loading = false, loadError = failure.toUiText()) }
                return@launch
            }
            val typeList = types.getOrThrow()
            detail?.getOrThrow()?.let { loadedEvent ->
                original = loadedEvent
                baseline = baselineOf(loadedEvent, typeList)
                draft = EventDraft.from(loadedEvent)
            }
            if (eventId == null && draft.eventTypeId == null) draft.eventTypeId = defaultType(typeList)
            loaded = true
            _ui.update {
                it.copy(
                    loading = false,
                    types = typeList,
                    tags = tags.await(),
                    richDescription = original?.description?.let(::hasRichFormatting) == true,
                )
            }
        }
    }

    /** What saving would send; empty when nothing changed (see [eventChanges]). */
    fun changes(): JsonObject = baseline?.let { eventChanges(it, draft, _ui.value.types) } ?: JsonObject(emptyMap())

    fun hasChanges(): Boolean = changes().isNotEmpty()

    fun save() {
        val types = _ui.value.types
        if (!draft.isValid(types)) {
            _ui.update { it.copy(showErrors = true) }
            return
        }
        _ui.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch {
            val result = if (eventId == null) {
                val sent = draft
                repo.createEvent { chapterId -> sent.toRequest(chapterId, types) }.map { created ->
                    draft = EventDraft(defaultType(types))
                    created.title
                }
            } else {
                repo.updateEvent(eventId, changes()).map { updated ->
                    original = updated
                    baseline = baselineOf(updated, types)
                    draft = EventDraft.from(updated)
                    updated.title
                }
            }
            result
                .onSuccess { title -> _ui.update { it.copy(saving = false, showErrors = false, saved = title) } }
                .onFailure { e -> _ui.update { it.copy(saving = false, saveError = e.toUiText()) } }
        }
    }

    /** Throws the edits away (the close button); leaving with back keeps them for next time. */
    fun discard() {
        draft = original?.let { EventDraft.from(it) } ?: EventDraft(defaultType(_ui.value.types))
        _ui.update { it.copy(showErrors = false, saveError = null) }
    }

    fun consumeSaved() = _ui.update { it.copy(saved = null) }

    private fun defaultType(types: List<EventType>): Int? =
        (types.firstOrNull { it.slug == FREE_REGISTRATION } ?: types.firstOrNull())?.id
}

/**
 * The event form: a new draft when [eventId] is null, otherwise an edit of that
 * event. Full screen on phones; on large screens the detail pane of the events
 * list-detail ([embedded]: rounded, no status-bar inset). The ViewModel belongs to
 * the activity, so a half-filled form survives moving between the two when a
 * foldable is folded or unfolded.
 */
@Composable
fun EventFormScreen(
    container: AppContainer,
    eventId: Long?,
    embedded: Boolean,
    onClose: () -> Unit,
    onSaved: (title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val owner = LocalActivity.current as? ViewModelStoreOwner ?: checkNotNull(LocalViewModelStoreOwner.current)
    val vm: EventFormViewModel = viewModel(
        viewModelStoreOwner = owner,
        key = "event-form-${eventId ?: "new"}",
        factory = viewModelFactory { initializer { EventFormViewModel(container.repository, eventId) } },
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.open() }
    LaunchedEffect(ui.saved) {
        ui.saved?.let {
            vm.consumeSaved()
            onSaved(it)
        }
    }
    EventFormLayout(
        draft = vm.draft,
        ui = ui,
        // Edits only save when something changed; a new event is checked when saving.
        canSave = !ui.editing || vm.hasChanges(),
        embedded = embedded,
        onClose = { vm.discard(); onClose() },
        onSave = vm::save,
        onRetry = vm::load,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EventFormLayout(
    draft: EventDraft,
    ui: EventFormUiState,
    canSave: Boolean,
    embedded: Boolean,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = if (embedded) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    Scaffold(
        modifier = if (embedded) modifier.clip(MaterialTheme.shapes.extraLarge) else modifier,
        containerColor = container,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (ui.editing) R.string.form_edit_title else R.string.form_new_title)) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.form_discard)) }
                },
                actions = {
                    Button(
                        onClick = onSave,
                        enabled = !ui.saving && ui.types.isNotEmpty() && canSave,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        if (ui.saving) {
                            LoadingIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        }
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(if (ui.editing) R.string.form_save else R.string.form_save_draft))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = container, scrolledContainerColor = container),
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                ui.loading -> LoadingIndicator(Modifier.padding(top = 48.dp))
                ui.loadError != null -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp),
                ) {
                    Text(stringResource(if (ui.editing) R.string.form_load_event_error else R.string.form_load_types_error), style = MaterialTheme.typography.titleMedium)
                    Text(ui.loadError.asString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onRetry, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.action_retry)) }
                }
                else -> Column(
                    Modifier
                        .widthIn(max = 720.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    if (ui.editing) {
                        FormNotice(Icons.Outlined.Info, stringResource(R.string.form_notice_edit))
                    } else {
                        FormNotice(Icons.Outlined.EditNote, stringResource(R.string.form_notice_draft))
                    }
                    ui.saveError?.let { SaveError(it) }
                    EventFormFields(
                        draft = draft,
                        types = ui.types,
                        tags = ui.tags,
                        showErrors = ui.showErrors,
                        editing = ui.editing,
                        richDescription = ui.richDescription,
                    )
                }
            }
        }
    }
}

@Composable
private fun FormNotice(icon: ImageVector, text: String) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SaveError(message: UiText) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Text(stringResource(R.string.form_save_error, message.asString()), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EventFormFields(
    draft: EventDraft,
    types: List<EventType>,
    tags: List<String>,
    showErrors: Boolean,
    editing: Boolean,
    richDescription: Boolean,
) {
    fun Int?.ifShown() = this?.takeIf { showErrors }

    FormSection(stringResource(R.string.form_section_details)) {
        OutlinedTextField(
            value = draft.title,
            onValueChange = { draft.title = it },
            label = { Text(stringResource(R.string.form_title)) },
            isError = draft.titleError.ifShown() != null,
            supportingText = draft.titleError.ifShown()?.let { { Text(stringResource(it)) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        // Switching registration type under existing sign-ups is a dashboard job.
        EventTypeField(draft, types, error = draft.typeError.ifShown(), locked = editing)
        OutlinedTextField(
            value = draft.descriptionShort,
            onValueChange = { draft.descriptionShort = it },
            label = { Text(stringResource(R.string.form_short_description)) },
            supportingText = { Text(stringResource(R.string.form_short_description_hint)) },
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.description,
            onValueChange = { draft.description = it },
            label = { Text(stringResource(R.string.form_description)) },
            supportingText = {
                Text(stringResource(if (richDescription) R.string.form_description_rich else R.string.form_description_hint))
            },
            minLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    FormSection(stringResource(R.string.form_section_date)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateField(stringResource(R.string.form_starts), draft.startDay, Modifier.weight(1.4f)) { day ->
                // Keep the end on the same day unless it was moved on purpose.
                if (draft.endDay == draft.startDay) draft.endDay = day
                draft.startDay = day
            }
            TimeField(stringResource(R.string.form_start_time), draft.startMinutes, Modifier.weight(1f)) { draft.startMinutes = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateField(stringResource(R.string.form_ends), draft.endDay, Modifier.weight(1.4f), error = draft.endError.ifShown() != null) { draft.endDay = it }
            TimeField(stringResource(R.string.form_end_time), draft.endMinutes, Modifier.weight(1f), error = draft.endError.ifShown() != null) { draft.endMinutes = it }
        }
        Text(
            draft.endError.ifShown()?.let { stringResource(it) }
                ?: stringResource(R.string.form_time_zone, draft.timeZoneId.replace('_', ' ')),
            style = MaterialTheme.typography.bodySmall,
            color = if (draft.endError.ifShown() != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp),
        )
    }

    FormSection(stringResource(R.string.form_section_location)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            EventFormat.entries.forEachIndexed { index, format ->
                SegmentedButton(
                    selected = draft.format == format,
                    onClick = { draft.format = format },
                    shape = SegmentedButtonDefaults.itemShape(index, EventFormat.entries.size),
                ) { Text(stringResource(format.label)) }
            }
        }
        if (draft.format.hasVenue) {
            FormTextField(stringResource(R.string.form_venue_name), draft.venueName) { draft.venueName = it }
            FormTextField(stringResource(R.string.form_address), draft.venueAddress) { draft.venueAddress = it }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormTextField(stringResource(R.string.form_city), draft.venueCity, Modifier.weight(1.6f)) { draft.venueCity = it }
                FormTextField(stringResource(R.string.form_zip), draft.venueZip, Modifier.weight(1f), keyboardType = KeyboardType.Number) { draft.venueZip = it }
            }
            OutlinedTextField(
                value = draft.venueCountry,
                onValueChange = { draft.venueCountry = it.take(2).uppercase() },
                label = { Text(stringResource(R.string.form_country)) },
                isError = draft.countryError.ifShown() != null,
                supportingText = { Text(stringResource(draft.countryError.ifShown() ?: R.string.form_country_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
            )
            SwitchRow(stringResource(R.string.form_hide_address), stringResource(R.string.form_hide_address_hint), draft.hideLocation) { draft.hideLocation = it }
        }
        if (draft.format.hasOnlineLink) {
            OutlinedTextField(
                value = draft.onlineLink,
                onValueChange = { draft.onlineLink = it },
                label = { Text(stringResource(R.string.form_online_link)) },
                supportingText = { Text(stringResource(R.string.form_online_link_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    FormSection(stringResource(R.string.form_section_registration)) {
        if (draft.isExternal(types)) {
            val error = draft.registrationUrlError(types).ifShown()
            OutlinedTextField(
                value = draft.registrationUrl,
                onValueChange = { draft.registrationUrl = it },
                label = { Text(stringResource(R.string.form_registration_link)) },
                isError = error != null,
                supportingText = { Text(stringResource(error ?: R.string.form_registration_link_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = draft.capacity,
            onValueChange = { value -> draft.capacity = value.filter(Char::isDigit).take(6) },
            label = { Text(stringResource(R.string.form_capacity)) },
            isError = draft.capacityError.ifShown() != null,
            supportingText = { Text(stringResource(draft.capacityError.ifShown() ?: R.string.form_capacity_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        SwitchRow(stringResource(R.string.form_registration_required), stringResource(R.string.form_registration_required_hint), draft.registrationRequired) { draft.registrationRequired = it }
    }

    if (tags.isNotEmpty()) {
        FormSection(stringResource(R.string.form_section_tags)) {
            var showAll by rememberSaveable { mutableStateOf(false) }
            // Picked tags stay visible even when the list is collapsed.
            val shown = if (showAll) tags else (tags.take(10) + draft.tags.filter { it !in tags.take(10) })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { tag ->
                    val selected = tag in draft.tags
                    FilterChip(
                        selected = selected,
                        onClick = { draft.tags = if (selected) draft.tags - tag else draft.tags + tag },
                        label = { Text(tag) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                        } else null,
                    )
                }
            }
            if (tags.size > 10) {
                TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) stringResource(R.string.form_tags_fewer) else pluralStringResource(R.plurals.form_tags_all, tags.size, tags.size))
                }
            }
        }
    }

    FormSection(stringResource(R.string.form_section_visibility)) {
        SwitchRow(stringResource(R.string.form_hidden), stringResource(R.string.form_hidden_hint), draft.hidden) { draft.hidden = it }
    }
}

@Composable
private fun FormSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
private fun FormTextField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboardType: KeyboardType = KeyboardType.Text,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = KeyboardCapitalization.Words),
        modifier = modifier,
    )
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventTypeField(draft: EventDraft, types: List<EventType>, @StringRes error: Int?, locked: Boolean) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open && !locked, onExpandedChange = { open = it && !locked }) {
        OutlinedTextField(
            value = types.firstOrNull { it.id == draft.eventTypeId }?.title.orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = !locked,
            label = { Text(stringResource(R.string.form_type)) },
            isError = error != null,
            supportingText = when {
                error != null -> { { Text(stringResource(error)) } }
                locked -> { { Text(stringResource(R.string.form_type_locked)) } }
                else -> null
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            types.forEach { type ->
                DropdownMenuItem(text = { Text(type.title) }, onClick = { draft.eventTypeId = type.id; open = false })
            }
        }
    }
}

/** Read-only text field that opens a picker when tapped. */
@Composable
private fun PickerField(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier,
    error: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Release) onClick() }
    }
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = { Icon(icon, contentDescription = null) },
        isError = error,
        singleLine = true,
        interactionSource = interaction,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, day: Long, modifier: Modifier, error: Boolean = false, onPick: (Long) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, formatDay(day), Icons.Outlined.CalendarMonth, modifier, error) { open = true }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = day)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = { state.selectedDateMillis?.let(onPick); open = false }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeField(label: String, minutes: Int, modifier: Modifier, error: Boolean = false, onPick: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, "%02d:%02d".format(minutes / 60, minutes % 60), Icons.Outlined.Schedule, modifier, error) { open = true }
    if (open) {
        val state = rememberTimePickerState(
            initialHour = minutes / 60,
            initialMinute = minutes % 60,
            is24Hour = DateFormat.is24HourFormat(LocalContext.current),
        )
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = { onPick(state.hour * 60 + state.minute); open = false }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) } },
            text = { TimePicker(state) },
        )
    }
}

// ---- Dates (java.util: no java.time on minSdk 24) ----

private val Utc: TimeZone = TimeZone.getTimeZone("UTC")

/** Today's local date (plus [daysFromToday]) as the UTC midnight the date picker uses. */
private fun localDayInUtc(daysFromToday: Int): Long {
    val local = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysFromToday) }
    return Calendar.getInstance(Utc).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/** The instant of [minutes] past midnight on [utcDay]'s date, in [zoneId]. */
internal fun epochIn(zoneId: String, utcDay: Long, minutes: Int): Long {
    val day = Calendar.getInstance(Utc).apply { timeInMillis = utcDay }
    return Calendar.getInstance(TimeZone.getTimeZone(zoneId)).apply {
        clear()
        set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH), minutes / 60, minutes % 60)
    }.timeInMillis
}

/** ISO 8601 with the zone's offset at that instant, e.g. 2027-12-15T18:30:00+01:00. */
internal fun isoIn(zoneId: String, epoch: Long): String =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { timeZone = TimeZone.getTimeZone(zoneId) }.format(Date(epoch))

private fun formatDay(utcDay: Long): String =
    SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault()).apply { timeZone = Utc }.format(Date(utcDay))

/** [iso]'s local date (as the picker's UTC midnight) and minutes of the day in [zoneId]. */
private fun dayAndMinutes(iso: String?, zoneId: String): Pair<Long, Int>? {
    val date = iso?.let { runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(it) }.getOrNull() }
        ?: return null
    val local = Calendar.getInstance(TimeZone.getTimeZone(zoneId)).apply { time = date }
    val day = Calendar.getInstance(Utc).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
    return day to local.get(Calendar.HOUR_OF_DAY) * 60 + local.get(Calendar.MINUTE)
}

/** The description as editable text: paragraphs separated by a blank line, tags dropped. */
internal fun plainTextFromHtml(html: String): String =
    html
        .replace(Regex("</p>\\s*<p[^>]*>", RegexOption.IGNORE_CASE), "\n\n")
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
        .trim()

/** Any tag besides paragraphs and line breaks (bold, links, lists …). */
private fun hasRichFormatting(html: String): Boolean =
    Regex("<(?!/?(p|br)\\b)[a-zA-Z/]", RegexOption.IGNORE_CASE).containsMatchIn(html)

/** Bevy descriptions are HTML: blank lines split paragraphs, single newlines become <br>. */
internal fun plainTextToHtml(text: String): String =
    text.trim().split(Regex("\\n\\s*\\n")).joinToString("") { paragraph ->
        val escaped = paragraph.trim()
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\n", "<br>")
        "<p>$escaped</p>"
    }

// ---- Previews ----

private val PreviewTypes = listOf(
    EventType(49, "free-registration", "Free registration"),
    EventType(40, "external-registration", "External registration"),
    EventType(48, "paid-registration", "Paid registration"),
)
private val PreviewTags = listOf(
    "DevFest", "Conference", "Hackathon", "Tech Talk / Meetup", "Workshop / hands-on session", "AI",
    "AI - Gemini", "Android", "Angular", "Firebase", "Flutter", "Google Cloud", "Networking", "Web",
)

private fun previewDraft() = EventDraft(eventTypeId = 49).apply {
    title = "Compose Adaptive Workshop"
    descriptionShort = "Build one app for phones, foldables and tablets with Material 3 adaptive layouts."
    description = "Bring your laptop: we'll start from an empty project.\n\nPizza and drinks after the session."
    venueName = "Kalpa Srl"
    venueAddress = "Via Giosuè Carducci 39"
    venueCity = "Sesto San Giovanni"
    venueZip = "20099"
    venueCountry = "IT"
    capacity = "60"
    tags = setOf("Android", "Workshop / hands-on session")
}

@Preview(name = "New event", widthDp = 411, heightDp = 2000)
@Preview(name = "New event dark", widthDp = 411, heightDp = 2000, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NewEventPreview() {
    BevyOrganizerTheme(dynamicColor = false) {
        EventFormLayout(
            draft = previewDraft(),
            ui = EventFormUiState(loading = false, types = PreviewTypes, tags = PreviewTags),
            canSave = true,
            embedded = false,
            onClose = {},
            onSave = {},
            onRetry = {},
        )
    }
}

@Preview(name = "Edit event", widthDp = 411, heightDp = 1100)
@Composable
private fun EditEventPreview() {
    BevyOrganizerTheme(dynamicColor = false) {
        EventFormLayout(
            draft = previewDraft().apply { title = "Modern Digital Identity: dall'OIDC alla sicurezza degli Agenti AI" },
            ui = EventFormUiState(editing = true, loading = false, types = PreviewTypes, tags = PreviewTags, richDescription = true),
            canSave = true,
            embedded = false,
            onClose = {},
            onSave = {},
            onRetry = {},
        )
    }
}

@Preview(name = "Errors", widthDp = 411, heightDp = 900)
@Composable
private fun EventFormErrorsPreview() {
    BevyOrganizerTheme(dynamicColor = false) {
        EventFormLayout(
            draft = EventDraft(eventTypeId = 40).apply { endMinutes = startMinutes - 60 },
            ui = EventFormUiState(loading = false, types = PreviewTypes, tags = PreviewTags, showErrors = true),
            canSave = true,
            embedded = false,
            onClose = {},
            onSave = {},
            onRetry = {},
        )
    }
}

@Preview(name = "Pane", widthDp = 720, heightDp = 1000)
@Composable
private fun EventFormPanePreview() {
    BevyOrganizerTheme(dynamicColor = false) {
        Surface {
            EventFormLayout(
                draft = previewDraft().apply { format = EventFormat.Hybrid; onlineLink = "https://meet.google.com/abc-defg-hij" },
                ui = EventFormUiState(loading = false, types = PreviewTypes, tags = PreviewTags),
                canSave = true,
                embedded = true,
                onClose = {},
                onSave = {},
                onRetry = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
