package com.kaoyan11408.service;

import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.ReviewSchedule;
import com.kaoyan11408.model.ReviewLogDetail;
import com.kaoyan11408.repository.QuestionRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 今日到期列表与复习提交；提交会同时更新错题排期并写入复习日志。 */
public final class ReviewService {
    private final QuestionRepository repository;
    private final Clock clock;

    public ReviewService(QuestionRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** 到期包含今天和此前逾期的错题，并沿用错题本现有排序。 */
    public List<Question> dueQuestions() {
        LocalDate today = today();
        return repository.findAll(null, null).stream()
                .filter(question -> !question.nextReviewAt().isAfter(today))
                .toList();
    }

    public int reviewedTodayCount() {
        return repository.countReviewsOn(today());
    }

    /** 每个日期已经完成的复习条数，用于复习日历标记。 */
    public Map<LocalDate, Integer> reviewCountsByDate() {
        return repository.reviewCountsByDate();
    }

    public List<ReviewLogDetail> reviewDetailsOn(LocalDate date) {
        return repository.findReviewDetailsOn(date);
    }

    public ReviewSchedule scheduleFor(Question question, MasteryLevel result) {
        return ReviewScheduler.next(result, question.proficiencyStep(), today());
    }

    /** 提交本次复习结果，返回更新后的错题。 */
    public Question review(long questionId, MasteryLevel result, boolean isCorrect) {
        Objects.requireNonNull(result, "复习结果不能为空");
        Question existing = repository.findById(questionId)
                .orElseThrow(() -> new ValidationException("错题不存在或已被删除"));
        ReviewSchedule schedule = ReviewScheduler.next(
                result, existing.proficiencyStep(), today());
        LocalDateTime reviewedAt = LocalDateTime.now(clock).withNano(0);
        repository.recordReview(
                questionId, result, isCorrect, schedule.newStep(), schedule.intervalDays(),
                schedule.nextReviewAt(), reviewedAt, ""
        );
        return new Question(
                existing.id(), existing.subject(), existing.subsubject(), existing.chapter(),
                existing.topic(), existing.questionSummary(), existing.errorReason(),
                existing.personalNote(), result, schedule.newStep(), existing.createdAt(),
                schedule.nextReviewAt()
        );
    }
}
