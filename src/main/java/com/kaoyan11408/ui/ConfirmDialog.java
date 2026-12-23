package com.kaoyan11408.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;

/** 统一的暖色危险操作确认弹窗。 */
final class ConfirmDialog {
    private ConfirmDialog() {
    }

    static boolean confirmDestructive(Window owner, List<String> stylesheets,
                                      String windowTitle, String heading, String detail) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(windowTitle);
        dialog.setResizable(false);
        dialog.getDialogPane().getStyleClass().add("confirm-dialog");
        if (stylesheets != null) {
            dialog.getDialogPane().getStylesheets().addAll(stylesheets);
        }
        ButtonType deleteType = new ButtonType("删除", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(deleteType, cancelType);

        Label mark = new Label("!");
        mark.getStyleClass().add("confirm-mark");
        Label title = new Label(heading);
        title.getStyleClass().add("confirm-title");
        title.setWrapText(true);
        Label text = new Label(detail);
        text.getStyleClass().add("confirm-detail");
        text.setWrapText(true);
        VBox texts = new VBox(6, title, text);
        HBox content = new HBox(14, mark, texts);
        content.setAlignment(Pos.CENTER_LEFT);
        content.setPadding(new Insets(22, 24, 10, 24));
        dialog.getDialogPane().setContent(content);

        Button deleteButton = (Button) dialog.getDialogPane().lookupButton(deleteType);
        deleteButton.setId("confirmDeleteButton");
        deleteButton.getStyleClass().add("confirm-delete-button");
        Button cancelButton = (Button) dialog.getDialogPane().lookupButton(cancelType);
        cancelButton.setId("confirmCancelButton");
        cancelButton.getStyleClass().add("secondary-button");
        Optional<ButtonType> result = ChildWindowSupport.showAndWait(dialog);
        return result.isPresent() && result.get() == deleteType;
    }
}
