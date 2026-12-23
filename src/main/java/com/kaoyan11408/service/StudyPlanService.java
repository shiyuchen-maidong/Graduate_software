package com.kaoyan11408.service;

import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanDraft;
import com.kaoyan11408.repository.StudyPlanRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

public final class StudyPlanService {
    private static final DateTimeFormatter INPUT_TIME = DateTimeFormatter.ofPattern("H:mm");
    private static final DateTimeFormatter OUTPUT_TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final StudyPlanRepository repository;
    private final Clock clock;

    public StudyPlanService(StudyPlanRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<StudyPlan> allPlans() {
        return repository.findAll();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public List<StudyPlan> plansOn(LocalDate date) {
        return repository.findAll().stream()
                .filter(plan -> plan.planDate().equals(date))
                .toList();
    }

    public StudyPlan create(StudyPlanDraft draft) {
        StudyPlanDraft normalized = normalize(draft);
        return repository.insert(normalized, LocalDateTime.now(clock).withNano(0));
    }

    public StudyPlan update(long id, StudyPlanDraft draft) {
        if (repository.findById(id).isEmpty()) {
            throw new ValidationException("学习计划不存在或已被删除");
        }
        StudyPlanDraft normalized = normalize(draft);
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        if (!repository.update(id, normalized, now)) {
            throw new ValidationException("学习计划不存在或已被删除");
        }
        return repository.findById(id)
                .orElseThrow(() -> new ValidationException("学习计划不存在或已被删除"));
    }

    public boolean delete(long id) {
        return repository.delete(id);
    }

    public boolean setCompleted(long id, boolean completed) {
        if (repository.findById(id).isEmpty()) {
            throw new ValidationException("学习计划不存在或已被删除");
        }
        if (!repository.setCompleted(id, completed, LocalDateTime.now(clock).withNano(0))) {
            throw new ValidationException("学习计划不存在或已被删除");
        }
        return true;
    }

    private static StudyPlanDraft normalize(StudyPlanDraft draft) {
        Objects.requireNonNull(draft, "学习计划不能为空");
        LocalDate date = draft.planDate();
        if (date == null) {
            throw new ValidationException("请选择计划日期");
        }
        String subject = draft.subject() == null ? "" : draft.subject().strip();
        if (!StudyConstants.SUBJECTS.contains(subject)) {
            throw new ValidationException("请选择科目");
        }
        String title = draft.title() == null ? "" : draft.title().strip();
        if (title.isEmpty()) {
            throw new ValidationException("学习事件不能为空");
        }
        String content = draft.content() == null ? "" : draft.content().strip();
        String start = normalizeTime(draft.startTime());
        String end = normalizeTime(draft.endTime());
        if (!start.isEmpty() && !end.isEmpty()
                && LocalTime.parse(start, OUTPUT_TIME).isAfter(LocalTime.parse(end, OUTPUT_TIME))) {
            throw new ValidationException("结束时间不能早于开始时间");
        }
        return new StudyPlanDraft(date, subject, title, content, start, end);
    }

    private static String normalizeTime(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            return LocalTime.parse(value.strip(), INPUT_TIME).format(OUTPUT_TIME);
        } catch (DateTimeParseException e) {
            throw new ValidationException("时间格式应为 HH:mm，例如 08:00");
        }
    }
}
