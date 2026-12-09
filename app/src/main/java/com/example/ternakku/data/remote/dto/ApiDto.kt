package com.example.ternakku.data.remote.dto

import com.squareup.moshi.Json

internal data class LoginRequestDto(val email: String, val password: String)

internal data class LoginResponseDto(
    val message: String,
    val token: String,
    val user: LoginUserDto,
)

internal data class LoginUserDto(val id: String, val username: String)

internal data class HewanRequestDto(
    val nama: String,
    val jenis: String,
    @Json(name = "tanggal_lahir") val tanggalLahir: String?,
    val harga: Int,
    val status: String,
)

internal data class HewanDto(
    val id: Int,
    val nama: String,
    val jenis: String,
    @Json(name = "tanggal_lahir") val tanggalLahir: String? = null,
    val harga: Int,
    val status: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

internal data class DataResponseDto<T>(
    val success: Boolean,
    val message: String,
    val data: T? = null,
)

internal data class DeleteResponseDto(val success: Boolean, val message: String)
internal data class ApiErrorDto(
    val message: String? = null,
    val errors: List<ApiValidationErrorDto>? = null,
)

internal data class ApiValidationErrorDto(val msg: String? = null)
