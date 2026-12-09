package com.example.ternakku.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.data.repository.AuthRepository
import com.example.ternakku.ui.request
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException

internal sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data object StorageError : SessionState
    data class SignedIn(val sessionId: String) : SessionState
}

internal class SessionViewModel(private val repository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state = _state.asStateFlow()
    private var observeJob: Job? = null

    init {
        observeSession()
    }

    fun observeSession() {
        observeJob?.cancel()
        _state.value = SessionState.Loading
        observeJob = viewModelScope.launch {
            repository.activeSessionIds
                .catch {
                    if (it !is IOException) throw it
                    _state.value = SessionState.StorageError
                }
                .collect { id ->
                    _state.value = if (id == null) SessionState.SignedOut else SessionState.SignedIn(id)
                }
        }
    }

    fun logout() {
        viewModelScope.launch {
            request { repository.logout() }.onFailure {
                observeJob?.cancel()
                _state.value = SessionState.StorageError
            }
        }
    }
}
