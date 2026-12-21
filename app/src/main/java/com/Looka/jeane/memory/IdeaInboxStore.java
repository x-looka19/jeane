package com.Looka.jeane.memory;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Device-local store for raw and polished app ideas (SharedPreferences + JSON).
 * Capped at 40 ideas, with timestamp, short title, raw text, and optional polished prompt.
 * Pure Java, zero external libraries, zero lambdas.
 */
public class IdeaInboxStore {

    private static final String PREFS_NAME = "jeanne_idea_inbox";
    private static final String KEY_IDEAS = "ideas_json";
    public static final int MAX_IDEAS = 40;

    public static final int STATUS_ADDED = 0;
    public static final int STATUS_EMPTY = 1;
    public static final int STATUS_FULL = 2;

    public static final class IdeaEntry {
        public final String id;
        public final String title;
        public final String rawText;
        public final String polishedText;
        public final long timestampMs;

        IdeaEntry(String id, String title, String rawText, String polishedText, long timestampMs) {
            this.id = id;
            this.title = title;
            this.rawText = rawText;
            this.polishedText = polishedText != null ? polishedText : "";
            this.timestampMs = timestampMs;
        }

        public boolean hasPolished() {
            return polishedText != null && !polishedText.trim().isEmpty();
        }
    }

    public static final class AddResult {
        public final int status;
        public final IdeaEntry entry;

        AddResult(int status, IdeaEntry entry) {
            this.status = status;
            this.entry = entry;
        }
    }

    private final SharedPreferences prefs;
    private final List<IdeaEntry> ideas = new ArrayList<IdeaEntry>();

    public IdeaInboxStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load();
    }

    private synchronized void load() {
        ideas.clear();
        try {
            String raw = prefs.getString(KEY_IDEAS, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String id = obj.optString("id", "").trim();
                String text = obj.optString("raw", "").trim();
                if (text.isEmpty()) continue;
                if (id.isEmpty()) id = UUID.randomUUID().toString();
                String title = obj.optString("title", buildShortTitle(text)).trim();
                String polished = obj.optString("polished", "").trim();
                long ts = obj.optLong("ts", 0L);
                ideas.add(new IdeaEntry(id, title, text, polished, ts));
            }
        } catch (Exception ignored) {}
    }

    private synchronized void save() {
        JSONArray arr = new JSONArray();
        try {
            for (int i = 0; i < ideas.size(); i++) {
                IdeaEntry e = ideas.get(i);
                JSONObject obj = new JSONObject();
                obj.put("id", e.id);
                obj.put("title", e.title);
                obj.put("raw", e.rawText);
                obj.put("polished", e.polishedText);
                obj.put("ts", e.timestampMs);
                arr.put(obj);
            }
        } catch (Exception ignored) {}
        prefs.edit().putString(KEY_IDEAS, arr.toString()).apply();
    }

    public synchronized AddResult addIdea(String rawText) {
        if (rawText == null) return new AddResult(STATUS_EMPTY, null);
        String clean = rawText.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return new AddResult(STATUS_EMPTY, null);
        if (ideas.size() >= MAX_IDEAS) {
            return new AddResult(STATUS_FULL, null);
        }
        String id = UUID.randomUUID().toString();
        IdeaEntry entry = new IdeaEntry(id, buildShortTitle(clean), clean, "", System.currentTimeMillis());
        ideas.add(entry);
        save();
        return new AddResult(STATUS_ADDED, entry);
    }

    public synchronized boolean updatePolishedText(String id, String polishedText) {
        if (id == null || id.isEmpty() || polishedText == null) return false;
        String clean = polishedText.trim();
        if (clean.isEmpty()) return false;
        for (int i = 0; i < ideas.size(); i++) {
            IdeaEntry old = ideas.get(i);
            if (id.equals(old.id)) {
                ideas.set(i, new IdeaEntry(old.id, old.title, old.rawText, clean, old.timestampMs));
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized List<IdeaEntry> getIdeas() {
        List<IdeaEntry> copy = new ArrayList<IdeaEntry>(ideas);
        Collections.sort(copy, new Comparator<IdeaEntry>() {
            @Override
            public int compare(IdeaEntry a, IdeaEntry b) {
                if (b.timestampMs > a.timestampMs) return 1;
                if (b.timestampMs < a.timestampMs) return -1;
                return 0;
            }
        });
        return copy;
    }

    public synchronized int getCount() {
        return ideas.size();
    }

    public synchronized boolean removeById(String id) {
        if (id == null || id.isEmpty()) return false;
        for (int i = 0; i < ideas.size(); i++) {
            if (id.equals(ideas.get(i).id)) {
                ideas.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized void clearAll() {
        ideas.clear();
        save();
    }

    public static String buildShortTitle(String text) {
        if (text == null) return "";
        String clean = text.trim().replaceAll("\\s+", " ");
        if (clean.length() <= 42) return clean;
        return clean.substring(0, 42).trim() + "...";
    }
}
