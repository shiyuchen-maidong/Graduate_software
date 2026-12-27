package com.kaoyan11408.model;

import java.time.LocalDateTime;

public record NotebookNote(
        long id,
        long notebookId,
        String title,
        String content,
        String chapter,
        String inkData,
        String canvasData,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public NotebookNote(long id, long notebookId, String title, String content,
                        String chapter, String inkData,
                        LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, notebookId, title, content, chapter, inkData, "", createdAt, updatedAt);
    }
}
