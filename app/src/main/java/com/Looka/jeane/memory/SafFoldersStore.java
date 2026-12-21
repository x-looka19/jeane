package com.Looka.jeane.memory;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Stores user-authorized Storage Access Framework (SAF) folder URIs in
 * SharedPreferences as JSON (max 5 folders).
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public class SafFoldersStore {

    public static final int MAX_FOLDERS = 5;

    private static final String PREFS_NAME = "jeanne_saf_folders";
    private static final String KEY_FOLDERS_JSON = "folders_json";

    public static final class FolderEntry {
        public final String uriString;
        public final String displayName;
        public final long addedAtMs;

        public FolderEntry(String uriString, String displayName, long addedAtMs) {
            this.uriString = uriString;
            this.displayName = displayName;
            this.addedAtMs = addedAtMs;
        }

        public Uri getUri() {
            return Uri.parse(uriString);
        }
    }

    private final SharedPreferences prefs;

    public SafFoldersStore(Context context) {
        this.prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public synchronized List<FolderEntry> getFolders() {
        List<FolderEntry> list = new ArrayList<FolderEntry>();
        String raw = prefs.getString(KEY_FOLDERS_JSON, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String uriStr = obj.optString("uri", "").trim();
                if (uriStr.isEmpty()) continue;
                String name = obj.optString("name", "Folder");
                long ts = obj.optLong("ts", 0L);
                list.add(new FolderEntry(uriStr, name, ts));
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized boolean isEmpty() {
        return getFolders().isEmpty();
    }

    public synchronized int size() {
        return getFolders().size();
    }

    /**
     * Takes persistable READ permission for the chosen tree URI and stores it
     * up to {@link #MAX_FOLDERS}. Returns the saved entry, or null if invalid.
     */
    public synchronized FolderEntry addFolder(Context context, Uri treeUri) {
        if (context == null || treeUri == null) return null;
        try {
            ContentResolver cr = context.getContentResolver();
            cr.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Some providers grant session-only permission; still allow saving safely.
        } catch (RuntimeException ignored) {}

        String uriStr = treeUri.toString();
        String name = extractDisplayName(treeUri);
        long now = System.currentTimeMillis();

        List<FolderEntry> folders = getFolders();
        for (int i = 0; i < folders.size(); i++) {
            if (uriStr.equals(folders.get(i).uriString)) {
                folders.remove(i);
                break;
            }
        }
        FolderEntry entry = new FolderEntry(uriStr, name, now);
        folders.add(0, entry);
        while (folders.size() > MAX_FOLDERS) {
            FolderEntry evicted = folders.remove(folders.size() - 1);
            releaseReadPermission(context, evicted.uriString);
        }
        save(folders);
        return entry;
    }

    public synchronized void removeFolder(Context context, String uriString) {
        if (uriString == null || uriString.isEmpty()) return;
        List<FolderEntry> folders = getFolders();
        boolean changed = false;
        for (int i = folders.size() - 1; i >= 0; i--) {
            if (uriString.equals(folders.get(i).uriString)) {
                folders.remove(i);
                changed = true;
            }
        }
        if (changed) {
            releaseReadPermission(context, uriString);
            save(folders);
        }
    }

    public synchronized void clearAll(Context context) {
        List<FolderEntry> folders = getFolders();
        for (int i = 0; i < folders.size(); i++) {
            releaseReadPermission(context, folders.get(i).uriString);
        }
        prefs.edit().remove(KEY_FOLDERS_JSON).apply();
    }

    private void releaseReadPermission(Context context, String uriString) {
        if (context == null || uriString == null || uriString.isEmpty()) return;
        try {
            context.getContentResolver().releasePersistableUriPermission(
                Uri.parse(uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            );
        } catch (RuntimeException ignored) {}
    }

    private void save(List<FolderEntry> folders) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < folders.size(); i++) {
            FolderEntry f = folders.get(i);
            JSONObject obj = new JSONObject();
            try {
                obj.put("uri", f.uriString);
                obj.put("name", f.displayName);
                obj.put("ts", f.addedAtMs);
                arr.put(obj);
            } catch (JSONException ignored) {}
        }
        prefs.edit().putString(KEY_FOLDERS_JSON, arr.toString()).apply();
    }

    public static String extractDisplayName(Uri treeUri) {
        if (treeUri == null) return "Folder";
        try {
            String docId = DocumentsContract.getTreeDocumentId(treeUri);
            if (docId != null && !docId.trim().isEmpty()) {
                int colon = docId.indexOf(':');
                String pathPart = (colon >= 0 && colon + 1 < docId.length())
                    ? docId.substring(colon + 1)
                    : docId;
                int slash = pathPart.lastIndexOf('/');
                String name = (slash >= 0 && slash + 1 < pathPart.length())
                    ? pathPart.substring(slash + 1)
                    : pathPart;
                if (!name.trim().isEmpty()) {
                    return name.trim();
                }
            }
        } catch (RuntimeException ignored) {}
        String seg = treeUri.getLastPathSegment();
        if (seg != null && !seg.trim().isEmpty()) {
            int colon = seg.indexOf(':');
            if (colon >= 0 && colon + 1 < seg.length()) {
                return seg.substring(colon + 1).trim();
            }
            return seg.trim();
        }
        return "Folder";
    }
}
