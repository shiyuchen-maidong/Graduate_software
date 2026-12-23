package com.kaoyan11408.model;

import java.time.LocalDate;

public record StudyPlanDraft(
        LocalDate planDate,
        String subject,
        String title,
        String content,
        String startTime,
        String endTime
) {
}
