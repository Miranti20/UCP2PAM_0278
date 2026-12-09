package com.example.ternakku.data.repository

import com.example.ternakku.data.remote.KatalogApiService
import com.example.ternakku.data.remote.dto.ApiErrorDto
import com.example.ternakku.data.remote.dto.DataResponseDto
import com.example.ternakku.data.remote.dto.HewanDto
import com.example.ternakku.data.remote.dto.HewanRequestDto
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.ResponseBody
import retrofit2.HttpException
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException

internal sealed interface KatalogResult<out T> {
    data class Success<T>(val data: T) : KatalogResult<T>
    data class Error(val message: String, val statusCode: Int? = null) : KatalogResult<Nothing>
}

internal class KatalogRepository(
    private val api: KatalogApiService,
    private val errorAdapter: JsonAdapter<ApiErrorDto>,
) {
    private val requestMutex = Mutex()
    private val _hewan = MutableStateFlow<List<HewanDto>>(emptyList())
    val hewan = _hewan.asStateFlow()

    // Urutkan permintaan dan perubahan cache bersama, sehingga GET lama tidak menimpa hasil mutasi.
    suspend fun refresh(): KatalogResult<Unit> = requestMutex.withLock {
        when (val result = execute { api.getAll().toResult() }) {
            is KatalogResult.Success -> {
                _hewan.value = result.data.toList()
                KatalogResult.Success(Unit)
            }
            is KatalogResult.Error -> result
        }
    }

    suspend fun search(query: String): KatalogResult<List<HewanDto>> = requestMutex.withLock {
        execute { api.getAll(query).toResult() }
    }

    suspend fun getById(id: Int): KatalogResult<HewanDto> = receiveHewan {
        api.getById(id)
    }

    suspend fun create(request: HewanRequestDto, requestId: String? = null): KatalogResult<HewanDto> =
        receiveHewan(mutation = true) { api.create(request, requestId) }

    suspend fun update(id: Int, request: HewanRequestDto): KatalogResult<HewanDto> =
        receiveHewan(mutation = true) { api.update(id, request) }

    suspend fun delete(id: Int): KatalogResult<Unit> = requestMutex.withLock {
        execute(mutation = true) {
            val response = api.delete(id)
            if (response.success) KatalogResult.Success(Unit) else rejected(response.message)
        }.also { result ->
            if (result is KatalogResult.Success) _hewan.value = _hewan.value.filterNot { it.id == id }
        }
    }

    private suspend fun receiveHewan(
        mutation: Boolean = false,
        load: suspend () -> DataResponseDto<HewanDto>,
    ): KatalogResult<HewanDto> = requestMutex.withLock {
        execute(mutation) { load().toResult(mutation) }.also { result ->
            if (result is KatalogResult.Success) {
                val current = _hewan.value
                val updated = result.data
                _hewan.value = if (current.any { it.id == updated.id }) {
                    current.map { if (it.id == updated.id) updated else it }
                } else {
                    listOf(updated) + current
                }
            }
        }
    }

    private suspend fun <T> execute(
        mutation: Boolean = false,
        request: suspend () -> KatalogResult<T>,
    ): KatalogResult<T> = try {
        request()
    } catch (error: HttpException) {
        error.toResult(mutation)
    } catch (_: JsonDataException) {
        requestError("Format respons server tidak sesuai.", mutation)
    } catch (_: JsonEncodingException) {
        requestError("Format respons server tidak sesuai.", mutation)
    } catch (_: EOFException) {
        requestError("Respons server tidak lengkap.", mutation)
    } catch (_: InterruptedIOException) {
        requestError("Waktu tunggu server habis.", mutation)
    } catch (_: IOException) {
        requestError("Tidak dapat terhubung ke server.", mutation)
    }

    private suspend fun requestError(message: String, mutation: Boolean): KatalogResult.Error {
        currentCoroutineContext().ensureActive()
        return KatalogResult.Error(
            if (mutation) {
                "$message Muat ulang katalog untuk memeriksa apakah perubahan tersimpan sebelum mencoba lagi."
            } else {
                "$message Coba lagi."
            },
        )
    }

    private suspend fun HttpException.toResult(mutation: Boolean): KatalogResult.Error {
        currentCoroutineContext().ensureActive()
        val status = code()
        val validationMessage = response()?.errorBody()?.use { body ->
            if (status == 400 || status == 422) body.validationMessage() else null
        }
        val message = validationMessage ?: when (status) {
            400, 422 -> "Periksa kembali data hewan yang kamu masukkan."
            401 -> "Sesi berakhir. Silakan masuk kembali."
            403 -> "Kamu tidak memiliki izin untuk tindakan ini."
            404 -> "Data hewan tidak ditemukan."
            409 -> "Perubahan bertentangan dengan data yang ada. Muat ulang katalog."
            429 -> "Terlalu banyak permintaan. Coba lagi nanti."
            in 500..599 -> "Server sedang bermasalah. Coba lagi nanti."
            else -> "Permintaan gagal (HTTP $status)."
        }
        if (mutation && status in 500..599) {
            return requestError("Respons server gagal diterima dengan pasti.", true).copy(statusCode = status)
        }
        return KatalogResult.Error(message, status)
    }

    private fun ResponseBody.validationMessage(): String? = try {
        errorAdapter.fromJson(source())?.errors.orEmpty()
            .mapNotNull { it.msg?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .take(3)
            .joinToString("\n")
            .takeIf(String::isNotEmpty)
    } catch (_: JsonDataException) {
        null
    } catch (_: IOException) {
        null
    }

    private suspend fun <T : Any> DataResponseDto<T>.toResult(mutation: Boolean = false): KatalogResult<T> = when {
        !success -> rejected(message)
        data == null -> requestError("Respons server tidak memuat data hewan.", mutation)
        else -> KatalogResult.Success(data)
    }

    private fun rejected(message: String): KatalogResult.Error =
        KatalogResult.Error(message.trim().ifEmpty { "Permintaan ditolak oleh server." })
}
