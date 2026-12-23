package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.repository.JdbcSettingsRepository;
import com.kaoyan11408.repository.SettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class CountdownServiceTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-22T02:00:00Z"), ZONE);

    @TempDir
    Path tempDir;
    private CountdownService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("countdown-test.db"));
        database.migrate();
        SettingsRepository repository = new JdbcSettingsRepository(database);
        service = new CountdownService(repository, CLOCK);
    }

    @Test
    void unsetDateHasNoCountdownText() {
        assertThat(service.examDate()).isEmpty();
        assertThat(service.countdownText()).isEmpty();
    }

    @Test
    void saveReadOverwriteAndCalculateDays() {
        LocalDate future = LocalDate.of(2027, 1, 1);
        service.setExamDate(future);
        assertThat(service.examDate()).contains(future);
        assertThat(service.daysUntil(future)).isEqualTo(10);
        assertThat(service.countdownText()).contains("距考研 10 天");

        service.setExamDate(LocalDate.of(2026, 12, 23));
        assertThat(service.examDate()).contains(LocalDate.of(2026, 12, 23));
        assertThat(service.countdownText()).contains("距考研 1 天");
    }

    @Test
    void todayAndPastDatesHaveDistinctMessages() {
        service.setExamDate(LocalDate.of(2026, 12, 22));
        assertThat(service.countdownText()).contains("考研今天开始");

        service.setExamDate(LocalDate.of(2026, 12, 20));
        assertThat(service.countdownText()).contains("考研已过 2 天");
        assertThat(service.daysUntil(LocalDate.of(2026, 12, 20))).isEqualTo(-2);
    }
}
