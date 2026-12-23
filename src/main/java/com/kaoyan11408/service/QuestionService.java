package com.kaoyan11408.service;

import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NewQuestion;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionAnswer;
import com.kaoyan11408.model.QuestionDraft;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.model.ReviewSchedule;
import com.kaoyan11408.repository.QuestionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

public final class QuestionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(QuestionService.class);
    public static final int MAX_IMAGES = 6;
    public static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;

    private final QuestionRepository repository;
    private final Clock clock;

    public QuestionService(QuestionRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public Question addQuestion(QuestionDraft draft) {
        return addQuestion(draft, List.of());
    }

    public Question addQuestion(QuestionDraft draft, List<NewImage> images) {
        Objects.requireNonNull(draft, "错题内容不能为空");
        NormalizedQuestion fields = normalize(draft);
        List<NewImage> checkedImages = validateImages(images);
        MasteryLevel level = draft.masteryLevel() == null
                ? MasteryLevel.STILL_WRONG : draft.masteryLevel();
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        LocalDate today = LocalDate.now(clock);
        ReviewSchedule schedule = ReviewScheduler.next(level, 0, today);
        NewQuestion question = new NewQuestion(
                fields.subject(), fields.subsubject(), fields.chapter(), fields.topic(),
                fields.summary(), fields.reason(), fields.note(), level,
                schedule.newStep(), now, schedule.nextReviewAt()
        );
        Question saved = checkedImages.isEmpty()
                ? repository.insert(question)
                : repository.insert(question, checkedImages);
        LOGGER.info("已添加错题 #{}，科目={}，下次复习={}（{} 天后），图片={} 张",
                saved.id(), saved.subjectLabel(), saved.nextReviewAt(),
                schedule.intervalDays(), checkedImages.size());
        return saved;
    }

    /** 修改错题内容与图片；修改掌握等级时按同一固定规则重新计算下次复习日期。 */
    public Question updateQuestion(long id, QuestionDraft draft, List<NewImage> images) {
        Objects.requireNonNull(draft, "错题内容不能为空");
        Question existing = repository.findById(id)
                .orElseThrow(() -> new ValidationException("错题不存在或已被删除"));
        NormalizedQuestion fields = normalize(draft);
        List<NewImage> checkedImages = validateImages(images);
        MasteryLevel requestedLevel = draft.masteryLevel() == null
                ? existing.masteryLevel() : draft.masteryLevel();
        MasteryLevel level = existing.masteryLevel();
        int step = existing.proficiencyStep();
        LocalDate nextReviewAt = existing.nextReviewAt();
        if (requestedLevel != existing.masteryLevel()) {
            ReviewSchedule schedule = ReviewScheduler.next(
                    requestedLevel, existing.proficiencyStep(), LocalDate.now(clock));
            level = requestedLevel;
            step = schedule.newStep();
            nextReviewAt = schedule.nextReviewAt();
        }
        Question updated = new Question(
                existing.id(), fields.subject(), fields.subsubject(), fields.chapter(), fields.topic(),
                fields.summary(), fields.reason(), fields.note(), level,
                step, existing.createdAt(), nextReviewAt
        );
        Question saved = repository.update(updated, checkedImages);
        LOGGER.info("已更新错题 #{}，掌握等级={}，下次复习={}，图片={} 张",
                id, saved.masteryLevel(), saved.nextReviewAt(), checkedImages.size());
        return saved;
    }

    public boolean deleteQuestion(long id) {
        boolean deleted = repository.delete(id);
        if (deleted) {
            LOGGER.info("已删除错题 #{}", id);
        }
        return deleted;
    }

    public int deleteQuestions(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        List<Long> uniqueIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (uniqueIds.isEmpty()) {
            return 0;
        }
        int deleted = repository.deleteAll(uniqueIds);
        LOGGER.info("批量删除了 {} 道错题", deleted);
        return deleted;
    }

    /**
     * 批量标记掌握等级。与单题编辑保持一致：
     * 等级未变则保留原排期；等级改变则从今天起按固定规则重排。
     */
    public int setMasteryFor(Collection<Long> ids, MasteryLevel level) {
        Objects.requireNonNull(level, "掌握等级不能为空");
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LocalDate today = LocalDate.now(clock);
        List<Question> updated = new ArrayList<>();
        for (Long id : ids.stream().filter(Objects::nonNull).distinct().toList()) {
            Question existing = repository.findById(id).orElse(null);
            if (existing == null) {
                continue;
            }
            int step = existing.proficiencyStep();
            LocalDate nextReviewAt = existing.nextReviewAt();
            if (existing.masteryLevel() != level) {
                ReviewSchedule schedule = ReviewScheduler.next(level, step, today);
                step = schedule.newStep();
                nextReviewAt = schedule.nextReviewAt();
            }
            updated.add(new Question(
                    existing.id(), existing.subject(), existing.subsubject(), existing.chapter(),
                    existing.topic(), existing.questionSummary(), existing.errorReason(),
                    existing.personalNote(), level, step, existing.createdAt(), nextReviewAt
            ));
        }
        if (updated.isEmpty()) {
            return 0;
        }
        int changed = repository.updateMasteryBatch(updated);
        LOGGER.info("批量标记掌握等级：{}，处理 {} 道错题", level.label(), changed);
        return changed;
    }

    public List<String> chapters(String subject) {
        return repository.listChapters(validatedSubject(subject));
    }

    public List<QuestionImage> images(long questionId) {
        return repository.findImages(questionId);
    }

    public QuestionAnswer answerFor(long questionId) {
        return repository.findAnswer(questionId);
    }

    /** 答案与题目内容分开保存；答案图片不会混入题目图片列表。 */
    public void saveAnswer(long questionId, String text, List<NewImage> images) {
        repository.findById(questionId)
                .orElseThrow(() -> new ValidationException("错题不存在或已被删除"));
        String answer = text == null ? "" : text.strip();
        List<NewImage> checkedImages = validateImages(images);
        if (answer.isEmpty() && checkedImages.isEmpty()) {
            throw new ValidationException("答案内容不能为空（可填写文字或添加图片）");
        }
        repository.saveAnswer(
                questionId, answer, checkedImages, LocalDateTime.now(clock).withNano(0));
        LOGGER.info("已保存错题 #{} 的答案：文字 {} 字，图片 {} 张",
                questionId, answer.length(), checkedImages.size());
    }

    public List<Question> listQuestions(String subjectFilter, String subsubjectFilter) {
        String subject = filterToNull(subjectFilter);
        String subsubject = filterToNull(subsubjectFilter);
        if (subject != null) {
            subject = validatedSubject(subject);
        }
        if (subsubject != null) {
            subsubject = subsubject.strip();
            if (!StudyConstants.CS408_SUBSUBJECTS.contains(subsubject)) {
                throw new ValidationException("408 子科目必须是：" + String.join("、", StudyConstants.CS408_SUBSUBJECTS));
            }
            if (subject != null && !StudyConstants.CS408.equals(subject)) {
                throw new ValidationException("只有 408 可以按子科目筛选");
            }
        }
        return repository.findAll(subject, subsubject);
    }

    public static long intervalDays(Question question) {
        return ChronoUnit.DAYS.between(question.createdAt().toLocalDate(), question.nextReviewAt());
    }

    private record NormalizedQuestion(
            String subject, String subsubject, String chapter, String topic,
            String summary, String reason, String note
    ) {
    }

    private static NormalizedQuestion normalize(QuestionDraft draft) {
        String subject = validatedSubject(draft.subject());
        String subsubject = validatedSubsubject(subject, draft.subsubject());
        String chapter = optionalText(draft.chapter());
        if (StudyConstants.MATHEMATICS.equals(subject) && !chapter.isEmpty()
                && !StudyConstants.MATH_CHAPTERS.contains(chapter)) {
            throw new ValidationException("数学的章节必须从目录中选择");
        }
        String topic = optionalText(draft.topic());
        String summary = optionalText(draft.questionSummary());
        String reason = optionalText(draft.errorReason());
        String note = optionalText(draft.personalNote());
        return new NormalizedQuestion(subject, subsubject, chapter, topic, summary, reason, note);
    }

    private static List<NewImage> validateImages(List<NewImage> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        if (images.size() > MAX_IMAGES) {
            throw new ValidationException("每道题最多添加 " + MAX_IMAGES + " 张图片");
        }
        for (NewImage image : images) {
            if (image == null || image.data() == null || image.data().length == 0) {
                throw new ValidationException("图片内容不能为空");
            }
            if (image.data().length > MAX_IMAGE_BYTES) {
                throw new ValidationException("单张图片不能超过 8MB");
            }
            if (image.width() <= 0 || image.height() <= 0) {
                throw new ValidationException("图片尺寸不正确");
            }
        }
        return List.copyOf(images);
    }

    private static String validatedSubject(String value) {
        String subject = requiredText(value, "科目");
        if (!StudyConstants.SUBJECTS.contains(subject)) {
            throw new ValidationException("科目必须是：" + String.join("、", StudyConstants.SUBJECTS));
        }
        return subject;
    }

    private static String validatedSubsubject(String subject, String value) {
        String text = value == null ? null : value.strip();
        if (StudyConstants.CS408.equals(subject)) {
            if (text != null && !text.isEmpty()
                    && !StudyConstants.CS408_SUBSUBJECTS.contains(text)) {
                throw new ValidationException("408 子科目必须是："
                        + String.join("、", StudyConstants.CS408_SUBSUBJECTS));
            }
            return text == null || text.isEmpty() ? null : text;
        }
        if (text != null && !text.isEmpty()) {
            throw new ValidationException("只有 408 可以填写子科目");
        }
        return null;
    }

    private static String requiredText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + "不能为空");
        }
        return value.strip();
    }

    private static String optionalText(String value) {
        return value == null ? "" : value.strip();
    }

    private static String filterToNull(String value) {
        if (value == null || value.isBlank() || StudyConstants.ALL.equals(value.strip())) {
            return null;
        }
        return value.strip();
    }
}
