package com.Looka.jeane.comm;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.util.Log;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.skills.AppMatcher;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Safe phone-call and SMS helper using ACTION_DIAL, ACTION_SENDTO, and
 * optional READ_CONTACTS lookup (requested only on first contact-name query).
 * Avoids restricted CALL_PHONE and SEND_SMS permissions while supporting
 * Arabic, English, and Japanese voice commands.
 * Pure Java, zero lambdas.
 */
public final class CommunicationHelper {

    private static final String TAG = "CommunicationHelper";

    public enum ActionType {
        CALL,
        SMS
    }

    public static final class CommRequest {
        public final ActionType type;
        public final String recipient;
        public final String phoneNumber;
        public final String messageBody;
        public final boolean isPhoneNumber;

        CommRequest(
            ActionType type,
            String recipient,
            String phoneNumber,
            String messageBody,
            boolean isPhoneNumber
        ) {
            this.type = type;
            this.recipient = recipient;
            this.phoneNumber = phoneNumber;
            this.messageBody = messageBody;
            this.isPhoneNumber = isPhoneNumber;
        }
    }

    public static final class ContactMatch {
        public final String displayName;
        public final String phoneNumber;
        final int score;

        ContactMatch(String displayName, String phoneNumber, int score) {
            this.displayName = displayName;
            this.phoneNumber = phoneNumber;
            this.score = score;
        }
    }

    private CommunicationHelper() {}

    public static boolean hasContactsPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
            == PackageManager.PERMISSION_GRANTED;
    }

    public static CommRequest parse(String rawCommand, String normalizedCommand) {
        if (rawCommand == null || rawCommand.trim().isEmpty()) return null;
        String raw = convertArabicDigits(rawCommand.trim());
        String norm = normalizedCommand != null ? normalizedCommand.trim() : CommandText.normalize(raw).trim();

        CommRequest sms = parseSms(raw, norm);
        if (sms != null) return sms;

        return parseCall(raw, norm);
    }

    private static CommRequest parseCall(String raw, String norm) {
        String recipient = null;

        // Avoid matching "افتح الهاتف" / "فتح تطبيق الهاتف"
        if (norm.startsWith("افتح ") || norm.startsWith("open app ") || norm.startsWith("launch ")) {
            return null;
        }

        // Arabic call patterns
        String[] arPrefixes = new String[]{
            "اتصل بالرقم ", "اتصل علي الرقم ", "اتصل على الرقم ",
            "اتصل بي ", "اتصلي بي ", "اتصل ب ", "اتصلي ب ", "اتصال ب ",
            "اتصل علي ", "اتصل على ", "اتصلي علي ", "اتصلي على ",
            "اتصال علي ", "اتصال على ", "مكالمه الي ", "مكالمه الى ", "مكالمه مع ",
            "ممكن تتصل ب ", "ممكن تتصل على ", "ابغي اتصل ب ", "ابغى اتصل ب ", "بغيت نعيط ل ",
            "رن علي ", "رن على ", "دق علي ", "دق على ", "عيط ل ", "كلملي ", "كلم "
        };
        for (int i = 0; i < arPrefixes.length; i++) {
            String p = CommandText.normalize(arPrefixes[i]).trim();
            if (norm.startsWith(p + " ")) {
                recipient = norm.substring(p.length()).trim();
                break;
            }
        }

        // Handle attached Arabic "ب" prefix: e.g., "اتصل بأحمد" -> "باحمد" -> "احمد"
        if (recipient == null) {
            if (norm.startsWith("اتصل ب") && norm.length() > 7) {
                recipient = norm.substring(6).trim();
            } else if (norm.startsWith("اتصلي ب") && norm.length() > 8) {
                recipient = norm.substring(7).trim();
            } else if (norm.startsWith("اتصال ب") && norm.length() > 8) {
                recipient = norm.substring(7).trim();
            } else if (norm.startsWith("اتصل ل") && norm.length() > 7) {
                recipient = norm.substring(6).trim();
            } else if (norm.startsWith("اتصل ") && norm.length() > 5) {
                String after = norm.substring(5).trim();
                if (!after.equals("الهاتف") && !after.equals("تطبيق")) {
                    recipient = after;
                }
            }
        }

        // Extract raw digits if the user gave a phone number with '+'
        if (recipient != null) {
            String rawPhone = extractPhoneNumber(raw);
            if (rawPhone != null) {
                return new CommRequest(ActionType.CALL, rawPhone, rawPhone, "", true);
            }
            recipient = cleanRecipient(recipient);
            if (!recipient.isEmpty()) {
                return new CommRequest(ActionType.CALL, recipient, "", "", false);
            }
        }

        // English call patterns
        String lowerRaw = raw.toLowerCase(Locale.ROOT);
        String[] enPrefixes = new String[]{
            "make a phone call to ", "make a call to ", "place a call to ",
            "call number ", "dial number ", "can you call ", "please call ",
            "call ", "dial ", "ring ", "phone "
        };
        for (int i = 0; i < enPrefixes.length; i++) {
            String p = enPrefixes[i];
            if (lowerRaw.startsWith(p)) {
                String tail = raw.substring(p.length()).trim();
                String phone = extractPhoneNumber(tail);
                if (phone != null) {
                    return new CommRequest(ActionType.CALL, phone, phone, "", true);
                }
                String clean = cleanRecipient(tail);
                if (!clean.isEmpty()) {
                    boolean isShortPrefix = p.equals("call ") || p.equals("ring ") || p.equals("phone ");
                    if (isShortPrefix && isLikelyNonContactTarget(clean, false)) {
                        return null;
                    }
                    return new CommRequest(ActionType.CALL, clean, "", "", false);
                }
            }
        }

        // Japanese call patterns: "<name>に電話", "<name>に発信"
        String[] jaMarkers = new String[]{"に電話をかけて", "に電話して", "に電話", "に発信して", "に発信", "にコール"};
        for (int i = 0; i < jaMarkers.length; i++) {
            int idx = raw.indexOf(jaMarkers[i]);
            if (idx > 0) {
                String target = raw.substring(0, idx).trim();
                String phone = extractPhoneNumber(target);
                if (phone != null) {
                    return new CommRequest(ActionType.CALL, phone, phone, "", true);
                }
                if (!target.isEmpty()) {
                    return new CommRequest(ActionType.CALL, target, "", "", false);
                }
            }
        }

        return null;
    }

    private static CommRequest parseSms(String raw, String norm) {
        String lowerRaw = raw.toLowerCase(Locale.ROOT);

        // 1. Arabic SMS triggers (works with raw text so punctuation ':' and body are preserved)
        String[] arRawPrefixes = new String[]{
            "أرسل رسالة نصية إلى ", "ارسل رسالة نصية إلى ", "أرسل رسالة نصية الى ", "ارسل رسالة نصية الى ",
            "أرسل رسالة إلى ", "ارسل رسالة إلى ", "أرسل رسالة الى ", "ارسل رسالة الى ",
            "أرسل رساله إلى ", "ارسل رساله الى ", "أرسل رسالة لـ ", "ارسل رسالة لـ ",
            "أرسل رسالة ل ", "ارسل رسالة ل ", "أرسل رسالة ", "ارسل رسالة ", "ارسل رساله ",
            "أرسلي رسالة إلى ", "ارسلي رسالة إلى ", "ارسلي رسالة الى ", "ارسلي رسالة ",
            "ابعت رسالة إلى ", "ابعت رسالة الى ", "ابعت رسالة ل ", "ابعت رسالة ", "ابعت رساله ",
            "ابعث رسالة إلى ", "ابعث رسالة الى ", "ابعث رسالة ل ", "ابعث رسالة ", "ابعث رساله ",
            "بعث رسالة إلى ", "بعث رسالة ل ", "راسل "
        };
        for (int i = 0; i < arRawPrefixes.length; i++) {
            String p = arRawPrefixes[i];
            if (raw.startsWith(p)) {
                String rest = raw.substring(p.length()).trim();
                return buildSmsFromRest(rest, true);
            }
        }

        // Arabic SMS with bare normalized match fallback (e.g., diacritics or variant hamza)
        String[] arNormPrefixes = new String[]{
            "ارسل رساله نصيه الي ", "ارسل رساله الي ", "ارسل رساله ل ",
            "ابعت رساله الي ", "ابعت رساله ل ", "ابعث رساله الي ", "ابعث رساله ل ",
            "رساله نصيه الي ", "رساله الي "
        };
        for (int i = 0; i < arNormPrefixes.length; i++) {
            String p = arNormPrefixes[i];
            if (norm.startsWith(p)) {
                String rest = norm.substring(p.length()).trim();
                return buildSmsFromRest(rest, true);
            }
        }

        // Bare "أرسل رسالة" / "ابعت رسالة" with no recipient
        if (norm.equals("ارسل رساله") || norm.equals("ارسل رساله نصيه")
                || norm.equals("ابعت رساله") || norm.equals("ابعث رساله")
                || norm.equals("send sms") || norm.equals("send message") || norm.equals("send text")) {
            return new CommRequest(ActionType.SMS, "", "", "", false);
        }

        // 2. English SMS triggers
        String[] enPrefixes = new String[]{
            "send a text message to ", "send text message to ", "send an sms to ",
            "send sms to ", "send a message to ", "send message to ", "send a text to ",
            "send text to ", "message ", "text ", "sms "
        };
        for (int i = 0; i < enPrefixes.length; i++) {
            String p = enPrefixes[i];
            if (lowerRaw.startsWith(p)) {
                String rest = raw.substring(p.length()).trim();
                boolean isShortPrefix = p.equals("message ") || p.equals("text ") || p.equals("sms ");
                if (isShortPrefix && extractPhoneNumber(rest.split("\\s+", 2)[0]) == null
                        && isLikelyNonContactTarget(rest, true)) {
                    return null;
                }
                return buildSmsFromRest(rest, false);
            }
        }

        // 3. Japanese SMS triggers: "<name>に「body」とメッセージ", "<name>にSMS body"
        String[] jaSmsMarkers = new String[]{"にメッセージ", "にsms", "にSMS", "にメールを送"};
        for (int i = 0; i < jaSmsMarkers.length; i++) {
            int idx = raw.indexOf(jaSmsMarkers[i]);
            if (idx > 0) {
                String target = raw.substring(0, idx).trim();
                String body = raw.substring(idx + jaSmsMarkers[i].length()).trim();
                body = body.replaceAll("^[をに:：\\s]+", "").trim();
                String phone = extractPhoneNumber(target);
                if (phone != null) {
                    return new CommRequest(ActionType.SMS, phone, phone, body, true);
                }
                return new CommRequest(ActionType.SMS, target, "", body, false);
            }
        }

        return null;
    }

    private static CommRequest buildSmsFromRest(String rest, boolean isArabic) {
        if (rest == null || rest.trim().isEmpty()) {
            return new CommRequest(ActionType.SMS, "", "", "", false);
        }
        String recipient = rest.trim();
        String body = "";

        // Split by explicit punctuation first (":", "،", ",")
        int colonIdx = rest.indexOf(':');
        if (colonIdx < 0) colonIdx = rest.indexOf('：');
        if (colonIdx > 0) {
            recipient = rest.substring(0, colonIdx).trim();
            body = rest.substring(colonIdx + 1).trim();
        } else if (isArabic) {
            String[] arBodyMarkers = new String[]{
                " تقول ", " نصها ", " محتواها ", " مضمونها ", " فيها ", " بان ", " بأن ", " يقول ", " رسالة ", " رساله "
            };
            for (int i = 0; i < arBodyMarkers.length; i++) {
                int idx = rest.indexOf(arBodyMarkers[i]);
                if (idx > 0) {
                    recipient = rest.substring(0, idx).trim();
                    body = rest.substring(idx + arBodyMarkers[i].length()).trim();
                    break;
                }
            }
        } else {
            String lower = rest.toLowerCase(Locale.ROOT);
            String[] enBodyMarkers = new String[]{
                " saying ", " that ", " message ", " body "
            };
            for (int i = 0; i < enBodyMarkers.length; i++) {
                int idx = lower.indexOf(enBodyMarkers[i]);
                if (idx > 0) {
                    recipient = rest.substring(0, idx).trim();
                    body = rest.substring(idx + enBodyMarkers[i].length()).trim();
                    break;
                }
            }
        }

        // Handle phone number followed directly by message body (e.g., "0555123456 hello")
        if (body.isEmpty()) {
            String[] parts = rest.split("\\s+", 2);
            if (parts.length == 2) {
                String maybeNum = extractPhoneNumber(parts[0]);
                if (maybeNum != null) {
                    return new CommRequest(ActionType.SMS, maybeNum, maybeNum, parts[1].trim(), true);
                }
            }
        }

        String phone = extractPhoneNumber(recipient);
        if (phone != null) {
            return new CommRequest(ActionType.SMS, phone, phone, body, true);
        }

        String cleanRecip = cleanRecipient(recipient);
        if (cleanRecip.isEmpty()) {
            return new CommRequest(ActionType.SMS, "", "", body.isEmpty() ? rest.trim() : body, false);
        }
        return new CommRequest(ActionType.SMS, cleanRecip, "", body, false);
    }

    private static String cleanRecipient(String s) {
        if (s == null) return "";
        String out = s.replaceAll("[؟?!.,،。]+$", "").trim();
        String[] trailingFillers = new String[]{
            "من فضلك", "لو سمحت", "الان", "الآن", "please", "now", "right now"
        };
        for (int i = 0; i < trailingFillers.length; i++) {
            String f = trailingFillers[i];
            if (out.toLowerCase(Locale.ROOT).endsWith(" " + f)) {
                out = out.substring(0, out.length() - f.length() - 1).trim();
            }
        }
        if (out.startsWith("الرقم ")) {
            out = out.substring(6).trim();
        }
        return out;
    }

    private static boolean isLikelyNonContactTarget(String candidate, boolean isSms) {
        String lower = candidate.trim().toLowerCase(Locale.ROOT);
        if (lower.isEmpty()) return true;

        String[] nonContactStarts = isSms
            ? new String[]{
                "summary ", "summary", "processing", "editor", "file", "book", "books",
                "analysis", "extraction", "classification", "generation", "format",
                "queue", "broker", "passing", "body", "header", "encoding", "template",
                "to speech", "to image", "in a ", "about ", "of ", "for ", "is ", "are ",
                "was ", "were ", "the ", "a ", "an ", "this ", "that ", "it "
            }
            : new String[]{
                "it ", "it's", "this ", "that ", "back ", "stack", "method", "function",
                "api", "out ", "off ", "for ", "on ", "to ", "a ", "an ", "the ",
                "is ", "are ", "was ", "were ", "in ", "at ", "buffer", "tone", "number format",
                "specs", "spec", "review", "comparison"
            };
        for (int i = 0; i < nonContactStarts.length; i++) {
            if (lower.equals(nonContactStarts[i].trim()) || lower.startsWith(nonContactStarts[i])) {
                return true;
            }
        }
        // Reject long natural-language phrases with no body separator (":", "saying", "that")
        if (candidate.split("\\s+").length > 4
                && !candidate.contains(":") && !candidate.contains("：")
                && !lower.contains(" saying ") && !lower.contains(" that ")) {
            return true;
        }
        return false;
    }

    public static String convertArabicDigits(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') {
                sb.append((char) ('0' + (c - '\u0660')));
            } else if (c >= '\u06F0' && c <= '\u06F9') {
                sb.append((char) ('0' + (c - '\u06F0')));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String extractPhoneNumber(String input) {
        if (input == null) return null;
        String s = convertArabicDigits(input).trim();
        // Reject if letters exist inside candidate
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c)) {
                return null;
            }
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '0' && c <= '9') || (c == '+' && digits.length() == 0)) {
                digits.append(c);
            }
        }
        String cleaned = digits.toString();
        int digitCount = cleaned.startsWith("+") ? cleaned.length() - 1 : cleaned.length();
        return digitCount >= 3 ? cleaned : null;
    }

    public static List<ContactMatch> findContacts(Context context, String query) {
        List<ContactMatch> matches = new ArrayList<ContactMatch>();
        if (!hasContactsPermission(context) || query == null || query.trim().isEmpty()) {
            return matches;
        }

        String normQuery = CommandText.normalize(query).trim();
        String strippedQuery = (normQuery.startsWith("ال") && normQuery.length() > 3)
            ? normQuery.substring(2).trim()
            : normQuery;
        String latinQuery = containsArabic(strippedQuery)
            ? AppMatcher.transliterateArabicToLatin(strippedQuery)
            : "";

        ContentResolver resolver = context.getContentResolver();
        Cursor cursor = null;
        Set<String> seen = new HashSet<String>();
        try {
            cursor = resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                },
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            );
            if (cursor == null) return matches;

            int nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
            int numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
            while (cursor.moveToNext()) {
                String name = nameIdx >= 0 ? cursor.getString(nameIdx) : null;
                String number = numIdx >= 0 ? cursor.getString(numIdx) : null;
                if (name == null || number == null) continue;
                String cleanNumber = number.trim();
                if (cleanNumber.isEmpty()) continue;

                String key = name.trim().toLowerCase(Locale.ROOT) + "|" + cleanNumber.replaceAll("[^0-9+]", "");
                if (seen.contains(key)) continue;

                int score = scoreContact(name, normQuery, strippedQuery, latinQuery);
                if (score >= 55) {
                    seen.add(key);
                    matches.add(new ContactMatch(name.trim(), cleanNumber, score));
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Contacts lookup failed", e);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }

        Collections.sort(matches, new Comparator<ContactMatch>() {
            @Override
            public int compare(ContactMatch a, ContactMatch b) {
                if (b.score != a.score) return b.score - a.score;
                return a.displayName.compareToIgnoreCase(b.displayName);
            }
        });

        if (matches.size() > 15) {
            return matches.subList(0, 15);
        }
        return matches;
    }

    private static int scoreContact(
        String displayName,
        String normQuery,
        String strippedQuery,
        String latinQuery
    ) {
        String normName = CommandText.normalize(displayName).trim();
        if (normName.isEmpty()) return 0;

        int s1 = scoreStringPair(normName, normQuery);
        int s2 = strippedQuery.equals(normQuery) ? 0 : scoreStringPair(normName, strippedQuery);
        int s3 = latinQuery.isEmpty() ? 0 : scoreStringPair(normName, latinQuery);
        return Math.max(s1, Math.max(s2, s3));
    }

    private static int scoreStringPair(String name, String query) {
        if (query == null || query.isEmpty()) return 0;
        if (name.equals(query)) return 100;
        if ((" " + name + " ").contains(" " + query + " ")) return 90;
        if (name.startsWith(query)) return 85;
        if (query.length() >= 2 && name.contains(query)) return 70;
        if (name.length() >= 2 && query.contains(name)) return 60;
        return 0;
    }

    private static boolean containsArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0600' && c <= '\u06FF') return true;
        }
        return false;
    }

    public static boolean openDialer(Context context, String phoneNumber) {
        String clean = phoneNumber != null ? phoneNumber.replaceAll("[^0-9+*#]", "") : "";
        Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + clean));
        dialIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return IntentLauncher.launch(context, dialIntent);
    }

    public static boolean openSmsComposer(Context context, String phoneNumber, String body) {
        String clean = phoneNumber != null ? phoneNumber.replaceAll("[^0-9+*#]", "") : "";
        Intent smsTo = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + clean));
        if (body != null && !body.isEmpty()) {
            smsTo.putExtra("sms_body", body);
        }
        smsTo.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (IntentLauncher.launch(context, smsTo)) {
            return true;
        }

        Intent smsFallback = new Intent(Intent.ACTION_SENDTO, Uri.parse("sms:" + clean));
        if (body != null && !body.isEmpty()) {
            smsFallback.putExtra("sms_body", body);
        }
        smsFallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return IntentLauncher.launch(context, smsFallback);
    }
}
