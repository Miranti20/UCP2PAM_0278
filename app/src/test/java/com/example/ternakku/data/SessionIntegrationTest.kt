package com.example.ternakku.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.ternakku.data.local.DataStoreSessionStore
import com.example.ternakku.data.remote.ApiClient
import com.example.ternakku.data.remote.dto.HewanRequestDto
import com.example.ternakku.data.remote.dto.LoginRequestDto
import com.example.ternakku.data.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class SessionIntegrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private lateinit var storageJob: Job
    private lateinit var sessionStore: DataStoreSessionStore
    private lateinit var client: ApiClient
    private lateinit var storageFile: File

    @Before
    fun setUp() {
        server.start()
        storageFile = File(folder.root, "session.preferences_pb")
        createDataStore()
        client = ApiClient(server.url("/api/v1/").toString(), sessionStore)
    }

    @After
    fun tearDown() = runBlocking {
        storageJob.cancelAndJoin()
        server.shutdown()
    }

    @Test
    fun loginSavesTokenAndCatalogSendsBearer() = runBlocking {
        enqueue("""{"message":"Login Berhasil","token":"token-lokal","user":{"id":"akun-1","username":"penguji"}}""")
        enqueue("""{"success":true,"message":"ok","data":[]}""")
        AuthRepository(client.auth, sessionStore).login("uji@example.test", "kata-sandi-uji")
        assertEquals("token-lokal", sessionStore.sessions.first()?.token)
        assertTrue(requireNotNull(client.katalog.getAll().data).isEmpty())

        val login = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("/api/v1/auth/login", login.path)
        assertNull(login.getHeader("Authorization"))
        val catalog = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("/api/v1/hewan", catalog.path)
        assertEquals("Bearer token-lokal", catalog.getHeader("Authorization"))
    }

    @Test
    fun protected401ClearsPersistedSession() = runBlocking {
        sessionStore.save("token-lokal")
        enqueue("""{"message":"Sesi habis"}""", 401)
        expectHttp(401) { client.katalog.getAll() }
        assertNull(sessionStore.sessions.first())
        storageJob.cancelAndJoin()
        createDataStore()
        assertNull(sessionStore.sessions.first())
    }

    @Test
    fun failedLoginDoesNotClearAStoredSessionOrSendItsBearer() = runBlocking {
        sessionStore.save("token-aktif")
        enqueue("""{"message":"Password salah"}""", 401)
        expectHttp(401) { client.auth.login(LoginRequestDto("uji@example.test", "kata-sandi-salah")) }
        assertEquals("token-aktif", sessionStore.sessions.first()?.token)
        assertNull(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).getHeader("Authorization"))
    }

    @Test
    fun onlyTheReferenceBackendTokenErrorClearsSessionOn403() = runBlocking {
        sessionStore.save("token-lokal")
        enqueue("""{"message":"Izin ditolak"}""", 403)
        enqueue("""{"message":"Token tidak valid atau kadaluarsa"}""", 403)
        expectHttp(403) { client.katalog.getAll() }
        assertEquals("token-lokal", sessionStore.sessions.first()?.token)
        expectHttp(403) { client.katalog.getAll() }
        assertNull(sessionStore.sessions.first())
    }

    @Test
    fun newerLoginSurvivesInvalidationForAnOlderRequestWithIdenticalToken() = runBlocking {
        sessionStore.save("jwt-yang-sama")
        val oldId = requireNotNull(sessionStore.sessions.first()).id
        sessionStore.save("jwt-yang-sama")
        val newId = requireNotNull(sessionStore.sessions.first()).id

        sessionStore.clearIfCurrent(oldId)
        assertNotEquals(oldId, newId)
        assertEquals(newId, sessionStore.sessions.first()?.id)

        storageJob.cancelAndJoin()
        createDataStore()
        assertEquals(newId, sessionStore.sessions.first()?.id)
        assertEquals("jwt-yang-sama", sessionStore.sessions.first()?.token)
    }

    @Test
    fun catalogMapsDateFieldAndUsesBodyOnlyForWrites() = runBlocking {
        sessionStore.save("token-lokal")
        val animal = """{"id":7,"nama":"Domba","jenis":"Domba","tanggal_lahir":null,"harga":200000,"status":"tersedia"}"""
        val envelope = """{"success":true,"message":"ok","data":$animal}"""
        enqueue(envelope, 201)
        enqueue(envelope)
        enqueue(envelope)
        enqueue("""{"success":true,"message":"Data hewan berhasil dihapus"}""")
        val write = HewanRequestDto("Domba", "Domba", null, 200000, "tersedia")

        assertEquals(7, client.katalog.create(write).data?.id)
        assertNull(requireNotNull(client.katalog.getById(7).data).tanggalLahir)
        assertEquals("tersedia", client.katalog.update(7, write).data?.status)
        assertTrue(client.katalog.delete(7).success)

        val create = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertTrue(create.body.readUtf8().contains("\"tanggal_lahir\":null"))
        for (method in listOf("GET", "PUT", "DELETE")) {
            val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            assertEquals(method, request.method)
            assertEquals("/api/v1/hewan/7", request.path)
            assertEquals("Bearer token-lokal", request.getHeader("Authorization"))
            if (method != "PUT") assertEquals(0L, request.bodySize)
        }
    }

    @Test
    fun catalogSearchUsesJwtAndSendsQuery() = runBlocking {
        sessionStore.save("token-lokal")
        enqueue("""{"success":true,"message":"ok","data":[]}""")
        assertTrue(requireNotNull(client.katalog.getAll("Domba Bali").data).isEmpty())
        val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals("/api/v1/hewan", request.requestUrl?.encodedPath)
        assertEquals("Domba Bali", request.requestUrl?.queryParameter("q"))
        assertEquals("Bearer token-lokal", request.getHeader("Authorization"))
    }

    @Test
    fun rejectsSessionWhenWritingDataStoreFails() = runBlocking {
        val persisted = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(storageJob + Dispatchers.IO)
        ) { File(folder.root, "fault.preferences_pb") }
        var failWrites = false
        val storage = object : DataStore<Preferences> {
            override val data = persisted.data
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                if (failWrites) throw IOException("Disk simulasi gagal")
                return persisted.updateData(transform)
            }
        }
        val sessions = DataStoreSessionStore(storage)
        val authenticated = ApiClient(server.url("/api/v1/").toString(), sessions)
        sessions.save("token-lokal")
        failWrites = true
        enqueue("""{"message":"Sesi habis"}""", 401)
        expectHttp(401) { authenticated.katalog.getAll() }
        assertNull(sessions.sessions.first())
    }

    @Test
    fun createRequestSendsIdempotencyKey() = runBlocking {
        sessionStore.save("token-lokal")
        enqueue("""{"success":true,"message":"ok","data":{"id":7,"nama":"Sapi","jenis":"Sapi","harga":200}}""", 201)
        val key = UUID.randomUUID().toString()
        val write = HewanRequestDto("Sapi", "Sapi", null, 200, "tersedia")
        assertEquals(7, client.katalog.create(write, key).data?.id)
        val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        assertEquals(key, request.getHeader("Idempotency-Key"))
    }

    private fun createDataStore() {
        storageJob = SupervisorJob()
        val scope = CoroutineScope(storageJob + Dispatchers.IO)
        sessionStore = DataStoreSessionStore(PreferenceDataStoreFactory.create(scope = scope) { storageFile })
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(json))
    }

    private suspend fun expectHttp(expected: Int, action: suspend () -> Unit) {
        try {
            action()
            fail("Expected HTTP $expected")
        } catch (error: HttpException) {
            assertEquals(expected, error.code())
        }
    }
}
