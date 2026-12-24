package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanDraft;
import com.kaoyan11408.repository.JdbcStudyPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StudyPlanServiceTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-23T01:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);

    @TempDir
    Path tempDir;
    private JdbcStudyPlanRepository repository;
    private StudyPlanService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("plans.db"));
        database.migrate();
        repository = new JdbcStudyPlanRepository(database);
        service = new StudyPlanService(repository, CLOCK);
    }

    private static StudyPlanDraft draft(LocalDate date, String subject, String title,
                                        String start, String end) {
        return new StudyPlanDraft(date, subject, title, "内容", start, end);
    }

    @Test
    void plansAreNormalizedSortedAndCanBeUpdatedAndDeleted() {
        StudyPlan evening = service.create(
                draft(TODAY, "数学", "  晚上高数  ", "19:00", "20:30"));
        StudyPlan noTime = service.create(
                draft(TODAY, "英语", "单词", "", ""));
        StudyPlan morning = service.create(
                draft(TODAY, "408", "操作系统", "8:05", "9:05"));
        StudyPlan tomorrow = service.create(
                draft(TODAY.plusDays(1), "政治", "选择题", "10:00", "11:00"));

        List<StudyPlan> all = service.allPlans();
        assertThat(all).extracting(StudyPlan::title)
                .containsExactly("操作系统", "晚上高数", "单词", "选择题");
        assertThat(morning.startTime()).isEqualTo("08:05");
        assertThat(evening.title()).isEqualTo("晚上高数");
        assertThat(evening.content()).isEqualTo("内容");
        assertThat(noTime.startTime()).isEmpty();

        StudyPlan updated = service.update(noTime.id(),
                new StudyPlanDraft(TODAY, "英语", "单词复习", "新内容", "21:00", "21:30"));
        assertThat(updated.title()).isEqualTo("单词复习");
        assertThat(updated.content()).isEqualTo("新内容");
        assertThat(updated.startTime()).isEqualTo("21:00");
        assertThat(updated.createdAt()).isEqualTo(noTime.createdAt());
        assertThat(service.allPlans()).extracting(StudyPlan::title)
                .containsExactly("操作系统", "晚上高数", "单词复习", "选择题");
        assertThat(service.plansOn(TODAY)).extracting(StudyPlan::title)
                .containsExactly("操作系统", "晚上高数", "单词复习");
        assertThat(updated.completed()).isFalse();
        assertThat(service.setCompleted(noTime.id(), true)).isTrue();
        assertThat(service.plansOn(TODAY)).filteredOn(plan -> plan.id() == noTime.id())
                .singleElement().extracting(StudyPlan::completed).isEqualTo(true);
        assertThat(service.plansOn(TODAY)).filteredOn(plan -> plan.id() == noTime.id())
                .singleElement().extracting(StudyPlan::completedAt)
                .isEqualTo(LocalDateTime.of(2026, 12, 23, 9, 0));
        StudyPlan completedUpdate = service.update(noTime.id(),
                new StudyPlanDraft(TODAY, "英语", "单词复习", "新内容", "21:00", "21:30"));
        assertThat(completedUpdate.completed()).isTrue();

        assertThat(service.delete(tomorrow.id())).isTrue();
        assertThat(service.allPlans()).hasSize(3);
    }

    @Test
    void invalidPlanFieldsAreRejected() {
        assertThatThrownBy(() -> service.create(
                new StudyPlanDraft(TODAY, "数学", " ", "内容", "", "")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("学习事件");
        assertThatThrownBy(() -> service.create(
                new StudyPlanDraft(TODAY, "物理", "标题", "内容", "", "")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("科目");
        assertThatThrownBy(() -> service.create(
                new StudyPlanDraft(null, "数学", "标题", "内容", "", "")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("日期");
        assertThatThrownBy(() -> service.create(
                new StudyPlanDraft(TODAY, "数学", "标题", "内容", "25:00", "")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("时间格式");
        assertThatThrownBy(() -> service.create(
                new StudyPlanDraft(TODAY, "数学", "标题", "内容", "10:00", "09:00")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("结束时间");
        assertThatThrownBy(() -> service.create(
                new StudyPlanDraft(TODAY, "数学", "标题", "内容", "10:00", "")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("同时设置");
        assertThat(service.allPlans()).isEmpty();
    }

    @Test
    void overlappingTimesAreRejectedWhileAdjacentPlansAndLegacyConflictsAreHandled() {
        StudyPlan morning = service.create(draft(TODAY, "数学", "早课", "08:00", "09:00"));
        StudyPlan adjacent = service.create(draft(TODAY, "英语", "紧接", "09:00", "10:00"));
        StudyPlan evening = service.create(draft(TODAY, "政治", "晚间", "19:00", "20:00"));

        assertThat(service.conflictsByPlan(service.plansOn(TODAY))).isEmpty();
        assertThatThrownBy(() -> service.create(
                draft(TODAY, "408", "重叠课", "08:30", "09:30")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("重叠")
                .hasMessageContaining("早课");
        assertThatThrownBy(() -> service.update(evening.id(),
                new StudyPlanDraft(TODAY, "政治", "晚间", "", "08:30", "09:30")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("重叠");

        StudyPlan legacy = repository.insert(
                new StudyPlanDraft(TODAY, "408", "旧冲突", "", "08:30", "09:30"),
                LocalDateTime.now(CLOCK));
        assertThat(service.conflictsByPlan(service.plansOn(TODAY)).get(morning.id()))
                .extracting(StudyPlan::title).containsExactly("旧冲突");
        assertThat(service.conflictsByPlan(service.plansOn(TODAY)).get(legacy.id()))
                .extracting(StudyPlan::title).containsExactly("早课", "紧接");
        assertThat(adjacent.startTime()).isEqualTo("09:00");
    }
}
