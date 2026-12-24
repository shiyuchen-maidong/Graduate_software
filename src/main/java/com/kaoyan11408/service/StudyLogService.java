package com.kaoyan11408.service;

import com.kaoyan11408.repository.StudyLogRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/** 番茄钟完成的专注时长统一写入 study_logs，供今日汇总和后续统计使用。 */
public final class StudyLogService {
    private final StudyLogRepository repository;
    private final Clock clock;

    public StudyLogService(StudyLogRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public void recordFocus(String subject, int minutes, String note) {
        recordCheckIn(subject, minutes, note);
    }

    /** 手动打卡和番茄钟完成都写入同一张 study_logs，统计口径保持一致。 */
    public void recordCheckIn(String subject, int minutes, String note) {
        if (!StudyConstants.SUBJECTS.contains(subject)) {
            throw new ValidationException("请选择科目");
        }
        if (minutes <= 0 || minutes > 1440) {
            throw new ValidationException("学习分钟数必须在 1 到 1440 之间");
        }
        repository.insert(
                LocalDate.now(clock), subject, minutes,
                note == null ? "" : note.strip(),
                LocalDateTime.now(clock).withNano(0)
        );
    }

    public int totalMinutesToday() {
        return repository.totalMinutesOn(LocalDate.now(clock));
    }

    public int sessionsToday() {
        return repository.countOn(LocalDate.now(clock));
    }
}
