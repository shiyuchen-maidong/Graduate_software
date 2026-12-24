package com.kaoyan11408.repository;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanDraft;
import com.kaoyan11408.model.StudyPlanImage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcStudyPlanRepository implements StudyPlanRepository {
    private final Database database;

    public JdbcStudyPlanRepository(Database database) {
        this.database = database;
    }

    @Override
    public List<StudyPlan> findAll() {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT * FROM study_plans
                     ORDER BY plan_date ASC,
                              CASE WHEN start_time = '' THEN 1 ELSE 0 END ASC,
                              start_time ASC, id ASC
                     """);
             ResultSet rows = statement.executeQuery()) {
            List<StudyPlan> result = new ArrayList<>();
            while (rows.next()) {
                result.add(mapRow(rows));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取学习计划失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Optional<StudyPlan> findById(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM study_plans WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapRow(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取学习计划失败：" + e.getMessage(), e);
        }
    }

    @Override
    public StudyPlan insert(StudyPlanDraft draft, LocalDateTime createdAt) {
        String sql = """
                INSERT INTO study_plans (
                    plan_date, subject, title, content, start_time, end_time,
                    created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, draft.planDate().toString());
            statement.setString(2, draft.subject());
            statement.setString(3, draft.title());
            statement.setString(4, draft.content());
            statement.setString(5, draft.startTime());
            statement.setString(6, draft.endTime());
            String timestamp = createdAt.format(Database.TIMESTAMP_FORMAT);
            statement.setString(7, timestamp);
            statement.setString(8, timestamp);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("保存学习计划后未取得 id");
                }
                return new StudyPlan(keys.getLong(1), draft.planDate(), draft.subject(),
                        draft.title(), draft.content(), draft.startTime(), draft.endTime(),
                        false, null, createdAt, createdAt);
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存学习计划失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(long id, StudyPlanDraft draft, LocalDateTime updatedAt) {
        String sql = """
                UPDATE study_plans
                SET plan_date = ?, subject = ?, title = ?, content = ?,
                    start_time = ?, end_time = ?, updated_at = ?
                WHERE id = ?
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, draft.planDate().toString());
            statement.setString(2, draft.subject());
            statement.setString(3, draft.title());
            statement.setString(4, draft.content());
            statement.setString(5, draft.startTime());
            statement.setString(6, draft.endTime());
            statement.setString(7, updatedAt.format(Database.TIMESTAMP_FORMAT));
            statement.setLong(8, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("更新学习计划失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM study_plans WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("删除学习计划失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean setCompleted(long id, boolean completed, LocalDateTime completedAt,
                                LocalDateTime updatedAt) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE study_plans
                     SET completed = ?, completed_at = ?, updated_at = ?
                     WHERE id = ?
                     """)) {
            statement.setInt(1, completed ? 1 : 0);
            if (completedAt == null) {
                statement.setNull(2, java.sql.Types.VARCHAR);
            } else {
                statement.setString(2, completedAt.format(Database.TIMESTAMP_FORMAT));
            }
            statement.setString(3, updatedAt.format(Database.TIMESTAMP_FORMAT));
            statement.setLong(4, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("更新学习计划完成状态失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<StudyPlanImage> findImages(long planId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT * FROM study_plan_images
                     WHERE plan_id = ?
                     ORDER BY sort_order ASC, id ASC
                     """)) {
            statement.setLong(1, planId);
            List<StudyPlanImage> images = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    images.add(new StudyPlanImage(
                            rows.getLong("id"),
                            rows.getLong("plan_id"),
                            rows.getString("original_name"),
                            rows.getString("media_type"),
                            rows.getBytes("image_data"),
                            rows.getInt("width"),
                            rows.getInt("height"),
                            rows.getInt("sort_order"),
                            LocalDateTime.parse(rows.getString("created_at"),
                                    Database.TIMESTAMP_FORMAT)
                    ));
                }
            }
            return images;
        } catch (SQLException e) {
            throw new DataAccessException("读取学习计划图片失败：" + e.getMessage(), e);
        }
    }

    @Override
    public void replaceImages(long planId, List<NewImage> images, LocalDateTime createdAt) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM study_plan_images WHERE plan_id = ?");
                 PreparedStatement insert = connection.prepareStatement("""
                         INSERT INTO study_plan_images (
                             plan_id, original_name, media_type, image_data,
                             width, height, sort_order, created_at
                         ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                         """)) {
                delete.setLong(1, planId);
                delete.executeUpdate();
                int order = 0;
                for (NewImage image : images) {
                    insert.setLong(1, planId);
                    insert.setString(2, image.originalName() == null ? "" : image.originalName());
                    insert.setString(3, image.mediaType() == null ? "" : image.mediaType());
                    insert.setBytes(4, image.data());
                    insert.setInt(5, image.width());
                    insert.setInt(6, image.height());
                    insert.setInt(7, order++);
                    insert.setString(8, createdAt.format(Database.TIMESTAMP_FORMAT));
                    insert.addBatch();
                }
                insert.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存学习计划图片失败：" + e.getMessage(), e);
        }
    }

    private static void rollbackQuietly(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }

    private static StudyPlan mapRow(ResultSet row) throws SQLException {
        return new StudyPlan(
                row.getLong("id"),
                LocalDate.parse(row.getString("plan_date")),
                row.getString("subject"),
                row.getString("title"),
                row.getString("content"),
                row.getString("start_time"),
                row.getString("end_time"),
                row.getInt("completed") != 0,
                row.getString("completed_at") == null ? null
                        : LocalDateTime.parse(row.getString("completed_at"), Database.TIMESTAMP_FORMAT),
                LocalDateTime.parse(row.getString("created_at"), Database.TIMESTAMP_FORMAT),
                LocalDateTime.parse(row.getString("updated_at"), Database.TIMESTAMP_FORMAT)
        );
    }
}
