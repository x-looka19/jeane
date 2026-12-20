package com.Looka.jeane.core;

import android.content.Context;
import com.Looka.jeane.skills.CameraSkill;
import com.Looka.jeane.skills.GreetingSkill;
import com.Looka.jeane.skills.IdentitySkill;
import com.Looka.jeane.skills.SettingsSkill;
import com.Looka.jeane.skills.YouTubeSkill;
import java.util.ArrayList;
import java.util.List;

public class SkillRegistry {

    private static final String FALLBACK_REPLY =
        "سمعتك يا Looka. هذه النسخة تدعم أوامر محدودة حالياً.";

    private final List<Skill> skills = new ArrayList<Skill>();

    public SkillRegistry() {
        register(new SettingsSkill());
        register(new YouTubeSkill());
        register(new CameraSkill());
        register(new IdentitySkill());
        register(new GreetingSkill());
    }

    public void register(Skill skill) {
        if (skill != null) {
            skills.add(skill);
        }
    }

    public String dispatch(Context context, String rawCommand) {
        String normalized = CommandText.normalize(rawCommand);
        for (int i = 0; i < skills.size(); i++) {
            Skill skill = skills.get(i);
            if (skill.canHandle(normalized)) {
                return skill.execute(context, rawCommand, normalized);
            }
        }
        return FALLBACK_REPLY;
    }
}
