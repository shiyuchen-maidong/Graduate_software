package com.kaoyan11408.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * 中国法定节假日与调休上班日（离线数据）。
 * 数据来源于中国政府网发布的国务院办公厅年度节假日安排。
 */
public final class HolidayService {
    public enum Kind {
        HOLIDAY, WORKDAY
    }

    public record HolidayInfo(String name, Kind kind) {
        public boolean isHoliday() {
            return kind == Kind.HOLIDAY;
        }
    }

    private static final String DATA_RESOURCE = "/calendar/cn_holidays.tsv";
    private final Map<LocalDate, HolidayInfo> entries;
    private final TreeSet<Integer> coveredYears;

    private HolidayService(Map<LocalDate, HolidayInfo> entries) {
        this.entries = Map.copyOf(entries);
        this.coveredYears = new TreeSet<>();
        for (LocalDate date : entries.keySet()) {
            coveredYears.add(date.getYear());
        }
    }

    public static HolidayService loadDefault() {
        Map<LocalDate, HolidayInfo> entries = new HashMap<>();
        InputStream stream = HolidayService.class.getResourceAsStream(DATA_RESOURCE);
        if (stream == null) {
            throw new IllegalStateException("缺少节假日数据：" + DATA_RESOURCE);
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.strip();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] fields = trimmed.split("\t");
                if (fields.length != 4) {
                    throw new IllegalStateException("节假日数据格式错误：" + line);
                }
                LocalDate start = LocalDate.parse(fields[0]);
                LocalDate end = LocalDate.parse(fields[1]);
                Kind kind;
                if ("holiday".equals(fields[3])) {
                    kind = Kind.HOLIDAY;
                } else if ("workday".equals(fields[3])) {
                    kind = Kind.WORKDAY;
                } else {
                    throw new IllegalStateException("未知的节假日类型：" + fields[3]);
                }
                HolidayInfo info = new HolidayInfo(fields[2], kind);
                for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                    if (entries.putIfAbsent(date, info) != null) {
                        throw new IllegalStateException("节假日数据日期重复：" + date);
                    }
                }
            }
        } catch (IOException | DateTimeParseException e) {
            throw new IllegalStateException("读取节假日数据失败", e);
        }
        return new HolidayService(entries);
    }

    public Optional<HolidayInfo> find(LocalDate date) {
        return Optional.ofNullable(entries.get(date));
    }

    public boolean coversYear(int year) {
        return coveredYears.contains(year);
    }

    public String coverageText(int year) {
        if (!coveredYears.contains(year)) {
            return "该年份暂无节假日数据";
        }
        return "节假日：" + coveredYears.first()
                + "–" + coveredYears.last() + "（离线数据）";
    }
}
