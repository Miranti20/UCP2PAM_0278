package com.example.ternakku.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.data.repository.AuthRepository
import com.example.ternakku.ui.ActionState
import com.example.ternakku.ui.request
import com.example.ternakku.ui.uiMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class LoginViewModel(private val repository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(ActionState())
    val state = _state.asStateFlow()

    fun login(form: LoginForm) {
        val errors = form.validate()
        val current = _state.value
        if (current.running || current.completed) return
        if (!errors.isValid) {
            _state.compareAndSet(current, ActionState(error = errors.email ?: errors.password))
            return
        }
        if (!_state.compareAndSet(current, ActionState(running = true))) return

        viewModelScope.launch {
            _state.value = request { repository.login(form.email.trim(), form.password) }.fold(
                onSuccess = { ActionState(completed = true) },
                onFailure = { ActionState(error = it.uiMessage(isLogin = true)) },
            )
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }
}
