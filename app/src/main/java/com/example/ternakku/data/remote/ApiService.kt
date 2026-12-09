package com.example.ternakku.data.remote

import com.example.ternakku.data.remote.dto.DataResponseDto
import com.example.ternakku.data.remote.dto.DeleteResponseDto
import com.example.ternakku.data.remote.dto.HewanDto
import com.example.ternakku.data.remote.dto.HewanRequestDto
import com.example.ternakku.data.remote.dto.LoginRequestDto
import com.example.ternakku.data.remote.dto.LoginResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

internal interface AuthApiService {
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): LoginResponseDto
}

internal interface KatalogApiService {
    @GET("hewan")
    suspend fun getAll(@Query("q") search: String? = null): DataResponseDto<List<HewanDto>>

    @GET("hewan/{id}")
    suspend fun getById(@Path("id") id: Int): DataResponseDto<HewanDto>

    @POST("hewan")
    suspend fun create(
        @Body request: HewanRequestDto,
        @Header("Idempotency-Key") requestId: String? = null,
    ): DataResponseDto<HewanDto>

    @PUT("hewan/{id}")
    suspend fun update(@Path("id") id: Int, @Body request: HewanRequestDto): DataResponseDto<HewanDto>

    @DELETE("hewan/{id}")
    suspend fun delete(@Path("id") id: Int): DeleteResponseDto
}
