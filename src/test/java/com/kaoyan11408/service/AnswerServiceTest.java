package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionAnswer;
import com.kaoyan11408.model.QuestionDraft;
import com.kaoyan11408.repository.JdbcQuestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnswerServiceTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-22T01:30:00Z"), ZoneId.of("Asia/Shanghai"));
    private static final NewImage QUESTION_IMG =
            new NewImage("question.png", "image/png", new byte[]{1, 2}, 100, 80);
    private static final NewImage ANSWER_IMG_A =
            new NewImage("answer-a.png", "image/png", new byte[]{3, 4, 5}, 300, 200);
    private static final NewImage ANSWER_IMG_B =
            new NewImage("answer-b.jpg", "image/jpeg", new byte[]{6, 7}, 400, 250);

    @TempDir
    Path tempDir;
    private Database database;
    private QuestionService service;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("answers-test.db"));
        database.migrate();
        service = new QuestionService(new JdbcQuestionRepository(database), CLOCK);
    }

    private static QuestionDraft draft() {
        return new QuestionDraft(
                "数学", null, StudyConstants.MATH_CHAPTERS.getFirst(), "极限",
                "题目摘要", "错误原因", "个人笔记", MasteryLevel.STILL_WRONG
        );
    }

    @Test
    void answerIsStoredSeparatelyFromQuestionImagesAndText() {
        Question question = service.addQuestion(draft(), List.of(QUESTION_IMG));

        service.saveAnswer(question.id(), "  第一版答案\n带换行  ", List.of(ANSWER_IMG_A));

        QuestionAnswer answer = service.answerFor(question.id());
        assertThat(answer.text()).isEqualTo("第一版答案\n带换行");
        assertThat(answer.images()).singleElement().satisfies(image -> {
            assertThat(image.originalName()).isEqualTo("answer-a.png");
            assertThat(image.data()).containsExactly(3, 4, 5);
            assertThat(image.width()).isEqualTo(300);
        });
        assertThat(service.images(question.id())).singleElement().satisfies(image -> {
            assertThat(image.originalName()).isEqualTo("question.png");
        });
        assertThat(service.answerFor(question.id()).isEmpty()).isFalse();
    }

    @Test
    void savingAnswerAgainReplacesOldAnswerAndDoesNotChangeQuestionSchedule() {
        Question original = service.addQuestion(draft(), List.of(QUESTION_IMG));
        service.saveAnswer(original.id(), "旧答案", List.of(ANSWER_IMG_A));

        service.saveAnswer(original.id(), "新答案", List.of(ANSWER_IMG_B));

        QuestionAnswer answer = service.answerFor(original.id());
        assertThat(answer.text()).isEqualTo("新答案");
        assertThat(answer.images()).singleElement()
                .extracting("originalName").isEqualTo("answer-b.jpg");
        Question current = service.listQuestions(null, null).getFirst();
        assertThat(current).isEqualTo(original);
    }

    @Test
    void emptyAnswerIsRejectedAndExistingAnswerKept() {
        Question question = service.addQuestion(draft());
        service.saveAnswer(question.id(), "已有答案", List.of(ANSWER_IMG_A));

        assertThatThrownBy(() -> service.saveAnswer(question.id(), "   ", List.of()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("答案内容不能为空");
        assertThat(service.answerFor(question.id()).text()).isEqualTo("已有答案");
        assertThat(service.answerFor(question.id()).images()).hasSize(1);
    }

    @Test
    void imageOnlyAnswerIsAllowedAndMissingQuestionIsRejected() {
        Question question = service.addQuestion(draft());
        service.saveAnswer(question.id(), "", List.of(ANSWER_IMG_B));
        assertThat(service.answerFor(question.id()).text()).isEmpty();
        assertThat(service.answerFor(question.id()).images()).hasSize(1);

        assertThatThrownBy(() -> service.saveAnswer(9999, "不存在", List.of()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("不存在");
    }

    @Test
    void deletingQuestionRemovesItsAnswerImagesToo() throws Exception {
        Question question = service.addQuestion(draft());
        service.saveAnswer(question.id(), "答案", List.of(ANSWER_IMG_A, ANSWER_IMG_B));
        service.deleteQuestion(question.id());

        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM answer_images WHERE question_id = ?")) {
            statement.setLong(1, question.id());
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                assertThat(row.getInt(1)).isZero();
            }
        }
        assertThat(service.answerFor(question.id()).images()).isEmpty();
    }
}
