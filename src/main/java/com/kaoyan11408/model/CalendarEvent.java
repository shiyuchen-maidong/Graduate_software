package com.kaoyan11408.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 从本机 ICS 文件只读同步的外部日程。 */
public record CalendarEvent(
        String uid,
        String summary,
        LocalDateTime start,
        LocalDateTime end,
        boolean allDay,
        String location
) {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("M月d日 HH:mm");

    public LocalDate startDate() {
        return start.toLocalDate();
    }

    /** all-day 的 end 是排他结束日期；定时日程显示在开始日。 */
    public boolean occursOn(LocalDate date) {
        if (allDay) {
            return !date.isBefore(start.toLocalDate())
                    && date.isBefore(end.toLocalDate());
        }
        return date.equals(start.toLocalDate());
    }

    public String timeText() {
        if (allDay) {
            return "全天";
        }
        if (end == null || end.isBefore(start) || end.equals(start)) {
            return start.format(TIME);
        }
        if (end.toLocalDate().equals(start.toLocalDate())) {
            return start.format(TIME) + "–" + end.format(TIME);
        }
        return start.format(TIME) + "–" + end.format(DATE_TIME);
    }
}
