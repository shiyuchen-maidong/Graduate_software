package com.kaoyan11408.model;

/** 来自界面的原始录入内容，由服务层完成校验和排期。 */
public record QuestionDraft(
        String subject,
        String subsubject,
        String chapter,
        String topic,
        String questionSummary,
        String errorReason,
        String personalNote,
        MasteryLevel masteryLevel
) {
}
