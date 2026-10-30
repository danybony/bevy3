package not.really.bevy2.ui.attendees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import not.really.bevy2.data.BevyRepository
import not.really.bevy2.data.model.Attendee
import not.really.bevy2.data.model.NewAttendee
import not.really.bevy2.R
import not.really.bevy2.ui.common.UiText
import not.really.bevy2.ui.common.toUiText
import not.really.bevy2.ui.common.uiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AttendeesUiState(
    val loading: Boolean = true,
    /** Pull-to-refresh in progress; the current list stays on screen. */
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val all: List<Attendee> = emptyList(),
    val query: String = "",
    val submittingIds: Set<Long> = emptySet(),
    val lastMessage: UiText? = null,
    /** Checked-in attendee awaiting confirmation to undo their check-in. */
    val pendingUndo: Attendee? = null,
    /** Chapter permission `attendee:add` (assumed true if permissions can't be loaded). */
    val canAdd: Boolean = false,
    /** The role allows it and the chapter grants `event:change`: shows the edit button. */
    val canEdit: Boolean = false,
    /** Add-attendee request in flight. */
    val adding: Boolean = false,
    /** Server error from the last add, shown inside the form. */
    val addError: UiText? = null,
    /** Increments on each successful add, so the form knows to close. */
    val addedCount: Int = 0,
) {
    val visible: List<Attendee>
        get() = all
            .filter { query.isBlank() || it.displayName.contains(query, true) || it.email?.contains(query, true) == true }
            .sortedWith(compareBy({ it.isCheckedIn }, { it.displayName.lowercase() }))

    val checkedInCount: Int get() = all.count { it.isCheckedIn }
}

class AttendeesViewModel(
    private val repo: BevyRepository,
    private val eventId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(AttendeesUiState())
    val state = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            val perms = repo.myPermissions().getOrNull()
            _state.update { it.copy(canAdd = perms?.get("attendee")?.contains("add") ?: true) }
            // Unlike adding attendees, editing isn't offered when permissions are unknown.
            val serverCanEdit = perms?.get("event")?.contains("change") == true
            repo.chapterRole.collect { role ->
                _state.update { it.copy(canEdit = role?.canManageEvents == true && serverCanEdit) }
            }
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repo.attendees(eventId)
                .onSuccess { list -> _state.update { it.copy(loading = false, all = list) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.toUiText()) } }
        }
    }

    /** Reloads attendees in place (pull to refresh); errors show as a message, not a full-screen error. */
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            repo.attendees(eventId)
                .onSuccess { list -> _state.update { it.copy(refreshing = false, all = list, error = null) } }
                .onFailure { e -> _state.update { it.copy(refreshing = false, lastMessage = e.toUiText()) } }
        }
    }

    /**
     * Adds a walk-in attendee, reloads the list and, if [checkInNow], checks them in.
     * The add response isn't relied on for the new id: the attendee is found in the
     * reloaded list by email.
     */
    fun addAttendee(attendee: NewAttendee, checkInNow: Boolean) {
        if (_state.value.adding) return
        _state.update { it.copy(adding = true, addError = null) }
        viewModelScope.launch {
            repo.addAttendee(eventId, attendee)
                .onFailure { e ->
                    _state.update { it.copy(adding = false, addError = e.toUiText()) }
                    return@launch
                }
            val list = repo.attendees(eventId).getOrNull()
            _state.update {
                it.copy(
                    adding = false,
                    addedCount = it.addedCount + 1,
                    all = list ?: it.all,
                    lastMessage = uiText(R.string.attendees_added, "${attendee.firstName} ${attendee.lastName}"),
                )
            }
            if (checkInNow) {
                val added = list?.firstOrNull { it.email.equals(attendee.email, ignoreCase = true) && !it.isCheckedIn }
                if (added != null) {
                    submit(added.id, checkedIn = true)
                } else {
                    _state.update { it.copy(lastMessage = uiText(R.string.attendees_added_not_found)) }
                }
            }
        }
    }

    fun clearAddError() = _state.update { it.copy(addError = null) }

    fun onQueryChange(q: String) = _state.update { it.copy(query = q) }

    /** Tap on a row: check in, or ask to confirm undoing an existing check-in. */
    fun toggleCheckIn(attendee: Attendee) {
        if (attendee.id in _state.value.submittingIds) return
        if (attendee.isCheckedIn) {
            _state.update { it.copy(pendingUndo = attendee) }
        } else {
            submit(attendee.id, checkedIn = true)
        }
    }

    fun confirmUndo() {
        val attendee = _state.value.pendingUndo ?: return
        _state.update { it.copy(pendingUndo = null) }
        submit(attendee.id, checkedIn = false)
    }

    fun dismissUndo() = _state.update { it.copy(pendingUndo = null) }

    /** QR payload from the legacy app is "<eventId>:<attendeeId>". */
    fun checkInFromQr(raw: String) {
        val parts = raw.split(":")
        val attendeeId = when (parts.size) {
            1 -> parts[0].toLongOrNull()
            2 -> {
                val evt = parts[0].toLongOrNull()
                if (evt != null && evt != eventId) {
                    _state.update { it.copy(lastMessage = uiText(R.string.attendees_qr_other_event)) }
                    return
                }
                parts[1].toLongOrNull()
            }
            else -> null
        }
        if (attendeeId == null) {
            _state.update { it.copy(lastMessage = uiText(R.string.attendees_qr_unrecognized)) }
            return
        }
        if (_state.value.all.none { it.id == attendeeId }) {
            _state.update { it.copy(lastMessage = uiText(R.string.attendees_qr_not_found)) }
            return
        }
        submit(attendeeId, checkedIn = true)
    }

    private fun submit(attendeeId: Long, checkedIn: Boolean) {
        _state.update { it.copy(submittingIds = it.submittingIds + attendeeId, lastMessage = null) }
        viewModelScope.launch {
            repo.setCheckedIn(eventId, listOf(attendeeId), checkedIn)
                .onSuccess {
                    _state.update { st ->
                        st.copy(
                            submittingIds = st.submittingIds - attendeeId,
                            all = st.all.map { if (it.id == attendeeId) it.copy(isCheckedIn = checkedIn) else it },
                            lastMessage = uiText(if (checkedIn) R.string.attendees_checkin_done else R.string.attendees_checkin_cancelled),
                        )
                    }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(submittingIds = it.submittingIds - attendeeId, lastMessage = e.toUiText())
                    }
                }
        }
    }

    fun consumeMessage() = _state.update { it.copy(lastMessage = null) }
}
