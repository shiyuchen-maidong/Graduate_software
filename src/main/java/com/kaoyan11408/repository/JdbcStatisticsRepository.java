package com.kaoyan11408.repository;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.StudyLogEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JdbcStatisticsRepository implements StatisticsRepository {
    private final Database database;

    public JdbcStatisticsRepository(Database database) {
        this.database = database;
    }

    @Override
    public List<SubjectTotals> questionTotals(LocalDate dueOnOrBefore) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT subject,
                            COUNT(*) AS total,
                            SUM(CASE WHEN next_review_at <= ? THEN 1 ELSE 0 END) AS due
                     FROM questions
                     GROUP BY subject
                     """)) {
            statement.setString(1, dueOnOrBefore.toString());
            List<SubjectTotals> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new SubjectTotals(
                            rows.getString("subject"),
                            rows.getInt("total"),
                            rows.getInt("due")
                    ));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取错题统计失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<LocalDate, Integer> reviewCountsByDate() {
        Map<LocalDate, Integer> result = new LinkedHashMap<>();
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT substr(reviewed_at, 1, 10) AS day, COUNT(*) AS count
                     FROM review_logs
                     GROUP BY day
                     ORDER BY day ASC
                     """);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                result.put(LocalDate.parse(rows.getString("day")), rows.getInt("count"));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取每日复习统计失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<ReviewDay> reviewDaysBetween(LocalDate start, LocalDate end) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT substr(r.reviewed_at, 1, 10) AS day,
                            q.subject AS subject,
                            COUNT(*) AS reviews,
                            COALESCE(SUM(CASE WHEN r.is_correct = 1 THEN 1 ELSE 0 END), 0) AS correct,
                            COALESCE(SUM(CASE WHEN r.is_correct = 0 THEN 1 ELSE 0 END), 0) AS wrong
                     FROM review_logs r
                     JOIN questions q ON q.id = r.question_id
                     WHERE substr(r.reviewed_at, 1, 10) BETWEEN ? AND ?
                     GROUP BY day, q.subject
                     ORDER BY day ASC, q.subject ASC
                     """)) {
            statement.setString(1, start.toString());
            statement.setString(2, end.toString());
            List<ReviewDay> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new ReviewDay(
                            LocalDate.parse(rows.getString("day")),
                            rows.getString("subject"),
                            rows.getInt("reviews"),
                            rows.getInt("correct"),
                            rows.getInt("wrong")
                    ));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取每日正确率统计失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int totalReviewCount() {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM review_logs");
             ResultSet row = statement.executeQuery()) {
            row.next();
            return row.getInt(1);
        } catch (SQLException e) {
            throw new DataAccessException("读取累计复习次数失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<StudyDay> studyDaysBetween(LocalDate start, LocalDate end) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT study_date AS day, subject,
                            COUNT(*) AS sessions,
                            COALESCE(SUM(minutes), 0) AS minutes
                     FROM study_logs
                     WHERE study_date BETWEEN ? AND ?
                     GROUP BY study_date, subject
                     ORDER BY study_date ASC, subject ASC
                     """)) {
            statement.setString(1, start.toString());
            statement.setString(2, end.toString());
            List<StudyDay> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new StudyDay(
                            LocalDate.parse(rows.getString("day")),
                            rows.getString("subject"),
                            rows.getInt("sessions"),
                            rows.getInt("minutes")
                    ));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取学习时长统计失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<StudyLogEntry> studyEntriesBetween(LocalDate start, LocalDate end) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT study_date, subject, minutes, created_at, source
                     FROM study_logs
                     WHERE study_date BETWEEN ? AND ?
                     ORDER BY study_date ASC, subject ASC, created_at ASC, id ASC
                     """)) {
            statement.setString(1, start.toString());
            statement.setString(2, end.toString());
            List<StudyLogEntry> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new StudyLogEntry(
                            LocalDate.parse(rows.getString("study_date")),
                            rows.getString("subject"),
                            rows.getInt("minutes"),
                            java.time.LocalDateTime.parse(rows.getString("created_at"),
                                    Database.TIMESTAMP_FORMAT),
                            rows.getString("source")
                    ));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取学习记录失败：" + e.getMessage(), e);
        }
    }

    @Override
    public void upsertDailyQuestionSnapshot(LocalDate date, List<SubjectTotals> totals) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO daily_question_stats (
                        stat_date, subject, total_questions, due_questions
                    ) VALUES (?, ?, ?, ?)
                    ON CONFLICT(stat_date, subject) DO UPDATE SET
                        total_questions = excluded.total_questions,
                        due_questions = excluded.due_questions
                    """)) {
                for (SubjectTotals total : totals) {
                    statement.setString(1, date.toString());
                    statement.setString(2, total.subject());
                    statement.setInt(3, total.total());
                    statement.setInt(4, total.due());
                    statement.addBatch();
                }
                statement.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存每日错题统计失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<LocalDate, List<SubjectTotals>> dailyQuestionSnapshots(LocalDate start, LocalDate end) {
        Map<LocalDate, List<SubjectTotals>> result = new LinkedHashMap<>();
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT stat_date, subject, total_questions, due_questions
                     FROM daily_question_stats
                     WHERE stat_date BETWEEN ? AND ?
                     ORDER BY stat_date ASC, subject ASC
                     """)) {
            statement.setString(1, start.toString());
            statement.setString(2, end.toString());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    LocalDate date = LocalDate.parse(rows.getString("stat_date"));
                    result.computeIfAbsent(date, ignored -> new ArrayList<>()).add(
                            new SubjectTotals(
                                    rows.getString("subject"),
                                    rows.getInt("total_questions"),
                                    rows.getInt("due_questions")
                            ));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取每日错题快照失败：" + e.getMessage(), e);
        }
    }
}
