package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionDraft;
import com.kaoyan11408.repository.JdbcQuestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionServiceBatchTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-23T01:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);
    private static final NewImage IMAGE =
            new NewImage("batch.png", "image/png", new byte[]{1, 2, 3}, 20, 10);

    @TempDir
    Path tempDir;
    private JdbcQuestionRepository repository;
    private QuestionService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("batch-service.db"));
        database.migrate();
        repository = new JdbcQuestionRepository(database);
        service = new QuestionService(repository, CLOCK);
    }

    private static QuestionDraft draft(String summary, MasteryLevel level) {
        return new QuestionDraft(
                "408", "操作系统", "操作系统概述", "考点", summary, "原因", "", level
        );
    }

    @Test
    void batchMasteryUpdatesChangedLevelsAndKeepsUnchangedSchedules() {
        Question wrong = service.addQuestion(draft("仍不会题", MasteryLevel.STILL_WRONG));
        Question barely = service.addQuestion(draft("勉强题", MasteryLevel.BARELY));
        Question skilled = service.addQuestion(draft("熟练题", MasteryLevel.SKILLED));

        int changed = service.setMasteryFor(
                List.of(wrong.id(), skilled.id(), wrong.id()), MasteryLevel.SKILLED);

        assertThat(changed).isEqualTo(2);
        Question skilledWrong = repository.findById(wrong.id()).orElseThrow();
        assertThat(skilledWrong.masteryLevel()).isEqualTo(MasteryLevel.SKILLED);
        assertThat(skilledWrong.proficiencyStep()).isEqualTo(1);
        assertThat(skilledWrong.nextReviewAt()).isEqualTo(TODAY.plusDays(7));

        Question stillSkilled = repository.findById(skilled.id()).orElseThrow();
        assertThat(stillSkilled.masteryLevel()).isEqualTo(MasteryLevel.SKILLED);
        assertThat(stillSkilled.proficiencyStep()).isEqualTo(skilled.proficiencyStep());
        assertThat(stillSkilled.nextReviewAt()).isEqualTo(skilled.nextReviewAt());

        Question untouched = repository.findById(barely.id()).orElseThrow();
        assertThat(untouched).isEqualTo(barely);

        assertThat(service.setMasteryFor(
                List.of(barely.id(), skilled.id()), MasteryLevel.STILL_WRONG)).isEqualTo(2);
        Question resetBarely = repository.findById(barely.id()).orElseThrow();
        assertThat(resetBarely.masteryLevel()).isEqualTo(MasteryLevel.STILL_WRONG);
        assertThat(resetBarely.proficiencyStep()).isZero();
        assertThat(resetBarely.nextReviewAt()).isEqualTo(TODAY.plusDays(1));
    }

    @Test
    void batchDeleteRemovesOnlySelectedQuestionsAndCascadesAttachmentsAndReviews() {
        Question first = service.addQuestion(draft("第一题", MasteryLevel.STILL_WRONG), List.of(IMAGE));
        service.saveAnswer(first.id(), "答案文字", List.of(IMAGE));
        new ReviewService(repository, CLOCK).review(first.id(), MasteryLevel.SKILLED, true);
        Question second = service.addQuestion(draft("第二题", MasteryLevel.BARELY));
        Question keep = service.addQuestion(draft("保留题", MasteryLevel.STILL_WRONG));

        int deleted = service.deleteQuestions(List.of(first.id(), second.id(), first.id()));

        assertThat(deleted).isEqualTo(2);
        assertThat(repository.findAll(null, null))
                .extracting(Question::id).containsExactly(keep.id());
        assertThat(repository.findImages(first.id())).isEmpty();
        assertThat(repository.findAnswer(first.id()).isEmpty()).isTrue();
        assertThat(repository.countReviewsOn(TODAY)).isZero();
    }
}
