package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewQuestion;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.ReviewLogDetail;
import com.kaoyan11408.repository.JdbcQuestionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReviewServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-22T01:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 20, 9, 0);

    @TempDir
    Path tempDir;
    private Database database;
    private JdbcQuestionRepository repository;
    private ReviewService service;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("review-service.db"));
        database.migrate();
        repository = new JdbcQuestionRepository(database);
        service = new ReviewService(repository, CLOCK);
    }

    private Question insert(String subject, String subsubject, String chapter, String summary,
                            LocalDate nextReviewAt, int step) {
        return repository.insert(new NewQuestion(
                subject, subsubject, chapter, "考点", summary, "原因", "",
                MasteryLevel.STILL_WRONG, step, CREATED, nextReviewAt
        ));
    }

    private Question insertDue(String summary) {
        return insert("408", "操作系统", "操作系统概述", summary, TODAY, 0);
    }

    @Test
    void dueQuestionsIncludeTodayAndOverdueOnlyAndKeepListOrder() {
        insert("408", "操作系统", "操作系统概述", "今日到期", TODAY, 0);
        insert("408", "操作系统", "进程与线程", "明天到期", TODAY.plusDays(1), 0);
        insert("408", "数据结构", "绪论", "逾期题", TODAY.minusDays(2), 0);
        insert("数学", null, "第1讲 函数极限与连续", "数学到期", TODAY, 0);

        List<Question> due = service.dueQuestions();

        assertThat(due).extracting(Question::questionSummary)
                .containsExactly("数学到期", "逾期题", "今日到期");
        assertThat(service.today()).isEqualTo(TODAY);
        assertThat(service.reviewedTodayCount()).isZero();
    }

    @Test
    void reviewUpdatesQuestionScheduleAndWritesLogInOneTransaction() throws Exception {
        Question q = insertDue("连续熟练四次");
        LocalDate first = TODAY.plusDays(7);

        Question afterFirst = service.review(q.id(), MasteryLevel.SKILLED, true);
        assertThat(afterFirst.masteryLevel()).isEqualTo(MasteryLevel.SKILLED);
        assertThat(afterFirst.proficiencyStep()).isEqualTo(1);
        assertThat(afterFirst.nextReviewAt()).isEqualTo(first);
        assertThat(afterFirst.createdAt()).isEqualTo(q.createdAt());
        assertThat(afterFirst.questionSummary()).isEqualTo(q.questionSummary());
        assertThat(service.dueQuestions()).isEmpty();
        assertThat(service.reviewedTodayCount()).isEqualTo(1);

        assertThat(service.review(q.id(), MasteryLevel.SKILLED, true).nextReviewAt())
                .isEqualTo(TODAY.plusDays(15));
        assertThat(service.review(q.id(), MasteryLevel.SKILLED, true).nextReviewAt())
                .isEqualTo(TODAY.plusDays(30));
        Question afterFourth = service.review(q.id(), MasteryLevel.SKILLED, true);
        assertThat(afterFourth.proficiencyStep()).isEqualTo(3);
        assertThat(afterFourth.nextReviewAt()).isEqualTo(TODAY.plusDays(30));
        assertThat(service.reviewedTodayCount()).isEqualTo(4);

        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT result, interval_days, next_review_at, reviewed_at, note, is_correct
                     FROM review_logs WHERE question_id = ? ORDER BY id ASC
                     """)) {
            statement.setLong(1, q.id());
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                assertThat(rows.getString("result")).isEqualTo("熟练");
                assertThat(rows.getInt("interval_days")).isEqualTo(7);
                assertThat(rows.getString("next_review_at")).isEqualTo(first.toString());
                assertThat(rows.getString("reviewed_at")).isEqualTo("2026-12-22 09:00:00");
                assertThat(rows.getString("note")).isEmpty();
                assertThat(rows.getInt("is_correct")).isEqualTo(1);
            }
        }
    }

    @Test
    void barelyAndStillWrongResetStepAndScheduleThreeOrOneDay() {
        Question barely = insertDue("勉强");
        Question updatedBarely = service.review(barely.id(), MasteryLevel.BARELY, true);
        assertThat(updatedBarely.masteryLevel()).isEqualTo(MasteryLevel.BARELY);
        assertThat(updatedBarely.proficiencyStep()).isZero();
        assertThat(updatedBarely.nextReviewAt()).isEqualTo(TODAY.plusDays(3));

        Question wrong = insertDue("仍不会");
        Question updatedWrong = service.review(wrong.id(), MasteryLevel.STILL_WRONG, false);
        assertThat(updatedWrong.masteryLevel()).isEqualTo(MasteryLevel.STILL_WRONG);
        assertThat(updatedWrong.proficiencyStep()).isZero();
        assertThat(updatedWrong.nextReviewAt()).isEqualTo(TODAY.plusDays(1));
    }

    @Test
    void reviewingMissingQuestionIsRejectedAndWritesNoLog() {
        assertThatThrownBy(() -> service.review(9999, MasteryLevel.SKILLED, true))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("不存在");
        assertThat(service.reviewedTodayCount()).isZero();
    }

    @Test
    void historyCountsByDayAndShowsDetailsForSelectedDay() throws Exception {
        Question first = insertDue("历史题一");
        Question second = insertDue("历史题二");
        service.review(first.id(), MasteryLevel.SKILLED, true);
        service.review(second.id(), MasteryLevel.BARELY, false);
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO review_logs (
                         question_id, reviewed_at, result, interval_days, next_review_at, note
                     ) VALUES (?, '2026-12-21 08:00:00', '仍不会', 1, '2026-12-22', '')
                     """)) {
            statement.setLong(1, first.id());
            statement.executeUpdate();
        }

        Map<LocalDate, Integer> counts = service.reviewCountsByDate();
        assertThat(counts).containsEntry(TODAY, 2).containsEntry(TODAY.minusDays(1), 1);

        List<ReviewLogDetail> todayDetails = service.reviewDetailsOn(TODAY);
        assertThat(todayDetails).extracting(detail -> detail.question().questionSummary())
                .containsExactly("历史题二", "历史题一");
        assertThat(todayDetails).extracting(ReviewLogDetail::result)
                .containsExactly(MasteryLevel.BARELY, MasteryLevel.SKILLED);
        assertThat(todayDetails).extracting(ReviewLogDetail::isCorrect)
                .containsExactly(false, true);
        assertThat(todayDetails.getFirst().intervalDays()).isEqualTo(3);
        assertThat(todayDetails.getFirst().nextReviewAt()).isEqualTo(TODAY.plusDays(3));
        assertThat(todayDetails.getFirst().reviewedAt()).isEqualTo(LocalDateTime.of(2026, 12, 22, 9, 0));

        List<ReviewLogDetail> yesterdayDetails = service.reviewDetailsOn(TODAY.minusDays(1));
        assertThat(yesterdayDetails).singleElement().satisfies(detail -> {
            assertThat(detail.question().questionSummary()).isEqualTo("历史题一");
            assertThat(detail.result()).isEqualTo(MasteryLevel.STILL_WRONG);
            assertThat(detail.isCorrect()).isNull();
        });
        assertThat(service.reviewDetailsOn(TODAY.minusDays(2))).isEmpty();
    }
}
