package com.kaoyan11408.model;

import java.time.LocalDateTime;

/** 笔记本笔记或随心写附带的本机图片。 */
public record NoteImage(
        long id,
        long noteId,
        String originalName,
        String mediaType,
        byte[] data,
        int width,
        int height,
        int sortOrder,
        LocalDateTime createdAt
) {
    public NewImage asNewImage() {
        return new NewImage(originalName, mediaType, data, width, height);
    }

    public QuestionImage asQuestionImage() {
        return new QuestionImage(id, noteId, originalName, mediaType, data,
                width, height, sortOrder, createdAt);
    }
}
