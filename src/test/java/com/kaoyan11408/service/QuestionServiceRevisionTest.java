package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionDraft;
import com.kaoyan11408.repository.JdbcQuestionRepository;
import com.kaoyan11408.repository.QuestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionServiceRevisionTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-22T01:30:00Z"), ZoneId.of("Asia/Shanghai"));
    private static final NewImage IMG_A =
            new NewImage("a.png", "image/png", new byte[]{1, 2}, 100, 80);
    private static final NewImage IMG_B =
            new NewImage("b.jpg", "image/jpeg", new byte[]{3, 4, 5}, 200, 100);

    @TempDir
    Path tempDir;
    private QuestionService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("service-revision.db"));
        database.migrate();
        service = new QuestionService(new JdbcQuestionRepository(database), CLOCK);
    }

    private static QuestionDraft draft(String summary, MasteryLevel level) {
        return new QuestionDraft(
                "408", "操作系统", "进程", "死锁", summary, "原因", "笔记", level
        );
    }

    @Test
    void addQuestionWithImagesPersistsBoth() {
        Question saved = service.addQuestion(draft("带图错题", MasteryLevel.BARELY), List.of(IMG_A, IMG_B));

        assertThat(saved.id()).isPositive();
        assertThat(service.images(saved.id()))
                .extracting("originalName").containsExactly("a.png", "b.jpg");
        assertThat(service.listQuestions(null, null)).singleElement().isEqualTo(saved);
    }

    @Test
    void updateChangesContentAndImagesAndKeepsScheduleWhenMasteryUnchanged() {
        Question original = service.addQuestion(draft("原摘要", MasteryLevel.SKILLED), List.of(IMG_A));
        QuestionDraft changed = new QuestionDraft(
                "408", "数据结构", "树", "遍历", "新摘要", "新原因", "新笔记", MasteryLevel.SKILLED
        );

        Question updated = service.updateQuestion(original.id(), changed, List.of(IMG_B));

        assertThat(updated.id()).isEqualTo(original.id());
        assertThat(updated.subject()).isEqualTo("408");
        assertThat(updated.subsubject()).isEqualTo("数据结构");
        assertThat(updated.chapter()).isEqualTo("树");
        assertThat(updated.topic()).isEqualTo("遍历");
        assertThat(updated.questionSummary()).isEqualTo("新摘要");
        assertThat(updated.errorReason()).isEqualTo("新原因");
        assertThat(updated.personalNote()).isEqualTo("新笔记");
        assertThat(updated.masteryLevel()).isEqualTo(MasteryLevel.SKILLED);
        assertThat(updated.proficiencyStep()).isEqualTo(original.proficiencyStep());
        assertThat(updated.createdAt()).isEqualTo(original.createdAt());
        assertThat(updated.nextReviewAt()).isEqualTo(original.nextReviewAt());
        assertThat(service.images(original.id()))
                .singleElement().extracting("originalName").isEqualTo("b.jpg");
    }

    @Test
    void changingMasteryDuringEditReschedulesFromToday() {
        Question original = service.addQuestion(draft("仍不会的题", MasteryLevel.STILL_WRONG), List.of());
        QuestionDraft toSkilled = new QuestionDraft(
                "408", "操作系统", "进程", "死锁", "仍不会的题", "原因", "笔记", MasteryLevel.SKILLED
        );

        Question first = service.updateQuestion(original.id(), toSkilled, List.of());

        LocalDate today = LocalDate.now(CLOCK);
        assertThat(first.masteryLevel()).isEqualTo(MasteryLevel.SKILLED);
        assertThat(first.proficiencyStep()).isEqualTo(1);
        assertThat(first.nextReviewAt()).isEqualTo(today.plusDays(7));
        assertThat(first.createdAt()).isEqualTo(original.createdAt());

        QuestionDraft toBarely = new QuestionDraft(
                "408", "操作系统", "进程", "死锁", "仍不会的题", "原因", "笔记", MasteryLevel.BARELY
        );
        Question second = service.updateQuestion(original.id(), toBarely, List.of());
        assertThat(second.masteryLevel()).isEqualTo(MasteryLevel.BARELY);
        assertThat(second.proficiencyStep()).isZero();
        assertThat(second.nextReviewAt()).isEqualTo(today.plusDays(3));
    }

    @Test
    void updateMissingQuestionIsRejected() {
        assertThatThrownBy(() -> service.updateQuestion(999, draft("不存在", MasteryLevel.STILL_WRONG), List.of()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("不存在");
    }

    @Test
    void imageLimitsAndEmptyContentAreValidated() {
        List<NewImage> tooMany = new ArrayList<>();
        for (int i = 0; i <= QuestionService.MAX_IMAGES; i++) {
            tooMany.add(IMG_A);
        }
        assertThatThrownBy(() -> service.addQuestion(draft("太多图", MasteryLevel.STILL_WRONG), tooMany))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("最多");

        NewImage empty = new NewImage("empty.png", "image/png", new byte[0], 10, 10);
        assertThatThrownBy(() -> service.addQuestion(draft("空图", MasteryLevel.STILL_WRONG), List.of(empty)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("不能为空");

        NewImage badSize = new NewImage("bad.png", "image/png", new byte[]{1}, 0, 10);
        assertThatThrownBy(() -> service.addQuestion(draft("尺寸错误", MasteryLevel.STILL_WRONG), List.of(badSize)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("尺寸");

        byte[] big = new byte[QuestionService.MAX_IMAGE_BYTES + 1];
        NewImage tooBig = new NewImage("big.png", "image/png", big, 10, 10);
        assertThatThrownBy(() -> service.addQuestion(draft("大图", MasteryLevel.STILL_WRONG), List.of(tooBig)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("8MB");

        assertThat(service.listQuestions(null, null)).isEmpty();
    }
}
