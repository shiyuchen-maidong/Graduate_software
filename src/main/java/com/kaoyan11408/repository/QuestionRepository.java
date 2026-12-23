package com.kaoyan11408.repository;

import com.kaoyan11408.model.NewQuestion;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.QuestionAnswer;
import com.kaoyan11408.model.QuestionImage;
import com.kaoyan11408.model.ReviewLogDetail;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Collection;

public interface QuestionRepository {
    Question insert(NewQuestion question);

    Question insert(NewQuestion question, List<NewImage> images);

    Question update(Question question, List<NewImage> images);

    Optional<Question> findById(long id);

    List<QuestionImage> findImages(long questionId);

    QuestionAnswer findAnswer(long questionId);

    void saveAnswer(long questionId, String text, List<NewImage> images, LocalDateTime createdAt);

    List<String> listChapters(String subject, String subsubject);

    default List<String> listChapters(String subject) {
        return listChapters(subject, null);
    }

    boolean delete(long id);

    int deleteAll(Collection<Long> ids);

    int updateMasteryBatch(List<Question> questions);

    List<Question> findAll(String subject, String subsubject);

    int countReviewsOn(LocalDate date);

    void recordReview(long questionId, MasteryLevel result, Boolean isCorrect,
                      int newProficiencyStep,
                      int intervalDays, LocalDate nextReviewAt, LocalDateTime reviewedAt,
                      String note);

    Map<LocalDate, Integer> reviewCountsByDate();

    List<ReviewLogDetail> findReviewDetailsOn(LocalDate date);
}
