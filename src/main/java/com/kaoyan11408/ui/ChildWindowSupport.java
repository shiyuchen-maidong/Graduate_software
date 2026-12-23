package com.kaoyan11408.ui;

import javafx.scene.control.Dialog;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.Optional;

/** 子窗口保持普通非模态窗口：点击哪个窗口，哪个窗口就来到前面，所有窗口都可继续操作。 */
final class ChildWindowSupport {
    private ChildWindowSupport() {
    }

    static <T> Optional<T> showAndWait(Dialog<T> dialog) {
        dialog.initModality(Modality.NONE);
        return dialog.showAndWait();
    }

    static void showAndWait(Stage stage) {
        stage.initModality(Modality.NONE);
        stage.showAndWait();
    }
}
