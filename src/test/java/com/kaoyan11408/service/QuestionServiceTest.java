package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewQuestion;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestionServiceTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-22T01:30:00Z"), ZONE);
    private static final LocalDateTime EXPECTED_NOW = LocalDateTime.of(2026, 12, 22, 9, 30);
    private static final String MATH_CHAPTER = StudyConstants.MATH_CHAPTERS.getFirst();

    @TempDir
    Path tempDir;
    private QuestionService service;
    private QuestionRepository repository;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("service-test.db"));
        database.migrate();
        repository = new JdbcQuestionRepository(database);
        service = new QuestionService(repository, CLOCK);
    }

    private static QuestionDraft draft(MasteryLevel level) {
        return new QuestionDraft(
                "408", "操作系统", " 进程管理 ", " 死锁 ", " 银行家算法 ",
                " Need 矩阵算错 ", " 先找 Need <= Work 的进程 ", level
        );
    }

    @Test
    void addQuestionComputesFirstReviewForEachInitialLevel() {
        record Expected(int step, int days) {
        }
        var cases = new java.util.LinkedHashMap<>(java.util.Map.of(
                MasteryLevel.STILL_WRONG, new Expected(0, 1),
                MasteryLevel.BARELY, new Expected(0, 3),
                MasteryLevel.SKILLED, new Expected(1, 7)
        ));
        for (var entry : cases.entrySet()) {
            Question saved = service.addQuestion(draft(entry.getKey()));
            assertThat(saved.masteryLevel()).isEqualTo(entry.getKey());
            assertThat(saved.proficiencyStep()).isEqualTo(entry.getValue().step());
            assertThat(saved.createdAt()).isEqualTo(EXPECTED_NOW);
            assertThat(saved.nextReviewAt()).isEqualTo(
                    EXPECTED_NOW.toLocalDate().plusDays(entry.getValue().days()));
            assertThat(saved.chapter()).isEqualTo("进程管理");
            assertThat(saved.topic()).isEqualTo("死锁");
            assertThat(saved.questionSummary()).isEqualTo("银行家算法");
            assertThat(saved.errorReason()).isEqualTo("Need 矩阵算错");
            assertThat(saved.personalNote()).isEqualTo("先找 Need <= Work 的进程");
            assertThat(saved.subjectLabel()).isEqualTo("408 / 操作系统");
        }
    }

    @Test
    void acceptsAllFourSubjectsAndAll408Subsubjects() {
        for (String subject : StudyConstants.SUBJECTS) {
            String subsubject = "408".equals(subject) ? "计算机网络" : null;
            String chapter = "数学".equals(subject) ? MATH_CHAPTER : "章";
            QuestionDraft draft = new QuestionDraft(
                    subject, subsubject, chapter, "点", "摘要", "原因", "",
                    MasteryLevel.STILL_WRONG
            );
            Question saved = service.addQuestion(draft);
            assertThat(saved.subject()).isEqualTo(subject);
            assertThat(saved.subsubject()).isEqualTo(subsubject);
            assertThat(saved.createdAt()).isEqualTo(EXPECTED_NOW);
            assertThat(saved.nextReviewAt()).isEqualTo(LocalDate.of(2026, 12, 23));
        }
        for (String subsubject : StudyConstants.CS408_SUBSUBJECTS) {
            QuestionDraft draft = new QuestionDraft(
                    "408", subsubject, "章", "点", "摘要", "原因", "",
                    MasteryLevel.STILL_WRONG
            );
            assertThat(service.addQuestion(draft).subsubject()).isEqualTo(subsubject);
        }
    }

    @Test
    void invalidDraftDataIsRejectedBeforeInsert() {
        assertInvalid(new QuestionDraft("计算机", null, "章", "点", "摘要", "原因", "", MasteryLevel.STILL_WRONG), "科目");
        assertInvalid(new QuestionDraft("408", "软件工程", "章", "点", "摘要", "原因", "", MasteryLevel.STILL_WRONG), "子科目");
        assertInvalid(new QuestionDraft("数学", "数据结构", "章", "点", "摘要", "原因", "", MasteryLevel.STILL_WRONG), "只有 408");
        assertInvalid(new QuestionDraft("数学", null, "不存在的章节", "点", "摘要", "原因", "", MasteryLevel.STILL_WRONG), "从目录中选择");
        assertThat(service.listQuestions(null, null)).isEmpty();
    }

    @Test
    void onlySubjectIsRequiredForNewQuestion() {
        Question minimalMath = service.addQuestion(
                new QuestionDraft("数学", null, "", null, "", "", null, null));
        assertThat(minimalMath.subject()).isEqualTo("数学");
        assertThat(minimalMath.subsubject()).isNull();
        assertThat(minimalMath.chapter()).isEmpty();
        assertThat(minimalMath.topic()).isEmpty();
        assertThat(minimalMath.questionSummary()).isEmpty();
        assertThat(minimalMath.errorReason()).isEmpty();
        assertThat(minimalMath.personalNote()).isEmpty();
        assertThat(minimalMath.masteryLevel()).isEqualTo(MasteryLevel.STILL_WRONG);

        Question minimal408 = service.addQuestion(
                new QuestionDraft("408", null, " ", "", "", " ", " ", null));
        assertThat(minimal408.subject()).isEqualTo("408");
        assertThat(minimal408.subsubject()).isNull();
        assertThat(minimal408.chapter()).isEmpty();
        assertThat(minimal408.questionSummary()).isEmpty();
        assertThat(minimal408.personalNote()).isEmpty();
        assertThat(service.listQuestions(null, null)).hasSize(2);
    }

    private void assertInvalid(QuestionDraft draft, String expectedMessagePart) {
        assertThatThrownBy(() -> service.addQuestion(draft))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining(expectedMessagePart);
    }

    @Test
    void listQuestionsValidatesAndAppliesFilters() {
        service.addQuestion(new QuestionDraft("数学", null, MATH_CHAPTER, "极限", "数学摘要", "原因", "", MasteryLevel.STILL_WRONG));
        service.addQuestion(new QuestionDraft("408", "操作系统", "进程", "死锁", "操作系统摘要", "原因", "", MasteryLevel.STILL_WRONG));
        service.addQuestion(new QuestionDraft("408", "数据结构", "树", "遍历", "数据结构摘要", "原因", "", MasteryLevel.STILL_WRONG));

        assertThat(service.listQuestions(null, null)).extracting(Question::topic).containsExactly("极限", "遍历", "死锁");
        assertThat(service.listQuestions("408", null)).extracting(Question::subject).containsOnly("408");
        assertThat(service.listQuestions(null, "操作系统")).extracting(Question::topic).containsExactly("死锁");
        assertThat(service.listQuestions("408", "数据结构")).extracting(Question::topic).containsExactly("遍历");
        assertThat(service.listQuestions("全部", "全部")).hasSize(3);
        assertThat(service.listQuestions("政治", null)).isEmpty();

        assertThatThrownBy(() -> service.listQuestions("数学二", null)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.listQuestions(null, "软件工程")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.listQuestions("英语", "数据结构")).isInstanceOf(ValidationException.class);
    }

    @Test
    void serviceBuildsScheduledNewQuestionForRepositoryUsingMockito() {
        QuestionRepository mockRepository = mock(QuestionRepository.class);
        Question saved = new Question(
                7L, "408", "操作系统", "进程管理", "死锁", "银行家算法",
                "Need 矩阵算错", "先找 Need <= Work 的进程", MasteryLevel.SKILLED,
                1, EXPECTED_NOW, LocalDate.of(2026, 12, 29)
        );
        when(mockRepository.insert(any(NewQuestion.class))).thenReturn(saved);
        QuestionService mockedService = new QuestionService(mockRepository, CLOCK);

        Question result = mockedService.addQuestion(draft(MasteryLevel.SKILLED));

        assertThat(result).isEqualTo(saved);
        var captor = org.mockito.ArgumentCaptor.forClass(NewQuestion.class);
        verify(mockRepository).insert(captor.capture());
        NewQuestion sent = captor.getValue();
        assertThat(sent.subject()).isEqualTo("408");
        assertThat(sent.subsubject()).isEqualTo("操作系统");
        assertThat(sent.proficiencyStep()).isEqualTo(1);
        assertThat(sent.createdAt()).isEqualTo(EXPECTED_NOW);
        assertThat(sent.nextReviewAt()).isEqualTo(LocalDate.of(2026, 12, 29));
    }
}
