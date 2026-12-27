package com.kaoyan11408.model;

public record NotebookNoteDraft(
        long notebookId,
        String title,
        String content,
        String chapter,
        String inkData,
        String canvasData
) {
    public NotebookNoteDraft(long notebookId, String title, String content,
                             String chapter, String inkData) {
        this(notebookId, title, content, chapter, inkData, "");
    }
}
