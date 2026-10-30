package not.really.bevy2.ui.team

import kotlinx.coroutines.flow.combine
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import not.really.bevy2.data.BevyRepository
import not.really.bevy2.data.model.MemberHit
import not.really.bevy2.data.model.Role
import not.really.bevy2.data.model.TeamMember
import not.really.bevy2.R
import not.really.bevy2.ui.common.UiText
import not.really.bevy2.ui.common.toUiText
import not.really.bevy2.ui.common.uiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TeamUiState(
    val loading: Boolean = true,
    val error: UiText? = null,
    val members: List<TeamMember> = emptyList(),
    val roles: List<Role> = emptyList(),
    val canAdd: Boolean = false,
    val canChange: Boolean = false,
    val canDelete: Boolean = false,
    val working: Boolean = false,
    val message: UiText? = null,
    val memberSearch: MemberSearchState = MemberSearchState(),
)

/** Name search in the add-member dialog. */
data class MemberSearchState(
    val query: String = "",
    val results: List<MemberHit> = emptyList(),
    val searching: Boolean = false,
    val error: UiText? = null,
    /** Picked member; their id fills the user-id field. */
    val selected: MemberHit? = null,
)

class TeamViewModel(private val repo: BevyRepository) : ViewModel() {

    private val _state = MutableStateFlow(TeamUiState())
    val state = _state.asStateFlow()

    private val teamPerms = MutableStateFlow(emptySet<String>())

    init {
        load()
        // Managing the team takes both the role and the chapter's permissions.
        viewModelScope.launch {
            combine(repo.chapterRole, teamPerms) { role, perms -> if (role?.canManageTeam == true) perms else emptySet() }
                .collect { allowed ->
                    _state.update {
                        it.copy(canAdd = "add" in allowed, canChange = "change" in allowed, canDelete = "delete" in allowed)
                    }
                }
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val perms = repo.myPermissions().getOrDefault(emptyMap())
            teamPerms.value = perms["chapterteam"].orEmpty().toSet()
            val roles = repo.roles().getOrDefault(emptyList())
            repo.team()
                .onSuccess { members ->
                    _state.update {
                        it.copy(
                            loading = false,
                            members = members.sortedBy { m -> m.role.id },
                            roles = roles,
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.toUiText()) } }
        }
    }

    private var searchJob: Job? = null

    fun onMemberQuery(query: String) {
        searchJob?.cancel()
        updateSearch { it.copy(query = query, selected = null, error = null) }
        val q = query.trim()
        if (q.length < 2) {
            updateSearch { it.copy(results = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300) // debounce typing
            updateSearch { it.copy(searching = true) }
            val result = repo.searchMembers(q)
            ensureActive() // runCatching swallows cancellation; drop stale results
            result
                .onSuccess { hits -> updateSearch { it.copy(results = hits, searching = false) } }
                .onFailure { e -> updateSearch { it.copy(results = emptyList(), searching = false, error = e.toUiText()) } }
        }
    }

    fun pickMember(hit: MemberHit) {
        searchJob?.cancel()
        updateSearch { MemberSearchState(query = hit.displayName, selected = hit) }
    }

    fun resetMemberSearch() {
        searchJob?.cancel()
        updateSearch { MemberSearchState() }
    }

    private fun updateSearch(block: (MemberSearchState) -> MemberSearchState) =
        _state.update { it.copy(memberSearch = block(it.memberSearch)) }

    fun addMember(userId: Long, title: String, roleId: Int) = mutate {
        repo.addTeamMember(userId, roleId, title.ifBlank { "Team member" })
            .map { uiText(R.string.team_added) }
    }

    fun changeRole(member: TeamMember, roleId: Int) = mutate {
        repo.changeTeamMemberRole(member.id, roleId).map { uiText(R.string.team_role_updated) }
    }

    fun remove(member: TeamMember) = mutate {
        repo.removeTeamMember(member.id).map { uiText(R.string.team_removed) }
    }

    private fun mutate(block: suspend () -> Result<UiText>) {
        _state.update { it.copy(working = true, message = null) }
        viewModelScope.launch {
            val result = block()
            result
                .onSuccess { msg -> _state.update { it.copy(message = msg) } }
                .onFailure { e -> _state.update { it.copy(message = e.toUiText()) } }
            _state.update { it.copy(working = false) }
            load()
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
