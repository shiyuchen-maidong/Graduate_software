package com.kaoyan11408.service;

import com.kaoyan11408.model.CalendarEvent;
import com.kaoyan11408.repository.SettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HostCalendarServiceTest {
    @TempDir
    Path tempDir;
    private HostCalendarService service;
    private MemorySettings settings;

    @BeforeEach
    void setUp() {
        settings = new MemorySettings();
        service = new HostCalendarService(settings, ZoneId.of("Asia/Shanghai"));
    }

    private Path write(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static CalendarEvent eventNamed(List<CalendarEvent> events, String summary) {
        return events.stream().filter(event -> event.summary().equals(summary))
                .findFirst().orElseThrow();
    }

    @Test
    void readsTimedAllDayUtcFoldedAndDurationEvents() throws Exception {
        Path file = write("calendar.ics", """
                BEGIN:VCALENDAR
                VERSION:2.0
                PRODID:-//Kaoyan Test//CN
                BEGIN:VEVENT
                UID:timed
                DTSTART;TZID=China Standard Time:20261223T090000
                DTEND;TZID=China Standard Time:20261223T103000
                SUMMARY:数据结构复习
                LOCATION:图书馆
                END:VEVENT
                BEGIN:VEVENT
                UID:utc
                DTSTART:20261223T010000Z
                DTEND:20261223T020000Z
                SUMMARY:UTC 英语听力
                END:VEVENT
                BEGIN:VEVENT
                UID:all-day
                DTSTART;VALUE=DATE:20261224
                DTEND;VALUE=DATE:20261226
                SUMMARY:出行
                END:VEVENT
                BEGIN:VEVENT
                UID:folded
                DTSTART;TZID=China Standard Time:20261225T140000
                DURATION:PT1H
                SUMMARY:折叠的摘要
                 继续内容
                END:VEVENT
                END:VCALENDAR
                """);

        List<CalendarEvent> events = service.eventsBetween(
                file, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        CalendarEvent timed = eventNamed(events, "数据结构复习");
        assertThat(timed.start()).isEqualTo(LocalDateTime.of(2026, 12, 23, 9, 0));
        assertThat(timed.end()).isEqualTo(LocalDateTime.of(2026, 12, 23, 10, 30));
        assertThat(timed.timeText()).isEqualTo("09:00–10:30");
        assertThat(timed.location()).isEqualTo("图书馆");
        assertThat(timed.allDay()).isFalse();

        CalendarEvent utc = eventNamed(events, "UTC 英语听力");
        assertThat(utc.start()).isEqualTo(LocalDateTime.of(2026, 12, 23, 9, 0));
        assertThat(utc.end()).isEqualTo(LocalDateTime.of(2026, 12, 23, 10, 0));

        CalendarEvent allDay = eventNamed(events, "出行");
        assertThat(allDay.allDay()).isTrue();
        assertThat(allDay.timeText()).isEqualTo("全天");
        assertThat(allDay.occursOn(LocalDate.of(2026, 12, 24))).isTrue();
        assertThat(allDay.occursOn(LocalDate.of(2026, 12, 25))).isTrue();
        assertThat(allDay.occursOn(LocalDate.of(2026, 12, 26))).isFalse();

        CalendarEvent folded = eventNamed(events, "折叠的摘要继续内容");
        assertThat(folded.start().getHour()).isEqualTo(14);
        assertThat(folded.end().getHour()).isEqualTo(15);
    }

    @Test
    void expandsRecurringEventsWithCountUntilAndExdate() throws Exception {
        Path file = write("recurring.ics", """
                BEGIN:VCALENDAR
                VERSION:2.0
                BEGIN:VEVENT
                UID:weekly-class
                DTSTART;TZID=China Standard Time:20261221T080000
                DTEND;TZID=China Standard Time:20261221T090000
                RRULE:FREQ=WEEKLY;BYDAY=MO,WE;COUNT=4
                EXDATE;TZID=China Standard Time:20261223T080000
                SUMMARY:英语课
                END:VEVENT
                BEGIN:VEVENT
                UID:daily
                DTSTART:20261201T190000
                DURATION:PT45M
                RRULE:FREQ=DAILY;INTERVAL=2;COUNT=3
                SUMMARY:政治刷题
                END:VEVENT
                BEGIN:VEVENT
                UID:old
                DTSTART:20261101T120000
                RRULE:FREQ=DAILY;UNTIL=20261103T120000
                SUMMARY:旧日程
                END:VEVENT
                END:VCALENDAR
                """);

        List<CalendarEvent> events = service.eventsBetween(
                file, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        assertThat(events.stream().filter(event -> event.summary().equals("英语课"))
                .map(CalendarEvent::startDate).toList())
                .containsExactly(
                        LocalDate.of(2026, 12, 21),
                        LocalDate.of(2026, 12, 28),
                        LocalDate.of(2026, 12, 30));
        assertThat(events.stream().filter(event -> event.summary().equals("政治刷题"))
                .map(CalendarEvent::startDate).toList())
                .containsExactly(
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 3),
                        LocalDate.of(2026, 12, 5));
        assertThat(events).noneMatch(event -> event.summary().equals("旧日程"));
    }

    @Test
    void persistsSourcePathAndReportsMissingFile() throws Exception {
        Path file = write("saved.ics", "BEGIN:VCALENDAR\nEND:VCALENDAR\n");
        service.setSourceFile(file);
        assertThat(service.sourceFile()).contains(file.toAbsolutePath().normalize());
        service.clearSourceFile();
        assertThat(service.sourceFile()).isEmpty();

        Path missing = tempDir.resolve("missing.ics");
        assertThatThrownBy(() -> service.eventsBetween(
                missing, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .isInstanceOf(IOException.class);
    }

    private static final class MemorySettings implements SettingsRepository {
        private final Map<String, String> values = new HashMap<>();

        @Override
        public Optional<String> find(String key) {
            return Optional.ofNullable(values.get(key));
        }

        @Override
        public void save(String key, String value) {
            values.put(key, value);
        }
    }
}
