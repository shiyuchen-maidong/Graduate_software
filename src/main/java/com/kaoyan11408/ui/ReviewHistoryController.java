package com.kaoyan11408.ui;

import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.ReviewLogDetail;
import com.kaoyan11408.service.HolidayService;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.ReviewService;
import com.kaoyan11408.service.StudyPlanService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 嵌入在主工作区的复习记录：月历、每日题数与当天复习记录。 */
public final class ReviewHistoryController {
    private static final DateTimeFormatter DETAIL_DATE =
            DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA);

    private final ReviewService reviewService;
    private final QuestionService questionService;
    private final HolidayService holidayService;
    private final StudyPlanService planService;
    private final ObservableList<ReviewLogDetail> rows = FXCollections.observableArrayList();
    private Map<LocalDate, Integer> counts = Map.of();
    private YearMonth month;
    private LocalDate selected;

    @FXML
    private BorderPane historyRoot;
    @FXML
    private Label historyMonthLabel;
    @FXML
    private GridPane reviewCalendarGrid;
    @FXML
    private Label historyDetailTitle;
    @FXML
    private ListView<ReviewLogDetail> historyList;
    @FXML
    private TodayPlanProgressPane reviewPlanProgress;

    public ReviewHistoryController(ReviewService reviewService, QuestionService questionService,
                                   HolidayService holidayService, StudyPlanService planService) {
        this.reviewService = reviewService;
        this.questionService = questionService;
        this.holidayService = holidayService;
        this.planService = planService;
    }

    @FXML
    private void initialize() {
        historyList.setItems(rows);
        Label placeholder = new Label("当天没有复习记录");
        placeholder.getStyleClass().add("list-placeholder");
        historyList.setPlaceholder(placeholder);
        historyList.setCellFactory(list -> new ReviewLogCell(this::openDetail));
        reviewPlanProgress.setCompact(true);
        reviewPlanProgress.configure(planService);
    }

    public void refresh() {
        LocalDate today = reviewService.today();
        reviewPlanProgress.refresh();
        month = YearMonth.from(today);
        selected = today;
        counts = reviewService.reviewCountsByDate();
        rebuildCalendar();
        refreshDetails();
    }

    private void rebuildCalendar() {
        historyMonthLabel.setText(month.getYear() + "年" + month.getMonthValue() + "月");
        Map<LocalDate, MonthCalendarRenderer.Mark> marks = new HashMap<>();
        for (Map.Entry<LocalDate, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > 0) {
                marks.put(entry.getKey(), new MonthCalendarRenderer.Mark(
                        entry.getValue() + "题", "has-review",
                        entry.getValue() + " 道复习记录"));
            }
        }
        MonthCalendarRenderer.render(reviewCalendarGrid, month, selected, reviewService.today(),
                marks, Map.of(), holidayService, "historyDay", date -> {
                    selected = date;
                    rebuildCalendar();
                    refreshDetails();
                });
    }

    private void refreshDetails() {
        List<ReviewLogDetail> dayRows = reviewService.reviewDetailsOn(selected);
        rows.setAll(dayRows);
        historyDetailTitle.setText(selected.format(DETAIL_DATE)
                + "  ·  已复习 " + dayRows.size() + " 题");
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
        if (selected == null || !YearMonth.from(selected).equals(month)) {
            selected = month.atDay(1);
        }
        rebuildCalendar();
        refreshDetails();
    }

    @FXML
    private void handleToday() {
        LocalDate today = reviewService.today();
        month = YearMonth.from(today);
        selected = today;
        rebuildCalendar();
        refreshDetails();
    }

    private void openDetail(Question question) {
        List<String> styles = historyRoot.getScene() == null
                ? List.of() : List.copyOf(historyRoot.getScene().getStylesheets());
        QuestionDetailDialog.show(
                historyRoot.getScene() == null ? null : historyRoot.getScene().getWindow(),
                questionService, question, styles);
    }
}
