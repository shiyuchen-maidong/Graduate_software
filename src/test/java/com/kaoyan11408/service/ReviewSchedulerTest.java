package com.kaoyan11408.service;

import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.ReviewSchedule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReviewSchedulerTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

    @Test
    void stillWrongIsTomorrowAndResetsProgress() {
        ReviewSchedule result = ReviewScheduler.next(MasteryLevel.STILL_WRONG, 2, TODAY);
        assertThat(result.newStep()).isZero();
        assertThat(result.intervalDays()).isEqualTo(1);
        assertThat(result.nextReviewAt()).isEqualTo(TODAY.plusDays(1));
    }

    @Test
    void barelyIsThreeDaysAndResetsProgress() {
        ReviewSchedule result = ReviewScheduler.next(MasteryLevel.BARELY, 3, TODAY);
        assertThat(result.newStep()).isZero();
        assertThat(result.intervalDays()).isEqualTo(3);
        assertThat(result.nextReviewAt()).isEqualTo(TODAY.plusDays(3));
    }

    @Test
    void skilledGoesSevenFifteenThirtyThenKeepsThirty() {
        ReviewSchedule first = ReviewScheduler.next(MasteryLevel.SKILLED, 0, TODAY);
        assertThat(first.newStep()).isEqualTo(1);
        assertThat(first.intervalDays()).isEqualTo(7);
        assertThat(first.nextReviewAt()).isEqualTo(TODAY.plusDays(7));

        ReviewSchedule second = ReviewScheduler.next(MasteryLevel.SKILLED, first.newStep(), TODAY);
        assertThat(second.newStep()).isEqualTo(2);
        assertThat(second.intervalDays()).isEqualTo(15);
        assertThat(second.nextReviewAt()).isEqualTo(TODAY.plusDays(15));

        ReviewSchedule third = ReviewScheduler.next(MasteryLevel.SKILLED, second.newStep(), TODAY);
        assertThat(third.newStep()).isEqualTo(3);
        assertThat(third.intervalDays()).isEqualTo(30);
        assertThat(third.nextReviewAt()).isEqualTo(TODAY.plusDays(30));

        ReviewSchedule fourth = ReviewScheduler.next(MasteryLevel.SKILLED, third.newStep(), TODAY);
        assertThat(fourth.newStep()).isEqualTo(3);
        assertThat(fourth.intervalDays()).isEqualTo(30);
        assertThat(fourth.nextReviewAt()).isEqualTo(TODAY.plusDays(30));
    }

    @Test
    void invalidProgressOrNullInputIsRejected() {
        assertThatThrownBy(() -> ReviewScheduler.next(MasteryLevel.SKILLED, -1, TODAY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReviewScheduler.next(MasteryLevel.SKILLED, 4, TODAY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReviewScheduler.next(null, 0, TODAY))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ReviewScheduler.next(MasteryLevel.SKILLED, 0, null))
                .isInstanceOf(NullPointerException.class);
    }
}
