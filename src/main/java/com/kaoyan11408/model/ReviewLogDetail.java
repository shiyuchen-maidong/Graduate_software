package com.kaoyan11408.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 一条已完成的复习记录以及当时对应的错题信息，用于按天查看复习历史。 */
public record ReviewLogDetail(
        long id,
        LocalDateTime reviewedAt,
        MasteryLevel result,
        Boolean isCorrect,
        int intervalDays,
        LocalDate nextReviewAt,
        String note,
        Question question
) {
}
