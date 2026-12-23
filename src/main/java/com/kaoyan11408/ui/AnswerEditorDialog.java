package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.QuestionAnswer;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.ValidationException;
import com.kaoyan11408.util.ImageSupport;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 单独的答案编辑弹窗：文字和图片均可，答案图片只保存在答案表中。 */
public final class AnswerEditorDialog {
    private AnswerEditorDialog() {
    }

    public static boolean show(Window owner, QuestionService service, long questionId,
                               QuestionAnswer existing, List<String> stylesheets) {
        Stage stage = new Stage();
        stage.setTitle(existing != null && !existing.isEmpty() ? "编辑答案" : "添加答案");

        ObservableList<ImageAttachment> attachments = FXCollections.observableArrayList();
        if (existing != null && existing.images() != null) {
            for (QuestionImage image : existing.images()) {
                attachments.add(new ImageAttachment(
                        image.id(), image.originalName(), image.mediaType(), image.data(),
                        image.width(), image.height()
                ));
            }
        }
        boolean[] saved = {false};
        Label status = new Label();
        status.setId("answerStatusLabel");
        status.getStyleClass().add("status-label");
        status.setWrapText(true);
        Runnable clearStatus = () -> {
            status.setText("");
            status.getStyleClass().removeAll("status-error", "status-ok");
        };
        java.util.function.BiConsumer<String, Boolean> showStatus = (message, error) -> {
            status.setText(message);
            status.getStyleClass().removeAll("status-error", "status-ok");
            status.getStyleClass().add(error ? "status-error" : "status-ok");
        };

        Label answerLabel = new Label("答案内容");
        answerLabel.getStyleClass().add("field-label");
        TextArea answerArea = new TextArea(existing == null ? "" : existing.text());
        answerArea.setId("answerArea");
        answerArea.setPrefRowCount(8);
        answerArea.setWrapText(true);
        FlowPane attachmentsPane = new FlowPane(8, 8);
        attachmentsPane.setId("answerAttachmentsPane");
        Runnable rebuild = () -> {
            attachmentsPane.getChildren().clear();
            for (ImageAttachment attachment : attachments) {
                Image image = new Image(new ByteArrayInputStream(attachment.data()));
                ImageView preview = new ImageView(image);
                preview.setFitWidth(96.0);
                preview.setFitHeight(66.0);
                preview.setPreserveRatio(true);
                preview.setSmooth(true);
                Button remove = new Button("×");
                remove.getStyleClass().add("attachment-remove");
                remove.setFocusTraversable(false);
                remove.setOnAction(event -> {
                    attachments.remove(attachment);
                });
                StackPane tile = new StackPane(preview, remove);
                StackPane.setAlignment(remove, Pos.TOP_RIGHT);
                tile.getStyleClass().add("attachment-tile");
                tile.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
                attachmentsPane.getChildren().add(tile);
            }
            attachmentsPane.setVisible(!attachments.isEmpty());
            attachmentsPane.setManaged(!attachments.isEmpty());
        };
        attachments.addListener((javafx.collections.ListChangeListener<ImageAttachment>) change -> rebuild.run());
        rebuild.run();

        Button addImage = new Button("添加图片");
        addImage.setId("answerAddImageButton");
        addImage.getStyleClass().add("tool-button");
        Button pasteImage = new Button("粘贴图片");
        pasteImage.setId("answerPasteImageButton");
        pasteImage.getStyleClass().add("tool-button");
        HBox tools = new HBox(6, addImage, pasteImage);
        tools.setAlignment(Pos.CENTER_LEFT);

        Runnable addNewImage = () -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("选择答案图片");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    "图片", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
            List<File> files = chooser.showOpenMultipleDialog(stage);
            if (files == null) {
                return;
            }
            for (File file : files) {
                try {
                    NewImage image = ImageSupport.loadFile(file.toPath());
                    if (attachments.size() >= QuestionService.MAX_IMAGES) {
                        showStatus.accept("每道题最多添加 " + QuestionService.MAX_IMAGES + " 张图片", true);
                        break;
                    }
                    attachments.add(new ImageAttachment(
                            null, image.originalName(), image.mediaType(), image.data(),
                            image.width(), image.height()
                    ));
                    clearStatus.run();
                } catch (IOException e) {
                    showStatus.accept("无法读取图片：" + e.getMessage(), true);
                    break;
                }
            }
        };
        addImage.setOnAction(event -> addNewImage.run());
        Runnable paste = () -> {
            try {
                Optional<NewImage> image = ImageSupport.fromClipboard(Clipboard.getSystemClipboard());
                if (image.isEmpty()) {
                    showStatus.accept("剪贴板中没有图片", true);
                    return;
                }
                if (attachments.size() >= QuestionService.MAX_IMAGES) {
                    showStatus.accept("每道题最多添加 " + QuestionService.MAX_IMAGES + " 张图片", true);
                    return;
                }
                NewImage newImage = image.get();
                attachments.add(new ImageAttachment(
                        null, newImage.originalName(), newImage.mediaType(), newImage.data(),
                        newImage.width(), newImage.height()
                ));
                clearStatus.run();
            } catch (IOException e) {
                showStatus.accept("无法粘贴图片：" + e.getMessage(), true);
            }
        };
        pasteImage.setOnAction(event -> paste.run());

        Button cancel = new Button("取消");
        cancel.setId("answerCancelButton");
        cancel.getStyleClass().add("secondary-button");
        cancel.setOnAction(event -> stage.close());
        Button save = new Button("保存答案");
        save.setId("answerSaveButton");
        save.getStyleClass().add("primary-button");
        save.setOnAction(event -> {
            try {
                List<NewImage> newImages = new ArrayList<>();
                for (ImageAttachment attachment : attachments) {
                    newImages.add(attachment.asNewImage());
                }
                service.saveAnswer(questionId, answerArea.getText(), newImages);
                saved[0] = true;
                stage.close();
            } catch (ValidationException | DataAccessException e) {
                showStatus.accept(e.getMessage(), true);
            }
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        HBox buttons = new HBox(8, status, spacer, cancel, save);
        buttons.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(status, javafx.scene.layout.Priority.ALWAYS);
        VBox content = new VBox(12, answerLabel, answerArea, tools, attachmentsPane, buttons);
        content.getStyleClass().add("editor-card");
        content.setPadding(new Insets(22, 24, 22, 24));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("editor-scroll");
        BorderPane root = new BorderPane(scroll);
        root.getStyleClass().add("editor-root");
        Scene scene = new Scene(root, 720, 660);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (!event.isControlDown() || event.getCode() != KeyCode.V) {
                return;
            }
            Clipboard clipboard = Clipboard.getSystemClipboard();
            boolean textFocused = stage.getScene().getFocusOwner() instanceof TextInputControl;
            if (clipboard.hasImage() && (!clipboard.hasString() || !textFocused)) {
                paste.run();
                event.consume();
            }
        });
        stage.setScene(scene);
        stage.setMinWidth(620);
        stage.setMinHeight(480);
        ChildWindowSupport.showAndWait(stage);
        return saved[0];
    }
}
