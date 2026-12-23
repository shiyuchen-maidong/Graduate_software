package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.service.HolidayService;
import com.kaoyan11408.service.StudyPlanService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 学习计划：月历显示每天计划数量，点击日期查看、添加、编辑和删除当天计划。 */
public final class PlanController {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA);

    private final StudyPlanService planService;
    private final HolidayService holidayService;
    private final ObservableList<StudyPlan> plansForDay = FXCollections.observableArrayList();
    private List<StudyPlan> allPlans = List.of();
    private YearMonth month;
    private LocalDate selectedDate;

    @FXML
    private BorderPane planRoot;
    @FXML
    private Label monthLabel;
    @FXML
    private Label holidayCoverageLabel;
    @FXML
    private GridPane calendarGrid;
    @FXML
    private Label selectedDateLabel;
    @FXML
    private ListView<StudyPlan> planList;
    @FXML
    private Button editPlanButton;
    @FXML
    private Button deletePlanButton;

    public PlanController(StudyPlanService planService) {
        this(planService, HolidayService.loadDefault());
    }

    public PlanController(StudyPlanService planService, HolidayService holidayService) {
        this.planService = planService;
        this.holidayService = holidayService;
    }

    @FXML
    private void initialize() {
        planList.setItems(plansForDay);
        Label placeholder = new Label("这一天还没有学习计划");
        placeholder.getStyleClass().add("list-placeholder");
        planList.setPlaceholder(placeholder);
        planList.setCellFactory(list -> new PlanCell());
        planList.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldValue, newValue) -> updateActions());
        selectedDate = planService.today();
        month = YearMonth.from(selectedDate);
        refresh();
    }

    public void refresh() {
        allPlans = planService.allPlans();
        rebuildCalendar();
        loadSelectedDay();
    }

    private void rebuildCalendar() {
        monthLabel.setText(month.getYear() + "年" + month.getMonthValue() + "月");
        Map<LocalDate, Integer> counts = new HashMap<>();
        for (StudyPlan plan : allPlans) {
            counts.merge(plan.planDate(), 1, Integer::sum);
        }
        Map<LocalDate, MonthCalendarRenderer.Mark> marks = new HashMap<>();
        for (Map.Entry<LocalDate, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > 0) {
                marks.put(entry.getKey(), new MonthCalendarRenderer.Mark(
                        entry.getValue() + "项", "has-plan",
                        entry.getValue() + " 项学习计划"));
            }
        }
        MonthCalendarRenderer.render(calendarGrid, month, selectedDate, planService.today(),
                marks, holidayService, "planDay", date -> {
                    selectedDate = date;
                    rebuildCalendar();
                    loadSelectedDay();
                });
        holidayCoverageLabel.setText(holidayService.coverageText(month.getYear()));
    }

    private void loadSelectedDay() {
        plansForDay.setAll(allPlans.stream()
                .filter(plan -> plan.planDate().equals(selectedDate))
                .toList());
        selectedDateLabel.setText(selectedDate.format(DATE_FORMAT)
                + "  ·  " + plansForDay.size() + " 项计划");
        updateActions();
    }

    private void updateActions() {
        boolean noneSelected = planList.getSelectionModel().getSelectedItem() == null;
        editPlanButton.setDisable(noneSelected);
        deletePlanButton.setDisable(noneSelected);
    }

    @FXML
    private void handlePrevMonth() {
        moveMonth(-1);
    }

    @FXML
    private void handleNextMonth() {
        moveMonth(1);
    }

    private void moveMonth(int months) {
        month = month.plusMonths(months);
        if (selectedDate == null || !YearMonth.from(selectedDate).equals(month)) {
            selectedDate = month.atDay(1);
        }
        rebuildCalendar();
        loadSelectedDay();
    }

    @FXML
    private void handleToday() {
        selectedDate = planService.today();
        month = YearMonth.from(selectedDate);
        refresh();
    }

    @FXML
    private void handleAdd() {
        StudyPlan saved = StudyPlanDialog.show(
                planRoot.getScene().getWindow(), planService, selectedDate, null,
                stylesheets());
        if (saved != null) {
            showSaved(saved);
        }
    }

    @FXML
    private void handleEditSelected() {
        openEdit(planList.getSelectionModel().getSelectedItem());
    }

    private void openEdit(StudyPlan plan) {
        if (plan == null) {
            return;
        }
        StudyPlan saved = StudyPlanDialog.show(
                planRoot.getScene().getWindow(), planService, plan.planDate(), plan,
                stylesheets());
        if (saved != null) {
            showSaved(saved);
        }
    }

    private void showSaved(StudyPlan saved) {
        selectedDate = saved.planDate();
        month = YearMonth.from(selectedDate);
        refresh();
        plansForDay.stream()
                .filter(plan -> plan.id() == saved.id())
                .findFirst()
                .ifPresent(plan -> planList.getSelectionModel().select(plan));
    }

    @FXML
    private void handleDeleteSelected() {
        StudyPlan plan = planList.getSelectionModel().getSelectedItem();
        if (plan == null) {
            return;
        }
        List<String> styles = stylesheets();
        boolean confirmed = ConfirmDialog.confirmDestructive(
                planRoot.getScene().getWindow(), styles, "删除计划",
                "删除这项学习计划？", "删除后无法恢复。"
        );
        if (!confirmed) {
            return;
        }
        try {
            planService.delete(plan.id());
            planList.getSelectionModel().clearSelection();
            refresh();
        } catch (DataAccessException e) {
            showError(e.getMessage());
        }
    }

    private List<String> stylesheets() {
        return planRoot.getScene() == null
                ? List.of() : List.copyOf(planRoot.getScene().getStylesheets());
    }

    private void showError(String message) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.ERROR, message);
        alert.setTitle("操作失败");
        alert.setHeaderText(null);
        ChildWindowSupport.showAndWait(alert);
    }

    private final class PlanCell extends ListCell<StudyPlan> {
        private final VBox card = new VBox(6.0);
        private final HBox top = new HBox(8.0);
        private final Label subject = new Label();
        private final Label time = new Label();
        private final Region spacer = new Region();
        private final Label title = new Label();
        private final Label content = new Label();

        private PlanCell() {
            card.getStyleClass().add("plan-card");
            subject.getStyleClass().addAll("badge", "subject-badge");
            time.getStyleClass().add("plan-time");
            HBox.setHgrow(spacer, Priority.ALWAYS);
            top.setAlignment(Pos.CENTER_LEFT);
            top.getChildren().addAll(subject, spacer, time);
            title.getStyleClass().add("plan-title");
            title.setWrapText(true);
            content.getStyleClass().add("plan-content");
            content.setWrapText(true);
            card.getChildren().addAll(top, title, content);
            setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !isEmpty() && getItem() != null) {
                    openEdit(getItem());
                }
            });
        }

        @Override
        protected void updateItem(StudyPlan item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            subject.setText(item.subject());
            time.setText(timeText(item));
            time.setVisible(!time.getText().isBlank());
            time.setManaged(!time.getText().isBlank());
            title.setText(item.title());
            boolean hasContent = item.content() != null && !item.content().isBlank();
            content.setText(hasContent ? item.content() : "");
            content.setVisible(hasContent);
            content.setManaged(hasContent);
            setGraphic(card);
        }
    }

    private static String timeText(StudyPlan plan) {
        String start = plan.startTime() == null ? "" : plan.startTime();
        String end = plan.endTime() == null ? "" : plan.endTime();
        if (!start.isBlank() && !end.isBlank()) {
            return start + " – " + end;
        }
        if (!start.isBlank()) {
            return start + " 开始";
        }
        if (!end.isBlank()) {
            return "至 " + end;
        }
        return "";
    }
}
