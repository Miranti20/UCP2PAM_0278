# TernakKU Android

Proyek UCP 2 Pengembangan Aplikasi Mobile Lanjut. Aplikasi memakai Kotlin, Jetpack Compose, Navigation Compose, dan MVVM. REST API ada di [branch backend](https://github.com/Miranti20/UCP2PAM_0278/tree/backend).

## Menjalankan di Android Studio

1. Jalankan MySQL dan backend TernakKU di port `3000`. Daftarkan akun demo lewat `POST /api/v1/auth/register` mengikuti panduan backend.
2. Buka folder ini di Android Studio. Gunakan JDK 17 dan instal SDK Platform 35, lalu tekan **Gradle Sync**.
3. Jalankan varian `debug` pada emulator. Retrofit memakai `http://10.0.2.2:3000/api/v1/` untuk mengakses backend di komputer host.
4. Untuk HP fisik pada Wi-Fi yang sama, isi `ternakBaseUrl=http://IP_KOMPUTER:3000/api/v1/` pada `gradle.properties`. Ganti `IP_KOMPUTER` dengan alamat IPv4 LAN komputer. Pastikan firewall mengizinkan koneksi ke port 3000. Untuk build release, gunakan base URL HTTPS.

## Arsitektur

| Package | Tanggung jawab |
| --- | --- |
| `data.local` | Penyimpanan token dan ID sesi dengan Jetpack Preferences DataStore. |
| `data.remote` | DTO, Retrofit API, dan OkHttp interceptor untuk header Bearer. |
| `data.repository` | Login dan sinkronisasi katalog. Repository menangani error HTTP dan timeout. |
| `ui.login` | Validasi form dan login melalui ViewModel. |
| `ui.katalog` | Daftar, detail, tambah, ubah, hapus, dan pencarian. Rute mengumpulkan state dari ViewModel dan meneruskan data serta callback ke layar. |
| `ui.navigation` | Grafik auth dan main. `popUpTo` menghapus riwayat auth saat masuk dan riwayat katalog saat keluar. |

## Sinkronisasi dan sesi

- Daftar mengamati `StateFlow`. Cache diperbarui setelah server mengonfirmasi perubahan.
- Saat pencarian, UI menampilkan hasil cache sambil meminta `GET /hewan?q=...` dengan Bearer. Jika koneksi gagal, UI mempertahankan hasil lokal dan menampilkan pesan error.
- Tombol **Muat ulang** memeriksa perubahan dari server. Setelah timeout pada request tulis, periksa katalog sebelum mengirim ulang. Form tambah memakai key yang sama jika inputnya masih sama, sehingga percobaan ulang tidak menambah duplikat yang sudah tersimpan.
- Respons 401 dari katalog menutup sesi yang dipakai request dan membuka Login. Respons 401 dari halaman login menampilkan pesan kredensial. Token disimpan di DataStore lokal.

## Build dan pengujian

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Di macOS atau Linux, gunakan `./gradlew`. Tes mencakup integrasi Retrofit dan DataStore, navigasi, validasi form, pencarian dengan JWT, timeout, dan sinkronisasi perubahan.
