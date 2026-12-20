package com.Looka.jeane.core;

import android.content.Context;
import com.Looka.jeane.skills.AppLaunchSkill;
import com.Looka.jeane.skills.CameraSkill;
import com.Looka.jeane.skills.GreetingSkill;
import com.Looka.jeane.skills.IdentitySkill;
import com.Looka.jeane.skills.SettingsSkill;
import com.Looka.jeane.skills.YouTubeSkill;
import java.util.ArrayList;
import java.util.List;

public class SkillRegistry {

    private final List<Skill> skills = new ArrayList<Skill>();
    private final AppLaunchSkill appLaunchSkill = new AppLaunchSkill();

    public SkillRegistry() {
        register(new SettingsSkill());
        register(new YouTubeSkill());
        register(new CameraSkill());
        register(new IdentitySkill());
        register(new GreetingSkill());
        register(appLaunchSkill);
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
            if (skill.canHandle(normalized)) {
                String reply = skill.execute(context, rawCommand, normalized, target);
                return new SkillResponse(reply, target);
            }
        }

        // Direct app-name fallback (e.g., "Chrome", "واتساب", "電卓")
        String directLaunchReply = appLaunchSkill.tryLaunchByDirectName(context, normalized, target);
        if (directLaunchReply != null) {
            return new SkillResponse(directLaunchReply, target);
        }

        return null;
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
