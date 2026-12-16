<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="MeshForge 3D App Icon" width="128" height="128" />

# MeshForge 3D

**Blender-Inspired 3D Model Viewer, Disassembly & Studio Inspector for Android**

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![OpenGL ES](https://img.shields.io/badge/Renderer-OpenGL%20ES%202.0-5586A4?style=flat-square&logo=opengl&logoColor=white)](https://www.khronos.org/opengles/)
[![License: MIT](https://img.shields.io/badge/License-MIT-F5792A?style=flat-square)](LICENSE)

*Buka, putar, inspeksi, dan bongkar model `.glb`, `.gltf`, `.obj`, `.stl`, serta `.ply` secara real-time langsung di perangkat Android.*

</div>

---

## Ringkasan

**MeshForge 3D** dirancang untuk desainer 3D, *3D printing enthusiast*, dan developer yang membutuhkan penampil model 3D portabel dengan alur kerja studio ala Blender—lengkap dengan *viewport* OpenGL ES yang responsif, penamaan dan isolasi komponen, tampilan bongkar (*exploded view*), serta pemotongan penampang (*cutaway slicing*).

---

## Format File yang Didukung

| Format | Dukungan Impor | Kemampuan Utama | Ekspor |
| :--- | :---: | :--- | :---: |
| **`.glb`** *(glTF 2.0 Binary)* | Ya | Hierarki node, transformasi TRS/matriks, material PBR, *vertex color*, & tekstur tertanam | — |
| **`.gltf`** *(glTF 2.0 Embedded)* | Ya | Buffer & gambar Base64 Data-URI, multi-mesh & material | — |
| **`.obj`** *(Wavefront)* | Ya | Grup objek (`o`/`g`), UV, normal, triangulasi *quad* & *n-gon* | **Ya (`.obj`)** |
| **`.stl`** *(Binary & ASCII)* | Ya | Deteksi otomatis biner/ASCII untuk model CAD & *3D printing* | — |
| **`.ply`** *(ASCII)* | Ya | Geometri poligon beserta *vertex color* | — |

> **Integrasi Sistem Android:** Mendukung buka langsung dari File Manager / Downloads lewat menu **"Buka dengan" (`ACTION_VIEW`)** maupun melalui *file picker* internal tanpa memerlukan izin penyimpanan berlebih.

---

## Fitur Utama

### 1. Viewport 3D Real-Time Bergaya Blender
- **5 Mode Shading:** `Wireframe`, `Solid` (*workbench clay*), `MatCap` (*Clay, Terracotta, Chrome, Jade, Normal Map*), `Material` (PBR-inspired + tekstur), dan `X-Ray`.
- **Gizmo Orientasi Sumbu XYZ:** Indikator 3D real-time di sudut kanan atas lengkap dengan pintasan kamera ortografik (`Iso`, `Front`, `Right`, `Top`).
- **Pencahayaan & Latar Studio:** Atur sudut dan tinggi lampu, *smooth/flat shading*, *wireframe overlay*, grid lantai 3D, putar otomatis (*turntable*), serta 4 tema latar (*Blender, Slate, Obsidian, Blueprint*).
- **Mode Fokus (Fullscreen HUD):** Sembunyikan seluruh panel dengan satu ketukan untuk mengamati detail model tanpa gangguan.

### 2. Bongkar 3D (*Disassembly & Cutaway Studio*)
- **Exploded View:** Urai bagian model dengan slider halus dan 3 pola penyebaran: **Radial**, **Vertikal**, atau **Datar**.
- **Potong Penampang (*Cutaway Slicing*):** Iris model secara real-time pada sumbu **X**, **Y**, atau **Z** untuk melihat struktur rongga dalam, lengkap dengan *highlight* tepi potongan dan tombol balik sisi.
- **Ketuk Langsung di Layar (*3D Raycast Picking*):** Ketuk bagian 3D mana saja langsung di viewport untuk memilihnya, lalu gunakan aksi **Isolasi**, **Mode Ghost**, atau **Kupas Bagian** lapis demi lapis.
- **Pisah Mesh Otomatis:** Deteksi komponen lepas (*loose parts*) atau belah mesh tunggal utuh menjadi beberapa bagian agar tetap bisa dibongkar, serta **Pasang Kembali** dalam sekali ketuk.

### 3. Outliner, Transform & Studio Primitives
- **Scene Outliner:** Kelola seluruh bagian model (tampil/sembunyi, duplikat, hapus, dan ekspor `.obj`).
- **Transform Presisi (`G / R / S`):** Ubah Lokasi, Rotasi, dan Skala per sumbu X/Y/Z secara langsung.
- **Model Studio Bawaan & Primitif (`Shift + A`):** Tersedia 6 scene siap uji—termasuk **Turbo Engine (8 bagian)** dan **Studio Rocket**—serta 8 primitif (*Cube, UV Sphere, Icosphere, Torus, Cylinder, Cone, Crystal, Plane*).

---

## Kontrol Navigasi Viewport

| Gestur | Aksi |
| :--- | :--- |
| **Geser 1 Jari** | Putar kamera (*Orbit*) atau geser (*Pan* saat mode Pan aktif) |
| **Cubit 2 Jari** | Perbesar / perkecil (*Zoom*) |
| **Geser 2 Jari** | Geser posisi kamera (*Pan*) |
| **Ketuk 1x pada Objek** | Pilih bagian 3D langsung melalui *raycasting* |
| **Ketuk 2x pada Viewport** | Fokus & tengahkan kamera ke objek terpilih |

---

## Arsitektur Proyek

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Entry point edge-to-edge & handler intent ACTION_VIEW
├── model3d/
│   ├── MeshData.kt                  # Struktur geometri, material, transformasi & Mat4 math
│   ├── SimpleJsonParser.kt          # Parser JSON ringan bebas dependensi untuk glTF 2.0
│   ├── GlbGltfParser.kt             # Parser .glb & .gltf lengkap beserta node hierarchy & tekstur
│   ├── ObjStlPlyParser.kt           # Parser .obj, .stl (biner/ASCII), .ply & eksportir .obj
│   ├── DisassembleTools.kt          # ExplodeCalculator (3 pola) & MeshSplitter (Union-Find)
│   └── ProceduralMeshFactory.kt     # Generator primitif & model studio (Turbo Engine, Rocket, dll.)
├── renderer/
│   ├── CameraState.kt               # Turntable OrbitCamera dengan interpolasi halus
│   ├── StudioShaders.kt             # Shader GLSL ES 2.0 (PBR, MatCap, X-Ray, Ghost, Cutaway)
│   ├── ViewportRenderer.kt          # Pipeline render OpenGL ES 2.0 & 3D tap raycasting
│   └── ViewportSurfaceView.kt       # GLSurfaceView dengan gestur multi-sentuh
├── viewmodel/
│   └── StudioViewModel.kt           # Manajemen state MVVM, SAF import/export & operasi bongkar
└── ui/
    ├── StudioScreen.kt              # Layar utama adaptif (HP & Tablet N-Panel)
    ├── components/                  # ViewportTopBar, AxisGizmo, LeftToolRail, DisassemblePanel, Dock
    └── theme/                       # Palet Obsidian + Studio Orange & tipografi Space Grotesk
```

---

## Rilis APK Otomatis (GitHub Actions)

Repositori ini dilengkapi workflow CI/CD di [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml) yang secara otomatis:
1. Menyiapkan JDK 21 & Android SDK.
2. Membangun **Signed Release APK** (`MeshForge-3D-release.apk`).
3. Menerbitkan APK ke halaman **GitHub Releases** setiap kali ada *push* ke branch `main`/`master` atau tag `v*`.

> **Signing Release Konsisten (Opsional):** Agar pembaruan APK dapat menimpa versi sebelumnya tanpa *uninstall*, simpan *keystore* tetap Anda di **Settings → Secrets and variables → Actions**:
> - `KEYSTORE_BASE64` — file `.jks` (alias `upload`) dalam format Base64
> - `STORE_PASSWORD` — kata sandi *keystore*
> - `KEY_PASSWORD` — kata sandi *key* alias `upload`

---

## Build & Pengujian Lokal

```bash
# Jalankan unit test parser 3D & utilitas bongkar mesh
./gradlew :app:testDebugUnitTest --tests "com.example.ModelParsersUnitTest"

# Build Debug APK
./gradlew :app:assembleDebug

# Build Signed Release APK
KEYSTORE_PATH=/path/to/upload.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew :app:assembleRelease
```

---

## Lisensi

Didistribusikan di bawah lisensi **[MIT License](LICENSE)** — bebas digunakan, dimodifikasi, dan dikembangkan lebih lanjut.
