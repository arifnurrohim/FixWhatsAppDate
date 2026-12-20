# FixWhatsApp

FixWhatsApp is an Android port of `fix_whatsapp_date_create_and_modification.py`.
It finds WhatsApp JPEG images that are missing EXIF date fields, derives the
original date from the WhatsApp filename, optionally backs the images up, then
writes the EXIF `DateTime`, `DateTimeOriginal`, and `DateTimeDigitized` fields
and syncs the filesystem modification time to the same date.

- App name: **FixWhatsApp**
- Package: `app.arifnurrohim.fixwhatsapp`
- Min SDK: 26 (Android 8.0)
- Target SDK: 34
- Theme: Catppuccin Mocha with Lavender (`#b4befe`) accent

## Features

- Scans the WhatsApp media folders:
  - `/storage/emulated/0/Android/media/com.whatsapp/WhatsApp`
  - `Media/WhatsApp Images`
  - `Media/WhatsApp Statuses`
  - `Media/WhatsApp Animated Gifs`
  - `Media/.Statuses`
- Falls back to alternative WhatsApp paths such as `/storage/emulated/0/WhatsApp`.
- Detects images without `DateTime`, `DateTimeOriginal`, or `DateTimeDigitized`.
- Parses dates from these filename patterns:
  - `IMG-YYYYMMDD-WA*.jpg` / `.jpeg`
  - `IMG_YYYYMMDD_HH_MM_SS.jpg` and `IMG_YYYYMMDD_HHMMSS_000.jpg`
  - `PTT-YYYYMMDD-WA*.jpg` / `.jpeg`
- Shows live activity log, progress, and summary counters. The log scrolls
  independently, stays put while you read older entries, and can be copied
  or cleared.
- Includes an in-app "How it works" section describing the workflow and
  supported filenames.
- Optional backup to `/storage/emulated/0/whatsapp_backup_exif/<timestamp>/`
  before writing EXIF or timestamps. The backup folder gets a `.nomedia`
  marker so gallery and media apps ignore it.
- Restore Backup button lists saved snapshots and restores a chosen backup,
  including EXIF dates and file modification times.
- Verifies each EXIF write before counting it as fixed.

## Usage

1. Install `FixWhatsApp-1.0.3.apk`.
2. Open the app and tap **Grant storage access**. On Android 11+ enable
   **All files access** for FixWhatsApp in the system settings screen.
3. Tap **Scan WhatsApp Images**.
4. Review the counts and log, then tap **Fix Missing Dates**.
5. Keep **Backup before fixing** enabled unless you have your own backup.
6. To undo a fix, tap **Restore Backup**, pick a snapshot, and confirm.

## Build

Requires Android SDK build-tools (`aapt2`, `d8`, `zipalign`, `apksigner`),
`javac`, and an Android platform `android.jar` (API 34+).

```bash
bash tools/build.sh
```

The script reads `version.properties` and signs with `release.keystore` using
the credentials in `env_fixwhatsapp`. The output is
`build/FixWhatsApp-<version>.apk` and a copy in the project root.

Regenerate legacy launcher icons with:

```bash
python3 tools/gen_icons.py
```

## Project layout

- `app/src/main/java/app/arifnurrohim/fixwhatsapp/MainActivity.java` - UI
- `app/src/main/java/app/arifnurrohim/fixwhatsapp/WhatsAppFixer.java` - core logic
- `app/src/main/res/` - Catppuccin Mocha Lavender theme, strings, icons
- `fix_whatsapp_date_create_and_modification.py` - original Termux script
- `tools/build.sh` - APK build script
- `tools/gen_icons.py` - launcher icon generator

## Palette (Catppuccin Mocha)

| Role | Hex |
| --- | --- |
| Base | `#1e1e2e` |
| Mantle | `#181825` |
| Crust | `#11111b` |
| Surface 0 | `#313244` |
| Surface 1 | `#45475a` |
| Surface 2 | `#585b70` |
| Text | `#cdd6f4` |
| Subtext 0 | `#a6adc8` |
| Lavender (accent) | `#b4befe` |

## Credits

Created by Arif Nurrohim. Original Python script developed for Termux using
Pillow; Android version uses the platform `ExifInterface` and file APIs.
