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

class Cs408ChapterOrderTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);

    @TempDir
    Path tempDir;
    private JdbcQuestionRepository repository;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("cs408-chapter-order.db"));
        database.migrate();
        repository = new JdbcQuestionRepository(database);
    }

    private static NewQuestion question(String subsubject, String chapter, String summary) {
        return new NewQuestion(
                "408", subsubject, chapter, "考点", summary, "原因", "",
                MasteryLevel.STILL_WRONG, 0, NOW, LocalDate.of(2026, 12, 23)
        );
    }

    @Test
    void cs408CatalogMatchesTheProvidedOutlineForEachSubsubject() {
        int total = 0;
        for (String subsubject : StudyConstants.CS408_SUBSUBJECTS) {
            List<String> expected = StudyConstants.CS408_CHAPTERS.get(subsubject);
            assertThat(repository.listChapters("408", subsubject))
                    .as(subsubject)
                    .containsExactlyElementsOf(expected);
            total += expected.size();
        }
        assertThat(total).isEqualTo(26);
        assertThat(repository.listChapters("408", "操作系统")).containsExactly(
                "操作系统概述", "进程与线程", "内存管理", "文件管理", "I/O 管理");
        assertThat(repository.listChapters("408", "计算机网络").getLast()).isEqualTo("应用层");
        assertThat(repository.listChapters("数学")).hasSize(18);
    }

    @Test
    void cs408QuestionsSortBySubsubjectThenChapterThenEntryOrder() {
        repository.insert(question("计算机网络", "应用层", "网络应用层"));
        repository.insert(question("操作系统", "操作系统概述", "操作系统概述题"));
        repository.insert(question("数据结构", "线性表", "数据结构线性表"));
        repository.insert(question("计算机组成原理", "存储器", "计组存储器"));
        repository.insert(question("数据结构", "绪论", "数据结构绪论"));
        repository.insert(question("操作系统", "I/O 管理", "操作系统IO"));
        repository.insert(question("数据结构", "旧章节", "数据结构未知章节"));
        repository.insert(question(null, "", "无子科目题"));

        List<Question> sorted = repository.findAll("408", null);

        assertThat(sorted).extracting(Question::questionSummary).containsExactly(
                "数据结构绪论",
                "数据结构线性表",
                "数据结构未知章节",
                "计组存储器",
                "操作系统概述题",
                "操作系统IO",
                "网络应用层",
                "无子科目题"
        );
        assertThat(repository.findAll("408", "操作系统"))
                .extracting(Question::questionSummary)
                .containsExactly("操作系统概述题", "操作系统IO");
    }
}
