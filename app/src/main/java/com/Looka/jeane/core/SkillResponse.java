package com.Looka.jeane.core;

public class SkillResponse {

    private final String text;
    private final AppLanguage language;

    public SkillResponse(String text, AppLanguage language) {
        this.text = text;
        this.language = language;
    }

    public String getText() {
        return text;
    }

    public AppLanguage getLanguage() {
        return language;
    }
}
