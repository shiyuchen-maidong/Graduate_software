package com.kaoyan11408.repository;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewQuestion;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.service.StudyConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MathChapterOrderTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);

    @TempDir
    Path tempDir;
    private JdbcQuestionRepository repository;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("chapter-order.db"));
        database.migrate();
        repository = new JdbcQuestionRepository(database);
    }

    private static NewQuestion question(String subject, String chapter, String summary) {
        return new NewQuestion(
                subject, "408".equals(subject) ? "操作系统" : null, chapter, "考点", summary, "原因", "",
                MasteryLevel.STILL_WRONG, 0, NOW, LocalDate.of(2026, 12, 23)
        );
    }

    @Test
    void mathChapterCatalogMatchesTheEighteenLecturesInImageOrder() {
        List<String> chapters = repository.listChapters("数学");
        assertThat(chapters).hasSize(18);
        assertThat(chapters).isEqualTo(StudyConstants.MATH_CHAPTERS);
        assertThat(chapters.getFirst()).isEqualTo("第1讲 函数极限与连续");
        assertThat(chapters.get(8)).isEqualTo("第9讲 一元函数积分学的计算");
        assertThat(chapters.getLast()).isEqualTo("第18讲 多元函数积分学（仅数学一）");
    }

    @Test
    void questionsAreSortedBySubjectThenMathLectureOrderNotById() {
        List<String> chapters = StudyConstants.MATH_CHAPTERS;
        repository.insert(question("数学", chapters.get(8), "第9讲题"));
        repository.insert(question("英语", "阅读", "英语题"));
        Question chapter1 = repository.insert(question("数学", chapters.get(0), "第1讲题"));
        repository.insert(question("408", "进程", "408题"));
        Question chapter5 = repository.insert(question("数学", chapters.get(4), "第5讲题"));
        Question chapter14 = repository.insert(question("数学", chapters.get(13), "第14讲题"));

        List<Question> all = repository.findAll(null, null);

        assertThat(all).extracting(Question::questionSummary)
                .containsExactly("第1讲题", "第5讲题", "第9讲题", "第14讲题", "408题", "英语题");
        assertThat(all.get(0).id()).isEqualTo(chapter1.id());
        assertThat(all.get(1).id()).isEqualTo(chapter5.id());
        assertThat(all.get(3).id()).isEqualTo(chapter14.id());
        assertThat(repository.findAll("数学", null)).extracting(Question::questionSummary)
                .containsExactly("第1讲题", "第5讲题", "第9讲题", "第14讲题");
    }
}
