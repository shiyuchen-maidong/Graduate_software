package com.kaoyan11408.viewmodel;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionDraft;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.ValidationException;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableMap;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** 错题本页面的状态和命令，不依赖任何具体控件。 */
public final class QuestionBankViewModel {
    private static final Logger LOGGER = LoggerFactory.getLogger(QuestionBankViewModel.class);

    private final QuestionService questionService;
    private final AppState appState;

    private final ObjectProperty<Long> editingId = new SimpleObjectProperty<>(null);
    private final StringProperty subject = new SimpleStringProperty(StudyConstants.SUBJECTS.getFirst());
    private final StringProperty subsubject = new SimpleStringProperty(null);
    private final StringProperty chapter = new SimpleStringProperty("");
    private final StringProperty topic = new SimpleStringProperty("");
    private final StringProperty summary = new SimpleStringProperty("");
    private final StringProperty reason = new SimpleStringProperty("");
    private final StringProperty note = new SimpleStringProperty("");
    private final ObjectProperty<MasteryLevel> masteryLevel =
            new SimpleObjectProperty<>(MasteryLevel.STILL_WRONG);
    private final StringProperty subjectFilter = new SimpleStringProperty(StudyConstants.ALL);
    private final StringProperty subsubjectFilter = new SimpleStringProperty(StudyConstants.ALL);
    private final StringProperty masteryFilter = new SimpleStringProperty(StudyConstants.ALL);
    private final StringProperty searchText = new SimpleStringProperty("");
    private final ObservableList<Question> questions = FXCollections.observableArrayList();
    private final ObservableMap<Long, byte[]> imagePreviews = FXCollections.observableHashMap();
    private final ObservableList<ImageAttachment> attachments = FXCollections.observableArrayList();
    private final ObservableList<String> mathChapters =
            FXCollections.unmodifiableObservableList(
                    FXCollections.observableArrayList(StudyConstants.MATH_CHAPTERS));
    private final StringProperty statusMessage = new SimpleStringProperty("");
    private final BooleanProperty statusError = new SimpleBooleanProperty(false);

    public QuestionBankViewModel(QuestionService questionService, AppState appState) {
        this.questionService = questionService;
        this.appState = appState;

        subject.addListener((obs, oldValue, newValue) -> {
            if (!Objects.equals(oldValue, newValue)) {
                chapter.set("");
            }
            if (!StudyConstants.CS408.equals(newValue)) {
                subsubject.set(null);
            }
        });
        subjectFilter.addListener((obs, oldValue, newValue) -> {
            boolean clearsSubsubject = !StudyConstants.ALL.equals(newValue)
                    && !StudyConstants.CS408.equals(newValue)
                    && !StudyConstants.ALL.equals(subsubjectFilter.get());
            if (clearsSubsubject) {
                subsubjectFilter.set(StudyConstants.ALL);
            } else {
                refreshList();
            }
        });
        subsubjectFilter.addListener((obs, oldValue, newValue) -> refreshList());
        masteryFilter.addListener((obs, oldValue, newValue) -> refreshList());
        searchText.addListener((obs, oldValue, newValue) -> refreshList());
        appState.revisionProperty().addListener((obs, oldValue, newValue) -> refreshList());
        refreshList();
    }

    /** 打开“添加错题”弹窗时重置成全新的录入表单。 */
    public void beginAdd() {
        editingId.set(null);
        subject.set(StudyConstants.SUBJECTS.getFirst());
        subsubject.set(null);
        clearEntryFields();
        masteryLevel.set(MasteryLevel.STILL_WRONG);
        statusError.set(false);
        statusMessage.set("");
    }

    /** 把已有错题载入左侧表单，进入编辑模式。 */
    public void beginEdit(Question question) {
        editingId.set(question.id());
        subject.set(question.subject());
        subsubject.set(question.subsubject());
        chapter.set(question.chapter());
        topic.set(question.topic());
        summary.set(question.questionSummary());
        reason.set(question.errorReason());
        note.set(question.personalNote());
        masteryLevel.set(question.masteryLevel());
        attachments.clear();
        try {
            List<QuestionImage> stored = questionService.images(question.id());
            if (stored != null) {
                for (QuestionImage image : stored) {
                    attachments.add(new ImageAttachment(
                            image.id(), image.originalName(), image.mediaType(), image.data(),
                            image.width(), image.height()
                    ));
                }
            }
            statusError.set(false);
            statusMessage.set("");
        } catch (DataAccessException e) {
            statusError.set(true);
            statusMessage.set(e.getMessage());
        }
    }

    public void cancelEdit() {
        editingId.set(null);
        subject.set(StudyConstants.SUBJECTS.getFirst());
        subsubject.set(null);
        clearEntryFields();
        masteryLevel.set(MasteryLevel.STILL_WRONG);
        statusError.set(false);
        statusMessage.set("");
    }

    /** 从数据库删除错题；如果正在编辑同一道题，同时退出编辑模式。 */
    public boolean deleteQuestion(Question question) {
        if (question == null) {
            return false;
        }
        try {
            boolean deleted = questionService.deleteQuestion(question.id());
            if (!deleted) {
                statusError.set(true);
                statusMessage.set("错题不存在或已被删除");
                return false;
            }
            if (Long.valueOf(question.id()).equals(editingId.get())) {
                cancelEdit();
            }
            statusError.set(false);
            statusMessage.set("已删除错题");
            appState.markDataChanged();
            return true;
        } catch (DataAccessException e) {
            statusError.set(true);
            statusMessage.set(e.getMessage());
            return false;
        }
    }

    /** 保存新增或编辑的错题。 */
    public boolean save() {
        Long currentEditingId = editingId.get();
        boolean wasEditing = currentEditingId != null;
        try {
            QuestionDraft draft = new QuestionDraft(
                    subject.get(), subsubject.get(), chapter.get(), topic.get(),
                    summary.get(), reason.get(), note.get(), masteryLevel.get()
            );
            Question saved;
            if (wasEditing) {
                saved = questionService.updateQuestion(currentEditingId, draft, newImages());
            } else if (attachments.isEmpty()) {
                saved = questionService.addQuestion(draft);
            } else {
                saved = questionService.addQuestion(draft, newImages());
            }
            editingId.set(null);
            clearEntryFields();
            if (wasEditing) {
                masteryLevel.set(MasteryLevel.STILL_WRONG);
            }
            statusError.set(false);
            statusMessage.set(wasEditing
                    ? "已保存修改"
                    : "已添加错题，下次复习 "
                    + saved.nextReviewAt() + "（" + QuestionService.intervalDays(saved) + " 天后）");
            appState.markDataChanged();
            return true;
        } catch (ValidationException | DataAccessException e) {
            statusError.set(true);
            statusMessage.set(e.getMessage());
            return false;
        }
    }

    /** 把一张新图片加入当前表单，保存前不会写入数据库。 */
    public boolean addAttachment(NewImage image) {
        if (image == null) {
            return false;
        }
        if (attachments.size() >= QuestionService.MAX_IMAGES) {
            showValidationError("每道题最多添加 " + QuestionService.MAX_IMAGES + " 张图片");
            return false;
        }
        if (image.data() == null || image.data().length == 0) {
            showValidationError("图片内容不能为空");
            return false;
        }
        if (image.data().length > QuestionService.MAX_IMAGE_BYTES) {
            showValidationError("单张图片不能超过 8MB");
            return false;
        }
        attachments.add(new ImageAttachment(
                null, image.originalName(), image.mediaType(), image.data(), image.width(), image.height()
        ));
        statusError.set(false);
        statusMessage.set("");
        return true;
    }

    public void removeAttachment(ImageAttachment attachment) {
        attachments.remove(attachment);
    }

    private List<NewImage> newImages() {
        List<NewImage> result = new ArrayList<>();
        for (ImageAttachment attachment : attachments) {
            result.add(attachment.asNewImage());
        }
        return result;
    }

    /** 表单验证器拦截时显示的提示。 */
    public void showValidationError(String message) {
        statusError.set(true);
        statusMessage.set(message);
    }

    public void refreshList() {
        try {
            String subjectValue = filterValue(subjectFilter.get());
            String subsubjectValue = filterValue(subsubjectFilter.get());
            List<Question> all = questionService.listQuestions(subjectValue, subsubjectValue);
            String mastery = masteryFilter.get();
            String keyword = searchText.get() == null
                    ? "" : searchText.get().strip().toLowerCase(Locale.ROOT);
            List<Question> visible = new ArrayList<>();
            for (Question question : all) {
                if (!StudyConstants.ALL.equals(mastery)
                        && !question.masteryLevel().label().equals(mastery)) {
                    continue;
                }
                if (!keyword.isEmpty() && !matchesKeyword(question, keyword)) {
                    continue;
                }
                visible.add(question);
            }
            questions.setAll(visible);
            imagePreviews.clear();
            for (Question question : questions) {
                List<QuestionImage> images = questionService.images(question.id());
                if (images != null && !images.isEmpty()) {
                    imagePreviews.put(question.id(), images.getFirst().data());
                }
            }
        } catch (ValidationException | DataAccessException e) {
            LOGGER.warn("刷新错题列表失败", e);
            statusError.set(true);
            statusMessage.set(e.getMessage());
        }
    }

    private static boolean matchesKeyword(Question question, String keyword) {
        String haystack = String.join("\n",
                question.subject(), question.subsubject() == null ? "" : question.subsubject(),
                question.chapter(), question.topic(), question.questionSummary(),
                question.errorReason(), question.personalNote()
        ).toLowerCase(Locale.ROOT);
        return haystack.contains(keyword);
    }

    private static String filterValue(String value) {
        return value == null || StudyConstants.ALL.equals(value) ? null : value;
    }

    private void clearEntryFields() {
        chapter.set("");
        topic.set("");
        summary.set("");
        reason.set("");
        note.set("");
        attachments.clear();
    }

    public ObjectProperty<Long> editingIdProperty() {
        return editingId;
    }

    public boolean isEditing() {
        return editingId.get() != null;
    }

    public StringProperty subjectProperty() {
        return subject;
    }

    public StringProperty subsubjectProperty() {
        return subsubject;
    }

    public StringProperty chapterProperty() {
        return chapter;
    }

    public StringProperty topicProperty() {
        return topic;
    }

    public StringProperty summaryProperty() {
        return summary;
    }

    public StringProperty reasonProperty() {
        return reason;
    }

    public StringProperty noteProperty() {
        return note;
    }

    public ObjectProperty<MasteryLevel> masteryLevelProperty() {
        return masteryLevel;
    }

    public StringProperty subjectFilterProperty() {
        return subjectFilter;
    }

    public StringProperty subsubjectFilterProperty() {
        return subsubjectFilter;
    }

    public StringProperty masteryFilterProperty() {
        return masteryFilter;
    }

    public StringProperty searchTextProperty() {
        return searchText;
    }

    public ObservableList<Question> questions() {
        return questions;
    }

    public ObservableMap<Long, byte[]> imagePreviews() {
        return imagePreviews;
    }

    public AppState appState() {
        return appState;
    }

    public List<QuestionImage> imagesFor(long questionId) {
        List<QuestionImage> images = questionService.images(questionId);
        return images == null ? List.of() : images;
    }

    public ObservableList<ImageAttachment> attachments() {
        return attachments;
    }

    public ObservableList<String> mathChapters() {
        return mathChapters;
    }

    public StringProperty statusMessageProperty() {
        return statusMessage;
    }

    public BooleanProperty statusErrorProperty() {
        return statusError;
    }
}
