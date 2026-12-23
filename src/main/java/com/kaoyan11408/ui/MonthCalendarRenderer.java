package com.kaoyan11408.ui;

import com.kaoyan11408.service.HolidayService;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 计划页与复习记录页共用的月历渲染：周末、节假日、调休、今天、选中日和数量标记。
 */
public final class MonthCalendarRenderer {
    private static final DateTimeFormatter TOOLTIP_DATE =
            DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA);

    public record Mark(String text, String activeStyleClass, String description) {
    }

    private MonthCalendarRenderer() {
    }

    public static void render(GridPane grid, YearMonth month, LocalDate selected,
                              LocalDate today, Map<LocalDate, Mark> marks,
                              Map<LocalDate, String> hostEventDescriptions,
                              HolidayService holidays, String dayIdPrefix,
                              Consumer<LocalDate> onSelect) {
        grid.getChildren().clear();
        if (grid.getColumnConstraints().isEmpty()) {
            for (int i = 0; i < 7; i++) {
                ColumnConstraints column = new ColumnConstraints();
                column.setPercentWidth(100.0 / 7.0);
                column.setHgrow(Priority.ALWAYS);
                column.setFillWidth(true);
                grid.getColumnConstraints().add(column);
            }
        }
        String[] weekdays = {"一", "二", "三", "四", "五", "六", "日"};
        for (int i = 0; i < weekdays.length; i++) {
            Label label = new Label(weekdays[i]);
            label.getStyleClass().add("history-weekday");
            if (i >= 5) {
                label.getStyleClass().add("weekend");
            }
            label.setMaxWidth(Double.MAX_VALUE);
            label.setAlignment(Pos.CENTER);
            grid.add(label, i, 0);
        }
        LocalDate first = month.atDay(1);
        int offset = first.getDayOfWeek().getValue() - 1;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            int index = offset + day - 1;
            grid.add(buildDayButton(date, selected, today, marks.get(date), holidays,
                    hostEventDescriptions.get(date), dayIdPrefix, onSelect), index % 7, index / 7 + 1);
        }
    }

    private static Button buildDayButton(LocalDate date, LocalDate selected, LocalDate today,
                                         Mark mark, HolidayService holidays,
                                         String hostEventDescription,
                                         String dayIdPrefix, Consumer<LocalDate> onSelect) {
        HolidayService.HolidayInfo holiday = holidays.find(date).orElse(null);
        boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY
                || date.getDayOfWeek() == DayOfWeek.SUNDAY;

        Button button = new Button();
        button.setId(dayIdPrefix + "-" + date);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinHeight(67.0);
        button.setAlignment(Pos.CENTER);
        button.getStyleClass().add("calendar-day");
        if (weekend) {
            button.getStyleClass().add("weekend");
        }
        if (holiday != null) {
            button.getStyleClass().add(holiday.isHoliday() ? "holiday" : "workday-shift");
        }
        if (mark != null) {
            button.getStyleClass().add(mark.activeStyleClass());
        }
        if (date.equals(today)) {
            button.getStyleClass().add("today");
        }
        if (date.equals(selected)) {
            button.getStyleClass().add("selected");
        }

        VBox content = new VBox(0.0);
        content.setAlignment(Pos.CENTER);
        content.getStyleClass().add("calendar-day-content");
        Label number = new Label(Integer.toString(date.getDayOfMonth()));
        number.getStyleClass().add("calendar-day-number");
        content.getChildren().add(number);
        if (holiday != null) {
            Label label = new Label(holiday.isHoliday() ? holiday.name() : "班");
            label.getStyleClass().add(holiday.isHoliday()
                    ? "calendar-day-holiday" : "calendar-day-workday");
            content.getChildren().add(label);
        }
        if (mark != null) {
            Label count = new Label(mark.text());
            count.getStyleClass().add("calendar-day-count");
            content.getChildren().add(count);
        }
        if (hostEventDescription != null && !hostEventDescription.isBlank()) {
            Region dot = new Region();
            dot.getStyleClass().add("calendar-day-host-dot");
            content.getChildren().add(dot);
        }
        button.setGraphic(content);

        StringBuilder tooltip = new StringBuilder(date.format(TOOLTIP_DATE));
        if (holiday != null) {
            tooltip.append('\n').append(holiday.isHoliday()
                    ? holiday.name() + "（放假）" : "调休上班");
        }
        if (mark != null) {
            tooltip.append('\n').append(mark.description());
        }
        if (hostEventDescription != null && !hostEventDescription.isBlank()) {
            tooltip.append('\n').append(hostEventDescription);
        }
        button.setTooltip(new Tooltip(tooltip.toString()));
        button.setAccessibleText(tooltip.toString().replace('\n', '，'));
        button.setOnAction(event -> onSelect.accept(date));
        GridPane.setHgrow(button, Priority.ALWAYS);
        return button;
    }
}
