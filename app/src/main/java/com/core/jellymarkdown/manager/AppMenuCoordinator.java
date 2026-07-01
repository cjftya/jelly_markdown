package com.core.jellymarkdown.manager;

import android.view.Menu;
import android.view.MenuItem;
import com.core.jellymarkdown.R;

public class AppMenuCoordinator {
    
    public void onPrepareOptionsMenu(Menu menu, boolean isEditMode, boolean isSaving, boolean hasUri, boolean hasWebviewContent) {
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
                tocItem.setEnabled(hasWebviewContent);
            }
            if (editItem != null) {
                editItem.setVisible(true);
                editItem.setEnabled(hasUri);
            }
            if (shareItem != null) {
                shareItem.setVisible(true);
                shareItem.setEnabled(hasUri && hasWebviewContent);
            }
            if (settingsItem != null) {
                settingsItem.setVisible(true);
            }
            
            if (saveItem != null) saveItem.setVisible(false);
            if (cancelItem != null) cancelItem.setVisible(false);
        }
    }

    public boolean handleMenuItem(MenuItem item, MenuCallback callback) {
        int id = item.getItemId();
        if (id == R.id.action_open) {
            callback.onOpen();
            return true;
        } else if (id == R.id.action_toc) {
            callback.onToc();
            return true;
        } else if (id == R.id.action_edit) {
            callback.onEdit();
            return true;
        } else if (id == R.id.action_save) {
            callback.onSave();
            return true;
        } else if (id == R.id.action_cancel) {
            callback.onCancel();
            return true;
        } else if (id == R.id.action_share) {
            callback.onShare();
            return true;
        } else if (id == R.id.action_settings) {
            callback.onSettings();
            return true;
        }
        return false;
    }

    public interface MenuCallback {
        void onOpen();
        void onToc();
        void onEdit();
        void onSave();
        void onCancel();
        void onShare();
        void onSettings();
    }
}
