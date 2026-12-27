package com.kaoyan11408.model;

public record QuickNoteDraft(
        String title,
        String content,
        String inkData,
        String canvasData
) {
    public QuickNoteDraft(String title, String content, String inkData) {
        this(title, content, inkData, "");
    }
}
