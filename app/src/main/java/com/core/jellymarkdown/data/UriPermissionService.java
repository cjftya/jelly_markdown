package com.core.jellymarkdown.data;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;

public final class UriPermissionService {
    private static final String TAG = "UriPermissionService";

    private final Context context;

    public UriPermissionService(Context context) {
        this.context = context.getApplicationContext();
    }

    private ContentResolver getContentResolver() {
        return context.getContentResolver();
    }

    public boolean checkIfUriWritable(Uri uri) {
        if (uri == null) return false;

        if ("file".equals(uri.getScheme())) {
            String path = uri.getPath();
            if (path == null || path.isEmpty()) {
                return false;
            }
            try {
                java.io.File file = new java.io.File(path);
                return file.exists() && file.canWrite();
            } catch (Exception e) {
                return false;
            }
        }

        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int flagsIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS);
                    if (flagsIndex != -1) {
                        int flags = cursor.getInt(flagsIndex);
                        if ((flags & DocumentsContract.Document.FLAG_SUPPORTS_WRITE) == 0) {
                            return false;
                        }
                    }
                }
            } catch (Exception e) {
                // Ignore query error and fall back to permission check.
            }

            try {
                int permission = context.checkCallingOrSelfUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                return permission == android.content.pm.PackageManager.PERMISSION_GRANTED;
            } catch (Exception e) {
                Log.w(TAG, "Failed to verify URI write permission", e);
                return false;
            }
        }

        return false;
    }

    public boolean isGoogleDriveUri(Uri uri) {
        if (uri == null) return false;
        String authority = uri.getAuthority();
        return authority != null && authority.contains("com.google.android.apps.docs");
    }

    public boolean takePersistablePermission(Uri uri, int takeFlags) {
        try {
            getContentResolver().takePersistableUriPermission(uri, takeFlags);
            return true;
        } catch (SecurityException e) {
            Log.e(TAG, "Failed to take persistable URI permission", e);
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                return true;
            } catch (SecurityException se) {
                Log.e(TAG, "Failed to take read-only persistable permission", se);
                return false;
            }
        }
    }
}
