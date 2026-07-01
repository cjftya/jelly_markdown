package com.core.jellymarkdown.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

public final class RecentDocumentStore {
    private static final String TAG = "RecentDocumentStore";
    private static final String PREFS_NAME = "JellyMarkDownPrefs";
    private static final String KEY_RECENT_URI = "recent_file_uri";

    private final Context context;

    public RecentDocumentStore(Context context) {
        this.context = context.getApplicationContext();
    }

    private SharedPreferences getSharedPreferences() {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void saveRecentUri(Uri uri) {
        try {
            getSharedPreferences()
                    .edit()
                    .putString(KEY_RECENT_URI, uri.toString())
                    .apply();
        } catch (Exception e) {
            Log.e(TAG, "Failed to save recent URI", e);
        }
    }

    public Uri getRecentUri() {
        try {
            String uriString = getSharedPreferences().getString(KEY_RECENT_URI, null);
            return uriString != null ? Uri.parse(uriString) : null;
        } catch (Exception e) {
            return null;
        }
    }

    public void clearRecentUri() {
        try {
            getSharedPreferences().edit().remove(KEY_RECENT_URI).apply();
        } catch (Exception e) {
            Log.e(TAG, "Failed to clear recent URI", e);
        }
    }
}
