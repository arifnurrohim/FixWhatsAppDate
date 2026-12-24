# Changelog

## 1.0.4

- Updated README with usage, supported filenames, backup details, and links to the original Termux script.
- Added the Apache 2.0 LICENSE file and expanded `.gitignore` for local secrets and build artifacts.
- Published signed release builds on GitHub Releases.

## 1.0.3

- Backup folders now receive a `.nomedia` marker so backups stay hidden from
  gallery and media scanner apps.

## 1.0.2

- Added Restore Backup button that lists snapshots from
  `/storage/emulated/0/whatsapp_backup_exif` with file counts.
- Restoring a snapshot copies images back to their original paths, restoring
  EXIF dates and file modification times; progress and summary are logged.
- Backups now write `restore_manifest.tsv` mapping backup files to originals.
- Existing backups without a manifest are restored using their relative paths.

## 1.0.1

- Added a "How it works" section describing the repair workflow, supported
  filenames, backup location, and access requirements.
- Fixed the activity log so it scrolls independently inside the page.
- Log no longer jumps to the bottom while reading older entries.
- Added Copy and Clear actions for the activity log.
- App version is now read from the installed package.

## 1.0.0

- Initial Android release of FixWhatsApp (`app.arifnurrohim.fixwhatsapp`).
- Ported WhatsApp JPEG scanning, filename date parsing, EXIF date repair, and
  filesystem timestamp synchronization from the Termux Python script.
- Added optional per-run backup to `/storage/emulated/0/whatsapp_backup_exif`.
- Added Catppuccin Mocha Lavender interface with live stats, progress, and log.
- Added storage permission flow for Android 8 through Android 14.
