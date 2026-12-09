package com.example.ternakku

import android.app.Application
import android.content.Context
import com.example.ternakku.data.local.DataStoreSessionStore
import com.example.ternakku.data.remote.ApiClient
import com.example.ternakku.data.repository.AuthRepository
import com.example.ternakku.data.repository.KatalogRepository

class TernakApplication : Application() {
    internal val container by lazy { AppContainer(this) }
}

internal class AppContainer(context: Context) {
    private val sessionStore = DataStoreSessionStore(context)
    private val api = ApiClient(BuildConfig.API_BASE_URL, sessionStore)

    val auth = AuthRepository(api.auth, sessionStore)
    fun createKatalogRepository() = KatalogRepository(api.katalog, api.errorAdapter)
}
