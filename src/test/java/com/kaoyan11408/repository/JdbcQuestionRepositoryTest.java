package com.kaoyan11408.repository;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewQuestion;
import com.kaoyan11408.model.Question;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JdbcQuestionRepositoryTest {
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 22, 9, 30);
    private static final LocalDate DUE = LocalDate.of(2026, 12, 23);

    @TempDir
    Path tempDir;
    private Database database;
    private JdbcQuestionRepository repository;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("data").resolve("repository-test.db"));
        database.migrate();
        repository = new JdbcQuestionRepository(database);
    }

    private static NewQuestion newQuestion(String subject, String subsubject,
                                           String chapter, String topic,
                                           String summary, MasteryLevel level,
                                           int step) {
        return new NewQuestion(
                subject, subsubject, chapter, topic, summary, "错误原因", "个人笔记",
                level, step, CREATED, DUE
        );
    }

    @Test
    void insertReturnsSavedQuestionWithGeneratedId() {
        NewQuestion input = new NewQuestion(
                "408", "操作系统", "进程管理", "死锁", "银行家算法求安全序列",
                "Need 矩阵算错", "先找 Need <= Work 的进程",
                MasteryLevel.BARELY, 0, CREATED, LocalDate.of(2026, 12, 25)
        );

        Question saved = repository.insert(input);

        assertThat(saved.id()).isPositive();
        assertThat(saved.subject()).isEqualTo("408");
        assertThat(saved.subsubject()).isEqualTo("操作系统");
        assertThat(saved.chapter()).isEqualTo("进程管理");
        assertThat(saved.topic()).isEqualTo("死锁");
        assertThat(saved.questionSummary()).isEqualTo("银行家算法求安全序列");
        assertThat(saved.errorReason()).isEqualTo("Need 矩阵算错");
        assertThat(saved.personalNote()).isEqualTo("先找 Need <= Work 的进程");
        assertThat(saved.masteryLevel()).isEqualTo(MasteryLevel.BARELY);
        assertThat(saved.proficiencyStep()).isZero();
        assertThat(saved.createdAt()).isEqualTo(CREATED);
        assertThat(saved.nextReviewAt()).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(saved.subjectLabel()).isEqualTo("408 / 操作系统");
    }

    @Test
    void findAllAppliesSubjectAnd408SubsubjectOrderAndFilters() {
        repository.insert(newQuestion("数学", null, "高数", "极限", "数学摘要", MasteryLevel.STILL_WRONG, 0));
        repository.insert(newQuestion("408", "操作系统", "进程", "死锁", "操作系统摘要", MasteryLevel.STILL_WRONG, 0));
        repository.insert(newQuestion("408", "数据结构", "树", "遍历", "数据结构摘要", MasteryLevel.SKILLED, 1));
        repository.insert(newQuestion("英语", null, "阅读", "长难句", "英语摘要", MasteryLevel.BARELY, 0));

        List<Question> all = repository.findAll(null, null);
        assertThat(all).extracting(Question::id).containsExactly(1L, 3L, 2L, 4L);
        assertThat(repository.findAll("408", null))
                .extracting(Question::topic).containsExactly("遍历", "死锁");
        assertThat(repository.findAll(null, "操作系统"))
                .extracting(Question::questionSummary).containsExactly("操作系统摘要");
        assertThat(repository.findAll("408", "数据结构"))
                .extracting(Question::questionSummary).containsExactly("数据结构摘要");
        assertThat(repository.findAll("政治", null)).isEmpty();
    }

    @Test
    void dataRemainsAfterOpeningANewConnection() {
        repository.insert(newQuestion("数学", null, "高数", "极限", "数学摘要", MasteryLevel.STILL_WRONG, 0));

        JdbcQuestionRepository secondRepository =
                new JdbcQuestionRepository(new Database(database.path()));

        assertThat(secondRepository.findAll(null, null))
                .singleElement()
                .extracting(Question::questionSummary)
                .isEqualTo("数学摘要");
    }

    @Test
    void sqliteConstraintsRejectInvalidRowsAsBackstop() {
        String sql = """
                INSERT INTO questions (
                    subject, subsubject, chapter, topic, question_summary, error_reason,
                    personal_note, mastery_level, proficiency_step, created_at, next_review_at
                ) VALUES (?, ?, '章', '点', '摘要', '原因', '', ?, ?, '2026-12-22 09:30:00', '2026-12-23')
                """;
        List<Object[]> invalidRows = List.of(
                new Object[]{"408", "软件工程", "仍不会", 0},
                new Object[]{"数学", "数据结构", "仍不会", 0},
                new Object[]{"数学二", null, "仍不会", 0},
                new Object[]{"数学", null, "很熟练", 0},
                new Object[]{"数学", null, "仍不会", 4}
        );
        for (Object[] row : invalidRows) {
            assertThatThrownBy(() -> {
                try (Connection connection = database.open();
                     PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, (String) row[0]);
                    statement.setString(2, (String) row[1]);
                    statement.setString(3, (String) row[2]);
                    statement.setInt(4, (Integer) row[3]);
                    statement.executeUpdate();
                }
            }).isInstanceOf(SQLException.class);
        }
    }
}
