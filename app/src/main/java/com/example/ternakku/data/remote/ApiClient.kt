package com.example.ternakku.data.remote

import com.example.ternakku.data.local.SessionStore
import com.example.ternakku.data.remote.dto.ApiErrorDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

internal class ApiClient(baseUrl: String, sessionStore: SessionStore) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val converter = MoshiConverterFactory.create(moshi).withNullSerialization()
    private val publicClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    val errorAdapter = moshi.adapter(ApiErrorDto::class.java)
    private val catalogClient = publicClient.newBuilder()
        .callTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .addInterceptor(AuthInterceptor(sessionStore, errorAdapter))
        .build()

    val auth: AuthApiService = retrofit(baseUrl, publicClient).create(AuthApiService::class.java)
    val katalog: KatalogApiService = retrofit(baseUrl, catalogClient).create(KatalogApiService::class.java)

    private fun retrofit(baseUrl: String, client: OkHttpClient) = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(converter)
        .build()
}
