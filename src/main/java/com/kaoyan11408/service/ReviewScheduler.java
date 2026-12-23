package com.kaoyan11408.service;

import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.ReviewSchedule;

import java.time.LocalDate;
import java.util.Objects;

/** 固定间隔排期：仍不会 1 天，勉强掌握 3 天，熟练 7/15/30 天。 */
public final class ReviewScheduler {
    private ReviewScheduler() {
    }

    public static ReviewSchedule next(MasteryLevel result, int priorStep, LocalDate today) {
        Objects.requireNonNull(result, "复习结果不能为空");
        Objects.requireNonNull(today, "日期不能为空");
        if (priorStep < 0 || priorStep > 3) {
            throw new IllegalArgumentException("熟练进度必须是 0 到 3");
        }
        int newStep;
        int days;
        switch (result) {
            case STILL_WRONG -> {
                newStep = 0;
                days = 1;
            }
            case BARELY -> {
                newStep = 0;
                days = 3;
            }
            case SKILLED -> {
                newStep = Math.min(priorStep + 1, 3);
                days = switch (newStep) {
                    case 1 -> 7;
                    case 2 -> 15;
                    default -> 30;
                };
            }
            default -> throw new IllegalStateException("未知的掌握等级：" + result);
        }
        return new ReviewSchedule(newStep, days, today.plusDays(days));
    }
}
