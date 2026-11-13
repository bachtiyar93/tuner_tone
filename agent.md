# Rencana Pengembangan Aplikasi Pemutar Musik

## 1. Tujuan dan Prinsip

Bangun aplikasi pemutar musik Android yang dimulai dari pemutaran file lokal. Tambahkan visualizer, EQ, tema, dan berbagi secara bertahap; marketplace dan monetisasi merupakan fase lanjutan, bukan prasyarat MVP.

- Gunakan Kotlin, Jetpack Compose, AndroidX Media3, Coroutines/Flow, dan Hilt bila kebutuhan serta struktur proyek mendukungnya.
- Terapkan pemisahan tanggung jawab yang jelas: UI mengelola tampilan dan interaksi, ViewModel mengelola state presentasi, domain menampung aturan bisnis yang memang diperlukan, dan data mengakses MediaStore, Room, atau layanan jaringan.
- Jangan menambahkan abstraksi, modul, atau dependensi hanya demi memenuhi diagram arsitektur. Periksa struktur dan konfigurasi proyek sebelum mengubahnya; pertahankan pola yang sudah ada.
- Prioritas MVP adalah pustaka lokal dan pengalaman pemutaran yang lengkap serta andal. Marketplace, monetisasi, sinkronisasi cloud, dan opsi kualitas audio yang tidak didukung perangkat bukan bagian dari MVP.
- Sejak fase 1, fondasi presentation harus mendukung pertumbuhan tema, bahasa, dan tata letak/posisi elemen UI tanpa menanam nilai atau susunan secara hardcoded di setiap layar. Fase awal menyiapkan mekanisme dasarnya; Theme Builder dan kustomisasi penuh tetap dikerjakan pada fase tema.
- Implementasikan satu fase pada satu waktu. Verifikasi build dan pengujian yang relevan, serta kriteria keluar fase, sebelum melanjutkan.

## 2. Arsitektur dan Teknologi

### 2.1 Stack yang direncanakan

- **Bahasa/UI:** Kotlin dan Jetpack Compose.
- **Pemutaran:** AndroidX Media3 (`ExoPlayer`, `MediaSession`, dan `MediaSessionService` untuk pemutaran latar).
- **Concurrency:** Kotlin Coroutines dan Flow.
- **Dependency injection:** Hilt, jika sepadan dengan ukuran dan kebutuhan proyek.
- **Penyimpanan lokal:** MediaStore untuk menemukan audio; Room hanya untuk data aplikasi yang perlu disimpan, misalnya riwayat, metadata cache, atau preset.
- **Jaringan:** pilih Ktor atau Retrofit setelah kebutuhan API ditetapkan; jangan memasang keduanya tanpa alasan.
- **Backend:** pilih Firebase atau Supabase pada fase marketplace setelah kebutuhan autentikasi dan data jelas.

Dukungan format audio bergantung pada decoder yang tersedia pada perangkat dan konfigurasi aplikasi. Uji format yang ditargetkan pada perangkat nyata; jangan menjanjikan semua format lossless tanpa memastikan dukungan decoder.

### 2.2 Batas tanggung jawab

- **Presentation:** Compose UI dan ViewModel untuk state/interaksi, termasuk status pemutaran, tema aktif, dan data visualizer.
- **Domain:** aturan bisnis yang dapat diuji secara terpisah, seperti validasi/aplikasi tema atau pemeriksaan entitlement.
- **Data:** repository dan sumber data untuk MediaStore, Room, file lokal, serta API.
- **Audio:** kendalikan Media3 dan efek audio melalui komponen yang sesuai dengan lifecycle pemutaran. Hindari pekerjaan berat dan alokasi berulang di jalur visualizer.
- **Fondasi UI yang scalable:** gunakan token/kontrak tema terpusat, resource string Android untuk seluruh teks UI (tanpa string yang ditanam langsung di composable), dan konfigurasi layout terstruktur untuk posisi/urutan elemen yang memang boleh diubah. Hormati locale serta arah layout LTR/RTL sistem. Jangan izinkan konfigurasi tema mengubah perilaku bisnis atau memindahkan kontrol ke posisi yang tidak dapat digunakan.

## 3. Fitur Inti

### A. Pemutaran dan pustaka lokal

- Temukan audio melalui MediaStore dan tampilkan daftar lagu; album dan artis dapat ditambahkan sebagai tampilan pustaka.
- Sediakan Play/Pause, Resume, Next/Previous, seekbar, antrean pemutaran, Shuffle (acak), dan Repeat (mati/satu/semua) serta notifikasi dan kontrol sistem melalui MediaSession.
- Sediakan fade-in saat pemutaran dimulai atau dilanjutkan dan fade-out saat pause/stop atau perpindahan lagu, untuk menghindari perubahan volume mendadak. Durasi harus singkat dan dapat disetel atau dinonaktifkan bila sesuai; jangan biarkan fade menunda kontrol pengguna. Crossfade antar lagu yang tumpang tindih dapat menjadi opsi lanjutan dan harus dibedakan dari fade transisi dasar.
- Sediakan pencarian lagu dan pengurutan dasar di pustaka. Tangani file dengan metadata/artwork kosong menggunakan nilai pengganti yang jelas, serta perbarui pustaka saat konten MediaStore berubah.
- Tangani izin ditolak/dicabut, pustaka kosong, file tak dapat diputar, audio focus yang hilang, panggilan/interupsi, headset dicabut, Bluetooth terputus/tersambung, perubahan rute output, dan pemulihan state saat aplikasi dibuka kembali.
- Sediakan halaman pengaturan audio yang menjelaskan rute output aktif (speaker, kabel, atau Bluetooth) dan status koneksi bila informasi tersedia. Perubahan rute Bluetooth mengikuti kemampuan Android dan perangkat; gunakan kontrol/pemilih sistem yang sesuai, jangan mengasumsikan aplikasi selalu dapat memilih atau memaksa rute media.
- Bedakan format file sumber yang sedang diputar dari format/kemampuan output. Tampilkan informasi yang dapat diverifikasi, seperti format sumber, sample rate/frequency, bit depth, jumlah channel, serta output aktif jika API/perangkat menyediakannya.
- Sediakan preferensi kualitas audio seperti sample rate atau format output hanya jika jalur audio, decoder, perangkat, dan API Android benar-benar mendukung pemilihannya. Jelaskan saat nilai dikelola otomatis oleh Android/perangkat; jangan menjanjikan bit-perfect playback atau pemaksaan codec Bluetooth.
- Untuk Bluetooth, tampilkan codec aktif (misalnya SBC/AAC/aptX/LDAC) hanya jika dapat dibaca secara andal. Pemilihan codec dan kualitas Bluetooth umumnya dikelola Android, perangkat, dan opsi pengembang; perubahan preferensi harus mengikuti mekanisme sistem yang didukung, bukan mengklaim bahwa aplikasi dapat memaksakannya.
- Uji pemutaran latar dan format audio pada versi Android/perangkat yang ditargetkan.

### B. EQ dan visualizer

- Mulai dari EQ grafis sederhana yang memakai efek audio Android yang tersedia pada perangkat. Jumlah band dan rentang gain dapat bervariasi; tampilkan kemampuan yang benar-benar tersedia.
- Simpan pilihan preset lokal di Room bila dibutuhkan.
- Sediakan preset EQ bawaan dan pilihan untuk menyimpan preset pengguna. Pengaturan EQ mengikuti dukungan efek audio pada perangkat dan rute output.
- Sediakan preset EQ khusus Bluetooth dan pemetaan preset ke nama perangkat output yang dapat dibaca bila platform mengizinkan. Simpan identitas hanya setelah tindakan eksplisit pengguna; terapkan profil ketika Android melaporkan perangkat Bluetooth output tersedia dan beri cara untuk meninjau/menonaktifkan otomatisasi. Karena daftar perangkat Android menunjukkan output yang tersedia/tersambung, bukan selalu rute aktif, label UI harus menyebut ketersediaan dan jangan mengklaim bahwa aplikasi mengetahui rute aktif jika API tidak mengungkapkannya.
- Bedakan preset EQ aplikasi dari preset DSP/codec Bluetooth milik perangkat. Aplikasi hanya mengubah efek audio yang memang dikelolanya dan tidak boleh menjanjikan pengaturan codec atau DSP headset yang berada di luar kontrol Android/aplikasi.
- Android `Visualizer` menggunakan ID sesi audio dan memerlukan izin/akses yang sesuai. Ketersediaan serta hasil tangkapannya dapat berbeda menurut perangkat dan jalur audio; sediakan penanganan kegagalan dan UI yang tetap berfungsi tanpa visualizer.
- Sediakan beberapa mode tampilan pemutar yang dapat dipilih pengguna. Kandidat gaya mencakup piringan hitam/turntable berputar dengan artwork album, tampilan player berbentuk card, spectrum 2D, visualizer retro berbentuk bar, dan spectrum 3D.
- Pada fase awal implementasikan dan prioritaskan tepat tiga mode: **turntable berputar dengan artwork album**, **player card**, dan **spectrum 2D**. Gaya retro dan spectrum 3D tetap tercatat sebagai opsi pengembangan lanjutan; jangan menambahkannya ke fase awal sebelum tiga mode inti stabil.
- Pisahkan mode tampilan dari tema visual: mode menentukan susunan/animasi player, sedangkan tema mengatur gaya visualnya. Gunakan data FFT bersama bila diperlukan, dan sediakan fallback bila efek visualizer tidak tersedia.
- Render animasi dengan Compose Canvas atau komponen Compose yang sesuai, hindari alokasi berulang di frame loop, dan targetkan animasi lancar tanpa menjanjikan 60 fps pada semua perangkat.

### C. Tema dinamis dan Theme Builder

- Tema harus dapat dikustomisasi pengguna, bukan hanya mengganti palet warna. Sediakan properti terstruktur untuk warna, background, bentuk dan gaya tombol, tipografi (jenis/gaya/ukuran tulisan yang didukung), corner radius, serta shadow/elevation; tambahkan properti lain hanya jika komponen UI dapat menerapkannya secara konsisten.
- Pisahkan properti tema dari tata letak/mode player. Tema dapat menata tiga mode player awal tanpa mengubah perilaku pemutaran atau membawa kode yang dapat dieksekusi.
- Gunakan skema JSON berversi dan tervalidasi dengan nilai yang diizinkan, nilai default, dan batas/rentang yang jelas untuk setiap properti. Sediakan tema Light/Dark bawaan sebagai fallback.
- Sediakan Theme Builder untuk membuat, mengedit, melihat pratinjau di mode player yang didukung, menyimpan, menggandakan, mengimpor, mengekspor, dan menerapkan tema buatan pengguna.
- Tema pengguna dirancang sebagai konten yang dapat dibagikan dan, pada fase marketplace, dapat diterbitkan/dijual oleh kreator. Simpan metadata tema (misalnya ID, nama, kreator, versi, dan status distribusi) terpisah dari definisi gaya; harga dan entitlement hanya berasal dari sumber tepercaya, bukan dari file tema.
- Perlakukan JSON impor/unduhan sebagai input tak tepercaya: validasi ukuran, versi, tipe, dan rentang nilai. Jangan menjalankan kode atau menerima resource arbitrer dari tema.

### D. Berbagi QR dan marketplace

- QR berisi tautan HTTPS App Link dengan ID item, bukan data harga atau entitlement yang dipercaya dari QR.
- Validasi ID dan status item melalui sumber tepercaya. Jangan mempercayai harga, jenis premium, atau hak akses yang dikirim oleh klien/QR.
- Untuk item gratis, unduh setelah validasi lalu periksa skema dan integritas konten sebelum diterapkan.
- Untuk item premium, arahkan ke alur pembelian dan verifikasi entitlement melalui mekanisme backend/pembayaran yang sesuai. Patuhi kebijakan Google Play dan aturan wilayah yang berlaku.
- Sediakan penanganan tautan tidak valid, item tidak ditemukan, koneksi gagal, serta pembatalan checkout.

## 4. Keamanan Konten Premium

Perlindungan premium adalah pertahanan berlapis untuk menaikkan biaya ekstraksi dan penyalahgunaan, **bukan jaminan bahwa parameter akan tetap rahasia**.

- Jika file lokal perlu dienkripsi, gunakan AES-GCM dengan nonce unik dan autentikasi; lindungi kunci melalui Android Keystore. Jangan menyimpan kunci mentah di source code atau bersama ciphertext.
- Keystore membantu membatasi ekstraksi kunci, tetapi perangkat yang di-root/dikompromikan atau aplikasi yang dimodifikasi dapat mengamati data setelah dekripsi. Parameter EQ juga harus tersedia di memori perangkat ketika efek diterapkan.
- Karena itu, jangan mengklaim bahwa AES/Keystore atau pemisahan UI dan Domain membuat parameter “tidak bisa dilihat”. UI dapat menampilkan label dan menyembunyikan kontrol parameter, tetapi itu bukan batas keamanan.
- Verifikasi entitlement di backend dan gunakan token/izin berumur terbatas bila sesuai. Tambahkan pemeriksaan integritas perangkat hanya sebagai sinyal risiko, bukan bukti keamanan mutlak. Tetapkan perilaku offline dan masa berlaku secara eksplisit sebelum implementasi.
- Jangan mengirim audio lokal pengguna ke server untuk pemrosesan tanpa kebutuhan produk, persetujuan, dan rancangan privasi yang jelas.

## 5. Fase Pengembangan

### Fase 1: Fondasi dan pustaka lokal

**Tujuan:** MVP pemutar musik lokal dengan kontrol dan perilaku pemutaran standar yang lengkap.

1. Periksa konfigurasi dan struktur proyek yang sudah ada sebelum menambahkan dependensi atau mengubah arsitektur.
2. Siapkan pemutaran Media3 dengan MediaSession/MediaSessionService.
3. Baca pustaka lokal melalui MediaStore dan tampilkan lagu, album, dan artis; sediakan pencarian serta pengurutan dasar.
4. Buat kontrol Compose untuk Play/Pause, Resume, Next/Previous, seekbar, antrean, Shuffle, dan Repeat (mati/satu/semua).
5. Implementasikan fade-in/fade-out dasar untuk mulai/lanjut, pause/stop, dan pergantian lagu tanpa menghambat respons kontrol. Jangan menambahkan crossfade kecuali direncanakan dan diuji sebagai fitur terpisah.
6. Tangani izin dan kondisi pustaka/file yang bermasalah, simpan/pulihkan state pemutaran yang sesuai, serta pastikan audio mengikuti rute speaker, kabel, dan Bluetooth yang dikelola Android.
7. Sediakan notifikasi dan kontrol sistem, pemutaran latar, audio focus, serta perilaku yang jelas untuk interupsi dan perubahan koneksi/rute.
8. Siapkan fondasi UI scalable: token tema terpusat dengan tema bawaan, resource string yang siap dilokalkan, dan model/slot layout untuk mengatur posisi elemen UI pada layar player tanpa mengubah logika pemutaran. Sediakan minimal satu locale awal, tetapi jangan membuat Theme Builder penuh pada fase ini.

**Kriteria keluar:** build berhasil; kontrol pemutaran, antrean, shuffle/repeat, fade, notifikasi, izin, pemutaran latar, pemulihan state, serta penanganan interupsi dan perubahan rute berfungsi dan diuji pada perangkat target. Struktur UI menggunakan resource string dan token/kontrak bersama, serta siap menerima locale, tema, dan konfigurasi posisi/layout baru tanpa mengubah aturan domain atau pemutaran.

### Fase 2: EQ, preset Bluetooth, dan tampilan player

**Tujuan:** memprioritaskan fungsi EQ dan preset EQ Bluetooth, lalu menyediakan tiga mode tampilan player awal dengan fallback yang aman.

1. Tambahkan EQ grafis sesuai kemampuan efek pada perangkat, preset bawaan, serta pembuatan dan penyimpanan preset pengguna.
2. Tambahkan preset EQ Bluetooth dan pemetaan preset ke perangkat output yang dapat diidentifikasi. Terapkan saat Android melaporkan perangkat Bluetooth output tersedia, sediakan kontrol otomatisasi, dan jangan menyebut output tersedia sebagai rute aktif tanpa bukti API.
3. Tangani perangkat atau rute yang tidak dapat diidentifikasi, koneksi terputus, efek EQ tidak tersedia, serta perpindahan antara Bluetooth dan output lain tanpa menghentikan pemutaran.
4. Integrasikan Android `Visualizer` ke sesi audio dan tangani izin atau ketidaktersediaannya.
5. Buat tiga mode: turntable berputar dengan artwork album, player card, dan spectrum 2D. Pastikan pilihan mode dapat diubah tanpa menghentikan pemutaran.
6. Implementasikan spectrum dengan Canvas, interpolasi, dan peak falloff; tampilkan artwork yang sesuai atau placeholder bila artwork tidak tersedia.
7. Catat visualizer retro dan spectrum 3D sebagai mode lanjutan setelah tiga mode awal stabil; evaluasi performa dan kompatibilitas perangkat sebelum implementasi.
8. Tambahkan halaman pengaturan audio untuk preferensi yang didukung dan informasi diagnostik: format file sumber, sample rate, bit depth/channel bila tersedia, output yang tersedia, serta codec Bluetooth aktif hanya bila dapat dibaca secara andal.
9. Jika menyediakan pilihan sample rate/format/kualitas output, validasi dukungan perangkat dan jalur output, terapkan hanya melalui API yang sesuai, dan tampilkan nilai aktual atau alasan opsi tidak tersedia.

**Kriteria keluar:** preset EQ bawaan dan beberapa preset pengguna dapat disimpan/dihapus; preset Bluetooth yang dipilih pengguna diterapkan saat output Bluetooth dilaporkan tersedia dan dapat dinonaktifkan; ketiga mode awal dapat dipilih dan tetap sinkron dengan status lagu; visualizer hanya aktif pada mode Spectrum; informasi audio membedakan format sumber dari output dan tidak mengklaim kemampuan yang tidak tersedia; pemutaran tetap stabil saat efek audio didukung maupun gagal.

### Fase 3: Tema dan kustomisasi

**Tujuan:** tema berbasis data dengan fallback.

1. Tetapkan skema JSON berversi dan validasinya.
2. Terapkan token tema untuk warna, background, tombol, tipografi, bentuk, dan shadow melalui state Compose; pastikan penerapannya konsisten di tiga mode player awal.
3. Sediakan tema Light/Dark bawaan dan Theme Builder untuk membuat, mengedit, melihat pratinjau, menyimpan, menggandakan, mengimpor, dan mengekspor tema lokal.
4. Bentuk format tema agar dapat dibagikan sekarang dan dapat dipublikasikan sebagai item kreator pada fase marketplace, tanpa mempercayai metadata harga/entitlement dari file.
5. Sediakan akses audio, EQ, dan tema di halaman profil, serta pemilih tampilan langsung pada player. Susun kontrol band EQ berjajar horizontal, tetap dapat diakses dan digulir jika jumlah band melebihi lebar layar.
6. Sediakan pilihan resampling aplikasi (termasuk otomatis) agar pengguna dapat memilih sample rate PCM sebelum audio diteruskan ke Android. Bedakan rate sumber, hasil resampling, dan output fisik; Android dan perangkat Bluetooth tetap dapat mengubah rate. Tampilkan kegagalan dan jangan mengklaim bahwa codec atau rate fisik dipaksa.
7. Sediakan penyeimbangan volume antar lagu dengan analisis loudness otomatis di perangkat dan simpan hasil analisis. Jelaskan saat lagu belum dianalisis atau gagal dianalisis, batasi gain untuk menghindari clipping, dan pastikan pengaturan bekerja bersama fade dan pergantian lagu. Jangan mengunggah audio.
8. Buat profil, status, dan daftar teman dummy yang disimpan/ditampilkan secara lokal, termasuk contoh aktivitas mendengarkan. Tandai dengan jelas bahwa akun dan teman bukan layanan online; aktivitas pengguna tidak dibagikan. Fitur sosial nyata memerlukan backend, persetujuan, pengaturan privasi, dan kontrol berbagi.
9. Akses audio/EQ dan tema langsung dari halaman profil di atas daftar teman; detail audio berada di halaman terpisah. Sediakan pemilih mode player pada layar utama dan playlist lagu disukai yang diperbarui ketika pengguna menyukai atau membatalkan suka pada lagu.
10. Tampilkan EQ sederhana sesuai lebar portrait dan EQ lanjutan berorientasi landscape, pulihkan orientasi saat keluar. EQ lanjutan memakai 10 band DSP aplikasi pada PCM; hanya satu dari EQ perangkat dan EQ lanjutan boleh aktif. Frekuensi pada atau di atas Nyquist dilewati, dan format output fisik tetap dikendalikan Android.
11. Sediakan player penuh dan mini-player dengan play/pause yang tidak menutupi daftar lagu, serta navigasi bawah untuk Now Playing, pustaka, pencarian, playlist, dan profil. Pencarian menyaring judul, artis, album, dan genre jika metadata tersedia; area player penuh siap diperluas dengan fitur lirik tanpa mengklaim bahwa lirik sudah tersedia.

**Kriteria keluar:** pengguna dapat mengustomisasi dan menyimpan aspek visual tema; tema valid diterapkan konsisten di tiga mode player; JSON rusak/tidak didukung ditolak dengan aman dan tema bawaan tetap digunakan. Pengaturan menampilkan status penerapan resampling dan analisis volume dengan jujur, penyeimbangan tidak mengganggu fade atau pemutaran, dan profil/pertemanan simulasi jelas dibedakan dari layanan sosial nyata.

### Fase 4: QR, tautan, dan simulasi katalog

**Tujuan:** menguji alur berbagi dan pengambilan item sebelum marketplace produksi.

1. Buat QR dan penanganan HTTPS App Link untuk ID item tema/preset yang dapat dibagikan.
2. Tambahkan pemindai QR bila diperlukan dan minta izin kamera hanya saat fitur dipakai.
3. Gunakan katalog mock untuk menguji unduh, validasi, impor, dan penerapan tema buatan pengguna serta item gratis/premium.
4. Terapkan enkripsi file lokal hanya bila ada kebutuhan perlindungan data saat tersimpan; jangan menganggapnya sebagai DRM yang tidak dapat dilewati.

**Kriteria keluar:** tautan/QR tidak dapat menetapkan harga atau entitlement; input tidak valid dan kegagalan jaringan ditangani; alur mock dapat diuji dari awal sampai akhir.

### Fase 5: Backend dan monetisasi (lanjutan)

**Tujuan:** mengganti simulasi dengan layanan produksi.

1. Pilih Firebase atau Supabase berdasarkan kebutuhan akun, katalog, dan otorisasi.
2. Bangun alur akun kreator/pengguna, unggah, moderasi, dan pengelolaan item.
3. Integrasikan pembayaran yang diizinkan untuk distribusi aplikasi dan wilayah target.
4. Verifikasi pembelian dan entitlement di sisi server; rancang pembatalan/refund, penyalahgunaan, dan dukungan pengguna.
5. Tetapkan kebijakan privasi, retensi data, keamanan API, serta dukungan offline sebelum rilis.
6. Tetapkan aturan kreator untuk lisensi/hak cipta, moderasi sebelum/sesudah publikasi, pelaporan konten, penanganan pelanggaran, dan pemulihan tema yang tidak kompatibel atau berbahaya.

## 6. Kualitas, Privasi, dan Aksesibilitas

- **Kompatibilitas:** sebelum menetapkan `minSdk`, `targetSdk`, dan perangkat minimum, periksa konfigurasi proyek serta kebutuhan fitur. Dokumentasikan versi Android dan kelas perangkat yang ditargetkan; verifikasi perilaku MediaStore, Media3, izin, Bluetooth, Visualizer, dan efek audio pada rentang tersebut.
- **Matriks pengujian:** uji setidaknya emulator dan perangkat nyata, speaker, headset kabel bila perangkat memilikinya, serta lebih dari satu konfigurasi Bluetooth bila tersedia. Uji perubahan rute saat musik berjalan dan jangan menjadikan informasi codec yang tidak tersedia sebagai syarat fungsi.
- **Perilaku gagal:** setiap fitur opsional harus memiliki fallback yang informatif. Izin yang ditolak, audio yang tidak didukung, artwork yang hilang, visualizer yang gagal, atau layanan jaringan yang tidak tersedia tidak boleh membuat kontrol pemutaran inti gagal.
- **Privasi:** pemindaian pustaka dan pemutaran file lokal dilakukan di perangkat. Sebelum menambah akun/cloud/analitik, dokumentasikan data yang dikumpulkan, alasan, masa retensi, tujuan berbagi, dan pilihan pengguna; minta persetujuan yang diperlukan dan sediakan penghapusan data.
- Nama perangkat Bluetooth untuk profil EQ hanya disimpan secara lokal setelah pengguna secara eksplisit memilih menyimpan profil perangkat; sediakan penghapusan profil dan jangan mengumpulkan identifier lain yang tidak diperlukan.
- **Aksesibilitas:** kontrol utama dapat dioperasikan dengan pembaca layar dan navigasi yang sesuai; sediakan label semantik, target sentuh memadai, kontras yang cukup, dan dukungan ukuran font sistem. Tema buatan pengguna tidak boleh menghilangkan keterbacaan; sediakan pratinjau/peringatan kontras bila memungkinkan.
- **Kualitas rilis:** tambahkan pengujian untuk aturan antrean, shuffle/repeat, seek, fade, pemulihan state, dan perubahan lifecycle/rute; lakukan pengujian manual pada perangkat nyata untuk perilaku audio yang bergantung pada OEM.
