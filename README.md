# Kasir Toko

POS Android offline dengan pencarian produk, barcode, QRIS dinamis, pembayaran tunai, display pelanggan Bluetooth, dan backup JSON.

## Build APK
1. Upload seluruh isi folder project ke repository GitHub.
2. Push ke branch `main` atau jalankan workflow **Build APK** dari tab Actions.
3. Unduh artifact `kasir-toko-apk`.

## File penting
- `app/index.html`: antarmuka dan logika aplikasi.
- `app/logo.png`: logo pada kasir dan layar pelanggan.
- `native/res/`: ikon launcher Android.
- `native/`: plugin Bluetooth dan activity Android.

## Pencarian produk
Pencarian mendukung nama, kode/barcode, SKU, kategori, dan brand (jika field tersedia). Tekan Enter akan memilih hasil yang cocok, bukan hanya mencoba barcode.

## Backup
- Backup manual menyimpan JSON ke Documents/KasirToko dan mencoba mengirim file yang sama ke Telegram melalui `sendDocument`.
- Restore mendukung file JSON atau teks JSON.
- Backup otomatis setiap 2 jam berjalan selama aplikasi aktif/foreground. Android dapat menunda timer atau menghentikannya saat aplikasi ditutup paksa; ini bukan penjadwal background native.
- Konfigurasikan bot token dan chat ID di Pengaturan > Notifikasi Telegram. Token bot tersimpan di perangkat; jangan gunakan bot dengan hak sensitif.

## Catatan
Build perlu diuji di perangkat Android sebenarnya, khususnya akses folder Documents, Bluetooth, pengiriman Telegram, dan pencarian data produk lama.
