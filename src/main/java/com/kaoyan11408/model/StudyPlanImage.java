package com.kaoyan11408.model;

import java.time.LocalDateTime;

/** 学习计划内容里附带的本机图片。 */
public record StudyPlanImage(
        long id,
        long planId,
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
        return new QuestionImage(id, planId, originalName, mediaType, data,
                width, height, sortOrder, createdAt);
    }
}
