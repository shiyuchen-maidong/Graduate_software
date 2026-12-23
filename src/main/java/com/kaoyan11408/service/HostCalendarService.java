package com.kaoyan11408.service;

import com.kaoyan11408.model.CalendarEvent;
import com.kaoyan11408.repository.SettingsRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 本机 ICS 日历的只读同步。
 * 支持常见 VEVENT、全天/定时日程、时区、重复日程的基础规则（DAILY/WEEKLY/MONTHLY/YEARLY、
 * INTERVAL、COUNT、UNTIL、BYDAY/BYMONTHDAY）以及 EXDATE 排除。数据只从本机文件读取。
 */
public final class HostCalendarService {
    public static final String SOURCE_PATH_KEY = "local_calendar_ics_path";
    private static final DateTimeFormatter BASIC_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter BASIC_DATE_TIME = new DateTimeFormatterBuilder()
            .appendPattern("yyyyMMdd'T'HHmm")
            .optionalStart()
            .appendPattern("ss")
            .optionalEnd()
            .toFormatter();
    private static final Map<String, String> WINDOWS_ZONES = Map.ofEntries(
            Map.entry("China Standard Time", "Asia/Shanghai"),
            Map.entry("Taipei Standard Time", "Asia/Taipei"),
            Map.entry("Hong Kong Standard Time", "Asia/Hong_Kong"),
            Map.entry("Tokyo Standard Time", "Asia/Tokyo"),
            Map.entry("Korea Standard Time", "Asia/Seoul"),
            Map.entry("Singapore Standard Time", "Asia/Singapore"),
            Map.entry("India Standard Time", "Asia/Kolkata"),
            Map.entry("UTC", "UTC"),
            Map.entry("GMT Standard Time", "Europe/London"),
            Map.entry("W. Europe Standard Time", "Europe/Berlin"),
            Map.entry("Eastern Standard Time", "America/New_York"),
            Map.entry("Central Standard Time", "America/Chicago"),
            Map.entry("Pacific Standard Time", "America/Los_Angeles")
    );

    private final SettingsRepository settings;
    private final ZoneId zone;

    public HostCalendarService(SettingsRepository settings) {
        this(settings, ZoneId.systemDefault());
    }

    public HostCalendarService(SettingsRepository settings, ZoneId zone) {
        this.settings = Objects.requireNonNull(settings);
        this.zone = Objects.requireNonNull(zone);
    }

    public Optional<Path> sourceFile() {
        return settings.find(SOURCE_PATH_KEY)
                .map(String::strip)
                .filter(value -> !value.isEmpty())
                .map(Path::of);
    }

    public void setSourceFile(Path file) {
        settings.save(SOURCE_PATH_KEY, file.toAbsolutePath().normalize().toString());
    }

    public void clearSourceFile() {
        settings.save(SOURCE_PATH_KEY, "");
    }

    /**
     * 读取 [rangeStart, rangeEnd]（含端点日期）的日程，并把重复日程展开为发生实例。
     *
     * @throws IOException 文件不存在、不可读或 ICS 格式无法解析
     */
    public List<CalendarEvent> eventsBetween(Path file, LocalDate rangeStart, LocalDate rangeEnd)
            throws IOException {
        if (rangeEnd.isBefore(rangeStart)) {
            return List.of();
        }
        List<ParsedEvent> parsed = parse(file);
        Set<String> overridden = new HashSet<>();
        for (ParsedEvent event : parsed) {
            if (event.recurrenceId() != null) {
                overridden.add(event.uid() + "@" + event.recurrenceId());
            }
        }
        List<CalendarEvent> result = new ArrayList<>();
        for (ParsedEvent event : parsed) {
            if (event.recurrenceId() != null) {
                CalendarEvent occurrence = event.toCalendarEvent(event.start());
                if (overlaps(occurrence, rangeStart, rangeEnd)) {
                    result.add(occurrence);
                }
                continue;
            }
            if (event.recurrence() == null) {
                CalendarEvent occurrence = event.toCalendarEvent(event.start());
                if (overlaps(occurrence, rangeStart, rangeEnd)) {
                    result.add(occurrence);
                }
            } else {
                expandRecurring(event, rangeStart, rangeEnd, overridden, result);
            }
        }
        result.sort((left, right) -> {
            int byStart = left.start().compareTo(right.start());
            return byStart != 0 ? byStart : left.summary().compareTo(right.summary());
        });
        return result;
    }

    private static boolean overlaps(CalendarEvent event, LocalDate rangeStart, LocalDate rangeEnd) {
        if (event.allDay()) {
            return !event.startDate().isAfter(rangeEnd)
                    && event.end().toLocalDate().isAfter(rangeStart);
        }
        return !event.startDate().isBefore(rangeStart) && !event.startDate().isAfter(rangeEnd);
    }

    private void expandRecurring(ParsedEvent event, LocalDate rangeStart, LocalDate rangeEnd,
                                 Set<String> overridden, List<CalendarEvent> result) {
        Recurrence rule = event.recurrence();
        LocalDate startDate = event.start().toLocalDate();
        Duration duration = Duration.between(event.start(), event.end());
        if (duration.isNegative() || duration.isZero()) {
            duration = event.allDay() ? Duration.ofDays(1) : Duration.ofHours(1);
        }
        int generated = 0;
        LocalDate limit = rule.untilDate() == null || rule.untilDate().isAfter(rangeEnd)
                ? rangeEnd : rule.untilDate();
        if (limit.isBefore(startDate)) {
            return;
        }
        // 遍历候选日期并在计数时包含区间开始前的实例，保证 COUNT 语义正确。
        for (LocalDate date = startDate; !date.isAfter(limit); date = date.plusDays(1)) {
            if (!matches(date, startDate, rule)) {
                continue;
            }
            generated++;
            if (rule.count() != null && generated > rule.count()) {
                break;
            }
            if (event.exDates().contains(date)
                    || overridden.contains(event.uid() + "@" + date)) {
                continue;
            }
            if (date.isBefore(rangeStart)) {
                continue;
            }
            LocalDateTime occurrenceStart = LocalDateTime.of(date, event.start().toLocalTime());
            CalendarEvent occurrence = event.toCalendarEvent(occurrenceStart);
            if (overlaps(occurrence, rangeStart, rangeEnd)) {
                result.add(occurrence);
            }
        }
    }

    private static boolean matches(LocalDate date, LocalDate startDate, Recurrence rule) {
        if (date.isBefore(startDate)) {
            return false;
        }
        int interval = rule.interval();
        return switch (rule.frequency()) {
            case "DAILY" -> ChronoUnit.DAYS.between(startDate, date) % interval == 0;
            case "WEEKLY" -> {
                if (!rule.byDays().isEmpty() && !rule.byDays().contains(date.getDayOfWeek())) {
                    yield false;
                }
                LocalDate startWeek = startDate.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                LocalDate dateWeek = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                long weeks = ChronoUnit.WEEKS.between(startWeek, dateWeek);
                yield weeks % interval == 0 && (rule.byDays().isEmpty()
                        ? date.getDayOfWeek() == startDate.getDayOfWeek() : true);
            }
            case "MONTHLY" -> {
                if (ChronoUnit.MONTHS.between(startDate.withDayOfMonth(1),
                        date.withDayOfMonth(1)) % interval != 0) {
                    yield false;
                }
                yield rule.monthDays().isEmpty()
                        ? date.getDayOfMonth() == startDate.getDayOfMonth()
                        : rule.monthDays().contains(date.getDayOfMonth());
            }
            case "YEARLY" -> date.getMonth() == startDate.getMonth()
                    && (date.getYear() - startDate.getYear()) % interval == 0
                    && (rule.monthDays().isEmpty()
                    ? date.getDayOfMonth() == startDate.getDayOfMonth()
                    : rule.monthDays().contains(date.getDayOfMonth()));
            default -> false;
        };
    }

    private List<ParsedEvent> parse(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<String> lines = unfold(text);
        List<ParsedEvent> events = new ArrayList<>();
        int index = 0;
        while (index < lines.size()) {
            if ("BEGIN:VEVENT".equalsIgnoreCase(lines.get(index).strip())) {
                index++;
                int depth = 1;
                List<String> properties = new ArrayList<>();
                while (index < lines.size() && depth > 0) {
                    String line = lines.get(index++).strip();
                    String upper = line.toUpperCase(Locale.ROOT);
                    if (upper.startsWith("BEGIN:")) {
                        depth++;
                    } else if (upper.startsWith("END:")) {
                        depth--;
                        if (depth == 0) {
                            break;
                        }
                    } else if (depth == 1) {
                        properties.add(line);
                    }
                }
                ParsedEvent event = parseEvent(properties);
                if (event != null) {
                    events.add(event);
                }
            } else {
                index++;
            }
        }
        return events;
    }

    private ParsedEvent parseEvent(List<String> lines) {
        Map<String, Property> first = new LinkedHashMap<>();
        List<Property> exdateProperties = new ArrayList<>();
        for (String line : lines) {
            Property property = parseProperty(line);
            if (property == null) {
                continue;
            }
            if ("EXDATE".equals(property.name())) {
                exdateProperties.add(property);
            } else {
                first.putIfAbsent(property.name(), property);
            }
        }
        Property startProperty = first.get("DTSTART");
        if (startProperty == null) {
            return null;
        }
        ParsedDateTime start = parseDateTime(startProperty);
        if (start == null) {
            return null;
        }
        ParsedDateTime end = first.containsKey("DTEND")
                ? parseDateTime(first.get("DTEND")) : null;
        LocalDateTime endValue = end == null ? null : end.dateTime();
        if (endValue == null) {
            String durationText = first.containsKey("DURATION")
                    ? first.get("DURATION").value() : "";
            Duration duration = parseDuration(durationText);
            if (duration == null) {
                duration = start.allDay() ? Duration.ofDays(1) : Duration.ofHours(1);
            }
            endValue = start.dateTime().plus(duration);
        }
        if (!endValue.isAfter(start.dateTime())) {
            endValue = start.dateTime().plus(start.allDay() ? Duration.ofDays(1) : Duration.ofHours(1));
        }
        String uid = first.containsKey("UID") ? first.get("UID").value() : "";
        if (uid.isBlank()) {
            uid = "generated-" + start.dateTime() + "-" + first.getOrDefault("SUMMARY",
                    new Property("SUMMARY", Map.of(), "")).value();
        }
        String summary = unescapeText(first.containsKey("SUMMARY")
                ? first.get("SUMMARY").value() : "");
        if (summary.isBlank()) {
            summary = "未命名日程";
        }
        String location = unescapeText(first.containsKey("LOCATION")
                ? first.get("LOCATION").value() : "");
        Recurrence recurrence = first.containsKey("RRULE")
                ? parseRecurrence(first.get("RRULE").value()) : null;
        LocalDate recurrenceId = null;
        if (first.containsKey("RECURRENCE-ID")) {
            ParsedDateTime recurrenceStart = parseDateTime(first.get("RECURRENCE-ID"));
            if (recurrenceStart != null) {
                recurrenceId = recurrenceStart.dateTime().toLocalDate();
            }
        }
        Set<LocalDate> exDates = new HashSet<>();
        for (Property exdate : exdateProperties) {
            for (String piece : exdate.value().split(",")) {
                ParsedDateTime parsed = parseDateTimeValue(piece,
                        exdate.params().get("TZID"), exdate.params().get("VALUE"));
                if (parsed != null) {
                    exDates.add(parsed.dateTime().toLocalDate());
                }
            }
        }
        return new ParsedEvent(uid, summary, start.dateTime(), endValue, start.allDay(),
                location, recurrence, recurrenceId, exDates);
    }

    private ParsedDateTime parseDateTime(Property property) {
        return parseDateTimeValue(property.value(), property.params().get("TZID"),
                property.params().get("VALUE"));
    }

    private ParsedDateTime parseDateTimeValue(String rawValue, String tzid, String valueType) {
        String value = rawValue == null ? "" : rawValue.strip();
        if (value.isEmpty()) {
            return null;
        }
        boolean dateOnly = "DATE".equalsIgnoreCase(valueType)
                || (value.length() == 8 && !value.contains("T"));
        try {
            if (dateOnly) {
                return new ParsedDateTime(LocalDate.parse(value, BASIC_DATE).atStartOfDay(), true);
            }
            boolean utc = value.endsWith("Z");
            String dateTimePart = utc ? value.substring(0, value.length() - 1) : value;
            LocalDateTime local = LocalDateTime.parse(dateTimePart, BASIC_DATE_TIME);
            if (utc) {
                return new ParsedDateTime(
                        local.atZone(java.time.ZoneOffset.UTC)
                                .withZoneSameInstant(zone).toLocalDateTime(), false);
            }
            if (tzid != null && !tzid.isBlank()) {
                ZoneId eventZone = resolveZone(tzid);
                return new ParsedDateTime(ZonedDateTime.of(local, eventZone)
                        .withZoneSameInstant(zone).toLocalDateTime(), false);
            }
            return new ParsedDateTime(local, false);
        } catch (java.time.DateTimeException e) {
            return null;
        }
    }

    private ZoneId resolveZone(String tzid) {
        String normalized = tzid.strip().replace("\"", "");
        String mapped = WINDOWS_ZONES.getOrDefault(normalized, normalized);
        try {
            return ZoneId.of(mapped);
        } catch (java.time.DateTimeException e) {
            return zone;
        }
    }

    private static Recurrence parseRecurrence(String text) {
        Map<String, String> parts = new HashMap<>();
        for (String part : text.split(";")) {
            int equals = part.indexOf('=');
            if (equals > 0) {
                parts.put(part.substring(0, equals).toUpperCase(Locale.ROOT),
                        part.substring(equals + 1).toUpperCase(Locale.ROOT));
            }
        }
        String frequency = parts.getOrDefault("FREQ", "");
        int interval = 1;
        try {
            interval = Math.max(1, Integer.parseInt(parts.getOrDefault("INTERVAL", "1")));
        } catch (NumberFormatException ignored) {
            // keep default interval
        }
        Integer count = null;
        if (parts.containsKey("COUNT")) {
            try {
                count = Integer.parseInt(parts.get("COUNT"));
            } catch (NumberFormatException ignored) {
                // ignore malformed count
            }
        }
        EnumSet<DayOfWeek> byDays = EnumSet.noneOf(DayOfWeek.class);
        if (parts.containsKey("BYDAY")) {
            for (String day : parts.get("BYDAY").split(",")) {
                String token = day.replaceAll("[+-]?\\d+", "");
                switch (token) {
                    case "MO" -> byDays.add(DayOfWeek.MONDAY);
                    case "TU" -> byDays.add(DayOfWeek.TUESDAY);
                    case "WE" -> byDays.add(DayOfWeek.WEDNESDAY);
                    case "TH" -> byDays.add(DayOfWeek.THURSDAY);
                    case "FR" -> byDays.add(DayOfWeek.FRIDAY);
                    case "SA" -> byDays.add(DayOfWeek.SATURDAY);
                    case "SU" -> byDays.add(DayOfWeek.SUNDAY);
                    default -> {
                    }
                }
            }
        }
        Set<Integer> monthDays = new HashSet<>();
        if (parts.containsKey("BYMONTHDAY")) {
            for (String day : parts.get("BYMONTHDAY").split(",")) {
                try {
                    int value = Integer.parseInt(day);
                    if (value > 0 && value <= 31) {
                        monthDays.add(value);
                    }
                } catch (NumberFormatException ignored) {
                    // ignore malformed value
                }
            }
        }
        LocalDate untilDate = null;
        if (parts.containsKey("UNTIL")) {
            String until = parts.get("UNTIL");
            try {
                if (until.length() >= 8) {
                    untilDate = LocalDate.parse(until.substring(0, 8), BASIC_DATE);
                }
            } catch (DateTimeParseException ignored) {
                // treat as unbounded
            }
        }
        return new Recurrence(frequency, interval, count, untilDate, byDays, monthDays);
    }

    private static Property parseProperty(String line) {
        int colon = line.indexOf(':');
        if (colon <= 0) {
            return null;
        }
        String[] left = line.substring(0, colon).split(";");
        String name = left[0].toUpperCase(Locale.ROOT);
        Map<String, String> params = new HashMap<>();
        for (int i = 1; i < left.length; i++) {
            int equals = left[i].indexOf('=');
            if (equals > 0) {
                params.put(left[i].substring(0, equals).toUpperCase(Locale.ROOT),
                        left[i].substring(equals + 1).replace("\"", ""));
            }
        }
        return new Property(name, params, line.substring(colon + 1));
    }

    private static List<String> unfold(String text) {
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        List<String> lines = new ArrayList<>();
        for (String line : normalized.split("\n", -1)) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && !lines.isEmpty()) {
                int last = lines.size() - 1;
                lines.set(last, lines.get(last) + line.substring(1));
            } else {
                lines.add(line);
            }
        }
        return lines;
    }

    private static String unescapeText(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                switch (next) {
                    case 'n', 'N' -> result.append('\n');
                    case ',', ';', '\\' -> result.append(next);
                    default -> result.append(next);
                }
            } else {
                result.append(current);
            }
        }
        return result.toString().strip();
    }

    private static Duration parseDuration(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?")
                .matcher(value.strip().toUpperCase(Locale.ROOT));
        if (!matcher.matches()) {
            return null;
        }
        long days = parseGroup(matcher.group(1));
        long hours = parseGroup(matcher.group(2));
        long minutes = parseGroup(matcher.group(3));
        long seconds = parseGroup(matcher.group(4));
        Duration duration = Duration.ofDays(days).plusHours(hours)
                .plusMinutes(minutes).plusSeconds(seconds);
        return duration.isZero() ? null : duration;
    }

    private static long parseGroup(String value) {
        return value == null ? 0 : Long.parseLong(value);
    }

    private record Property(String name, Map<String, String> params, String value) {
    }

    private record ParsedDateTime(LocalDateTime dateTime, boolean allDay) {
    }

    private record Recurrence(String frequency, int interval, Integer count,
                              LocalDate untilDate, Set<DayOfWeek> byDays,
                              Set<Integer> monthDays) {
    }

    private record ParsedEvent(String uid, String summary, LocalDateTime start,
                               LocalDateTime end, boolean allDay, String location,
                               Recurrence recurrence, LocalDate recurrenceId,
                               Set<LocalDate> exDates) {
        CalendarEvent toCalendarEvent(LocalDateTime occurrenceStart) {
            return new CalendarEvent(uid + "@" + occurrenceStart, summary, occurrenceStart,
                    occurrenceStart.plus(Duration.between(start, end)), allDay, location);
        }
    }
}
