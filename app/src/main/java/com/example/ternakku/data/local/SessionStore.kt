package com.example.ternakku.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

private val Context.sessionDataStore by preferencesDataStore(name = "ternakku_session")

internal class StoredSession(val id: String, val token: String)

internal interface SessionStore {
    val sessions: Flow<StoredSession?>
    suspend fun save(token: String)
    suspend fun clear()
    suspend fun clearIfCurrent(sessionId: String)
}

internal class DataStoreSessionStore(
    private val dataStore: DataStore<Preferences>,
) : SessionStore {
    constructor(context: Context) : this(context.applicationContext.sessionDataStore)

    private val edits = Mutex()
    private val locallyRejected = MutableStateFlow<String?>(null)

    override val sessions = combine(dataStore.data, locallyRejected) { preferences, rejected ->
        val id = preferences[SESSION_ID]
        val token = preferences[TOKEN]
        if (id != null && id != rejected && !token.isNullOrBlank()) StoredSession(id, token) else null
    }

    override suspend fun save(token: String) {
        edits.withLock {
            dataStore.edit { preferences ->
                preferences[SESSION_ID] = UUID.randomUUID().toString()
                preferences[TOKEN] = token
            }
        }
    }

    override suspend fun clear() = edits.withLock {
        dataStore.data.first()[SESSION_ID]?.let { locallyRejected.value = it }
        deleteStoredToken()
    }

    override suspend fun clearIfCurrent(sessionId: String) = edits.withLock {
        if (dataStore.data.first()[SESSION_ID] != sessionId) return@withLock
        // Segera tutup sesi di aplikasi meski penghapusan dari disk gagal.
        locallyRejected.value = sessionId
        deleteStoredToken()
    }

    private suspend fun deleteStoredToken() {
        dataStore.edit { preferences ->
            preferences.remove(SESSION_ID)
            preferences.remove(TOKEN)
        }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("access_token")
        val SESSION_ID = stringPreferencesKey("session_id")
    }
}
