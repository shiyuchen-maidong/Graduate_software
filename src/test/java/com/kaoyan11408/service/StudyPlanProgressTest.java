package com.kaoyan11408.service;

import com.kaoyan11408.model.StudyPlan;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StudyPlanProgressTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);
    private static final LocalDateTime NOW = TODAY.atTime(10, 0);

    private static StudyPlan plan(String start, String end, boolean completed,
                                  LocalDateTime completedAt) {
        return new StudyPlan(1L, TODAY, "数学", "计划", "", start, end, completed,
                completedAt, TODAY.atTime(7, 0), TODAY.atTime(7, 0));
    }

    @Test
    void timedAndUntimedPlansGetOnTimeLateInProgressOverdueUpcomingAndPendingStatuses() {
        StudyPlan onTime = plan("08:00", "09:00", true, TODAY.atTime(8, 30));
        StudyPlan late = plan("08:00", "09:00", true, TODAY.atTime(9, 1));
        StudyPlan overdue = plan("08:00", "09:00", false, null);
        StudyPlan inProgress = plan("09:00", "11:00", false, null);
        StudyPlan upcoming = plan("12:00", "13:00", false, null);
        StudyPlan pending = plan("", "", false, null);
        StudyPlan completedUntimed = plan("", "", true, TODAY.atTime(10, 0));

        assertThat(StudyPlanProgress.statusOf(onTime, NOW))
                .isEqualTo(StudyPlanProgress.Status.ON_TIME);
        assertThat(StudyPlanProgress.statusOf(late, NOW))
                .isEqualTo(StudyPlanProgress.Status.LATE);
        assertThat(StudyPlanProgress.statusOf(overdue, NOW))
                .isEqualTo(StudyPlanProgress.Status.OVERDUE);
        assertThat(StudyPlanProgress.statusOf(inProgress, NOW))
                .isEqualTo(StudyPlanProgress.Status.IN_PROGRESS);
        assertThat(StudyPlanProgress.statusOf(upcoming, NOW))
                .isEqualTo(StudyPlanProgress.Status.UPCOMING);
        assertThat(StudyPlanProgress.statusOf(pending, NOW))
                .isEqualTo(StudyPlanProgress.Status.PENDING);
        assertThat(StudyPlanProgress.statusOf(completedUntimed, NOW))
                .isEqualTo(StudyPlanProgress.Status.ON_TIME);

        StudyPlanProgress.Summary summary = StudyPlanProgress.summarize(
                List.of(onTime, late, overdue, inProgress, upcoming, pending, completedUntimed),
                NOW);
        assertThat(summary.total()).isEqualTo(7);
        assertThat(summary.completed()).isEqualTo(3);
        assertThat(summary.onTime()).isEqualTo(2);
        assertThat(summary.late()).isEqualTo(1);
        assertThat(summary.overdue()).isEqualTo(1);
        assertThat(summary.inProgress()).isEqualTo(1);
        assertThat(summary.upcoming()).isEqualTo(1);
        assertThat(summary.pending()).isEqualTo(1);
        assertThat(summary.completionRate()).isEqualTo(3.0 / 7.0);
        assertThat(StudyPlanProgress.label(StudyPlanProgress.Status.OVERDUE)).isEqualTo("已超时");
        assertThat(StudyPlanProgress.timeRangeText(onTime)).isEqualTo("08:00–09:00");
        assertThat(StudyPlanProgress.timeRangeText(pending)).isEqualTo("未设时间");
    }
}
