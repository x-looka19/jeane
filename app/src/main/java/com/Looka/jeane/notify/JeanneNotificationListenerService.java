package com.Looka.jeane.notify;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

/**
 * Optional notification listener storing only transient non-ongoing alerts in memory.
 * Ignores JEANNE's own notifications, ongoing/progress/media notifications,
 * and removes dismissed items immediately.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public class JeanneNotificationListenerService extends NotificationListenerService {

    public static boolean isEnabledInSystem(Context context) {
        if (context == null) return false;
        try {
            String flat = Settings.Secure.getString(
                context.getContentResolver(),
                "enabled_notification_listeners"
            );
            if (TextUtils.isEmpty(flat)) return false;
            ComponentName self = new ComponentName(context, JeanneNotificationListenerService.class);
            String fullName = self.flattenToString();
            String shortName = self.flattenToShortString();
            String[] parts = flat.split(":");
            for (int i = 0; i < parts.length; i++) {
                String entry = parts[i].trim();
                if (fullName.equalsIgnoreCase(entry) || shortName.equalsIgnoreCase(entry)) {
                    return true;
                }
            }
        } catch (RuntimeException ignored) {}
        return false;
    }

    public static boolean openNotificationListenerSettings(Context context) {
        if (context == null) return false;
        try {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;

        Notification notification = sbn.getNotification();
        if (notification == null) return;

        // Ignore ongoing, persistent, progress, and media transport notifications.
        if (sbn.isOngoing() || !sbn.isClearable()) return;
        if ((notification.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
        if ((notification.flags & Notification.FLAG_NO_CLEAR) != 0) return;
        if ((notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        if (Notification.CATEGORY_TRANSPORT.equals(notification.category)
                || Notification.CATEGORY_PROGRESS.equals(notification.category)) {
            return;
        }

        Bundle extras = notification.extras;
        if (extras == null) return;
        if (extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            return;
        }

        CharSequence titleSeq = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textSeq = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (textSeq == null || textSeq.length() == 0) {
            textSeq = extras.getCharSequence(Notification.EXTRA_TEXT);
        }
        String title = titleSeq != null ? titleSeq.toString().trim() : "";
        String body = textSeq != null ? textSeq.toString().trim() : "";
        if (title.isEmpty() && body.isEmpty()) return;

        String appName = resolveAppName(pkg);
        String key = sbn.getKey() != null ? sbn.getKey() : (pkg + ":" + sbn.getId());
        NotificationDigestStore.add(new NotificationDigestStore.NotificationItem(
            key,
            pkg,
            appName,
            title,
            body,
            sbn.getPostTime()
        ));
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        String key = sbn.getKey() != null
            ? sbn.getKey()
            : (sbn.getPackageName() + ":" + sbn.getId());
        NotificationDigestStore.removeByKey(key);
    }

    private String resolveAppName(String packageName) {
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(packageName, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null && label.length() > 0) {
                return label.toString().trim();
            }
        } catch (RuntimeException ignored) {
        } catch (PackageManager.NameNotFoundException ignored) {}
        return packageName;
    }
}
