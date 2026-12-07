# Dataset struk CashLens di Google Colab

Google Colab membaca foto dari Google Drive. Simpan notebook dan panduan ini di proyek CashLens, lalu simpan dataset di Drive agar foto tidak memenuhi penyimpanan laptop.

## Struktur di Google Drive

Di Colab, folder dataset tersedia di `/content/drive/MyDrive/CashLens/Dataset/Receipt Detection Dataset for YOLO` setelah Google Drive terhubung.

```text
My Drive/
└── CashLens/
    └── Dataset/
        └── Receipt Detection Dataset for YOLO/
            ├── dataset.yml
            ├── train/
            │   ├── image/
            │   └── label/
            ├── val/
            │   ├── image/
            │   └── label/
            └── test/
                ├── image/
                └── label/
```

- `image/` berisi foto JPEG, PNG, atau WebP. Foto boleh dikelompokkan dalam subfolder.
- `label/` berisi anotasi deteksi struk untuk split terkait.
- `dataset.yml` adalah file konfigurasi dataset YOLO.

## Cek dataset di Colab

1. Buka Google Colab, pilih **File → Upload notebook**, lalu unggah `prepare_dataset.ipynb`.
2. Jalankan sel untuk menghubungkan Google Drive dan beri izin dari akun yang menyimpan dataset.
3. Jalankan sel konfigurasi. Jika dataset disimpan di lokasi lain, sesuaikan `DATASET_DIR` di sel tersebut.
4. Jalankan sel pengecekan. Notebook memeriksa keberadaan `dataset.yml` serta folder `image/` dan `label/` di setiap split, lalu menampilkan jumlah foto per split dan pratinjau satu foto dari `train`. Jika ada file atau folder yang hilang, atau sebuah split kosong, periksa lokasi yang ditampilkan.

Notebook ini menyiapkan akses dataset sebelum pelatihan model.
