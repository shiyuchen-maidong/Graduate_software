package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanImage;
import com.kaoyan11408.service.StudyPlanProgress;
import com.kaoyan11408.service.StudyPlanService;
import com.kaoyan11408.service.ValidationException;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 今日页、复习页共用的今日学习计划完成情况组件。 */
public final class TodayPlanProgressPane extends VBox {
    private final Label summaryLabel = new Label();
    private final ProgressBar progressBar = new ProgressBar(0.0);
    private final Label onTimeChip = new Label();
    private final Label lateChip = new Label();
    private final Label inProgressChip = new Label();
    private final Label overdueChip = new Label();
    private final Label upcomingChip = new Label();
    private final Label pendingChip = new Label();
    private final VBox rows = new VBox(4.0);
    private final ScrollPane rowsScroll = new ScrollPane(rows);
    private final FlowPane compactChecks = new FlowPane(12.0, 6.0);
    private final Label emptyLabel = new Label("今天没有学习计划");
    private StudyPlanService planService;
    private boolean compact;

    public TodayPlanProgressPane() {
        super(6.0);
        setId("todayPlanProgress");
        getStyleClass().add("today-plan-card");
        setMaxWidth(Double.MAX_VALUE);

        Label title = new Label("今日计划");
        title.getStyleClass().add("today-plan-title");
        summaryLabel.setId("todayPlanProgressLabel");
        summaryLabel.getStyleClass().add("today-plan-summary");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        progressBar.setPrefWidth(180.0);
        progressBar.setMaxWidth(180.0);
        progressBar.getStyleClass().add("today-plan-progress");
        HBox header = new HBox(10.0, title, summaryLabel, spacer, progressBar);
        header.setAlignment(Pos.CENTER_LEFT);

        configureChip(onTimeChip, "todayPlanOnTimeCount", "on-time");
        configureChip(lateChip, "todayPlanLateCount", "late");
        configureChip(inProgressChip, "todayPlanInProgressCount", "in-progress");
        configureChip(overdueChip, "todayPlanOverdueCount", "overdue");
        configureChip(upcomingChip, "todayPlanUpcomingCount", "upcoming");
        configureChip(pendingChip, "todayPlanPendingCount", "pending");
        HBox timingCounts = new HBox(6.0, onTimeChip, lateChip, inProgressChip,
                overdueChip, upcomingChip, pendingChip);
        timingCounts.setAlignment(Pos.CENTER_LEFT);

        rowsScroll.setFitToWidth(true);
        rowsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rowsScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rowsScroll.getStyleClass().add("today-plan-scroll");
        rowsScroll.setFocusTraversable(false);
        rowsScroll.setVisible(false);
        rowsScroll.setManaged(false);
        compactChecks.getStyleClass().add("today-plan-compact-checks");
        compactChecks.setVisible(false);
        compactChecks.setManaged(false);
        emptyLabel.getStyleClass().add("today-plan-empty");

        getChildren().addAll(header, timingCounts, rowsScroll, compactChecks, emptyLabel);
        Timeline statusRefresh = new Timeline(
                new KeyFrame(Duration.seconds(30), event -> {
                    if (getScene() != null) {
                        refresh();
                    }
                }));
        statusRefresh.setCycleCount(Animation.INDEFINITE);
        statusRefresh.play();
    }

    private static void configureChip(Label chip, String id, String styleClass) {
        chip.setId(id);
        chip.getStyleClass().addAll("today-plan-chip", styleClass);
    }

    public void configure(StudyPlanService planService) {
        this.planService = planService;
        refresh();
    }

    public void setCompact(boolean compact) {
        this.compact = compact;
        if (planService != null) {
            refresh();
        }
    }

    public void refresh() {
        if (planService == null) {
            return;
        }
        List<StudyPlan> plans = planService.plansOn(planService.today());
        LocalDateTime now = planService.now();
        StudyPlanProgress.Summary summary = StudyPlanProgress.summarize(plans, now);
        summaryLabel.setText("已完成 " + summary.completed() + " / " + summary.total()
                + "  ·  完成率 " + Math.round(summary.completionRate() * 100) + "%");
        progressBar.setProgress(summary.completionRate());
        onTimeChip.setText("按时完成 " + summary.onTime());
        lateChip.setText("延迟完成 " + summary.late());
        inProgressChip.setText("进行中 " + summary.inProgress());
        overdueChip.setText("已超时 " + summary.overdue());
        upcomingChip.setText("待开始 " + summary.upcoming());
        pendingChip.setText("待完成 " + summary.pending());

        rows.getChildren().clear();
        compactChecks.getChildren().clear();
        boolean empty = plans.isEmpty();
        emptyLabel.setVisible(empty);
        emptyLabel.setManaged(empty);
        rowsScroll.setVisible(!empty && !compact);
        rowsScroll.setManaged(!empty && !compact);
        compactChecks.setVisible(!empty && compact);
        compactChecks.setManaged(!empty && compact);
        if (empty) {
            return;
        }
        Map<Long, List<StudyPlan>> conflicts = planService.conflictsByPlan(plans);
        if (compact) {
            for (StudyPlan plan : plans) {
                compactChecks.getChildren().add(checkBox(plan));
            }
            return;
        }
        for (StudyPlan plan : plans) {
            rows.getChildren().add(planRow(plan, now, conflicts.getOrDefault(plan.id(), List.of())));
        }
        rowsScroll.setPrefHeight(Math.min(178.0, Math.max(40.0, plans.size() * 38.0 + 2.0)));
    }

    private HBox planRow(StudyPlan plan, LocalDateTime now, List<StudyPlan> conflicts) {
        CheckBox box = checkBox(plan);

        Label meta = new Label(plan.subject() + " · " + StudyPlanProgress.timeRangeText(plan));
        meta.getStyleClass().add("today-plan-meta");
        StudyPlanProgress.Status status = StudyPlanProgress.statusOf(plan, now);
        Label statusLabel = new Label(StudyPlanProgress.label(status));
        statusLabel.getStyleClass().addAll("today-plan-status", statusStyle(status));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(8.0, box, meta);
        List<StudyPlanImage> images = planService.images(plan.id());
        if (!images.isEmpty()) {
            Button imageButton = new Button("图片 " + images.size());
            imageButton.getStyleClass().add("today-plan-image-button");
            imageButton.setOnAction(event -> openImages(images));
            row.getChildren().add(imageButton);
        }
        if (!conflicts.isEmpty()) {
            Label conflict = new Label("时间冲突");
            conflict.getStyleClass().add("today-plan-conflict");
            conflict.setTooltip(new Tooltip("与以下计划时间重叠：" + conflicts.stream()
                    .map(StudyPlan::title).reduce((left, right) -> left + "、" + right).orElse("")));
            row.getChildren().add(conflict);
        }
        row.getChildren().addAll(spacer, statusLabel);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("today-plan-row");
        if (plan.completed()) {
            row.getStyleClass().add("completed");
        }
        return row;
    }

    private void openImages(List<StudyPlanImage> images) {
        List<QuestionImage> viewerImages = images.stream()
                .map(StudyPlanImage::asQuestionImage)
                .toList();
        ImageViewer.showAll(
                getScene() == null ? null : getScene().getWindow(),
                viewerImages, 0,
                getScene() == null ? List.of() : List.copyOf(getScene().getStylesheets()));
    }

    private CheckBox checkBox(StudyPlan plan) {
        CheckBox box = new CheckBox(plan.title());
        box.setId("todayPlanCheck-" + plan.id());
        box.setSelected(plan.completed());
        box.getStyleClass().add("today-plan-check");
        if (plan.content() != null && !plan.content().isBlank()) {
            box.setTooltip(new Tooltip(plan.content()));
        }
        box.setOnAction(event -> toggle(plan, box));
        return box;
    }

    private static String statusStyle(StudyPlanProgress.Status status) {
        return switch (status) {
            case ON_TIME -> "status-on-time";
            case LATE -> "status-late";
            case IN_PROGRESS -> "status-in-progress";
            case OVERDUE -> "status-overdue";
            case UPCOMING -> "status-upcoming";
            case PENDING -> "status-pending";
        };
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
