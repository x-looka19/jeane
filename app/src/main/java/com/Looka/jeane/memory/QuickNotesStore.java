package com.Looka.jeane.memory;

import android.content.Context;
import android.content.SharedPreferences;
import com.Looka.jeane.core.AppLanguage;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Pure-Java, strictly device-local quick notes store built on
 * SharedPreferences + JSON with timestamps and its own 50-note cap
 * (separate from LocalMemoryStore facts).
 * Zero external libraries, zero lambdas.
 */
public class QuickNotesStore {

    private static final String PREFS_NAME = "jeanne_quick_notes";
    private static final String KEY_NOTES = "notes_json";
    public static final int MAX_NOTES = 50;

    public static final int STATUS_ADDED = 0;
    public static final int STATUS_EMPTY = 1;
    public static final int STATUS_FULL = 2;

    public static final class QuickNote {
        public final String id;
        public final String text;
        public final long timestampMs;

        QuickNote(String id, String text, long timestampMs) {
            this.id = id;
            this.text = text;
            this.timestampMs = timestampMs;
        }
    }

    private final SharedPreferences prefs;
    private final List<QuickNote> notes = new ArrayList<QuickNote>();

    public QuickNotesStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load();
    }

    private synchronized void load() {
        notes.clear();
        try {
            String raw = prefs.getString(KEY_NOTES, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String id = obj.optString("id", "").trim();
                String text = obj.optString("text", "").trim();
                long ts = obj.optLong("ts", 0L);
                if (!text.isEmpty()) {
                    if (id.isEmpty()) {
                        id = UUID.randomUUID().toString();
                    }
                    notes.add(new QuickNote(id, text, ts));
                }
            }
        } catch (Exception ignored) {}
    }

    private synchronized void save() {
        JSONArray arr = new JSONArray();
        try {
            for (int i = 0; i < notes.size(); i++) {
                QuickNote n = notes.get(i);
                JSONObject obj = new JSONObject();
                obj.put("id", n.id);
                obj.put("text", n.text);
                obj.put("ts", n.timestampMs);
                arr.put(obj);
            }
        } catch (Exception ignored) {}
        prefs.edit().putString(KEY_NOTES, arr.toString()).apply();
    }

    public synchronized int addNote(String rawText) {
        if (rawText == null) return STATUS_EMPTY;
        String clean = rawText.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return STATUS_EMPTY;
        if (notes.size() >= MAX_NOTES) {
            return STATUS_FULL;
        }
        String id = UUID.randomUUID().toString();
        notes.add(new QuickNote(id, clean, System.currentTimeMillis()));
        save();
        return STATUS_ADDED;
    }

    public synchronized List<QuickNote> getNotes() {
        List<QuickNote> copy = new ArrayList<QuickNote>(notes);
        Collections.sort(copy, new Comparator<QuickNote>() {
            @Override
            public int compare(QuickNote a, QuickNote b) {
                if (b.timestampMs > a.timestampMs) return 1;
                if (b.timestampMs < a.timestampMs) return -1;
                return 0;
            }
        });
        return copy;
    }

    public synchronized int getCount() {
        return notes.size();
    }

    public synchronized boolean removeNoteById(String id) {
        if (id == null || id.isEmpty()) return false;
        for (int i = 0; i < notes.size(); i++) {
            if (id.equals(notes.get(i).id)) {
                notes.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized void clearAll() {
        notes.clear();
        save();
    }

    public static String formatTimestamp(long timestampMs, AppLanguage lang) {
        if (timestampMs <= 0L) return "";
        Locale locale = Locale.ENGLISH;
        String pattern = "MMM d, HH:mm";
        if (lang == AppLanguage.ARABIC) {
            locale = new Locale("ar");
            pattern = "d MMM HH:mm";
        } else if (lang == AppLanguage.JAPANESE) {
            locale = Locale.JAPANESE;
            pattern = "M月d日 HH:mm";
        }
        try {
            return new SimpleDateFormat(pattern, locale).format(new Date(timestampMs));
        } catch (Exception e) {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(timestampMs));
        }
    }
}
