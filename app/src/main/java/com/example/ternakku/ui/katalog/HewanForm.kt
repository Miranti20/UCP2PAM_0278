package com.example.ternakku.ui.katalog

import com.example.ternakku.data.remote.dto.HewanDto
import com.example.ternakku.data.remote.dto.HewanRequestDto
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal data class HewanForm(
    val nama: String = "",
    val jenis: String = "",
    val tanggal: String = "",
    val harga: String = "",
    val status: String = "tersedia",
) {
    fun validate(): HewanFieldErrors {
        val tanggalBersih = tanggal.trim()
        return HewanFieldErrors(
            nama = validasiTeks(nama, "Nama hewan"),
            jenis = validasiTeks(jenis, "Jenis hewan"),
            tanggal = if (tanggalBersih.isNotEmpty() && !tanggalValid(tanggalBersih)) {
                "Masukkan tanggal yang valid dengan format YYYY-MM-DD."
            } else {
                null
            },
            harga = if (harga.trim().toIntOrNull()?.let { it > 0 } == true) {
                null
            } else {
                "Harga harus berupa bilangan bulat positif."
            },
            status = if (status == "tersedia" || status == "terjual") null else "Pilih status hewan.",
        )
    }

    fun toRequest() = HewanRequestDto(
        nama = nama.trim(),
        jenis = jenis.trim(),
        tanggalLahir = tanggal.trim().ifEmpty { null },
        harga = harga.trim().toInt(),
        status = status,
    )

    private fun validasiTeks(value: String, label: String): String? = when {
        value.isBlank() -> "$label wajib diisi."
        value.trim().length > 255 -> "$label maksimal 255 karakter."
        else -> null
    }

    private fun tanggalValid(value: String): Boolean {
        if (!DATE_PATTERN.matches(value)) return false
        return try {
            LocalDate.parse(value).year >= 1000
        } catch (_: DateTimeParseException) {
            false
        }
    }

    companion object {
        private val DATE_PATTERN = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

        fun from(hewan: HewanDto?) = HewanForm(
            nama = hewan?.nama.orEmpty(),
            jenis = hewan?.jenis.orEmpty(),
            tanggal = hewan?.tanggalLahir.orEmpty(),
            harga = hewan?.harga?.toString().orEmpty(),
            status = hewan?.status ?: "tersedia",
        )
    }
}

internal data class HewanFieldErrors(
    val nama: String? = null,
    val jenis: String? = null,
    val tanggal: String? = null,
    val harga: String? = null,
    val status: String? = null,
) {
    val firstMessage: String? get() = nama ?: jenis ?: tanggal ?: harga ?: status
}
