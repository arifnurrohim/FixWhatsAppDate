package app.arifnurrohim.fixwhatsapp;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_STORAGE = 1001;
    private static final int MAX_LOG_LINES = 400;

    private int colorBase;
    private int colorMantle;
    private int colorCrust;
    private int colorSurface0;
    private int colorSurface1;
    private int colorSurface2;
    private int colorLavender;
    private int colorText;
    private int colorSubtext0;
    private int colorOverlay0;

    private TextView statusText;
    private TextView pathText;
    private TextView statTotal;
    private TextView statMissing;
    private TextView statFixable;
    private TextView statUnfixable;
    private TextView logText;
    private ScrollView logScroll;
    private LinearLayout permissionCard;
    private Switch backupSwitch;
    private Button scanButton;
    private Button fixButton;
    private Button restoreButton;
    private ProgressBar progressBar;

    private final ArrayList<String> logLines = new ArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private WhatsAppFixer.ScanResult lastScan;
    private boolean busy = false;
    private boolean lastAccessGranted = false;
    private String appVersion = "1.0.2";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadColors();
        loadVersion();
        setContentView(buildUi());
        updatePermissionUi(false);
        log("FixWhatsApp " + appVersion);
        log("Catppuccin Mocha Lavender");
        log("Ready. Grant storage access and scan WhatsApp images.");
    }

    private void loadVersion() {
        try {
            appVersion = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            // Keep the fallback version string.
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionUi(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void loadColors() {
        colorBase = getColor(R.color.base);
        colorMantle = getColor(R.color.mantle);
        colorCrust = getColor(R.color.crust);
        colorSurface0 = getColor(R.color.surface0);
        colorSurface1 = getColor(R.color.surface1);
        colorSurface2 = getColor(R.color.surface2);
        colorLavender = getColor(R.color.lavender);
        colorText = getColor(R.color.text);
        colorSubtext0 = getColor(R.color.subtext0);
        colorOverlay0 = getColor(R.color.overlay0);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int fillColor, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private GradientDrawable roundedStroke(int fillColor, int strokeColor,
                                           float radiusDp, float strokeDp) {
        GradientDrawable drawable = rounded(fillColor, radiusDp);
        drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    private LinearLayout card(float marginTopDp) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16), dp(16), dp(16), dp(16));
        layout.setBackground(rounded(colorSurface0, 18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(marginTopDp);
        layout.setLayoutParams(lp);
        return layout;
    }

    private TextView sectionLabel(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(colorLavender);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        view.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        view.setLetterSpacing(0.14f);
        return view;
    }

    private View buildUi() {
        ScrollView root = new ScrollView(this);
        root.setFillViewport(true);
        root.setBackgroundColor(colorBase);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(26), dp(20), dp(34));
        root.addView(container, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher_foreground);
        logo.setContentDescription(getString(R.string.app_name));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(72), dp(72));
        header.addView(logo, logoLp);

        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(10);
        header.addView(titleColumn, titleLp);

        TextView eyebrow = sectionLabel("WHATSAPP EXIF TOOL");
        titleColumn.addView(eyebrow);

        TextView title = new TextView(this);
        title.setText("FixWhatsApp");
        title.setTextColor(colorText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setLetterSpacing(-0.02f);
        LinearLayout.LayoutParams titleTextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleTextLp.topMargin = dp(2);
        titleColumn.addView(title, titleTextLp);

        TextView subtitle = new TextView(this);
        subtitle.setText("Restore photo dates & timestamps");
        subtitle.setTextColor(colorSubtext0);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        titleColumn.addView(subtitle);

        container.addView(header);

        // Permission card
        permissionCard = card(18);
        TextView permLabel = sectionLabel("STORAGE ACCESS");
        permissionCard.addView(permLabel);

        TextView permBody = new TextView(this);
        permBody.setText("FixWhatsApp needs shared storage access to read WhatsApp images and rewrite their EXIF dates and file timestamps. On Android 11+ grant All files access in the system settings screen.");
        permBody.setTextColor(getColor(R.color.subtext1));
        permBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        permBody.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams permBodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        permBodyLp.topMargin = dp(8);
        permissionCard.addView(permBody, permBodyLp);

        Button grantButton = new Button(this);
        grantButton.setText("Grant storage access");
        grantButton.setAllCaps(false);
        grantButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        grantButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        grantButton.setTextColor(colorCrust);
        grantButton.setBackground(rounded(colorLavender, 12));
        grantButton.setPadding(dp(16), dp(10), dp(16), dp(10));
        grantButton.setMinHeight(dp(42));
        grantButton.setStateListAnimator(null);
        grantButton.setOnClickListener(v -> requestStorageAccess());
        LinearLayout.LayoutParams grantLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        grantLp.topMargin = dp(14);
        permissionCard.addView(grantButton, grantLp);
        container.addView(permissionCard);

        // Stats card
        LinearLayout statsCard = card(14);
        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statsCard.addView(statsRow);

        statTotal = addStat(statsRow, "IMAGES", colorText);
        statMissing = addStat(statsRow, "MISSING", getColor(R.color.peach));
        statFixable = addStat(statsRow, "FIXABLE", colorLavender);
        statUnfixable = addStat(statsRow, "UNFIXABLE", colorOverlay0);
        container.addView(statsCard);

        // Path card
        LinearLayout pathCard = card(14);
        pathCard.addView(sectionLabel("WHATSAPP SOURCE"));
        pathText = new TextView(this);
        pathText.setText("Not scanned yet");
        pathText.setTextColor(colorText);
        pathText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pathText.setTypeface(Typeface.MONOSPACE);
        pathText.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams pathLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pathLp.topMargin = dp(8);
        pathCard.addView(pathText, pathLp);

        TextView backupPath = new TextView(this);
        backupPath.setText("Backups: /storage/emulated/0/whatsapp_backup_exif");
        backupPath.setTextColor(colorOverlay0);
        backupPath.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        backupPath.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams backupLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        backupLp.topMargin = dp(6);
        pathCard.addView(backupPath, backupLp);
        container.addView(pathCard);

        // Options card
        LinearLayout optionsCard = card(14);
        LinearLayout optionsRow = new LinearLayout(this);
        optionsRow.setOrientation(LinearLayout.HORIZONTAL);
        optionsRow.setGravity(Gravity.CENTER_VERTICAL);
        optionsCard.addView(optionsRow);

        LinearLayout optionTexts = new LinearLayout(this);
        optionTexts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams optionTextsLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        optionsRow.addView(optionTexts, optionTextsLp);

        TextView optionTitle = new TextView(this);
        optionTitle.setText("Backup before fixing");
        optionTitle.setTextColor(colorText);
        optionTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        optionTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        optionTexts.addView(optionTitle);

        TextView optionSub = new TextView(this);
        optionSub.setText("Copy images to whatsapp_backup_exif before EXIF and timestamp changes.");
        optionSub.setTextColor(colorSubtext0);
        optionSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        optionSub.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams optionSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        optionSubLp.topMargin = dp(4);
        optionTexts.addView(optionSub, optionSubLp);

        backupSwitch = new Switch(this);
        backupSwitch.setChecked(true);
        backupSwitch.setTrackTintList(new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{colorLavender, colorSurface2}));
        backupSwitch.setThumbTintList(new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{colorBase, colorSubtext0}));
        optionsRow.addView(backupSwitch);
        container.addView(optionsCard);

        // Action buttons
        scanButton = new Button(this);
        scanButton.setText("Scan WhatsApp Images");
        scanButton.setAllCaps(false);
        scanButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        scanButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        scanButton.setGravity(Gravity.CENTER);
        scanButton.setStateListAnimator(null);
        scanButton.setOnClickListener(v -> startScan());
        LinearLayout.LayoutParams scanLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        scanLp.topMargin = dp(18);
        container.addView(scanButton, scanLp);

        fixButton = new Button(this);
        fixButton.setText("Fix Missing Dates");
        fixButton.setAllCaps(false);
        fixButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        fixButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        fixButton.setGravity(Gravity.CENTER);
        fixButton.setStateListAnimator(null);
        fixButton.setOnClickListener(v -> confirmFix());
        LinearLayout.LayoutParams fixLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        fixLp.topMargin = dp(10);
        container.addView(fixButton, fixLp);

        restoreButton = new Button(this);
        restoreButton.setText("Restore Backup");
        restoreButton.setAllCaps(false);
        restoreButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        restoreButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        restoreButton.setGravity(Gravity.CENTER);
        restoreButton.setStateListAnimator(null);
        restoreButton.setOnClickListener(v -> startRestorePicker());
        LinearLayout.LayoutParams restoreLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        restoreLp.topMargin = dp(10);
        container.addView(restoreButton, restoreLp);
        applyButtonStyle(scanButton, true, true);
        applyButtonStyle(fixButton, false, false);
        applyButtonStyle(restoreButton, false, true);

        // Progress card
        LinearLayout progressCard = card(16);
        progressCard.addView(sectionLabel("PROGRESS"));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminateTintList(ColorStateList.valueOf(colorLavender));
        progressBar.setProgressTintList(ColorStateList.valueOf(colorLavender));
        progressBar.setProgressBackgroundTintList(ColorStateList.valueOf(colorSurface1));
        progressBar.setMax(100);
        progressBar.setProgress(0);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        barLp.topMargin = dp(12);
        progressCard.addView(progressBar, barLp);

        statusText = new TextView(this);
        statusText.setText("Ready. Grant storage access and scan.");
        statusText.setTextColor(colorSubtext0);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusText.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(10);
        progressCard.addView(statusText, statusLp);
        container.addView(progressCard);

        // Log card
        LinearLayout logCard = card(16);
        LinearLayout logHeader = new LinearLayout(this);
        logHeader.setOrientation(LinearLayout.HORIZONTAL);
        logHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView logLabel = sectionLabel("ACTIVITY LOG");
        LinearLayout.LayoutParams logLabelLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        logHeader.addView(logLabel, logLabelLp);

        TextView copyLog = new TextView(this);
        copyLog.setText("Copy");
        copyLog.setTextColor(colorLavender);
        copyLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        copyLog.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        copyLog.setPadding(dp(8), dp(4), dp(8), dp(4));
        copyLog.setOnClickListener(v -> {
            ClipboardManager clipboard =
                    (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("FixWhatsApp log",
                        TextUtils.join("\n", logLines)));
                Toast.makeText(this, "Activity log copied", Toast.LENGTH_SHORT).show();
            }
        });
        logHeader.addView(copyLog);

        TextView clearLog = new TextView(this);
        clearLog.setText("Clear");
        clearLog.setTextColor(colorLavender);
        clearLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        clearLog.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        clearLog.setPadding(dp(8), dp(4), dp(4), dp(4));
        clearLog.setOnClickListener(v -> {
            logLines.clear();
            logText.setText("");
            log("Activity log cleared.");
        });
        logHeader.addView(clearLog);
        logCard.addView(logHeader);

        logScroll = new ScrollView(this);
        logScroll.setBackground(rounded(colorCrust, 12));
        logScroll.setFillViewport(true);
        logScroll.setVerticalScrollBarEnabled(true);
        logScroll.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        logScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout.LayoutParams logScrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(240));
        logScrollLp.topMargin = dp(10);
        logCard.addView(logScroll, logScrollLp);

        logText = new TextView(this);
        logText.setTextColor(getColor(R.color.subtext1));
        logText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        logText.setTypeface(Typeface.MONOSPACE);
        logText.setLineSpacing(dp(3), 1f);
        logText.setPadding(dp(12), dp(12), dp(12), dp(12));
        logScroll.addView(logText, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Keep drag gestures inside the log instead of letting the outer
        // ScrollView steal them, otherwise the activity log cannot scroll.
        View.OnTouchListener keepScroll = (view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    view.getParent().requestDisallowInterceptTouchEvent(true);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.getParent().requestDisallowInterceptTouchEvent(false);
                    break;
                default:
                    break;
            }
            return false;
        };
        logScroll.setOnTouchListener(keepScroll);
        logText.setOnTouchListener(keepScroll);
        container.addView(logCard);

        // About / how it works
        LinearLayout aboutCard = card(16);
        aboutCard.addView(sectionLabel("HOW IT WORKS"));

        TextView aboutBody = new TextView(this);
        aboutBody.setText("FixWhatsApp restores the original date of WhatsApp photos that arrive without EXIF metadata.\n\n"
                + "1. Scans WhatsApp Images, Statuses, Animated Gifs and .Statuses folders for JPEG files.\n"
                + "2. Reads each file's EXIF header and flags photos missing DateTime, DateTimeOriginal or DateTimeDigitized.\n"
                + "3. Extracts the date and time from the WhatsApp filename.\n"
                + "4. Copies the photos to whatsapp_backup_exif/<timestamp> when backup is enabled.\n"
                + "5. Writes the EXIF date fields and syncs the file modification time to the same date.\n\n"
                + "Restore Backup lists snapshots in whatsapp_backup_exif and copies a chosen backup back to the original locations, including EXIF dates and file timestamps.\n\n"
                + "Files are changed in place, so All files access is required. Images whose names contain no valid date are skipped and reported in the log.");
        aboutBody.setTextColor(getColor(R.color.subtext1));
        aboutBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        aboutBody.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams aboutBodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aboutBodyLp.topMargin = dp(10);
        aboutCard.addView(aboutBody, aboutBodyLp);

        TextView supportedLabel = sectionLabel("SUPPORTED FILENAMES");
        LinearLayout.LayoutParams supportedLabelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        supportedLabelLp.topMargin = dp(14);
        aboutCard.addView(supportedLabel, supportedLabelLp);

        TextView patterns = new TextView(this);
        patterns.setText("IMG-YYYYMMDD-WA*.jpg\n"
                + "IMG-YYYYMMDD-WA*.jpeg\n"
                + "IMG_YYYYMMDD_HHMMSS_000.jpg\n"
                + "IMG_YYYYMMDD_HH_MM_SS.jpg\n"
                + "PTT-YYYYMMDD-WA*.jpg / .jpeg");
        patterns.setTextColor(colorText);
        patterns.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        patterns.setTypeface(Typeface.MONOSPACE);
        patterns.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams patternsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        patternsLp.topMargin = dp(8);
        aboutCard.addView(patterns, patternsLp);

        TextView aboutNote = new TextView(this);
        aboutNote.setText("Based on fix_whatsapp_date_create_and_modification.py · FixWhatsApp "
                + appVersion);
        aboutNote.setTextColor(colorOverlay0);
        aboutNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams aboutNoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aboutNoteLp.topMargin = dp(12);
        aboutCard.addView(aboutNote, aboutNoteLp);
        container.addView(aboutCard);

        // Footer
        TextView footer = new TextView(this);
        footer.setText("FixWhatsApp " + appVersion + " · Catppuccin Mocha Lavender\nCreated by Arif Nurrohim");
        footer.setTextColor(colorOverlay0);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = dp(22);
        container.addView(footer, footerLp);

        return root;
    }

    private TextView addStat(LinearLayout parent, String label, int valueColor) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams columnLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        parent.addView(column, columnLp);

        TextView value = new TextView(this);
        value.setText("—");
        value.setTextColor(valueColor);
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        value.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        value.setGravity(Gravity.CENTER_HORIZONTAL);
        column.addView(value);

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextColor(colorSubtext0);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        labelView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        labelView.setLetterSpacing(0.08f);
        labelView.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(3);
        column.addView(labelView, labelLp);
        return value;
    }

    private void applyButtonStyle(Button button, boolean primary, boolean enabled) {
        button.setEnabled(enabled);
        if (primary) {
            button.setBackground(rounded(enabled ? colorLavender : colorSurface1, 16));
            button.setTextColor(enabled ? colorCrust : colorOverlay0);
        } else {
            button.setBackground(roundedStroke(colorBase,
                    enabled ? colorLavender : colorSurface1, 16, 1.5f));
            button.setTextColor(enabled ? colorLavender : colorOverlay0);
        }
    }

    private void updateButtons() {
        boolean scanEnabled = !busy;
        boolean fixEnabled = !busy && lastScan != null && !lastScan.fixable.isEmpty();
        boolean restoreEnabled = !busy;
        applyButtonStyle(scanButton, true, scanEnabled);
        applyButtonStyle(fixButton, false, fixEnabled);
        applyButtonStyle(restoreButton, false, restoreEnabled);
        backupSwitch.setEnabled(!busy);
    }

    private void log(String message) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(() -> log(message));
            return;
        }
        boolean stickToBottom = true;
        View child = logScroll.getChildAt(0);
        if (child != null && logScroll.getHeight() > 0) {
            int maxScroll = Math.max(0, child.getHeight() - logScroll.getHeight());
            stickToBottom = logScroll.getScrollY() >= maxScroll - dp(28);
        }
        logLines.add(message);
        while (logLines.size() > MAX_LOG_LINES) {
            logLines.remove(0);
        }
        logText.setText(TextUtils.join("\n", logLines));
        if (stickToBottom) {
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void updatePermissionUi(boolean fromResume) {
        boolean granted = hasStorageAccess();
        permissionCard.setVisibility(granted ? View.GONE : View.VISIBLE);
        if (fromResume && granted && !lastAccessGranted) {
            log("Storage access granted.");
            if (!busy && (lastScan == null)) {
                statusText.setText("Storage access granted. Ready to scan.");
            }
        }
        lastAccessGranted = granted;
    }

    private void requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            log("Opening All files access settings...");
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception e) {
                Intent fallback = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                startActivity(fallback);
            }
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE
            }, REQ_STORAGE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE) {
            updatePermissionUi(true);
        }
    }

    private void startScan() {
        if (busy) {
            return;
        }
        if (!hasStorageAccess()) {
            updatePermissionUi(false);
            log("Storage access is required before scanning.");
            requestStorageAccess();
            return;
        }
        busy = true;
        updateButtons();
        log("");
        log("=== Scan started ===");
        progressBar.setIndeterminate(true);
        statusText.setText("Scanning WhatsApp images...");
        final long started = System.currentTimeMillis();

        executor.execute(() -> {
            WhatsAppFixer.ScanResult result = WhatsAppFixer.scan(
                    this::log,
                    (current, total, name) -> runOnUiThread(() -> {
                        if (busy && total > 0) {
                            progressBar.setIndeterminate(false);
                            progressBar.setMax(total);
                            progressBar.setProgress(current);
                            statusText.setText("Scanning " + current + " of " + total + " · " + name);
                        }
                    }));

            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                lastScan = result;
                busy = false;
                long elapsed = System.currentTimeMillis() - started;
                progressBar.setIndeterminate(false);

                if (result.basePath == null) {
                    pathText.setText("WhatsApp folder not found");
                    statTotal.setText("—");
                    statMissing.setText("—");
                    statFixable.setText("—");
                    statUnfixable.setText("—");
                    progressBar.setMax(100);
                    progressBar.setProgress(0);
                    statusText.setText("WhatsApp folder not found");
                    log("Check that WhatsApp is installed, media is downloaded, and storage access is granted.");
                } else {
                    pathText.setText(result.basePath.getAbsolutePath());
                    statTotal.setText(String.valueOf(result.allImages.size()));
                    statMissing.setText(String.valueOf(result.missingDate.size()));
                    statFixable.setText(String.valueOf(result.fixable.size()));
                    statUnfixable.setText(String.valueOf(result.unfixable.size()));
                    progressBar.setMax(100);
                    progressBar.setProgress(100);
                    if (result.missingDate.isEmpty()) {
                        statusText.setText("All images already have EXIF dates · "
                                + formatSeconds(elapsed));
                    } else {
                        statusText.setText("Scan complete in " + formatSeconds(elapsed)
                                + " · " + result.fixable.size() + " ready to fix");
                    }
                }
                updateButtons();
            });
        });
    }

    private void confirmFix() {
        if (busy || lastScan == null || lastScan.fixable.isEmpty()) {
            return;
        }
        final boolean doBackup = backupSwitch.isChecked();
        int count = lastScan.fixable.size();
        String backupLine = doBackup
                ? "Backup: enabled\n" + WhatsAppFixer.BACKUP_BASE.getAbsolutePath()
                : "Backup: disabled (not recommended)";
        new AlertDialog.Builder(this)
                .setTitle("Fix missing dates?")
                .setMessage("Update EXIF DateTime fields and file modification time for "
                        + count + " image" + (count == 1 ? "" : "s") + ".\n\n"
                        + backupLine)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Fix now", (dialog, which) -> startFix(doBackup))
                .show();
    }

    private void startFix(boolean doBackup) {
        if (busy || lastScan == null || lastScan.fixable.isEmpty()) {
            return;
        }
        if (!hasStorageAccess()) {
            updatePermissionUi(false);
            log("Storage access is required before fixing.");
            return;
        }
        busy = true;
        updateButtons();
        log("");
        log("=== Fix started ===");
        progressBar.setIndeterminate(false);
        progressBar.setMax(lastScan.fixable.size());
        progressBar.setProgress(0);
        statusText.setText(doBackup ? "Creating backup..." : "Fixing EXIF dates...");
        final WhatsAppFixer.ScanResult activeScan = lastScan;
        final long started = System.currentTimeMillis();

        executor.execute(() -> {
            WhatsAppFixer.FixResult result = WhatsAppFixer.fix(
                    activeScan, doBackup, this::log,
                    (current, total, name) -> runOnUiThread(() -> {
                        if (busy && total > 0) {
                            int display = Math.min(total, current + 1);
                            progressBar.setMax(total);
                            progressBar.setProgress(Math.min(total, current));
                            statusText.setText("Fixing " + display + " of " + total + " · " + name);
                        }
                    }));

            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                busy = false;
                long elapsed = System.currentTimeMillis() - started;
                progressBar.setIndeterminate(false);

                if (result.abortMessage != null) {
                    statusText.setText(result.abortMessage);
                    log("Aborted: " + result.abortMessage);
                    progressBar.setMax(100);
                    progressBar.setProgress(0);
                    updateButtons();
                    return;
                }

                int remainingMissing = result.errors + result.skipped;
                statMissing.setText(String.valueOf(remainingMissing));
                statFixable.setText("0");
                progressBar.setMax(100);
                progressBar.setProgress(100);
                statusText.setText("Fixed " + result.fixed
                        + " · Errors " + result.errors
                        + " · Skipped " + result.skipped
                        + " · " + formatSeconds(elapsed));
                log("=== Fix finished in " + formatSeconds(elapsed) + " ===");
                if (result.backupDir != null) {
                    log("Backup saved to: " + result.backupDir.getAbsolutePath());
                }
                activeScan.fixable.clear();
                activeScan.dates.clear();
                lastScan = activeScan;
                updateButtons();
            });
        });
    }

    private void startRestorePicker() {
        if (busy) {
            return;
        }
        if (!hasStorageAccess()) {
            updatePermissionUi(false);
            log("Storage access is required before restoring.");
            requestStorageAccess();
            return;
        }
        busy = true;
        updateButtons();
        progressBar.setIndeterminate(true);
        statusText.setText("Looking for backups...");
        executor.execute(() -> {
            List<WhatsAppFixer.BackupSnapshot> backups = WhatsAppFixer.listBackups();
            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                busy = false;
                progressBar.setIndeterminate(false);
                progressBar.setMax(100);
                progressBar.setProgress(0);
                updateButtons();
                if (backups.isEmpty()) {
                    statusText.setText("No backups found");
                    log("No backups found in " + WhatsAppFixer.BACKUP_BASE.getAbsolutePath());
                    return;
                }
                statusText.setText(backups.size() + " backup"
                        + (backups.size() == 1 ? "" : "s")
                        + " found. Choose one to restore.");
                String[] labels = new String[backups.size()];
                for (int i = 0; i < backups.size(); i++) {
                    WhatsAppFixer.BackupSnapshot snapshot = backups.get(i);
                    labels[i] = snapshot.name + "  ·  " + snapshot.fileCount + " file"
                            + (snapshot.fileCount == 1 ? "" : "s");
                }
                new AlertDialog.Builder(this)
                        .setTitle("Restore Backup")
                        .setItems(labels, (dialog, which) -> confirmRestore(backups.get(which)))
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        });
    }

    private void confirmRestore(WhatsAppFixer.BackupSnapshot snapshot) {
        if (busy) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Restore backup?")
                .setMessage("Restore " + snapshot.fileCount + " file"
                        + (snapshot.fileCount == 1 ? "" : "s") + " from " + snapshot.name + "?\n\n"
                        + "Existing images at the original locations will be overwritten with the backup copies, including EXIF dates and file modification times.\n\n"
                        + "Source: " + snapshot.directory.getAbsolutePath())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (dialog, which) -> startRestore(snapshot))
                .show();
    }

    private void startRestore(WhatsAppFixer.BackupSnapshot snapshot) {
        if (busy) {
            return;
        }
        if (!hasStorageAccess()) {
            updatePermissionUi(false);
            log("Storage access is required before restoring.");
            return;
        }
        busy = true;
        updateButtons();
        log("");
        log("=== Restore started ===");
        progressBar.setIndeterminate(false);
        progressBar.setMax(snapshot.fileCount);
        progressBar.setProgress(0);
        statusText.setText("Restoring backup " + snapshot.name + "...");
        final WhatsAppFixer.ScanResult activeScan = lastScan;
        final long started = System.currentTimeMillis();

        executor.execute(() -> {
            WhatsAppFixer.RestoreResult result = WhatsAppFixer.restore(
                    snapshot.directory, activeScan, this::log,
                    (current, total, name) -> runOnUiThread(() -> {
                        if (busy && total > 0) {
                            progressBar.setMax(total);
                            progressBar.setProgress(Math.min(total, current));
                            statusText.setText("Restoring " + Math.min(total, current + 1)
                                    + " of " + total + " · " + name);
                        }
                    }));

            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                busy = false;
                long elapsed = System.currentTimeMillis() - started;
                progressBar.setIndeterminate(false);
                if (result.abortMessage != null) {
                    statusText.setText(result.abortMessage);
                    log("Aborted: " + result.abortMessage);
                    progressBar.setMax(100);
                    progressBar.setProgress(0);
                    updateButtons();
                    return;
                }
                log("=== Restore finished in " + formatSeconds(elapsed) + " ===");
                progressBar.setMax(100);
                progressBar.setProgress(100);
                statusText.setText("Restored " + result.restored
                        + " · Errors " + result.errors
                        + " · Skipped " + result.skipped
                        + " · " + formatSeconds(elapsed));
                lastScan = null;
                statTotal.setText("—");
                statMissing.setText("—");
                statFixable.setText("—");
                statUnfixable.setText("—");
                pathText.setText("Not scanned yet");
                updateButtons();
            });
        });
    }

    private String formatSeconds(long millis) {
        return String.format(Locale.US, "%.2fs", millis / 1000.0);
    }
}
