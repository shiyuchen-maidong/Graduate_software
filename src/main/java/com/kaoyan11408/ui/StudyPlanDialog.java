package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanDraft;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.StudyPlanService;
import com.kaoyan11408.service.ValidationException;
import com.kaoyan11408.util.ImageSupport;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 学习计划的新增/编辑弹窗：日期、科目、事件、内容、时间段和图片。 */
public final class StudyPlanDialog {
    private StudyPlanDialog() {
    }

    public static StudyPlan show(Window owner, StudyPlanService service, LocalDate date,
                                 StudyPlan existing, List<String> stylesheets) {
        Stage stage = new Stage();
        stage.setTitle(existing == null ? "添加学习计划" : "编辑学习计划");
        DatePicker datePicker = new DatePicker(existing == null ? date : existing.planDate());
        datePicker.setId("planDatePicker");
        datePicker.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> subjectBox = new ComboBox<>(
                FXCollections.observableArrayList(StudyConstants.SUBJECTS));
        subjectBox.setId("planSubjectBox");
        subjectBox.setValue(existing == null ? StudyConstants.SUBJECTS.getFirst() : existing.subject());
        subjectBox.setMaxWidth(Double.MAX_VALUE);

        TextField titleField = new TextField(existing == null ? "" : existing.title());
        titleField.setId("planTitleField");
        TextArea contentArea = new TextArea(existing == null ? "" : existing.content());
        contentArea.setId("planContentArea");
        contentArea.setPrefRowCount(4);
        contentArea.setWrapText(true);
        ComboBox<String> startBox = timeBox(existing == null ? "" : existing.startTime());
        startBox.setId("planStartTimeBox");
        ComboBox<String> endBox = timeBox(existing == null ? "" : existing.endTime());
        endBox.setId("planEndTimeBox");

        VBox dateBox = field("日期", datePicker);
        VBox subjectInput = field("科目", subjectBox);
        HBox.setHgrow(dateBox, Priority.ALWAYS);
        HBox.setHgrow(subjectInput, Priority.ALWAYS);
        dateBox.setMaxWidth(Double.MAX_VALUE);
        subjectInput.setMaxWidth(Double.MAX_VALUE);
        HBox firstRow = new HBox(12, dateBox, subjectInput);
        VBox titleBox = field("学习事件", titleField);
        VBox contentBox = field("学习内容", contentArea);
        VBox startInput = field("开始时间", startBox);
        VBox endInput = field("结束时间", endBox);
        HBox.setHgrow(startInput, Priority.ALWAYS);
        HBox.setHgrow(endInput, Priority.ALWAYS);
        startInput.setMaxWidth(Double.MAX_VALUE);
        endInput.setMaxWidth(Double.MAX_VALUE);
        HBox timeRow = new HBox(12, startInput, endInput);

        Label status = new Label();
        status.setId("planStatusLabel");
        status.getStyleClass().add("status-label");
        status.setWrapText(true);

        List<ImageAttachment> attachments = new ArrayList<>();
        if (existing != null) {
            for (var image : service.images(existing.id())) {
                attachments.add(new ImageAttachment(image.id(), image.originalName(),
                        image.mediaType(), image.data(), image.width(), image.height()));
            }
        }
        FlowPane imagePane = new FlowPane(8.0, 8.0);
        imagePane.setId("planImagePane");
        imagePane.getStyleClass().add("plan-image-pane");
        Runnable refreshImages = () -> refreshImages(imagePane, attachments);
        refreshImages.run();

        Button addImage = new Button("添加图片");
        addImage.setId("planAddImageButton");
        addImage.getStyleClass().add("secondary-button");
        addImage.setOnAction(event -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("选择学习计划图片");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    "图片文件", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
            List<File> files = chooser.showOpenMultipleDialog(stage);
            if (files == null) {
                return;
            }
            for (File file : files) {
                if (attachments.size() >= StudyPlanService.MAX_IMAGES) {
                    setError(status, "每个学习计划最多添加 " + StudyPlanService.MAX_IMAGES + " 张图片");
                    break;
                }
                try {
                    NewImage loaded = ImageSupport.loadFile(file.toPath());
                    attachments.add(new ImageAttachment(null, loaded.originalName(),
                            loaded.mediaType(), loaded.data(), loaded.width(), loaded.height()));
                } catch (IOException e) {
                    setError(status, e.getMessage());
                    break;
                }
            }
            refreshImages.run();
        });
        Button pasteImage = new Button("粘贴图片");
        pasteImage.setId("planPasteImageButton");
        pasteImage.getStyleClass().add("secondary-button");
        pasteImage.setOnAction(event -> {
            if (attachments.size() >= StudyPlanService.MAX_IMAGES) {
                setError(status, "每个学习计划最多添加 " + StudyPlanService.MAX_IMAGES + " 张图片");
                return;
            }
            try {
                Optional<NewImage> pasted = ImageSupport.fromClipboard(Clipboard.getSystemClipboard());
                if (pasted.isPresent()) {
                    NewImage image = pasted.get();
                    attachments.add(new ImageAttachment(null, image.originalName(),
                            image.mediaType(), image.data(), image.width(), image.height()));
                    refreshImages.run();
                }
            } catch (IOException e) {
                setError(status, e.getMessage());
            }
        });
        HBox imageButtons = new HBox(8.0, addImage, pasteImage);
        Label imageTitle = new Label("学习图片");
        imageTitle.getStyleClass().add("field-label");
        VBox imageBox = new VBox(5.0, imageTitle, imageButtons, imagePane);
        imagePane.setVisible(!attachments.isEmpty());
        imagePane.setManaged(!attachments.isEmpty());

        Button cancel = new Button("取消");
        cancel.setId("planCancelButton");
        cancel.getStyleClass().add("secondary-button");
        cancel.setOnAction(event -> stage.close());
        Button save = new Button("保存");
        save.setId("planSaveButton");
        save.getStyleClass().add("primary-button");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttons = new HBox(8, status, spacer, cancel, save);
        buttons.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(status, Priority.ALWAYS);

        StudyPlan[] saved = {null};
        save.setOnAction(event -> {
            try {
                StudyPlanDraft draft = new StudyPlanDraft(
                        datePicker.getValue(), subjectBox.getValue(), titleField.getText(),
                        contentArea.getText(), startBox.getValue(), endBox.getValue()
                );
                List<NewImage> images = attachments.stream()
                        .map(ImageAttachment::asNewImage).toList();
                saved[0] = existing == null
                        ? service.create(draft, images)
                        : service.update(existing.id(), draft, images);
                stage.close();
            } catch (ValidationException | DataAccessException e) {
                setError(status, e.getMessage());
            }
        });

        VBox root = new VBox(12, firstRow, titleBox, contentBox, timeRow, imageBox, buttons);
        root.getStyleClass().add("plan-editor-root");
        root.setPadding(new Insets(22, 24, 20, 24));
        Scene scene = new Scene(root, 620, 640);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        stage.setScene(scene);
        stage.setMinWidth(540);
        stage.setMinHeight(520);
        ChildWindowSupport.showAndWait(stage);
        return saved[0];
    }

    private static void refreshImages(FlowPane imagePane, List<ImageAttachment> attachments) {
        imagePane.getChildren().clear();
        for (int i = 0; i < attachments.size(); i++) {
            ImageAttachment attachment = attachments.get(i);
            ImageView preview = new ImageView(new Image(new ByteArrayInputStream(attachment.data())));
            preview.setFitWidth(88.0);
            preview.setFitHeight(66.0);
            preview.setPreserveRatio(true);
            preview.setSmooth(true);
            preview.getStyleClass().add("plan-image-preview");
            Button remove = new Button("移除");
            remove.getStyleClass().add("plan-image-remove");
            remove.setId("planImageRemove-" + i);
            int index = i;
            remove.setOnAction(event -> {
                attachments.remove(index);
                refreshImages(imagePane, attachments);
            });
            VBox item = new VBox(3.0, preview, remove);
            item.setAlignment(Pos.CENTER);
            imagePane.getChildren().add(item);
        }
        imagePane.setVisible(!attachments.isEmpty());
        imagePane.setManaged(!attachments.isEmpty());
    }

    private static void setError(Label status, String message) {
        status.setText(message == null ? "图片处理失败" : message);
        status.getStyleClass().removeAll("status-error", "status-ok");
        status.getStyleClass().add("status-error");
    }

    private static VBox field(String label, javafx.scene.Node input) {
        Label title = new Label(label);
        title.getStyleClass().add("field-label");
        VBox box = new VBox(5, title, input);
        if (input instanceof Region region) {
            region.setMaxWidth(Double.MAX_VALUE);
        }
        return box;
    }

    private static ComboBox<String> timeBox(String initialValue) {
        javafx.collections.ObservableList<String> options = FXCollections.observableArrayList("");
        for (int minutes = 0; minutes < 24 * 60; minutes += 15) {
            options.add(String.format("%02d:%02d", minutes / 60, minutes % 60));
        }
        ComboBox<String> box = new ComboBox<>(options);
        box.setValue(initialValue == null ? "" : initialValue);
        box.setVisibleRowCount(10);
        box.setCellFactory(list -> timeCell());
        box.setButtonCell(timeCell());
        return box;
    }

    private static ListCell<String> timeCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                } else {
                    setText(item == null || item.isBlank() ? "不设置" : item);
                }
            }
        };
    }
}
