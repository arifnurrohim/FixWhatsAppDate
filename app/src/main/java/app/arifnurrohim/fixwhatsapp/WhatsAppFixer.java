package app.arifnurrohim.fixwhatsapp;

import android.media.ExifInterface;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Core port of fix_whatsapp_date_create_and_modification.py for Android.
 * Finds WhatsApp JPEGs missing EXIF dates, derives the date from the
 * WhatsApp filename, backs the files up and restores EXIF + file mtime.
 */
public final class WhatsAppFixer {

    public static final File STORAGE_ROOT = new File("/storage/emulated/0");
    public static final File DEFAULT_BASE =
            new File("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp");
    public static final File BACKUP_BASE =
            new File("/storage/emulated/0/whatsapp_backup_exif");

    private static final File[] ALTERNATIVE_BASES = {
            new File("/sdcard/Android/media/com.whatsapp/WhatsApp"),
            new File("/storage/emulated/0/WhatsApp"),
            new File("/sdcard/WhatsApp"),
            new File("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"),
    };

    private static final String[] MEDIA_DIRS = {
            "WhatsApp Images",
            "WhatsApp Statuses",
            "WhatsApp Animated Gifs",
            ".Statuses",
    };

    private static final DateTimeFormatter EXIF_FORMAT =
            DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.US);

    private static final PatternSpec[] PATTERNS = {
            new PatternSpec(
                    "WhatsApp_IMG",
                    "IMG-(\\d{4})(\\d{2})(\\d{2})-WA.*\\.jpg$"),
            // Accepts both IMG_20240601_23_05_13.jpg and the common
            // IMG_20240601_230513_000.jpg status filename used in the example.
            new PatternSpec(
                    "WhatsApp_IMG_Status",
                    "IMG_(\\d{4})(\\d{2})(\\d{2})_(\\d{2})_?(\\d{2})_?(\\d{2})(?:_\\d+)?\\.jpg$"),
            new PatternSpec(
                    "WhatsApp_PTT",
                    "PTT-(\\d{4})(\\d{2})(\\d{2})-WA.*\\.(jpg|jpeg)$"),
            new PatternSpec(
                    "WhatsApp_Simple",
                    "IMG-(\\d{4})(\\d{2})(\\d{2})-WA.*\\.jpeg$"),
    };

    private WhatsAppFixer() {
    }

    public interface Logger {
        void log(String message);
    }

    public interface ProgressListener {
        void onProgress(int current, int total, String itemName);
    }

    public static final class PatternSpec {
        public final String name;
        public final String regex;
        public final Pattern compiled;

        PatternSpec(String name, String regex) {
            this.name = name;
            this.regex = regex;
            this.compiled = Pattern.compile(regex);
        }
    }

    public static final class NameDate {
        public final String patternName;
        public final LocalDateTime dateTime;
        public final String exifString;

        NameDate(String patternName, LocalDateTime dateTime, String exifString) {
            this.patternName = patternName;
            this.dateTime = dateTime;
            this.exifString = exifString;
        }
    }

    public static final class ScanResult {
        public File basePath;
        public final List<File> allImages = new ArrayList<>();
        public final List<File> missingDate = new ArrayList<>();
        public final List<File> fixable = new ArrayList<>();
        public final List<File> unfixable = new ArrayList<>();
        public final Map<File, NameDate> dates = new LinkedHashMap<>();
        public long elapsedMs;
    }

    public static final class FixResult {
        public int fixed;
        public int errors;
        public int skipped;
        public int timestampErrors;
        public File backupDir;
        public String abortMessage;
        public long elapsedMs;
    }

    public static final class BackupSnapshot {
        public final File directory;
        public final String name;
        public final int fileCount;
        public final long lastModified;

        BackupSnapshot(File directory, String name, int fileCount, long lastModified) {
            this.directory = directory;
            this.name = name;
            this.fileCount = fileCount;
            this.lastModified = lastModified;
        }
    }

    public static final class RestoreResult {
        public int restored;
        public int errors;
        public int skipped;
        public String abortMessage;
        public long elapsedMs;
    }

    /**
     * Resolve the WhatsApp base directory, trying the same alternatives as
     * the original Python script.
     */
    public static File resolveBasePath() {
        if (DEFAULT_BASE.exists()) {
            return DEFAULT_BASE;
        }
        for (File alt : ALTERNATIVE_BASES) {
            if (alt.exists()) {
                return alt;
            }
        }
        return null;
    }

    /**
     * Extract a date from a WhatsApp filename. Returns null when no pattern
     * matches or the date is invalid.
     */
    public static NameDate extractDateFromFilename(String filename) {
        for (PatternSpec spec : PATTERNS) {
            Matcher m = spec.compiled.matcher(filename);
            if (!m.matches()) {
                continue;
            }
            try {
                int year = Integer.parseInt(m.group(1));
                int month = Integer.parseInt(m.group(2));
                int day = Integer.parseInt(m.group(3));
                int hours = 12;
                int minutes = 0;
                int seconds = 0;
                if (m.groupCount() >= 6) {
                    hours = Integer.parseInt(m.group(4));
                    minutes = Integer.parseInt(m.group(5));
                    seconds = Integer.parseInt(m.group(6));
                }
                LocalDateTime dt = LocalDateTime.of(year, month, day, hours, minutes, seconds);
                return new NameDate(spec.name, dt, EXIF_FORMAT.format(dt));
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    public static ScanResult scan(Logger log, ProgressListener progress) {
        long started = System.currentTimeMillis();
        ScanResult result = new ScanResult();

        File base = resolveBasePath();
        if (base == null) {
            log.log("ERROR: WhatsApp path not found: " + DEFAULT_BASE.getAbsolutePath());
            log.log("Could not find a WhatsApp directory. Make sure WhatsApp is installed, has downloaded media, and storage access is granted.");
            result.elapsedMs = System.currentTimeMillis() - started;
            return result;
        }
        result.basePath = base;
        if (!base.equals(DEFAULT_BASE)) {
            log.log("Found WhatsApp at: " + base.getAbsolutePath());
        }

        Set<String> seen = new LinkedHashSet<>();
        List<File> images = new ArrayList<>();
        collectRootImages(base, images, seen, log);

        File mediaRoot = new File(base, "Media");
        for (String name : MEDIA_DIRS) {
            File dir = new File(mediaRoot, name);
            if (!dir.exists()) {
                log.log("Skipping (not found): " + dir.getAbsolutePath());
                continue;
            }
            log.log("Scanning: " + dir.getAbsolutePath());
            collectImages(dir, images, seen, log, null);
        }

        result.allImages.addAll(images);
        log.log("Found " + images.size() + " WhatsApp images");

        int total = images.size();
        for (int i = 0; i < total; i++) {
            File file = images.get(i);
            if (progress != null && (i % 25 == 0 || i == total - 1)) {
                progress.onProgress(i + 1, total, file.getName());
            }
            boolean hasDate;
            try {
                ExifInterface exif = new ExifInterface(file.getAbsolutePath());
                hasDate = hasAnyDate(exif);
            } catch (Exception e) {
                log.log("Error with " + file.getName() + ": " + messageOf(e));
                hasDate = false;
            }
            if (!hasDate) {
                result.missingDate.add(file);
            }
        }
        log.log("Found " + result.missingDate.size() + " images without EXIF dates");

        for (File file : result.missingDate) {
            NameDate nd = extractDateFromFilename(file.getName());
            if (nd == null) {
                result.unfixable.add(file);
                log.log("Could not extract date from filename: " + file.getName());
            } else {
                result.fixable.add(file);
                result.dates.put(file, nd);
            }
        }
        log.log("Ready to fix: " + result.fixable.size()
                + " | Unfixable: " + result.unfixable.size());
        result.elapsedMs = System.currentTimeMillis() - started;
        return result;
    }

    public static FixResult fix(ScanResult scan, boolean createBackup,
                                Logger log, ProgressListener progress) {
        long started = System.currentTimeMillis();
        FixResult result = new FixResult();

        if (scan == null || scan.fixable.isEmpty()) {
            result.abortMessage = "Nothing to fix";
            return result;
        }

        if (createBackup) {
            File backupDir = createBackup(scan.fixable, scan.basePath, log);
            if (backupDir == null) {
                result.abortMessage = "Backup could not be created. Nothing was modified.";
                result.elapsedMs = System.currentTimeMillis() - started;
                return result;
            }
            result.backupDir = backupDir;
        }

        int total = scan.fixable.size();
        log.log("Starting to fix " + total + " images...");
        for (int i = 0; i < total; i++) {
            File file = scan.fixable.get(i);
            NameDate nd = scan.dates.get(file);
            if (nd == null) {
                nd = extractDateFromFilename(file.getName());
            }
            if (progress != null) {
                progress.onProgress(i, total, file.getName());
            }
            if (nd == null) {
                result.skipped++;
                log.log("Skipped (no date in filename): " + file.getName());
                continue;
            }
            log.log("[" + (i + 1) + "/" + total + "] " + file.getName()
                    + " -> " + nd.exifString + " (" + nd.patternName + ")");
            try {
                ExifInterface exif = new ExifInterface(file.getAbsolutePath());
                exif.setAttribute(ExifInterface.TAG_DATETIME, nd.exifString);
                exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, nd.exifString);
                exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, nd.exifString);
                exif.saveAttributes();

                ExifInterface verify = new ExifInterface(file.getAbsolutePath());
                if (!hasAnyDate(verify)) {
                    throw new IOException("EXIF date was not persisted");
                }
                log.log("  Fixed EXIF date");

                long timestamp = nd.dateTime.atZone(ZoneId.systemDefault())
                        .toInstant().toEpochMilli();
                if (!file.setLastModified(timestamp)) {
                    result.timestampErrors++;
                    log.log("  Warning: could not set filesystem modification time");
                } else {
                    log.log("  Set file modification time to " + nd.exifString);
                }
                result.fixed++;
            } catch (Exception e) {
                result.errors++;
                log.log("  Error: " + messageOf(e));
            }
            if (progress != null && i == total - 1) {
                progress.onProgress(total, total, file.getName());
            }
        }

        log.log("Summary: fixed " + result.fixed + ", errors " + result.errors
                + ", skipped " + result.skipped
                + ", timestamp failures " + result.timestampErrors);
        if (result.backupDir != null) {
            log.log("Backup location: " + result.backupDir.getAbsolutePath());
        }
        result.elapsedMs = System.currentTimeMillis() - started;
        return result;
    }

    private static boolean hasAnyDate(ExifInterface exif) {
        return nonEmpty(exif.getAttribute(ExifInterface.TAG_DATETIME))
                || nonEmpty(exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
                || nonEmpty(exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED));
    }

    private static boolean nonEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static void collectRootImages(File root, List<File> out, Set<String> seen,
                                          Logger log) {
        log.log("Scanning: " + root.getAbsolutePath());
        try {
            File[] children = root.listFiles();
            if (children == null) {
                return;
            }
            for (File child : children) {
                if (child.isFile() && isJpeg(child.getName())) {
                    addUnique(child, out, seen);
                }
            }
        } catch (Exception e) {
            log.log("Error scanning " + root.getAbsolutePath() + ": " + messageOf(e));
        }
    }

    private static void collectImages(File root, List<File> out, Set<String> seen,
                                      Logger log, String startMessage) {
        if (startMessage != null) {
            log.log(startMessage);
        }
        try {
            File[] children = root.listFiles();
            if (children == null) {
                return;
            }
            // Files directly in root first.
            for (File child : children) {
                if (child.isFile() && isJpeg(child.getName())) {
                    addUnique(child, out, seen);
                }
            }
            for (File child : children) {
                if (child.isDirectory()) {
                    collectRecursive(child, out, seen, log);
                }
            }
        } catch (Exception e) {
            log.log("Error scanning " + root.getAbsolutePath() + ": " + messageOf(e));
        }
    }

    private static void collectRecursive(File dir, List<File> out, Set<String> seen, Logger log) {
        File[] children;
        try {
            children = dir.listFiles();
        } catch (Exception e) {
            log.log("Error scanning " + dir.getAbsolutePath() + ": " + messageOf(e));
            return;
        }
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectRecursive(child, out, seen, log);
            } else if (child.isFile() && isJpeg(child.getName())) {
                addUnique(child, out, seen);
            }
        }
    }

    private static boolean isJpeg(String name) {
        String lower = name.toLowerCase(Locale.US);
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg");
    }

    private static void addUnique(File file, List<File> out, Set<String> seen) {
        String key;
        try {
            key = file.getCanonicalPath();
        } catch (IOException e) {
            key = file.getAbsolutePath();
        }
        if (seen.add(key)) {
            out.add(file);
        }
    }

    private static File createBackup(List<File> files, File basePath, Logger log) {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File backupDir = new File(BACKUP_BASE, stamp);
        if (!backupDir.exists() && !backupDir.mkdirs()) {
            log.log("Backup failed: cannot create " + backupDir.getAbsolutePath());
            return null;
        }
        // Hide backups from gallery / media scanner.
        ensureNoMedia(BACKUP_BASE);
        ensureNoMedia(backupDir);
        log.log("Creating backup in: " + backupDir.getAbsolutePath());
        log.log("Total files to backup: " + files.size());

        String storagePrefix = STORAGE_ROOT.getAbsolutePath();
        StringBuilder manifest = new StringBuilder();
        int copied = 0;
        for (int i = 0; i < files.size(); i++) {
            File source = files.get(i);
            if ((i + 1) % 100 == 0) {
                log.log("  Backing up " + (i + 1) + "/" + files.size() + "...");
            }
            try {
                File dest;
                String abs = source.getAbsolutePath();
                if (abs.startsWith(storagePrefix + File.separator)) {
                    String relative = abs.substring(storagePrefix.length() + 1);
                    dest = new File(backupDir, relative);
                } else {
                    dest = new File(backupDir, source.getName());
                }
                dest = uniqueDestination(dest);
                File parent = dest.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw new IOException("Cannot create backup directory");
                }
                copyFile(source, dest);
                appendManifestEntry(manifest, backupDir, dest, source);
                copied++;
            } catch (Exception e) {
                log.log("  Warning: Could not backup " + source.getName() + ": " + messageOf(e));
                try {
                    File fallback = uniqueDestination(new File(backupDir, source.getName()));
                    copyFile(source, fallback);
                    appendManifestEntry(manifest, backupDir, fallback, source);
                    copied++;
                } catch (Exception ignored) {
                    // Logged above, keep going like the original script.
                }
            }
        }

        File manifestFile = new File(backupDir, "restore_manifest.tsv");
        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(manifestFile), StandardCharsets.UTF_8)) {
            writer.write(manifest.toString());
        } catch (Exception e) {
            log.log("Warning: could not write restore_manifest.tsv: " + messageOf(e));
        }

        File infoFile = new File(backupDir, "backup_info.txt");
        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(infoFile), StandardCharsets.UTF_8)) {
            writer.write("Backup created: " + new Date() + "\n");
            writer.write("Number of files: " + files.size() + "\n");
            writer.write("Original WhatsApp path: " + (basePath != null ? basePath : DEFAULT_BASE) + "\n");
            writer.write("App: FixWhatsApp (with filesystem timestamp sync)\n");
            writer.write("Created by: Arif Nurrohim\n");
        } catch (Exception e) {
            log.log("Warning: could not write backup_info.txt: " + messageOf(e));
        }

        log.log("Backup completed: " + copied + " files backed up");
        return backupDir;
    }

    public static List<BackupSnapshot> listBackups() {
        List<BackupSnapshot> backups = new ArrayList<>();
        File[] children = BACKUP_BASE.listFiles();
        if (children == null) {
            return backups;
        }
        for (File child : children) {
            if (!child.isDirectory()) {
                continue;
            }
            int count = countJpegs(child);
            if (count > 0) {
                backups.add(new BackupSnapshot(child, child.getName(), count, child.lastModified()));
            }
        }
        Collections.sort(backups, (a, b) -> {
            int byName = b.name.compareTo(a.name);
            if (byName != 0) {
                return byName;
            }
            return Long.compare(b.lastModified, a.lastModified);
        });
        return backups;
    }

    public static RestoreResult restore(File backupDir, ScanResult scan,
                                        Logger log, ProgressListener progress) {
        long started = System.currentTimeMillis();
        RestoreResult result = new RestoreResult();
        if (backupDir == null || !backupDir.exists() || !backupDir.isDirectory()) {
            result.abortMessage = "Backup folder not found";
            log.log("ERROR: " + result.abortMessage);
            result.elapsedMs = System.currentTimeMillis() - started;
            return result;
        }

        log.log("Restoring backup from: " + backupDir.getAbsolutePath());
        List<File> backupFiles = new ArrayList<>();
        collectBackupJpegs(backupDir, backupFiles);
        if (backupFiles.isEmpty()) {
            result.abortMessage = "No image files found in backup";
            log.log("ERROR: " + result.abortMessage);
            result.elapsedMs = System.currentTimeMillis() - started;
            return result;
        }
        Map<String, String> manifest = readManifest(new File(backupDir, "restore_manifest.tsv"));
        log.log("Found " + backupFiles.size() + " files in backup");
        log.log("Restoring " + backupFiles.size() + " images...");

        int total = backupFiles.size();
        for (int i = 0; i < total; i++) {
            File backupFile = backupFiles.get(i);
            if (progress != null) {
                progress.onProgress(i, total, backupFile.getName());
            }
            String relative = relativePath(backupDir, backupFile);
            File target = null;
            String mapped = manifest.get(relative);
            if (mapped != null && !mapped.trim().isEmpty()) {
                target = new File(mapped);
            } else if (relative.indexOf(File.separatorChar) >= 0) {
                target = new File(STORAGE_ROOT, relative);
            } else {
                target = findImageByName(backupFile.getName(), scan);
            }

            if (target == null) {
                result.skipped++;
                log.log("[" + (i + 1) + "/" + total + "] Skipped (unknown original path): "
                        + backupFile.getName());
                continue;
            }
            log.log("[" + (i + 1) + "/" + total + "] " + backupFile.getName()
                    + " -> " + target.getAbsolutePath());
            try {
                copyFile(backupFile, target);
                result.restored++;
                log.log("  Restored");
            } catch (Exception e) {
                result.errors++;
                log.log("  Error: " + messageOf(e));
            }
            if (progress != null && i == total - 1) {
                progress.onProgress(total, total, backupFile.getName());
            }
        }

        log.log("Summary: restored " + result.restored + ", errors " + result.errors
                + ", skipped " + result.skipped);
        result.elapsedMs = System.currentTimeMillis() - started;
        return result;
    }

    private static int countJpegs(File dir) {
        int count = 0;
        File[] children = dir.listFiles();
        if (children == null) {
            return 0;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                count += countJpegs(child);
            } else if (child.isFile() && isJpeg(child.getName())) {
                count++;
            }
        }
        return count;
    }

    private static void collectBackupJpegs(File dir, List<File> out) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectBackupJpegs(child, out);
            } else if (child.isFile() && isJpeg(child.getName())) {
                out.add(child);
            }
        }
    }

    private static Map<String, String> readManifest(File manifestFile) {
        Map<String, String> map = new LinkedHashMap<>();
        if (!manifestFile.exists()) {
            return map;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(manifestFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab > 0 && tab < line.length() - 1) {
                    map.put(line.substring(0, tab), line.substring(tab + 1));
                }
            }
        } catch (Exception ignored) {
            // A damaged manifest falls back to relative-path restoration.
        }
        return map;
    }

    private static String relativePath(File base, File file) {
        String baseAbs = base.getAbsolutePath();
        String abs = file.getAbsolutePath();
        if (abs.startsWith(baseAbs + File.separator)) {
            return abs.substring(baseAbs.length() + 1);
        }
        return file.getName();
    }

    private static void appendManifestEntry(StringBuilder manifest, File backupDir,
                                            File dest, File source) {
        manifest.append(relativePath(backupDir, dest))
                .append('\t')
                .append(source.getAbsolutePath())
                .append('\n');
    }

    private static File findImageByName(String name, ScanResult scan) {
        if (scan != null) {
            for (File file : scan.allImages) {
                if (file.getName().equals(name) && file.isFile()) {
                    return file;
                }
            }
        }
        File base = resolveBasePath();
        if (base == null) {
            return null;
        }
        File direct = new File(base, name);
        if (direct.isFile()) {
            return direct;
        }
        File mediaRoot = new File(base, "Media");
        for (String dirName : MEDIA_DIRS) {
            File found = findByNameRecursive(new File(mediaRoot, dirName), name);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static File findByNameRecursive(File dir, String name) {
        if (dir == null || !dir.exists()) {
            return null;
        }
        File direct = new File(dir, name);
        if (direct.isFile()) {
            return direct;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return null;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                File found = findByNameRecursive(child, name);
                if (found != null) {
                    return found;
                }
            } else if (child.isFile() && child.getName().equals(name)) {
                return child;
            }
        }
        return null;
    }

    private static void ensureNoMedia(File dir) {
        try {
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File nomedia = new File(dir, ".nomedia");
            if (!nomedia.exists()) {
                nomedia.createNewFile();
            }
        } catch (Exception ignored) {
            // Not fatal if the marker cannot be written.
        }
    }

    private static File uniqueDestination(File dest) {
        if (!dest.exists()) {
            return dest;
        }
        String name = dest.getName();
        String stem = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            stem = name.substring(0, dot);
            ext = name.substring(dot);
        }
        int counter = 1;
        File candidate;
        do {
            candidate = new File(dest.getParentFile(), stem + "_" + counter + ext);
            counter++;
        } while (candidate.exists());
        return candidate;
    }

    private static void copyFile(File source, File dest) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(source));
             BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(dest))) {
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
        // Preserve the original modification time like shutil.copy2.
        dest.setLastModified(source.lastModified());
    }

    private static String messageOf(Throwable t) {
        String msg = t.getMessage();
        return (msg == null || msg.isEmpty()) ? t.getClass().getSimpleName() : msg;
    }
}
