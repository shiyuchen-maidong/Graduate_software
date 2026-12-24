package com.kaoyan11408.service;

import com.kaoyan11408.model.StudyLogEntry;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StudyTimeCalculatorTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);

    private static StudyLogEntry entry(String subject, int minutes, LocalDateTime completedAt,
                                       String source) {
        return new StudyLogEntry(TODAY, subject, minutes, completedAt, source);
    }

    @Test
    void overlappingIntervalsAreMergedWhileAdjacentSessionsStaySeparate() {
        StudyTimeCalculator.Summary summary = StudyTimeCalculator.summarize(List.of(
                entry("数学", 25, TODAY.atTime(10, 0), StudyLogEntry.SOURCE_POMODORO),
                entry("数学", 25, TODAY.atTime(10, 0), StudyLogEntry.SOURCE_MANUAL),
                entry("政治", 25, TODAY.atTime(11, 0), StudyLogEntry.SOURCE_MANUAL),
                entry("政治", 25, TODAY.atTime(11, 25), StudyLogEntry.SOURCE_MANUAL),
                entry("英语", 25, TODAY.atTime(10, 0), StudyLogEntry.SOURCE_POMODORO),
                entry("英语", 25, TODAY.atTime(10, 10), StudyLogEntry.SOURCE_MANUAL)
        ));

        assertThat(summary.minutesBySubject())
                .containsEntry("数学", 25)
                .containsEntry("政治", 50)
                .containsEntry("英语", 35);
        assertThat(summary.minutes()).isEqualTo(110);
        assertThat(summary.sessions()).isEqualTo(1 + 2 + 1);
    }
}
