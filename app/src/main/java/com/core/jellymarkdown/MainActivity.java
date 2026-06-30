package com.core.jellymarkdown;

import android.content.ClipData;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.textfield.TextInputEditText;
import com.core.jellymarkdown.model.TocItem;
import com.core.jellymarkdown.ui.TocBottomSheet;
import com.core.jellymarkdown.util.MarkdownRenderer;
import com.core.jellymarkdown.util.TocExtractor;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "JellyMarkDown";
    private static final String PREFS_NAME = "JellyMarkDownPrefs";
    private static final String KEY_RECENT_URI = "recent_file_uri";

    // Standard UI Theme Defaults according to color specification
    private static final String DEFAULT_LIGHT_BG = "#F5F5F3";
    private static final String DEFAULT_LIGHT_TEXT = "#202124";
    private static final String DEFAULT_DARK_BG = "#121212";
    private static final String DEFAULT_DARK_TEXT = "#E0E0E0";

    private Toolbar toolbar;
    private TextView tvFileName;
    private WebView webView;
    private LinearLayout layoutEmptyState;
    private Button btnOpenFileEmpty;

    // Edit Mode views
    private LinearLayout layoutEditMode;
    private TextInputEditText etMarkdownSource;

    // State properties
    private Uri currentUri;
    private String currentFileName = "No File Open";
    private String currentMarkdown = "";
    private String originalEditMarkdown = "";
    private boolean isEditMode = false;
    private boolean isSaving = false;
    private String pendingSaveAsContent = "";
    
    // Task Generation ID to protect against slow background race conditions
    private int currentGenerationId = 0;

    // State persistence for scrolling sync
    private String lastAnchorId = "";
    private double lastScrollRatio = 0.0;

    private ActivityResultLauncher<String[]> openDocumentLauncher;
    private ActivityResultLauncher<Intent> saveAsLauncher;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final MarkdownRenderer markdownRenderer = new MarkdownRenderer();
    
    private List<TocItem> currentTocItems = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply native activity theme programmatically before onCreate
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString("theme_mode", "light");
        boolean isDark = "dark".equals(mode);
        setTheme(isDark ? R.style.Theme_JellyMarkDown_Dark : R.style.Theme_JellyMarkDown_Light);

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Handle window insets (System Bars + Display Cutout / Notch safe padding) for Edge-to-Edge display
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets safeInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom);
            return insets;
        });

        // Initialize views
        toolbar = findViewById(R.id.toolbar);
        tvFileName = findViewById(R.id.tv_file_name);
        webView = findViewById(R.id.web_view);
        layoutEmptyState = findViewById(R.id.layout_empty_state);
        btnOpenFileEmpty = findViewById(R.id.btn_open_file_empty);
        layoutEditMode = findViewById(R.id.layout_edit_mode);
        etMarkdownSource = findViewById(R.id.et_markdown_source);

        // Setup Toolbar without title, and with navigation back arrow
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        toolbar.setTitle("");
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        // Setup WebView settings and safety properties
        setupWebView();

        // Setup SAF open document contract
        openDocumentLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    handleSelectedUri(uri);
                } else {
                    showToast("File selection cancelled.");
                }
            }
        );

        // Setup SAF save as contract
        saveAsLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri newUri = result.getData().getData();
                    if (newUri != null) {
                        handleSaveAsUri(newUri, pendingSaveAsContent);
                    }
                } else {
                    showToast("Save As cancelled.");
                }
            }
        );

        // Setup listeners
        btnOpenFileEmpty.setOnClickListener(v -> handleOpenFile());

        // Back press handling for edit mode exit warning
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isEditMode) {
                    handleCancelEdit();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });

        // Restore state or load recent file
        if (savedInstanceState != null) {
            restoreInstanceState(savedInstanceState);
        } else {
            Intent intent = getIntent();
            if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
                handleIntent(intent);
            } else {
                restoreRecentFile();
            }
        }
    }

    private void setupWebView() {
        webView.setBackgroundColor(Color.TRANSPARENT);

        WebSettings webSettings = webView.getSettings();
        webSettings.setJavaScriptEnabled(true);

        // Security configurations
        webSettings.setAllowFileAccess(false);
        webSettings.setAllowContentAccess(false);
        webSettings.setAllowFileAccessFromFileURLs(false);
        webSettings.setAllowUniversalAccessFromFileURLs(false);
        webSettings.setDomStorageEnabled(false);
        webSettings.setDatabaseEnabled(false);

        // Pinch-to-zoom configurations
        webSettings.setSupportZoom(true);
        webSettings.setBuiltInZoomControls(true);
        webSettings.setDisplayZoomControls(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (url != null) {
                    String scheme = url.getScheme();
                    if ("http".equals(scheme) || "https".equals(scheme) || "mailto".equals(scheme) || "tel".equals(scheme)) {
                        try {
                            Intent intent = new Intent(Intent.ACTION_VIEW, url);
                            startActivity(intent);
                        } catch (Exception e) {
                            showToast("No app available to open this link.");
                        }
                        return true;
                    }
                }
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                restoreWebViewScrollPosition();
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem openItem = menu.findItem(R.id.action_open);
        MenuItem tocItem = menu.findItem(R.id.action_toc);
        MenuItem editItem = menu.findItem(R.id.action_edit);
        MenuItem shareItem = menu.findItem(R.id.action_share);
        MenuItem settingsItem = menu.findItem(R.id.action_settings);
        
        MenuItem saveItem = menu.findItem(R.id.action_save);
        MenuItem cancelItem = menu.findItem(R.id.action_cancel);

        if (isEditMode) {
            if (openItem != null) openItem.setVisible(false);
            if (tocItem != null) tocItem.setVisible(false);
            if (editItem != null) editItem.setVisible(false);
            if (shareItem != null) shareItem.setVisible(false);
            if (settingsItem != null) settingsItem.setVisible(false);
            
            if (saveItem != null) {
                saveItem.setVisible(true);
                saveItem.setEnabled(!isSaving);
            }
            if (cancelItem != null) {
                cancelItem.setVisible(true);
                cancelItem.setEnabled(!isSaving);
            }
        } else {
            if (openItem != null) openItem.setVisible(true);
            if (tocItem != null) {
                tocItem.setVisible(true);
                tocItem.setEnabled(webView.getVisibility() == View.VISIBLE);
            }
            if (editItem != null) {
                editItem.setVisible(true);
                editItem.setEnabled(currentUri != null);
            }
            if (shareItem != null) {
                shareItem.setVisible(true);
                shareItem.setEnabled(currentUri != null && webView.getVisibility() == View.VISIBLE);
            }
            if (settingsItem != null) {
                settingsItem.setVisible(true);
            }
            
            if (saveItem != null) saveItem.setVisible(false);
            if (cancelItem != null) cancelItem.setVisible(false);
        }

        // Tint options menu icons and text items
        tintMenuIcons(menu);

        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_open) {
            handleOpenFile();
            return true;
        } else if (id == R.id.action_toc) {
            showTocBottomSheet();
            return true;
        } else if (id == R.id.action_edit) {
            enterEditMode();
            return true;
        } else if (id == R.id.action_save) {
            handleSaveEdit();
            return true;
        } else if (id == R.id.action_cancel) {
            handleCancelEdit();
            return true;
        } else if (id == R.id.action_share) {
            handleShareFile();
            return true;
        } else if (id == R.id.action_settings) {
            showSettingsDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void handleOpenFile() {
        try {
            openDocumentLauncher.launch(new String[]{
                "text/markdown",
                "text/x-markdown"
            });
        } catch (Exception e) {
            showToast("Cannot open file picker: " + e.getMessage());
        }
    }

    private void handleSelectedUri(Uri uri) {
        try {
            final int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            getContentResolver().takePersistableUriPermission(uri, takeFlags);
        } catch (SecurityException e) {
            try {
                final int readFlag = Intent.FLAG_GRANT_READ_URI_PERMISSION;
                getContentResolver().takePersistableUriPermission(uri, readFlag);
            } catch (SecurityException se) {
                // Ignore
            }
        }

        saveRecentUri(uri);
        readUriInBackground(uri);
    }

    private void restoreRecentFile() {
        Uri recentUri = getRecentUri();
        if (recentUri != null) {
            readUriInBackground(recentUri);
        } else {
            resetToEmptyState();
        }
    }

    private void readUriInBackground(Uri uri) {
        tvFileName.setText("Loading file...");
        final int targetGenId = ++currentGenerationId;
        
        executorService.execute(() -> {
            try {
                String fileName = getFileName(uri);
                if (!isSupportedFile(uri, fileName)) {
                    throw new IllegalArgumentException("Unsupported file format. (.md, .markdown supported)");
                }

                String content = readFileContent(uri);

                List<TocItem> toc = TocExtractor.extract(content);
                
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                String mode = prefs.getString("theme_mode", "light");
                boolean isDark = "dark".equals(mode);
                String bg = prefs.getString(isDark ? "dark_bg" : "light_bg", isDark ? DEFAULT_DARK_BG : DEFAULT_LIGHT_BG);
                String textColor = prefs.getString(isDark ? "dark_text" : "light_text", isDark ? DEFAULT_DARK_TEXT : DEFAULT_LIGHT_TEXT);
                
                String html = markdownRenderer.render(content, isDark, bg, textColor);

                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return; // Dismiss old tasks
                    
                    currentUri = uri;
                    currentFileName = fileName;
                    currentMarkdown = content;
                    currentTocItems = toc;
                    
                    // Reset scroll/edit persistence states for new files
                    lastAnchorId = "";
                    lastScrollRatio = 0.0;
                    
                    invalidateOptionsMenu();

                    webView.setVisibility(View.VISIBLE);
                    layoutEmptyState.setVisibility(View.GONE);
                    layoutEditMode.setVisibility(View.GONE);
                    tvFileName.setText(fileName);
                    
                    updateAppColors(isDark);
                    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                });

            } catch (SecurityException se) {
                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    showToast("Permission denied or expired.");
                    resetToEmptyState();
                });
            } catch (FileNotFoundException fe) {
                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    showToast("File not found. (Deleted or moved)");
                    resetToEmptyState();
                });
            } catch (IllegalArgumentException ie) {
                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    showToast(ie.getMessage());
                    resetToEmptyState();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    showToast("Failed to read file: " + e.getMessage());
                    resetToEmptyState();
                });
            }
        });
    }

    private String readFileContent(Uri uri) throws IOException {
        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException("Cannot open file stream.");
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            StringBuilder stringBuilder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                stringBuilder.append(line).append("\n");
            }
            return stringBuilder.toString();
        }
    }

    private void writeFileContent(Uri uri, String content) throws IOException {
        try (OutputStream os = getContentResolver().openOutputStream(uri, "wt")) {
            if (os == null) {
                throw new IOException("Cannot create output stream.");
            }
            os.write(content.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }
    }

    private String getFileName(Uri uri) {
        String result = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex);
                    }
                }
            } catch (Exception e) {
                // Ignore
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }

    private boolean isValidExtension(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase();
        return lower.endsWith(".md") || lower.endsWith(".markdown");
    }

    private boolean isSupportedFile(Uri uri, String fileName) {
        if (isValidExtension(fileName)) {
            return true;
        }
        String mimeType = getContentResolver().getType(uri);
        return "text/markdown".equals(mimeType) || "text/x-markdown".equals(mimeType);
    }

    private boolean isNightModeActive() {
        int nightModeFlags = getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private void showTocBottomSheet() {
        TocBottomSheet bottomSheet = new TocBottomSheet(currentTocItems, anchorId -> {
            webView.evaluateJavascript("document.getElementById('" + anchorId + "').scrollIntoView();", null);
        });
        bottomSheet.show(getSupportFragmentManager(), "toc_bottom_sheet");
    }

    // --- Edit Mode Logic ---

    private void enterEditMode() {
        if (currentUri == null) return;

        // Query current visible heading and scroll ratio from WebView layout in viewport
        String jsCode = "(function() {\n" +
            "    var headings = document.querySelectorAll('h1, h2, h3, h4, h5, h6');\n" +
            "    var bestId = null;\n" +
            "    var bestDiff = -Infinity;\n" +
            "    var fallbackId = null;\n" +
            "    var fallbackDiff = Infinity;\n" +
            "    for (var i = 0; i < headings.length; i++) {\n" +
            "        var h = headings[i];\n" +
            "        if (h.id) {\n" +
            "            var rect = h.getBoundingClientRect();\n" +
            "            if (rect.top <= 30) {\n" +
            "                if (rect.top > bestDiff) {\n" +
            "                    bestDiff = rect.top;\n" +
            "                    bestId = h.id;\n" +
            "                }\n" +
            "            } else {\n" +
            "                if (rect.top < fallbackDiff) {\n" +
            "                    fallbackDiff = rect.top;\n" +
            "                    fallbackId = h.id;\n" +
            "                }\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "    var scrollY = window.pageYOffset || document.documentElement.scrollTop;\n" +
            "    var maxScrollY = (document.documentElement.scrollHeight || document.body.scrollHeight) - window.innerHeight;\n" +
            "    var ratio = maxScrollY > 0 ? (scrollY / maxScrollY) : 0;\n" +
            "    return JSON.stringify({\n" +
            "        anchorId: bestId || fallbackId || '',\n" +
            "        ratio: ratio\n" +
            "    });\n" +
            "})()";

        webView.evaluateJavascript(jsCode, value -> {
            String anchorId = "";
            double ratio = 0.0;
            try {
                if (value != null && !value.equals("null")) {
                    String unescaped = value;
                    if (value.startsWith("\"") && value.endsWith("\"")) {
                        unescaped = value.substring(1, value.length() - 1)
                                         .replace("\\\"", "\"")
                                         .replace("\\\\", "\\");
                    }
                    org.json.JSONObject obj = new org.json.JSONObject(unescaped);
                    anchorId = obj.optString("anchorId", "");
                    ratio = obj.optDouble("ratio", 0.0);
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to parse JS result", e);
            }

            // Save reading position state
            lastAnchorId = anchorId;
            lastScrollRatio = ratio;

            enterEditModeWithPosition(anchorId, ratio);
        });
    }

    private void enterEditModeWithPosition(String anchorId, double ratio) {
        isEditMode = true;
        originalEditMarkdown = currentMarkdown;

        webView.setVisibility(View.GONE);
        layoutEmptyState.setVisibility(View.GONE);
        layoutEditMode.setVisibility(View.VISIBLE);

        etMarkdownSource.setText(currentMarkdown);
        invalidateOptionsMenu();

        // Calculate offset mapping
        int offset = 0;
        boolean foundHeading = false;

        if (anchorId != null && !anchorId.isEmpty()) {
            for (TocItem item : currentTocItems) {
                if (anchorId.equals(item.getAnchorId())) {
                    offset = item.getSourceStartOffset();
                    foundHeading = true;
                    break;
                }
            }
        }

        if (!foundHeading) {
            // Fallback 1: scroll ratio based estimate
            int rawOffset = (int) (currentMarkdown.length() * ratio);
            if (rawOffset < 0) rawOffset = 0;
            if (rawOffset > currentMarkdown.length()) rawOffset = currentMarkdown.length();

            // Align rawOffset backward to the nearest line start
            int aligned = rawOffset;
            while (aligned > 0 && currentMarkdown.charAt(aligned - 1) != '\n') {
                aligned--;
            }
            offset = aligned;
        }

        final int targetOffset = offset;

        // Force hide keyboard before requestFocus to comply with no automatic keyboard popup UX
        hideKeyboard();

        etMarkdownSource.post(() -> {
            etMarkdownSource.requestFocus();
            etMarkdownSource.setSelection(targetOffset);

            android.text.Layout layout = etMarkdownSource.getLayout();
            if (layout != null) {
                int line = layout.getLineForOffset(targetOffset);
                int lineTop = layout.getLineTop(line);
                int scrollY = Math.max(0, lineTop - 150); // 150px top offset buffer
                etMarkdownSource.scrollTo(0, scrollY);
            }
        });
    }

    private void handleCancelEdit() {
        String currentText = etMarkdownSource.getText() != null ? etMarkdownSource.getText().toString() : "";
        boolean isChanged = !currentText.equals(originalEditMarkdown);

        if (isChanged) {
            new AlertDialog.Builder(this)
                .setTitle("Discard Changes")
                .setMessage("You have unsaved changes. Discard and exit?")
                .setPositiveButton("Yes (Discard)", (dialog, which) -> exitEditMode(false, false))
                .setNegativeButton("No (Keep Editing)", null)
                .show();
        } else {
            exitEditMode(false, false);
        }
    }

    private void exitEditMode(boolean refreshUI, boolean isSavingFlow) {
        isEditMode = false;
        hideKeyboard();

        layoutEditMode.setVisibility(View.GONE);
        if (currentUri != null) {
            webView.setVisibility(View.VISIBLE);
            tvFileName.setText(currentFileName);
            
            if (refreshUI) {
                readUriInBackground(currentUri);
            } else if (!isSavingFlow) {
                // Restore scroll position synchronously on Cancel
                restoreWebViewScrollPosition();
            }
        } else {
            resetToEmptyState();
        }

        invalidateOptionsMenu();
    }

    private void handleSaveEdit() {
        if (isSaving || currentUri == null) return;

        // Capture current editor cursor and scroll ratio to sync back to WebView
        int cursorOffset = etMarkdownSource.getSelectionStart();
        String closestAnchor = "";
        int bestDist = Integer.MAX_VALUE;
        for (TocItem item : currentTocItems) {
            int dist = Math.abs(item.getSourceStartOffset() - cursorOffset);
            if (dist < bestDist) {
                bestDist = dist;
                closestAnchor = item.getAnchorId();
            }
        }
        lastAnchorId = closestAnchor;
        
        int editScrollY = etMarkdownSource.getScrollY();
        int layoutHeight = etMarkdownSource.getLayout() != null ? etMarkdownSource.getLayout().getHeight() : 0;
        int viewHeight = etMarkdownSource.getHeight();
        int maxScroll = layoutHeight - viewHeight;
        lastScrollRatio = maxScroll > 0 ? ((double) editScrollY / maxScroll) : 0.0;

        String editedText = etMarkdownSource.getText() != null ? etMarkdownSource.getText().toString() : "";
        isSaving = true;
        invalidateOptionsMenu();
        tvFileName.setText("Saving...");
        final int targetGenId = ++currentGenerationId;

        executorService.execute(() -> {
            try {
                writeFileContent(currentUri, editedText);

                List<TocItem> toc = TocExtractor.extract(editedText);
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                String mode = prefs.getString("theme_mode", "light");
                boolean isDark = "dark".equals(mode);
                String bg = prefs.getString(isDark ? "dark_bg" : "light_bg", isDark ? DEFAULT_DARK_BG : DEFAULT_LIGHT_BG);
                String textColor = prefs.getString(isDark ? "dark_text" : "light_text", isDark ? DEFAULT_DARK_TEXT : DEFAULT_LIGHT_TEXT);
                
                String html = markdownRenderer.render(editedText, isDark, bg, textColor);

                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    
                    isSaving = false;
                    currentMarkdown = editedText;
                    currentTocItems = toc;
                    
                    invalidateOptionsMenu();

                    webView.setVisibility(View.VISIBLE);
                    layoutEmptyState.setVisibility(View.GONE);
                    layoutEditMode.setVisibility(View.GONE);
                    
                    tvFileName.setText(currentFileName);
                    
                    // On PageFinished, scroll position will be restored via restoreWebViewScrollPosition() callback
                    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);

                    showToast("Saved.");
                    exitEditMode(false, true);
                });

            } catch (Exception e) {
                Log.e(TAG, "Save error occurred", e);
                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    isSaving = false;
                    invalidateOptionsMenu();
                    tvFileName.setText(currentFileName);
                    showSaveFailureDialog(editedText, e);
                });
            }
        });
    }

    private void showSaveFailureDialog(String editedText, Exception e) {
        String errMsg = "Write permission denied or I/O error";
        if (e instanceof FileNotFoundException) {
            errMsg = "Original file not found.";
        } else if (e instanceof SecurityException) {
            errMsg = "Write permission expired or file is restricted.";
        }

        new AlertDialog.Builder(this)
            .setTitle("Save Failed")
            .setMessage("Could not overwrite original file. Save as a new file?\n(Reason: " + errMsg + ")")
            .setPositiveButton("Save As", (dialog, which) -> launchSaveAs(editedText))
            .setNeutralButton("Retry", (dialog, which) -> handleSaveEdit())
            .setNegativeButton("Keep Editing", null)
            .show();
    }

    private void launchSaveAs(String content) {
        pendingSaveAsContent = content;
        
        // Capture position before launching save picker
        int cursorOffset = etMarkdownSource.getSelectionStart();
        String closestAnchor = "";
        int bestDist = Integer.MAX_VALUE;
        for (TocItem item : currentTocItems) {
            int dist = Math.abs(item.getSourceStartOffset() - cursorOffset);
            if (dist < bestDist) {
                bestDist = dist;
                closestAnchor = item.getAnchorId();
            }
        }
        lastAnchorId = closestAnchor;
        
        int editScrollY = etMarkdownSource.getScrollY();
        int layoutHeight = etMarkdownSource.getLayout() != null ? etMarkdownSource.getLayout().getHeight() : 0;
        int viewHeight = etMarkdownSource.getHeight();
        int maxScroll = layoutHeight - viewHeight;
        lastScrollRatio = maxScroll > 0 ? ((double) editScrollY / maxScroll) : 0.0;
        
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/markdown");

        String name = currentFileName;
        if (name == null || name.isEmpty() || "No File Open".equals(name)) {
            name = "document.md";
        } else if (!name.toLowerCase().endsWith(".md") && !name.toLowerCase().endsWith(".markdown")) {
            name += ".md";
        }
        intent.putExtra(Intent.EXTRA_TITLE, name);

        try {
            saveAsLauncher.launch(intent);
        } catch (Exception e) {
            try {
                intent.setType("text/plain");
                saveAsLauncher.launch(intent);
            } catch (Exception ex) {
                showToast("Cannot open save dialog: " + ex.getMessage());
            }
        }
    }

    private void handleSaveAsUri(Uri newUri, String content) {
        try {
            final int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            getContentResolver().takePersistableUriPermission(newUri, takeFlags);
        } catch (SecurityException e) {
            // Ignore
        }

        tvFileName.setText("Saving new file...");
        final int targetGenId = ++currentGenerationId;
        
        executorService.execute(() -> {
            try {
                writeFileContent(newUri, content);

                String newFileName = getFileName(newUri);
                List<TocItem> toc = TocExtractor.extract(content);
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                String mode = prefs.getString("theme_mode", "light");
                boolean isDark = "dark".equals(mode);
                String bg = prefs.getString(isDark ? "dark_bg" : "light_bg", isDark ? DEFAULT_DARK_BG : DEFAULT_LIGHT_BG);
                String textColor = prefs.getString(isDark ? "dark_text" : "light_text", isDark ? DEFAULT_DARK_TEXT : DEFAULT_LIGHT_TEXT);
                
                String html = markdownRenderer.render(content, isDark, bg, textColor);

                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    
                    currentUri = newUri;
                    currentFileName = newFileName;
                    currentMarkdown = content;
                    currentTocItems = toc;

                    saveRecentUri(newUri);
                    
                    // Reset scroll states for the new saved file
                    lastAnchorId = "";
                    lastScrollRatio = 0.0;
                    
                    invalidateOptionsMenu();

                    webView.setVisibility(View.VISIBLE);
                    layoutEmptyState.setVisibility(View.GONE);
                    layoutEditMode.setVisibility(View.GONE);
                    
                    tvFileName.setText(newFileName);
                    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);

                    showToast("Saved as a new file.");
                    exitEditMode(false, true);
                });

            } catch (Exception e) {
                Log.e(TAG, "Save new file failed", e);
                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    showToast("Failed to save new file: " + e.getMessage());
                });
            }
        });
    }

    // --- File Sharing ---

    private void handleShareFile() {
        if (currentUri == null) {
            showToast("No file to share.");
            return;
        }
        try {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/markdown");
            shareIntent.putExtra(Intent.EXTRA_STREAM, currentUri);
            shareIntent.setClipData(ClipData.newRawUri("Markdown File", currentUri));
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            Intent chooser = Intent.createChooser(shareIntent, "Share Markdown File");
            if (shareIntent.resolveActivity(getPackageManager()) != null) {
                startActivity(chooser);
            } else {
                shareIntent.setType("text/plain");
                Intent fallbackChooser = Intent.createChooser(shareIntent, "Share Markdown File");
                startActivity(fallbackChooser);
            }
        } catch (Exception e) {
            showToast("Failed to share file: " + e.getMessage());
        }
    }

    // --- Custom Theme Settings Dialog ---

    private void showSettingsDialog() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null);
        RadioGroup rgMode = dialogView.findViewById(R.id.rg_theme_mode);
        RadioButton rbLight = dialogView.findViewById(R.id.rb_mode_light);
        RadioButton rbDark = dialogView.findViewById(R.id.rb_mode_dark);
        EditText etBg = dialogView.findViewById(R.id.et_bg_color);
        EditText etText = dialogView.findViewById(R.id.et_text_color);

        final String[] lightColors = { prefs.getString("light_bg", DEFAULT_LIGHT_BG), prefs.getString("light_text", DEFAULT_LIGHT_TEXT) };
        final String[] darkColors = { prefs.getString("dark_bg", DEFAULT_DARK_BG), prefs.getString("dark_text", DEFAULT_DARK_TEXT) };
        final String savedMode = prefs.getString("theme_mode", "light");

        boolean initDark = "dark".equals(savedMode);
        if (initDark) {
            rbDark.setChecked(true);
            etBg.setText(darkColors[0]);
            etText.setText(darkColors[1]);
        } else {
            rbLight.setChecked(true);
            etBg.setText(lightColors[0]);
            etText.setText(lightColors[1]);
        }

        updatePreview(dialogView, initDark);

        rgMode.setOnCheckedChangeListener((group, checkedId) -> {
            boolean isDark = (checkedId == R.id.rb_mode_dark);
            
            String bgInput = etBg.getText().toString().trim();
            String textInput = etText.getText().toString().trim();
            if (isDark) {
                if (isValidHex(bgInput)) lightColors[0] = bgInput;
                if (isValidHex(textInput)) lightColors[1] = textInput;
                
                etBg.setText(darkColors[0]);
                etText.setText(darkColors[1]);
            } else {
                if (isValidHex(bgInput)) darkColors[0] = bgInput;
                if (isValidHex(textInput)) darkColors[1] = textInput;
                
                etBg.setText(lightColors[0]);
                etText.setText(lightColors[1]);
            }
            updatePreview(dialogView, isDark);
        });

        TextWatcher colorWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updatePreview(dialogView, rbDark.isChecked());
            }
        };
        etBg.addTextChangedListener(colorWatcher);
        etText.addTextChangedListener(colorWatcher);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("Apply", null)
            .setNeutralButton("Restore Defaults", null)
            .setNegativeButton("Cancel", null)
            .create();

        dialog.setOnShowListener(d -> {
            Button posBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            posBtn.setOnClickListener(v -> {
                String bgHex = etBg.getText().toString().trim();
                String textHex = etText.getText().toString().trim();
                
                if (!isValidHex(bgHex) || !isValidHex(textHex)) {
                    showToast("Please enter a valid HEX color code (#RRGGBB).");
                    return;
                }

                boolean isDark = rbDark.isChecked();
                if (isDark) {
                    darkColors[0] = bgHex;
                    darkColors[1] = textHex;
                } else {
                    lightColors[0] = bgHex;
                    lightColors[1] = textHex;
                }

                boolean modeChanged = !savedMode.equals(isDark ? "dark" : "light");

                prefs.edit()
                    .putString("theme_mode", isDark ? "dark" : "light")
                    .putString("light_bg", lightColors[0])
                    .putString("light_text", lightColors[1])
                    .putString("dark_bg", darkColors[0])
                    .putString("dark_text", darkColors[1])
                    .apply();

                dialog.dismiss();
                
                if (modeChanged) {
                    recreate();
                } else {
                    applySavedTheme();
                }
            });

            Button neutralBtn = dialog.getButton(DialogInterface.BUTTON_NEUTRAL);
            neutralBtn.setOnClickListener(v -> {
                if (rbDark.isChecked()) {
                    etBg.setText(DEFAULT_DARK_BG);
                    etText.setText(DEFAULT_DARK_TEXT);
                } else {
                    etBg.setText(DEFAULT_LIGHT_BG);
                    etText.setText(DEFAULT_LIGHT_TEXT);
                }
                showToast("Restored to default colors.");
            });
        });

        dialog.show();
    }

    private void updatePreview(View dialogView, boolean isDark) {
        EditText etBg = dialogView.findViewById(R.id.et_bg_color);
        EditText etText = dialogView.findViewById(R.id.et_text_color);
        View layoutPreview = dialogView.findViewById(R.id.layout_preview_container);
        TextView tvPreviewText = dialogView.findViewById(R.id.tv_preview_text);
        TextView tvContrastWarning = dialogView.findViewById(R.id.tv_contrast_warning);

        String bgStr = etBg.getText().toString().trim();
        String textStr = etText.getText().toString().trim();

        int defaultBg = isDark ? Color.parseColor(DEFAULT_DARK_BG) : Color.parseColor(DEFAULT_LIGHT_BG);
        int defaultText = isDark ? Color.parseColor(DEFAULT_DARK_TEXT) : Color.parseColor(DEFAULT_LIGHT_TEXT);

        int bgColor = safeParseColor(bgStr, defaultBg);
        int textColor = safeParseColor(textStr, defaultText);

        layoutPreview.setBackgroundColor(bgColor);
        tvPreviewText.setTextColor(textColor);

        if (isValidHex(bgStr) && isValidHex(textStr)) {
            double ratio = getContrastRatio(bgColor, textColor);
            if (ratio < 3.0) {
                tvContrastWarning.setVisibility(View.VISIBLE);
            } else {
                tvContrastWarning.setVisibility(View.GONE);
            }
        } else {
            tvContrastWarning.setVisibility(View.GONE);
        }
    }

    private boolean isValidHex(String hex) {
        if (hex == null) return false;
        return hex.matches("^#[0-9A-Fa-f]{6}$");
    }

    private int safeParseColor(String hex, int fallback) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }

    private double getLuminance(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        
        r = (r <= 0.03928) ? r / 12.92 : Math.pow((r + 0.055) / 1.055, 2.4);
        g = (g <= 0.03928) ? g / 12.92 : Math.pow((g + 0.055) / 1.055, 2.4);
        b = (b <= 0.03928) ? b / 12.92 : Math.pow((b + 0.055) / 1.055, 2.4);
        
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private double getContrastRatio(int c1, int c2) {
        double l1 = getLuminance(c1);
        double l2 = getLuminance(c2);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private void applySavedTheme() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString("theme_mode", "light");
        boolean isDark = "dark".equals(mode);
        String bg = prefs.getString(isDark ? "dark_bg" : "light_bg", isDark ? DEFAULT_DARK_BG : DEFAULT_LIGHT_BG);
        String textColor = prefs.getString(isDark ? "dark_text" : "light_text", isDark ? DEFAULT_DARK_TEXT : DEFAULT_LIGHT_TEXT);

        updateAppColors(isDark);

        if (currentUri != null && !currentMarkdown.isEmpty()) {
            tvFileName.setText("Applying theme...");
            final int targetGenId = ++currentGenerationId;

            executorService.execute(() -> {
                String html = markdownRenderer.render(currentMarkdown, isDark, bg, textColor);
                mainHandler.post(() -> {
                    if (targetGenId != currentGenerationId) return;
                    tvFileName.setText(currentFileName);
                    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                });
            });
        }
    }

    private void updateAppColors(boolean isDark) {
        try {
            // Colors determined purely by active theme mode, independent of user-custom document colors
            int appBg = Color.parseColor(isDark ? "#121212" : "#F5F5F3");
            int toolbarBg = Color.parseColor(isDark ? "#1A1A1A" : "#ECECEA");
            int toolbarText = Color.parseColor(isDark ? "#E8EAED" : "#202124");
            
            // Editor Colors
            int editorBg = Color.parseColor(isDark ? "#181818" : "#FAFAF8");
            int editorText = Color.parseColor(isDark ? "#E0E0E0" : "#202124");
            int editorHint = Color.parseColor(isDark ? "#B0B3B8" : "#5F6368");

            findViewById(R.id.main).setBackgroundColor(appBg);
            tvFileName.setBackgroundColor(toolbarBg);
            tvFileName.setTextColor(toolbarText);

            // Apply style to toolbar
            toolbar.setBackgroundColor(toolbarBg);
            
            // Apply styles to editor
            layoutEditMode.setBackgroundColor(editorBg);
            etMarkdownSource.setTextColor(editorText);
            etMarkdownSource.setHintTextColor(editorHint);

            // Set system status bar and navigation bar colors
            Window window = getWindow();
            if (window != null) {
                window.setStatusBarColor(toolbarBg);
                window.setNavigationBarColor(appBg);
                
                WindowInsetsControllerCompat controller = 
                    new WindowInsetsControllerCompat(window, window.getDecorView());
                controller.setAppearanceLightStatusBars(!isDark);
                controller.setAppearanceLightNavigationBars(!isDark);
            }
            
            // Invalidate options menu to trigger tintMenuIcons with updated colors
            invalidateOptionsMenu();
        } catch (Exception e) {
            // Ignore Color Parsing errors
        }
    }

    private void tintMenuIcons(Menu menu) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString("theme_mode", "light");
        boolean isDark = "dark".equals(mode);
        
        // Use specification-mandated toolbar icon color
        String textHex = isDark ? "#E8EAED" : "#202124";
        try {
            int color = Color.parseColor(textHex);
            
            // Tint navigation icon (Back Button)
            if (toolbar.getNavigationIcon() != null) {
                toolbar.getNavigationIcon().mutate().setTint(color);
            }
            
            // Tint overflow menu icon (Three dots) with post to guarantee it is non-null
            toolbar.post(() -> {
                if (toolbar.getOverflowIcon() != null) {
                    toolbar.getOverflowIcon().mutate().setTint(color);
                }
            });

            for (int i = 0; i < menu.size(); i++) {
                MenuItem item = menu.getItem(i);
                
                // 1. Tint standard vector icons using standard platform tint list
                if (item.getIcon() != null) {
                    item.setIconTintList(android.content.res.ColorStateList.valueOf(color));
                }
                
                // 2. Tint text-only action items (such as "저장", "취소" buttons)
                CharSequence title = item.getTitle();
                if (title != null) {
                    SpannableString spannable = new SpannableString(title.toString());
                    spannable.setSpan(new ForegroundColorSpan(color), 0, spannable.length(), 0);
                    item.setTitle(spannable);
                }
            }
        } catch (Exception e) {
            // Ignore
        }
    }

    private void restoreWebViewScrollPosition() {
        if (lastAnchorId != null && !lastAnchorId.isEmpty()) {
            String js = "(function() {\n" +
                "    var el = document.getElementById('" + lastAnchorId + "');\n" +
                "    if (el) {\n" +
                "        el.scrollIntoView();\n" +
                "        return 'anchor';\n" +
                "    } else {\n" +
                "        var maxScroll = (document.documentElement.scrollHeight || document.body.scrollHeight) - window.innerHeight;\n" +
                "        if (maxScroll > 0) {\n" +
                "            window.scrollTo(0, maxScroll * " + lastScrollRatio + ");\n" +
                "            return 'ratio';\n" +
                "        }\n" +
                "    }\n" +
                "    return 'none';\n" +
                "})()";
            webView.evaluateJavascript(js, null);
        } else if (lastScrollRatio > 0.0) {
            String js = "(function() {\n" +
                "    var maxScroll = (document.documentElement.scrollHeight || document.body.scrollHeight) - window.innerHeight;\n" +
                "    if (maxScroll > 0) {\n" +
                "        window.scrollTo(0, maxScroll * " + lastScrollRatio + ");\n" +
                "    }\n" +
                "})()";
            webView.evaluateJavascript(js, null);
        }
        
        // Reset scroll restoration states to prevent duplicate trigger during normal page updates
        lastAnchorId = "";
        lastScrollRatio = 0.0;
    }

    // --- State Persistence ---

    private void restoreInstanceState(Bundle savedInstanceState) {
        isEditMode = savedInstanceState.getBoolean("is_edit_mode", false);
        originalEditMarkdown = savedInstanceState.getString("original_edit_markdown", "");
        currentFileName = savedInstanceState.getString("current_file_name", "No File Open");
        currentMarkdown = savedInstanceState.getString("current_markdown", "");
        String uriStr = savedInstanceState.getString("current_uri");
        if (uriStr != null) {
            currentUri = Uri.parse(uriStr);
        }

        lastAnchorId = savedInstanceState.getString("last_anchor_id", "");
        lastScrollRatio = savedInstanceState.getDouble("last_scroll_ratio", 0.0);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString("theme_mode", "light");
        boolean isDark = "dark".equals(mode);
        updateAppColors(isDark);

        if (currentUri != null) {
            tvFileName.setText(currentFileName);
            currentTocItems = TocExtractor.extract(currentMarkdown);
            
            String bg = prefs.getString(isDark ? "dark_bg" : "light_bg", isDark ? DEFAULT_DARK_BG : DEFAULT_LIGHT_BG);
            String textColor = prefs.getString(isDark ? "dark_text" : "light_text", isDark ? DEFAULT_DARK_TEXT : DEFAULT_LIGHT_TEXT);
            
            String html = markdownRenderer.render(currentMarkdown, isDark, bg, textColor);
            
            webView.setVisibility(View.VISIBLE);
            layoutEmptyState.setVisibility(View.GONE);
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
        }

        if (isEditMode) {
            String editedText = savedInstanceState.getString("edited_markdown", "");
            enterEditModeWithPosition(lastAnchorId, lastScrollRatio);
            etMarkdownSource.setText(editedText);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("is_edit_mode", isEditMode);
        outState.putString("original_edit_markdown", originalEditMarkdown);
        outState.putString("last_anchor_id", lastAnchorId);
        outState.putDouble("last_scroll_ratio", lastScrollRatio);

        if (isEditMode && etMarkdownSource.getText() != null) {
            outState.putString("edited_markdown", etMarkdownSource.getText().toString());
        }
        if (currentUri != null) {
            outState.putString("current_uri", currentUri.toString());
            outState.putString("current_file_name", currentFileName);
            outState.putString("current_markdown", currentMarkdown);
        }
    }

    private void saveRecentUri(Uri uri) {
        try {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_RECENT_URI, uri.toString())
                .apply();
        } catch (Exception e) {
            // Ignore
        }
    }

    private Uri getRecentUri() {
        try {
            String uriString = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString(KEY_RECENT_URI, null);
            return uriString != null ? Uri.parse(uriString) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void clearRecentUri() {
        try {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .remove(KEY_RECENT_URI)
                .apply();
        } catch (Exception e) {
            // Ignore
        }
    }

    private void resetToEmptyState() {
        webView.setVisibility(View.GONE);
        layoutEmptyState.setVisibility(View.VISIBLE);
        layoutEditMode.setVisibility(View.GONE);
        tvFileName.setText("No File Open");
        currentUri = null;
        currentFileName = "No File Open";
        currentMarkdown = "";
        currentTocItems.clear();
        
        lastAnchorId = "";
        lastScrollRatio = 0.0;

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString("theme_mode", "light");
        boolean isDark = "dark".equals(mode);
        updateAppColors(isDark);
        
        invalidateOptionsMenu();
        clearRecentUri();
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action)) {
            Uri uri = intent.getData();
            if (uri != null) {
                if (isEditMode) {
                    String currentText = etMarkdownSource.getText() != null ? etMarkdownSource.getText().toString() : "";
                    boolean isChanged = !currentText.equals(originalEditMarkdown);
                    if (isChanged) {
                        new AlertDialog.Builder(this)
                            .setTitle("Unsaved Changes")
                            .setMessage("You have unsaved changes in the current file. Discard and open the new file?")
                            .setPositiveButton("Yes (Discard)", (dialog, which) -> {
                                isEditMode = false;
                                proceedWithLoadingUri(uri, intent);
                            })
                            .setNegativeButton("No", null)
                            .show();
                        return;
                    }
                }
                proceedWithLoadingUri(uri, intent);
            }
        }
    }

    private void proceedWithLoadingUri(Uri uri, Intent intent) {
        try {
            int flags = intent.getFlags();
            boolean canRead = (flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0;
            boolean canWrite = (flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0;
            boolean hasPersistable = (flags & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0;

            Log.d(TAG, "proceedWithLoadingUri: Uri=" + uri + ", canRead=" + canRead + ", canWrite=" + canWrite + ", hasPersistable=" + hasPersistable);

            boolean isPersistable = false;
            if ("content".equals(uri.getScheme())) {
                if (hasPersistable) {
                    try {
                        int takeFlags = 0;
                        if (canRead) takeFlags |= Intent.FLAG_GRANT_READ_URI_PERMISSION;
                        if (canWrite) takeFlags |= Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
                        if (takeFlags != 0) {
                            getContentResolver().takePersistableUriPermission(uri, takeFlags);
                            isPersistable = true;
                        }
                    } catch (SecurityException e) {
                        Log.e(TAG, "Failed to take persistable permission", e);
                    }
                }
            } else if ("file".equals(uri.getScheme())) {
                isPersistable = true;
            }

            if (isPersistable) {
                saveRecentUri(uri);
            } else {
                clearRecentUri();
            }

            readUriInBackground(uri);
        } catch (Exception e) {
            Log.e(TAG, "Error handling intent", e);
            showToast("Failed to open file: " + e.getMessage());
            resetToEmptyState();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executorService != null) {
            executorService.shutdown();
        }
    }
}
