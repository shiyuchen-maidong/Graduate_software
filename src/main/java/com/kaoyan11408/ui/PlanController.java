package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.CalendarEvent;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanImage;
import com.kaoyan11408.service.HostCalendarService;
import com.kaoyan11408.service.HolidayService;
import com.kaoyan11408.service.StudyPlanService;
import com.kaoyan11408.service.ValidationException;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** 学习计划：月历显示每天计划数量，点击日期查看、添加、编辑和删除当天计划。 */
public final class PlanController {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA);
    private static final Comparator<CalendarEvent> EVENT_ORDER =
            Comparator.comparing(CalendarEvent::allDay).reversed()
                    .thenComparing(CalendarEvent::start)
                    .thenComparing(CalendarEvent::summary);

    private final StudyPlanService planService;
    private final HolidayService holidayService;
    private final HostCalendarService hostCalendarService;
    private final ObservableList<StudyPlan> plansForDay = FXCollections.observableArrayList();
    private final ObservableList<CalendarEvent> hostEventsForDay =
            FXCollections.observableArrayList();
    private List<StudyPlan> allPlans = List.of();
    private Map<LocalDate, List<CalendarEvent>> hostEventsByDate = Map.of();
    private Map<Long, List<StudyPlanImage>> imagesByPlan = Map.of();
    private Map<Long, List<StudyPlan>> conflictsByPlan = Map.of();
    private final Set<Long> checkedPlanIds = new LinkedHashSet<>();
    private boolean planBatchMode;
    private boolean updatingPlanBatchSelection;
    private Path observedHostCalendar;
    private long observedModified = -1;
    private long observedSize = -1;
    private YearMonth observedHostMonth;
    private String hostCalendarError;
    private Timeline hostCalendarPoll;
    private YearMonth month;
    private LocalDate selectedDate;

    @FXML
    private BorderPane planRoot;
    @FXML
    private Label monthLabel;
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
    @FXML
    private MenuButton hostCalendarButton;
    @FXML
    private VBox hostEventsBox;
    @FXML
    private ListView<CalendarEvent> hostEventList;
    @FXML
    private ToggleButton planBatchModeButton;
    @FXML
    private HBox planBatchBar;
    @FXML
    private CheckBox selectAllPlansBox;
    @FXML
    private Label selectedPlanCountLabel;
    @FXML
    private Button batchCompleteButton;
    @FXML
    private Button batchPendingButton;
    @FXML
    private Button batchDeleteButton;

    public PlanController(StudyPlanService planService, HolidayService holidayService,
                          HostCalendarService hostCalendarService) {
        this.planService = planService;
        this.holidayService = holidayService;
        this.hostCalendarService = hostCalendarService;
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
        planBatchModeButton.getStyleClass().add("batch-mode-button");
        selectAllPlansBox.setOnAction(event -> handleSelectAllPlans());
        hostEventList.setItems(hostEventsForDay);
        hostEventList.setCellFactory(list -> new HostEventCell());
        Label hostPlaceholder = new Label("这一天没有本机日历日程");
        hostPlaceholder.getStyleClass().add("list-placeholder");
        hostEventList.setPlaceholder(hostPlaceholder);
        hostEventsBox.setVisible(false);
        hostEventsBox.setManaged(false);
        selectedDate = planService.today();
        month = YearMonth.from(selectedDate);
        updateHostCalendarTooltip();
        hostCalendarPoll = new Timeline(new KeyFrame(Duration.seconds(2), event -> pollHostCalendar()));
        hostCalendarPoll.setCycleCount(Animation.INDEFINITE);
        hostCalendarPoll.play();
        refresh();
    }

    public void refresh() {
        allPlans = planService.allPlans();
        Map<Long, List<StudyPlanImage>> loadedImages = new HashMap<>();
        for (StudyPlan plan : allPlans) {
            loadedImages.put(plan.id(), planService.images(plan.id()));
        }
        imagesByPlan = loadedImages;
        reloadHostCalendarForMonth(false);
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
        Map<LocalDate, String> hostDescriptions = new HashMap<>();
        for (Map.Entry<LocalDate, List<CalendarEvent>> entry : hostEventsByDate.entrySet()) {
            String names = entry.getValue().stream()
                    .map(CalendarEvent::summary)
                    .reduce((left, right) -> left + "；" + right)
                    .orElse("");
            hostDescriptions.put(entry.getKey(), "本机日程：" + names);
        }
        MonthCalendarRenderer.render(calendarGrid, month, selectedDate, planService.today(),
                marks, hostDescriptions, holidayService, "planDay", date -> {
                    selectedDate = date;
                    rebuildCalendar();
                    loadSelectedDay();
                });
    }

    private void loadSelectedDay() {
        StudyPlan previouslySelected = planList.getSelectionModel().getSelectedItem();
        Long selectedPlanId = previouslySelected == null ? null : previouslySelected.id();
        plansForDay.setAll(allPlans.stream()
                .filter(plan -> plan.planDate().equals(selectedDate))
                .toList());
        checkedPlanIds.retainAll(plansForDay.stream().map(StudyPlan::id).toList());
        if (selectedPlanId != null) {
            plansForDay.stream()
                    .filter(plan -> plan.id() == selectedPlanId)
                    .findFirst()
                    .ifPresent(plan -> planList.getSelectionModel().select(plan));
        }
        conflictsByPlan = planService.conflictsByPlan(plansForDay);
        List<CalendarEvent> dayEvents = hostEventsByDate.getOrDefault(selectedDate, List.of());
        hostEventsForDay.setAll(dayEvents);
        boolean showHostEvents = !dayEvents.isEmpty();
        hostEventsBox.setVisible(showHostEvents);
        hostEventsBox.setManaged(showHostEvents);
        selectedDateLabel.setText(selectedDate.format(DATE_FORMAT)
                + "  ·  " + plansForDay.size() + " 项计划");
        updateActions();
    }

    private void updateActions() {
        boolean noneSelected = planList.getSelectionModel().getSelectedItem() == null;
        editPlanButton.setDisable(planBatchMode || noneSelected);
        deletePlanButton.setDisable(planBatchMode || noneSelected);
        int checked = checkedPlanIds.size();
        selectedPlanCountLabel.setText("已选 " + checked + " 项");
        batchCompleteButton.setDisable(checked == 0);
        batchPendingButton.setDisable(checked == 0);
        batchDeleteButton.setDisable(checked == 0);
        updatingPlanBatchSelection = true;
        int total = plansForDay.size();
        selectAllPlansBox.setDisable(total == 0);
        selectAllPlansBox.setIndeterminate(checked > 0 && checked < total);
        selectAllPlansBox.setSelected(total > 0 && checked == total);
        updatingPlanBatchSelection = false;
    }

    @FXML
    private void handleTogglePlanBatchMode() {
        setPlanBatchMode(planBatchModeButton.isSelected());
    }

    private void setPlanBatchMode(boolean active) {
        planBatchMode = active;
        planBatchModeButton.setSelected(active);
        planBatchModeButton.setText(active ? "退出批量" : "批量操作");
        planBatchBar.setVisible(active);
        planBatchBar.setManaged(active);
        checkedPlanIds.clear();
        planList.getSelectionModel().clearSelection();
        planList.refresh();
        updateActions();
    }

    private void handleSelectAllPlans() {
        if (updatingPlanBatchSelection) {
            return;
        }
        if (checkedPlanIds.size() < plansForDay.size()) {
            for (StudyPlan plan : plansForDay) {
                checkedPlanIds.add(plan.id());
            }
        } else {
            checkedPlanIds.clear();
        }
        planList.refresh();
        updateActions();
    }

    private void togglePlanChecked(StudyPlan plan, boolean checked) {
        if (checked) {
            checkedPlanIds.add(plan.id());
        } else {
            checkedPlanIds.remove(plan.id());
        }
        planList.refresh();
        updateActions();
    }

    @FXML
    private void handleBatchComplete() {
        handleBatchCompletion(true);
    }

    @FXML
    private void handleBatchPending() {
        handleBatchCompletion(false);
    }

    private void handleBatchCompletion(boolean completed) {
        if (checkedPlanIds.isEmpty()) {
            return;
        }
        try {
            int changed = 0;
            for (StudyPlan plan : plansForDay) {
                if (checkedPlanIds.contains(plan.id()) && plan.completed() != completed) {
                    planService.setCompleted(plan.id(), completed);
                    changed++;
                }
            }
            if (changed == 0) {
                return;
            }
            setPlanBatchMode(false);
            refresh();
        } catch (ValidationException | DataAccessException e) {
            showError(e.getMessage());
            refresh();
        }
    }

    @FXML
    private void handleBatchDelete() {
        if (checkedPlanIds.isEmpty()) {
            return;
        }
        int count = checkedPlanIds.size();
        boolean confirmed = ConfirmDialog.confirmDestructive(
                planRoot.getScene().getWindow(), stylesheets(), "删除计划",
                "删除选中的 " + count + " 项学习计划？",
                "计划图片会一并删除，且无法恢复。");
        if (!confirmed) {
            return;
        }
        try {
            int deleted = 0;
            for (StudyPlan plan : plansForDay) {
                if (checkedPlanIds.contains(plan.id()) && planService.delete(plan.id())) {
                    deleted++;
                }
            }
            if (deleted == 0) {
                showError("没有可删除的学习计划");
                return;
            }
            setPlanBatchMode(false);
            refresh();
        } catch (DataAccessException e) {
            showError(e.getMessage());
            refresh();
        }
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
        reloadHostCalendarForMonth(false);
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

    @FXML
    private void handleChooseIcsFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("选择本机日历 ICS 文件");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("iCalendar 文件 (*.ics)", "*.ics"));
        File file = chooser.showOpenDialog(
                planRoot.getScene() == null ? null : planRoot.getScene().getWindow());
        if (file == null) {
            return;
        }
        try {
            hostCalendarService.eventsBetween(
                    file.toPath(), month.atDay(1), month.atEndOfMonth());
            hostCalendarService.setSourceFile(file.toPath());
        } catch (IOException | RuntimeException e) {
            showError("无法读取本机日历",
                    e.getMessage() == null ? "请确认选择的是有效的 ICS 日历文件" : e.getMessage());
            return;
        }
        observedHostCalendar = null;
        observedModified = -1;
        observedSize = -1;
        observedHostMonth = null;
        reloadHostCalendarForMonth(true);
        rebuildCalendar();
        loadSelectedDay();
    }

    @FXML
    private void handleRefreshHostCalendar() {
        if (hostCalendarService.sourceFile().isEmpty()) {
            showError("本机日历", "请先选择 ICS 文件");
            return;
        }
        boolean changed = reloadHostCalendarForMonth(true);
        if (hostCalendarError != null) {
            if (changed) {
                rebuildCalendar();
                loadSelectedDay();
            }
            showError("无法读取本机日历", hostCalendarError);
            return;
        }
        if (changed) {
            rebuildCalendar();
            loadSelectedDay();
        }
    }

    @FXML
    private void handleClearHostCalendar() {
        hostCalendarService.clearSourceFile();
        observedHostCalendar = null;
        observedModified = -1;
        observedSize = -1;
        observedHostMonth = null;
        reloadHostCalendarForMonth(true);
        rebuildCalendar();
        loadSelectedDay();
    }

    private void pollHostCalendar() {
        if (month == null) {
            return;
        }
        if (reloadHostCalendarForMonth(false)) {
            rebuildCalendar();
            loadSelectedDay();
        }
    }

    private boolean reloadHostCalendarForMonth(boolean force) {
        Optional<Path> source = hostCalendarService.sourceFile();
        if (source.isEmpty()) {
            boolean changed = !hostEventsByDate.isEmpty();
            hostEventsByDate = Map.of();
            observedHostCalendar = null;
            observedModified = -1;
            observedSize = -1;
            observedHostMonth = null;
            hostCalendarError = null;
            updateHostCalendarTooltip();
            return changed;
        }
        Path file = source.get();
        try {
            long modified = Files.getLastModifiedTime(file).toMillis();
            long size = Files.size(file);
            if (!force && file.equals(observedHostCalendar)
                    && modified == observedModified && size == observedSize
                    && month.equals(observedHostMonth)) {
                return false;
            }
            List<CalendarEvent> events = hostCalendarService.eventsBetween(
                    file, month.atDay(1), month.atEndOfMonth());
            Map<LocalDate, List<CalendarEvent>> grouped = new LinkedHashMap<>();
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                List<CalendarEvent> dayEvents = events.stream()
                        .filter(event -> event.occursOn(date))
                        .sorted(EVENT_ORDER)
                        .toList();
                if (!dayEvents.isEmpty()) {
                    grouped.put(date, dayEvents);
                }
            }
            boolean changed = !grouped.equals(hostEventsByDate);
            hostEventsByDate = grouped;
            observedHostCalendar = file;
            observedModified = modified;
            observedSize = size;
            observedHostMonth = month;
            hostCalendarError = null;
            updateHostCalendarTooltip();
            return changed;
        } catch (IOException | RuntimeException e) {
            boolean changed = !hostEventsByDate.isEmpty();
            hostEventsByDate = Map.of();
            observedHostCalendar = file;
            observedModified = -1;
            observedSize = -1;
            observedHostMonth = month;
            hostCalendarError = e.getMessage() == null
                    ? e.getClass().getSimpleName() : e.getMessage();
            updateHostCalendarTooltip();
            return changed;
        }
    }

    private void updateHostCalendarTooltip() {
        String text;
        if (hostCalendarError != null) {
            text = "本机日历读取失败：" + hostCalendarError;
        } else {
            Optional<Path> source = hostCalendarService.sourceFile();
            text = source.map(path -> "本机日历：" + path.getFileName()
                            + "\n本机文件变化后自动同步")
                    .orElse("本机日历：选择 Outlook 或系统导出的 ICS 文件");
        }
        hostCalendarButton.setTooltip(new Tooltip(text));
    }

    private List<String> stylesheets() {
        return planRoot.getScene() == null
                ? List.of() : List.copyOf(planRoot.getScene().getStylesheets());
    }

    private void showError(String message) {
        showError("操作失败", message);
    }

    private void showError(String title, String message) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.ERROR, message);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.getDialogPane().getStylesheets().addAll(stylesheets());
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
        private final CheckBox batchCheck = new CheckBox();
        private final Button completedButton = new Button();
        private final Label conflictLabel = new Label("时间冲突");
        private final FlowPane imagePane = new FlowPane(8.0, 6.0);

        private PlanCell() {
            card.getStyleClass().add("plan-card");
            subject.getStyleClass().addAll("badge", "subject-badge");
            time.getStyleClass().add("plan-time");
            batchCheck.getStyleClass().add("batch-check");
            batchCheck.setFocusTraversable(false);
            batchCheck.setOnMouseClicked(MouseEvent::consume);
            batchCheck.setOnAction(event -> {
                StudyPlan item = getItem();
                if (item != null) {
                    togglePlanChecked(item, batchCheck.isSelected());
                }
            });
            completedButton.getStyleClass().add("plan-completed-toggle");
            completedButton.setFocusTraversable(false);
            completedButton.setOnAction(event -> {
                StudyPlan item = getItem();
                if (item != null) {
                    planList.getSelectionModel().select(item);
                    togglePlanCompleted(item, !item.completed());
                }
            });
            conflictLabel.getStyleClass().add("plan-conflict-badge");
            conflictLabel.setVisible(false);
            conflictLabel.setManaged(false);
            HBox.setHgrow(spacer, Priority.ALWAYS);
            top.setAlignment(Pos.CENTER_LEFT);
            top.getChildren().addAll(batchCheck, completedButton, subject, conflictLabel, spacer, time);
            title.getStyleClass().add("plan-title");
            title.setWrapText(true);
            content.getStyleClass().add("plan-content");
            content.setWrapText(true);
            imagePane.getStyleClass().add("plan-image-strip");
            imagePane.setVisible(false);
            imagePane.setManaged(false);
            card.getChildren().addAll(top, title, content, imagePane);
            setOnMouseClicked(event -> {
                StudyPlan item = getItem();
                if (item == null || isEmpty()) {
                    return;
                }
                if (planBatchMode) {
                    togglePlanChecked(item, !checkedPlanIds.contains(item.id()));
                    event.consume();
                } else if (event.getClickCount() == 2) {
                    openEdit(item);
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
            completedButton.setText(item.completed() ? "已完成" : "标记完成");
            completedButton.getStyleClass().remove("completed");
            if (item.completed()) {
                completedButton.getStyleClass().add("completed");
            }
            completedButton.setTooltip(new Tooltip(
                    item.completed() ? "点击取消完成" : "点击标记完成"));
            batchCheck.setVisible(planBatchMode);
            batchCheck.setManaged(planBatchMode);
            batchCheck.setSelected(planBatchMode && checkedPlanIds.contains(item.id()));
            completedButton.setVisible(!planBatchMode);
            completedButton.setManaged(!planBatchMode);
            card.getStyleClass().remove("batch-selected");
            if (planBatchMode && checkedPlanIds.contains(item.id())) {
                card.getStyleClass().add("batch-selected");
            }
            card.getStyleClass().remove("completed");
            if (item.completed()) {
                card.getStyleClass().add("completed");
            }
            List<StudyPlan> conflicts = conflictsByPlan.getOrDefault(item.id(), List.of());
            boolean conflictsExist = !conflicts.isEmpty();
            conflictLabel.setVisible(conflictsExist);
            conflictLabel.setManaged(conflictsExist);
            if (conflictsExist) {
                conflictLabel.setTooltip(new Tooltip("与以下计划时间重叠：" + conflicts.stream()
                        .map(StudyPlan::title).reduce((left, right) -> left + "、" + right)
                        .orElse("")));
            }
            boolean hasContent = item.content() != null && !item.content().isBlank();
            content.setText(hasContent ? item.content() : "");
            content.setVisible(hasContent);
            content.setManaged(hasContent);
            imagePane.getChildren().clear();
            List<StudyPlanImage> images = imagesByPlan.getOrDefault(item.id(), List.of());
            boolean hasImages = !images.isEmpty();
            imagePane.setVisible(hasImages);
            imagePane.setManaged(hasImages);
            for (int i = 0; i < images.size(); i++) {
                StudyPlanImage stored = images.get(i);
                ImageView preview = new ImageView(
                        new Image(new ByteArrayInputStream(stored.data())));
                preview.setFitWidth(82.0);
                preview.setFitHeight(58.0);
                preview.setPreserveRatio(true);
                preview.setSmooth(true);
                preview.setCursor(Cursor.HAND);
                preview.getStyleClass().add("plan-image-thumb");
                Tooltip.install(preview, new Tooltip("点击查看图片"));
                int index = i;
                preview.setOnMouseClicked(event -> openPlanImages(images, index));
                imagePane.getChildren().add(preview);
            }
            setGraphic(card);
        }
    }

    private void openPlanImages(List<StudyPlanImage> images, int index) {
        List<QuestionImage> viewerImages = images.stream()
                .map(StudyPlanImage::asQuestionImage)
                .toList();
        ImageViewer.showAll(
                planRoot.getScene() == null ? null : planRoot.getScene().getWindow(),
                viewerImages, index, stylesheets());
    }

    private void togglePlanCompleted(StudyPlan plan, boolean completed) {
        try {
            planService.setCompleted(plan.id(), completed);
            refresh();
        } catch (ValidationException | DataAccessException e) {
            showError(e.getMessage());
            refresh();
        }
    }

    private final class HostEventCell extends ListCell<CalendarEvent> {
        private final VBox card = new VBox(3.0);
        private final HBox top = new HBox(8.0);
        private final Label title = new Label();
        private final Label badge = new Label("本机");
        private final Label meta = new Label();

        private HostEventCell() {
            card.getStyleClass().add("host-event-card");
            title.getStyleClass().add("host-event-title");
            title.setWrapText(true);
            HBox.setHgrow(title, Priority.ALWAYS);
            badge.getStyleClass().add("host-event-badge");
            top.setAlignment(Pos.CENTER_LEFT);
            top.getChildren().addAll(title, badge);
            meta.getStyleClass().add("host-event-meta");
            meta.setWrapText(true);
            card.getChildren().addAll(top, meta);
        }

        @Override
        protected void updateItem(CalendarEvent item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            title.setText(item.summary());
            String location = item.location() == null ? "" : item.location().strip();
            meta.setText(item.timeText() + (location.isEmpty() ? "" : " · " + location));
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
