package com.kaoyan11408.viewmodel;

import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionDraft;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.ValidationException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestionBankViewModelTest {
    private static final Question SAVED = new Question(
            1L, "408", "操作系统", "进程管理", "死锁", "银行家算法求安全序列",
            "Need 矩阵算错", "先找 Need <= Work 的进程", MasteryLevel.BARELY,
            0, LocalDateTime.of(2026, 12, 22, 9, 30), LocalDate.of(2026, 12, 25)
    );

    @Test
    void saveBuildsDraftClearsEntryFieldsAndPublishesDataChanged() {
        QuestionService service = mock(QuestionService.class);
        AppState state = new AppState();
        when(service.listQuestions(any(), any())).thenReturn(List.of(), List.of(SAVED));
        when(service.addQuestion(any(QuestionDraft.class))).thenReturn(SAVED);
        QuestionBankViewModel vm = new QuestionBankViewModel(service, state);
        fillForm(vm);

        boolean saved = vm.save();

        assertThat(saved).isTrue();
        assertThat(state.revision()).isEqualTo(1);
        assertThat(vm.questions()).containsExactly(SAVED);
        assertThat(vm.statusErrorProperty().get()).isFalse();
        assertThat(vm.statusMessageProperty().get())
                .startsWith("已添加错题").contains("2026-12-25").contains("3 天后")
                .doesNotContain("#");
        assertThat(vm.chapterProperty().get()).isEmpty();
        assertThat(vm.topicProperty().get()).isEmpty();
        assertThat(vm.summaryProperty().get()).isEmpty();
        assertThat(vm.reasonProperty().get()).isEmpty();
        assertThat(vm.noteProperty().get()).isEmpty();
        assertThat(vm.subjectProperty().get()).isEqualTo("408");
        assertThat(vm.subsubjectProperty().get()).isEqualTo("操作系统");
        assertThat(vm.masteryLevelProperty().get()).isEqualTo(MasteryLevel.BARELY);

        ArgumentCaptor<QuestionDraft> captor = ArgumentCaptor.forClass(QuestionDraft.class);
        verify(service).addQuestion(captor.capture());
        QuestionDraft draft = captor.getValue();
        assertThat(draft.subject()).isEqualTo("408");
        assertThat(draft.subsubject()).isEqualTo("操作系统");
        assertThat(draft.chapter()).isEqualTo("进程管理");
        assertThat(draft.topic()).isEqualTo("死锁");
        assertThat(draft.questionSummary()).isEqualTo("银行家算法求安全序列");
        assertThat(draft.errorReason()).isEqualTo("Need 矩阵算错");
        assertThat(draft.personalNote()).isEqualTo("先找 Need <= Work 的进程");
        assertThat(draft.masteryLevel()).isEqualTo(MasteryLevel.BARELY);
    }

    @Test
    void validationFailureFromServiceSetsErrorWithoutChangingRevision() {
        QuestionService service = mock(QuestionService.class);
        AppState state = new AppState();
        when(service.listQuestions(any(), any())).thenReturn(List.of());
        when(service.addQuestion(any(QuestionDraft.class)))
                .thenThrow(new ValidationException("考点不能为空"));
        QuestionBankViewModel vm = new QuestionBankViewModel(service, state);

        boolean saved = vm.save();

        assertThat(saved).isFalse();
        assertThat(state.revision()).isZero();
        assertThat(vm.statusErrorProperty().get()).isTrue();
        assertThat(vm.statusMessageProperty().get()).isEqualTo("考点不能为空");
        assertThat(vm.questions()).isEmpty();
    }

    @Test
    void changingSubjectAwayFrom408ClearsSubsubject() {
        QuestionService service = mock(QuestionService.class);
        when(service.listQuestions(any(), any())).thenReturn(List.of());
        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        vm.subjectProperty().set("408");
        vm.subsubjectProperty().set("操作系统");
        assertThat(vm.subsubjectProperty().get()).isEqualTo("操作系统");

        vm.subjectProperty().set("数学");

        assertThat(vm.subsubjectProperty().get()).isNull();
    }

    @Test
    void filterChangesReloadAndNon408SubjectResetsSubsubjectFilter() {
        QuestionService service = mock(QuestionService.class);
        when(service.listQuestions(any(), any())).thenReturn(List.of());
        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        vm.subjectFilterProperty().set("408");
        vm.subsubjectFilterProperty().set("操作系统");
        vm.subjectFilterProperty().set("数学");

        assertThat(vm.subsubjectFilterProperty().get()).isEqualTo(StudyConstants.ALL);
        verify(service, atLeastOnce()).listQuestions("数学", null);
        verify(service, atLeastOnce()).listQuestions("408", "操作系统");
        verify(service, atLeastOnce()).listQuestions(null, null);
    }

    @Test
    void externalDataRevisionRefreshesQuestions() {
        QuestionService service = mock(QuestionService.class);
        AppState state = new AppState();
        when(service.listQuestions(any(), any())).thenReturn(List.of(), List.of(SAVED));
        QuestionBankViewModel vm = new QuestionBankViewModel(service, state);
        assertThat(vm.questions()).isEmpty();

        state.markDataChanged();

        assertThat(vm.questions()).containsExactly(SAVED);
    }

    @Test
    void controllerValidationErrorCanBeShownInStatus() {
        QuestionService service = mock(QuestionService.class);
        when(service.listQuestions(any(), any())).thenReturn(List.of());
        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        vm.showValidationError("请先修正表单中标红的字段。");

        assertThat(vm.statusErrorProperty().get()).isTrue();
        assertThat(vm.statusMessageProperty().get()).contains("请先修正");
    }

    private static void fillForm(QuestionBankViewModel vm) {
        vm.subjectProperty().set("408");
        vm.subsubjectProperty().set("操作系统");
        vm.chapterProperty().set("进程管理");
        vm.topicProperty().set("死锁");
        vm.summaryProperty().set("银行家算法求安全序列");
        vm.reasonProperty().set("Need 矩阵算错");
        vm.noteProperty().set("先找 Need <= Work 的进程");
        vm.masteryLevelProperty().set(MasteryLevel.BARELY);
    }
}
