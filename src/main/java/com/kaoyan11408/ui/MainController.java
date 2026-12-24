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
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Alert;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Window;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class MainController {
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
    private Button navReviewButton;
    @FXML
    private Button navPomodoroButton;
    @FXML
    private Button navStatsButton;

    private List<Button> navButtons;
    private Node questionBankView;
    private Node todayView;
    private Node reviewView;
    private Node historyView;
    private Node planView;
    private Node pomodoroView;
    private Node statisticsView;
    private TodayController todayController;
    private ReviewController reviewController;
    private ReviewHistoryController historyController;
    private PlanController planController;
    private PomodoroController pomodoroController;
    private StatisticsController statisticsController;
    private StatisticsService statisticsService;
    private final Tooltip countdownTooltip = new Tooltip();

    public MainController(AppContext context) {
        this.context = context;
    }

    @FXML
    private void initialize() {
        navButtons = List.of(navTodayButton, navPlanButton, navQuestionBankButton,
                navReviewButton, navPomodoroButton, navStatsButton);
        setIcon(navTodayButton, FontAwesomeSolid.CALENDAR_DAY, "nav-icon");
        setIcon(navPlanButton, FontAwesomeSolid.CALENDAR_ALT, "nav-icon");
        setIcon(navQuestionBankButton, FontAwesomeSolid.BOOK_OPEN, "nav-icon");
        setIcon(navReviewButton, FontAwesomeSolid.SYNC_ALT, "nav-icon");
        setIcon(navPomodoroButton, FontAwesomeSolid.HOURGLASS_HALF, "nav-icon");
        setIcon(navStatsButton, FontAwesomeSolid.CHART_BAR, "nav-icon");
        setIcon(countdownButton, FontAwesomeSolid.CLOCK, "countdown-icon");
        countdownButton.setTooltip(countdownTooltip);

        QuestionBankViewModel questionBankViewModel =
                new QuestionBankViewModel(context.questionService(), context.appState());
        questionBankView = loadView(
                "/fxml/QuestionBankView.fxml",
                new QuestionBankController(questionBankViewModel, context.questionService())
        );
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

    @FXML
    private void showToday() {
        todayController.refresh();
        setActive(navTodayButton, "今日", todayView);
    }

    @FXML
    private void showQuestionBank() {
        setActive(navQuestionBankButton, "错题本", questionBankView);
    }

    @FXML
    private void showPlan() {
        planController.refresh();
        setActive(navPlanButton, "计划", planView);
    }

    @FXML
    private void showReview() {
        showReviewHistory();
    }

    private void showReviewHistory() {
        historyController.refresh();
        setActive(navReviewButton, "复习", historyView);
    }

    private void showReviewSession() {
        reviewController.refresh();
        setActive(navReviewButton, "复习", reviewView);
    }

    @FXML
    private void showPomodoro() {
        pomodoroController.refreshTodayStats();
        setActive(navPomodoroButton, "番茄钟", pomodoroView);
    }

    @FXML
    private void showStats() {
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
