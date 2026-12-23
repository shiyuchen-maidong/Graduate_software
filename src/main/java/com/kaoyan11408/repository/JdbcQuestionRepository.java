package com.kaoyan11408.repository;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NewQuestion;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionAnswer;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.model.ReviewLogDetail;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JdbcQuestionRepository implements QuestionRepository {
    private static final String INSERT_SQL = """
            INSERT INTO questions (
                subject, subsubject, chapter, topic, question_summary,
                error_reason, personal_note, mastery_level, proficiency_step,
                created_at, next_review_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String INSERT_IMAGE_SQL_TEMPLATE = """
            INSERT INTO %s (
                question_id, original_name, media_type, image_data,
                width, height, sort_order, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private final Database database;

    public JdbcQuestionRepository(Database database) {
        this.database = database;
    }

    @Override
    public Question insert(NewQuestion question) {
        return insert(question, List.of());
    }

    @Override
    public Question insert(NewQuestion question, List<NewImage> images) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try {
                long id = insertRow(connection, question);
                insertImages(connection, "question_images", id, images, question.createdAt());
                connection.commit();
                return new Question(
                        id,
                        question.subject(),
                        question.subsubject(),
                        question.chapter(),
                        question.topic(),
                        question.questionSummary(),
                        question.errorReason(),
                        question.personalNote(),
                        question.masteryLevel(),
                        question.proficiencyStep(),
                        question.createdAt(),
                        question.nextReviewAt()
                );
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Question update(Question question, List<NewImage> images) {
        String sql = """
                UPDATE questions
                SET subject = ?, subsubject = ?, chapter = ?, topic = ?,
                    question_summary = ?, error_reason = ?, personal_note = ?,
                    mastery_level = ?, proficiency_step = ?, next_review_at = ?
                WHERE id = ?
                """;
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, question.subject());
                statement.setString(2, question.subsubject());
                statement.setString(3, question.chapter());
                statement.setString(4, question.topic());
                statement.setString(5, question.questionSummary());
                statement.setString(6, question.errorReason());
                statement.setString(7, question.personalNote());
                statement.setString(8, question.masteryLevel().label());
                statement.setInt(9, question.proficiencyStep());
                statement.setString(10, question.nextReviewAt().toString());
                statement.setLong(11, question.id());
                if (statement.executeUpdate() == 0) {
                    throw new DataAccessException("错题不存在或已被删除");
                }
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM question_images WHERE question_id = ?")) {
                    delete.setLong(1, question.id());
                    delete.executeUpdate();
                }
                insertImages(connection, "question_images", question.id(), images, LocalDateTime.now());
                connection.commit();
                return question;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("更新错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Question> findById(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM questions WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(mapRow(row)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<QuestionImage> findImages(long questionId) {
        try (Connection connection = database.open()) {
            return loadImages(connection, "question_images", questionId);
        } catch (SQLException e) {
            throw new DataAccessException("读取错题图片失败：" + e.getMessage(), e);
        }
    }

    @Override
    public QuestionAnswer findAnswer(long questionId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT answer_text FROM questions WHERE id = ?")) {
            statement.setLong(1, questionId);
            try (ResultSet row = statement.executeQuery()) {
                if (!row.next()) {
                    return new QuestionAnswer("", List.of());
                }
                String text = row.getString(1);
                return new QuestionAnswer(
                        text == null ? "" : text,
                        loadImages(connection, "answer_images", questionId)
                );
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取答案失败：" + e.getMessage(), e);
        }
    }

    @Override
    public void saveAnswer(long questionId, String text, List<NewImage> images, LocalDateTime createdAt) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE questions SET answer_text = ? WHERE id = ?")) {
                statement.setString(1, text == null ? "" : text);
                statement.setLong(2, questionId);
                if (statement.executeUpdate() == 0) {
                    throw new DataAccessException("错题不存在或已被删除");
                }
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM answer_images WHERE question_id = ?")) {
                    delete.setLong(1, questionId);
                    delete.executeUpdate();
                }
                insertImages(connection, "answer_images", questionId, images, createdAt);
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存答案失败：" + e.getMessage(), e);
        }
    }

    private static List<QuestionImage> loadImages(Connection connection, String table, long questionId)
            throws SQLException {
        String sql = "SELECT * FROM " + table
                + "\nWHERE question_id = ?\nORDER BY sort_order ASC, id ASC";
        List<QuestionImage> images = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, questionId);
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    images.add(new QuestionImage(
                            row.getLong("id"),
                            row.getLong("question_id"),
                            row.getString("original_name"),
                            row.getString("media_type"),
                            row.getBytes("image_data"),
                            row.getInt("width"),
                            row.getInt("height"),
                            row.getInt("sort_order"),
                            LocalDateTime.parse(row.getString("created_at"), Database.TIMESTAMP_FORMAT)
                    ));
                }
            }
            return images;
        }
    }

    @Override
    public List<String> listChapters(String subject, String subsubject) {
        List<String> result = new ArrayList<>();
        String sql = "SELECT name FROM chapters WHERE subject = ?"
                + (subsubject == null ? "" : " AND subsubject = ?")
                + "\n" + """
                 ORDER BY
                    CASE subsubject
                        WHEN '' THEN -1
                        WHEN '数据结构' THEN 0
                        WHEN '计算机组成原理' THEN 1
                        WHEN '操作系统' THEN 2
                        WHEN '计算机网络' THEN 3
                        ELSE 9
                    END,
                    sort_order ASC, name ASC
                """;
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, subject);
            if (subsubject != null) {
                statement.setString(2, subsubject);
            }
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(rows.getString(1));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取章节失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM questions WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("删除错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int deleteAll(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM questions WHERE id = ?")) {
                int deleted = 0;
                for (Long id : ids) {
                    if (id == null) {
                        continue;
                    }
                    statement.setLong(1, id);
                    deleted += statement.executeUpdate();
                }
                connection.commit();
                return deleted;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("批量删除错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int updateMasteryBatch(List<Question> questions) {
        if (questions == null || questions.isEmpty()) {
            return 0;
        }
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    UPDATE questions
                    SET mastery_level = ?, proficiency_step = ?, next_review_at = ?
                    WHERE id = ?
                    """)) {
                int updated = 0;
                for (Question question : questions) {
                    statement.setString(1, question.masteryLevel().label());
                    statement.setInt(2, question.proficiencyStep());
                    statement.setString(3, question.nextReviewAt().toString());
                    statement.setLong(4, question.id());
                    updated += statement.executeUpdate();
                }
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("批量更新掌握等级失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<Question> findAll(String subject, String subsubject) {
        StringBuilder sql = new StringBuilder("""
                SELECT q.*
                FROM questions q
                LEFT JOIN chapters c
                    ON c.subject = q.subject
                    AND c.subsubject = COALESCE(q.subsubject, '')
                    AND c.name = q.chapter
                """);
        List<String> filters = new ArrayList<>();
        List<String> parameters = new ArrayList<>();
        if (subject != null) {
            filters.add("q.subject = ?");
            parameters.add(subject);
        }
        if (subsubject != null) {
            filters.add("q.subsubject = ?");
            parameters.add(subsubject);
        }
        if (!filters.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", filters));
        }
        sql.append("""
                 ORDER BY
                    CASE q.subject
                        WHEN '数学' THEN 0
                        WHEN '408' THEN 1
                        WHEN '英语' THEN 2
                        WHEN '政治' THEN 3
                        ELSE 9
                    END,
                    CASE
                        WHEN q.subject = '408' THEN
                            CASE q.subsubject
                                WHEN '数据结构' THEN 0
                                WHEN '计算机组成原理' THEN 1
                                WHEN '操作系统' THEN 2
                                WHEN '计算机网络' THEN 3
                                ELSE 9
                            END
                        ELSE 0
                    END,
                    CASE
                        WHEN q.subject IN ('数学', '408') THEN COALESCE(c.sort_order, 9999)
                        ELSE 0
                    END,
                    q.id ASC
                """);
        List<Question> result = new ArrayList<>();
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < parameters.size(); i++) {
                statement.setString(i + 1, parameters.get(i));
            }
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(mapRow(rows));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int countReviewsOn(LocalDate date) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM review_logs WHERE substr(reviewed_at, 1, 10) = ?")) {
            statement.setString(1, date.toString());
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return row.getInt(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取今日复习记录失败：" + e.getMessage(), e);
        }
    }

    @Override
    public void recordReview(long questionId, MasteryLevel result, Boolean isCorrect,
                             int newProficiencyStep,
                             int intervalDays, LocalDate nextReviewAt, LocalDateTime reviewedAt,
                             String note) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement update = connection.prepareStatement("""
                    UPDATE questions
                    SET mastery_level = ?, proficiency_step = ?, next_review_at = ?
                    WHERE id = ?
                    """);
                 PreparedStatement insert = connection.prepareStatement("""
                         INSERT INTO review_logs (
                             question_id, reviewed_at, result, is_correct,
                             interval_days, next_review_at, note
                         ) VALUES (?, ?, ?, ?, ?, ?, ?)
                         """)) {
                update.setString(1, result.label());
                update.setInt(2, newProficiencyStep);
                update.setString(3, nextReviewAt.toString());
                update.setLong(4, questionId);
                if (update.executeUpdate() == 0) {
                    throw new DataAccessException("错题不存在或已被删除");
                }
                insert.setLong(1, questionId);
                insert.setString(2, reviewedAt.format(Database.TIMESTAMP_FORMAT));
                insert.setString(3, result.label());
                insert.setObject(4, isCorrect == null ? null : (isCorrect ? 1 : 0));
                insert.setInt(5, intervalDays);
                insert.setString(6, nextReviewAt.toString());
                insert.setString(7, note == null ? "" : note);
                insert.executeUpdate();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存复习结果失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<LocalDate, Integer> reviewCountsByDate() {
        Map<LocalDate, Integer> counts = new LinkedHashMap<>();
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT substr(reviewed_at, 1, 10) AS day, COUNT(*) AS count
                     FROM review_logs
                     GROUP BY day
                     ORDER BY day ASC
                     """);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                counts.put(LocalDate.parse(rows.getString("day")), rows.getInt("count"));
            }
            return counts;
        } catch (SQLException e) {
            throw new DataAccessException("读取每日复习统计失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<ReviewLogDetail> findReviewDetailsOn(LocalDate date) {
        String sql = """
                SELECT
                    r.id AS log_id,
                    r.reviewed_at AS reviewed_at,
                    r.result AS review_result,
                    r.is_correct AS review_correct,
                    r.interval_days AS review_interval,
                    r.next_review_at AS review_next,
                    r.note AS review_note,
                    q.*
                FROM review_logs r
                JOIN questions q ON q.id = r.question_id
                WHERE substr(r.reviewed_at, 1, 10) = ?
                ORDER BY r.reviewed_at DESC, r.id DESC
                """;
        List<ReviewLogDetail> result = new ArrayList<>();
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, date.toString());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    Question question = mapRow(rows);
                    int correctValue = rows.getInt("review_correct");
                    Boolean isCorrect = rows.wasNull() ? null : correctValue != 0;
                    result.add(new ReviewLogDetail(
                            rows.getLong("log_id"),
                            LocalDateTime.parse(rows.getString("reviewed_at"),
                                    Database.TIMESTAMP_FORMAT),
                            MasteryLevel.fromLabel(rows.getString("review_result")),
                            isCorrect,
                            rows.getInt("review_interval"),
                            LocalDate.parse(rows.getString("review_next")),
                            rows.getString("review_note"),
                            question
                    ));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("读取复习记录失败：" + e.getMessage(), e);
        }
    }

    private static long insertRow(Connection connection, NewQuestion question) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, question.subject());
            statement.setString(2, question.subsubject());
            statement.setString(3, question.chapter());
            statement.setString(4, question.topic());
            statement.setString(5, question.questionSummary());
            statement.setString(6, question.errorReason());
            statement.setString(7, question.personalNote());
            statement.setString(8, question.masteryLevel().label());
            statement.setInt(9, question.proficiencyStep());
            statement.setString(10, question.createdAt().format(Database.TIMESTAMP_FORMAT));
            statement.setString(11, question.nextReviewAt().toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("保存错题后未取得 id");
                }
                return keys.getLong(1);
            }
        }
    }

    private static void insertImages(Connection connection, String table, long questionId,
                                     List<NewImage> images, LocalDateTime createdAt) throws SQLException {
        if (images == null || images.isEmpty()) {
            return;
        }
        String sql = INSERT_IMAGE_SQL_TEMPLATE.formatted(table);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int order = 0;
            for (NewImage image : images) {
                statement.setLong(1, questionId);
                statement.setString(2, image.originalName() == null ? "" : image.originalName());
                statement.setString(3, image.mediaType() == null ? "" : image.mediaType());
                statement.setBytes(4, image.data());
                statement.setInt(5, image.width());
                statement.setInt(6, image.height());
                statement.setInt(7, order++);
                statement.setString(8, createdAt.format(Database.TIMESTAMP_FORMAT));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void rollbackQuietly(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }

    private static Question mapRow(ResultSet row) throws SQLException {
        try {
            return new Question(
                    row.getLong("id"),
                    row.getString("subject"),
                    row.getString("subsubject"),
                    row.getString("chapter"),
                    row.getString("topic"),
                    row.getString("question_summary"),
                    row.getString("error_reason"),
                    row.getString("personal_note"),
                    MasteryLevel.fromLabel(row.getString("mastery_level")),
                    row.getInt("proficiency_step"),
                    LocalDateTime.parse(row.getString("created_at"), Database.TIMESTAMP_FORMAT),
                    LocalDate.parse(row.getString("next_review_at"))
            );
        } catch (RuntimeException e) {
            throw new DataAccessException("数据库中的错题数据格式不正确：" + e.getMessage(), e);
        }
    }
}
