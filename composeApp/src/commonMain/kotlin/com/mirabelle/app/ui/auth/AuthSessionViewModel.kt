package com.mirabelle.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.auth.AuthCredentialStore
import com.mirabelle.shared.dto.AuthModeDto
import com.mirabelle.shared.repository.AuthRequiredException
import com.mirabelle.shared.repository.ClientAuthStore
import com.mirabelle.shared.usecase.ExchangeOidcLoginUseCase
import com.mirabelle.shared.usecase.GetAuthSessionUseCase
import com.mirabelle.shared.usecase.LogoutUseCase
import com.mirabelle.shared.usecase.StartOidcLoginUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthSessionUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val isAuthenticated: Boolean = false,
    val mode: AuthModeDto? = null,
    val username: String = "",
    val password: String = "",
    val pendingOidcState: String? = null,
    val authorizationUrlToOpen: String? = null,
    val accountManagementUrl: String? = null,
    val error: String? = null,
)

class AuthSessionViewModel(
    private val getAuthSession: GetAuthSessionUseCase,
    private val startOidcLogin: StartOidcLoginUseCase,
    private val exchangeOidcLogin: ExchangeOidcLoginUseCase,
    private val logoutUseCase: LogoutUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(AuthSessionUiState())
    val state: StateFlow<AuthSessionUiState> = _state.asStateFlow()

    init {
        AuthCredentialStore.loadAuthorizationHeader()?.let(ClientAuthStore::setAuthorizationHeader)
        refreshSession()
    }

    fun updateUsername(username: String) {
        _state.update { it.copy(username = username, error = null) }
    }

    fun updatePassword(password: String) {
        _state.update { it.copy(password = password, error = null) }
    }

    fun refreshSession() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching { getAuthSession() }
                .onSuccess { status ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isBusy = false,
                            isAuthenticated = status.authenticated,
                            mode = status.mode,
                            accountManagementUrl = status.accountManagementUrl,
                            error = null,
                        )
                    }
                }
                .onFailure { error ->
                    if (error is AuthRequiredException) {
                        ClientAuthStore.clear()
                        AuthCredentialStore.saveAuthorizationHeader(null)
                    }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isBusy = false,
                            isAuthenticated = false,
                            accountManagementUrl = null,
                            error = error.message ?: "Could not check session",
                        )
                    }
                }
        }
    }

    fun loginBasic() {
        val username = state.value.username.trim()
        val password = state.value.password
        if (username.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "Enter your username and password.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, error = null) }
            val header = ClientAuthStore.basicHeader(username, password)
            ClientAuthStore.clear()
            runCatching { getAuthSession(header) }
                .onSuccess { status ->
                    if (status.authenticated) {
                        ClientAuthStore.setAuthorizationHeader(header)
                        AuthCredentialStore.saveAuthorizationHeader(header)
                    }
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isAuthenticated = status.authenticated,
                            mode = status.mode,
                            accountManagementUrl = status.accountManagementUrl,
                            password = if (status.authenticated) "" else it.password,
                            error = if (status.authenticated) null else "Invalid credentials.",
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isAuthenticated = false,
                            accountManagementUrl = null,
                            error = error.message ?: "Could not sign in.",
                        )
                    }
                }
        }
    }

    fun startOidc() {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, error = null) }
            runCatching { startOidcLogin("/") }
                .onSuccess { start ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            pendingOidcState = start.state,
                            authorizationUrlToOpen = start.authorizationUrl,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(isBusy = false, error = error.message ?: "Could not start sign-in.")
                    }
                }
        }
    }

    fun markAuthorizationUrlOpened() {
        _state.update { it.copy(authorizationUrlToOpen = null) }
    }

    fun completeOidc() {
        val state = state.value.pendingOidcState
        if (state.isNullOrBlank()) {
            refreshSession()
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, error = null) }
            runCatching { exchangeOidcLogin(state) }
                .onSuccess { token ->
                    val header = ClientAuthStore.bearerHeader(token.token)
                    ClientAuthStore.setAuthorizationHeader(header)
                    AuthCredentialStore.saveAuthorizationHeader(header)
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isAuthenticated = true,
                            pendingOidcState = null,
                            error = null,
                        )
                    }
                }
                .onFailure { refreshSession() }
        }
    }

    fun logout() {
        viewModelScope.launch {
            runCatching { logoutUseCase() }
            ClientAuthStore.clear()
            AuthCredentialStore.saveAuthorizationHeader(null)
            _state.update {
                it.copy(
                    isLoading = false,
                    isBusy = false,
                    isAuthenticated = false,
                    accountManagementUrl = null,
                    password = "",
                    pendingOidcState = null,
                    authorizationUrlToOpen = null,
                    error = null,
                )
            }
        }
    }
}
