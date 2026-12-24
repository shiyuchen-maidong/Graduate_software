package com.kaoyan11408.repository;

import com.kaoyan11408.model.StudyLogEntry;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface StatisticsRepository {
    record SubjectTotals(String subject, int total, int due) {
    }

    record ReviewDay(LocalDate date, String subject, int reviews, int correct, int wrong) {
    }

    record StudyDay(LocalDate date, String subject, int sessions, int minutes) {
    }

    List<SubjectTotals> questionTotals(LocalDate dueOnOrBefore);

    Map<LocalDate, Integer> reviewCountsByDate();

    List<ReviewDay> reviewDaysBetween(LocalDate start, LocalDate end);

    int totalReviewCount();

    List<StudyDay> studyDaysBetween(LocalDate start, LocalDate end);

    List<StudyLogEntry> studyEntriesBetween(LocalDate start, LocalDate end);

    void upsertDailyQuestionSnapshot(LocalDate date, List<SubjectTotals> totals);

    Map<LocalDate, List<SubjectTotals>> dailyQuestionSnapshots(LocalDate start, LocalDate end);
}
