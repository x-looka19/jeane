package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import com.Looka.jeane.comm.CommunicationHelper;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;
import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles alarms, countdown timers, reminders, and calendar events strictly
 * via built-in Android system intents (AlarmClock & CalendarContract).
 * Zero external libraries, pure Java, zero lambdas.
 */
public class ScheduleSkill implements Skill {

    private static final Pattern TIME_COLON = Pattern.compile("\\b(\\d{1,2})\\s*[:：]\\s*(\\d{2})\\b");
    private static final Pattern HOUR_ONLY_AR = Pattern.compile("(?:الساعة|الساعه|ساعه|ساعة|على|علي|في)\\s+(\\d{1,2})(?!\\s*[:：])");
    private static final Pattern HOUR_ONLY_EN = Pattern.compile("(?:at|for)\\s+(\\d{1,2})(?:\\s*(am|pm))?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOUR_JA = Pattern.compile("(\\d{1,2})\\s*時(?:\\s*(\\d{1,2})\\s*分|(半))?");
    private static final Pattern NUMBER_UNIT = Pattern.compile("(\\d+)\\s*(ثانيه|ثانية|ثواني|دقيقه|دقيقة|دقائق|ساعه|ساعة|ساعات|seconds?|secs?|minutes?|mins?|hours?|hrs?|秒|分|時間|ث(?![\\p{L}])|د(?![\\p{L}]))");

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (normalizedCommand == null) return false;
        if (isInformationalOrCodingQuery(normalizedCommand)) return false;
        return isShowAlarmsCommand(normalizedCommand)
            || isTimerCommand(normalizedCommand)
            || isAlarmCommand(normalizedCommand)
            || isCalendarCommand(normalizedCommand);
    }

    private boolean isInformationalOrCodingQuery(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "what is ", "what are ", "what does ", "how does ", "how do ", "how to ",
            "why does ", "why is ", "explain ", "write ", "code ", "class ", "difference between",
            "in java", "in android", "in kotlin", "wake lock", "wakelock", "countdowntimer",
            "ما هو ", "ما هي ", "ماذا يعني ", "كيف يعمل ", "كيف اعمل ", "اشرح ", "اشرحلي ",
            "لماذا ", "اكتب كود", "في جافا", "في اندرويد",
            "とは", "説明して", "教えて", "違いは", "仕組み");
    }

    private boolean isShowAlarmsCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "افتح المنبهات", "عرض المنبهات", "المنبهات", "كل المنبهات",
            "show alarms", "list alarms", "open alarms", "my alarms",
            "アラーム一覧", "アラームを開いて");
    }

    private boolean isTimerCommand(String norm) {
        if (CommandText.containsAny(norm, "موقت", "تايمر", "timer", "countdown")
                || CommandText.containsAnyPhrase(norm, "العداد", "タイマー", "カウントダウン")) {
            return true;
        }
        return false;
    }

    private boolean isAlarmCommand(String norm) {
        if (isShowAlarmsCommand(norm)) return false;
        return CommandText.containsAny(norm, "منبه", "المنبه", "ايقظني", "صحيني", "alarm")
            || CommandText.containsAnyPhrase(norm,
                "wake me up", "wake me at", "wake me ", "set alarm", "set an alarm",
                "アラーム", "目覚まし");
    }

    private boolean isCalendarCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "ذكرني", "فكرني", "اضف موعد", "اضف الي التقويم", "اضف في التقويم",
            "اضف حدث", "موعد جديد", "سجل موعد", "سجل في الجدول", "اضف للجدول",
            "add event", "new event", "add to calendar", "calendar event",
            "remind me", "create reminder", "set reminder", "set a reminder",
            "schedule a ", "schedule an ", "schedule meeting", "schedule event",
            "book appointment", "new appointment",
            "予定に追加", "カレンダーに追加", "リマインダー", "予定を作成");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        String raw = CommunicationHelper.convertArabicDigits(rawCommand != null ? rawCommand.trim() : "");

        if (isShowAlarmsCommand(normalizedCommand)) {
            Intent showIntent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            showIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            boolean opened = IntentLauncher.launch(context, showIntent);
            if (language == AppLanguage.ENGLISH) {
                return opened ? "Opening your alarms." : "Couldn't open the Clock app.";
            }
            if (language == AppLanguage.JAPANESE) {
                return opened ? "アラーム一覧を開きます。" : "時計アプリを開けませんでした。";
            }
            return opened ? "حاضر، أفتح قائمة المنبهات." : "تعذر فتح تطبيق الساعة.";
        }

        if (isTimerCommand(normalizedCommand)) {
            return handleTimer(context, raw, normalizedCommand, language);
        }

        if (isAlarmCommand(normalizedCommand)) {
            return handleAlarm(context, raw, normalizedCommand, language);
        }

        return handleCalendarEvent(context, raw, normalizedCommand, language);
    }

    private String handleAlarm(Context context, String raw, String norm, AppLanguage lang) {
        int[] hourMin = parseHourMinute(raw, norm);
        String label = extractAlarmLabel(raw, lang);

        Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM);
        intent.putExtra(AlarmClock.EXTRA_SKIP_UI, false);
        if (label != null && !label.isEmpty()) {
            intent.putExtra(AlarmClock.EXTRA_MESSAGE, label);
        }
        if (hourMin != null) {
            intent.putExtra(AlarmClock.EXTRA_HOUR, hourMin[0]);
            intent.putExtra(AlarmClock.EXTRA_MINUTES, hourMin[1]);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        boolean opened = IntentLauncher.launch(context, intent);
        if (!opened) {
            if (lang == AppLanguage.ENGLISH) return "Couldn't open the Clock app to set an alarm.";
            if (lang == AppLanguage.JAPANESE) return "アラームを設定する時計アプリを開けませんでした。";
            return "تعذر فتح تطبيق الساعة لضبط المنبه.";
        }

        if (hourMin != null) {
            String formatted = String.format(Locale.US, "%02d:%02d", hourMin[0], hourMin[1]);
            if (lang == AppLanguage.ENGLISH) {
                return "Alarm ready for " + formatted + (label.isEmpty() ? "." : " (" + label + ").");
            }
            if (lang == AppLanguage.JAPANESE) {
                return formatted + "にアラームを準備しました" + (label.isEmpty() ? "。" : "（" + label + "）。");
            }
            return "تم تجهيز المنبه على الساعة " + formatted + (label.isEmpty() ? "." : " بعنوان: " + label + ".");
        }

        if (lang == AppLanguage.ENGLISH) return "Opening the alarm screen so you can pick the exact time.";
        if (lang == AppLanguage.JAPANESE) return "時刻を選べるようにアラーム設定画面を開きます。";
        return "أفتح شاشة المنبه لاختيار الوقت المناسب.";
    }

    private String handleTimer(Context context, String raw, String norm, AppLanguage lang) {
        int totalSeconds = parseTimerSeconds(raw, norm);
        Intent intent = new Intent(AlarmClock.ACTION_SET_TIMER);
        intent.putExtra(AlarmClock.EXTRA_SKIP_UI, false);
        if (totalSeconds > 0) {
            intent.putExtra(AlarmClock.EXTRA_LENGTH, totalSeconds);
        }
        intent.putExtra(AlarmClock.EXTRA_MESSAGE,
            lang == AppLanguage.ENGLISH ? "JEANNE Timer"
                : (lang == AppLanguage.JAPANESE ? "JEANNE タイマー" : "مؤقت JEANNE"));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        boolean opened = IntentLauncher.launch(context, intent);
        if (!opened) {
            if (lang == AppLanguage.ENGLISH) return "Couldn't open the Clock app to set a timer.";
            if (lang == AppLanguage.JAPANESE) return "タイマーを設定する時計アプリを開けませんでした。";
            return "تعذر فتح تطبيق الساعة لضبط المؤقت.";
        }

        if (totalSeconds > 0) {
            String durationText = formatDuration(totalSeconds, lang);
            if (lang == AppLanguage.ENGLISH) return "Starting a timer for " + durationText + ".";
            if (lang == AppLanguage.JAPANESE) return durationText + "のタイマーを準備しました。";
            return "تم تجهيز مؤقت لمدة " + durationText + ".";
        }

        if (lang == AppLanguage.ENGLISH) return "Opening the timer screen so you can set the duration.";
        if (lang == AppLanguage.JAPANESE) return "時間を設定できるようにタイマー画面を開きます。";
        return "أفتح شاشة المؤقت لتحديد المدة المطلوبة.";
    }

    private String handleCalendarEvent(Context context, String raw, String norm, AppLanguage lang) {
        String title = extractEventTitle(raw, lang);
        int dayOffset = detectDayOffset(raw, norm);
        int[] hourMin = parseHourMinute(raw, norm);

        Calendar begin = Calendar.getInstance();
        begin.add(Calendar.DAY_OF_YEAR, dayOffset);

        Intent intent = new Intent(Intent.ACTION_INSERT);
        intent.setData(CalendarContract.Events.CONTENT_URI);
        intent.putExtra(CalendarContract.Events.TITLE, title);
        intent.putExtra(CalendarContract.Events.DESCRIPTION,
            lang == AppLanguage.ENGLISH ? "Added via JEANNE"
                : (lang == AppLanguage.JAPANESE ? "JEANNEから追加" : "أُضيف عبر JEANNE"));

        if (hourMin != null) {
            begin.set(Calendar.HOUR_OF_DAY, hourMin[0]);
            begin.set(Calendar.MINUTE, hourMin[1]);
            begin.set(Calendar.SECOND, 0);
            begin.set(Calendar.MILLISECOND, 0);
            long startMs = begin.getTimeInMillis();
            intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs);
            intent.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 60L * 60L * 1000L);
        } else {
            begin.set(Calendar.HOUR_OF_DAY, 9);
            begin.set(Calendar.MINUTE, 0);
            begin.set(Calendar.SECOND, 0);
            begin.set(Calendar.MILLISECOND, 0);
            intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin.getTimeInMillis());
            intent.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        boolean opened = IntentLauncher.launch(context, intent);
        if (!opened) {
            if (lang == AppLanguage.ENGLISH) return "Couldn't open the Calendar app.";
            if (lang == AppLanguage.JAPANESE) return "カレンダーアプリを開けませんでした。";
            return "تعذر فتح تطبيق التقويم.";
        }

        String dayLabel = formatDayLabel(dayOffset, lang);
        String timeSuffix = "";
        if (hourMin != null) {
            String hm = String.format(Locale.US, "%02d:%02d", hourMin[0], hourMin[1]);
            timeSuffix = lang == AppLanguage.ENGLISH ? (" at " + hm)
                : (lang == AppLanguage.JAPANESE ? (" " + hm) : (" الساعة " + hm));
        }

        if (lang == AppLanguage.ENGLISH) {
            return "Preparing calendar event \"" + title + "\" for " + dayLabel + timeSuffix + ".";
        }
        if (lang == AppLanguage.JAPANESE) {
            return dayLabel + timeSuffix + "に「" + title + "」の予定を準備しました。";
        }
        return "أجهّز موعد \"" + title + "\" في التقويم " + dayLabel + timeSuffix + ".";
    }

    private int[] parseHourMinute(String raw, String norm) {
        int hour = -1;
        int minute = 0;

        Matcher jaMatcher = HOUR_JA.matcher(raw);
        if (jaMatcher.find()) {
            hour = safeInt(jaMatcher.group(1), -1);
            if (jaMatcher.group(2) != null) {
                minute = safeInt(jaMatcher.group(2), 0);
            } else if (jaMatcher.group(3) != null) {
                minute = 30;
            }
        }

        if (hour < 0) {
            Matcher colonMatcher = TIME_COLON.matcher(raw);
            if (colonMatcher.find()) {
                hour = safeInt(colonMatcher.group(1), -1);
                minute = safeInt(colonMatcher.group(2), 0);
            }
        }

        if (hour < 0) {
            Matcher arMatcher = HOUR_ONLY_AR.matcher(raw);
            if (arMatcher.find()) {
                hour = safeInt(arMatcher.group(1), -1);
                minute = hasHalfWord(raw) ? 30 : (hasQuarterWord(raw) ? 15 : 0);
            }
        }

        if (hour < 0) {
            Matcher enMatcher = HOUR_ONLY_EN.matcher(raw);
            if (enMatcher.find()) {
                hour = safeInt(enMatcher.group(1), -1);
                minute = raw.toLowerCase(Locale.ROOT).contains("half") ? 30 : 0;
            }
        }

        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return null;
        }

        // Apply AM/PM adjustments
        String lower = raw.toLowerCase(Locale.ROOT);
        String paddedNorm = " " + norm.trim() + " ";
        boolean isPm = lower.contains("pm") || lower.contains("p.m")
            || raw.contains("مساء") || raw.contains("مساءً") || raw.contains("ليلا")
            || raw.contains("ليلاً") || raw.contains("午後") || raw.contains("夜")
            || paddedNorm.contains(" م ");
        boolean isAm = lower.contains("am") || lower.contains("a.m")
            || raw.contains("صباح") || raw.contains("صباحاً") || raw.contains("فجرا")
            || raw.contains("午前") || raw.contains("朝")
            || paddedNorm.contains(" ص ");

        if (isPm && hour < 12) {
            hour += 12;
        } else if (isAm && hour == 12) {
            hour = 0;
        }

        return new int[]{hour, minute};
    }

    private int parseTimerSeconds(String raw, String norm) {
        int total = 0;
        Matcher m = NUMBER_UNIT.matcher(raw);
        while (m.find()) {
            int val = safeInt(m.group(1), 0);
            String unit = m.group(2).toLowerCase(Locale.ROOT);
            if (unit.startsWith("ث") || unit.startsWith("sec") || unit.equals("秒")) {
                total += val;
            } else if (unit.startsWith("د") || unit.startsWith("min") || unit.equals("分")) {
                total += val * 60;
            } else if (unit.startsWith("س") || unit.startsWith("h") || unit.equals("時間")) {
                total += val * 3600;
            }
        }

        // Handle common Arabic word durations when digits aren't spoken
        if (total == 0) {
            if (CommandText.containsAny(norm, "ساعتين")) total += 7200;
            else if (CommandText.containsAny(norm, "ساعه")) total += 3600;
            if (CommandText.containsAny(norm, "دقيقتين")) total += 120;
            else if (CommandText.containsAny(norm, "دقيقه")) total += 60;
            if (CommandText.containsAny(norm, "ثانيتين")) total += 2;
            else if (CommandText.containsAny(norm, "ثانيه")) total += 1;
            if (CommandText.containsAny(norm, "نصف", "نص")) {
                if (norm.contains("ساعه")) total += 1800;
                else total += 30;
            }
        } else {
            if (hasHalfWord(raw)) {
                if (raw.contains("ساع") || raw.toLowerCase(Locale.ROOT).contains("hour")) {
                    total += 1800;
                } else {
                    total += 30;
                }
            }
        }

        return Math.min(total, 24 * 3600);
    }

    private int detectDayOffset(String raw, String norm) {
        if (CommandText.containsAnyPhrase(norm, "بعد غد", "after tomorrow", "明後日")) {
            return 2;
        }
        if (CommandText.containsAny(norm, "غدا", "بكره", "بكرة", "tomorrow")
                || raw.contains("明日")) {
            return 1;
        }
        return 0;
    }

    private String formatDayLabel(int offset, AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            if (offset == 0) return "today";
            if (offset == 1) return "tomorrow";
            return "in 2 days";
        }
        if (lang == AppLanguage.JAPANESE) {
            if (offset == 0) return "今日";
            if (offset == 1) return "明日";
            return "明後日";
        }
        if (offset == 0) return "اليوم";
        if (offset == 1) return "غداً";
        return "بعد غد";
    }

    private String formatDuration(int totalSeconds, AppLanguage lang) {
        int h = totalSeconds / 3600;
        int m = (totalSeconds % 3600) / 60;
        int s = totalSeconds % 60;
        StringBuilder sb = new StringBuilder();
        if (h > 0) {
            sb.append(h).append(lang == AppLanguage.ENGLISH ? "h " : (lang == AppLanguage.JAPANESE ? "時間" : " س "));
        }
        if (m > 0) {
            sb.append(m).append(lang == AppLanguage.ENGLISH ? "m " : (lang == AppLanguage.JAPANESE ? "分" : " د "));
        }
        if (s > 0 || sb.length() == 0) {
            sb.append(s).append(lang == AppLanguage.ENGLISH ? "s" : (lang == AppLanguage.JAPANESE ? "秒" : " ث"));
        }
        return sb.toString().trim();
    }

    private String extractAlarmLabel(String raw, AppLanguage lang) {
        String[] markers = new String[]{"بعنوان ", "لـ ", "تسميته ", "labeled ", "called ", "for "};
        for (int i = 0; i < markers.length; i++) {
            int idx = raw.toLowerCase(Locale.ROOT).indexOf(markers[i].toLowerCase(Locale.ROOT));
            if (idx >= 0) {
                String tail = raw.substring(idx + markers[i].length()).trim();
                if (!tail.isEmpty() && !Character.isDigit(tail.charAt(0))) {
                    return tail.replaceAll("[؟?!.,،。]+$", "").trim();
                }
            }
        }
        return "";
    }

    private String extractEventTitle(String raw, AppLanguage lang) {
        String t = raw.trim();
        String[] prefixes = new String[]{
            "ذكرني بـ ", "ذكرني ان ", "ذكرني أن ", "ذكرني ب", "ذكرني ", "فكرني ب", "فكرني ",
            "أضف إلى التقويم ", "اضف الى التقويم ", "أضف في التقويم ", "اضف في التقويم ",
            "أضف موعد ", "اضف موعد ", "أضف حدث ", "اضف حدث ", "موعد جديد ", "سجل موعد ",
            "remind me to ", "remind me about ", "remind me ", "add event ", "new event ",
            "add to calendar ", "schedule ", "create reminder "
        };
        String lower = t.toLowerCase(Locale.ROOT);
        for (int i = 0; i < prefixes.length; i++) {
            if (lower.startsWith(prefixes[i].toLowerCase(Locale.ROOT))) {
                t = t.substring(prefixes[i].length()).trim();
                break;
            }
        }

        // Remove trailing time/day clauses cleanly
        t = t.replaceAll("(?:غداً|غدا|اليوم|بعد غد|بكره|بكرة|الساعة\\s*\\d{1,2}(?:[:：]\\d{2})?|الساعه\\s*\\d{1,2}(?:[:：]\\d{2})?|صباحاً|صباحا|مساءً|مساء|ليلاً|ليلا)", " ");
        t = t.replaceAll("(?i)\\b(?:tomorrow|today|after tomorrow|at\\s+\\d{1,2}(?::\\d{2})?(?:\\s*(?:am|pm))?)\\b", " ");
        t = t.replaceAll("(?:明日の?|今日の?|明後日の?|\\d{1,2}時\\d{0,2}分?半?|を予定に追加|予定に追加|カレンダーに追加|をリマインダー)", " ");
        t = t.replaceAll("\\s+", " ").replaceAll("^[\\s:：،,]+|[\\s؟?!.,،。:：]+$", "").trim();

        if (t.isEmpty()) {
            if (lang == AppLanguage.ENGLISH) return "Reminder";
            if (lang == AppLanguage.JAPANESE) return "リマインダー";
            return "تذكير";
        }
        return t;
    }

    private boolean hasHalfWord(String s) {
        return s.contains("ونصف") || s.contains("ونص") || s.contains("半");
    }

    private boolean hasQuarterWord(String s) {
        return s.contains("وربع");
    }

    private int safeInt(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
