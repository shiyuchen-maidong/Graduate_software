package com.kaoyan11408.service;

import com.kaoyan11408.repository.StatisticsRepository;
import com.kaoyan11408.repository.StatisticsRepository.ReviewDay;
import com.kaoyan11408.repository.StatisticsRepository.StudyDay;
import com.kaoyan11408.repository.StatisticsRepository.SubjectTotals;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 统计页数据。当前的错题/到期每日趋势使用 daily_question_stats 快照，
 * 复习、学习时长和正确率趋势来自可追溯的 review_logs / study_logs。
 */
public final class StatisticsService {
    private final StatisticsRepository repository;
    private final Clock clock;

    public StatisticsService(StatisticsRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public Summary summary() {
        LocalDate today = today();
        List<SubjectTotals> totals = fillSubjects(repository.questionTotals(today));
        int totalQuestions = totals.stream().mapToInt(SubjectTotals::total).sum();
        int dueToday = totals.stream().mapToInt(SubjectTotals::due).sum();
        Map<String, Integer> questionsBySubject = new LinkedHashMap<>();
        for (SubjectTotals row : totals) {
            questionsBySubject.put(row.subject(), row.total());
        }

        List<ReviewDay> reviewRows = repository.reviewDaysBetween(today, today);
        int reviewsToday = reviewRows.stream().mapToInt(ReviewDay::reviews).sum();
        int correct = reviewRows.stream().mapToInt(ReviewDay::correct).sum();
        int wrong = reviewRows.stream().mapToInt(ReviewDay::wrong).sum();
        Map<String, Integer> subjectCorrect = zeroSubjects();
        Map<String, Integer> subjectWrong = zeroSubjects();
        for (ReviewDay row : reviewRows) {
            subjectCorrect.merge(row.subject(), row.correct(), Integer::sum);
            subjectWrong.merge(row.subject(), row.wrong(), Integer::sum);
        }
        Map<String, Double> accuracyBySubject = new LinkedHashMap<>();
        for (String subject : StudyConstants.SUBJECTS) {
            accuracyBySubject.put(subject, ratio(subjectCorrect.get(subject), subjectWrong.get(subject)));
        }

        List<StudyDay> studyRows = repository.studyDaysBetween(today, today);
        int checkinsToday = studyRows.stream().mapToInt(StudyDay::sessions).sum();
        int minutesToday = studyRows.stream().mapToInt(StudyDay::minutes).sum();
        Map<String, Integer> minutesBySubject = zeroSubjects();
        for (StudyDay row : studyRows) {
            minutesBySubject.merge(row.subject(), row.minutes(), Integer::sum);
        }
        return new Summary(
                totalQuestions, questionsBySubject, dueToday, reviewsToday,
                repository.totalReviewCount(), checkinsToday, minutesToday, minutesBySubject,
                ratio(correct, wrong), accuracyBySubject
        );
    }

    public void recordTodaySnapshot() {
        LocalDate today = today();
        List<SubjectTotals> totals = fillSubjects(repository.questionTotals(today));
        repository.upsertDailyQuestionSnapshot(today, totals);
    }

    public List<DailyPoint> daily(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            return List.of();
        }
        Map<LocalDate, Integer> allReviewCounts = repository.reviewCountsByDate();
        int cumulativeBefore = allReviewCounts.entrySet().stream()
                .filter(entry -> entry.getKey().isBefore(start))
                .mapToInt(Map.Entry::getValue).sum();
        Map<LocalDate, List<ReviewDay>> reviewByDate = new LinkedHashMap<>();
        for (ReviewDay row : repository.reviewDaysBetween(start, end)) {
            reviewByDate.computeIfAbsent(row.date(), ignored -> new ArrayList<>()).add(row);
        }
        Map<LocalDate, List<StudyDay>> studyByDate = new LinkedHashMap<>();
        for (StudyDay row : repository.studyDaysBetween(start, end)) {
            studyByDate.computeIfAbsent(row.date(), ignored -> new ArrayList<>()).add(row);
        }
        Map<LocalDate, List<SubjectTotals>> snapshots =
                repository.dailyQuestionSnapshots(start, end);

        List<DailyPoint> result = new ArrayList<>();
        int cumulative = cumulativeBefore;
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            List<SubjectTotals> snapshot = snapshots.get(date);
            Integer totalQuestions = null;
            Integer dueQuestions = null;
            Map<String, Integer> questionsBySubject = Map.of();
            if (snapshot != null && !snapshot.isEmpty()) {
                List<SubjectTotals> filled = fillSubjects(snapshot);
                totalQuestions = filled.stream().mapToInt(SubjectTotals::total).sum();
                dueQuestions = filled.stream().mapToInt(SubjectTotals::due).sum();
                questionsBySubject = new LinkedHashMap<>();
                for (SubjectTotals row : filled) {
                    questionsBySubject.put(row.subject(), row.total());
                }
            }
            int reviews = allReviewCounts.getOrDefault(date, 0);
            cumulative += reviews;

            List<ReviewDay> reviewRows = reviewByDate.getOrDefault(date, List.of());
            int correct = reviewRows.stream().mapToInt(ReviewDay::correct).sum();
            int wrong = reviewRows.stream().mapToInt(ReviewDay::wrong).sum();
            Map<String, Integer> subjectCorrect = zeroSubjects();
            Map<String, Integer> subjectWrong = zeroSubjects();
            for (ReviewDay row : reviewRows) {
                subjectCorrect.merge(row.subject(), row.correct(), Integer::sum);
                subjectWrong.merge(row.subject(), row.wrong(), Integer::sum);
            }
            Map<String, Double> accuracyBySubject = new LinkedHashMap<>();
            for (String subject : StudyConstants.SUBJECTS) {
                accuracyBySubject.put(subject,
                        ratio(subjectCorrect.get(subject), subjectWrong.get(subject)));
            }

            List<StudyDay> studyRows = studyByDate.getOrDefault(date, List.of());
            int checkins = studyRows.stream().mapToInt(StudyDay::sessions).sum();
            int minutes = studyRows.stream().mapToInt(StudyDay::minutes).sum();
            Map<String, Integer> minutesBySubject = zeroSubjects();
            for (StudyDay row : studyRows) {
                minutesBySubject.merge(row.subject(), row.minutes(), Integer::sum);
            }
            result.add(new DailyPoint(
                    date, totalQuestions, dueQuestions, questionsBySubject,
                    reviews, cumulative, checkins, minutes, minutesBySubject,
                    ratio(correct, wrong), accuracyBySubject
            ));
        }
        return result;
    }

    private static List<SubjectTotals> fillSubjects(List<SubjectTotals> raw) {
        Map<String, SubjectTotals> bySubject = new LinkedHashMap<>();
        for (SubjectTotals row : raw) {
            bySubject.put(row.subject(), row);
        }
        List<SubjectTotals> filled = new ArrayList<>();
        for (String subject : StudyConstants.SUBJECTS) {
            SubjectTotals row = bySubject.get(subject);
            filled.add(row == null ? new SubjectTotals(subject, 0, 0) : row);
        }
        return filled;
    }

    private static Map<String, Integer> zeroSubjects() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String subject : StudyConstants.SUBJECTS) {
            result.put(subject, 0);
        }
        return result;
    }

    private static Double ratio(int correct, int wrong) {
        int total = correct + wrong;
        return total == 0 ? null : (double) correct / total;
    }

    public record Summary(
            int totalQuestions,
            Map<String, Integer> questionsBySubject,
            int dueToday,
            int reviewsToday,
            int totalReviews,
            int checkinsToday,
            int minutesToday,
            Map<String, Integer> minutesBySubject,
            Double overallAccuracyToday,
            Map<String, Double> accuracyBySubject
    ) {
    }

    public record DailyPoint(
            LocalDate date,
            Integer totalQuestions,
            Integer dueQuestions,
            Map<String, Integer> questionsBySubject,
            int reviews,
            int cumulativeReviews,
            int checkins,
            int minutes,
            Map<String, Integer> minutesBySubject,
            Double accuracy,
            Map<String, Double> accuracyBySubject
    ) {
    }
}
