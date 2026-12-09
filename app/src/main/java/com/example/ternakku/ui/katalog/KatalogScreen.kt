package com.example.ternakku.ui.katalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ternakku.data.remote.dto.HewanDto
import com.example.ternakku.ui.ErrorText
import com.example.ternakku.ui.TernakScreen
import com.example.ternakku.ui.UiState
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun KatalogScreen(
    state: UiState<List<HewanDto>>,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Int) -> Unit,
    onLogout: () -> Unit,
) {
    TernakScreen("Katalog hewan") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAdd) { Text("Tambah hewan") }
            OutlinedButton(onClick = onLogout) { Text("Keluar") }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                label = { Text("Cari nama, jenis, atau status") },
                singleLine = true,
            )
            TextButton(onClick = onRefresh, enabled = state !is UiState.Loading) {
                Text("Muat ulang")
            }
        }
        when (state) {
            is UiState.Loading -> CircularProgressIndicator()
            is UiState.Error -> ErrorText(state.message)
            is UiState.Success -> Unit
        }
        state.data?.let { animals ->
            if (animals.isEmpty()) {
                Text(if (query.isBlank()) "Belum ada hewan dalam katalog." else "Hewan yang dicari tidak ditemukan.")
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(animals, key = { it.id }) { hewan ->
                    Card(onClick = { onOpen(hewan.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(hewan.nama, style = MaterialTheme.typography.titleMedium)
                            Text("${hewan.jenis} · ${formatHarga(hewan.harga)}")
                            Text(hewan.status ?: "Status belum ditetapkan")
                        }
                    }
                }
            }
        }
    }
}

internal fun formatHarga(harga: Int): String =
    "Rp " + NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(harga)
