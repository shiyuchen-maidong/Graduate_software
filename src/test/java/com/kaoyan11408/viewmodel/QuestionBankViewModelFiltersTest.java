package com.kaoyan11408.viewmodel;

import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.QuestionService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QuestionBankViewModelFiltersTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);

    private static Question question(long id, String subject, String chapter, String topic,
                                     String summary, MasteryLevel level) {
        return new Question(id, subject, "408".equals(subject) ? "操作系统" : null,
                chapter, topic, summary, "原因", "笔记", level, 0, NOW, LocalDate.of(2026, 12, 23));
    }

    @Test
    void masteryFilterAndKeywordSearchApplyToCurrentList() {
        QuestionService service = mock(QuestionService.class);
        Question math1 = question(1, "数学", "第1讲 函数极限与连续", "极限", "函数极限题", MasteryLevel.STILL_WRONG);
        Question cs = question(2, "408", "进程", "Deadlock", "Banker DEADLOCK question", MasteryLevel.BARELY);
        Question math2 = question(3, "数学", "第2讲 数列极限", "数列", "数列收敛题", MasteryLevel.SKILLED);
        when(service.listQuestions(any(), any())).thenReturn(List.of(math1, cs, math2));

        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());
        assertThat(vm.questions()).containsExactly(math1, cs, math2);

        vm.masteryFilterProperty().set("熟练");
        assertThat(vm.questions()).containsExactly(math2);

        vm.masteryFilterProperty().set("全部");
        vm.searchTextProperty().set("deadlock");
        assertThat(vm.questions()).containsExactly(cs);

        vm.searchTextProperty().set("不存在关键词");
        assertThat(vm.questions()).isEmpty();

        vm.searchTextProperty().set("  ");
        assertThat(vm.questions()).containsExactly(math1, cs, math2);
    }

    @Test
    void searchAlsoMatchesErrorReasonAndPersonalNote() {
        QuestionService service = mock(QuestionService.class);
        Question item = new Question(1, "数学", null, "第1讲 函数极限与连续", "极限",
                "摘要", "计算粗心", "记得先化简", MasteryLevel.STILL_WRONG,
                0, NOW, LocalDate.of(2026, 12, 23));
        when(service.listQuestions(any(), any())).thenReturn(List.of(item));
        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        vm.searchTextProperty().set("粗心");
        assertThat(vm.questions()).containsExactly(item);
        vm.searchTextProperty().set("化简");
        assertThat(vm.questions()).containsExactly(item);
    }
}
