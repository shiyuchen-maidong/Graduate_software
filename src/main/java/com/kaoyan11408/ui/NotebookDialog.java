package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.Notebook;
import com.kaoyan11408.service.NoteService;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.ValidationException;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;

/** 新建自定义笔记本或重命名笔记本。 */
public final class NotebookDialog {
    private NotebookDialog() {
    }

    public static Notebook show(Window owner, NoteService service, Notebook existing,
                                String initialSubject, String initialSubsubject,
                                List<String> stylesheets) {
        Stage stage = new Stage();
        stage.setTitle(existing == null ? "新建笔记本" : "重命名笔记本");
        TextField nameField = new TextField(existing == null ? "" : existing.name());
        nameField.setId("notebookNameField");
        ComboBox<String> subjectBox = new ComboBox<>(
                FXCollections.observableArrayList(StudyConstants.SUBJECTS));
        subjectBox.setId("notebookSubjectBox");
        subjectBox.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> subsubjectBox = new ComboBox<>();
        subsubjectBox.setId("notebookSubsubjectBox");
        subsubjectBox.setMaxWidth(Double.MAX_VALUE);
        subjectBox.setValue(existing != null ? existing.subject()
                : (initialSubject != null && StudyConstants.SUBJECTS.contains(initialSubject)
                ? initialSubject : StudyConstants.MATHEMATICS));
        Runnable updateSubsubjects = () -> {
            List<String> options = StudyConstants.subsubjectsFor(subjectBox.getValue());
            subsubjectBox.setItems(FXCollections.observableArrayList(options));
            String preferred = existing != null ? existing.subsubject()
                    : (initialSubsubject != null ? initialSubsubject : "");
            if (!options.contains(preferred)) {
                preferred = options.isEmpty() ? null : options.getFirst();
            }
            subsubjectBox.setValue(preferred);
            subsubjectBox.setDisable(options.isEmpty());
        };
        if (existing != null) {
            subjectBox.setDisable(true);
        } else {
            subjectBox.setOnAction(event -> updateSubsubjects.run());
        }
        updateSubsubjects.run();

        VBox subjectField = field("科目", subjectBox);
        VBox subsubjectField = field("子科目", subsubjectBox);
        subsubjectField.visibleProperty().bind(subsubjectBox.disabledProperty().not());
        subsubjectField.managedProperty().bind(subsubjectBox.disabledProperty().not());
        subsubjectBox.setVisible(true);

        Label status = new Label();
        status.setId("notebookDialogStatusLabel");
        status.getStyleClass().add("status-label");
        status.setWrapText(true);
        Button cancel = new Button("取消");
        cancel.setId("notebookCancelButton");
        cancel.getStyleClass().add("secondary-button");
        cancel.setOnAction(event -> stage.close());
        Button save = new Button("保存");
        save.setId("notebookSaveButton");
        save.getStyleClass().add("primary-button");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttons = new HBox(8.0, status, spacer, cancel, save);
        buttons.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(status, Priority.ALWAYS);

        Notebook[] saved = {null};
        save.setOnAction(event -> {
            try {
                saved[0] = existing == null
                        ? service.createNotebook(nameField.getText(), subjectBox.getValue(),
                        subjectBox.getValue() == null || StudyConstants.subsubjectsFor(
                                subjectBox.getValue()).isEmpty() ? "" : subsubjectBox.getValue())
                        : service.renameNotebook(existing.id(), nameField.getText());
                stage.close();
            } catch (ValidationException | DataAccessException e) {
                status.setText(e.getMessage());
                status.getStyleClass().removeAll("status-error", "status-ok");
                status.getStyleClass().add("status-error");
            }
        });

        VBox root = new VBox(12.0, field("笔记本名称", nameField), subjectField,
                subsubjectField, buttons);
        root.getStyleClass().add("plan-editor-root");
        root.setPadding(new Insets(22.0, 24.0, 20.0, 24.0));
        Scene scene = new Scene(root, 480.0, existing == null ? 390.0 : 300.0);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        stage.setScene(scene);
        stage.setMinWidth(420.0);
        stage.setMinHeight(280.0);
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
}
