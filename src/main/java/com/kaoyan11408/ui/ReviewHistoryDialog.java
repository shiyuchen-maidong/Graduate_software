package com.kaoyan11408.ui;

import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.ReviewLogDetail;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.ReviewService;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 复习记录：月历上标出每天复习了几道，点击日期查看当天每条复习结果。 */
public final class ReviewHistoryDialog {
    private static final DateTimeFormatter DETAIL_DATE =
            DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA);
    private ReviewHistoryDialog() {
    }

    public static void show(Window owner, ReviewService service, QuestionService questionService,
                            List<String> stylesheets) {
        Stage stage = new Stage();
        stage.setTitle("复习记录");
        View view = new View(stage, service, questionService);
        Scene scene = new Scene(view.root, 980, 780);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        stage.setScene(scene);
        stage.setMinWidth(820);
        stage.setMinHeight(620);
        stage.setOnShown(event -> stage.centerOnScreen());
        ChildWindowSupport.showAndWait(stage);
    }

    private static final class View {
        private final Stage stage;
        private final ReviewService service;
        private final QuestionService questionService;
        private final Map<LocalDate, Integer> counts;
        private final BorderPane root = new BorderPane();
        private final GridPane calendar = new GridPane();
        private final Label monthLabel = new Label();
        private final Label detailTitle = new Label();
        private final ListView<ReviewLogDetail> details = new ListView<>();
        private YearMonth month;
        private LocalDate selected;

        private View(Stage stage, ReviewService service, QuestionService questionService) {
            this.stage = stage;
            this.service = service;
            this.questionService = questionService;
            this.counts = service.reviewCountsByDate();
            this.month = YearMonth.from(service.today());
            this.selected = service.today();
            root.setId("historyRoot");
            root.getStyleClass().add("history-root");
            build();
            rebuildCalendar();
            refreshDetails();
        }

        private void build() {
            Label heading = new Label("复习记录");
            heading.getStyleClass().add("detail-title");
            Button previous = new Button("‹");
            previous.setId("historyPrevMonthButton");
            previous.getStyleClass().add("history-nav-button");
            previous.setOnAction(event -> {
                month = month.minusMonths(1);
                rebuildCalendar();
            });
            monthLabel.setId("monthLabel");
            monthLabel.getStyleClass().add("history-month");
            Button next = new Button("›");
            next.setId("historyNextMonthButton");
            next.getStyleClass().add("history-nav-button");
            next.setOnAction(event -> {
                month = month.plusMonths(1);
                rebuildCalendar();
            });
            Button today = new Button("今天");
            today.setId("historyTodayButton");
            today.getStyleClass().add("secondary-button");
            today.setOnAction(event -> {
                month = YearMonth.from(service.today());
                selected = service.today();
                rebuildCalendar();
                refreshDetails();
            });
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Button close = new Button("关闭");
            close.setId("historyCloseButton");
            close.getStyleClass().add("secondary-button");
            close.setOnAction(event -> stage.close());
            HBox toolbar = new HBox(8.0, heading, previous, monthLabel, next, today, spacer, close);
            toolbar.setAlignment(Pos.CENTER_LEFT);
            toolbar.getStyleClass().add("history-toolbar");

            for (int i = 0; i < 7; i++) {
                ColumnConstraints column = new ColumnConstraints();
                column.setPercentWidth(100.0 / 7.0);
                column.setHgrow(Priority.ALWAYS);
                column.setFillWidth(true);
                calendar.getColumnConstraints().add(column);
            }
            calendar.setHgap(6.0);
            calendar.setVgap(6.0);
            calendar.getStyleClass().add("history-calendar");

            VBox calendarCard = new VBox(calendar);
            calendarCard.getStyleClass().add("history-card");
            detailTitle.setId("historyDetailTitle");
            detailTitle.getStyleClass().add("history-detail-title");
            details.setId("historyList");
            details.getStyleClass().add("history-list");
            Label placeholder = new Label("当天没有复习记录");
            placeholder.getStyleClass().add("list-placeholder");
            details.setPlaceholder(placeholder);
            details.setCellFactory(list -> new ReviewLogCell(this::openDetail));
            VBox detailBox = new VBox(10.0, detailTitle, details);
            VBox.setVgrow(details, Priority.ALWAYS);
            detailBox.getStyleClass().add("history-card");
            VBox.setVgrow(detailBox, Priority.ALWAYS);

            VBox content = new VBox(14.0, calendarCard, detailBox);
            content.getStyleClass().add("history-content");
            root.setTop(toolbar);
            root.setCenter(content);
        }

        private void rebuildCalendar() {
            calendar.getChildren().clear();
            monthLabel.setText(month.getYear() + "年" + month.getMonthValue() + "月");
            String[] weekdays = {"一", "二", "三", "四", "五", "六", "日"};
            for (int i = 0; i < weekdays.length; i++) {
                Label label = new Label(weekdays[i]);
                label.getStyleClass().add("history-weekday");
                label.setMaxWidth(Double.MAX_VALUE);
                label.setAlignment(Pos.CENTER);
                calendar.add(label, i, 0);
            }
            LocalDate first = month.atDay(1);
            int offset = first.getDayOfWeek().getValue() - 1;
            int days = month.lengthOfMonth();
            LocalDate today = service.today();
            for (int day = 1; day <= days; day++) {
                LocalDate date = month.atDay(day);
                int count = counts.getOrDefault(date, 0);
                Button button = new Button(count > 0 ? day + "\n" + count + "题" : Integer.toString(day));
                button.setId("historyDay-" + date);
                button.setMaxWidth(Double.MAX_VALUE);
                button.setMinHeight(48.0);
                button.setAlignment(Pos.CENTER);
                button.getStyleClass().add("calendar-day");
                if (count > 0) {
                    button.getStyleClass().add("has-review");
                }
                if (date.equals(today)) {
                    button.getStyleClass().add("today");
                }
                if (date.equals(selected)) {
                    button.getStyleClass().add("selected");
                }
                button.setOnAction(event -> {
                    selected = date;
                    rebuildCalendar();
                    refreshDetails();
                });
                int index = offset + day - 1;
                calendar.add(button, index % 7, index / 7 + 1);
                GridPane.setHgrow(button, Priority.ALWAYS);
            }
        }

        private void refreshDetails() {
            List<ReviewLogDetail> rows = service.reviewDetailsOn(selected);
            detailTitle.setText(selected.format(DETAIL_DATE) + " · 已复习 " + rows.size() + " 道");
            details.setItems(FXCollections.observableArrayList(rows));
        }

        private void openDetail(Question question) {
            List<String> styles = root.getScene() == null
                    ? List.of() : List.copyOf(root.getScene().getStylesheets());
            QuestionDetailDialog.show(stage, questionService, question, styles);
        }
    }
}
