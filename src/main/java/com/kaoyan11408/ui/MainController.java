package com.kaoyan11408.ui;

import com.kaoyan11408.AppContext;
import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.repository.JdbcStatisticsRepository;
import com.kaoyan11408.service.HolidayService;
import com.kaoyan11408.service.HostCalendarService;
import com.kaoyan11408.service.StatisticsService;
import com.kaoyan11408.viewmodel.QuestionBankViewModel;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Alert;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class MainController {
    private static final double WINDOW_RESIZE_MARGIN = 6.0;
    private static final int RESIZE_LEFT = 1;
    private static final int RESIZE_TOP = 2;
    private static final int RESIZE_RIGHT = 4;
    private static final int RESIZE_BOTTOM = 8;
    private final AppContext context;

    @FXML
    private BorderPane root;
    @FXML
    private StackPane contentPane;
    @FXML
    private Label pageTitleLabel;
    @FXML
    private Button countdownButton;
    @FXML
    private Button navTodayButton;
    @FXML
    private Button navPlanButton;
    @FXML
    private Button navQuestionBankButton;
    @FXML
    private Button navNotebookButton;
    @FXML
    private Button navQuickWriteButton;
    @FXML
    private Button navReviewButton;
    @FXML
    private Button navPomodoroButton;
    @FXML
    private Button navStatsButton;
    @FXML
    private HBox windowChrome;
    @FXML
    private Button windowMinimizeButton;
    @FXML
    private Button windowMaximizeButton;
    @FXML
    private Button windowCloseButton;

    private List<Button> navButtons;
    private Node questionBankView;
    private Node notebookView;
    private Node quickWriteView;
    private Node todayView;
    private Node reviewView;
    private Node historyView;
    private Node planView;
    private Node pomodoroView;
    private Node statisticsView;
    private TodayController todayController;
    private NotebookController notebookController;
    private QuickNoteController quickWriteController;
    private ReviewController reviewController;
    private ReviewHistoryController historyController;
    private PlanController planController;
    private PomodoroController pomodoroController;
    private StatisticsController statisticsController;
    private StatisticsService statisticsService;
    private final Tooltip countdownTooltip = new Tooltip();
    private double windowDragOffsetX;
    private double windowDragOffsetY;
    private int resizeEdges;
    private double resizeStartScreenX;
    private double resizeStartScreenY;
    private double resizeStartX;
    private double resizeStartY;
    private double resizeStartWidth;
    private double resizeStartHeight;

    public MainController(AppContext context) {
        this.context = context;
    }

    @FXML
    private void initialize() {
        navButtons = List.of(navTodayButton, navPlanButton, navQuestionBankButton,
                navNotebookButton, navQuickWriteButton,
                navReviewButton, navPomodoroButton, navStatsButton);
        setIcon(navTodayButton, FontAwesomeSolid.CALENDAR_DAY, "nav-icon");
        setIcon(navPlanButton, FontAwesomeSolid.CALENDAR_ALT, "nav-icon");
        setIcon(navQuestionBankButton, FontAwesomeSolid.BOOK_OPEN, "nav-icon");
        setIcon(navNotebookButton, FontAwesomeSolid.BOOK, "nav-icon");
        setIcon(navQuickWriteButton, FontAwesomeSolid.PEN_ALT, "nav-icon");
        setIcon(navReviewButton, FontAwesomeSolid.SYNC_ALT, "nav-icon");
        setIcon(navPomodoroButton, FontAwesomeSolid.HOURGLASS_HALF, "nav-icon");
        setIcon(navStatsButton, FontAwesomeSolid.CHART_BAR, "nav-icon");
        setIcon(countdownButton, FontAwesomeSolid.CLOCK, "countdown-icon");
        countdownButton.setTooltip(countdownTooltip);
        setIcon(windowMinimizeButton, FontAwesomeSolid.WINDOW_MINIMIZE, "window-control-icon");
        setIcon(windowMaximizeButton, FontAwesomeSolid.WINDOW_MAXIMIZE, "window-control-icon");
        setIcon(windowCloseButton, FontAwesomeSolid.TIMES, "window-control-icon");
        installWindowBehavior();

        QuestionBankViewModel questionBankViewModel =
                new QuestionBankViewModel(context.questionService(), context.appState());
        questionBankView = loadView(
                "/fxml/QuestionBankView.fxml",
                new QuestionBankController(questionBankViewModel, context.questionService())
        );
        notebookController = new NotebookController(context.noteService());
        notebookView = loadView("/fxml/NotebookView.fxml", notebookController);
        quickWriteController = new QuickNoteController(context.noteService());
        quickWriteView = loadView("/fxml/QuickWriteView.fxml", quickWriteController);
        HolidayService holidayService = HolidayService.loadDefault();
        todayController = new TodayController(
                context.reviewService(), context.questionService(), context.appState(),
                context.studyPlanService(), context.studyLogService(),
                this::showReviewSession, this::showReviewHistory);
        todayView = loadView("/fxml/TodayView.fxml", todayController);
        reviewController = new ReviewController(
                context.reviewService(), context.questionService(), context.appState(),
                context.studyPlanService(), this::showToday);
        reviewView = loadView("/fxml/ReviewView.fxml", reviewController);
        historyController = new ReviewHistoryController(
                context.reviewService(), context.questionService(), holidayService,
                context.studyPlanService());
        historyView = loadView("/fxml/ReviewHistoryView.fxml", historyController);
        planController = new PlanController(context.studyPlanService(), holidayService,
                new HostCalendarService(context.settingsRepository()));
        planView = loadView("/fxml/PlanView.fxml", planController);
        pomodoroController = new PomodoroController(context.studyLogService());
        pomodoroView = loadView("/fxml/PomodoroView.fxml", pomodoroController);
        statisticsService = new StatisticsService(
                new JdbcStatisticsRepository(context.database()), Clock.systemDefaultZone());
        statisticsController = new StatisticsController(
                statisticsService, context.studyPlanService(), context.settingsRepository());
        statisticsView = loadView("/fxml/StatisticsView.fxml", statisticsController);
        context.appState().revisionProperty().addListener((obs, oldValue, newValue) -> {
            refreshCountdown();
            recordStatisticsSnapshot();
        });
        recordStatisticsSnapshot();
        refreshCountdown();
        showQuestionBank();
    }

    private Node loadView(String resource, Object controller) {
        FXMLLoader loader = new FXMLLoader(MainController.class.getResource(resource));
        loader.setController(controller);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new IllegalStateException("无法加载界面：" + resource, e);
        }
    }

    private static void setIcon(Button button, FontAwesomeSolid icon, String styleClass) {
        FontIcon fontIcon = new FontIcon(icon);
        fontIcon.setIconSize(14);
        fontIcon.getStyleClass().add(styleClass);
        button.setGraphic(fontIcon);
    }

    private void installWindowBehavior() {
        windowChrome.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() != MouseButton.PRIMARY
                    || fromWindowControl(event.getTarget())) {
                return;
            }
            Stage stage = windowStage();
            if (stage == null) {
                return;
            }
            if (event.getClickCount() == 2) {
                setWindowMaximized(stage, !stage.isMaximized());
                event.consume();
                return;
            }
            if (stage.isMaximized()) {
                return;
            }
            windowDragOffsetX = event.getScreenX() - stage.getX();
            windowDragOffsetY = event.getScreenY() - stage.getY();
            event.consume();
        });
        windowChrome.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (!event.isPrimaryButtonDown() || fromWindowControl(event.getTarget())) {
                return;
            }
            Stage stage = windowStage();
            if (stage == null || stage.isMaximized()) {
                return;
            }
            stage.setX(event.getScreenX() - windowDragOffsetX);
            stage.setY(event.getScreenY() - windowDragOffsetY);
            event.consume();
        });
        root.addEventFilter(MouseEvent.MOUSE_PRESSED, this::beginWindowResize);
        root.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::continueWindowResize);
        root.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            if (resizeEdges != 0) {
                resizeEdges = 0;
                event.consume();
            }
        });
    }

    private Stage windowStage() {
        if (windowChrome.getScene() == null) {
            return null;
        }
        Window window = windowChrome.getScene().getWindow();
        return window instanceof Stage stage ? stage : null;
    }

    private boolean fromWindowControl(Object target) {
        Node node = target instanceof Node candidate ? candidate : null;
        while (node != null && node != windowChrome) {
            if (node instanceof ButtonBase) {
                return true;
            }
            node = node.getParent();
        }
        return false;
    }

    private void beginWindowResize(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        Stage stage = windowStage();
        if (stage == null || stage.isMaximized()) {
            resizeEdges = 0;
            return;
        }
        resizeEdges = resizeEdgesAt(event.getScreenX(), event.getScreenY(), stage);
        if (resizeEdges == 0) {
            return;
        }
        resizeStartScreenX = event.getScreenX();
        resizeStartScreenY = event.getScreenY();
        resizeStartX = stage.getX();
        resizeStartY = stage.getY();
        resizeStartWidth = stage.getWidth();
        resizeStartHeight = stage.getHeight();
        event.consume();
    }

    private void continueWindowResize(MouseEvent event) {
        if (resizeEdges == 0) {
            return;
        }
        Stage stage = windowStage();
        if (stage == null) {
            resizeEdges = 0;
            return;
        }
        double dx = event.getScreenX() - resizeStartScreenX;
        double dy = event.getScreenY() - resizeStartScreenY;
        double minWidth = stage.getMinWidth() > 0.0 ? stage.getMinWidth() : 0.0;
        double minHeight = stage.getMinHeight() > 0.0 ? stage.getMinHeight() : 0.0;
        double x = resizeStartX;
        double y = resizeStartY;
        double width = resizeStartWidth;
        double height = resizeStartHeight;
        if ((resizeEdges & RESIZE_LEFT) != 0) {
            x = Math.min(resizeStartX + dx, resizeStartX + resizeStartWidth - minWidth);
            width = resizeStartWidth - (x - resizeStartX);
        }
        if ((resizeEdges & RESIZE_RIGHT) != 0) {
            width = Math.max(minWidth, resizeStartWidth + dx);
        }
        if ((resizeEdges & RESIZE_TOP) != 0) {
            y = Math.min(resizeStartY + dy, resizeStartY + resizeStartHeight - minHeight);
            height = resizeStartHeight - (y - resizeStartY);
        }
        if ((resizeEdges & RESIZE_BOTTOM) != 0) {
            height = Math.max(minHeight, resizeStartHeight + dy);
        }
        stage.setX(x);
        stage.setY(y);
        stage.setWidth(width);
        stage.setHeight(height);
        event.consume();
    }

    private static int resizeEdgesAt(double screenX, double screenY, Stage stage) {
        int edges = 0;
        if (screenX <= stage.getX() + WINDOW_RESIZE_MARGIN) {
            edges |= RESIZE_LEFT;
        } else if (screenX >= stage.getX() + stage.getWidth() - WINDOW_RESIZE_MARGIN) {
            edges |= RESIZE_RIGHT;
        }
        if (screenY <= stage.getY() + WINDOW_RESIZE_MARGIN) {
            edges |= RESIZE_TOP;
        } else if (screenY >= stage.getY() + stage.getHeight() - WINDOW_RESIZE_MARGIN) {
            edges |= RESIZE_BOTTOM;
        }
        return edges;
    }

    private void setWindowMaximized(Stage stage, boolean maximized) {
        if (stage.isMaximized() != maximized) {
            stage.setMaximized(maximized);
        }
        setIcon(windowMaximizeButton,
                stage.isMaximized() ? FontAwesomeSolid.WINDOW_RESTORE
                        : FontAwesomeSolid.WINDOW_MAXIMIZE,
                "window-control-icon");
    }

    @FXML
    private void minimizeWindow() {
        Stage stage = windowStage();
        if (stage != null) {
            stage.setIconified(true);
        }
    }

    @FXML
    private void toggleMaximizeWindow() {
        Stage stage = windowStage();
        if (stage != null) {
            setWindowMaximized(stage, !stage.isMaximized());
        }
    }

    @FXML
    private void closeWindow() {
        Stage stage = windowStage();
        if (stage == null) {
            return;
        }
        if (contentPane.getChildren().isEmpty() || confirmLeaveCurrentPage(null)) {
            stage.close();
        }
    }

    private void refreshCountdown() {
        Optional<LocalDate> date = context.countdownService().examDate();
        Optional<String> text = context.countdownService().countdownText();
        if (text.isPresent() && date.isPresent()) {
            countdownButton.setText(text.get());
            countdownTooltip.setText("考试日期：" + date.get() + "，点击修改");
        } else {
            countdownButton.setText("设置考试日期");
            countdownTooltip.setText("点击设置考研日期");
        }
    }

    @FXML
    private void editExamDate() {
        Dialog<LocalDate> dialog = new Dialog<>();
        Window owner = root.getScene() == null ? null : root.getScene().getWindow();
        dialog.setTitle("考试日期");
        ButtonType saveType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        DatePicker picker = new DatePicker(context.countdownService().examDate().orElse(null));
        picker.setPrefWidth(230.0);
        Label label = new Label("考试日期");
        label.getStyleClass().add("field-label");
        VBox content = new VBox(9.0, label, picker);
        content.setPadding(new Insets(18.0, 20.0, 10.0, 20.0));
        dialog.getDialogPane().setContent(content);
        if (root.getScene() != null) {
            dialog.getDialogPane().getStylesheets().addAll(root.getScene().getStylesheets());
        }
        Node saveButton = dialog.getDialogPane().lookupButton(saveType);
        saveButton.disableProperty().bind(picker.valueProperty().isNull());
        dialog.setResultConverter(button -> button == saveType ? picker.getValue() : null);
        ChildWindowSupport.showAndWait(dialog).ifPresent(date -> {
            try {
                context.countdownService().setExamDate(date);
                context.appState().markDataChanged();
            } catch (DataAccessException e) {
                Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
                alert.setHeaderText(null);
                alert.setTitle("保存失败");
                ChildWindowSupport.showAndWait(alert);
                refreshCountdown();
            }
        });
    }

    private void setActive(Button activeButton, String title, Node page) {
        pageTitleLabel.setText(title);
        for (Button button : navButtons) {
            button.getStyleClass().remove("active");
        }
        activeButton.getStyleClass().add("active");
        contentPane.getChildren().setAll(page);
    }

    private boolean confirmLeaveCurrentPage(Node target) {
        if (contentPane.getChildren().isEmpty()) {
            return true;
        }
        Node current = contentPane.getChildren().getFirst();
        if (current == target) {
            return true;
        }
        if (current == notebookView) {
            return notebookController.confirmLeave();
        }
        if (current == quickWriteView) {
            return quickWriteController.confirmLeave();
        }
        return true;
    }

    @FXML
    private void showToday() {
        if (!confirmLeaveCurrentPage(todayView)) {
            return;
        }
        todayController.refresh();
        setActive(navTodayButton, "今日", todayView);
    }

    @FXML
    private void showQuestionBank() {
        if (!confirmLeaveCurrentPage(questionBankView)) {
            return;
        }
        setActive(navQuestionBankButton, "错题本", questionBankView);
    }

    @FXML
    private void showNotebook() {
        if (contentPane.getChildren().contains(notebookView)) {
            return;
        }
        if (!confirmLeaveCurrentPage(notebookView)) {
            return;
        }
        notebookController.refresh();
        setActive(navNotebookButton, "笔记本", notebookView);
    }

    @FXML
    private void showQuickWrite() {
        if (contentPane.getChildren().contains(quickWriteView)) {
            return;
        }
        if (!confirmLeaveCurrentPage(quickWriteView)) {
            return;
        }
        quickWriteController.refresh();
        setActive(navQuickWriteButton, "随心写", quickWriteView);
    }

    @FXML
    private void showPlan() {
        if (!confirmLeaveCurrentPage(planView)) {
            return;
        }
        planController.refresh();
        setActive(navPlanButton, "计划", planView);
    }

    @FXML
    private void showReview() {
        showReviewHistory();
    }

    private void showReviewHistory() {
        if (!confirmLeaveCurrentPage(historyView)) {
            return;
        }
        historyController.refresh();
        setActive(navReviewButton, "复习", historyView);
    }

    private void showReviewSession() {
        if (!confirmLeaveCurrentPage(reviewView)) {
            return;
        }
        reviewController.refresh();
        setActive(navReviewButton, "复习", reviewView);
    }

    @FXML
    private void showPomodoro() {
        if (!confirmLeaveCurrentPage(pomodoroView)) {
            return;
        }
        pomodoroController.refreshTodayStats();
        setActive(navPomodoroButton, "番茄钟", pomodoroView);
    }

    @FXML
    private void showStats() {
        if (!confirmLeaveCurrentPage(statisticsView)) {
            return;
        }
        statisticsController.refresh();
        setActive(navStatsButton, "统计", statisticsView);
    }

    private void recordStatisticsSnapshot() {
        try {
            statisticsService.recordTodaySnapshot();
        } catch (DataAccessException ignored) {
            // 统计快照失败不应影响其他主流程；进入统计页时会再次尝试。
        }
    }

    private static Node placeholder(String title, String text) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("placeholder-title");
        Label textLabel = new Label(text);
        textLabel.getStyleClass().add("placeholder-text");
        VBox card = new VBox(8, titleLabel, textLabel);
        card.getStyleClass().add("placeholder-card");
        card.setMaxWidth(560);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        return new StackPane(card);
    }
}
