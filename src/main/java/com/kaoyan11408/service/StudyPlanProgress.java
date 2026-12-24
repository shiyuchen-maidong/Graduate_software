package com.kaoyan11408.service;

import com.kaoyan11408.model.StudyPlan;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** 学习计划的完成/按时/超时状态。纯计算，便于单测。 */
public final class StudyPlanProgress {
    public enum Status {
        ON_TIME, LATE, IN_PROGRESS, OVERDUE, UPCOMING, PENDING
    }

    public record Summary(int total, int completed, int onTime, int late,
                          int inProgress, int overdue, int upcoming,
                          int pending, double completionRate) {
    }

    public record CompletionSummary(int total, int completed, int onTime, int late,
                                    Double completionRate, Double onTimeRate) {
    }

    public record DayCompletion(LocalDate date, int total, int completed, int onTime,
                                int late, Double completionRate, Double onTimeRate) {
    }

    private StudyPlanProgress() {
    }

    public static Status statusOf(StudyPlan plan, LocalDateTime now) {
        if (plan.completed()) {
            LocalDateTime completedAt = completionTime(plan);
            return completedAt != null && completedAt.isAfter(deadline(plan))
                    ? Status.LATE : Status.ON_TIME;
        }
        if (now.isAfter(deadline(plan))) {
            return Status.OVERDUE;
        }
        if (plan.startTime() != null && !plan.startTime().isBlank()) {
            LocalDateTime start = plan.planDate().atTime(LocalTime.parse(plan.startTime()));
            return now.isBefore(start) ? Status.UPCOMING : Status.IN_PROGRESS;
        }
        if (plan.endTime() != null && !plan.endTime().isBlank()) {
            return Status.UPCOMING;
        }
        return Status.PENDING;
    }

    public static CompletionSummary completedSummary(List<StudyPlan> plans) {
        int onTime = 0;
        int late = 0;
        for (StudyPlan plan : plans) {
            if (!plan.completed()) {
                continue;
            }
            LocalDateTime completedAt = completionTime(plan);
            if (completedAt != null && !completedAt.isAfter(deadline(plan))) {
                onTime++;
            } else {
                late++;
            }
        }
        int completed = onTime + late;
        int total = plans.size();
        Double completionRate = total == 0 ? null : (double) completed / total;
        Double onTimeRate = total == 0 ? null : (double) onTime / total;
        return new CompletionSummary(total, completed, onTime, late,
                completionRate, onTimeRate);
    }

    public static List<DayCompletion> dailyCompletion(List<StudyPlan> plans,
                                                       LocalDate start, LocalDate end) {
        List<DayCompletion> result = new ArrayList<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            LocalDate target = date;
            CompletionSummary summary = completedSummary(plans.stream()
                    .filter(plan -> plan.planDate().equals(target)).toList());
            result.add(new DayCompletion(date, summary.total(), summary.completed(),
                    summary.onTime(), summary.late(), summary.completionRate(),
                    summary.onTimeRate()));
        }
        return result;
    }

    private static LocalDateTime completionTime(StudyPlan plan) {
        return plan.completedAt() == null ? plan.updatedAt() : plan.completedAt();
    }

    public static Summary summarize(List<StudyPlan> plans, LocalDateTime now) {
        int onTime = 0;
        int late = 0;
        int inProgress = 0;
        int overdue = 0;
        int upcoming = 0;
        int pending = 0;
        for (StudyPlan plan : plans) {
            switch (statusOf(plan, now)) {
                case ON_TIME -> onTime++;
                case LATE -> late++;
                case IN_PROGRESS -> inProgress++;
                case OVERDUE -> overdue++;
                case UPCOMING -> upcoming++;
                case PENDING -> pending++;
            }
        }
        int completed = onTime + late;
        return new Summary(plans.size(), completed, onTime, late, inProgress, overdue,
                upcoming, pending, plans.isEmpty() ? 0.0 : (double) completed / plans.size());
    }

    public static LocalDateTime deadline(StudyPlan plan) {
        if (plan.endTime() != null && !plan.endTime().isBlank()) {
            return plan.planDate().atTime(LocalTime.parse(plan.endTime()));
        }
        if (plan.startTime() != null && !plan.startTime().isBlank()) {
            return plan.planDate().atTime(LocalTime.parse(plan.startTime()));
        }
        return plan.planDate().atTime(LocalTime.MAX);
    }

    public static String label(Status status) {
        return switch (status) {
            case ON_TIME -> "按时完成";
            case LATE -> "延迟完成";
            case IN_PROGRESS -> "进行中";
            case OVERDUE -> "已超时";
            case UPCOMING -> "待开始";
            case PENDING -> "待完成";
        };
    }

    public static String timeRangeText(StudyPlan plan) {
        String start = plan.startTime() == null ? "" : plan.startTime();
        String end = plan.endTime() == null ? "" : plan.endTime();
        if (!start.isBlank() && !end.isBlank()) {
            return start + "–" + end;
        }
        if (!start.isBlank()) {
            return start + " 开始";
        }
        if (!end.isBlank()) {
            return "至 " + end;
        }
        return "未设时间";
    }
}
