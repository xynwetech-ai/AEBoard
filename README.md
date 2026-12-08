# AeBoard 0.2.0

Baru: APK di Releases, setup-java v5, koreksi otomatis (mati bawaan, batal dengan backspace),
popup huruf, warna aksen, layout AZERTY/QWERTZ. Daftar "Belum ada" di bawah: autocorrect dasar dan popup kini sudah ada.

Keyboard Android (IME) offline. Kotlin, satu modul, tanpa library runtime tambahan.

## Build lewat GitHub Actions
1. Upload seluruh isi folder ini ke repo (termasuk `.github`).
2. Tab Actions, workflow `build`.
3. Unduh artifact `aeboard-debug-apk`, ekstrak, pasang APK.
4. Buka AeBoard, aktifkan, lalu pilih sebagai keyboard.

Gradle wrapper tidak disertakan. Untuk build di perangkat (mis. COTG), tambahkan wrapper Gradle 8.7.

## Sudah ada
QWERTY, simbol, keypad angka/telepon/tanggal, layout email/URL/password, shift dan caps lock,
hapus per karakter/kata, geser spasi untuk kursor, tekan lama angka, saran kata sederhana,
emoji + terakhir dipakai, clipboard lokal (pin, kedaluwarsa), mode satu tangan,
tema Liquid Glass (translusen, tanpa blur) / Material 3 / Performance, pengaturan dengan preview.

## Belum ada dari MVP PRD
Autocorrect, gesture typing, bahasa/layout selain QWERTY, composing text, popup tombol,
theme editor penuh, onboarding bertahap, dukungan TalkBack pada tombol,
UI/IME/screenshot test dan benchmark.

## Penyimpangan dari PRD
Satu modul (bukan multi-modul), pengaturan memakai View biasa (bukan Compose),
SharedPreferences (bukan DataStore), targetSdk 34.
