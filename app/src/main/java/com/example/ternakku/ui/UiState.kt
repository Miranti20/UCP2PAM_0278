package com.example.ternakku.ui

import com.squareup.moshi.JsonDataException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

internal sealed interface UiState<out T> {
    val data: T?

    data class Loading<T>(override val data: T? = null) : UiState<T>
    data class Success<T>(override val data: T) : UiState<T>
    data class Error<T>(val message: String, override val data: T? = null) : UiState<T>
}

internal data class ActionState(
    val running: Boolean = false,
    val completed: Boolean = false,
    val error: String? = null,
)

internal suspend fun <T> request(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    Result.failure(error)
}

internal fun Throwable.uiMessage(isLogin: Boolean = false): String = when (this) {
    is HttpException -> when (code()) {
        400, 422 -> "Periksa kembali data yang kamu masukkan."
        401 -> if (isLogin) "Email atau kata sandi salah." else "Silakan masuk kembali."
        403 -> "Kamu tidak memiliki izin untuk tindakan ini."
        404 -> "Data hewan tidak ditemukan."
        409 -> "Data yang dimasukkan sudah terdaftar."
        in 500..599 -> "Server sedang bermasalah. Coba lagi nanti."
        else -> "Permintaan gagal (HTTP ${code()})."
    }
    is JsonDataException -> "Format respons server tidak sesuai."
    is IOException -> "Tidak dapat mengakses server atau penyimpanan. Coba lagi."
    else -> "Permintaan tidak dapat diselesaikan."
}
