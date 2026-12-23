package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.service.StudyPlanService;
import com.kaoyan11408.service.ValidationException;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/** 今日页、复习页共用的今日学习计划完成情况组件。 */
public final class TodayPlanProgressPane extends VBox {
    private final Label summaryLabel = new Label();
    private final ProgressBar progressBar = new ProgressBar(0.0);
    private final FlowPane checks = new FlowPane(12.0, 6.0);
    private final Label emptyLabel = new Label("今天没有学习计划");
    private StudyPlanService planService;

    public TodayPlanProgressPane() {
        super(7.0);
        setId("todayPlanProgress");
        getStyleClass().add("today-plan-card");
        setMaxWidth(Double.MAX_VALUE);

        Label title = new Label("今日计划");
        title.getStyleClass().add("today-plan-title");
        summaryLabel.setId("todayPlanProgressLabel");
        summaryLabel.getStyleClass().add("today-plan-summary");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        progressBar.setPrefWidth(160.0);
        progressBar.setMaxWidth(160.0);
        progressBar.getStyleClass().add("today-plan-progress");
        HBox header = new HBox(10.0, title, summaryLabel, spacer, progressBar);
        header.setAlignment(Pos.CENTER_LEFT);

        checks.setAlignment(Pos.CENTER_LEFT);
        emptyLabel.getStyleClass().add("today-plan-empty");
        getChildren().addAll(header, checks, emptyLabel);
    }

    public void configure(StudyPlanService planService) {
        this.planService = planService;
        refresh();
    }

    public void refresh() {
        if (planService == null) {
            return;
        }
        List<StudyPlan> plans = planService.plansOn(planService.today());
        int completed = (int) plans.stream().filter(StudyPlan::completed).count();
        summaryLabel.setText("已完成 " + completed + " / " + plans.size());
        progressBar.setProgress(plans.isEmpty() ? 0.0 : (double) completed / plans.size());
        checks.getChildren().clear();
        boolean empty = plans.isEmpty();
        emptyLabel.setVisible(empty);
        emptyLabel.setManaged(empty);
        for (StudyPlan plan : plans) {
            CheckBox box = new CheckBox(plan.title());
            box.setId("todayPlanCheck-" + plan.id());
            box.setSelected(plan.completed());
            box.getStyleClass().add("today-plan-check");
            if (plan.content() != null && !plan.content().isBlank()) {
                box.setTooltip(new Tooltip(plan.content()));
            }
            box.setOnAction(event -> toggle(plan, box));
            checks.getChildren().add(box);
        }
    }

    private void toggle(StudyPlan plan, CheckBox box) {
        try {
            planService.setCompleted(plan.id(), box.isSelected());
            refresh();
        } catch (ValidationException | DataAccessException e) {
            showError(e.getMessage());
            refresh();
        }
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR,
                message == null || message.isBlank() ? "保存计划完成状态失败" : message);
        alert.setTitle("保存失败");
        alert.setHeaderText(null);
        if (getScene() != null) {
            alert.getDialogPane().getStylesheets().addAll(getScene().getStylesheets());
        }
        ChildWindowSupport.showAndWait(alert);
    }
}
