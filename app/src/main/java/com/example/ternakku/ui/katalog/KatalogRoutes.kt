package com.example.ternakku.ui.katalog

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ternakku.ui.UiState

@Composable
internal fun KatalogRoute(
    viewModel: KatalogViewModel,
    onAdd: () -> Unit,
    onOpen: (Int) -> Unit,
    onLogout: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    KatalogScreen(
        state = state,
        query = query,
        onQueryChange = viewModel::setQuery,
        onRefresh = viewModel::refresh,
        onAdd = onAdd,
        onOpen = onOpen,
        onLogout = onLogout,
    )
}

@Composable
internal fun DetailHewanRoute(
    viewModel: DetailHewanViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val deletion by viewModel.deleteState.collectAsStateWithLifecycle()
    var showConfirm by rememberSaveable { mutableStateOf(false) }

    val deleted = deletion is UiState.Success
    val canLeave = deletion !is UiState.Loading && !deleted
    BackHandler(enabled = !canLeave) { }
    LaunchedEffect(deleted) {
        if (deleted) onBack()
    }

    DetailHewanScreen(
        state = state,
        deletion = deletion,
        showConfirm = showConfirm,
        onBack = if (canLeave) onBack else null,
        onRetry = viewModel::refresh,
        onEdit = onEdit,
        onRequestDelete = { showConfirm = true },
        onCancelDelete = { showConfirm = false },
        onConfirmDelete = {
            showConfirm = false
            viewModel.delete()
        },
    )
}

@Composable
internal fun FormHewanRoute(viewModel: FormHewanViewModel, editing: Boolean, onBack: () -> Unit) {
    val initial by viewModel.initial.collectAsStateWithLifecycle()
    val saving by viewModel.saveState.collectAsStateWithLifecycle()
    var submitted by rememberSaveable { mutableStateOf(false) }
    val loaded = initial
    val draft = if (loaded is UiState.Success) {
        rememberSaveable(loaded.data?.id, stateSaver = HewanFormSaver) {
            mutableStateOf(HewanForm.from(loaded.data))
        }
    } else {
        null
    }

    val state = when (loaded) {
        is UiState.Success -> UiState.Success(checkNotNull(draft).value)
        is UiState.Error -> UiState.Error(loaded.message)
        null, is UiState.Loading -> UiState.Loading()
    }

    val saved = saving is UiState.Success
    val canLeave = saving !is UiState.Loading && !saved
    BackHandler(enabled = !canLeave) { }
    LaunchedEffect(saved) {
        if (saved) onBack()
    }

    FormHewanScreen(
        state = state,
        saving = saving,
        errors = if (submitted) draft?.value?.validate() ?: HewanFieldErrors() else HewanFieldErrors(),
        editing = editing,
        onBack = if (canLeave) onBack else null,
        onRetry = viewModel::load,
        onFormChange = { change -> if (draft != null) draft.value = change(draft.value) },
        onSave = {
            submitted = true
            draft?.value?.let { form ->
                if (form.validate().firstMessage == null) viewModel.save(form)
            }
        },
    )
}

private val HewanFormSaver = listSaver<HewanForm, String>(
    save = { listOf(it.nama, it.jenis, it.tanggal, it.harga, it.status) },
    restore = { HewanForm(it[0], it[1], it[2], it[3], it[4]) },
)
