package com.core.jellymarkdown.document;

import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.AndroidViewModel;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import com.core.jellymarkdown.util.TocExtractor;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import com.core.jellymarkdown.data.DocumentRepository;
import com.core.jellymarkdown.data.RecentDocumentStore;
import com.core.jellymarkdown.data.UriPermissionService;
import com.core.jellymarkdown.model.DocumentState;
import com.core.jellymarkdown.theme.ThemeConfig;
import com.core.jellymarkdown.theme.ThemeRepository;
import com.core.jellymarkdown.util.MarkdownRenderer;


public final class DocumentSessionController extends AndroidViewModel {
    private static final String TAG = "DocumentSessionController";

    private final RecentDocumentStore recentDocumentStore;
    private final UriPermissionService uriPermissionService;
    private final ThemeRepository themeRepository;
    private final LoadDocumentUseCase load;
    private final SaveDocumentUseCase save;
    private final RenderDocumentUseCase render;
    private final DocumentTaskRunner tasks;
    private final ExecutorService checkpoints = Executors.newSingleThreadExecutor();
    private final DraftStore drafts;
    private final SaveAsRequest picker = new SaveAsRequest();

    private DocumentState state = DocumentState.empty();
    private String html = "";
    private Uri loading;
    private String draft;
    private String checkpoint;
    private int selection;
    private Callback screen;
    private Consumer<Callback> deferred;

    public DocumentSessionController(Application app) {
        super(app);
        Handler main = new Handler(Looper.getMainLooper());
        tasks = new DocumentTaskRunner(Executors.newSingleThreadExecutor(), main::post);
        DocumentRepository repository = new DocumentRepository(app);
        recentDocumentStore = new RecentDocumentStore(app);
        uriPermissionService = new UriPermissionService(app);
        themeRepository = new ThemeRepository(app);
        MarkdownRenderer renderer = new MarkdownRenderer(app);
        load = new LoadDocumentUseCase(repository, uriPermissionService, renderer);
        save = new SaveDocumentUseCase(repository, renderer);
        render = new RenderDocumentUseCase(renderer);
        drafts = new DraftStore(app.getCacheDir());
    }

    public void attach(Callback callback) {
        screen = callback;
    }

    public void detach(Callback callback) {
        if (screen == callback) screen = null;
    }

    private void emit(Consumer<Callback> event) {
        if (screen != null) event.accept(screen);
        else deferred = deferred == null ? event : deferred.andThen(event);
    }

    public DocumentState getDocumentState() { return state; }
    public boolean busy() { return loading != null || state.isSaving() || picker.pending(); }
    public String getDraft() { return draft; }
    public int getSelection() { return selection; }
    public String getHtml() { return html; }

    public void clearState(boolean clearRecent) {
        state = DocumentState.empty();
        html = "";
        discardDraft();
        if (clearRecent) recentDocumentStore.clearRecentUri();
    }

    public void discardDraft() {
        draft = null;
        picker.cancel();
        String old = checkpoint;
        checkpoint = null;
        if (old != null) checkpoints.execute(() -> deleteDraft(old));
    }

    private void deleteDraft(String id) {
        try {
            drafts.delete(id);
        } catch (IOException e) {
            Log.w(TAG, "Cannot remove draft", e);
        }
    }

    @Override protected void onCleared() {
        screen = null;
        deferred = null;
        tasks.shutdown();
        discardDraft();
        checkpoints.shutdown();
    }

    public void checkpoint(Bundle out, String text, int cursor) {
        Uri uri = loading != null ? loading : state.getUri();
        if (uri == null) return;
        out.putString("current_uri", uri.toString());
        out.putString("current_file_name", state.getFileName());
        out.putBoolean("current_can_write", state.canWrite());
        if (loading == null && text != null) {
            draft = text;
            selection = cursor;
            String old = checkpoint;
            String id = UUID.randomUUID().toString();
            checkpoint = id;
            String original = state.getMarkdown();
            checkpoints.execute(() -> {
                try {
                    drafts.write(id, uri.toString(), original, text);
                    deleteDraft(old);
                } catch (IOException e) {
                    Log.w(TAG, "Cannot checkpoint draft", e);
                }
            });
        }
        out.putString("draft_id", checkpoint);
        out.putInt("edit_selection", selection);
        out.putBoolean("picker", picker.pending());
        out.putString("picker_target", picker.target());
    }

    public void restore(Bundle in) {
        if (deferred != null) {
            Consumer<Callback> event = deferred;
            deferred = null;
            event.accept(screen);
            return;
        }
        if (loading != null) {
            screen.onLoadStarted();
            return;
        }
        if (state.hasUri()) {
            if (!busy()) renderCurrentMarkdown();
            return;
        }
        String uri = in.getString("current_uri");
        if (uri == null) return;
        checkpoint = in.getString("draft_id");
        if (checkpoint == null) {
            loadUri(Uri.parse(uri));
            return;
        }
        if (in.getBoolean("picker")) {
            picker.begin();
            picker.select(in.getString("picker_target"));
        }
        selection = in.getInt("edit_selection", 0);
        loading = Uri.parse(uri);
        screen.onLoadStarted();
        String id = checkpoint;
        String name = in.getString("current_file_name", "");
        boolean writable = in.getBoolean("current_can_write", true);
        ThemeConfig config = themeRepository.getThemeConfig();
        boolean dark = config.resolveIsDark(themeRepository.isSystemDark(getApplication()));
        tasks.submit(() -> {
            String[] texts = drafts.read(id, uri);
            String body = render.execute(texts[0], dark, config.getActiveBg(dark), config.getActiveText(dark));
            return new RestoredDraft(DocumentState.opened(Uri.parse(uri), name, texts[0],
                    TocExtractor.extract(texts[0]), writable), texts[1], body);
        }, result -> {
            loading = null;
            draft = result.text;
            state = result.state;
            html = result.html;
            emit(c -> c.onDocumentLoaded(state, html, dark));
            finishPicker();
        }, error -> {
            loading = null;
            discardDraft();
            emit(Callback::onDraftMissing);
            loadUri(Uri.parse(uri));
        });
    }

    private static final class RestoredDraft {
        final DocumentState state;
        final String text;
        final String html;

        RestoredDraft(DocumentState state, String text, String html) {
            this.state = state;
            this.text = text;
            this.html = html;
        }
    }

    public boolean isGoogleDriveUri(Uri uri) {
        return uriPermissionService.isGoogleDriveUri(uri);
    }

    public void handleSelectedUri(Uri uri, Intent resultIntent) {
        if (busy()) return;
        int takeFlags = 0;
        if (resultIntent != null) {
            takeFlags = resultIntent.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        }
        if (takeFlags == 0) {
            takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        }

        if (uriPermissionService.takePersistablePermission(uri, takeFlags)) {
            recentDocumentStore.saveRecentUri(uri);
        } else {
            recentDocumentStore.clearRecentUri();
        }
        loadUri(uri);
    }

    public void restoreRecentFile() {
        Uri recentUri = recentDocumentStore.getRecentUri();
        if (recentUri != null) {
            loadUri(recentUri);
        } else {
            emit(Callback::onEmptyStateRequested);
        }
    }

    public void loadExternalUri(Uri uri, Intent intent) {
        if (busy()) return;
        try {
            int flags = intent.getFlags();
            int grants = flags & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            boolean persistable = (flags & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0;
            boolean keep = "file".equals(uri.getScheme())
                    || ("content".equals(uri.getScheme()) && persistable
                    && (grants & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0
                    && uriPermissionService.takePersistablePermission(uri, grants));
            if (keep) recentDocumentStore.saveRecentUri(uri);
            else recentDocumentStore.clearRecentUri();

            loadUri(uri);
        } catch (Exception e) {
            emit(c -> c.onExternalLoadFailed(e));
        }
    }

    private void loadUri(Uri uri) {
        if (busy()) return;
        discardDraft();
        loading = uri;
        emit(Callback::onLoadStarted);
        ThemeConfig config = themeRepository.getThemeConfig();
        boolean dark = config.resolveIsDark(themeRepository.isSystemDark(getApplication()));
        tasks.submit(() -> load.execute(uri, dark, config.getActiveBg(dark), config.getActiveText(dark)),
                document -> {
                    loading = null;
                    state = DocumentState.opened(uri, document.getFileName(), document.getContent(),
                            document.getTocItems(), document.canWrite());
                    html = document.getHtmlContent();
                    emit(c -> c.onDocumentLoaded(state, html, dark));
                }, error -> {
                    loading = null;
                    emit(c -> c.onLoadFailed(error));
                });
    }

    public boolean beginSaveAs(String text) {
        if (busy() || !state.hasUri() || text == null || !picker.begin()) return false;
        draft = text;
        return true;
    }

    public void cancelSaveAs() { picker.cancel(); }

    public void selectSaveAs(Uri uri) {
        picker.select(uri.toString());
        finishPicker();
    }

    private void finishPicker() {
        if (loading != null) return;
        String target = picker.consume(draft);
        if (target != null) saveTo(Uri.parse(target), draft, true);
    }

    public void saveEdit(String text) {
        if (!busy() && state.hasUri() && text != null) saveTo(state.getUri(), text, false);
    }

    private void saveTo(Uri uri, String text, boolean copy) {
        draft = text;
        state = state.withSaving(true);
        if (copy) emit(Callback::onSaveAsStarted);
        else emit(c -> c.onSaveStarted(state));
        ThemeConfig config = themeRepository.getThemeConfig();
        boolean dark = config.resolveIsDark(themeRepository.isSystemDark(getApplication()));
        tasks.submit(() -> {
            if (copy) uriPermissionService.takePersistablePermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            return save.execute(uri, text, dark, config.getActiveBg(dark), config.getActiveText(dark));
        }, document -> {
            state = copy ? DocumentState.opened(uri, document.getFileName(), text, document.getTocItems(), true)
                    : state.withSaving(false).withContent(text, document.getTocItems());
            html = document.getHtmlContent();
            discardDraft();
            if (copy) {
                recentDocumentStore.saveRecentUri(uri);
                emit(c -> c.onDocumentSavedAs(state, html, uri));
            } else {
                emit(c -> c.onDocumentSaved(state, html, uri));
            }
        }, error -> {
            state = state.withSaving(false);
            if (copy) emit(c -> c.onSaveAsFailed(error));
            else emit(c -> c.onSaveFailed(state, uri, text, error));
        });
    }

    public void renderCurrentMarkdown() {
        if (busy() || !state.hasUri()) return;
        DocumentState source = state;
        ThemeConfig config = themeRepository.getThemeConfig();
        boolean dark = config.resolveIsDark(themeRepository.isSystemDark(getApplication()));
        emit(c -> c.onThemeApplyStarted(dark));
        tasks.render(() -> render.execute(source.getMarkdown(), dark, config.getActiveBg(dark), config.getActiveText(dark)),
                body -> {
                    html = body;
                    emit(c -> c.onThemeRendered(state, body));
                }, error -> {
                    Log.w(TAG, "Cannot refresh preview", error);
                    emit(c -> c.onThemeRendered(state, html));
                });
    }

    public interface Callback {
        void onEmptyStateRequested();
        void onDraftMissing();
        void onLoadStarted();
        void onDocumentLoaded(DocumentState state, String htmlContent, boolean isDark);
        void onLoadFailed(Exception e);
        void onSaveStarted(DocumentState state);
        void onDocumentSaved(DocumentState state, String htmlContent, Uri savedUri);
        void onSaveFailed(DocumentState state, Uri saveUri, String editedText, Exception e);
        void onSaveAsStarted();
        void onDocumentSavedAs(DocumentState state, String htmlContent, Uri savedUri);
        void onSaveAsFailed(Exception e);
        void onThemeApplyStarted(boolean isDark);
        void onThemeRendered(DocumentState state, String htmlContent);
        void onExternalLoadFailed(Exception e);
    }
}
