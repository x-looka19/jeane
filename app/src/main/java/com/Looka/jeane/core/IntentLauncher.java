package com.Looka.jeane.core;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

public final class IntentLauncher {

    private IntentLauncher() {}

    public static boolean launch(Context context, Intent intent) {
        try {
            if (!(context instanceof Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
