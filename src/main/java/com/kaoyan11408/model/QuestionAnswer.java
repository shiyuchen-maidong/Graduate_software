package com.kaoyan11408.model;

import java.util.List;

public record QuestionAnswer(String text, List<QuestionImage> images) {
    public boolean isEmpty() {
        return (text == null || text.isBlank()) && (images == null || images.isEmpty());
    }
}
