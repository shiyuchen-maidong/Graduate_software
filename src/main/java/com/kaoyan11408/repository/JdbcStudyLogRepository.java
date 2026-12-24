package com.kaoyan11408.repository;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.StudyLogEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class JdbcStudyLogRepository implements StudyLogRepository {
    private final Database database;

    public JdbcStudyLogRepository(Database database) {
        this.database = database;
    }

    @Override
    public void insert(LocalDate studyDate, String subject, int minutes, String note,
                       LocalDateTime createdAt, String source) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO study_logs (
                         study_date, subject, minutes, note, created_at, source
                     ) VALUES (?, ?, ?, ?, ?, ?)
                     """)) {
            statement.setString(1, studyDate.toString());
            statement.setString(2, subject);
            statement.setInt(3, minutes);
            statement.setString(4, note == null ? "" : note);
            statement.setString(5, createdAt.format(Database.TIMESTAMP_FORMAT));
            statement.setString(6, source);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("记录专注时长失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<StudyLogEntry> findEntriesOn(LocalDate date) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT study_date, subject, minutes, created_at, source
                     FROM study_logs
                     WHERE study_date = ?
                     ORDER BY created_at ASC, id ASC
                     """)) {
            statement.setString(1, date.toString());
            List<StudyLogEntry> entries = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    entries.add(new StudyLogEntry(
                            LocalDate.parse(rows.getString("study_date")),
                            rows.getString("subject"),
                            rows.getInt("minutes"),
                            LocalDateTime.parse(rows.getString("created_at"),
                                    Database.TIMESTAMP_FORMAT),
                            rows.getString("source")
                    ));
                }
            }
            return entries;
        } catch (SQLException e) {
            throw new DataAccessException("读取学习记录失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int totalMinutesOn(LocalDate date) {
        return queryInt(
                "SELECT COALESCE(SUM(minutes), 0) FROM study_logs WHERE study_date = ?", date);
    }

    @Override
    public int countOn(LocalDate date) {
        return queryInt(
                "SELECT COUNT(*) FROM study_logs WHERE study_date = ?", date);
    }

    private int queryInt(String sql, LocalDate date) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, date.toString());
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return row.getInt(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取专注记录失败：" + e.getMessage(), e);
        }
    }
}
