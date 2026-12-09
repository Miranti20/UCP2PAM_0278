# TernakKU REST API

REST API proyek UCP 2 PAM. Backend ini dikembangkan dari [referensi TernakKU](https://github.com/PascalPPshaa/ternak-be/tree/bd82ae775f0099f639bc0ab79798d2b898e01ae8).

## Menjalankan di Windows

1. Jalankan MySQL dan buat database. Gunakan akun MySQL lokal yang memiliki akses ke database tersebut.

   ```sql
   CREATE DATABASE IF NOT EXISTS ternakku CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```

2. Di terminal pada folder backend, jalankan perintah berikut dengan Node.js 20 atau lebih baru.

   ```powershell
   npm ci
   Copy-Item .env.example .env
   node -e "console.log(require('node:crypto').randomBytes(32).toString('hex'))"
   ```

3. Isi `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, dan `DB_PASSWORD` di `.env`. Tempel hasil perintah terakhir sebagai `JWT_SECRET`. Tabel `Accounts` dan `Hewans` dibuat saat backend dijalankan. Untuk data starter yang sudah ada, kolom idempotensi ditambahkan secara aditif.

   ```powershell
   npm start
   ```

4. Pastikan `GET http://localhost:3000/health` mengembalikan `status: UP`. Untuk membuat akun uji, kirim `POST http://localhost:3000/api/v1/auth/register` dengan header `Content-Type: application/json` dan body berikut di Postman. Ganti kredensial contoh sebelum mengirim.

   ```json
   {
     "username": "demo_miranti",
     "email": "demo@example.com",
     "password": "GantiPasswordDemo"
   }
   ```

## Endpoint

Path pada tabel memakai awalan `/api/v1`.

| Method | Path | Akses | Hasil sukses |
| --- | --- | --- | --- |
| POST | `/auth/register` | Publik | `201` dan akun |
| POST | `/auth/login` | Publik | `200`, JWT, dan profil |
| GET | `/hewan` | Bearer dengan izin baca | `200` dan daftar |
| GET | `/hewan?q=domba` | Bearer dengan izin baca | `200` dan hasil pencarian nama, jenis, atau status |
| GET | `/hewan/{id}` | Bearer dengan izin baca | `200` dan detail |
| POST | `/hewan` | Bearer dengan izin tulis | `201` untuk data baru, `200` untuk pengulangan key yang sama |
| PUT | `/hewan/{id}` | Bearer dengan izin tulis | `200` dan data terbaru |
| DELETE | `/hewan/{id}` | Bearer dengan izin tulis | `200` dan konfirmasi |

Body tambah memuat `nama`, `jenis`, `harga` berupa bilangan bulat positif, `tanggal_lahir` opsional dengan format `YYYY-MM-DD` atau `null`, dan `status` opsional dengan nilai `tersedia` atau `terjual`. Body ubah menerima kolom yang ingin diperbarui. Header `Idempotency-Key` opsional berisi UUID v4 dan mengaitkan percobaan tambah berulang dengan data yang sama untuk akun yang sama.

Login memeriksa hash bcrypt lalu menerbitkan JWT dengan masa berlaku satu hari. Middleware autentikasi memverifikasi tanda tangan dan masa berlaku. Middleware otorisasi memeriksa izin baca atau tulis. Akun yang berhasil login menerima kedua izin sesuai alur UCP. Respons gagal menggunakan `400` untuk validasi, `401` untuk sesi tidak sah, `403` untuk izin kurang, `404` untuk data tidak ditemukan, `409` untuk konflik, dan `500` untuk kesalahan server.

## Pengujian

- `npm test` menguji proteksi CRUDS dan validasi Express.
- `npm run test:integration` memakai akun MySQL dari `.env`. Gunakan database pengujian. Tes membuat dan membersihkan akun serta data uji miliknya.
