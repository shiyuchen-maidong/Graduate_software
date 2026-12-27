package com.kaoyan11408.model;

import java.time.LocalDateTime;

public record QuickNote(
        long id,
        String title,
        String content,
        String inkData,
        String canvasData,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public QuickNote(long id, String title, String content, String inkData,
                     LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, title, content, inkData, "", createdAt, updatedAt);
    }
}
