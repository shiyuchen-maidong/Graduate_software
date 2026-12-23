package com.kaoyan11408.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record Question(
        long id,
        String subject,
        String subsubject,
        String chapter,
        String topic,
        String questionSummary,
        String errorReason,
        String personalNote,
        MasteryLevel masteryLevel,
        int proficiencyStep,
        LocalDateTime createdAt,
        LocalDate nextReviewAt
) {
    public String subjectLabel() {
        return subsubject == null || subsubject.isBlank()
                ? subject
                : subject + " / " + subsubject;
    }
}
