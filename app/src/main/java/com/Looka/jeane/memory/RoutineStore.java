package com.Looka.jeane.memory;

import android.content.Context;
import android.content.SharedPreferences;
import com.Looka.jeane.core.CommandText;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Device-local multi-step routine store (SharedPreferences + JSON).
 * Capped at 25 routines and 6 ordered steps per routine.
 * Pure Java, zero external libraries, zero lambdas.
 */
public class RoutineStore {

    private static final String PREFS_NAME = "jeanne_routines";
    private static final String KEY_ROUTINES = "routines_json";
    public static final int MAX_ROUTINES = 25;
    public static final int MAX_STEPS = 6;

    public static final int STATUS_ADDED = 0;
    public static final int STATUS_UPDATED = 1;
    public static final int STATUS_EMPTY = 2;
    public static final int STATUS_FULL = 3;

    public static final class RoutineEntry {
        public final String name;
        public final String normalizedName;
        public final List<String> steps;

        RoutineEntry(String name, String normalizedName, List<String> steps) {
            this.name = name;
            this.normalizedName = normalizedName;
            this.steps = Collections.unmodifiableList(new ArrayList<String>(steps));
        }
    }

    private final SharedPreferences prefs;
    private final List<RoutineEntry> routines = new ArrayList<RoutineEntry>();

    public RoutineStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load();
    }

    private synchronized void load() {
        routines.clear();
        try {
            String raw = prefs.getString(KEY_ROUTINES, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String name = obj.optString("name", "").trim();
                JSONArray stepArr = obj.optJSONArray("steps");
                if (name.isEmpty() || stepArr == null || stepArr.length() == 0) continue;
                List<String> steps = new ArrayList<String>();
                for (int s = 0; s < stepArr.length() && steps.size() < MAX_STEPS; s++) {
                    String st = stepArr.optString(s, "").trim();
                    if (!st.isEmpty()) steps.add(st);
                }
                if (!steps.isEmpty()) {
                    routines.add(new RoutineEntry(name, CommandText.normalize(name).trim(), steps));
                }
            }
        } catch (Exception ignored) {}
    }

    private synchronized void save() {
        JSONArray arr = new JSONArray();
        try {
            for (int i = 0; i < routines.size(); i++) {
                RoutineEntry r = routines.get(i);
                JSONObject obj = new JSONObject();
                obj.put("name", r.name);
                JSONArray stepArr = new JSONArray();
                for (int s = 0; s < r.steps.size(); s++) {
                    stepArr.put(r.steps.get(s));
                }
                obj.put("steps", stepArr);
                arr.put(obj);
            }
        } catch (Exception ignored) {}
        prefs.edit().putString(KEY_ROUTINES, arr.toString()).apply();
    }

    public synchronized int saveRoutine(String name, List<String> rawSteps) {
        if (name == null || rawSteps == null) return STATUS_EMPTY;
        String cleanName = name.trim().replaceAll("\\s+", " ");
        if (cleanName.isEmpty()) return STATUS_EMPTY;
        String normName = CommandText.normalize(cleanName).trim();
        if (normName.isEmpty()) return STATUS_EMPTY;

        List<String> cleanSteps = new ArrayList<String>();
        for (int i = 0; i < rawSteps.size() && cleanSteps.size() < MAX_STEPS; i++) {
            String step = rawSteps.get(i);
            if (step == null) continue;
            String trimmed = step.trim().replaceAll("\\s+", " ");
            if (!trimmed.isEmpty()) {
                cleanSteps.add(trimmed);
            }
        }
        if (cleanSteps.isEmpty()) return STATUS_EMPTY;

        for (int i = 0; i < routines.size(); i++) {
            if (routines.get(i).normalizedName.equals(normName)) {
                routines.set(i, new RoutineEntry(cleanName, normName, cleanSteps));
                save();
                return STATUS_UPDATED;
            }
        }
        if (routines.size() >= MAX_ROUTINES) {
            return STATUS_FULL;
        }
        routines.add(new RoutineEntry(cleanName, normName, cleanSteps));
        save();
        return STATUS_ADDED;
    }

    public synchronized RoutineEntry findByName(String rawOrNormalizedName) {
        if (rawOrNormalizedName == null) return null;
        String norm = CommandText.normalize(rawOrNormalizedName).trim();
        if (norm.isEmpty()) return null;
        for (int i = 0; i < routines.size(); i++) {
            RoutineEntry r = routines.get(i);
            if (r.normalizedName.equals(norm)) {
                return r;
            }
        }
        return null;
    }

    public synchronized boolean removeByName(String rawOrNormalizedName) {
        if (rawOrNormalizedName == null) return false;
        String norm = CommandText.normalize(rawOrNormalizedName).trim();
        if (norm.isEmpty()) return false;
        for (int i = 0; i < routines.size(); i++) {
            if (routines.get(i).normalizedName.equals(norm)) {
                routines.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized List<RoutineEntry> getRoutines() {
        List<RoutineEntry> copy = new ArrayList<RoutineEntry>(routines);
        Collections.sort(copy, new Comparator<RoutineEntry>() {
            @Override
            public int compare(RoutineEntry a, RoutineEntry b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        return copy;
    }

    public synchronized int getCount() {
        return routines.size();
    }

    public synchronized void clearAll() {
        routines.clear();
        save();
    }

    public static List<String> parseSteps(String rawSteps) {
        List<String> steps = new ArrayList<String>();
        if (rawSteps == null || rawSteps.trim().isEmpty()) return steps;
        String[] parts = rawSteps.split(
            "\\s*(?:[,،;؛、]|\\band\\s+then\\b|\\bthen\\b|\\bثم\\b|\\bوثم\\b|そして)\\s*"
        );
        for (int i = 0; i < parts.length && steps.size() < MAX_STEPS; i++) {
            String s = parts[i].trim();
            if (!s.isEmpty()) {
                steps.add(s);
            }
        }
        return steps;
    }
}
