package com.kaoyan11408.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 一条学习记录：手动打卡或番茄钟完成后写入。 */
public record StudyLogEntry(
        LocalDate studyDate,
        String subject,
        int minutes,
        LocalDateTime createdAt,
        String source
) {
    public static final String SOURCE_MANUAL = "manual";
    public static final String SOURCE_POMODORO = "pomodoro";
}
