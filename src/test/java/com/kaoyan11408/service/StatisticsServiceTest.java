package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.repository.JdbcStatisticsRepository;
import com.kaoyan11408.repository.StatisticsRepository.ReviewDay;
import com.kaoyan11408.repository.StatisticsRepository.SubjectTotals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class StatisticsServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-23T01:00:00Z"), ZoneId.of("Asia/Shanghai"));

    @TempDir
    Path tempDir;
    private Database database;
    private JdbcStatisticsRepository repository;
    private StatisticsService service;

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("statistics.db"));
        database.migrate();
        repository = new JdbcStatisticsRepository(database);
        service = new StatisticsService(repository, CLOCK);
        seed();
    }

    private long insertQuestion(String subject, String summary, String createdAt,
                                LocalDate nextReviewAt) throws Exception {
        String sql = """
                INSERT INTO questions (
                    subject, subsubject, chapter, topic, question_summary,
                    error_reason, personal_note, mastery_level, proficiency_step,
                    created_at, next_review_at
                ) VALUES (?, NULL, '章节', '考点', ?, '原因', '', '仍不会', 0, ?, ?)
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, subject);
            statement.setString(2, summary);
            statement.setString(3, createdAt);
            statement.setString(4, nextReviewAt.toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private void insertReview(long questionId, String reviewedAt, String result,
                              Boolean correct, String nextReviewAt) throws Exception {
        String sql = """
                INSERT INTO review_logs (
                    question_id, reviewed_at, result, is_correct,
                    interval_days, next_review_at, note
                ) VALUES (?, ?, ?, ?, 7, ?, '')
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, questionId);
            statement.setString(2, reviewedAt);
            statement.setString(3, result);
            statement.setObject(4, correct == null ? null : (correct ? 1 : 0));
            statement.setString(5, nextReviewAt);
            statement.executeUpdate();
        }
    }

    private void insertStudy(String date, String subject, int minutes) throws Exception {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO study_logs (
                         study_date, subject, minutes, note, created_at
                     ) VALUES (?, ?, ?, '', ?)
                     """)) {
            statement.setString(1, date);
            statement.setString(2, subject);
            statement.setInt(3, minutes);
            statement.setString(4, date + " 09:00:00");
            statement.executeUpdate();
        }
    }

    private void seed() throws Exception {
        long mathDue = insertQuestion("数学", "数学到期", "2026-12-20 09:00:00", TODAY);
        long mathLater = insertQuestion("数学", "数学稍后", "2026-12-22 09:00:00",
                TODAY.plusDays(7));
        long csDue = insertQuestion("408", "408到期", "2026-12-21 09:00:00", TODAY);

        insertReview(mathDue, "2026-12-23 09:00:00", "熟练", true, "2026-12-30");
        insertReview(csDue, "2026-12-23 09:10:00", "勉强掌握", false, "2026-12-26");
        insertReview(mathLater, "2026-12-22 10:00:00", "熟练", true, "2026-12-29");
        // 旧版本历史记录：无对错数据，不计入正确率分母。
        insertReview(mathLater, "2026-12-23 09:20:00", "仍不会", null, "2026-12-24");

        insertStudy("2026-12-23", "数学", 25);
        insertStudy("2026-12-23", "408", 50);
        insertStudy("2026-12-22", "数学", 30);

        repository.upsertDailyQuestionSnapshot(LocalDate.of(2026, 12, 22), List.of(
                new SubjectTotals("数学", 1, 1), new SubjectTotals("408", 1, 0),
                new SubjectTotals("英语", 0, 0), new SubjectTotals("政治", 0, 0)));
    }

    @Test
    void summaryUsesIndependentCorrectnessAndStudyLogs() {
        StatisticsService.Summary summary = service.summary();

        assertThat(summary.totalQuestions()).isEqualTo(3);
        assertThat(summary.dueToday()).isEqualTo(2);
        assertThat(summary.questionsBySubject())
                .containsEntry("数学", 2).containsEntry("408", 1)
                .containsEntry("英语", 0).containsEntry("政治", 0);
        assertThat(summary.reviewsToday()).isEqualTo(3);
        assertThat(summary.totalReviews()).isEqualTo(4);
        assertThat(summary.overallAccuracyToday()).isEqualTo(0.5);
        assertThat(summary.accuracyBySubject())
                .containsEntry("数学", 1.0).containsEntry("408", 0.0);
        assertThat(summary.accuracyBySubject().get("英语")).isNull();
        assertThat(summary.checkinsToday()).isEqualTo(2);
        assertThat(summary.minutesToday()).isEqualTo(75);
        assertThat(summary.minutesBySubject())
                .containsEntry("数学", 25).containsEntry("408", 50)
                .containsEntry("英语", 0).containsEntry("政治", 0);
    }

    @Test
    void dailySeriesKeepMissingSnapshotNullAndAggregateLogs() {
        service.recordTodaySnapshot();
        service.recordTodaySnapshot();
        assertThat(repository.dailyQuestionSnapshots(TODAY, TODAY)).hasSize(1);
        assertThat(repository.dailyQuestionSnapshots(TODAY, TODAY).get(TODAY)).hasSize(4);

        List<StatisticsService.DailyPoint> points =
                service.daily(LocalDate.of(2026, 12, 20), TODAY);
        assertThat(points).hasSize(4);
        assertThat(points.getFirst().totalQuestions()).isNull();
        assertThat(points.getFirst().dueQuestions()).isNull();
        StatisticsService.DailyPoint before = points.get(2);
        assertThat(before.date()).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(before.totalQuestions()).isEqualTo(2);
        assertThat(before.dueQuestions()).isEqualTo(1);
        assertThat(before.reviews()).isEqualTo(1);
        assertThat(before.cumulativeReviews()).isEqualTo(1);
        assertThat(before.minutes()).isEqualTo(30);
        assertThat(before.accuracy()).isEqualTo(1.0);

        StatisticsService.DailyPoint today = points.getLast();
        assertThat(today.totalQuestions()).isEqualTo(3);
        assertThat(today.dueQuestions()).isEqualTo(2);
        assertThat(today.reviews()).isEqualTo(3);
        assertThat(today.cumulativeReviews()).isEqualTo(4);
        assertThat(today.checkins()).isEqualTo(2);
        assertThat(today.minutes()).isEqualTo(75);
        assertThat(today.accuracy()).isEqualTo(0.5);
        assertThat(today.accuracyBySubject().get("数学")).isEqualTo(1.0);
        assertThat(today.accuracyBySubject().get("408")).isEqualTo(0.0);
        assertThat(today.accuracyBySubject().get("政治")).isNull();
    }

    @Test
    void summaryDeduplicatesOverlappingStudyIntervalsOfSameSubject() throws Exception {
        insertStudy("2026-12-23", "数学", 25);

        StatisticsService.Summary summary = service.summary();
        assertThat(summary.checkinsToday()).isEqualTo(2);
        assertThat(summary.minutesToday()).isEqualTo(75);
        assertThat(summary.minutesBySubject().get("数学")).isEqualTo(25);

        List<StatisticsService.DailyPoint> points = service.daily(TODAY, TODAY);
        assertThat(points.getFirst().checkins()).isEqualTo(2);
        assertThat(points.getFirst().minutes()).isEqualTo(75);
    }
}
