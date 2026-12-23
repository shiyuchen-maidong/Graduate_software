package com.kaoyan11408.ui;

import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionAnswer;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.service.QuestionService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.ByteArrayInputStream;
import java.util.List;

/** 只读详情窗口：查看错题、题目图片和独立保存的答案；答案图片不在错题列表显示。 */
public final class QuestionDetailDialog {
    private static final double MAX_CARD_WIDTH = 840.0;

    private QuestionDetailDialog() {
    }

    public static void show(Window owner, QuestionService service, Question question,
                            List<String> stylesheets) {
        while (true) {
            boolean[] editAnswer = {false};
            QuestionAnswer answer = service.answerFor(question.id());
            List<QuestionImage> questionImages = service.images(question.id());
            Stage stage = buildStage(owner, question, questionImages, answer, stylesheets, editAnswer);
            ChildWindowSupport.showAndWait(stage);
            if (!editAnswer[0]) {
                return;
            }
            // 从详情页直接进入独立的答案编辑弹窗；关闭后重新打开最新详情。
            AnswerEditorDialog.show(owner, service, question.id(), answer, stylesheets);
        }
    }

    private static Stage buildStage(Window owner, Question question,
                                    List<QuestionImage> questionImages, QuestionAnswer answer,
                                    List<String> stylesheets, boolean[] editAnswer) {
        Stage stage = new Stage();
        String chapterText = question.chapter() == null ? "" : question.chapter();
        String topicText = question.topic() == null ? "" : question.topic();
        String windowTitle = chapterText.isBlank() ? topicText
                : topicText.isBlank() ? chapterText : chapterText + " · " + topicText;
        stage.setTitle(windowTitle);

        Label chapterTitle = new Label(chapterText);
        chapterTitle.getStyleClass().add("detail-title");
        chapterTitle.setWrapText(true);
        chapterTitle.setMaxWidth(Double.MAX_VALUE);
        Label topicTitle = new Label(topicText);
        topicTitle.getStyleClass().add("detail-topic");
        topicTitle.setWrapText(true);
        topicTitle.setMaxWidth(Double.MAX_VALUE);
        VBox heading = new VBox(3, chapterTitle, topicTitle);
        HBox.setHgrow(heading, Priority.ALWAYS);
        heading.setMaxWidth(Double.MAX_VALUE);
        Button close = new Button("关闭");
        close.getStyleClass().add("secondary-button");
        close.setOnAction(event -> stage.close());
        HBox header = new HBox(12, heading, close);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("detail-header");
        header.setPadding(new Insets(20, 26, 12, 26));

        VBox content = new VBox(16);
        content.getStyleClass().addAll("detail-root", "detail-content");
        content.setPadding(new Insets(6, 26, 26, 26));
        content.setMaxWidth(MAX_CARD_WIDTH);
        content.setFillWidth(true);

        content.getChildren().add(questionCard(question));
        if (questionImages != null && !questionImages.isEmpty()) {
            content.getChildren().add(imagesCard(stage, "题目图片", questionImages, stylesheets));
        }
        content.getChildren().add(answerCard(stage, answer, stylesheets, editAnswer));

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("detail-scroll");

        BorderPane root = new BorderPane(scroll);
        root.setTop(header);
        root.getStyleClass().add("detail-window");
        Scene scene = new Scene(root, 900, 840);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        stage.setScene(scene);
        stage.setMinWidth(760);
        stage.setMinHeight(520);
        stage.setMaxWidth(1100);
        stage.setMaxHeight(980);
        stage.setOnShown(event -> stage.centerOnScreen());
        return stage;
    }

    private static VBox questionCard(Question question) {
        VBox card = new VBox(12);
        card.getStyleClass().add("detail-card");
        HBox badges = new HBox(8);
        badges.setAlignment(Pos.CENTER_LEFT);
        badges.getChildren().addAll(
                badge(question.subjectLabel(), "subject-badge"),
                badge(question.masteryLevel().label(), masteryClass(question.masteryLevel()))
        );
        Label due = new Label("下次复习  " + question.nextReviewAt());
        due.getStyleClass().add("detail-due");
        badges.getChildren().add(due);

        String summaryText = question.questionSummary() == null ? "" : question.questionSummary();
        Label summary = new Label(summaryText);
        summary.getStyleClass().add("detail-summary");
        summary.setWrapText(true);
        summary.setMaxWidth(MAX_CARD_WIDTH - 52);
        card.getChildren().addAll(badges, summary);
        if (question.errorReason() != null && !question.errorReason().isBlank()) {
            card.getChildren().add(fieldBlock("错误原因", question.errorReason()));
        }
        if (question.personalNote() != null && !question.personalNote().isBlank()) {
            card.getChildren().add(fieldBlock("个人笔记", question.personalNote()));
        }
        return card;
    }

    private static VBox answerCard(Stage stage, QuestionAnswer answer, List<String> stylesheets,
                                   boolean[] editAnswer) {
        VBox card = new VBox(12);
        card.getStyleClass().addAll("detail-card", "detail-answer-card");
        Label title = new Label("答案");
        title.getStyleClass().add("detail-card-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button edit = new Button(answer == null || answer.isEmpty() ? "添加答案" : "编辑答案");
        edit.setId("answerEditButton");
        edit.getStyleClass().add("secondary-button");
        edit.setOnAction(event -> {
            editAnswer[0] = true;
            stage.close();
        });
        HBox header = new HBox(10, title, spacer, edit);
        header.setAlignment(Pos.CENTER_LEFT);
        card.getChildren().add(header);

        if (answer == null || answer.isEmpty()) {
            Label empty = new Label("尚未添加答案");
            empty.getStyleClass().add("detail-empty");
            card.getChildren().add(empty);
            return card;
        }
        if (answer.text() != null && !answer.text().isBlank()) {
            Label text = new Label(answer.text());
            text.getStyleClass().add("detail-answer-text");
            text.setWrapText(true);
            text.setMaxWidth(MAX_CARD_WIDTH - 52);
            card.getChildren().add(text);
        }
        if (answer.images() != null && !answer.images().isEmpty()) {
            Label imageLabel = new Label("答案图片");
            imageLabel.getStyleClass().add("detail-section-label");
            card.getChildren().addAll(imageLabel, gallery(stage, answer.images(), stylesheets));
        }
        return card;
    }

    private static VBox imagesCard(Stage stage, String title, List<QuestionImage> images,
                                   List<String> stylesheets) {
        VBox card = new VBox(12);
        card.getStyleClass().add("detail-card");
        Label heading = new Label(title);
        heading.getStyleClass().add("detail-card-title");
        card.getChildren().addAll(heading, gallery(stage, images, stylesheets));
        return card;
    }

    private static FlowPane gallery(Stage stage, List<QuestionImage> images, List<String> stylesheets) {
        FlowPane gallery = new FlowPane(14, 14);
        gallery.setPrefWrapLength(MAX_CARD_WIDTH - 90);
        for (int i = 0; i < images.size(); i++) {
            QuestionImage stored = images.get(i);
            int initialIndex = i;
            Image fxImage = new Image(new ByteArrayInputStream(stored.data()));
            ImageView preview = new ImageView(fxImage);
            preview.setPreserveRatio(true);
            preview.setSmooth(true);
            preview.setFitWidth(340);
            preview.setFitHeight(250);
            preview.getStyleClass().add("detail-image");
            preview.setCursor(Cursor.HAND);
            Tooltip.install(preview, new Tooltip("放大查看"));
            preview.setOnMouseClicked(event ->
                    ImageViewer.showAll(stage, images, initialIndex, stylesheets));
            gallery.getChildren().add(preview);
        }
        return gallery;
    }

    private static VBox fieldBlock(String label, String value) {
        Label name = new Label(label);
        name.getStyleClass().add("detail-section-label");
        Label text = new Label(value);
        text.getStyleClass().add("detail-value");
        text.setWrapText(true);
        text.setMaxWidth(MAX_CARD_WIDTH - 52);
        return new VBox(5, name, text);
    }

    private static Label badge(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().addAll("badge", styleClass);
        return label;
    }

    private static String masteryClass(MasteryLevel level) {
        return switch (level) {
            case STILL_WRONG -> "mastery-again";
            case BARELY -> "mastery-shaky";
            case SKILLED -> "mastery-skilled";
        };
    }
}
