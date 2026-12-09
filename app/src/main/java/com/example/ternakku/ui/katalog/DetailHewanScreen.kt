package com.example.ternakku.ui.katalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.ternakku.data.remote.dto.HewanDto
import com.example.ternakku.ui.ErrorText
import com.example.ternakku.ui.Retry
import com.example.ternakku.ui.TernakScreen
import com.example.ternakku.ui.UiState

@Composable
internal fun DetailHewanScreen(
    state: UiState<HewanDto>,
    deletion: UiState<Unit>?,
    showConfirm: Boolean,
    onBack: (() -> Unit)?,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val enabled = deletion !is UiState.Loading && deletion !is UiState.Success
    TernakScreen("Detail hewan", onBack) {
        when (state) {
            is UiState.Loading -> CircularProgressIndicator()
            is UiState.Error -> Retry(state.message, onRetry)
            is UiState.Success -> {
                val hewan = state.data
                Text("Nama: ${hewan.nama}")
                Text("Jenis: ${hewan.jenis}")
                Text("Tanggal lahir: ${hewan.tanggalLahir ?: "Belum diisi"}")
                Text("Harga: ${formatHarga(hewan.harga)}")
                Text("Status: ${hewan.status ?: "Belum ditetapkan"}")
                (deletion as? UiState.Error)?.let { ErrorText(it.message) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onEdit, enabled = enabled) { Text("Ubah") }
                    OutlinedButton(onClick = onRequestDelete, enabled = enabled) {
                        Text(if (deletion is UiState.Loading) "Menghapus…" else "Hapus")
                    }
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = onCancelDelete,
            title = { Text("Hapus hewan?") },
            text = { Text("Data hewan ini akan dihapus dari katalog.") },
            confirmButton = { TextButton(onClick = onConfirmDelete) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = onCancelDelete) { Text("Batal") } },
        )
    }
}
