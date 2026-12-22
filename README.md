# StudyQuest - Aplikasi Manajemen Tugas Kuliah Berbasis Gamifikasi RPG

Proyek Tugas Besar Pemrograman Berorientasi Objek (PBO)
Program Studi S1 Sains Data - Telkom University Purwokerto

## Anggota Kelompok & Pembagian Modul

| No | Nama Lengkap | NIM | Peran / Modul | Package |
|---|---|---|---|---|
| **1** | **Jury Maxwell** *(Ketua)* | 103132400023 | Modul 1: Karakter & Akun | `com.studyquest.character` |
| 2 | Muhammad 'Izzuddin Nabil | 103132400032 | Modul 2: Manajemen Quest | `com.studyquest.quest` |
| 3 | Farrel Labib Alhaidar | 103132400009 | Modul 3: Inventory & Shop | `com.studyquest.item` |
| 4 | Immanuel Raditya Deo Pratama | 103132430001 | Modul 4: Boss Battle | `com.studyquest.battle` |
| 5 | Jeremy Marcello Waani | 2311110003 | Modul 5: Achievement, Statistik & Data | `com.studyquest.system` |

---

## Struktur Direktori

```text
StudyQuest/
├── pom.xml
├── README.md
├── Docs/                                   <-- PRD, TRD, AFD, DBD, BSD, IPD, dan Panduan Role per Modul
└── src/
    ├── main/
    │   ├── java/
    │   │   └── com/studyquest/
    │   │       ├── MainApp.java            <-- Entry point JavaFX
    │   │       ├── character/              <-- Modul 1 (Max)
    │   │       ├── quest/                  <-- Modul 2 (Nabil)
    │   │       ├── item/                   <-- Modul 3 (Farrel)
    │   │       ├── battle/                 <-- Modul 4 (Deo)
    │   │       ├── system/                 <-- Modul 5 (Marcell)
    │   │       └── ui/                     <-- Router, Panel, dan subpackage tampilan JavaFX
    │   │           ├── auth/               <-- Login, registrasi, pembuatan karakter & profil
    │   │           ├── hub/                <-- Markas 2D, aset markas & avatar
    │   │           ├── quest/              <-- Papan quest, detail & form quest
    │   │           ├── inventory/          <-- Inventory & equipment
    │   │           ├── shop/               <-- Toko, tab beli, jual & layanan
    │   │           ├── battle/             <-- Arena boss battle, painter & hasil battle
    │   │           ├── progress/           <-- Rak prestasi & statistik belajar
    │   │           └── common/             <-- Helper UI bersama (UiSupport, backdrop, art, item)
    │   └── resources/
    │       ├── assets/
    │       │   ├── hub/
    │       │   ├── journal/
    │       │   └── scenes/
    │       └── styles/
    │           ├── theme.css               <-- Entry point @import stylesheet modular
    │           ├── base-controls.css       <-- Token warna & kontrol dasar JavaFX
    │           ├── battle-progress.css     <-- Gaya panel Battle & Progress/Statistik
    │           ├── items.css               <-- Gaya panel Inventaris & Toko
    │           ├── hub.css                 <-- Gaya Markas 2D & HUD
    │           ├── account-profile.css     <-- Gaya akun, pembuatan karakter & profil
    │           └── scenes.css              <-- Gaya backdrop & bingkai scene
    └── test/
        ├── java/
        │   └── com/studyquest/
        │       ├── character/
        │       ├── quest/
        │       ├── item/
        │       ├── battle/
        │       ├── system/
        │       └── ui/                     <-- Uji UI & integrasi per fitur
        │           ├── auth/
        │           ├── hub/
        │           ├── quest/
        │           ├── inventory/
        │           ├── shop/
        │           ├── battle/
        │           ├── progress/
        │           └── common/
        └── resources/
            └── com/studyquest/item/
```

---

## Clone Repository

```bash
git clone https://github.com/Rymaxw/StudyQuest.git
cd StudyQuest
```

## Menjalankan Aplikasi & Pengujian

```bash
mvn clean test
mvn javafx:run
```
