package com.kaoyan11408.ui;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;

/** 切换笔记、条目或离开页面前的三选一提示。 */
final class UnsavedChangesDialog {
    enum Decision {
        SAVE, DISCARD, CANCEL
    }

    private UnsavedChangesDialog() {
    }

    static Decision ask(Window owner, List<String> stylesheets, String subjectName) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("未保存的修改");
        dialog.setHeaderText(null);
        dialog.getDialogPane().getStyleClass().add("confirm-dialog");
        if (stylesheets != null) {
            dialog.getDialogPane().getStylesheets().addAll(stylesheets);
        }
        ButtonType save = new ButtonType("保存", ButtonBar.ButtonData.YES);
        ButtonType discard = new ButtonType("放弃", ButtonBar.ButtonData.NO);
        ButtonType cancel = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(save, discard, cancel);
        javafx.scene.control.Button saveButton =
                (javafx.scene.control.Button) dialog.getDialogPane().lookupButton(save);
        saveButton.setId("unsavedSaveButton");
        saveButton.getStyleClass().add("primary-button");
        javafx.scene.control.Button discardButton =
                (javafx.scene.control.Button) dialog.getDialogPane().lookupButton(discard);
        discardButton.setId("unsavedDiscardButton");
        discardButton.getStyleClass().add("secondary-button");
        javafx.scene.control.Button cancelButton =
                (javafx.scene.control.Button) dialog.getDialogPane().lookupButton(cancel);
        cancelButton.setId("unsavedCancelButton");
        cancelButton.getStyleClass().add("secondary-button");

        Label title = new Label("「" + subjectName + "」有未保存的修改");
        title.getStyleClass().add("confirm-title");
        title.setWrapText(true);
        Label detail = new Label("要先保存这次修改吗？");
        detail.getStyleClass().add("confirm-detail");
        VBox content = new VBox(6.0, title, detail);
        content.setPadding(new Insets(22.0, 24.0, 10.0, 24.0));
        dialog.getDialogPane().setContent(content);

        Optional<ButtonType> result = ChildWindowSupport.showAndWait(dialog);
        if (result.isEmpty()) {
            return Decision.CANCEL;
        }
        if (result.get() == save) {
            return Decision.SAVE;
        }
        if (result.get() == discard) {
            return Decision.DISCARD;
        }
        return Decision.CANCEL;
    }
}
