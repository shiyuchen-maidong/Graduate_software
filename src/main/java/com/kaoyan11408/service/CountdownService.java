package com.kaoyan11408.service;

import com.kaoyan11408.repository.SettingsRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/** 保存考试目标日期并计算本地倒计时。 */
public final class CountdownService {
    public static final String EXAM_DATE_KEY = "exam_date";
    private final SettingsRepository repository;
    private final Clock clock;

    public CountdownService(SettingsRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public Optional<LocalDate> examDate() {
        return repository.find(EXAM_DATE_KEY).flatMap(value -> {
            try {
                return Optional.of(LocalDate.parse(value));
            } catch (DateTimeParseException ignored) {
                return Optional.empty();
            }
        });
    }

    public void setExamDate(LocalDate date) {
        repository.save(EXAM_DATE_KEY, Objects.requireNonNull(date).toString());
    }

    public long daysUntil(LocalDate target) {
        return ChronoUnit.DAYS.between(LocalDate.now(clock), target);
    }

    public Optional<String> countdownText() {
        return examDate().map(target -> {
            long days = daysUntil(target);
            if (days > 0) {
                return "距考研 " + days + " 天";
            }
            if (days == 0) {
                return "考研今天开始";
            }
            return "考研已过 " + Math.abs(days) + " 天";
        });
    }
}
