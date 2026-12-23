package com.kaoyan11408.ui;

import com.kaoyan11408.model.Question;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.viewmodel.QuestionBankViewModel;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.List;

/** 独立的添加/编辑错题弹窗。 */
public final class QuestionEditorDialog {
    private QuestionEditorDialog() {
    }

    public static void showAdd(Window owner, QuestionService questionService, AppState appState,
                               List<String> stylesheets) {
        QuestionBankViewModel viewModel = new QuestionBankViewModel(questionService, appState);
        viewModel.beginAdd();
        show(owner, viewModel, stylesheets, "添加错题");
    }

    public static void showEdit(Window owner, QuestionService questionService, AppState appState,
                                Question question, List<String> stylesheets) {
        QuestionBankViewModel viewModel = new QuestionBankViewModel(questionService, appState);
        viewModel.beginEdit(question);
        show(owner, viewModel, stylesheets, "编辑错题");
    }

    private static void show(Window owner, QuestionBankViewModel viewModel,
                             List<String> stylesheets, String title) {
        Stage stage = new Stage();
        stage.setTitle(title);
        FXMLLoader loader = new FXMLLoader(
                QuestionEditorDialog.class.getResource("/fxml/QuestionEditorView.fxml"));
        QuestionEditorController controller = new QuestionEditorController(viewModel, stage);
        loader.setController(controller);
        try {
            Parent root = loader.load();
            Scene scene = new Scene(root, 760, 640);
            if (stylesheets != null) {
                scene.getStylesheets().addAll(stylesheets);
            }
            stage.setScene(scene);
            stage.setMinWidth(680);
            stage.setMinHeight(560);
            ChildWindowSupport.showAndWait(stage);
        } catch (IOException e) {
            throw new IllegalStateException("无法打开错题编辑窗口", e);
        }
    }
}
