package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.repository.JdbcStudyLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StudyLogServiceTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-23T01:00:00Z"), ZoneId.of("Asia/Shanghai"));

    @TempDir
    Path tempDir;
    private StudyLogService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("study-log.db"));
        database.migrate();
        service = new StudyLogService(new JdbcStudyLogRepository(database), CLOCK);
    }

    @Test
    void completedFocusSessionsAreSummedForToday() {
        service.recordFocus("数学", 25, " 高数极限 ");
        service.recordFocus("英语", 25, "阅读");
        service.recordCheckIn("政治", 15, "刷题");

        assertThat(service.totalMinutesToday()).isEqualTo(65);
        assertThat(service.sessionsToday()).isEqualTo(3);
        assertThat(service.focusMinutesToday()).isEqualTo(50);
        assertThat(service.focusSessionsToday()).isEqualTo(2);
    }

    @Test
    void overlappingManualAndPomodoroRecordsForSameSubjectAreDeduplicated() {
        service.recordFocus("数学", 25, "番茄钟");
        service.recordCheckIn("数学", 25, "手动补记");

        assertThat(service.totalMinutesToday()).isEqualTo(25);
        assertThat(service.sessionsToday()).isEqualTo(1);
        assertThat(service.focusMinutesToday()).isEqualTo(25);
        assertThat(service.focusSessionsToday()).isEqualTo(1);
    }

    @Test
    void invalidFocusRecordIsRejected() {
        assertThatThrownBy(() -> service.recordFocus("物理", 25, ""))
                .isInstanceOf(ValidationException.class).hasMessageContaining("科目");
        assertThatThrownBy(() -> service.recordFocus("数学", 0, ""))
                .isInstanceOf(ValidationException.class).hasMessageContaining("分钟");
        assertThatThrownBy(() -> service.recordFocus("数学", 1441, ""))
                .isInstanceOf(ValidationException.class).hasMessageContaining("分钟");
        assertThat(service.sessionsToday()).isZero();
    }
}
