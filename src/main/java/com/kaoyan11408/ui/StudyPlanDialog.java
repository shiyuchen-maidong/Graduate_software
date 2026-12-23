package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanDraft;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.StudyPlanService;
import com.kaoyan11408.service.ValidationException;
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
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.List;

/** 学习计划的新增/编辑弹窗：日期、科目、事件、内容、可选时间段。 */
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
                saved[0] = existing == null
                        ? service.create(draft)
                        : service.update(existing.id(), draft);
                stage.close();
            } catch (ValidationException | DataAccessException e) {
                status.setText(e.getMessage());
                status.getStyleClass().removeAll("status-error", "status-ok");
                status.getStyleClass().add("status-error");
            }
        });

        VBox root = new VBox(12, firstRow, titleBox, contentBox, timeRow, buttons);
        root.getStyleClass().add("plan-editor-root");
        root.setPadding(new Insets(22, 24, 20, 24));
        Scene scene = new Scene(root, 600, 500);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        stage.setScene(scene);
        stage.setMinWidth(520);
        stage.setMinHeight(430);
        ChildWindowSupport.showAndWait(stage);
        return saved[0];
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
