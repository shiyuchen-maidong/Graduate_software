package com.kaoyan11408.model;

import java.time.LocalDateTime;

public record Notebook(
        long id,
        String name,
        String subject,
        String subsubject,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
