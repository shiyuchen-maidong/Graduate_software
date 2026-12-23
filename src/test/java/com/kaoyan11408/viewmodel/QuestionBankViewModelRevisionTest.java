package com.kaoyan11408.viewmodel;

import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionDraft;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.QuestionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestionBankViewModelRevisionTest {
    private static final Question ORIGINAL = new Question(
            1L, "408", "操作系统", "进程", "死锁", "原摘要", "原原因", "原笔记",
            MasteryLevel.SKILLED, 1, LocalDateTime.of(2026, 12, 22, 9, 30), LocalDate.of(2026, 12, 29)
    );
    private static final QuestionImage SAVED_IMAGE = new QuestionImage(
            10L, 1L, "old.png", "image/png", new byte[]{9, 8}, 50, 40, 0,
            LocalDateTime.of(2026, 12, 22, 9, 30)
    );
    private static final NewImage NEW_IMAGE =
            new NewImage("new.png", "image/png", new byte[]{1, 2, 3}, 120, 80);

    @Test
    void beginEditLoadsAllFieldsAndImagesAndCancelResetsForm() {
        QuestionService service = mock(QuestionService.class);
        when(service.listQuestions(any(), any())).thenReturn(List.of(ORIGINAL));
        when(service.images(1L)).thenReturn(List.of(SAVED_IMAGE));
        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        vm.beginEdit(ORIGINAL);

        assertThat(vm.isEditing()).isTrue();
        assertThat(vm.editingIdProperty().get()).isEqualTo(1L);
        assertThat(vm.subjectProperty().get()).isEqualTo("408");
        assertThat(vm.subsubjectProperty().get()).isEqualTo("操作系统");
        assertThat(vm.chapterProperty().get()).isEqualTo("进程");
        assertThat(vm.topicProperty().get()).isEqualTo("死锁");
        assertThat(vm.summaryProperty().get()).isEqualTo("原摘要");
        assertThat(vm.reasonProperty().get()).isEqualTo("原原因");
        assertThat(vm.noteProperty().get()).isEqualTo("原笔记");
        assertThat(vm.masteryLevelProperty().get()).isEqualTo(MasteryLevel.SKILLED);
        assertThat(vm.attachments()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(10L);
            assertThat(item.originalName()).isEqualTo("old.png");
            assertThat(item.data()).containsExactly(9, 8);
        });

        vm.cancelEdit();
        assertThat(vm.isEditing()).isFalse();
        assertThat(vm.editingIdProperty().get()).isNull();
        assertThat(vm.subjectProperty().get()).isEqualTo("数学");
        assertThat(vm.subsubjectProperty().get()).isNull();
        assertThat(vm.chapterProperty().get()).isEmpty();
        assertThat(vm.summaryProperty().get()).isEmpty();
        assertThat(vm.masteryLevelProperty().get()).isEqualTo(MasteryLevel.STILL_WRONG);
        assertThat(vm.attachments()).isEmpty();
        assertThat(vm.statusMessageProperty().get()).isEmpty();
    }

    @Test
    void saveInEditModeCallsUpdateWithFinalImagesAndLeavesEditMode() {
        QuestionService service = mock(QuestionService.class);
        AppState state = new AppState();
        when(service.listQuestions(any(), any())).thenReturn(List.of(ORIGINAL), List.of(ORIGINAL));
        when(service.images(1L)).thenReturn(List.of(SAVED_IMAGE));
        Question updated = new Question(
                1L, "408", "操作系统", "进程", "死锁", "改后的摘要", "原原因", "原笔记",
                MasteryLevel.SKILLED, 1, ORIGINAL.createdAt(), ORIGINAL.nextReviewAt()
        );
        when(service.updateQuestion(eq(1L), any(QuestionDraft.class), anyList())).thenReturn(updated);
        QuestionBankViewModel vm = new QuestionBankViewModel(service, state);
        vm.beginEdit(ORIGINAL);
        vm.summaryProperty().set("改后的摘要");
        vm.masteryLevelProperty().set(MasteryLevel.BARELY);
        assertThat(vm.addAttachment(NEW_IMAGE)).isTrue();
        vm.removeAttachment(vm.attachments().getFirst());

        boolean saved = vm.save();

        assertThat(saved).isTrue();
        assertThat(state.revision()).isEqualTo(1);
        assertThat(vm.isEditing()).isFalse();
        assertThat(vm.editingIdProperty().get()).isNull();
        assertThat(vm.chapterProperty().get()).isEmpty();
        assertThat(vm.summaryProperty().get()).isEmpty();
        assertThat(vm.attachments()).isEmpty();
        assertThat(vm.masteryLevelProperty().get()).isEqualTo(MasteryLevel.STILL_WRONG);
        assertThat(vm.statusErrorProperty().get()).isFalse();
        assertThat(vm.statusMessageProperty().get()).isEqualTo("已保存修改");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NewImage>> imagesCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<QuestionDraft> draftCaptor = ArgumentCaptor.forClass(QuestionDraft.class);
        verify(service).updateQuestion(eq(1L), draftCaptor.capture(), imagesCaptor.capture());
        assertThat(draftCaptor.getValue().questionSummary()).isEqualTo("改后的摘要");
        assertThat(draftCaptor.getValue().masteryLevel()).isEqualTo(MasteryLevel.BARELY);
        assertThat(imagesCaptor.getValue()).singleElement().satisfies(image -> {
            assertThat(image.originalName()).isEqualTo("new.png");
            assertThat(image.data()).containsExactly(1, 2, 3);
        });
    }

    @Test
    void addAttachmentEnforcesLimitAndRemovalWorks() {
        QuestionService service = mock(QuestionService.class);
        when(service.listQuestions(any(), any())).thenReturn(List.of());
        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        for (int i = 0; i < QuestionService.MAX_IMAGES; i++) {
            assertThat(vm.addAttachment(NEW_IMAGE)).isTrue();
        }
        assertThat(vm.attachments()).hasSize(QuestionService.MAX_IMAGES);
        assertThat(vm.addAttachment(NEW_IMAGE)).isFalse();
        assertThat(vm.statusErrorProperty().get()).isTrue();
        assertThat(vm.statusMessageProperty().get()).contains("最多");

        ImageAttachment first = vm.attachments().getFirst();
        vm.removeAttachment(first);
        assertThat(vm.attachments()).hasSize(QuestionService.MAX_IMAGES - 1);
    }

    @Test
    void newQuestionWithAttachmentsUsesOverloadedAddMethod() {
        QuestionService service = mock(QuestionService.class);
        AppState state = new AppState();
        Question saved = new Question(
                2L, "数学", null, "高等数学", "极限", "带图新题", "原因", "",
                MasteryLevel.STILL_WRONG, 0, ORIGINAL.createdAt(), LocalDate.of(2026, 12, 23)
        );
        when(service.listQuestions(any(), any())).thenReturn(List.of(), List.of(saved));
        when(service.addQuestion(any(QuestionDraft.class), anyList())).thenReturn(saved);
        QuestionBankViewModel vm = new QuestionBankViewModel(service, state);
        vm.chapterProperty().set("高等数学");
        vm.topicProperty().set("极限");
        vm.summaryProperty().set("带图新题");
        vm.reasonProperty().set("原因");
        vm.addAttachment(NEW_IMAGE);

        assertThat(vm.save()).isTrue();
        verify(service).addQuestion(any(QuestionDraft.class), anyList());
        assertThat(vm.attachments()).isEmpty();
        assertThat(state.revision()).isEqualTo(1);
        assertThat(vm.statusMessageProperty().get()).startsWith("已添加错题，下次复习");
        assertThat(vm.statusMessageProperty().get()).doesNotContain("#");
    }

    @Test
    void refreshListKeepsFirstImagePreviewForEachQuestion() {
        QuestionService service = mock(QuestionService.class);
        when(service.listQuestions(any(), any())).thenReturn(List.of(ORIGINAL));
        when(service.images(1L)).thenReturn(List.of(SAVED_IMAGE));

        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        assertThat(vm.imagePreviews()).containsKey(1L);
        assertThat(vm.imagePreviews().get(1L)).containsExactly(9, 8);
        assertThat(vm.imagesFor(1L)).containsExactly(SAVED_IMAGE);
    }

    @Test
    void deleteQuestionCallsServiceAndPublishesRefresh() {
        QuestionService service = mock(QuestionService.class);
        AppState state = new AppState();
        when(service.listQuestions(any(), any())).thenReturn(List.of(ORIGINAL), List.of());
        when(service.deleteQuestion(1L)).thenReturn(true);
        QuestionBankViewModel vm = new QuestionBankViewModel(service, state);
        assertThat(vm.questions()).containsExactly(ORIGINAL);

        boolean deleted = vm.deleteQuestion(ORIGINAL);

        assertThat(deleted).isTrue();
        assertThat(state.revision()).isEqualTo(1);
        assertThat(vm.questions()).isEmpty();
        assertThat(vm.statusErrorProperty().get()).isFalse();
        assertThat(vm.statusMessageProperty().get()).isEqualTo("已删除错题");
        verify(service).deleteQuestion(1L);
    }

    @Test
    void deleteMissingQuestionReportsError() {
        QuestionService service = mock(QuestionService.class);
        when(service.listQuestions(any(), any())).thenReturn(List.of(ORIGINAL));
        when(service.deleteQuestion(1L)).thenReturn(false);
        QuestionBankViewModel vm = new QuestionBankViewModel(service, new AppState());

        assertThat(vm.deleteQuestion(ORIGINAL)).isFalse();
        assertThat(vm.statusErrorProperty().get()).isTrue();
        assertThat(vm.statusMessageProperty().get()).contains("不存在");
        assertThat(vm.questions()).containsExactly(ORIGINAL);
    }
}
