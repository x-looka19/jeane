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
 * Pure Java, strictly device-local persistent memory built on SharedPreferences + JSON.
 * Stores user facts/preferences and learned custom command aliases.
 * Zero external libraries, zero lambdas, completely deletable by the user.
 */
public class LocalMemoryStore {

    private static final String PREFS_NAME = "jeanne_local_memory";
    private static final String KEY_FACTS = "facts_json";
    private static final String KEY_ALIASES = "aliases_json";
    public static final int MAX_FACTS = 50;
    public static final int MAX_ALIASES = 40;

    public static final int STATUS_ADDED = 0;
    public static final int STATUS_UPDATED = 1;
    public static final int STATUS_EMPTY = 2;
    public static final int STATUS_DUPLICATE = 3;
    public static final int STATUS_FULL = 4;

    public static final class CustomCommand {
        public final String trigger;
        public final String normalizedTrigger;
        public final String targetAction;

        CustomCommand(String trigger, String normalizedTrigger, String targetAction) {
            this.trigger = trigger;
            this.normalizedTrigger = normalizedTrigger;
            this.targetAction = targetAction;
        }
    }

    private final SharedPreferences prefs;
    private final List<String> facts = new ArrayList<String>();
    private final List<CustomCommand> aliases = new ArrayList<CustomCommand>();

    public LocalMemoryStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load();
    }

    private synchronized void load() {
        facts.clear();
        aliases.clear();

        try {
            String rawFacts = prefs.getString(KEY_FACTS, "[]");
            JSONArray arr = new JSONArray(rawFacts);
            for (int i = 0; i < arr.length(); i++) {
                String fact = arr.optString(i, "").trim();
                if (!fact.isEmpty()) {
                    facts.add(fact);
                }
            }
        } catch (Exception ignored) {}

        try {
            String rawAliases = prefs.getString(KEY_ALIASES, "[]");
            JSONArray arr = new JSONArray(rawAliases);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String trig = obj.optString("trigger", "").trim();
                String action = obj.optString("action", "").trim();
                if (!trig.isEmpty() && !action.isEmpty()) {
                    aliases.add(new CustomCommand(trig, CommandText.normalize(trig).trim(), action));
                }
            }
        } catch (Exception ignored) {}
    }

    private synchronized void save() {
        JSONArray factArr = new JSONArray();
        for (int i = 0; i < facts.size(); i++) {
            factArr.put(facts.get(i));
        }
        JSONArray aliasArr = new JSONArray();
        try {
            for (int i = 0; i < aliases.size(); i++) {
                CustomCommand c = aliases.get(i);
                JSONObject obj = new JSONObject();
                obj.put("trigger", c.trigger);
                obj.put("action", c.targetAction);
                aliasArr.put(obj);
            }
        } catch (Exception ignored) {}

        prefs.edit()
            .putString(KEY_FACTS, factArr.toString())
            .putString(KEY_ALIASES, aliasArr.toString())
            .apply();
    }

    public synchronized boolean saveFact(String fact) {
        if (fact == null) return false;
        String clean = fact.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return false;
        String normClean = CommandText.normalize(clean).trim();

        for (int i = 0; i < facts.size(); i++) {
            if (CommandText.normalize(facts.get(i)).trim().equals(normClean)) {
                return false;
            }
        }

        facts.add(clean);
        while (facts.size() > MAX_FACTS) {
            facts.remove(0);
        }
        save();
        return true;
    }

    public synchronized void learnCommand(String trigger, String targetAction) {
        if (trigger == null || targetAction == null) return;
        String cleanTrig = trigger.trim().replaceAll("\\s+", " ");
        String cleanAction = targetAction.trim().replaceAll("\\s+", " ");
        if (cleanTrig.isEmpty() || cleanAction.isEmpty()) return;

        String normTrig = CommandText.normalize(cleanTrig).trim();
        if (normTrig.isEmpty()) return;

        for (int i = 0; i < aliases.size(); i++) {
            if (aliases.get(i).normalizedTrigger.equals(normTrig)) {
                aliases.set(i, new CustomCommand(cleanTrig, normTrig, cleanAction));
                save();
                return;
            }
        }

        aliases.add(new CustomCommand(cleanTrig, normTrig, cleanAction));
        while (aliases.size() > MAX_ALIASES) {
            aliases.remove(0);
        }
        save();
    }

    public synchronized String resolveAlias(String normalizedCommand) {
        if (normalizedCommand == null) return null;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return null;

        for (int i = 0; i < aliases.size(); i++) {
            CustomCommand c = aliases.get(i);
            if (c.normalizedTrigger.equals(trimmed)) {
                return c.targetAction;
            }
        }
        return null;
    }

    public synchronized int forgetMatching(String query) {
        if (query == null || query.trim().isEmpty()) return 0;
        String normQ = CommandText.normalize(query).trim();
        if (normQ.isEmpty()) return 0;

        int removed = 0;
        for (int i = facts.size() - 1; i >= 0; i--) {
            String nf = CommandText.normalize(facts.get(i)).trim();
            if (nf.equals(normQ) || nf.contains(normQ) || (normQ.length() >= 3 && normQ.contains(nf))) {
                facts.remove(i);
                removed++;
            }
        }

        for (int i = aliases.size() - 1; i >= 0; i--) {
            CustomCommand c = aliases.get(i);
            String na = CommandText.normalize(c.targetAction).trim();
            if (c.normalizedTrigger.equals(normQ)
                    || c.normalizedTrigger.contains(normQ)
                    || na.contains(normQ)) {
                aliases.remove(i);
                removed++;
            }
        }

        if (removed > 0) {
            save();
        }
        return removed;
    }

    public synchronized void clearAll() {
        facts.clear();
        aliases.clear();
        save();
    }

    public synchronized List<String> getFacts() {
        return new ArrayList<String>(facts);
    }

    public synchronized List<CustomCommand> getAliases() {
        List<CustomCommand> copy = new ArrayList<CustomCommand>(aliases);
        Collections.sort(copy, new Comparator<CustomCommand>() {
            @Override
            public int compare(CustomCommand a, CustomCommand b) {
                return a.trigger.compareToIgnoreCase(b.trigger);
            }
        });
        return copy;
    }

    public synchronized int getFactCount() {
        return facts.size();
    }

    public synchronized int getAliasCount() {
        return aliases.size();
    }

    public synchronized int addFactStrict(String fact) {
        if (fact == null) return STATUS_EMPTY;
        String clean = fact.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return STATUS_EMPTY;
        String normClean = CommandText.normalize(clean).trim();
        for (int i = 0; i < facts.size(); i++) {
            if (CommandText.normalize(facts.get(i)).trim().equals(normClean)) {
                return STATUS_DUPLICATE;
            }
        }
        if (facts.size() >= MAX_FACTS) {
            return STATUS_FULL;
        }
        facts.add(clean);
        save();
        return STATUS_ADDED;
    }

    public synchronized int saveAliasStrict(String trigger, String targetAction) {
        if (trigger == null || targetAction == null) return STATUS_EMPTY;
        String cleanTrig = trigger.trim().replaceAll("\\s+", " ");
        String cleanAction = targetAction.trim().replaceAll("\\s+", " ");
        if (cleanTrig.isEmpty() || cleanAction.isEmpty()) return STATUS_EMPTY;

        String normTrig = CommandText.normalize(cleanTrig).trim();
        if (normTrig.isEmpty()) return STATUS_EMPTY;

        for (int i = 0; i < aliases.size(); i++) {
            if (aliases.get(i).normalizedTrigger.equals(normTrig)) {
                aliases.set(i, new CustomCommand(cleanTrig, normTrig, cleanAction));
                save();
                return STATUS_UPDATED;
            }
        }
        if (aliases.size() >= MAX_ALIASES) {
            return STATUS_FULL;
        }
        aliases.add(new CustomCommand(cleanTrig, normTrig, cleanAction));
        save();
        return STATUS_ADDED;
    }

    public synchronized boolean removeFact(String fact) {
        if (fact == null) return false;
        String clean = fact.trim();
        if (clean.isEmpty()) return false;

        for (int i = 0; i < facts.size(); i++) {
            if (facts.get(i).equals(clean)) {
                facts.remove(i);
                save();
                return true;
            }
        }

        String normTarget = CommandText.normalize(clean).trim();
        for (int i = 0; i < facts.size(); i++) {
            if (CommandText.normalize(facts.get(i)).trim().equals(normTarget)) {
                facts.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized boolean removeAlias(String trigger) {
        if (trigger == null) return false;
        String normTarget = CommandText.normalize(trigger).trim();
        if (normTarget.isEmpty()) return false;

        for (int i = 0; i < aliases.size(); i++) {
            if (aliases.get(i).normalizedTrigger.equals(normTarget)) {
                aliases.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized String buildAiContextSummary() {
        if (facts.isEmpty() && aliases.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (!facts.isEmpty()) {
            sb.append("Saved user preferences and facts: ");
            for (int i = 0; i < facts.size(); i++) {
                if (i > 0) sb.append("; ");
                sb.append(facts.get(i));
            }
            sb.append(". ");
        }
        if (!aliases.isEmpty()) {
            sb.append("Custom voice commands taught by the user: ");
            for (int i = 0; i < aliases.size(); i++) {
                if (i > 0) sb.append("; ");
                CustomCommand c = aliases.get(i);
                sb.append(c.trigger).append(" -> ").append(c.targetAction);
            }
            sb.append(".");
        }
        return sb.toString().trim();
    }
}
