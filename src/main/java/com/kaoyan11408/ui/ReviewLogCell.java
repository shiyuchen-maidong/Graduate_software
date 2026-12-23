package com.kaoyan11408.ui;

import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.ReviewLogDetail;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** 一条复习记录的卡片；点击即可查看该题的完整内容。 */
final class ReviewLogCell extends ListCell<ReviewLogDetail> {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final Consumer<Question> openQuestion;
    private final VBox card = new VBox(6.0);
    private final Label title = new Label();
    private final Label meta = new Label();
    private final Label outcome = new Label();
    private final Label correctness = new Label();
    private final Label result = new Label();

    ReviewLogCell(Consumer<Question> openQuestion) {
        this.openQuestion = openQuestion;
        card.getStyleClass().add("history-entry");
        card.setCursor(Cursor.HAND);
        title.getStyleClass().addAll("question-card-title", "history-entry-title");
        title.setWrapText(true);
        meta.getStyleClass().add("question-card-meta");
        meta.setWrapText(true);
        outcome.getStyleClass().add("question-card-meta");
        outcome.setWrapText(true);
        correctness.getStyleClass().add("correctness-badge");
        result.getStyleClass().add("badge");
        VBox text = new VBox(5.0, title, meta, outcome);
        HBox.setHgrow(text, Priority.ALWAYS);
        text.setMaxWidth(Double.MAX_VALUE);
        HBox badges = new HBox(6.0, correctness, result);
        badges.setAlignment(Pos.TOP_RIGHT);
        badges.setMinWidth(HBox.USE_PREF_SIZE);
        HBox top = new HBox(10.0, text, badges);
        top.setAlignment(Pos.TOP_LEFT);
        card.getChildren().add(top);
        card.setOnMouseClicked(event -> {
            if (getItem() != null) {
                openQuestion.accept(getItem().question());
            }
        });
    }

    @Override
    protected void updateItem(ReviewLogDetail item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
            setGraphic(null);
            return;
        }
        Question question = item.question();
        title.setText(question.questionSummary() == null ? "" : question.questionSummary());
        List<String> metaParts = new ArrayList<>();
        if (question.subject() != null && !question.subject().isBlank()) {
            metaParts.add(question.subjectLabel());
        }
        if (question.chapter() != null && !question.chapter().isBlank()) {
            metaParts.add(question.chapter());
        }
        if (question.topic() != null && !question.topic().isBlank()) {
            metaParts.add(question.topic());
        }
        LocalDateTime at = item.reviewedAt();
        metaParts.add(at.toLocalTime().format(TIME));
        meta.setText(String.join("  ·  ", metaParts));
        outcome.setText("间隔 " + item.intervalDays() + " 天  ·  下次复习 " + item.nextReviewAt());
        correctness.getStyleClass().removeAll("correct", "wrong", "unrecorded");
        Boolean isCorrect = item.isCorrect();
        if (isCorrect == null) {
            correctness.setText("未记录");
            correctness.getStyleClass().add("unrecorded");
        } else if (isCorrect) {
            correctness.setText("答对");
            correctness.getStyleClass().add("correct");
        } else {
            correctness.setText("答错");
            correctness.getStyleClass().add("wrong");
        }
        result.setText(item.result().label());
        result.getStyleClass().removeAll("mastery-again", "mastery-shaky", "mastery-skilled");
        result.getStyleClass().add(switch (item.result()) {
            case STILL_WRONG -> "mastery-again";
            case BARELY -> "mastery-shaky";
            case SKILLED -> "mastery-skilled";
        });
        setGraphic(card);
    }
}
