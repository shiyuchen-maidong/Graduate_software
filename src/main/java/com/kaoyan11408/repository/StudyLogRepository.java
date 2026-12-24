package com.kaoyan11408.repository;

import com.kaoyan11408.model.StudyLogEntry;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface StudyLogRepository {
    void insert(LocalDate studyDate, String subject, int minutes, String note,
                LocalDateTime createdAt, String source);

    List<StudyLogEntry> findEntriesOn(LocalDate date);

    int totalMinutesOn(LocalDate date);

    int countOn(LocalDate date);
}
