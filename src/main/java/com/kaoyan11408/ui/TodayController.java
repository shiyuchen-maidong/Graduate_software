package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.ReviewLogDetail;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.ReviewService;
import com.kaoyan11408.service.StudyPlanService;
import com.kaoyan11408.service.StudyLogService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.OverrunStyle;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 今日页：显示日期、今日到期待复习错题和今日已复习数量。 */
public final class TodayController {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA);

    private final ReviewService reviewService;
    private final QuestionService questionService;
    private final AppState appState;
    private final StudyPlanService planService;
    private final StudyLogService studyLogService;
    private final Runnable startReview;
    private final Runnable openHistory;
    private final ObservableList<Question> dueItems = FXCollections.observableArrayList();
    private final ObservableList<ReviewLogDetail> reviewedItems = FXCollections.observableArrayList();
    private ListMode listMode = ListMode.DUE;

    private enum ListMode {
        DUE, REVIEWED
    }

    @FXML
    private BorderPane todayRoot;
    @FXML
    private Label dateLabel;
    @FXML
    private Button startReviewButton;
    @FXML
    private VBox dueCard;
    @FXML
    private VBox reviewedCard;
    @FXML
    private Label listTitleLabel;
    @FXML
    private Label dueCountLabel;
    @FXML
    private Label reviewedCountLabel;
    @FXML
    private ListView<Question> dueList;
    @FXML
    private ListView<ReviewLogDetail> reviewedList;
    @FXML
    private TodayPlanProgressPane todayPlanProgress;
    @FXML
    private Label todayStudySummaryLabel;

    public TodayController(ReviewService reviewService, QuestionService questionService,
                           AppState appState, StudyPlanService planService,
                           StudyLogService studyLogService,
                           Runnable startReview, Runnable openHistory) {
        this.reviewService = reviewService;
        this.questionService = questionService;
        this.appState = appState;
        this.planService = planService;
        this.studyLogService = studyLogService;
        this.startReview = startReview;
        this.openHistory = openHistory;
    }

    @FXML
    private void initialize() {
        dueList.setItems(dueItems);
        dueList.setCellFactory(list -> new DueQuestionCell());
        reviewedList.setItems(reviewedItems);
        reviewedList.setCellFactory(list -> new ReviewLogCell(this::openDetail));
        dueCard.setPickOnBounds(true);
        reviewedCard.setPickOnBounds(true);
        dueCard.setOnMouseClicked(event -> selectMode(ListMode.DUE));
        reviewedCard.setOnMouseClicked(event -> selectMode(ListMode.REVIEWED));
        todayPlanProgress.configure(planService);
        appState.revisionProperty().addListener((obs, oldValue, newValue) -> refresh());
        refresh();
    }

    public void refresh() {
        LocalDate today = reviewService.today();
        todayPlanProgress.refresh();
        dateLabel.setText(today.format(DATE_FORMAT));
        List<Question> due = reviewService.dueQuestions();
        dueItems.setAll(due);
        List<ReviewLogDetail> reviewed = reviewService.reviewDetailsOn(today);
        reviewedItems.setAll(reviewed);
        dueCountLabel.setText(Integer.toString(due.size()));
        reviewedCountLabel.setText(Integer.toString(reviewed.size()));
        startReviewButton.setDisable(due.isEmpty());
        refreshStudySummary();
        applyMode();
    }

    private void refreshStudySummary() {
        todayStudySummaryLabel.setText("今日打卡 " + studyLogService.sessionsToday()
                + " 次 · " + studyLogService.totalMinutesToday() + " 分钟");
    }

    @FXML
    private void handleCheckIn() {
        List<String> styles = todayRoot.getScene() == null
                ? List.of() : List.copyOf(todayRoot.getScene().getStylesheets());
        boolean saved = StudyCheckInDialog.show(
                todayRoot.getScene() == null ? null : todayRoot.getScene().getWindow(),
                studyLogService, styles);
        if (saved) {
            refreshStudySummary();
        }
    }

    private void selectMode(ListMode mode) {
        listMode = mode;
        applyMode();
    }

    private void applyMode() {
        boolean dueMode = listMode == ListMode.DUE;
        dueList.setVisible(dueMode);
        dueList.setManaged(dueMode);
        reviewedList.setVisible(!dueMode);
        reviewedList.setManaged(!dueMode);
        listTitleLabel.setText(dueMode ? "待复习错题" : "已复习错题");
        dueCard.getStyleClass().remove("selected");
        reviewedCard.getStyleClass().remove("selected");
        (dueMode ? dueCard : reviewedCard).getStyleClass().add("selected");
    }

    @FXML
    private void handleHistory() {
        openHistory.run();
    }

    @FXML
    private void handleStartReview() {
        if (!dueItems.isEmpty()) {
            startReview.run();
        }
    }

    private void openDetail(Question question) {
        try {
            javafx.stage.Window owner = todayRoot.getScene() == null ? null : todayRoot.getScene().getWindow();
            List<String> styles = todayRoot.getScene() == null
                    ? List.of() : List.copyOf(todayRoot.getScene().getStylesheets());
            QuestionDetailDialog.show(owner, questionService, question, styles);
        } catch (DataAccessException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
            alert.setTitle("操作失败");
            alert.setHeaderText(null);
            javafx.stage.Window owner = todayRoot.getScene() == null
                    ? null : todayRoot.getScene().getWindow();
            if (owner != null) {
                alert.getDialogPane().getStylesheets().addAll(todayRoot.getScene().getStylesheets());
            }
            ChildWindowSupport.showAndWait(alert);
        }
    }

    private final class DueQuestionCell extends ListCell<Question> {
        private final HBox card = new HBox(12.0);
        private final VBox textBox = new VBox(6.0);
        private final Label title = new Label();
        private final Label meta = new Label();
        private final Label due = new Label();
        private final Label subject = new Label();
        private final Label mastery = new Label();

        private DueQuestionCell() {
            card.getStyleClass().add("question-card");
            card.setAlignment(Pos.CENTER_LEFT);
            title.getStyleClass().add("question-card-title");
            title.setMaxWidth(Double.MAX_VALUE);
            title.setTextOverrun(OverrunStyle.ELLIPSIS);
            meta.getStyleClass().add("question-card-meta");
            meta.setMaxWidth(Double.MAX_VALUE);
            meta.setTextOverrun(OverrunStyle.ELLIPSIS);
            textBox.getChildren().addAll(title, meta);
            HBox.setHgrow(textBox, Priority.ALWAYS);
            textBox.setMaxWidth(Double.MAX_VALUE);
            due.getStyleClass().addAll("badge", "due-pill");
            subject.getStyleClass().addAll("badge", "subject-badge");
            mastery.getStyleClass().add("badge");
            HBox badges = new HBox(8.0, due, subject, mastery);
            badges.setAlignment(Pos.CENTER_RIGHT);
            card.getChildren().addAll(textBox, badges);
            setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !isEmpty() && getItem() != null) {
                    openDetail(getItem());
                }
            });
        }

        @Override
        protected void updateItem(Question item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            title.setText(item.questionSummary() == null ? "" : item.questionSummary());
            List<String> parts = new ArrayList<>();
            if (item.chapter() != null && !item.chapter().isBlank()) {
                parts.add(item.chapter());
            }
            if (item.topic() != null && !item.topic().isBlank()) {
                parts.add(item.topic());
            }
            meta.setText(String.join("  ·  ", parts));
            LocalDate today = reviewService.today();
            due.getStyleClass().removeAll("overdue", "due-today");
            if (item.nextReviewAt().isBefore(today)) {
                due.setText("已逾期 " + ChronoUnit.DAYS.between(item.nextReviewAt(), today) + " 天");
                due.getStyleClass().add("overdue");
            } else {
                due.setText("今天到期");
                due.getStyleClass().add("due-today");
            }
            subject.setText(item.subjectLabel());
            mastery.setText(item.masteryLevel().label());
            mastery.getStyleClass().removeAll("mastery-again", "mastery-shaky", "mastery-skilled");
            mastery.getStyleClass().add(switch (item.masteryLevel()) {
                case STILL_WRONG -> "mastery-again";
                case BARELY -> "mastery-shaky";
                case SKILLED -> "mastery-skilled";
            });
            setGraphic(card);
        }
    }
}
