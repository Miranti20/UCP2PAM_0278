package com.example.ternakku.ui.katalog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.data.remote.dto.HewanDto
import com.example.ternakku.data.remote.dto.HewanRequestDto
import com.example.ternakku.data.repository.KatalogRepository
import com.example.ternakku.data.repository.KatalogResult
import com.example.ternakku.ui.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private data class SearchInput(val query: String, val snapshot: List<HewanDto>)
private data class SearchResult(val input: SearchInput, val result: KatalogResult<List<HewanDto>>)

@OptIn(ExperimentalCoroutinesApi::class)
internal class KatalogViewModel(private val repository: KatalogRepository) : ViewModel() {
    private val refreshState = MutableStateFlow<UiState<Unit>?>(null)
    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    private val remoteSearch = combine(query, repository.hewan, refreshState) { input, hewan, request ->
        val keyword = input.trim()
        if (keyword.isEmpty() || request is UiState.Loading) null else SearchInput(keyword, hewan)
    }.distinctUntilChanged().mapLatest { input ->
        input?.let {
            delay(250)
            SearchResult(it, repository.search(it.query))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state = combine(repository.hewan, query, refreshState, remoteSearch) { hewan, input, request, remote ->
        val search = input.trim()
        val filtered = if (search.isEmpty()) hewan else hewan.filter {
            it.nama.contains(search, ignoreCase = true) ||
                it.jenis.contains(search, ignoreCase = true) ||
                it.status?.contains(search, ignoreCase = true) == true
        }
        val cached = filtered.takeIf { hewan.isNotEmpty() }
        val matchingResult = remote?.takeIf { it.input.query == search && it.input.snapshot == hewan }?.result
        when (matchingResult) {
            is KatalogResult.Success -> UiState.Success(matchingResult.data)
            is KatalogResult.Error -> UiState.Error(matchingResult.message, cached)
            null -> when (request) {
                is UiState.Success -> UiState.Success(filtered)
                is UiState.Error -> UiState.Error(request.message, cached)
                null, is UiState.Loading -> UiState.Loading(cached)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading())

    init {
        refresh()
    }

    fun setQuery(value: String) {
        _query.value = value.take(100)
    }

    fun refresh() {
        if (!refreshState.startLoading()) return
        viewModelScope.launch {
            refreshState.value = repository.refresh().toUiState()
        }
    }
}

internal class DetailHewanViewModel(
    private val repository: KatalogRepository,
    private val id: Int,
) : ViewModel() {
    private val detailRequest = MutableStateFlow<UiState<Unit>?>(null)
    val state = combine(detailRequest, repository.hewan) { request, hewan ->
        when (request) {
            is UiState.Success -> {
                val current = hewan.firstOrNull { it.id == id }
                if (current == null) UiState.Error("Data hewan tidak ditemukan.") else UiState.Success(current)
            }
            is UiState.Error -> UiState.Error(request.message)
            null, is UiState.Loading -> UiState.Loading()
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading())

    private val _deleteState = MutableStateFlow<UiState<Unit>?>(null)
    val deleteState = _deleteState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_deleteState.value is UiState.Loading || _deleteState.value is UiState.Success) return
        if (!detailRequest.startLoading()) return
        viewModelScope.launch {
            detailRequest.value = repository.getById(id).toActionState()
        }
    }

    fun delete() {
        if (!_deleteState.startLoading(allowAfterSuccess = false)) return
        viewModelScope.launch {
            _deleteState.value = repository.delete(id).toUiState()
        }
    }
}

internal class FormHewanViewModel(
    private val repository: KatalogRepository,
    private val id: Int? = null,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val _initial = MutableStateFlow<UiState<HewanDto?>?>(null)
    val initial = _initial.asStateFlow()
    private val _saveState = MutableStateFlow<UiState<Unit>?>(null)
    val saveState = _saveState.asStateFlow()

    init {
        load()
    }

    fun load() {
        if (!_initial.startLoading()) return
        if (id == null) {
            _initial.value = UiState.Success(null)
            return
        }
        viewModelScope.launch {
            _initial.value = repository.getById(id).toUiState()
        }
    }

    fun save(form: HewanForm) {
        if (!_saveState.startLoading(allowAfterSuccess = false)) return
        val error = form.validate().firstMessage
        if (error != null) {
            _saveState.value = UiState.Error(error)
            return
        }

        val payload = form.toRequest()
        val requestId = if (id == null) keyFor(payload) else null
        viewModelScope.launch {
            val result = if (id == null) repository.create(payload, requestId) else repository.update(id, payload)
            _saveState.value = result.toActionState()
        }
    }

    private fun keyFor(payload: HewanRequestDto): String {
        val fields = arrayListOf(payload.nama, payload.jenis, payload.tanggalLahir.orEmpty(),
            payload.harga.toString(), payload.status)
        if (savedState.get<ArrayList<String>>("create_fields") == fields) {
            savedState.get<String>("create_key")?.let { return it }
        }
        return UUID.randomUUID().toString().also { key ->
            savedState["create_fields"] = fields
            savedState["create_key"] = key
        }
    }
}

private fun <T> KatalogResult<T>.toUiState(): UiState<T> = when (this) {
    is KatalogResult.Success -> UiState.Success(data)
    is KatalogResult.Error -> UiState.Error(message)
}

private fun <T> MutableStateFlow<UiState<T>?>.startLoading(allowAfterSuccess: Boolean = true): Boolean {
    val current = value
    if (current is UiState.Loading || (!allowAfterSuccess && current is UiState.Success)) return false
    return compareAndSet(current, UiState.Loading())
}

private fun KatalogResult<*>.toActionState(): UiState<Unit> = when (this) {
    is KatalogResult.Success -> UiState.Success(Unit)
    is KatalogResult.Error -> UiState.Error(message)
}
