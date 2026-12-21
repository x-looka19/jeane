package com.Looka.jeane.core;

import android.content.Context;
import com.Looka.jeane.memory.QuickNotesStore;
import com.Looka.jeane.memory.SafFoldersStore;
import com.Looka.jeane.skills.AppLaunchSkill;
import com.Looka.jeane.skills.AppManageSkill;
import com.Looka.jeane.skills.AppMatcher;
import com.Looka.jeane.skills.CameraSkill;
import com.Looka.jeane.skills.ClipboardNoteSkill;
import com.Looka.jeane.skills.DeviceControlSkill;
import com.Looka.jeane.skills.ExternalAiBridgeSkill;
import com.Looka.jeane.skills.FileSearchSkill;
import com.Looka.jeane.skills.GreetingSkill;
import com.Looka.jeane.skills.HomeLauncherSkill;
import com.Looka.jeane.skills.IdentitySkill;
import com.Looka.jeane.skills.MusicSkill;
import com.Looka.jeane.skills.NotificationDigestSkill;
import com.Looka.jeane.skills.ScheduleSkill;
import com.Looka.jeane.skills.SettingsSkill;
import com.Looka.jeane.skills.WebBrowserSkill;
import com.Looka.jeane.skills.YouTubeSkill;
import java.util.ArrayList;
import java.util.List;

public class SkillRegistry {

    private final List<Skill> skills = new ArrayList<Skill>();
    private final DeviceControlSkill deviceControlSkill = new DeviceControlSkill();
    private final ClipboardNoteSkill clipboardNoteSkill = new ClipboardNoteSkill();
    private final FileSearchSkill fileSearchSkill = new FileSearchSkill();
    private final ExternalAiBridgeSkill externalAiBridgeSkill = new ExternalAiBridgeSkill();
    private final NotificationDigestSkill notificationDigestSkill = new NotificationDigestSkill();
    private final AppManageSkill appManageSkill = new AppManageSkill();
    private final WebBrowserSkill webBrowserSkill = new WebBrowserSkill();
    private final AppLaunchSkill appLaunchSkill = new AppLaunchSkill();

    public SkillRegistry() {
        register(deviceControlSkill);
        register(clipboardNoteSkill);
        register(notificationDigestSkill);
        register(externalAiBridgeSkill);
        register(fileSearchSkill);
        register(appManageSkill);
        register(webBrowserSkill);
        register(new SettingsSkill());
        register(new MusicSkill());
        register(new YouTubeSkill());
        register(new CameraSkill());
        register(new HomeLauncherSkill());
        register(new ScheduleSkill());
        register(new IdentitySkill());
        register(new GreetingSkill());
        register(appLaunchSkill);
    }

    public void attachQuickNotesStore(QuickNotesStore store) {
        clipboardNoteSkill.attachNotesStore(store);
    }

    public void attachSafFoldersStore(SafFoldersStore store) {
        fileSearchSkill.attachFoldersStore(store);
    }

    public void register(Skill skill) {
        if (skill != null) {
            skills.add(skill);
        }
    }

    public SkillResponse dispatch(Context context, String rawCommand, AppLanguage language) {
        AppLanguage target = language != null ? language : AppLanguage.ARABIC;
        SkillResponse local = dispatchLocalOnly(context, rawCommand, target);
        if (local != null) {
            return local;
        }
        return new SkillResponse(getFallbackReply(target), target);
    }

    /**
     * Dispatches only to local built-in skills and direct app-name launch.
     * Returns null when no local skill matched so the caller can forward to AI.
     */
    public SkillResponse dispatchLocalOnly(Context context, String rawCommand, AppLanguage language) {
        AppLanguage target = language != null ? language : AppLanguage.ARABIC;
        String normalized = CommandText.normalize(rawCommand);
        for (int i = 0; i < skills.size(); i++) {
            Skill skill = skills.get(i);
            boolean matches;
            if (skill instanceof AppLaunchSkill) {
                matches = ((AppLaunchSkill) skill).canHandle(context, normalized);
            } else if (skill instanceof WebBrowserSkill) {
                matches = ((WebBrowserSkill) skill).canHandleRaw(rawCommand, normalized);
            } else if (skill instanceof ClipboardNoteSkill) {
                matches = ((ClipboardNoteSkill) skill).canHandleRaw(rawCommand, normalized);
            } else if (skill instanceof FileSearchSkill) {
                matches = ((FileSearchSkill) skill).canHandleRaw(rawCommand, normalized);
            } else if (skill instanceof ExternalAiBridgeSkill) {
                matches = ((ExternalAiBridgeSkill) skill).canHandleRaw(rawCommand, normalized);
            } else {
                matches = skill.canHandle(normalized);
            }
            if (matches) {
                String reply = skill.execute(context, rawCommand, normalized, target);
                return new SkillResponse(reply, target);
            }
        }

        // Direct app-name fallback (e.g., "Chrome", "واتساب", "كالكوليتر", "電卓")
        String directLaunchReply = appLaunchSkill.tryLaunchByDirectName(context, normalized, target);
        if (directLaunchReply != null) {
            return new SkillResponse(directLaunchReply, target);
        }

        return null;
    }

    /**
     * Returns true when the matching local skill opens a protected app, camera,
     * settings screen, web browser, app manager, or launcher picker that should
     * prompt device unlock first.
     * Flashlight, battery status, internet status, Music, Schedule, Identity,
     * and Greeting stay usable while locked.
     */
    public boolean isSensitiveWhenLocked(String normalized) {
        return isSensitiveWhenLocked(null, null, normalized);
    }

    public boolean isSensitiveWhenLocked(Context context, String normalized) {
        return isSensitiveWhenLocked(context, null, normalized);
    }

    public boolean isSensitiveWhenLocked(Context context, String rawCommand, String normalized) {
        if (normalized == null) return false;
        for (int i = 0; i < skills.size(); i++) {
            Skill skill = skills.get(i);
            boolean matches;
            if (skill instanceof AppLaunchSkill && context != null) {
                matches = ((AppLaunchSkill) skill).canHandle(context, normalized);
            } else if (skill instanceof WebBrowserSkill) {
                matches = ((WebBrowserSkill) skill).canHandleRaw(rawCommand, normalized);
            } else if (skill instanceof ClipboardNoteSkill) {
                matches = ((ClipboardNoteSkill) skill).canHandleRaw(rawCommand, normalized);
            } else if (skill instanceof FileSearchSkill) {
                matches = ((FileSearchSkill) skill).canHandleRaw(rawCommand, normalized);
            } else if (skill instanceof ExternalAiBridgeSkill) {
                matches = ((ExternalAiBridgeSkill) skill).canHandleRaw(rawCommand, normalized);
            } else {
                matches = skill.canHandle(normalized);
            }
            if (matches) {
                if (skill instanceof DeviceControlSkill) {
                    return ((DeviceControlSkill) skill).isSensitiveCommand(normalized);
                }
                return (skill instanceof ClipboardNoteSkill)
                    || (skill instanceof NotificationDigestSkill)
                    || (skill instanceof FileSearchSkill)
                    || (skill instanceof ExternalAiBridgeSkill)
                    || (skill instanceof AppManageSkill)
                    || (skill instanceof WebBrowserSkill)
                    || (skill instanceof SettingsSkill)
                    || (skill instanceof CameraSkill)
                    || (skill instanceof YouTubeSkill)
                    || (skill instanceof HomeLauncherSkill)
                    || (skill instanceof AppLaunchSkill);
            }
        }
        return context != null && appLaunchSkill.matchesDirectAppName(context, normalized);
    }

    public String consumePendingAppPickerQuery() {
        return appLaunchSkill.consumePendingPickerQuery();
    }

    public List<AppMatcher.AppEntry> consumePendingUninstallMatches() {
        return appManageSkill.consumePendingUninstallMatches();
    }

    public String consumePendingAiPrompt() {
        return clipboardNoteSkill.consumePendingAiPrompt();
    }

    public boolean consumePendingClearNotesConfirm() {
        return clipboardNoteSkill.consumePendingClearNotesConfirm();
    }

    public boolean consumePendingAddFolderRequest() {
        return fileSearchSkill.consumePendingAddFolderRequest();
    }

    public FileSearchSkill.SearchRequest consumePendingFileSearchRequest() {
        return fileSearchSkill.consumePendingSearchRequest();
    }

    public ExternalAiBridgeSkill.BridgeRequest consumePendingExternalAiFallback() {
        return externalAiBridgeSkill.consumePendingMissingFallback();
    }

    public boolean consumePendingNotificationSettingsPrompt() {
        return notificationDigestSkill.consumePendingOpenSettingsPrompt();
    }

    public String consumePendingNotificationDigestAiPrompt() {
        return notificationDigestSkill.consumePendingAiDigestPrompt();
    }

    private String getFallbackReply(AppLanguage language) {
        if (language == AppLanguage.ENGLISH) {
            return "I heard you, Looka. Try asking to open any app (e.g., Open Chrome or List apps).";
        }
        if (language == AppLanguage.JAPANESE) {
            return "聞こえましたよ、Looka。「設定を開いて」や「アプリ一覧」などを試してみてください。";
        }
        return "سمعتك يا Looka. يمكنك أن تطلب فتح أي تطبيق مثبت بالاسم (مثل: افتح كروم أو التطبيقات).";
    }
}
