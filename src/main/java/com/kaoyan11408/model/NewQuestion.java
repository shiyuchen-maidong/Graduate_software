package com.kaoyan11408.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 待写入数据库的错题，时间与排期由服务层计算。 */
public record NewQuestion(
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
}
