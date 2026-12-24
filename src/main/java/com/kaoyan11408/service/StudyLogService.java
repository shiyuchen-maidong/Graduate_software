package com.kaoyan11408.service;

import com.kaoyan11408.model.StudyLogEntry;
import com.kaoyan11408.repository.StudyLogRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
        record(subject, minutes, note, StudyLogEntry.SOURCE_POMODORO);
    }

    /** 手动打卡和番茄钟完成都写入同一张 study_logs，统计口径保持一致。 */
    public void recordCheckIn(String subject, int minutes, String note) {
        record(subject, minutes, note, StudyLogEntry.SOURCE_MANUAL);
    }

    private void record(String subject, int minutes, String note, String source) {
        if (!StudyConstants.SUBJECTS.contains(subject)) {
            throw new ValidationException("请选择科目");
        }
        if (minutes <= 0 || minutes > 1440) {
            throw new ValidationException("学习分钟数必须在 1 到 1440 之间");
        }
        repository.insert(
                LocalDate.now(clock), subject, minutes,
                note == null ? "" : note.strip(),
                LocalDateTime.now(clock).withNano(0), source
        );
    }

    public int totalMinutesToday() {
        return StudyTimeCalculator.summarize(entriesToday()).minutes();
    }

    public int sessionsToday() {
        return StudyTimeCalculator.summarize(entriesToday()).sessions();
    }

    /** 番茄钟页面只统计番茄钟来源，不把手动打卡算成番茄。 */
    public int focusMinutesToday() {
        return entriesToday().stream()
                .filter(entry -> StudyLogEntry.SOURCE_POMODORO.equals(entry.source()))
                .mapToInt(StudyLogEntry::minutes).sum();
    }

    public int focusSessionsToday() {
        return (int) entriesToday().stream()
                .filter(entry -> StudyLogEntry.SOURCE_POMODORO.equals(entry.source()))
                .count();
    }

    private List<StudyLogEntry> entriesToday() {
        return repository.findEntriesOn(LocalDate.now(clock));
    }
}
