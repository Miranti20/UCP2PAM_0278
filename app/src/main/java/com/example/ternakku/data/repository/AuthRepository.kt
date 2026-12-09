package com.example.ternakku.data.repository

import com.example.ternakku.data.local.SessionStore
import com.example.ternakku.data.remote.AuthApiService
import com.example.ternakku.data.remote.dto.LoginRequestDto
import kotlinx.coroutines.flow.map

internal class AuthRepository(
    private val api: AuthApiService,
    private val sessionStore: SessionStore,
) {
    val activeSessionIds = sessionStore.sessions.map { it?.id }

    suspend fun login(email: String, password: String) {
        val response = api.login(LoginRequestDto(email, password))
        check(response.token.isNotBlank()) { "Server tidak mengirim token sesi" }
        sessionStore.save(response.token)
    }

    suspend fun logout() = sessionStore.clear()
}
