package com.example.ternakku.ui.katalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ternakku.ui.ErrorText
import com.example.ternakku.ui.Retry
import com.example.ternakku.ui.TernakScreen
import com.example.ternakku.ui.UiState

@Composable
internal fun FormHewanScreen(
    state: UiState<HewanForm>,
    saving: UiState<Unit>?,
    errors: HewanFieldErrors,
    editing: Boolean,
    onBack: (() -> Unit)?,
    onRetry: () -> Unit,
    onFormChange: ((HewanForm) -> HewanForm) -> Unit,
    onSave: () -> Unit,
) {
    TernakScreen(if (editing) "Ubah hewan" else "Tambah hewan", onBack) {
        when (state) {
            is UiState.Loading -> CircularProgressIndicator()
            is UiState.Error -> Retry(state.message, onRetry)
            is UiState.Success -> FieldsHewan(state.data, saving, errors, onFormChange, onSave)
        }
    }
}

@Composable
private fun FieldsHewan(
    form: HewanForm,
    saving: UiState<Unit>?,
    errors: HewanFieldErrors,
    onFormChange: ((HewanForm) -> HewanForm) -> Unit,
    onSave: () -> Unit,
) {
    val enabled = saving !is UiState.Loading && saving !is UiState.Success

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextFieldHewan(form.nama, "Nama hewan", enabled, errors.nama,
            onChange = { value -> onFormChange { it.copy(nama = value) } })
        TextFieldHewan(form.jenis, "Jenis hewan", enabled, errors.jenis,
            onChange = { value -> onFormChange { it.copy(jenis = value) } })
        TextFieldHewan(form.tanggal, "Tanggal lahir (YYYY-MM-DD, opsional)", enabled, errors.tanggal,
            onChange = { value -> onFormChange { it.copy(tanggal = value) } })
        TextFieldHewan(form.harga, "Harga (Rp)", enabled, errors.harga, keyboardType = KeyboardType.Number,
            onChange = { value -> onFormChange { it.copy(harga = value) } })
        Text("Status")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = form.status == "tersedia",
                onClick = { onFormChange { it.copy(status = "tersedia") } },
                enabled = enabled,
                label = { Text("Tersedia") },
            )
            FilterChip(
                selected = form.status == "terjual",
                onClick = { onFormChange { it.copy(status = "terjual") } },
                enabled = enabled,
                label = { Text("Terjual") },
            )
        }
        errors.status?.let { ErrorText(it) }
        (saving as? UiState.Error)?.let { ErrorText(it.message) }
        Button(onClick = onSave, enabled = enabled) {
            Text(if (enabled) "Simpan" else "Menyimpan…")
        }
    }
}

@Composable
private fun TextFieldHewan(
    value: String,
    label: String,
    enabled: Boolean,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        isError = error != null,
        supportingText = if (error == null) null else ({ Text(error) }),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}
