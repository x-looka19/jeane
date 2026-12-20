package com.Looka.jeane.core;

import android.content.Context;

public interface Skill {
    boolean canHandle(String normalizedCommand);
    String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language);
}
