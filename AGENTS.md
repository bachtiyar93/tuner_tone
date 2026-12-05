# AGENTS.md — Aturan Workspace Proyek Tuner Tone

Aturan dan panduan alur kerja otomatisasi proyek untuk AI Agent dan pengembang.

---

## 🚀 Aturan Otomatisasi Versi & Release Build

1. **Otomatisasi Versi (Auto Version Bump)**:
   - Proyek ini dikonfigurasi dengan sistem penomoran versi otomatis berbasis `app/version.properties`.
   - Setiap kali menjalankan perintah build release (`assembleRelease` atau `bundleRelease`), versi aplikasi akan **otomatis naik**:
     - `VERSION_CODE` naik +1 (`1` ➔ `2` ➔ `3` ...).
     - `VERSION_NAME` naik pada angka patch (`1.0.0` ➔ `1.0.1` ➔ `1.0.2` ...).

2. **Penggunaan Perintah Build**:
   - **Perintah Release (Menaikkan Versi & Build APK Release)**:
     `./gradlew :app:assembleRelease`
   - **Perintah Debug/Testing (Tanpa Menaikkan Versi)**:
     `./gradlew :app:assembleDebug`

3. **Alur Perilisan Self-Update ke GitHub (`bachtiyar93/tuner_tone`)**:
   - Sebelum membuat Release baru di GitHub:
     1. Jalankan perintah build release (`:app:assembleRelease`).
     2. Gradle akan otomatis memperbarui `VERSION_CODE` & `VERSION_NAME`.
     3. Ambil APK rilis hasil build di `app/build/outputs/apk/release/app-release.apk` (atau unsigned/signed APK).
     4. Tag rilis GitHub disesuaikan dengan versi terbaru (misal: `v1.0.1`).

---

## 📐 Standar Koding & Arsitektur

- **UI & Teks**: Gunakan resource string Android (`stringResource(R.string.*)`). Tidak diperbolehkan string hardcoded langsung pada Composable.
- **Media3 & Audio**: Menggunakan AndroidX Media3 (`ExoPlayer`, `MediaSessionService`) untuk pemutaran audio dan efek.
- **Tipe Data & Keamanan**: Gunakan tipe data non-null dengan nilai default yang aman (`""`, `0`, `false`, `emptyList()`).

---

## 🔗 Sub-Skill Routing

- **Jetpack Compose Layout**: `compose-project-structure`
- **Integrasi API/JSON**: `api-contract-integrator`
- **Optimasi Alur AI**: `ai-quota-token-optimizer`
- **Git Commit Safe**: `safe-conventional-commit`
