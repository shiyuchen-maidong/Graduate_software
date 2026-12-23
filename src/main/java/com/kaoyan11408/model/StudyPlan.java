package com.kaoyan11408.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 日历上的一项学习计划：科目、学习事件、学习内容和可选时间段。 */
public record StudyPlan(
        long id,
        LocalDate planDate,
        String subject,
        String title,
        String content,
        String startTime,
        String endTime,
        boolean completed,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
