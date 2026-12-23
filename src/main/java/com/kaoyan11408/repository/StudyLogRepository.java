package com.kaoyan11408.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;

public interface StudyLogRepository {
    void insert(LocalDate studyDate, String subject, int minutes, String note,
                LocalDateTime createdAt);

    int totalMinutesOn(LocalDate date);

    int countOn(LocalDate date);
}
