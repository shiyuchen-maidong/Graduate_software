package com.kaoyan11408.ui;

import com.kaoyan11408.service.StatisticsService;
import com.kaoyan11408.service.StatisticsService.DailyPoint;
import com.kaoyan11408.service.StatisticsService.Summary;
import com.kaoyan11408.service.StudyConstants;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** 统计页：今日快照、今日指标、分科指标与每日折线图。 */
public final class StatisticsController {
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("M/d");
    private static final List<String> RANGES = List.of("近7天", "近30天", "近90天");

    private final StatisticsService statisticsService;

    @FXML
    private BorderPane statsRoot;
    @FXML
    private ComboBox<String> rangeBox;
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
    private VBox questionSubjectsBox;
    @FXML
    private VBox minutesSubjectsBox;
    @FXML
    private VBox accuracySubjectsBox;
    @FXML
    private FlowPane chartsPane;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @FXML
    private void initialize() {
        rangeBox.setItems(FXCollections.observableArrayList(RANGES));
        rangeBox.setValue(RANGES.getFirst());
        rangeBox.setOnAction(event -> refreshCharts());
    }

    public void refresh() {
        if (statisticsService == null) {
            return;
        }
        statisticsService.recordTodaySnapshot();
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
        List<DailyPoint> points = statisticsService.daily(end.minusDays(days - 1L), end);
        chartsPane.getChildren().clear();

        LineChart<String, Number> questionsChart = chart("chartQuestionTrend", "错题数", 1);
        addSeries(questionsChart, points, "错题总数", point -> toNumber(point.totalQuestions()));
        for (String subject : StudyConstants.SUBJECTS) {
            addSeries(questionsChart, points, subject,
                    point -> point.questionsBySubject().containsKey(subject)
                            ? toNumber(point.questionsBySubject().get(subject)) : null);
        }
        fixAxis(questionsChart, 1.0);
        chartsPane.getChildren().add(chartCard("错题数量趋势", questionsChart));

        LineChart<String, Number> reviewChart = chart("chartReviewTrend", "次数", 1);
        addSeries(reviewChart, points, "每日到期",
                point -> toNumber(point.dueQuestions()));
        addSeries(reviewChart, points, "每日复习次数",
                point -> toNumber(point.reviews()));
        fixAxis(reviewChart, 1.0);
        chartsPane.getChildren().add(chartCard("每日到期与复习次数", reviewChart));

        LineChart<String, Number> cumulativeChart = chart("chartCumulativeReview", "次数", 1);
        addSeries(cumulativeChart, points, "累计复习次数",
                point -> toNumber(point.cumulativeReviews()));
        fixAxis(cumulativeChart, 1.0);
        chartsPane.getChildren().add(chartCard("累计复习次数", cumulativeChart));

        LineChart<String, Number> checkinChart = chart("chartCheckinTrend", "次数", 1);
        addSeries(checkinChart, points, "每日打卡次数",
                point -> toNumber(point.checkins()));
        fixAxis(checkinChart, 1.0);
        chartsPane.getChildren().add(chartCard("每日打卡次数", checkinChart));

        LineChart<String, Number> minutesChart = chart("chartMinutesTrend", "分钟", 10);
        addSeries(minutesChart, points, "总分钟", point -> toNumber(point.minutes()));
        for (String subject : StudyConstants.SUBJECTS) {
            addSeries(minutesChart, points, subject,
                    point -> toNumber(point.minutesBySubject().get(subject)));
        }
        fixAxis(minutesChart, 10.0);
        chartsPane.getChildren().add(chartCard("每日学习分钟", minutesChart));

        LineChart<String, Number> accuracyChart = chart("chartAccuracyTrend", "正确率（%）", 20);
        addSeries(accuracyChart, points, "总正确率", point -> toPercent(point.accuracy()));
        for (String subject : StudyConstants.SUBJECTS) {
            addSeries(accuracyChart, points, subject,
                    point -> toPercent(point.accuracyBySubject().get(subject)));
        }
        fixAxis(accuracyChart, 20.0);
        chartsPane.getChildren().add(chartCard("每日正确率", accuracyChart));
    }

    private static LineChart<String, Number> chart(String id, String yLabel, double tickUnit) {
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
}
