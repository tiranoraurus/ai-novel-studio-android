# AI Novel Studio Android

AI Novel Studio adalah aplikasi Android pribadi untuk mengembangkan ide menjadi proyek novel dan naskah bab. Antarmuka menggunakan Bahasa Indonesia. Data novel disimpan secara lokal; AI online bersifat opsional.

## Fitur yang sudah masuk ke cabang rebuild

- Dashboard dan perpustakaan novel dengan pencarian serta pengurutan.
- Penyimpanan SQLite lokal dan migrasi dari format penyimpanan versi lama dengan salinan cadangan.
- Editor multi-bab, autosave, penyimpanan manual, dan riwayat versi yang dapat dipulihkan.
- Penyimpanan blueprint, worldbuilding, profil tokoh, outline bab, dan kanon yang harus disetujui pengguna.
- Ekspor dan impor backup proyek JSON, termasuk bab, dokumen proyek, dan riwayat versi.
- Profil provider/model AI yang dapat disimpan lebih dari satu dan dipilih untuk tugas berbeda.
- API key dienkripsi menggunakan Android Keystore.
- AI Story Architect untuk membuat blueprint, AI Worldbuilding dan Character Studio untuk membuat draf, AI Plot Planner untuk outline bab, AI Chapter Writer untuk draf bab, AI Editor untuk membuat salinan hasil suntingan, dan pemeriksaan kontinuitas.
- Hasil generasi disimpan sebagai draf atau salinan baru; aplikasi tidak menimpa naskah yang sudah terisi secara otomatis.

## Batasan integrasi AI

Saat ini klien AI menggunakan format OpenAI-compatible Chat Completions melalui endpoint HTTPS. Provider lain dapat digunakan jika menyediakan format yang kompatibel. Pengguna perlu memasukkan endpoint, nama model, dan API key sendiri di aplikasi. Saat AI dipakai, konteks/naskah terkait dikirim ke provider yang dipilih. Periksa kebijakan privasi provider sebelum mengirim konten.

Tanpa API key atau koneksi internet, fitur menulis dan menyimpan naskah secara lokal tetap dapat digunakan. Generasi dan penyuntingan AI memerlukan koneksi internet serta provider yang kompatibel.

## Build APK

1. Buka tab **Actions** di repository.
2. Pilih workflow **Build Android APK**.
3. Tunggu workflow selesai dengan status **success**.
4. Buka run yang berhasil dan unduh artifact **ai-novel-studio-debug**.
5. Ekstrak ZIP untuk mendapatkan `app-debug.apk`, lalu instal di HP Android.

## Status rilis

Pengembangan dilakukan pada branch `rebuild/ai-writer-foundation`. APK yang berhasil dikompilasi tetap harus melalui pengujian pada perangkat Android, terutama migrasi data lama, backup/restore, autosave, penggunaan API provider, dan pemulihan setelah aplikasi ditutup. Jangan menganggap aplikasi siap rilis hanya karena proses kompilasi berhasil.

Branch `main` dipertahankan terpisah sampai fitur dan pengujian rilis memenuhi kriteria penerimaan.
