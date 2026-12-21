package com.Looka.jeane.memory;

import android.content.Context;
import android.content.SharedPreferences;
import com.Looka.jeane.core.AppLanguage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Device-local chat session history store (SharedPreferences + JSON).
 * Keeps up to 20 sessions with up to 40 messages each and auto-titles from
 * the first user message. Pure Java, zero external libraries, zero lambdas.
 */
public class ConversationHistoryStore {

    private static final String PREFS_NAME = "jeanne_chat_history";
    private static final String KEY_SESSIONS = "sessions_json";
    public static final int MAX_SESSIONS = 20;
    public static final int MAX_MESSAGES_PER_SESSION = 40;

    public static final class ChatMessage {
        public final String sender;
        public final String text;
        public final String langCode;
        public final long timestampMs;

        ChatMessage(String sender, String text, String langCode, long timestampMs) {
            this.sender = sender;
            this.text = text;
            this.langCode = langCode != null ? langCode : "ar";
            this.timestampMs = timestampMs;
        }
    }

    public static final class ChatSession {
        public final String id;
        public String title;
        public long updatedAtMs;
        public final List<ChatMessage> messages = new ArrayList<ChatMessage>();

        ChatSession(String id, String title, long updatedAtMs) {
            this.id = id;
            this.title = title;
            this.updatedAtMs = updatedAtMs;
        }
    }

    private final SharedPreferences prefs;
    private final List<ChatSession> sessions = new ArrayList<ChatSession>();
    private String activeSessionId = null;

    public ConversationHistoryStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load();
    }

    private synchronized void load() {
        sessions.clear();
        try {
            String raw = prefs.getString(KEY_SESSIONS, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String id = obj.optString("id", "").trim();
                if (id.isEmpty()) id = UUID.randomUUID().toString();
                String title = obj.optString("title", "").trim();
                long updatedAt = obj.optLong("updatedAt", 0L);
                ChatSession session = new ChatSession(id, title, updatedAt);

                JSONArray msgArr = obj.optJSONArray("messages");
                if (msgArr != null) {
                    for (int m = 0; m < msgArr.length() && session.messages.size() < MAX_MESSAGES_PER_SESSION; m++) {
                        JSONObject mObj = msgArr.optJSONObject(m);
                        if (mObj == null) continue;
                        String sender = mObj.optString("sender", "JEANNE");
                        String text = mObj.optString("text", "").trim();
                        String langCode = mObj.optString("lang", "ar");
                        long ts = mObj.optLong("ts", 0L);
                        if (!text.isEmpty()) {
                            session.messages.add(new ChatMessage(sender, text, langCode, ts));
                        }
                    }
                }
                if (!session.messages.isEmpty()) {
                    sessions.add(session);
                }
            }
        } catch (Exception ignored) {}
    }

    private synchronized void save() {
        JSONArray arr = new JSONArray();
        try {
            for (int i = 0; i < sessions.size(); i++) {
                ChatSession s = sessions.get(i);
                JSONObject obj = new JSONObject();
                obj.put("id", s.id);
                obj.put("title", s.title);
                obj.put("updatedAt", s.updatedAtMs);
                JSONArray msgArr = new JSONArray();
                for (int m = 0; m < s.messages.size(); m++) {
                    ChatMessage msg = s.messages.get(m);
                    JSONObject mObj = new JSONObject();
                    mObj.put("sender", msg.sender);
                    mObj.put("text", msg.text);
                    mObj.put("lang", msg.langCode);
                    mObj.put("ts", msg.timestampMs);
                    msgArr.put(mObj);
                }
                obj.put("messages", msgArr);
                arr.put(obj);
            }
        } catch (Exception ignored) {}
        prefs.edit().putString(KEY_SESSIONS, arr.toString()).apply();
    }

    public synchronized void recordMessage(String sender, String text, AppLanguage language) {
        if (text == null) return;
        String clean = text.trim();
        if (clean.isEmpty()) return;
        String safeSender = (sender != null && !sender.isEmpty()) ? sender : "JEANNE";
        String langCode = language != null ? language.getCode() : "ar";
        long now = System.currentTimeMillis();

        ChatSession session = findActiveSession();
        if (session == null) {
            // Do not create a history session for welcome messages before user interaction
            if (!"YOU".equals(safeSender)) {
                return;
            }
            session = new ChatSession(UUID.randomUUID().toString(), buildTitle(clean), now);
            sessions.add(session);
            activeSessionId = session.id;
            trimOldSessions();
        }

        if ("YOU".equals(safeSender) && shouldAutoTitle(session)) {
            session.title = buildTitle(clean);
        }

        session.messages.add(new ChatMessage(safeSender, clean, langCode, now));
        while (session.messages.size() > MAX_MESSAGES_PER_SESSION) {
            session.messages.remove(0);
        }
        session.updatedAtMs = now;
        save();
    }

    public synchronized void startNewSession() {
        activeSessionId = null;
    }

    public synchronized List<ChatSession> getSessions() {
        List<ChatSession> copy = new ArrayList<ChatSession>(sessions);
        Collections.sort(copy, new Comparator<ChatSession>() {
            @Override
            public int compare(ChatSession a, ChatSession b) {
                if (b.updatedAtMs > a.updatedAtMs) return 1;
                if (b.updatedAtMs < a.updatedAtMs) return -1;
                return 0;
            }
        });
        return copy;
    }

    public synchronized int getSessionCount() {
        return sessions.size();
    }

    public synchronized boolean removeSessionById(String id) {
        if (id == null || id.isEmpty()) return false;
        for (int i = 0; i < sessions.size(); i++) {
            if (id.equals(sessions.get(i).id)) {
                sessions.remove(i);
                if (id.equals(activeSessionId)) {
                    activeSessionId = null;
                }
                save();
                return true;
            }
        }
        return false;
    }

    public synchronized void clearAll() {
        sessions.clear();
        activeSessionId = null;
        save();
    }

    private ChatSession findActiveSession() {
        if (activeSessionId == null) return null;
        for (int i = 0; i < sessions.size(); i++) {
            if (activeSessionId.equals(sessions.get(i).id)) {
                return sessions.get(i);
            }
        }
        return null;
    }

    private boolean shouldAutoTitle(ChatSession session) {
        for (int i = 0; i < session.messages.size(); i++) {
            if ("YOU".equals(session.messages.get(i).sender)) {
                return false;
            }
        }
        return true;
    }

    private void trimOldSessions() {
        while (sessions.size() > MAX_SESSIONS) {
            int oldestIdx = 0;
            long oldestTs = sessions.get(0).updatedAtMs;
            for (int i = 1; i < sessions.size(); i++) {
                if (sessions.get(i).updatedAtMs < oldestTs) {
                    oldestTs = sessions.get(i).updatedAtMs;
                    oldestIdx = i;
                }
            }
            if (sessions.get(oldestIdx).id.equals(activeSessionId)) {
                break;
            }
            sessions.remove(oldestIdx);
        }
    }

    private String buildTitle(String text) {
        String clean = text.trim().replaceAll("\\s+", " ");
        if (clean.length() <= 44) return clean;
        return clean.substring(0, 44).trim() + "...";
    }

    public static String formatSessionForCopy(ChatSession session, AppLanguage lang) {
        if (session == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(session.title).append("\n");
        String ts = QuickNotesStore.formatTimestamp(session.updatedAtMs, lang);
        if (!ts.isEmpty()) {
            sb.append(ts).append("\n");
        }
        sb.append("\n");
        for (int i = 0; i < session.messages.size(); i++) {
            ChatMessage msg = session.messages.get(i);
            sb.append(msg.sender).append(": ").append(msg.text).append("\n");
        }
        return sb.toString().trim();
    }
}
