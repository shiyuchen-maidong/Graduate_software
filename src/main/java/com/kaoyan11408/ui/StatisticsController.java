package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.repository.SettingsRepository;
import com.kaoyan11408.service.StatisticsService;
import com.kaoyan11408.service.StatisticsService.DailyPoint;
import com.kaoyan11408.service.StatisticsService.Summary;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.StudyPlanProgress;
import com.kaoyan11408.service.StudyPlanService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 统计页：今日快照、今日指标、分科指标与可自选的每日折线图。 */
public final class StatisticsController {
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("M/d");
    private static final List<String> RANGES = List.of("近7天", "近30天", "近90天");
    private static final String VISIBLE_CHARTS_KEY = "stats_visible_charts";
    private static final Set<String> DEFAULT_CHARTS = Set.of("question", "accuracy", "planRate");
    private static final List<ChartOption> CHART_OPTIONS = List.of(
            new ChartOption("question", "错题数量"),
            new ChartOption("review", "到期与复习"),
            new ChartOption("cumulative", "累计复习"),
            new ChartOption("checkin", "打卡次数"),
            new ChartOption("minutes", "学习分钟"),
            new ChartOption("accuracy", "正确率"),
            new ChartOption("planCounts", "计划完成数量"),
            new ChartOption("planRate", "计划完成率")
    );

    private final StatisticsService statisticsService;
    private final StudyPlanService planService;
    private final SettingsRepository settingsRepository;
    private final Map<String, ToggleButton> chartToggles = new LinkedHashMap<>();
    private List<StudyPlan> allPlans = List.of();

    @FXML
    private BorderPane statsRoot;
    @FXML
    private ComboBox<String> rangeBox;
    @FXML
    private FlowPane chartSelector;
    @FXML
    private Label totalQuestionsValue;
    @FXML
    private Label dueTodayValue;
    @FXML
    private Label reviewsTodayValue;
    @FXML
    private Label totalReviewsValue;
    @FXML
    private Label accuracyTodayValue;
    @FXML
    private Label checkinsTodayValue;
    @FXML
    private Label minutesTodayValue;
    @FXML
    private Label todayPlanCompletionValue;
    @FXML
    private Label todayPlanRateValue;
    @FXML
    private Label todayPlanOnTimeValue;
    @FXML
    private Label todayPlanLateValue;
    @FXML
    private VBox questionSubjectsBox;
    @FXML
    private VBox minutesSubjectsBox;
    @FXML
    private VBox accuracySubjectsBox;
    @FXML
    private FlowPane chartsPane;

    public StatisticsController(StatisticsService statisticsService, StudyPlanService planService,
                                SettingsRepository settingsRepository) {
        this.statisticsService = statisticsService;
        this.planService = planService;
        this.settingsRepository = settingsRepository;
    }

    @FXML
    private void initialize() {
        rangeBox.setItems(FXCollections.observableArrayList(RANGES));
        rangeBox.setValue(RANGES.getFirst());
        rangeBox.setOnAction(event -> refreshCharts());
        Set<String> visible = loadVisibleCharts();
        for (ChartOption option : CHART_OPTIONS) {
            ToggleButton box = new ToggleButton(option.label());
            box.setId("chartToggle-" + option.id());
            box.getStyleClass().add("chart-toggle");
            box.setSelected(visible.contains(option.id()));
            box.setOnAction(event -> {
                saveVisibleCharts();
                refreshCharts();
            });
            chartToggles.put(option.id(), box);
            chartSelector.getChildren().add(box);
        }
    }

    private Set<String> loadVisibleCharts() {
        Optional<String> saved = settingsRepository.find(VISIBLE_CHARTS_KEY);
        if (saved.isEmpty()) {
            return new LinkedHashSet<>(DEFAULT_CHARTS);
        }
        Set<String> valid = CHART_OPTIONS.stream().map(ChartOption::id).collect(Collectors.toSet());
        return Arrays.stream(saved.get().split(","))
                .map(String::strip)
                .filter(valid::contains)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private void saveVisibleCharts() {
        String value = CHART_OPTIONS.stream()
                .filter(option -> chartToggles.get(option.id()).isSelected())
                .map(ChartOption::id)
                .collect(Collectors.joining(","));
        try {
            settingsRepository.save(VISIBLE_CHARTS_KEY, value);
        } catch (DataAccessException ignored) {
            // 图表选择保存失败不应影响页面展示。
        }
    }

    private Set<String> selectedCharts() {
        return CHART_OPTIONS.stream()
                .filter(option -> chartToggles.get(option.id()).isSelected())
                .map(ChartOption::id)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public void refresh() {
        if (statisticsService == null) {
            return;
        }
        statisticsService.recordTodaySnapshot();
        allPlans = planService.allPlans();
        Summary summary = statisticsService.summary();
        totalQuestionsValue.setText(Integer.toString(summary.totalQuestions()));
        dueTodayValue.setText(Integer.toString(summary.dueToday()));
        reviewsTodayValue.setText(Integer.toString(summary.reviewsToday()));
        totalReviewsValue.setText(Integer.toString(summary.totalReviews()));
        accuracyTodayValue.setText(formatAccuracy(summary.overallAccuracyToday()));
        checkinsTodayValue.setText(Integer.toString(summary.checkinsToday()));
        minutesTodayValue.setText(Integer.toString(summary.minutesToday()));
        fillSubjectValues(questionSubjectsBox, "questionSubjectValue",
                summary.questionsBySubject(), value -> String.valueOf(value));
        fillSubjectValues(minutesSubjectsBox, "minutesSubjectValue",
                summary.minutesBySubject(), value -> String.valueOf(value));
        fillSubjectValues(accuracySubjectsBox, "accuracySubjectValue",
                summary.accuracyBySubject(), StatisticsController::formatAccuracy);
        LocalDate today = statisticsService.today();
        StudyPlanProgress.CompletionSummary planSummary =
                StudyPlanProgress.completedSummary(allPlans.stream()
                        .filter(plan -> plan.planDate().equals(today)).toList());
        todayPlanCompletionValue.setText(planSummary.completed() + " / " + planSummary.total());
        todayPlanRateValue.setText(formatAccuracy(planSummary.completionRate()));
        todayPlanOnTimeValue.setText(Integer.toString(planSummary.onTime()));
        todayPlanLateValue.setText(Integer.toString(planSummary.late()));
        refreshCharts();
    }

    private void refreshCharts() {
        if (statisticsService == null) {
            return;
        }
        int days = switch (rangeBox.getValue() == null ? RANGES.getFirst() : rangeBox.getValue()) {
            case "近30天" -> 30;
            case "近90天" -> 90;
            default -> 7;
        };
        LocalDate end = statisticsService.today();
        LocalDate start = end.minusDays(days - 1L);
        List<DailyPoint> points = statisticsService.daily(start, end);
        List<StudyPlanProgress.DayCompletion> planDays =
                StudyPlanProgress.dailyCompletion(allPlans, start, end);
        Set<String> selected = selectedCharts();
        chartsPane.getChildren().clear();
        if (selected.isEmpty()) {
            Label hint = new Label("请选择要显示的图表");
            hint.setId("chartEmptyHint");
            hint.getStyleClass().add("chart-empty-hint");
            chartsPane.getChildren().add(hint);
            return;
        }
        for (String chartId : selected) {
            switch (chartId) {
                case "question" -> chartsPane.getChildren().add(
                        chartCard("错题数量趋势", buildQuestionChart(points)));
                case "review" -> chartsPane.getChildren().add(
                        chartCard("每日到期与复习次数", buildReviewChart(points)));
                case "cumulative" -> chartsPane.getChildren().add(
                        chartCard("累计复习次数", buildCumulativeChart(points)));
                case "checkin" -> chartsPane.getChildren().add(
                        chartCard("每日打卡次数", buildCheckinChart(points)));
                case "minutes" -> chartsPane.getChildren().add(
                        chartCard("每日学习分钟", buildMinutesChart(points)));
                case "accuracy" -> chartsPane.getChildren().add(
                        chartCard("每日正确率", buildAccuracyChart(points)));
                case "planCounts" -> chartsPane.getChildren().add(
                        chartCard("每日计划完成数量", buildPlanCountsChart(planDays)));
                case "planRate" -> chartsPane.getChildren().add(
                        chartCard("每日计划完成率", buildPlanRateChart(planDays)));
                default -> {
                }
            }
        }
    }

    private static LineChart<String, Number> buildQuestionChart(List<DailyPoint> points) {
        LineChart<String, Number> chart = chart("chartQuestionTrend", "错题数");
        addSeries(chart, points, "错题总数", point -> toNumber(point.totalQuestions()));
        for (String subject : StudyConstants.SUBJECTS) {
            addSeries(chart, points, subject,
                    point -> point.questionsBySubject().containsKey(subject)
                            ? toNumber(point.questionsBySubject().get(subject)) : null);
        }
        fixAxis(chart, 1.0);
        return chart;
    }

    private static LineChart<String, Number> buildReviewChart(List<DailyPoint> points) {
        LineChart<String, Number> chart = chart("chartReviewTrend", "次数");
        addSeries(chart, points, "每日到期", point -> toNumber(point.dueQuestions()));
        addSeries(chart, points, "每日复习次数", point -> toNumber(point.reviews()));
        fixAxis(chart, 1.0);
        return chart;
    }

    private static LineChart<String, Number> buildCumulativeChart(List<DailyPoint> points) {
        LineChart<String, Number> chart = chart("chartCumulativeReview", "次数");
        addSeries(chart, points, "累计复习次数", point -> toNumber(point.cumulativeReviews()));
        fixAxis(chart, 1.0);
        return chart;
    }

    private static LineChart<String, Number> buildCheckinChart(List<DailyPoint> points) {
        LineChart<String, Number> chart = chart("chartCheckinTrend", "次数");
        addSeries(chart, points, "每日打卡次数", point -> toNumber(point.checkins()));
        fixAxis(chart, 1.0);
        return chart;
    }

    private static LineChart<String, Number> buildMinutesChart(List<DailyPoint> points) {
        LineChart<String, Number> chart = chart("chartMinutesTrend", "分钟");
        addSeries(chart, points, "总分钟", point -> toNumber(point.minutes()));
        for (String subject : StudyConstants.SUBJECTS) {
            addSeries(chart, points, subject,
                    point -> toNumber(point.minutesBySubject().get(subject)));
        }
        fixAxis(chart, 10.0);
        return chart;
    }

    private static LineChart<String, Number> buildAccuracyChart(List<DailyPoint> points) {
        LineChart<String, Number> chart = chart("chartAccuracyTrend", "正确率（%）");
        addSeries(chart, points, "总正确率", point -> toPercent(point.accuracy()));
        for (String subject : StudyConstants.SUBJECTS) {
            addSeries(chart, points, subject,
                    point -> toPercent(point.accuracyBySubject().get(subject)));
        }
        fixAxis(chart, 20.0);
        return chart;
    }

    private static LineChart<String, Number> buildPlanCountsChart(
            List<StudyPlanProgress.DayCompletion> days) {
        LineChart<String, Number> chart = chart("chartPlanCountsTrend", "次数");
        addPlanSeries(chart, days, "计划总数", day -> day.total());
        addPlanSeries(chart, days, "已完成", day -> day.completed());
        addPlanSeries(chart, days, "按时完成", day -> day.onTime());
        addPlanSeries(chart, days, "延迟完成", day -> day.late());
        fixAxis(chart, 1.0);
        return chart;
    }

    private static LineChart<String, Number> buildPlanRateChart(
            List<StudyPlanProgress.DayCompletion> days) {
        LineChart<String, Number> chart = chart("chartPlanRateTrend", "完成率（%）");
        addPlanSeries(chart, days, "完成率", day -> toPercent(day.completionRate()));
        addPlanSeries(chart, days, "按时完成率", day -> toPercent(day.onTimeRate()));
        fixAxis(chart, 20.0);
        return chart;
    }

    private static LineChart<String, Number> chart(String id, String yLabel) {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel(yLabel);
        yAxis.setForceZeroInRange(true);
        LineChart<String, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setId(id);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setPrefHeight(260.0);
        chart.setMinHeight(250.0);
        chart.getStyleClass().add("stat-chart");
        return chart;
    }

    private static void fixAxis(LineChart<String, Number> chart, double tickUnit) {
        double max = 0.0;
        for (XYChart.Series<String, Number> series : chart.getData()) {
            for (XYChart.Data<String, Number> data : series.getData()) {
                if (data.getYValue() != null) {
                    max = Math.max(max, data.getYValue().doubleValue());
                }
            }
        }
        double upper = Math.max(tickUnit, Math.ceil(max / tickUnit) * tickUnit);
        NumberAxis axis = (NumberAxis) chart.getYAxis();
        axis.setAutoRanging(false);
        axis.setLowerBound(0.0);
        axis.setUpperBound(upper);
        axis.setTickUnit(tickUnit);
        axis.setMinorTickVisible(false);
    }

    private static void addSeries(LineChart<String, Number> chart, List<DailyPoint> points,
                                  String name, Function<DailyPoint, Number> extractor) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(name);
        for (DailyPoint point : points) {
            Number value = extractor.apply(point);
            if (value != null) {
                series.getData().add(new XYChart.Data<>(point.date().format(DAY_LABEL), value));
            }
        }
        if (!series.getData().isEmpty()) {
            chart.getData().add(series);
        }
    }

    private static void addPlanSeries(LineChart<String, Number> chart,
                                      List<StudyPlanProgress.DayCompletion> days,
                                      String name, Function<StudyPlanProgress.DayCompletion, Number> extractor) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(name);
        for (StudyPlanProgress.DayCompletion day : days) {
            Number value = extractor.apply(day);
            if (value != null) {
                series.getData().add(new XYChart.Data<>(day.date().format(DAY_LABEL), value));
            }
        }
        if (!series.getData().isEmpty()) {
            chart.getData().add(series);
        }
    }

    private static VBox chartCard(String title, LineChart<String, Number> chart) {
        chart.setLegendVisible(chart.getData().size() > 1);
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("chart-title");
        VBox card = new VBox(8.0, titleLabel, chart);
        card.getStyleClass().add("chart-card");
        card.setPrefWidth(540.0);
        card.setMaxWidth(540.0);
        return card;
    }

    private static <T> void fillSubjectValues(VBox container, String idPrefix,
                                              Map<String, T> values,
                                              Function<T, String> formatter) {
        container.getChildren().clear();
        int index = 0;
        for (String subject : StudyConstants.SUBJECTS) {
            Label name = new Label(subject);
            name.getStyleClass().add("stat-subject-name");
            Label value = new Label(formatter.apply(values.get(subject)));
            value.setId(idPrefix + "-" + index);
            value.getStyleClass().add("stat-subject-value");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(8.0, name, spacer, value);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("stat-subject-row");
            container.getChildren().add(row);
            index++;
        }
    }

    private static String formatAccuracy(Double value) {
        return value == null ? "--" : Math.round(value * 100) + "%";
    }

    private static Number toNumber(Integer value) {
        return value;
    }

    private static Number toPercent(Double value) {
        return value == null ? null : value * 100.0;
    }

    private record ChartOption(String id, String label) {
    }
}
