package com.example.ternakku.data

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.ternakku.data.remote.KatalogApiService
import com.example.ternakku.data.remote.dto.ApiErrorDto
import com.example.ternakku.data.remote.dto.DataResponseDto
import com.example.ternakku.data.remote.dto.DeleteResponseDto
import com.example.ternakku.data.remote.dto.HewanDto
import com.example.ternakku.data.remote.dto.HewanRequestDto
import com.example.ternakku.data.repository.KatalogRepository
import com.example.ternakku.data.repository.KatalogResult
import com.example.ternakku.ui.UiState
import com.example.ternakku.ui.katalog.DetailHewanViewModel
import com.example.ternakku.ui.katalog.FormHewanViewModel
import com.example.ternakku.ui.katalog.HewanForm
import com.example.ternakku.ui.katalog.KatalogViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class KatalogStateTest {
    @Test
    fun listSearchAndDetailFollowMutationsWithoutReloading() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val api = CatalogApi()
        val repository = repository(api)
        val list = KatalogViewModel(repository)
        val create = FormHewanViewModel(repository)
        var detail: DetailHewanViewModel? = null
        var edit: FormHewanViewModel? = null

        try {
            runCurrent()
            list.setQuery(" SAPI ")
            runCurrent()
            assertEquals(listOf(1), list.state.value.data?.map(HewanDto::id))

            repeat(2) { create.save(HewanForm("Sapi baru", "Sapi", harga = "3000")) }
            runCurrent()
            assertEquals(1, api.createCalls)
            assertTrue(create.saveState.value is UiState.Success)
            assertEquals(listOf(2, 1), list.state.value.data?.map(HewanDto::id))

            val detailModel = DetailHewanViewModel(repository, 2).also { detail = it }
            val editModel = FormHewanViewModel(repository, 2).also { edit = it }
            runCurrent()
            editModel.save(HewanForm("Kambing baru", "Kambing", harga = "3000", status = "terjual"))
            runCurrent()
            assertEquals("Kambing baru", detailModel.state.value.data?.nama)
            assertEquals(listOf(1), list.state.value.data?.map(HewanDto::id))

            list.setQuery("terJUAL")
            runCurrent()
            assertEquals(listOf(2), list.state.value.data?.map(HewanDto::id))
            repeat(2) { detailModel.delete() }
            runCurrent()
            assertTrue(detailModel.deleteState.value is UiState.Success)
            assertEquals(emptyList<Int>(), list.state.value.data?.map(HewanDto::id))
            assertEquals(1, api.deleteCalls)
            assertEquals(1, api.listCalls)
        } finally {
            detail?.viewModelScope?.coroutineContext?.get(Job)?.cancelAndJoin()
            edit?.viewModelScope?.coroutineContext?.get(Job)?.cancelAndJoin()
            create.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            list.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun refreshThatStartsFirstCannotOverwriteTheLaterUpdate() = runTest {
        val api = CatalogApi()
        val repository = repository(api)
        val ready = CompletableDeferred<Unit>()
        val allowResponse = CompletableDeferred<Unit>()
        api.loadList = {
            val oldSnapshot = api.animals.toList()
            ready.complete(Unit)
            allowResponse.await()
            response(oldSnapshot)
        }

        val oldRefresh = async { repository.refresh() }
        ready.await()
        val update = async { repository.update(1, write.copy(nama = "Sapi baru")) }
        runCurrent()
        assertEquals(0, api.updateCalls)

        allowResponse.complete(Unit)
        assertTrue(oldRefresh.await() is KatalogResult.Success)
        assertTrue(update.await() is KatalogResult.Success)
        assertEquals("Sapi baru", repository.hewan.value.single().nama)
    }

    @Test
    fun repositoryReportsTimeoutAndValidationAndKeepsLastConfirmedCatalog() = runTest {
        val api = CatalogApi()
        val repository = repository(api)
        repository.refresh()
        val cached = repository.hewan.value

        api.loadList = { throw SocketTimeoutException("internal network detail") }
        val refresh = repository.refresh() as KatalogResult.Error
        assertTrue(refresh.message.contains("Waktu tunggu"))
        assertNull(refresh.statusCode)
        assertEquals(cached, repository.hewan.value)

        api.createAnimal = { throw SocketTimeoutException("timed out during write") }
        val writeTimeout = repository.create(write) as KatalogResult.Error
        assertTrue(writeTimeout.message.contains("Muat ulang katalog"))
        assertEquals(1, api.createCalls)
        assertEquals(cached, repository.hewan.value)

        api.createAnimal = {
            throw httpError(422, """{"errors":[{"path":"harga","msg":"Harga harus lebih dari nol"}]}""")
        }
        val validation = repository.create(write) as KatalogResult.Error
        assertEquals(422, validation.statusCode)
        assertEquals("Harga harus lebih dari nol", validation.message)
        assertEquals(cached, repository.hewan.value)
    }

    @Test
    fun repositoryHandlesOfflineServerAndUnexpectedResponses() = runTest {
        val api = CatalogApi()
        val repository = repository(api)
        api.loadList = { throw IOException("backend host details") }
        assertEquals("Tidak dapat terhubung ke server. Coba lagi.", (repository.refresh() as KatalogResult.Error).message)

        api.loadList = { throw httpError(503, "<html>internal server details</html>") }
        val serverError = repository.refresh() as KatalogResult.Error
        assertEquals(503, serverError.statusCode)
        assertEquals("Server sedang bermasalah. Coba lagi nanti.", serverError.message)

        api.loadList = { DataResponseDto(success = true, message = "OK", data = null) }
        val invalidResponse = repository.refresh() as KatalogResult.Error
        assertTrue(invalidResponse.message.contains("tidak memuat data"))

        api.createAnimal = { DataResponseDto(success = false, message = "Penyimpanan ditolak") }
        assertEquals("Penyimpanan ditolak", (repository.create(write) as KatalogResult.Error).message)
        assertTrue(repository.hewan.value.isEmpty())
    }

    @Test
    fun cancelledRefreshReleasesTheLockAndNewSessionStartsEmpty() = runTest {
        val api = CatalogApi()
        val repository = repository(api)
        val started = CompletableDeferred<Unit>()
        api.loadList = {
            started.complete(Unit)
            awaitCancellation()
        }

        val cancelled = launch { repository.refresh() }
        started.await()
        cancelled.cancelAndJoin()

        assertTrue(repository.create(write) is KatalogResult.Success)
        assertEquals(1, repository.hewan.value.size)
        assertTrue(repository(api).hewan.value.isEmpty())
    }

    @Test
    fun sameDraftReusesCreateKeyAfterTimeoutAndViewModelRecreation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val api = CatalogApi().apply { createAnimal = { throw SocketTimeoutException("timeout") } }
        val repository = repository(api)
        val savedState = SavedStateHandle()
        val first = FormHewanViewModel(repository, savedState = savedState)
        val reopened = FormHewanViewModel(repository, savedState = savedState)
        try {
            val draft = HewanForm("Domba baru", "Domba", harga = "3000")
            first.save(draft)
            runCurrent()
            reopened.save(draft)
            runCurrent()
            reopened.save(draft.copy(harga = "5000"))
            runCurrent()
            assertEquals(3, api.requestIds.size)
            assertTrue(!api.requestIds[0].isNullOrBlank())
            assertEquals(api.requestIds[0], api.requestIds[1])
            assertTrue(api.requestIds[1] != api.requestIds[2])
        } finally {
            reopened.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            first.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun searchFetchesServerAndKeepsCacheUntouched() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val api = CatalogApi()
        val repository = repository(api)
        val list = KatalogViewModel(repository)
        try {
            runCurrent()
            val external = HewanDto(2, "Domba baru", "Domba", harga = 3000, status = "tersedia")
            api.animals = api.animals + external
            list.setQuery("domba")
            advanceTimeBy(251)
            runCurrent()
            assertEquals(listOf("domba"), api.searchCalls)
            assertEquals(listOf(2), list.state.value.data?.map(HewanDto::id))
            assertEquals(listOf(1), repository.hewan.value.map(HewanDto::id))
        } finally {
            list.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }

    private fun repository(api: KatalogApiService): KatalogRepository {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        return KatalogRepository(api, moshi.adapter(ApiErrorDto::class.java))
    }

    private class CatalogApi : KatalogApiService {
        var animals = listOf(HewanDto(1, "Sapi lama", "Sapi", harga = 2000, status = "tersedia"))
        var listCalls = 0
        var createCalls = 0
        var updateCalls = 0
        var deleteCalls = 0
        val requestIds = mutableListOf<String?>()
        val searchCalls = mutableListOf<String>()
        var loadList: suspend () -> DataResponseDto<List<HewanDto>> = { response(animals) }
        var createAnimal: suspend (HewanRequestDto) -> DataResponseDto<HewanDto> = { request ->
            val hewan = request.toHewan(2)
            animals = listOf(hewan) + animals
            response(hewan)
        }

        override suspend fun getAll(search: String?): DataResponseDto<List<HewanDto>> {
            if (search != null) {
                searchCalls += search
                return response(animals.filter {
                    it.nama.contains(search, true) || it.jenis.contains(search, true) ||
                        it.status?.contains(search, true) == true
                })
            }
            listCalls++
            return loadList()
        }

        override suspend fun getById(id: Int) = response(animals.single { it.id == id })

        override suspend fun create(request: HewanRequestDto, requestId: String?): DataResponseDto<HewanDto> {
            createCalls++
            requestIds += requestId
            return createAnimal(request)
        }

        override suspend fun update(id: Int, request: HewanRequestDto): DataResponseDto<HewanDto> {
            updateCalls++
            val updated = request.toHewan(id)
            animals = animals.map { if (it.id == id) updated else it }
            return response(updated)
        }

        override suspend fun delete(id: Int): DeleteResponseDto {
            deleteCalls++
            animals = animals.filterNot { it.id == id }
            return DeleteResponseDto(true, "Dihapus")
        }
    }

    private companion object {
        val write = HewanRequestDto("Sapi", "Sapi", null, 3000, "tersedia")

        fun <T> response(data: T) = DataResponseDto(success = true, message = "OK", data = data)

        fun httpError(status: Int, body: String) =
            HttpException(Response.error<Any>(status, body.toResponseBody()))

        fun HewanRequestDto.toHewan(id: Int) = HewanDto(id, nama, jenis, tanggalLahir, harga, status)
    }
}
