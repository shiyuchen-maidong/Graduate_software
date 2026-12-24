package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionAnswer;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.ReviewService;
import com.kaoyan11408.service.StudyPlanService;
import com.kaoyan11408.service.ValidationException;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import java.io.ByteArrayInputStream;
import java.util.List;

/** 复习页：先看题、再揭示答案，选择仍不会/勉强掌握/熟练后写回排期和复习日志。 */
public final class ReviewController {
    private final ReviewService reviewService;
    private final QuestionService questionService;
    private final AppState appState;
    private final StudyPlanService planService;
    private final Runnable backToToday;
    private final ObservableList<Question> queue = FXCollections.observableArrayList();

    private Question current;
    private QuestionAnswer currentAnswer;
    private boolean answerShown;
    private int sessionTotal;
    private int sessionReviewed;

    @FXML
    private BorderPane reviewRoot;
    @FXML
    private Label progressLabel;
    @FXML
    private ScrollPane contentScroll;
    @FXML
    private VBox reviewContent;
    @FXML
    private Label subjectBadge;
    @FXML
    private Label masteryBadge;
    @FXML
    private Label dueLabel;
    @FXML
    private Label chapterLabel;
    @FXML
    private Label topicLabel;
    @FXML
    private Label summaryLabel;
    @FXML
    private FlowPane questionImagesPane;
    @FXML
    private VBox answerCard;
    @FXML
    private Button revealAnswerButton;
    @FXML
    private VBox answerContent;
    @FXML
    private Label answerTextLabel;
    @FXML
    private FlowPane answerImagesPane;
    @FXML
    private Button againButton;
    @FXML
    private Button barelyButton;
    @FXML
    private Button skilledButton;
    @FXML
    private ToggleButton correctToggle;
    @FXML
    private ToggleButton wrongToggle;
    @FXML
    private VBox finishedPane;
    @FXML
    private Label finishedTitle;
    @FXML
    private Label finishedText;
    @FXML
    private TodayPlanProgressPane reviewPlanProgress;

    public ReviewController(ReviewService reviewService, QuestionService questionService,
                            AppState appState, StudyPlanService planService,
                            Runnable backToToday) {
        this.reviewService = reviewService;
        this.questionService = questionService;
        this.appState = appState;
        this.planService = planService;
        this.backToToday = backToToday;
    }

    @FXML
    private void initialize() {
        subjectBadge.getStyleClass().add("subject-badge");
        answerCard.getStyleClass().add("review-answer-card");
        againButton.getStyleClass().add("rating-again");
        barelyButton.getStyleClass().add("rating-barely");
        skilledButton.getStyleClass().add("rating-skilled");
        ToggleGroup correctnessGroup = new ToggleGroup();
        correctToggle.getStyleClass().add("correct");
        wrongToggle.getStyleClass().add("wrong");
        correctToggle.setToggleGroup(correctnessGroup);
        wrongToggle.setToggleGroup(correctnessGroup);
        correctnessGroup.selectedToggleProperty().addListener(
                (obs, oldValue, newValue) -> updateRatingAvailability());
        reviewPlanProgress.configure(planService);
        updateRatingAvailability();
    }

    public void refresh() {
        reviewPlanProgress.refresh();
        queue.setAll(reviewService.dueQuestions());
        sessionTotal = queue.size();
        sessionReviewed = 0;
        answerShown = false;
        showCurrent();
    }

    private void showCurrent() {
        if (queue.isEmpty()) {
            showFinished();
            return;
        }
        current = queue.getFirst();
        progressLabel.setText("第 " + (sessionReviewed + 1) + " / " + sessionTotal + " 题");
        contentScroll.setVisible(true);
        contentScroll.setManaged(true);
        reviewContent.setVisible(true);
        reviewContent.setManaged(true);
        finishedPane.setVisible(false);
        finishedPane.setManaged(false);
        answerShown = false;
        correctToggle.setSelected(false);
        wrongToggle.setSelected(false);
        answerContent.setVisible(false);
        answerContent.setManaged(false);
        revealAnswerButton.setText("显示答案");

        subjectBadge.setText(current.subjectLabel());
        masteryBadge.setText(current.masteryLevel().label());
        masteryBadge.getStyleClass().removeAll("mastery-again", "mastery-shaky", "mastery-skilled");
        masteryBadge.getStyleClass().add(switch (current.masteryLevel()) {
            case STILL_WRONG -> "mastery-again";
            case BARELY -> "mastery-shaky";
            case SKILLED -> "mastery-skilled";
        });
        setDueLabel();
        showOrHide(chapterLabel, current.chapter());
        showOrHide(topicLabel, current.topic());
        showOrHide(summaryLabel, current.questionSummary());
        fillGallery(questionImagesPane, questionService.images(current.id()));

        currentAnswer = questionService.answerFor(current.id());
        boolean hasAnswer = currentAnswer != null && !currentAnswer.isEmpty();
        revealAnswerButton.setDisable(!hasAnswer);
        if (!hasAnswer) {
            revealAnswerButton.setText("暂无答案");
            answerTextLabel.setText("");
            answerTextLabel.setVisible(false);
            answerTextLabel.setManaged(false);
            answerImagesPane.getChildren().clear();
            answerImagesPane.setVisible(false);
            answerImagesPane.setManaged(false);
        } else {
            answerTextLabel.setText(currentAnswer.text() == null ? "" : currentAnswer.text());
            showOrHide(answerTextLabel, answerTextLabel.getText());
            fillGallery(answerImagesPane, currentAnswer.images());
        }

        againButton.setText("仍不会 · 1 天后");
        barelyButton.setText("勉强掌握 · 3 天后");
        skilledButton.setText("熟练 · "
                + reviewService.scheduleFor(current, MasteryLevel.SKILLED).intervalDays() + " 天后");
        contentScroll.setVvalue(0);
        updateRatingAvailability();
    }

    private void showFinished() {
        current = null;
        currentAnswer = null;
        progressLabel.setText("");
        updateRatingAvailability();
        contentScroll.setVisible(false);
        contentScroll.setManaged(false);
        finishedPane.setVisible(true);
        finishedPane.setManaged(true);
        int reviewedToday = reviewService.reviewedTodayCount();
        if (sessionReviewed > 0) {
            finishedTitle.setText("今天的复习完成了");
            finishedText.setText("本次已复习 " + sessionReviewed + " 道错题");
        } else if (reviewedToday > 0) {
            finishedTitle.setText("今天的复习完成了");
            finishedText.setText("今天已复习 " + reviewedToday + " 道错题");
        } else {
            finishedTitle.setText("今天没有需要复习的错题");
            finishedText.setText("有到期错题时会出现在这里。");
        }
    }

    private void setDueLabel() {
        dueLabel.getStyleClass().removeAll("overdue", "due-today");
        if (current.nextReviewAt().isBefore(reviewService.today())) {
            dueLabel.setText("已逾期 " + java.time.temporal.ChronoUnit.DAYS.between(
                    current.nextReviewAt(), reviewService.today()) + " 天");
            dueLabel.getStyleClass().add("overdue");
        } else {
            dueLabel.setText("今天到期");
            dueLabel.getStyleClass().add("due-today");
        }
    }

    private static void showOrHide(Label label, String value) {
        boolean show = value != null && !value.isBlank();
        label.setText(show ? value : "");
        label.setVisible(show);
        label.setManaged(show);
    }

    private void fillGallery(FlowPane pane, List<QuestionImage> images) {
        pane.getChildren().clear();
        boolean hasImages = images != null && !images.isEmpty();
        pane.setVisible(hasImages);
        pane.setManaged(hasImages);
        if (!hasImages) {
            return;
        }
        for (int i = 0; i < images.size(); i++) {
            QuestionImage stored = images.get(i);
            int initialIndex = i;
            ImageView preview = new ImageView(new Image(new ByteArrayInputStream(stored.data())));
            preview.setFitWidth(320.0);
            preview.setFitHeight(230.0);
            preview.setPreserveRatio(true);
            preview.setSmooth(true);
            preview.getStyleClass().add("detail-image");
            preview.setCursor(Cursor.HAND);
            Tooltip.install(preview, new Tooltip("放大查看"));
            preview.setOnMouseClicked(event -> {
                List<String> styles = reviewRoot.getScene() == null
                        ? List.of() : List.copyOf(reviewRoot.getScene().getStylesheets());
                ImageViewer.showAll(reviewRoot.getScene().getWindow(), images, initialIndex, styles);
            });
            pane.getChildren().add(preview);
        }
    }

    @FXML
    private void handleRevealAnswer() {
        if (current == null || currentAnswer == null || currentAnswer.isEmpty()) {
            return;
        }
        answerShown = !answerShown;
        answerContent.setVisible(answerShown);
        answerContent.setManaged(answerShown);
        revealAnswerButton.setText(answerShown ? "隐藏答案" : "显示答案");
    }

    @FXML
    private void handleAgain() {
        submit(MasteryLevel.STILL_WRONG);
    }

    @FXML
    private void handleBarely() {
        submit(MasteryLevel.BARELY);
    }

    @FXML
    private void handleSkilled() {
        submit(MasteryLevel.SKILLED);
    }

    private void submit(MasteryLevel result) {
        if (current == null) {
            return;
        }
        Boolean isCorrect = correctToggle.isSelected() ? Boolean.TRUE
                : wrongToggle.isSelected() ? Boolean.FALSE : null;
        if (isCorrect == null) {
            updateRatingAvailability();
            return;
        }
        try {
            reviewService.review(current.id(), result, isCorrect);
            sessionReviewed++;
            queue.removeFirst();
            appState.markDataChanged();
            answerShown = false;
            showCurrent();
        } catch (ValidationException | DataAccessException e) {
            showError(e.getMessage());
            refresh();
        }
    }

    private void updateRatingAvailability() {
        boolean canRate = current != null
                && (correctToggle.isSelected() || wrongToggle.isSelected());
        againButton.setDisable(!canRate);
        barelyButton.setDisable(!canRate);
        skilledButton.setDisable(!canRate);
    }

    @FXML
    private void handleBackToToday() {
        backToToday.run();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR,
                message == null || message.isBlank() ? "复习保存失败" : message);
        alert.setTitle("复习失败");
        alert.setHeaderText(null);
        javafx.stage.Window owner = reviewRoot.getScene() == null
                ? null : reviewRoot.getScene().getWindow();
        if (owner != null) {
            alert.getDialogPane().getStylesheets().addAll(reviewRoot.getScene().getStylesheets());
        }
        ChildWindowSupport.showAndWait(alert);
    }
}
