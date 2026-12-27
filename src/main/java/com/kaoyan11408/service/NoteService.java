package com.kaoyan11408.service;

import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NoteImage;
import com.kaoyan11408.model.Notebook;
import com.kaoyan11408.model.NotebookNote;
import com.kaoyan11408.model.NotebookNoteDraft;
import com.kaoyan11408.model.QuickNote;
import com.kaoyan11408.model.QuickNoteDraft;
import com.kaoyan11408.repository.NoteRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** 笔记本与随心写：科目分类、校验、搜索和本地图片保存。 */
public final class NoteService {
    public static final int MAX_IMAGES = 6;

    private final NoteRepository repository;
    private final Clock clock;

    public NoteService(NoteRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<Notebook> notebooks() {
        return repository.findNotebooks().stream()
                .sorted(Comparator
                        .comparingInt((Notebook notebook) ->
                                StudyConstants.SUBJECTS.indexOf(notebook.subject()))
                        .thenComparingInt(NoteService::subsubjectRank)
                        .thenComparingLong(Notebook::id))
                .toList();
    }

    public Optional<Notebook> notebook(long id) {
        return repository.findNotebook(id);
    }

    public Map<Long, Integer> noteCounts() {
        Map<Long, Integer> counts = new LinkedHashMap<>();
        for (Notebook notebook : notebooks()) {
            counts.put(notebook.id(), repository.countNotes(notebook.id()));
        }
        return counts;
    }

    private static int subsubjectRank(Notebook notebook) {
        List<String> subsubjects = StudyConstants.subsubjectsFor(notebook.subject());
        int rank = subsubjects.indexOf(notebook.subsubject());
        return rank < 0 ? 0 : rank;
    }

    public Notebook createNotebook(String name, String subject, String subsubject) {
        String checkedName = normalizeNotebookName(name);
        String checkedSubject = subject == null ? "" : subject.strip();
        String checkedSubsubject = subsubject == null ? "" : subsubject.strip();
        validateClassification(checkedSubject, checkedSubsubject);
        ensureUniqueNotebookName(checkedName, checkedSubject, checkedSubsubject, null);
        return repository.insertNotebook(checkedName, checkedSubject, checkedSubsubject, now());
    }

    public Notebook renameNotebook(long id, String name) {
        Notebook existing = repository.findNotebook(id)
                .orElseThrow(() -> new ValidationException("笔记本不存在或已被删除"));
        String checkedName = normalizeNotebookName(name);
        ensureUniqueNotebookName(checkedName, existing.subject(), existing.subsubject(), id);
        LocalDateTime now = now();
        if (!repository.renameNotebook(id, checkedName, now)) {
            throw new ValidationException("笔记本不存在或已被删除");
        }
        return new Notebook(id, checkedName, existing.subject(), existing.subsubject(),
                existing.createdAt(), now);
    }

    public void deleteNotebook(long id) {
        Notebook existing = repository.findNotebook(id)
                .orElseThrow(() -> new ValidationException("笔记本不存在或已被删除"));
        long siblings = repository.findNotebooks().stream()
                .filter(notebook -> sameGroup(notebook, existing))
                .count();
        if (siblings <= 1) {
            throw new ValidationException("每个科目至少保留一个笔记本");
        }
        if (!repository.deleteNotebook(id)) {
            throw new ValidationException("笔记本不存在或已被删除");
        }
    }

    public void ensureDefaultNotebooks() {
        List<Notebook> existing = repository.findNotebooks();
        List<String[]> defaults = new ArrayList<>();
        for (String subsubject : StudyConstants.MATH_SUBSUBJECTS) {
            defaults.add(new String[]{subsubject, StudyConstants.MATHEMATICS, subsubject});
        }
        for (String subsubject : StudyConstants.CS408_SUBSUBJECTS) {
            defaults.add(new String[]{subsubject, StudyConstants.CS408, subsubject});
        }
        defaults.add(new String[]{StudyConstants.ENGLISH, StudyConstants.ENGLISH, ""});
        defaults.add(new String[]{"政治", "政治", ""});
        for (String[] item : defaults) {
            boolean found = existing.stream().anyMatch(notebook ->
                    notebook.subject().equals(item[1]) && notebook.subsubject().equals(item[2]));
            if (!found) {
                Notebook created = repository.insertNotebook(item[0], item[1], item[2], now());
                existing = new ArrayList<>(existing);
                existing.add(created);
            }
        }
    }

    private static String normalizeNotebookName(String name) {
        String checked = name == null ? "" : name.strip();
        if (checked.isEmpty()) {
            throw new ValidationException("请输入笔记本名称");
        }
        return checked;
    }

    private static void validateClassification(String subject, String subsubject) {
        if (!StudyConstants.SUBJECTS.contains(subject)) {
            throw new ValidationException("请选择科目");
        }
        List<String> allowed = StudyConstants.subsubjectsFor(subject);
        if (allowed.isEmpty()) {
            if (!subsubject.isEmpty()) {
                throw new ValidationException("英语、政治笔记本不需要选择子科目");
            }
            return;
        }
        if (!allowed.contains(subsubject)) {
            throw new ValidationException("请选择子科目");
        }
    }

    private void ensureUniqueNotebookName(String name, String subject, String subsubject,
                                          Long excludeId) {
        boolean exists = repository.findNotebooks().stream()
                .filter(notebook -> excludeId == null || notebook.id() != excludeId)
                .anyMatch(notebook -> notebook.subject().equals(subject)
                        && notebook.subsubject().equals(subsubject)
                        && notebook.name().equalsIgnoreCase(name));
        if (exists) {
            throw new ValidationException("该分类下已有同名笔记本");
        }
    }

    private static boolean sameGroup(Notebook left, Notebook right) {
        return left.subject().equals(right.subject())
                && left.subsubject().equals(right.subsubject());
    }

    public List<NotebookNote> notes(long notebookId, String query) {
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return repository.findNotes(notebookId).stream()
                .filter(note -> needle.isEmpty()
                        || safe(note.title()).toLowerCase(Locale.ROOT).contains(needle)
                        || safe(note.content()).toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    public Optional<NotebookNote> note(long id) {
        return repository.findNote(id);
    }

    public NotebookNote createNote(NotebookNoteDraft draft, List<NewImage> images) {
        Notebook notebook = repository.findNotebook(draft.notebookId())
                .orElseThrow(() -> new ValidationException("请选择所属笔记本"));
        NotebookNoteDraft checked = normalizeNoteDraft(draft, notebook);
        List<NewImage> checkedImages = validateImages(images);
        LocalDateTime now = now();
        NotebookNote saved = repository.insertNote(checked, now);
        if (!checkedImages.isEmpty()) {
            repository.replaceNoteImages(saved.id(), checkedImages, now);
        }
        return saved;
    }

    public NotebookNote updateNote(long id, NotebookNoteDraft draft, List<NewImage> images) {
        NotebookNote existing = repository.findNote(id)
                .orElseThrow(() -> new ValidationException("笔记不存在或已被删除"));
        Notebook notebook = repository.findNotebook(draft.notebookId())
                .orElseThrow(() -> new ValidationException("请选择所属笔记本"));
        NotebookNoteDraft checked = normalizeNoteDraft(draft, notebook);
        List<NewImage> checkedImages = validateImages(images);
        LocalDateTime now = now();
        if (!repository.updateNote(id, checked, now)) {
            throw new ValidationException("笔记不存在或已被删除");
        }
        repository.replaceNoteImages(id, checkedImages, now);
        return new NotebookNote(id, checked.notebookId(), checked.title(), checked.content(),
                checked.chapter(), checked.inkData(), checked.canvasData(),
                existing.createdAt(), now);
    }

    public NotebookNote moveNote(long id, long targetNotebookId) {
        NotebookNote existing = repository.findNote(id)
                .orElseThrow(() -> new ValidationException("笔记不存在或已被删除"));
        Notebook target = repository.findNotebook(targetNotebookId)
                .orElseThrow(() -> new ValidationException("目标笔记本不存在或已被删除"));
        String chapter = safe(existing.chapter());
        if (!chapter.isEmpty() && !StudyConstants.chaptersFor(
                target.subject(), target.subsubject()).contains(chapter)) {
            throw new ValidationException("当前章节不属于目标笔记本，请先清除章节后再移动");
        }
        NotebookNoteDraft draft = new NotebookNoteDraft(targetNotebookId, existing.title(),
                existing.content(), chapter, safe(existing.inkData()), safe(existing.canvasData()));
        LocalDateTime now = now();
        if (!repository.updateNote(id, draft, now)) {
            throw new ValidationException("笔记不存在或已被删除");
        }
        return new NotebookNote(id, draft.notebookId(), draft.title(), draft.content(),
                draft.chapter(), draft.inkData(), draft.canvasData(),
                existing.createdAt(), now);
    }

    private static NotebookNoteDraft normalizeNoteDraft(NotebookNoteDraft draft,
                                                        Notebook notebook) {
        String title = draft.title() == null ? "" : draft.title().strip();
        if (title.isEmpty()) {
            throw new ValidationException("请输入笔记标题");
        }
        String content = draft.content() == null ? "" : draft.content();
        String chapter = draft.chapter() == null ? "" : draft.chapter().strip();
        if (!chapter.isEmpty() && !StudyConstants.chaptersFor(
                notebook.subject(), notebook.subsubject()).contains(chapter)) {
            throw new ValidationException("章节不属于当前笔记本的科目范围");
        }
        return new NotebookNoteDraft(notebook.id(), title, content, chapter,
                safe(draft.inkData()), safe(draft.canvasData()));
    }

    public void deleteNote(long id) {
        if (!repository.deleteNote(id)) {
            throw new ValidationException("笔记不存在或已被删除");
        }
    }

    public List<NoteImage> noteImages(long noteId) {
        return repository.findNoteImages(noteId);
    }

    public List<QuickNote> quickNotes(String query) {
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return repository.findQuickNotes().stream()
                .filter(note -> needle.isEmpty()
                        || safe(note.title()).toLowerCase(Locale.ROOT).contains(needle)
                        || safe(note.content()).toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    public Optional<QuickNote> quickNote(long id) {
        return repository.findQuickNote(id);
    }

    public QuickNote createQuickNote(QuickNoteDraft draft, List<NewImage> images) {
        QuickNoteDraft checked = normalizeQuickDraft(draft);
        List<NewImage> checkedImages = validateImages(images);
        LocalDateTime now = now();
        QuickNote saved = repository.insertQuickNote(checked, now);
        if (!checkedImages.isEmpty()) {
            repository.replaceQuickNoteImages(saved.id(), checkedImages, now);
        }
        return saved;
    }

    public QuickNote updateQuickNote(long id, QuickNoteDraft draft, List<NewImage> images) {
        QuickNote existing = repository.findQuickNote(id)
                .orElseThrow(() -> new ValidationException("随心写不存在或已被删除"));
        QuickNoteDraft checked = normalizeQuickDraft(draft);
        List<NewImage> checkedImages = validateImages(images);
        LocalDateTime now = now();
        if (!repository.updateQuickNote(id, checked, now)) {
            throw new ValidationException("随心写不存在或已被删除");
        }
        repository.replaceQuickNoteImages(id, checkedImages, now);
        return new QuickNote(id, checked.title(), checked.content(), checked.inkData(),
                checked.canvasData(), existing.createdAt(), now);
    }

    private static QuickNoteDraft normalizeQuickDraft(QuickNoteDraft draft) {
        return new QuickNoteDraft(
                draft.title() == null ? "" : draft.title().strip(),
                draft.content() == null ? "" : draft.content(),
                safe(draft.inkData()), safe(draft.canvasData()));
    }

    public void deleteQuickNote(long id) {
        if (!repository.deleteQuickNote(id)) {
            throw new ValidationException("随心写不存在或已被删除");
        }
    }

    public List<NoteImage> quickNoteImages(long noteId) {
        return repository.findQuickNoteImages(noteId);
    }

    private static List<NewImage> validateImages(List<NewImage> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        if (images.size() > MAX_IMAGES) {
            throw new ValidationException("每篇笔记最多添加 " + MAX_IMAGES + " 张图片");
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

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
