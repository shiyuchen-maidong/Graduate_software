package com.kaoyan11408.service;

import com.kaoyan11408.service.HolidayService.HolidayInfo;
import com.kaoyan11408.service.HolidayService.Kind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class HolidayServiceTest {
    private final HolidayService holidays = HolidayService.loadDefault();

    @Test
    void loadsStatutoryHolidaysAndAdjustedWorkdaysOffline() {
        assertThat(holidays.find(LocalDate.of(2026, 1, 1)))
                .contains(new HolidayInfo("元旦", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2026, 1, 4)))
                .contains(new HolidayInfo("调休上班", Kind.WORKDAY));
        assertThat(holidays.find(LocalDate.of(2026, 2, 15)))
                .contains(new HolidayInfo("春节", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2026, 2, 23)))
                .contains(new HolidayInfo("春节", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2026, 2, 24))).isEmpty();
        assertThat(holidays.find(LocalDate.of(2026, 5, 1)))
                .contains(new HolidayInfo("劳动节", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2026, 5, 9)))
                .contains(new HolidayInfo("调休上班", Kind.WORKDAY));
        assertThat(holidays.find(LocalDate.of(2026, 9, 25)))
                .contains(new HolidayInfo("中秋", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2026, 10, 1)))
                .contains(new HolidayInfo("国庆", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2026, 10, 10)))
                .contains(new HolidayInfo("调休上班", Kind.WORKDAY));

        assertThat(holidays.find(LocalDate.of(2025, 10, 1)))
                .contains(new HolidayInfo("国庆·中秋", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2027, 2, 5)))
                .contains(new HolidayInfo("春节", Kind.HOLIDAY));
        assertThat(holidays.find(LocalDate.of(2027, 5, 8)))
                .contains(new HolidayInfo("调休上班", Kind.WORKDAY));
    }

    @Test
    void reportsCoverageAndFallsBackForUnknownYears() {
        assertThat(holidays.coversYear(2025)).isTrue();
        assertThat(holidays.coversYear(2027)).isTrue();
        assertThat(holidays.coversYear(2024)).isFalse();
        assertThat(holidays.find(LocalDate.of(2030, 1, 1))).isEmpty();
        assertThat(holidays.coverageText(2026)).contains("2025–2027");
        assertThat(holidays.coverageText(2030)).isEqualTo("该年份暂无节假日数据");
    }
}
