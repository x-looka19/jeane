package com.Looka.jeane.ai;

import android.graphics.Bitmap;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.AssistantMode;

/**
 * Single abstraction for cloud AI chat. Keeps Firebase/AI SDKs completely
 * isolated from UI, skills, and core routing logic.
 */
public interface AiGateway {

    interface AiCallback {
        void onSuccess(String replyText, AppLanguage replyLanguage);
        void onError(String userMessage);
    }

    void ask(String userMessage, AppLanguage language, AiCallback callback);

    void askWithImage(Bitmap bitmap, String prompt, AiCallback callback);

    void askWithImage(Bitmap bitmap, String prompt, AppLanguage language, AiCallback callback);

    void setMemoryContext(String contextSummary);

    void setMode(AssistantMode mode);

    AssistantMode getMode();

    void cancelActive();

    void clearHistory();
}
