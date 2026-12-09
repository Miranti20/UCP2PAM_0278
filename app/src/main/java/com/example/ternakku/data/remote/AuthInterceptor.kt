package com.example.ternakku.data.remote

import com.example.ternakku.data.local.SessionStore
import com.example.ternakku.data.remote.dto.ApiErrorDto
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonDataException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

internal class AuthInterceptor(
    private val sessionStore: SessionStore,
    private val errorAdapter: JsonAdapter<ApiErrorDto>,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        // Retrofit suspend menjalankan interceptor sinkron ini pada worker OkHttp.
        val session = runBlocking { sessionStore.sessions.first() }
        val original = chain.request()
        val request = if (session == null) original else original.newBuilder()
            .header("Authorization", "Bearer ${session.token}")
            .build()

        val response = chain.proceed(request)
        if (session != null && response.rejectsSession()) {
            try {
                runBlocking { sessionStore.clearIfCurrent(session.id) }
            } catch (_: IOException) {
                // Repository tetap menerima status 401 dari server.
            }
        }
        return response
    }

    private fun Response.rejectsSession(): Boolean {
        if (code == 401) return true
        if (code != 403) return false

        // Backend referensi memakai 403 dan pesan ini untuk JWT yang gagal diverifikasi.
        return try {
            errorAdapter.fromJson(peekBody(8_192).string())?.message ==
                "Token tidak valid atau kadaluarsa"
        } catch (_: IOException) {
            false
        } catch (_: JsonDataException) {
            false
        }
    }
}
