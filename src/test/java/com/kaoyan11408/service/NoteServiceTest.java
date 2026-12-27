package com.kaoyan11408.service;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.Notebook;
import com.kaoyan11408.model.NotebookNote;
import com.kaoyan11408.model.NotebookNoteDraft;
import com.kaoyan11408.model.QuickNote;
import com.kaoyan11408.model.QuickNoteDraft;
import com.kaoyan11408.repository.JdbcNoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NoteServiceTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-25T11:00:00Z"), ZoneId.of("Asia/Shanghai"));

    @TempDir
    Path tempDir;
    private NoteService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("notes.db"));
        database.migrate();
        service = new NoteService(new JdbcNoteRepository(database), CLOCK);
    }

    @Test
    void defaultsIncludeMathAnd408SubsubjectNotebooks() {
        service.ensureDefaultNotebooks();
        service.ensureDefaultNotebooks();

        List<Notebook> notebooks = service.notebooks();
        assertThat(notebooks).hasSize(9);
        assertThat(notebooks).extracting(Notebook::name).containsExactly(
                "高等数学", "线性代数", "概率论",
                "数据结构", "计算机组成原理", "操作系统", "计算机网络",
                "英语", "政治");
        assertThat(notebooks.stream().filter(n -> n.subject().equals("数学")))
                .extracting(Notebook::subsubject)
                .containsExactly("高等数学", "线性代数", "概率论");
        assertThat(notebooks.stream()
                .filter(n -> n.subject().equals("408")))
                .extracting(Notebook::subsubject)
                .containsExactly("数据结构", "计算机组成原理", "操作系统", "计算机网络");
    }

    @Test
    void notebookSubjectsAndMathChaptersAreValidated() {
        service.ensureDefaultNotebooks();
        assertThatThrownBy(() -> service.createNotebook("数学总本", "数学", ""))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.createNotebook("408总本", "408", ""))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.createNotebook("英语子本", "英语", "高等数学"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.createNotebook(" ", "数学", "高等数学"))
                .isInstanceOf(ValidationException.class);

        Notebook custom = service.createNotebook("高数错题", "数学", "高等数学");
        assertThat(custom.subject()).isEqualTo("数学");
        assertThat(custom.subsubject()).isEqualTo("高等数学");
        assertThat(custom.name()).isEqualTo("高数错题");
        assertThatThrownBy(() -> service.renameNotebook(custom.id(), "高等数学"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("同名");

        Notebook linear = service.notebooks().stream()
                .filter(n -> n.name().equals("线性代数")).findFirst().orElseThrow();
        assertThatThrownBy(() -> service.createNote(new NotebookNoteDraft(
                linear.id(), "误用高数章节", "", StudyConstants.MATH_CHAPTERS.getFirst(), ""),
                List.of())).isInstanceOf(ValidationException.class)
                .hasMessageContaining("章节");
        assertThat(StudyConstants.chaptersFor("数学", "高等数学"))
                .containsExactlyElementsOf(StudyConstants.MATH_CHAPTERS);
        assertThat(StudyConstants.chaptersFor("数学", "线性代数")).isEmpty();
    }

    @Test
    void notesCanSearchMoveAndImagesAreCascadeDeleted() {
        service.ensureDefaultNotebooks();
        Notebook advanced = service.notebooks().stream()
                .filter(n -> n.name().equals("高等数学")).findFirst().orElseThrow();
        Notebook linear = service.notebooks().stream()
                .filter(n -> n.name().equals("线性代数")).findFirst().orElseThrow();
        NewImage image = new NewImage("note.png", "image/png",
                new byte[]{1, 2, 3}, 12, 10);

        NotebookNote note = service.createNote(new NotebookNoteDraft(
                advanced.id(), "  极限总结  ", "函数极限与连续", 
                StudyConstants.MATH_CHAPTERS.getFirst(), "encoded-ink", "canvas-v1"), List.of(image));
        assertThat(note.title()).isEqualTo("极限总结");
        assertThat(service.noteImages(note.id())).hasSize(1);
        assertThat(service.notes(advanced.id(), "极限")).hasSize(1);
        assertThat(note.canvasData()).isEqualTo("canvas-v1");
        assertThat(service.notes(advanced.id(), "不存在的关键词")).isEmpty();
        assertThat(service.notes(linear.id(), "极限")).isEmpty();

        NotebookNote updated = service.updateNote(note.id(), new NotebookNoteDraft(
                advanced.id(), "极限总结", "更新后正文", "", "encoded-ink-2", "canvas-v2"),
                List.of());
        assertThat(updated.content()).isEqualTo("更新后正文");
        assertThat(updated.chapter()).isEmpty();
        assertThat(service.noteImages(note.id())).isEmpty();
        assertThat(updated.canvasData()).isEqualTo("canvas-v2");

        NotebookNote moved = service.moveNote(note.id(), linear.id());
        assertThat(moved.notebookId()).isEqualTo(linear.id());
        assertThat(moved.canvasData()).isEqualTo("canvas-v2");
        assertThat(service.notes(advanced.id(), "")).isEmpty();
        assertThat(service.notes(linear.id(), "更新后")).hasSize(1);

        service.deleteNote(note.id());
        assertThat(service.note(note.id())).isEmpty();

        Notebook custom = service.createNotebook("线代草稿", "数学", "线性代数");
        NotebookNote nested = service.createNote(new NotebookNoteDraft(
                custom.id(), "要删除的笔记", "正文", "", ""), List.of(image));
        service.deleteNotebook(custom.id());
        assertThat(service.note(nested.id())).isEmpty();
        assertThat(service.noteImages(nested.id())).isEmpty();
    }

    @Test
    void quickNotesSupportOptionalTitleSearchAndImageCleanup() {
        NewImage image = new NewImage("scratch.png", "image/png",
                new byte[]{4, 5, 6}, 30, 20);
        QuickNote created = service.createQuickNote(
                new QuickNoteDraft("", "", ""), List.of(image));
        assertThat(created.title()).isEmpty();
        assertThat(service.quickNoteImages(created.id())).hasSize(1);

        QuickNote updated = service.updateQuickNote(created.id(),
                new QuickNoteDraft("  草稿一  ", "随手记下的极限公式", "ink-data", "quick-canvas"),
                List.of());
        assertThat(updated.title()).isEqualTo("草稿一");
        assertThat(updated.inkData()).isEqualTo("ink-data");
        assertThat(updated.canvasData()).isEqualTo("quick-canvas");
        assertThat(service.quickNotes("极限")).extracting(QuickNote::id)
                .containsExactly(created.id());
        assertThat(service.quickNotes("不存在")).isEmpty();
        assertThat(service.quickNoteImages(created.id())).isEmpty();

        service.deleteQuickNote(created.id());
        assertThat(service.quickNote(created.id())).isEmpty();
    }
}
