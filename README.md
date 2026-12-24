# FixWhatsAppDate

<p align="center">
  <img src="docs/screenshots/og.png" alt="FixWhatsAppDate — Restore WhatsApp photo dates and timestamps" width="720">
</p>

An Android app that restores the original date on WhatsApp photos that arrive without EXIF metadata. It reads the date from the WhatsApp filename, writes the EXIF date fields, syncs the file modification time, and keeps a restorable backup — with no ads, no tracking, and no internet permission.

This is the Android port of the Termux script [Fix-WhatsApp-date-creation-and-modification](https://github.com/arifnurrohim/Fix-WhatsApp-date-creation-and-modification).

## Download

Grab the latest APK from the [Releases](https://github.com/arifnurrohim/FixWhatsAppDate/releases/latest) page.

- App name: `FixWhatsApp`
- Package: `app.arifnurrohim.fixwhatsapp`
- Minimum Android: 8.0 (API 26)
- Target Android: 14 (API 34)
- Theme: Catppuccin Mocha with Lavender (`#b4befe`) accent

## Features

- Scans WhatsApp media folders for JPEG images:
  - `Media/WhatsApp Images`
  - `Media/WhatsApp Statuses`
  - `Media/WhatsApp Animated Gifs`
  - `Media/.Statuses`
- Falls back to alternative WhatsApp locations such as `/storage/emulated/0/WhatsApp`.
- Detects photos missing `DateTime`, `DateTimeOriginal`, or `DateTimeDigitized`.
- Extracts dates from WhatsApp filename patterns:
  - `IMG-YYYYMMDD-WA*.jpg` / `.jpeg`
  - `IMG_YYYYMMDD_HH_MM_SS.jpg`
  - `IMG_YYYYMMDD_HHMMSS_000.jpg`
  - `PTT-YYYYMMDD-WA*.jpg` / `.jpeg`
- Writes EXIF dates and sets the filesystem modification time to match, so gallery apps sort photos by their real date.
- Optional backup before fixing to `/storage/emulated/0/whatsapp_backup_exif/<timestamp>/`; the folder gets a `.nomedia` marker so gallery apps ignore it.
- **Restore Backup** lists saved snapshots and copies a chosen backup back to the original locations, including EXIF dates and file timestamps.
- Scrollable activity log with Copy and Clear actions, live progress, counters, and an in-app "How it works" section.
- Fully offline: no internet permission.

## Usage

1. Install `FixWhatsApp-1.0.4.apk` from Releases.
2. Open the app and tap **Grant storage access**. On Android 11+ enable **All files access** for FixWhatsApp in the system settings screen.
3. Tap **Scan WhatsApp Images** to list total, missing, fixable, and unfixable images.
4. Keep **Backup before fixing** enabled unless you already have a backup.
5. Tap **Fix Missing Dates** and confirm. Progress and results appear in the activity log.
6. To undo a fix, tap **Restore Backup**, choose a snapshot, and confirm.

## Supported Filename Patterns

| Pattern | Example | Time used |
| --- | --- | --- |
| `IMG-YYYYMMDD-WA*.jpg` | `IMG-20240601-WA0001.jpg` | 12:00:00 |
| `IMG-YYYYMMDD-WA*.jpeg` | `IMG-20240601-WA0001.jpeg` | 12:00:00 |
| `IMG_YYYYMMDD_HH_MM_SS.jpg` | `IMG_20240601_23_05_13.jpg` | From filename |
| `IMG_YYYYMMDD_HHMMSS_000.jpg` | `IMG_20240601_230513_000.jpg` | From filename |
| `PTT-YYYYMMDD-WA*.jpg` / `.jpeg` | `PTT-20240601-WA0001.jpg` | 12:00:00 |

Images that do not match a pattern or contain an invalid date are skipped and reported in the log.

## Backup and Restore

Backups are stored at:

```
/storage/emulated/0/whatsapp_backup_exif/
├── .nomedia
└── YYYYMMDD_HHMMSS/
    ├── .nomedia
    ├── Android/media/com.whatsapp/WhatsApp/...
    ├── backup_info.txt
    └── restore_manifest.tsv
```

Restoring overwrites images at their original paths with the backup copies, including EXIF dates and file modification times. Older backups without `restore_manifest.tsv` are restored using their preserved relative paths.

## Permissions

- `MANAGE_EXTERNAL_STORAGE` (and legacy read/write storage on older Android versions) — required to scan WhatsApp images and update their EXIF headers and file timestamps in place
- No internet permission; the app works fully offline

## Original Script

The Termux/Python version lives at [arifnurrohim/Fix-WhatsApp-date-creation-and-modification](https://github.com/arifnurrohim/Fix-WhatsApp-date-creation-and-modification). Use it if you prefer running the fixer from a terminal with Python and Pillow.

## Credits

Created by [Arif Nurrohim](https://github.com/arifnurrohim).

- Original Termux script: [Fix-WhatsApp-date-creation-and-modification](https://github.com/arifnurrohim/Fix-WhatsApp-date-creation-and-modification)
- Palette: [Catppuccin](https://catppuccin.com/palette/) (Mocha, Lavender accent)

## License

Apache License 2.0. See [LICENSE](LICENSE).
