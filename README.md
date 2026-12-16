# MeshForge 3D

**MeshForge 3D** adalah aplikasi Android (*Kotlin + Jetpack Compose + OpenGL ES 2.0*) untuk membuka, memeriksa, dan membongkar model 3D langsung di HP dengan antarmuka studio bergaya Blender.

---

## Fitur Utama

- **Buka Banyak Format 3D**
  - **`.glb` & `.gltf`** (glTF 2.0 biner maupun JSON embedded, mendukung hierarki node, transformasi TRS/matriks, material PBR, *vertex color*, dan tekstur tertanam)
  - **`.obj`** (Wavefront OBJ lengkap dengan grup objek `o`/`g`, UV, normal, triangulasi quad/n-gon, serta ekspor kembali ke `.obj`)
  - **`.stl`** (format biner maupun ASCII untuk file cetak 3D)
  - **`.ply`** (ASCII PLY termasuk warna vertex)
  - Mendukung buka langsung dari File Manager Android (*Open With*) maupun lewat picker internal aplikasi.

- **Viewport 3D Real-Time Bergaya Blender**
  - **Navigasi Multi-Sentuh:** 1 jari *Orbit*, 2 jari *Zoom & Pan*, ketuk objek langsung untuk memilih (*3D Raycast*), ketuk 2x untuk fokus kamera.
  - **5 Mode Shading:** `Wireframe`, `Solid`, `MatCap` (*Clay, Terracotta, Chrome, Jade, Normal*), `Material` (PBR-inspired + tekstur), dan `X-Ray`.
  - **Gizmo Sumbu XYZ Interaktif:** Sinkron real-time dengan kamera beserta pintasan sudut `Iso`, `Front`, `Right`, dan `Top`.
  - **HUD Bersih & Mode Fokus:** Tombol *Fullscreen* untuk menyembunyikan seluruh panel saat memeriksa detail model.

- **Fitur Bongkar 3D (*Disassemble & Cutaway*)**
  - **Exploded View:** Bongkar susunan bagian model dengan mode **Radial**, **Vertikal**, atau **Datar**, plus slider cepat di toolbar kiri.
  - **Potong Penampang (Cutaway Slicing):** Potong model secara real-time di sumbu **X**, **Y**, atau **Z** dengan sorotan tepi potongan dan tombol balik sisi.
  - **Inspeksi Bagian:** Ketuk langsung bagian di viewport lalu **Isolasi**, **Mode Ghost** (bagian lain transparan), **Kupas Bagian** lapis demi lapis, atau **Pasang Kembali**.
  - **Pisah Mesh Otomatis:** Memisahkan komponen lepas (*loose parts*) atau membelah mesh tunggal utuh menjadi beberapa bagian agar tetap bisa dibongkar.

- **Studio Outliner, Transform & Material**
  - Kelola daftar objek (*tampil/sembunyi, duplikat, hapus*), atur **Lokasi / Rotasi / Skala** per sumbu, ubah warna dasar, *metallic*, *roughness*, arah cahaya studio, tema latar viewport, dan tambah mesh primitif (`Cube`, `UV Sphere`, `Icosphere`, `Torus`, `Cylinder`, `Cone`, `Crystal`, `Plane`).
  - Dilengkapi 6 model studio bawaan siap pakai termasuk **Turbo Engine (8 bagian)** dan **Studio Rocket**.

---

## Rilis APK Otomatis (GitHub Actions)

Workflow di `.github/workflows/release-apk.yml` otomatis membangun **Release APK** (`MeshForge-3D-release.apk`) setiap kali ada *push* ke branch `main`/`master` atau tag `v*`, lalu menerbitkannya ke halaman **GitHub Releases**.

> **Opsional (Signing Konsisten):** Jika ingin pembaruan APK bisa menimpa versi terpasang sebelumnya dengan keystore tetap, tambahkan GitHub Secrets berikut di **Settings → Secrets and variables → Actions**:
> - `KEYSTORE_BASE64` — file `.jks` (alias `upload`) dalam format Base64
> - `STORE_PASSWORD` — password keystore
> - `KEY_PASSWORD` — password key alias `upload`

---

## Build Lokal

```bash
# Jalankan unit test parser & utilitas 3D
./gradlew :app:testDebugUnitTest --tests "com.example.ModelParsersUnitTest"

# Build Debug APK
./gradlew :app:assembleDebug

# Build Release APK (dengan keystore kamu)
KEYSTORE_PATH=/path/to/upload.jks STORE_PASSWORD=xxx KEY_PASSWORD=xxx ./gradlew :app:assembleRelease
```

---

## Lisensi

Proyek ini dirilis di bawah lisensi [MIT License](LICENSE).
