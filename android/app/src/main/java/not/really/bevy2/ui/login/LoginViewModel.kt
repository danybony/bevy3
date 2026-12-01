package not.really.bevy2.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import not.really.bevy2.data.BevyRepository
import not.really.bevy2.data.model.Discovery
import not.really.bevy2.R
import not.really.bevy2.ui.common.UiText
import not.really.bevy2.ui.common.toUiText
import not.really.bevy2.ui.common.uiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val domain: String = "",
    val discovery: Discovery? = null,
    val communityUrl: String = "",
    val busy: Boolean = false,
    val error: UiText? = null,
)

class LoginViewModel(private val repo: BevyRepository) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onDomainChange(value: String) = _state.update { it.copy(domain = value, error = null) }

    fun discover() {
        val domain = _state.value.domain.trim()
        if (domain.isBlank()) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            repo.discover(domain)
                .onSuccess { d -> _state.update { it.copy(busy = false, discovery = d, communityUrl = d.url) } }
                .onFailure { e -> _state.update { it.copy(busy = false, error = uiText(R.string.login_community_not_found, e.toUiText())) } }
        }
    }

    fun loginWithPassword(username: String, password: String) {
        val d = _state.value.discovery ?: return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            repo.loginWithPassword(d, _state.value.communityUrl, _state.value.domain, username, password)
                .onSuccess { loggedIn() }
                .onFailure { e -> _state.update { it.copy(busy = false, error = e.toUiText()) } }
        }
    }

    fun loginWithToken(token: String) {
        val d = _state.value.discovery ?: return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            repo.loginWithToken(d, _state.value.communityUrl, _state.value.domain, token)
                .onSuccess { loggedIn() }
                .onFailure { e -> _state.update { it.copy(busy = false, error = e.toUiText()) } }
        }
    }

    /**
     * authState has flipped, so AppRoot already shows the main screen. This view model is
     * scoped to the activity and outlives that swap: clear [LoginUiState.busy] so the login
     * screen is usable again after a sign-out. The community stays picked for a quick re-login.
     */
    private fun loggedIn() = _state.update { it.copy(busy = false) }

    fun reset() = _state.update { LoginUiState() }
}
