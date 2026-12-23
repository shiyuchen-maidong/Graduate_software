package com.kaoyan11408.model;

import java.time.LocalDateTime;

public record QuestionImage(
        long id,
        long questionId,
        String originalName,
        String mediaType,
        byte[] data,
        int width,
        int height,
        int sortOrder,
        LocalDateTime createdAt
) {
}
