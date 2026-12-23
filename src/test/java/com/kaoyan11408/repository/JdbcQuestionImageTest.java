package com.kaoyan11408.repository;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NewQuestion;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JdbcQuestionImageTest {
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 22, 9, 30);
    private static final NewImage PNG = new NewImage("process.png", "image/png", new byte[]{1, 2, 3}, 320, 240);
    private static final NewImage JPG = new NewImage("note.jpg", "image/jpeg", new byte[]{4, 5}, 640, 480);

    @TempDir
    Path tempDir;
    private JdbcQuestionRepository repository;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("image-test.db"));
        database.migrate();
        repository = new JdbcQuestionRepository(database);
    }

    private static NewQuestion question(String summary) {
        return new NewQuestion(
                "408", "操作系统", "进程", "死锁", summary, "原因", "笔记",
                MasteryLevel.STILL_WRONG, 0, CREATED, LocalDate.of(2026, 12, 23)
        );
    }

    @Test
    void insertWithImagesAndReadThemBackInOrder() {
        Question saved = repository.insert(question("带图片的题"), List.of(PNG, JPG));

        List<QuestionImage> images = repository.findImages(saved.id());
        assertThat(images).hasSize(2);
        assertThat(images).extracting(QuestionImage::originalName).containsExactly("process.png", "note.jpg");
        assertThat(images).extracting(QuestionImage::mediaType).containsExactly("image/png", "image/jpeg");
        assertThat(images.get(0).data()).containsExactly(1, 2, 3);
        assertThat(images.get(1).data()).containsExactly(4, 5);
        assertThat(images.get(0).width()).isEqualTo(320);
        assertThat(images.get(0).height()).isEqualTo(240);
        assertThat(images).extracting(QuestionImage::sortOrder).containsExactly(0, 1);
        assertThat(images).allSatisfy(image -> {
            assertThat(image.id()).isPositive();
            assertThat(image.questionId()).isEqualTo(saved.id());
            assertThat(image.createdAt()).isEqualTo(CREATED);
        });
    }

    @Test
    void updateReplacesContentAndImagesWithoutChangingScheduleFields() {
        Question original = repository.insert(question("原标题"), List.of(PNG));
        Question updated = new Question(
                original.id(), "408", "数据结构", "树", "遍历", "新摘要", "新原因", "新笔记",
                original.masteryLevel(), original.proficiencyStep(), original.createdAt(), original.nextReviewAt()
        );

        Question result = repository.update(updated, List.of(JPG));

        assertThat(result).isEqualTo(updated);
        assertThat(repository.findById(original.id())).contains(updated);
        assertThat(repository.findImages(original.id()))
                .singleElement()
                .satisfies(image -> {
                    assertThat(image.originalName()).isEqualTo("note.jpg");
                    assertThat(image.data()).containsExactly(4, 5);
                });
    }

    @Test
    void invalidImageCausesWholeInsertRollback() {
        NewImage invalid = new NewImage("bad.png", "image/png", new byte[]{1}, 0, 10);

        assertThatThrownBy(() -> repository.insert(question("不会留下"), List.of(invalid)))
                .isInstanceOf(DataAccessException.class);

        assertThat(repository.findAll(null, null)).isEmpty();
    }

    @Test
    void deleteRemovesQuestionAndCascadesItsImages() {
        Question saved = repository.insert(question("待删除"), List.of(PNG, JPG));
        assertThat(repository.findImages(saved.id())).hasSize(2);

        boolean deleted = repository.delete(saved.id());

        assertThat(deleted).isTrue();
        assertThat(repository.findById(saved.id())).isEmpty();
        assertThat(repository.findImages(saved.id())).isEmpty();
        assertThat(repository.delete(saved.id())).isFalse();
    }
}
