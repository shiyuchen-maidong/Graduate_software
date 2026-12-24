package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.StudyLogService;
import com.kaoyan11408.service.ValidationException;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;

/** 手动学习打卡：记录科目、学习分钟数与可选学习内容。 */
public final class StudyCheckInDialog {
    private StudyCheckInDialog() {
    }

    /** @return 打卡是否成功写入。 */
    public static boolean show(Window owner, StudyLogService service, List<String> stylesheets) {
        Stage stage = new Stage();
        stage.setTitle("今日打卡");
        ComboBox<String> subjectBox = new ComboBox<>(
                FXCollections.observableArrayList(StudyConstants.SUBJECTS));
        subjectBox.setId("checkInSubjectBox");
        subjectBox.setValue(StudyConstants.SUBJECTS.getFirst());
        subjectBox.setMaxWidth(Double.MAX_VALUE);

        Spinner<Integer> minutesSpinner = new Spinner<>();
        minutesSpinner.setId("checkInMinutesSpinner");
        minutesSpinner.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1440, 25, 5));
        minutesSpinner.setEditable(true);
        minutesSpinner.setMaxWidth(Double.MAX_VALUE);
        TextArea noteArea = new TextArea();
        noteArea.setId("checkInNoteArea");
        noteArea.setPrefRowCount(3);
        noteArea.setWrapText(true);

        Label status = new Label();
        status.setId("checkInStatusLabel");
        status.getStyleClass().add("status-label");
        status.setWrapText(true);

        Button cancel = new Button("取消");
        cancel.setId("checkInCancelButton");
        cancel.getStyleClass().add("secondary-button");
        cancel.setOnAction(event -> stage.close());
        Button save = new Button("打卡");
        save.setId("checkInSaveButton");
        save.getStyleClass().add("primary-button");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttons = new HBox(8.0, status, spacer, cancel, save);
        buttons.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(status, Priority.ALWAYS);

        boolean[] saved = {false};
        save.setOnAction(event -> {
            try {
                int minutes = Integer.parseInt(minutesSpinner.getEditor().getText().strip());
                service.recordCheckIn(subjectBox.getValue(), minutes, noteArea.getText());
                saved[0] = true;
                stage.close();
            } catch (NumberFormatException e) {
                setError(status, "请输入 1 到 1440 的分钟数");
            } catch (ValidationException | DataAccessException e) {
                setError(status, e.getMessage());
            }
        });

        VBox root = new VBox(12,
                field("科目", subjectBox),
                field("学习分钟", minutesSpinner),
                field("学习内容", noteArea),
                buttons);
        root.getStyleClass().add("plan-editor-root");
        root.setPadding(new Insets(22, 24, 20, 24));
        Scene scene = new Scene(root, 500, 430);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        stage.setScene(scene);
        stage.setMinWidth(430);
        stage.setMinHeight(380);
        ChildWindowSupport.showAndWait(stage);
        return saved[0];
    }

    private static VBox field(String label, javafx.scene.Node input) {
        Label title = new Label(label);
        title.getStyleClass().add("field-label");
        VBox box = new VBox(5.0, title, input);
        if (input instanceof Region region) {
            region.setMaxWidth(Double.MAX_VALUE);
        }
        return box;
    }

    private static void setError(Label status, String message) {
        status.setText(message == null ? "打卡保存失败" : message);
        status.getStyleClass().removeAll("status-error", "status-ok");
        status.getStyleClass().add("status-error");
    }
}
