package com.kaoyan11408.service;

import com.kaoyan11408.model.StudyLogEntry;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 将手动打卡和番茄钟学习记录按科目合并时间段：重叠部分只计算一次。
 * 一条记录的时间段按 [created_at - minutes, created_at] 处理。
 */
public final class StudyTimeCalculator {
    private StudyTimeCalculator() {
    }

    public record Summary(int sessions, int minutes, Map<String, Integer> minutesBySubject) {
    }

    public static Summary summarize(List<StudyLogEntry> entries) {
        Map<String, List<StudyLogEntry>> bySubject = new LinkedHashMap<>();
        for (String subject : StudyConstants.SUBJECTS) {
            bySubject.put(subject, new ArrayList<>());
        }
        for (StudyLogEntry entry : entries) {
            if (entry != null && entry.minutes() > 0 && entry.createdAt() != null) {
                bySubject.computeIfAbsent(entry.subject(), ignored -> new ArrayList<>()).add(entry);
            }
        }
        int sessions = 0;
        int totalMinutes = 0;
        Map<String, Integer> minutesBySubject = new LinkedHashMap<>();
        for (Map.Entry<String, List<StudyLogEntry>> subjectGroup : bySubject.entrySet()) {
            List<StudyLogEntry> subjectEntries = subjectGroup.getValue();
            subjectEntries.sort(Comparator.comparing(StudyLogEntry::createdAt));
            LocalDateTime currentStart = null;
            LocalDateTime currentEnd = null;
            int subjectMinutes = 0;
            for (StudyLogEntry entry : subjectEntries) {
                LocalDateTime end = entry.createdAt();
                LocalDateTime start = end.minusMinutes(entry.minutes());
                if (currentEnd == null) {
                    currentStart = start;
                    currentEnd = end;
                } else if (start.isBefore(currentEnd)) {
                    // 严格重叠才合并；首尾相接的两段学习算两次独立打卡。
                    if (end.isAfter(currentEnd)) {
                        currentEnd = end;
                    }
                } else {
                    subjectMinutes += (int) Duration.between(currentStart, currentEnd).toMinutes();
                    sessions++;
                    currentStart = start;
                    currentEnd = end;
                }
            }
            if (currentEnd != null) {
                subjectMinutes += (int) Duration.between(currentStart, currentEnd).toMinutes();
                sessions++;
            }
            minutesBySubject.put(subjectGroup.getKey(), subjectMinutes);
            totalMinutes += subjectMinutes;
        }
        return new Summary(sessions, totalMinutes, minutesBySubject);
    }
}
