package com.kaoyan11408.service;

import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanDraft;
import com.kaoyan11408.model.StudyPlanImage;
import com.kaoyan11408.repository.StudyPlanRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class StudyPlanService {
    public static final int MAX_IMAGES = 6;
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

    public LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    public List<StudyPlan> plansOn(LocalDate date) {
        return repository.findAll().stream()
                .filter(plan -> plan.planDate().equals(date))
                .toList();
    }

    public StudyPlan create(StudyPlanDraft draft) {
        return create(draft, List.of());
    }

    public StudyPlan create(StudyPlanDraft draft, List<NewImage> images) {
        StudyPlanDraft normalized = normalize(draft);
        ensureNoOverlap(normalized, null);
        List<NewImage> checkedImages = validateImages(images);
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        StudyPlan saved = repository.insert(normalized, now);
        if (!checkedImages.isEmpty()) {
            repository.replaceImages(saved.id(), checkedImages, now);
        }
        return saved;
    }

    public StudyPlan update(long id, StudyPlanDraft draft) {
        return update(id, draft, null);
    }

    public StudyPlan update(long id, StudyPlanDraft draft, List<NewImage> images) {
        if (repository.findById(id).isEmpty()) {
            throw new ValidationException("学习计划不存在或已被删除");
        }
        StudyPlanDraft normalized = normalize(draft);
        ensureNoOverlap(normalized, id);
        List<NewImage> checkedImages = images == null ? null : validateImages(images);
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        if (!repository.update(id, normalized, now)) {
            throw new ValidationException("学习计划不存在或已被删除");
        }
        if (checkedImages != null) {
            repository.replaceImages(id, checkedImages, now);
        }
        return repository.findById(id)
                .orElseThrow(() -> new ValidationException("学习计划不存在或已被删除"));
    }

    public List<StudyPlanImage> images(long planId) {
        return repository.findImages(planId);
    }

    public boolean delete(long id) {
        return repository.delete(id);
    }

    public boolean setCompleted(long id, boolean completed) {
        if (repository.findById(id).isEmpty()) {
            throw new ValidationException("学习计划不存在或已被删除");
        }
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        if (!repository.setCompleted(id, completed, completed ? now : null, now)) {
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
        if (start.isEmpty() != end.isEmpty()) {
            throw new ValidationException("请同时设置开始时间和结束时间");
        }
        if (!start.isEmpty() && !end.isEmpty()
                && LocalTime.parse(start, OUTPUT_TIME).isAfter(LocalTime.parse(end, OUTPUT_TIME))) {
            throw new ValidationException("结束时间不能早于开始时间");
        }
        return new StudyPlanDraft(date, subject, title, content, start, end);
    }

    private static List<NewImage> validateImages(List<NewImage> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        if (images.size() > MAX_IMAGES) {
            throw new ValidationException("每个学习计划最多添加 " + MAX_IMAGES + " 张图片");
        }
        for (NewImage image : images) {
            if (image == null || image.data() == null || image.data().length == 0) {
                throw new ValidationException("图片内容不能为空");
            }
            if (image.data().length > QuestionService.MAX_IMAGE_BYTES) {
                throw new ValidationException("单张图片不能超过 8MB");
            }
            if (image.width() <= 0 || image.height() <= 0) {
                throw new ValidationException("图片尺寸不正确");
            }
        }
        return List.copyOf(images);
    }

    private void ensureNoOverlap(StudyPlanDraft draft, Long excludeId) {
        if (draft.startTime().isEmpty() || draft.endTime().isEmpty()) {
            return;
        }
        for (StudyPlan existing : repository.findAll()) {
            if ((excludeId != null && existing.id() == excludeId)
                    || !existing.planDate().equals(draft.planDate())) {
                continue;
            }
            if (overlaps(draft.startTime(), draft.endTime(),
                    existing.startTime(), existing.endTime())) {
                throw new ValidationException("时间段与「" + existing.title() + "」（"
                        + existing.startTime() + "–" + existing.endTime()
                        + "）重叠，请调整时间");
            }
        }
    }

    /** 返回已有计划之间的时间重叠关系，key 为计划 id。 */
    public Map<Long, List<StudyPlan>> conflictsByPlan(List<StudyPlan> plans) {
        Map<Long, List<StudyPlan>> conflicts = new LinkedHashMap<>();
        for (int i = 0; i < plans.size(); i++) {
            StudyPlan left = plans.get(i);
            for (int j = i + 1; j < plans.size(); j++) {
                StudyPlan right = plans.get(j);
                if (!left.planDate().equals(right.planDate())) {
                    continue;
                }
                if (overlaps(left.startTime(), left.endTime(),
                        right.startTime(), right.endTime())) {
                    conflicts.computeIfAbsent(left.id(), ignored -> new ArrayList<>()).add(right);
                    conflicts.computeIfAbsent(right.id(), ignored -> new ArrayList<>()).add(left);
                }
            }
        }
        return conflicts;
    }

    private static boolean overlaps(String aStart, String aEnd, String bStart, String bEnd) {
        if (aStart == null || aStart.isBlank() || aEnd == null || aEnd.isBlank()
                || bStart == null || bStart.isBlank() || bEnd == null || bEnd.isBlank()) {
            return false;
        }
        LocalTime startA = LocalTime.parse(aStart, OUTPUT_TIME);
        LocalTime endA = LocalTime.parse(aEnd, OUTPUT_TIME);
        LocalTime startB = LocalTime.parse(bStart, OUTPUT_TIME);
        LocalTime endB = LocalTime.parse(bEnd, OUTPUT_TIME);
        return startA.isBefore(endB) && startB.isBefore(endA);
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
