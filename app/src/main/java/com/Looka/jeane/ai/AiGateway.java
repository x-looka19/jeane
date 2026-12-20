package com.Looka.jeane.ai;

import com.Looka.jeane.core.AppLanguage;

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

    void cancelActive();

    void clearHistory();
}
