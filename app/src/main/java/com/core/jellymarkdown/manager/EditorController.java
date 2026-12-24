package com.core.jellymarkdown.manager;

import android.content.Context;
import android.text.Layout;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import com.core.jellymarkdown.R;
import com.core.jellymarkdown.model.TocItem;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public class EditorController {
    private final View layoutEditMode;
    private final EditText etMarkdownSource;
    private final View webView;
    private final Context context;

    private boolean isEditMode = false;
    private String originalEditMarkdown = "";

    public EditorController(Context context, View layoutEditMode, EditText etMarkdownSource, View webView) {
        this.context = context;
        this.layoutEditMode = layoutEditMode;
        this.etMarkdownSource = etMarkdownSource;
        this.webView = webView;
    }

    public boolean isEditMode() {
        return isEditMode;
    }

    public void setEditMode(boolean editMode) {
        isEditMode = editMode;
    }

    public String getOriginalEditMarkdown() {
        return originalEditMarkdown;
    }

    public void setOriginalEditMarkdown(String originalEditMarkdown) {
        this.originalEditMarkdown = originalEditMarkdown;
    }

    public String getEditedText() {
        return etMarkdownSource.getText() != null ? etMarkdownSource.getText().toString() : "";
    }

    public void enterEditMode(String content, List<TocItem> tocItems, String anchorId, double ratio) {
        isEditMode = true;
        originalEditMarkdown = content;

        webView.setVisibility(View.GONE);
        layoutEditMode.setVisibility(View.VISIBLE);

        etMarkdownSource.setText(content);

        // Calculate offset mapping
        int offset = 0;
        boolean foundHeading = false;

        if (anchorId != null && !anchorId.isEmpty() && tocItems != null) {
            for (TocItem item : tocItems) {
                if (anchorId.equals(item.getAnchorId())) {
                    offset = item.getSourceStartOffset();
                    foundHeading = true;
                    break;
                }
            }
        }

        if (!foundHeading && content != null) {
            int rawOffset = (int) (content.length() * ratio);
            if (rawOffset < 0) rawOffset = 0;
            if (rawOffset > content.length()) rawOffset = content.length();

            int aligned = rawOffset;
            while (aligned > 0 && content.charAt(aligned - 1) != '\n') {
                aligned--;
            }
            offset = aligned;
        }

        final int targetOffset = offset;

        hideKeyboard();

        etMarkdownSource.post(() -> {
            etMarkdownSource.requestFocus();
            int safeOffset = Math.max(0, Math.min(targetOffset, etMarkdownSource.length()));
            etMarkdownSource.setSelection(safeOffset);

            Layout layout = etMarkdownSource.getLayout();
            if (layout != null) {
                int line = layout.getLineForOffset(safeOffset);
                int lineTop = layout.getLineTop(line);
                int scrollY = Math.max(0, lineTop - 150);
                etMarkdownSource.scrollTo(0, scrollY);
            }
        });
    }

    public String getClosestAnchor(List<TocItem> tocItems) {
        int cursorOffset = etMarkdownSource.getSelectionStart();
        String closestAnchor = "";
        int bestDist = Integer.MAX_VALUE;
        if (tocItems != null) {
            for (TocItem item : tocItems) {
                int dist = Math.abs(item.getSourceStartOffset() - cursorOffset);
                if (dist < bestDist) {
                    bestDist = dist;
                    closestAnchor = item.getAnchorId();
                }
            }
        }
        return closestAnchor;
    }

    public double getScrollRatio() {
        int editScrollY = etMarkdownSource.getScrollY();
        Layout layout = etMarkdownSource.getLayout();
        int layoutHeight = layout != null ? layout.getHeight() : 0;
        int viewHeight = etMarkdownSource.getHeight();
        int maxScroll = layoutHeight - viewHeight;
        return maxScroll > 0 ? ((double) editScrollY / maxScroll) : 0.0;
    }

    public void exitEditMode(boolean showWebView) {
        isEditMode = false;
        originalEditMarkdown = "";
        hideKeyboard();
        layoutEditMode.setVisibility(View.GONE);
        if (showWebView) {
            webView.setVisibility(View.VISIBLE);
        }
    }

    public void handleCancelEdit(Runnable onDiscard) {
        boolean isChanged = !getEditedText().equals(originalEditMarkdown);
        if (isChanged) {
            new MaterialAlertDialogBuilder(layoutEditMode.getContext())
                    .setTitle(context.getString(R.string.dialog_discard_changes_title))
                    .setMessage(context.getString(R.string.dialog_discard_changes_msg))
                    .setPositiveButton(context.getString(R.string.dialog_yes_discard), (dialog, which) -> {
                        exitEditMode(true);
                        onDiscard.run();
                    })
                    .setNegativeButton(context.getString(R.string.dialog_no_keep_editing), null)
                    .show();
        } else {
            exitEditMode(true);
            onDiscard.run();
        }
    }

    public void hideKeyboard() {
        View view = etMarkdownSource.getRootView().findFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }
}
