package com.core.jellymarkdown;

import android.content.ClipData;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.core.jellymarkdown.document.DocumentSessionController;
import com.core.jellymarkdown.document.UnsupportedDocumentFormatException;
import com.core.jellymarkdown.manager.AppMenuCoordinator;
import com.core.jellymarkdown.manager.EditorController;
import com.core.jellymarkdown.manager.SafManager;
import com.core.jellymarkdown.manager.SettingsController;
import com.core.jellymarkdown.manager.WebViewManager;
import com.core.jellymarkdown.model.DocumentState;
import com.core.jellymarkdown.model.ScrollPosition;
import com.core.jellymarkdown.model.TocItem;
import com.core.jellymarkdown.theme.ThemeApplier;
import com.core.jellymarkdown.theme.ThemeRepository;
import com.core.jellymarkdown.ui.TocBottomSheet;
import com.core.jellymarkdown.util.MarkdownRenderer;
import com.core.jellymarkdown.util.TocExtractor;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.io.FileNotFoundException;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "JellyMarkDown";
    private static final String TAG_TOC_BOTTOM_SHEET = "toc_bottom_sheet";

    private MaterialToolbar toolbar;
    private TextView tvFileName;
    private TextView tvStatusBadge;
    private WebView webView;
    private LinearLayout layoutEmptyState;
    private Button btnOpenFileEmpty;
    private LinearLayout layoutEditMode;
    private TextInputEditText etMarkdownSource;

    private ScrollPosition scrollPosition = ScrollPosition.empty();

    private SafManager safManager;
    private MarkdownRenderer markdownRenderer;

    private ThemeRepository themeRepository;
    private ThemeApplier themeApplier;
    private WebViewManager webViewManager;
    private EditorController editorController;
    private SettingsController settingsController;
    private AppMenuCoordinator menuCoordinator;
    private DocumentSessionController documentSessionController;

    private final DocumentSessionController.Callback documentCallback = new DocumentSessionController.Callback() {
        @Override
        public void onEmptyStateRequested() {
            resetToEmptyState();
        }

        @Override
        public void onLoadStarted() {
            tvFileName.setText(getString(R.string.loading_file));
            updateDocumentBadges();
        }

        @Override
        public void onDocumentLoaded(DocumentState state, String htmlContent, boolean isDark) {
            scrollPosition = ScrollPosition.empty();
            showDocument(state, htmlContent);
            updateSystemBars(isDark);
        }

        @Override
        public void onLoadFailed(Exception e) {
            showLoadFailure(e);
            resetToEmptyState();
        }

        @Override
        public void onSaveStarted(DocumentState state) {
            invalidateOptionsMenu();
            tvFileName.setText(getString(R.string.saving));
        }

        @Override
        public void onDocumentSaved(DocumentState state, String htmlContent, Uri savedUri) {
            editorController.exitEditMode(true);
            showDocument(state, htmlContent);
            showToast(getString(documentSessionController.isGoogleDriveUri(savedUri)
                    ? R.string.toast_save_success_google_drive
                    : R.string.toast_save_success));
        }

        @Override
        public void onSaveFailed(DocumentState state, Uri saveUri, String editedText, Exception e) {
            invalidateOptionsMenu();
            tvFileName.setText(state.getFileName());
            showSaveFailureDialog(saveUri, e, () -> handleSaveEdit(), () -> launchSaveAs(editedText));
        }

        @Override
        public void onSaveAsStarted() {
            tvFileName.setText(getString(R.string.saving_new_file));
        }

        @Override
        public void onDocumentSavedAs(DocumentState state, String htmlContent, Uri savedUri) {
            scrollPosition = ScrollPosition.empty();
            editorController.exitEditMode(true);
            showDocument(state, htmlContent);
            showToast(getString(documentSessionController.isGoogleDriveUri(savedUri)
                    ? R.string.toast_save_as_success_google_drive
                    : R.string.toast_save_as_success));
        }

        @Override
        public void onSaveAsFailed(Exception e) {
            showToast(getString(R.string.toast_save_new_failed, getErrorMessage(e)));
        }

        @Override
        public void onThemeApplyStarted(boolean isDark) {
            updateSystemBars(isDark);
            DocumentState state = currentState();
            if (state.hasUri() && state.hasMarkdown()) {
                tvFileName.setText(getString(R.string.applying_theme));
            }
        }

        @Override
        public void onThemeRendered(DocumentState state, String htmlContent) {
            tvFileName.setText(state.getFileName());
            webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null);
        }

        @Override
        public void onExternalLoadFailed(Exception e) {
            Log.e(TAG, "Error handling intent", e);
            showToast(getString(R.string.toast_open_file_failed, getErrorMessage(e)));
            resetToEmptyState();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        themeRepository = new ThemeRepository(this);
        themeApplier = new ThemeApplier();
        themeRepository.applyNightMode(themeRepository.getThemeConfig());

        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets safeInsets = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime()
            );
            v.setPadding(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom);
            return insets;
        });

        bindViews();
        setupControllers();
        setupToolbar();
        setupWebView();
        setupSafManager();
        setupBackHandling();

        updateSystemBars(themeRepository.isDarkTheme(this));
        btnOpenFileEmpty.setOnClickListener(v -> handleOpenFile());

        if (savedInstanceState != null) {
            restoreInstanceState(savedInstanceState);
        } else {
            Intent intent = getIntent();
            if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
                handleIntent(intent);
            } else {
                documentSessionController.restoreRecentFile(documentCallback);
            }
        }
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);
        tvFileName = findViewById(R.id.tv_file_name);
        tvStatusBadge = findViewById(R.id.tv_status_badge);
        webView = findViewById(R.id.web_view);
        layoutEmptyState = findViewById(R.id.layout_empty_state);
        btnOpenFileEmpty = findViewById(R.id.btn_open_file_empty);
        layoutEditMode = findViewById(R.id.layout_edit_mode);
        etMarkdownSource = findViewById(R.id.et_markdown_source);
    }

    private void setupControllers() {
        markdownRenderer = new MarkdownRenderer(this);
        webViewManager = new WebViewManager(webView);
        editorController = new EditorController(this, layoutEditMode, etMarkdownSource, webView);
        settingsController = new SettingsController(this, themeRepository);
        menuCoordinator = new AppMenuCoordinator();
        documentSessionController = new DocumentSessionController(this, themeRepository, markdownRenderer);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(true);
        }
        toolbar.setTitle(R.string.app_name);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        updateToolbarNavigation();
    }

    private void setupWebView() {
        webViewManager.setupWebView(new WebViewManager.WebViewClientCallback() {
            @Override
            public void onExternalUrlClick(Uri url) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (Exception e) {
                    showToast(getString(R.string.toast_no_link_app));
                }
            }

            @Override
            public void onPageFinished() {
                restoreWebViewScrollPosition();
            }
        });
    }

    private void setupSafManager() {
        safManager = new SafManager(this, new SafManager.SafCallback() {
            @Override
            public void onFileSelected(Uri uri, Intent resultIntent) {
                documentSessionController.handleSelectedUri(uri, resultIntent, documentCallback);
            }

            @Override
            public void onFileSelectionCancelled() {
                showToast(getString(R.string.toast_file_selection_cancelled));
            }

            @Override
            public void onSaveAsSelected(Uri uri, String pendingContent) {
                documentSessionController.saveAs(uri, pendingContent, documentCallback);
            }

            @Override
            public void onSaveAsCancelled() {
                showToast(getString(R.string.toast_save_as_cancelled));
            }

            @Override
            public void onLaunchError(Exception e) {
                showToast(getString(R.string.toast_open_picker_failed, getErrorMessage(e)));
            }
        });
    }

    private void setupBackHandling() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (editorController.isEditMode()) {
                    handleCancelEdit();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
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
        DocumentState state = currentState();
        menuCoordinator.onPrepareOptionsMenu(menu, editorController.isEditMode(), state.isSaving(), state.hasUri(), webView.getVisibility() == View.VISIBLE);
        themeApplier.tintMenuIcons(this, menu, toolbar);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        boolean handled = menuCoordinator.handleMenuItem(item, new AppMenuCoordinator.MenuCallback() {
            @Override public void onOpen() { handleOpenFile(); }
            @Override public void onToc() { showTocBottomSheet(); }
            @Override public void onEdit() { enterEditMode(); }
            @Override public void onSave() { handleSaveEdit(); }
            @Override public void onCancel() { handleCancelEdit(); }
            @Override public void onShare() { handleShareFile(); }
            @Override public void onSettings() { handleOpenSettings(); }
        });
        return handled || super.onOptionsItemSelected(item);
    }

    private DocumentState currentState() {
        return documentSessionController.getDocumentState();
    }

    private void handleOpenFile() {
        safManager.openFilePicker();
    }

    private void handleOpenSettings() {
        if (!editorController.isEditMode() && webView.getVisibility() == View.VISIBLE) {
            webViewManager.evaluateReadingPosition(value -> {
                scrollPosition = parseReadingPosition(value);
                openSettingsDialog();
            });
        } else {
            openSettingsDialog();
        }
    }

    private void openSettingsDialog() {
        settingsController.showSettingsDialog(new SettingsController.SettingsCallback() {
            @Override
            public void onThemeAppliedWithoutRecreate() {
                documentSessionController.renderCurrentMarkdown(documentCallback);
            }

            @Override
            public void onSettingsDismissedWithoutApply() {
                scrollPosition = ScrollPosition.empty();
            }
        });
    }

    private void showTocBottomSheet() {
        TocBottomSheet bottomSheet = new TocBottomSheet(currentState().getTocItems(), anchorId -> {
            webView.evaluateJavascript("document.getElementById('" + anchorId + "').scrollIntoView();", null);
        });
        bottomSheet.show(getSupportFragmentManager(), TAG_TOC_BOTTOM_SHEET);
    }

    private void enterEditMode() {
        DocumentState state = currentState();
        if (!state.hasUri()) return;

        webViewManager.evaluateReadingPosition(value -> {
            scrollPosition = parseReadingPosition(value);
            editorController.enterEditMode(
                    state.getMarkdown(),
                    state.getTocItems(),
                    scrollPosition.getAnchorId(),
                    scrollPosition.getRatio()
            );
            updateToolbarNavigation();
            updateDocumentBadges();
            invalidateOptionsMenu();

            if (!state.canWrite()) {
                showToast(getString(R.string.toast_read_only_warning));
            }
        });
    }

    private ScrollPosition parseReadingPosition(String value) {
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
        return ScrollPosition.of(anchorId, ratio);
    }

    private void handleCancelEdit() {
        editorController.handleCancelEdit(() -> {
            updateToolbarNavigation();
            updateDocumentBadges();
            invalidateOptionsMenu();
            if (currentState().hasUri()) {
                tvFileName.setText(currentState().getFileName());
                restoreWebViewScrollPosition();
            } else {
                resetToEmptyState();
            }
        });
    }

    private void handleSaveEdit() {
        DocumentState state = currentState();
        if (state.isSaving() || !state.hasUri()) return;

        scrollPosition = ScrollPosition.of(editorController.getClosestAnchor(state.getTocItems()), editorController.getScrollRatio());
        documentSessionController.saveEdit(editorController.getEditedText(), documentCallback);
    }

    private void launchSaveAs(String content) {
        DocumentState state = currentState();
        scrollPosition = ScrollPosition.of(editorController.getClosestAnchor(state.getTocItems()), editorController.getScrollRatio());
        safManager.launchSaveAsDialog(state.getFileName(), content);
    }

    private void handleShareFile() {
        DocumentState state = currentState();
        if (!state.hasUri()) {
            showToast(getString(R.string.toast_share_no_file));
            return;
        }
        try {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType(getString(R.string.mime_text_markdown));
            shareIntent.putExtra(Intent.EXTRA_STREAM, state.getUri());
            shareIntent.setClipData(ClipData.newRawUri(getString(R.string.markdown_clip_label), state.getUri()));
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            Intent chooser = Intent.createChooser(shareIntent, getString(R.string.share_chooser_title));
            if (shareIntent.resolveActivity(getPackageManager()) != null) {
                startActivity(chooser);
            } else {
                shareIntent.setType(getString(R.string.mime_text_plain));
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_chooser_title)));
            }
        } catch (Exception e) {
            showToast(getString(R.string.toast_share_failed, getErrorMessage(e)));
        }
    }

    private void showDocument(DocumentState state, String htmlContent) {
        updateToolbarNavigation();
        updateDocumentBadges();
        invalidateOptionsMenu();
        webView.setVisibility(View.VISIBLE);
        layoutEmptyState.setVisibility(View.GONE);
        layoutEditMode.setVisibility(View.GONE);
        tvFileName.setText(state.getFileName());
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null);
    }

    private void updateToolbarNavigation() {
        if (editorController.isEditMode()) {
            toolbar.setNavigationIcon(R.drawable.ic_back);
        } else {
            toolbar.setNavigationIcon(null);
        }
    }

    private void updateDocumentBadges() {
        DocumentState state = currentState();
        float density = getResources().getDisplayMetrics().density;
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(100f * density);

        if (editorController.isEditMode()) {
            tvStatusBadge.setVisibility(View.VISIBLE);
            tvStatusBadge.setText(R.string.editing_badge);
            badgeBg.setColor(MaterialColors.getColor(
                    tvStatusBadge, com.google.android.material.R.attr.colorPrimaryContainer, Color.LTGRAY));
            tvStatusBadge.setTextColor(MaterialColors.getColor(
                    tvStatusBadge, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.BLACK));
            tvStatusBadge.setBackground(badgeBg);
        } else if (state.hasUri() && !state.canWrite()) {
            tvStatusBadge.setVisibility(View.VISIBLE);
            tvStatusBadge.setText(R.string.read_only_badge);
            badgeBg.setColor(MaterialColors.getColor(
                    tvStatusBadge, com.google.android.material.R.attr.colorSecondaryContainer, Color.LTGRAY));
            tvStatusBadge.setTextColor(MaterialColors.getColor(
                    tvStatusBadge, com.google.android.material.R.attr.colorOnSecondaryContainer, Color.BLACK));
            tvStatusBadge.setBackground(badgeBg);
        } else {
            tvStatusBadge.setVisibility(View.GONE);
        }
    }

    private void updateSystemBars(boolean isDark) {
        themeApplier.updateSystemBars(this, isDark);
        invalidateOptionsMenu();
    }

    private void restoreWebViewScrollPosition() {
        webViewManager.restoreScrollPosition(scrollPosition.getAnchorId(), scrollPosition.getRatio());
        scrollPosition = ScrollPosition.empty();
    }

    private void restoreInstanceState(Bundle savedInstanceState) {
        boolean isEdit = savedInstanceState.getBoolean("is_edit_mode", false);
        editorController.setEditMode(isEdit);
        editorController.setOriginalEditMarkdown(savedInstanceState.getString("original_edit_markdown", ""));

        String fileName = savedInstanceState.getString("current_file_name", getString(R.string.no_file_open));
        String markdown = savedInstanceState.getString("current_markdown", "");
        boolean canWrite = savedInstanceState.getBoolean("current_can_write", true);
        String uriStr = savedInstanceState.getString("current_uri");
        Uri restoredUri = uriStr != null ? Uri.parse(uriStr) : null;
        scrollPosition = ScrollPosition.of(
                savedInstanceState.getString("last_anchor_id", ""),
                savedInstanceState.getDouble("last_scroll_ratio", 0.0)
        );

        boolean isDark = themeRepository.isDarkTheme(this);
        updateSystemBars(isDark);

        if (restoredUri != null) {
            List<TocItem> tocItems = TocExtractor.extract(markdown);
            DocumentState restoredState = DocumentState.opened(restoredUri, fileName, markdown, tocItems, canWrite);
            documentSessionController.setDocumentState(restoredState);
            String html = documentSessionController.renderRestoredMarkdown(isDark);
            showDocument(restoredState, html);
        } else {
            documentSessionController.clearState(false);
        }

        if (isEdit) {
            String editedText = savedInstanceState.getString("edited_markdown", "");
            int editSelection = savedInstanceState.getInt("edit_selection", -1);
            DocumentState state = currentState();
            editorController.enterEditMode(state.getMarkdown(), state.getTocItems(), scrollPosition.getAnchorId(), scrollPosition.getRatio());
            etMarkdownSource.setText(editedText);
            if (editSelection >= 0) {
                int safeSel = Math.min(editSelection, editedText.length());
                etMarkdownSource.post(() -> {
                    if (etMarkdownSource.length() >= safeSel) {
                        etMarkdownSource.setSelection(safeSel);
                    }
                });
            }
            updateToolbarNavigation();
            updateDocumentBadges();
            invalidateOptionsMenu();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        DocumentState state = currentState();
        outState.putBoolean("is_edit_mode", editorController.isEditMode());
        outState.putString("original_edit_markdown", editorController.getOriginalEditMarkdown());
        outState.putString("last_anchor_id", scrollPosition.getAnchorId());
        outState.putDouble("last_scroll_ratio", scrollPosition.getRatio());
        outState.putBoolean("current_can_write", state.canWrite());

        if (editorController.isEditMode() && etMarkdownSource.getText() != null) {
            outState.putString("edited_markdown", etMarkdownSource.getText().toString());
            outState.putInt("edit_selection", Math.max(0, etMarkdownSource.getSelectionStart()));
        }
        if (state.hasUri()) {
            outState.putString("current_uri", state.getUri().toString());
            outState.putString("current_file_name", state.getFileName());
            outState.putString("current_markdown", state.getMarkdown());
        }
    }

    private void resetToEmptyState() {
        webView.setVisibility(View.GONE);
        layoutEmptyState.setVisibility(View.VISIBLE);
        layoutEditMode.setVisibility(View.GONE);
        tvFileName.setText(getString(R.string.no_file_open));
        documentSessionController.clearState(true);
        scrollPosition = ScrollPosition.empty();
        updateToolbarNavigation();
        updateDocumentBadges();
        updateSystemBars(themeRepository.isDarkTheme(this));
    }

    private void showLoadFailure(Exception e) {
        if (e instanceof SecurityException) {
            showToast(getString(R.string.toast_permission_denied));
        } else if (e instanceof FileNotFoundException) {
            showToast(getString(R.string.toast_file_not_found));
        } else if (e instanceof UnsupportedDocumentFormatException) {
            showToast(getString(R.string.error_unsupported_format));
        } else {
            showToast(getString(R.string.toast_open_file_failed, getErrorMessage(e)));
        }
    }

    private void showSaveFailureDialog(Uri uri, Exception e, Runnable onRetry, Runnable onSaveAs) {
        Log.e(TAG, "Save error occurred", e);
        String errMsg = documentSessionController.isGoogleDriveUri(uri)
                ? getString(R.string.dialog_save_failure_msg_google_drive)
                : getString(R.string.dialog_save_failure_msg_local);

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.dialog_save_failure_title))
                .setMessage(errMsg)
                .setPositiveButton(getString(R.string.action_save_as), (dialog, which) -> onSaveAs.run())
                .setNeutralButton(getString(R.string.action_retry), (dialog, which) -> onRetry.run())
                .setNegativeButton(getString(R.string.action_keep_editing), null)
                .show();
    }

    private String getErrorMessage(Exception e) {
        if (e == null) return getString(R.string.unknown_error);
        String message = e.getMessage();
        return message != null && !message.isEmpty() ? message : e.getClass().getSimpleName();
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_VIEW.equals(intent.getAction())) {
            Uri uri = intent.getData();
            if (uri == null) return;
            if (editorController.isEditMode()) {
                String currentText = editorController.getEditedText();
                if (!currentText.equals(editorController.getOriginalEditMarkdown())) {
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(getString(R.string.dialog_unsaved_changes_title))
                            .setMessage(getString(R.string.dialog_unsaved_changes_msg))
                            .setPositiveButton(getString(R.string.dialog_yes_discard), (dialog, which) -> {
                                editorController.setEditMode(false);
                                documentSessionController.loadExternalUri(uri, intent, documentCallback);
                            })
                            .setNegativeButton(getString(R.string.dialog_no), null)
                            .show();
                    return;
                }
            }
            documentSessionController.loadExternalUri(uri, intent, documentCallback);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (documentSessionController != null) {
            documentSessionController.shutdown();
        }
    }
}
