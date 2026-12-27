package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.CanvasDocument;
import com.kaoyan11408.model.CanvasImageBlock;
import com.kaoyan11408.model.CanvasTextBlock;
import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NoteImage;
import com.kaoyan11408.model.Notebook;
import com.kaoyan11408.model.NotebookNote;
import com.kaoyan11408.model.NotebookNoteDraft;
import com.kaoyan11408.service.NoteService;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.ValidationException;
import com.kaoyan11408.util.CanvasDocumentCodec;
import com.kaoyan11408.util.InkDataCodec;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 笔记本：按科目树组织笔记，支持章节、文字、手写、图片和搜索。 */
public final class NotebookController {
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA);

    private final NoteService service;
    private final ObservableList<NotebookNote> visibleNotes = FXCollections.observableArrayList();
    private List<Notebook> notebooks = List.of();
    private Map<Long, Integer> noteCounts = Map.of();
    private Notebook currentNotebook;
    private NotebookNote currentNote;
    private boolean creatingNote;
    private boolean dirty;
    private boolean loading;
    private FreeformCanvasEditor canvasEditor;
    private final Set<String> expandedGroups = new LinkedHashSet<>();

    @FXML
    private BorderPane notebookRoot;
    @FXML
    private VBox notebookTreeBox;
    @FXML
    private Button addNotebookButton;
    @FXML
    private Button renameNotebookButton;
    @FXML
    private Button deleteNotebookButton;
    @FXML
    private TextField notebookSearchField;
    @FXML
    private Label notebookListTitleLabel;
    @FXML
    private Button addNotebookNoteButton;
    @FXML
    private ListView<NotebookNote> notebookNoteList;
    @FXML
    private VBox noteEditorBox;
    @FXML
    private TextField noteTitleField;
    @FXML
    private Label noteStatusLabel;
    @FXML
    private ComboBox<String> noteChapterBox;
    @FXML
    private MenuButton moveNotebookButton;
    @FXML
    private VBox noteCanvasHolder;
    @FXML
    private Button saveNoteButton;
    @FXML
    private Button deleteNoteButton;

    public NotebookController(NoteService service) {
        this.service = service;
    }

    @FXML
    private void initialize() {
        notebookNoteList.setItems(visibleNotes);
        notebookNoteList.setPlaceholder(new Label("这个笔记本还没有笔记"));
        notebookNoteList.setCellFactory(list -> new NotebookNoteCell());
        notebookNoteList.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldValue, newValue) -> handleNoteSelection(newValue));
        canvasEditor = new FreeformCanvasEditor("notebook");
        canvasEditor.setOnChange(this::markDirty);
        noteCanvasHolder.getChildren().add(canvasEditor);
        VBox.setVgrow(canvasEditor, Priority.ALWAYS);
        noteTitleField.textProperty().addListener((obs, oldValue, newValue) -> markDirty());
        noteChapterBox.setCellFactory(list -> chapterCell());
        noteChapterBox.setButtonCell(chapterCell());
        noteChapterBox.setOnAction(event -> markDirty());
        notebookSearchField.textProperty().addListener(
                (obs, oldValue, newValue) -> applySearchFilter());
        refresh();
    }

    /** 从其他页面进入笔记本页时刷新数据。 */
    public void refresh() {
        Long previousNotebookId = currentNotebook == null ? null : currentNotebook.id();
        Long previousNoteId = currentNote == null ? null : currentNote.id();
        try {
            service.ensureDefaultNotebooks();
            notebooks = service.notebooks();
            noteCounts = service.noteCounts();
            currentNotebook = notebooks.stream()
                    .filter(notebook -> notebook.id() == nonNull(previousNotebookId))
                    .findFirst()
                    .orElse(notebooks.isEmpty() ? null : notebooks.getFirst());
            if (currentNotebook != null) {
                expandedGroups.add(currentNotebook.subject());
            }
            loading = true;
            notebookSearchField.setText("");
            loading = false;
            creatingNote = false;
            currentNote = null;
            dirty = false;
            renderNotebookTree();
            NotebookNote selected = refreshVisibleNotes(previousNoteId, true);
            if (selected != null) {
                loadNoteIntoEditor(selected);
            } else {
                showEmptyEditor("这个笔记本还没有笔记");
            }
        } catch (DataAccessException e) {
            setError(e.getMessage());
        }
    }

    private void renderNotebookTree() {
        notebookTreeBox.getChildren().clear();
        for (String subject : StudyConstants.SUBJECTS) {
            List<Notebook> group = notebooks.stream()
                    .filter(notebook -> notebook.subject().equals(subject))
                    .toList();
            if (group.isEmpty()) {
                continue;
            }
            boolean expanded = expandedGroups.contains(subject);
            int totalNotes = group.stream()
                    .mapToInt(notebook -> noteCounts.getOrDefault(notebook.id(), 0)).sum();
            Button heading = new Button((expanded ? "▾  " : "▸  ") + subject
                    + "    " + totalNotes);
            heading.setId("notebookGroup-" + StudyConstants.SUBJECTS.indexOf(subject));
            heading.setMaxWidth(Double.MAX_VALUE);
            heading.setAlignment(Pos.CENTER_LEFT);
            heading.getStyleClass().addAll("notebook-group-label", "notebook-group-toggle");
            heading.setOnAction(event -> {
                if (expanded) {
                    expandedGroups.remove(subject);
                } else {
                    expandedGroups.add(subject);
                }
                renderNotebookTree();
            });
            notebookTreeBox.getChildren().add(heading);
            if (!expanded) {
                continue;
            }
            for (Notebook notebook : group) {
                int count = noteCounts.getOrDefault(notebook.id(), 0);
                Button item = new Button(notebook.name() + "    " + count);
                item.setId("notebookItem-" + notebook.id());
                item.setMaxWidth(Double.MAX_VALUE);
                item.setAlignment(Pos.CENTER_LEFT);
                item.getStyleClass().add("notebook-item");
                if (currentNotebook != null && currentNotebook.id() == notebook.id()) {
                    item.getStyleClass().add("selected");
                }
                item.setOnAction(event -> selectNotebook(notebook));
                notebookTreeBox.getChildren().add(item);
            }
        }
        renameNotebookButton.setDisable(currentNotebook == null);
        deleteNotebookButton.setDisable(currentNotebook == null);
        notebookListTitleLabel.setText(currentNotebook == null ? "全部" :
                currentNotebook.name() + " · " + visibleNotes.size() + " 篇");
        addNotebookNoteButton.setDisable(currentNotebook == null);
    }

    private void selectNotebook(Notebook target) {
        if (currentNotebook != null && currentNotebook.id() == target.id()) {
            return;
        }
        if (!confirmBeforeSwitch()) {
            return;
        }
        currentNotebook = target;
        expandedGroups.add(target.subject());
        currentNote = null;
        creatingNote = false;
        dirty = false;
        loading = true;
        notebookSearchField.setText("");
        loading = false;
        renderNotebookTree();
        NotebookNote selected = refreshVisibleNotes(null, true);
        if (selected != null) {
            loadNoteIntoEditor(selected);
        } else {
            showEmptyEditor("这个笔记本还没有笔记");
        }
    }

    private NotebookNote refreshVisibleNotes(Long preferredId, boolean selectFirst) {
        if (currentNotebook == null) {
            loading = true;
            visibleNotes.clear();
            notebookNoteList.getSelectionModel().clearSelection();
            loading = false;
            return null;
        }
        List<NotebookNote> rows = service.notes(currentNotebook.id(),
                notebookSearchField.getText());
        loading = true;
        visibleNotes.setAll(rows);
        NotebookNote selected = preferredId == null ? null : rows.stream()
                .filter(note -> note.id() == preferredId)
                .findFirst().orElse(null);
        if (selected == null && selectFirst && !rows.isEmpty()) {
            selected = rows.getFirst();
        }
        if (selected != null) {
            notebookNoteList.getSelectionModel().select(selected);
        } else {
            notebookNoteList.getSelectionModel().clearSelection();
        }
        loading = false;
        notebookListTitleLabel.setText(currentNotebook.name() + " · " + rows.size() + " 篇");
        return selected;
    }

    private void loadNoteIntoEditor(NotebookNote note) {
        loading = true;
        currentNote = note;
        creatingNote = false;
        dirty = false;
        noteTitleField.setText(note.title());
        List<String> options = chapterOptions(note.notebookId());
        noteChapterBox.setItems(FXCollections.observableArrayList(options));
        noteChapterBox.setValue(options.contains(note.chapter()) ? note.chapter() : "");
        noteChapterBox.setDisable(options.size() <= 1);
        List<ImageAttachment> attachments = toAttachments(service.noteImages(note.id()));
        canvasEditor.setDocument(documentFor(note, attachments.size()), attachments);
        noteEditorBox.setDisable(false);
        setSavedStatus("已保存");
        updateMoveMenu(note.notebookId());
        loading = false;
    }

    private List<String> chapterOptions(long notebookId) {
        Notebook notebook = notebooks.stream()
                .filter(item -> item.id() == notebookId)
                .findFirst().orElse(null);
        List<String> options = new ArrayList<>();
        options.add("");
        if (notebook != null) {
            options.addAll(StudyConstants.chaptersFor(notebook.subject(), notebook.subsubject()));
        }
        return options;
    }

    private static ListCell<String> chapterCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : (item == null || item.isBlank() ? "不设章节" : item));
            }
        };
    }

    private void showEmptyEditor(String message) {
        loading = true;
        currentNote = null;
        creatingNote = false;
        dirty = false;
        noteTitleField.clear();
        noteChapterBox.setItems(FXCollections.observableArrayList(""));
        noteChapterBox.setValue("");
        noteChapterBox.setDisable(true);
        canvasEditor.setDocument(CanvasDocument.empty(), List.of());
        noteEditorBox.setDisable(true);
        noteStatusLabel.setText(message);
        noteStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        moveNotebookButton.getItems().clear();
        moveNotebookButton.setDisable(true);
        loading = false;
    }

    private static CanvasDocument documentFor(NotebookNote note, int imageCount) {
        if (note.canvasData() != null && !note.canvasData().isBlank()) {
            return CanvasDocumentCodec.decode(note.canvasData());
        }
        List<CanvasTextBlock> texts = new ArrayList<>();
        long nextId = 1;
        int nextZ = 1;
        if (note.content() != null && !note.content().isBlank()) {
            texts.add(new CanvasTextBlock(nextId++, 0.06, 0.08, 0.48, 0.2,
                    nextZ++, note.content()));
        }
        List<CanvasImageBlock> images = new ArrayList<>();
        for (int i = 0; i < imageCount; i++) {
            double x = 0.06 + (i % 2) * 0.36;
            double y = 0.34 + (i / 2) * 0.25;
            images.add(new CanvasImageBlock(nextId++, i, x, y, 0.3, 0.2, nextZ++));
        }
        return new CanvasDocument(texts, images, InkDataCodec.decode(note.inkData()));
    }

    private void handleNoteSelection(NotebookNote newValue) {
        if (loading || newValue == null) {
            return;
        }
        if (currentNote != null && currentNote.id() == newValue.id()) {
            return;
        }
        if (!confirmBeforeSwitch()) {
            restoreListSelection();
            return;
        }
        NotebookNote target = visibleNotes.stream()
                .filter(note -> note.id() == newValue.id())
                .findFirst().orElse(null);
        if (target != null) {
            loading = true;
            notebookNoteList.getSelectionModel().select(target);
            loading = false;
            loadNoteIntoEditor(target);
        }
    }

    private void restoreListSelection() {
        loading = true;
        NotebookNote selected = currentNote == null ? null : visibleNotes.stream()
                .filter(note -> note.id() == currentNote.id())
                .findFirst().orElse(null);
        if (selected != null) {
            notebookNoteList.getSelectionModel().select(selected);
        } else {
            notebookNoteList.getSelectionModel().clearSelection();
        }
        loading = false;
    }

    private void applySearchFilter() {
        if (loading || currentNotebook == null) {
            return;
        }
        List<NotebookNote> rows = service.notes(currentNotebook.id(),
                notebookSearchField.getText());
        loading = true;
        visibleNotes.setAll(rows);
        NotebookNote selected = null;
        if (currentNote != null) {
            selected = rows.stream().filter(note -> note.id() == currentNote.id())
                    .findFirst().orElse(null);
        }
        if (selected == null && currentNote == null && !creatingNote && !rows.isEmpty()) {
            selected = rows.getFirst();
        }
        if (selected != null) {
            notebookNoteList.getSelectionModel().select(selected);
        } else {
            notebookNoteList.getSelectionModel().clearSelection();
        }
        loading = false;
        notebookListTitleLabel.setText(currentNotebook.name() + " · " + rows.size() + " 篇");
        if (currentNote == null && !creatingNote && selected != null) {
            loadNoteIntoEditor(selected);
        }
    }

    @FXML
    private void handleAddNotebook() {
        if (currentNotebook != null && !confirmBeforeSwitch()) {
            return;
        }
        Notebook created = NotebookDialog.show(
                window(), service, null,
                currentNotebook == null ? StudyConstants.MATHEMATICS : currentNotebook.subject(),
                currentNotebook == null ? "" : currentNotebook.subsubject(), stylesheets());
        if (created != null) {
            openNotebook(created);
        }
    }

    @FXML
    private void handleRenameNotebook() {
        if (currentNotebook == null) {
            return;
        }
        Notebook renamed = NotebookDialog.show(
                window(), service, currentNotebook, currentNotebook.subject(),
                currentNotebook.subsubject(), stylesheets());
        if (renamed != null) {
            Long notebookId = currentNotebook.id();
            refreshNotebookTreeAndCounts();
            currentNotebook = notebooks.stream()
                    .filter(item -> item.id() == notebookId).findFirst().orElse(null);
            renderNotebookTree();
        }
    }

    @FXML
    private void handleDeleteNotebook() {
        if (currentNotebook == null) {
            return;
        }
        int count = noteCounts.getOrDefault(currentNotebook.id(), 0);
        boolean confirmed = ConfirmDialog.confirmDestructive(
                window(), stylesheets(), "删除笔记本",
                "删除笔记本「" + currentNotebook.name() + "」？",
                "其中 " + count + " 篇笔记及其图片、手写笔迹会一并删除，且无法恢复。");
        if (!confirmed) {
            return;
        }
        try {
            service.deleteNotebook(currentNotebook.id());
            currentNote = null;
            currentNotebook = null;
            dirty = false;
            refresh();
        } catch (ValidationException | DataAccessException e) {
            setError(e.getMessage());
        }
    }

    private void openNotebook(Notebook target) {
        currentNotebook = target;
        expandedGroups.add(target.subject());
        currentNote = null;
        creatingNote = false;
        dirty = false;
        loading = true;
        notebookSearchField.setText("");
        loading = false;
        refreshNotebookTreeAndCounts();
        currentNotebook = notebooks.stream()
                .filter(item -> item.id() == target.id()).findFirst().orElse(target);
        renderNotebookTree();
        NotebookNote selected = refreshVisibleNotes(null, true);
        if (selected != null) {
            loadNoteIntoEditor(selected);
        } else {
            showEmptyEditor("这个笔记本还没有笔记");
        }
    }

    private void refreshNotebookTreeAndCounts() {
        notebooks = service.notebooks();
        noteCounts = service.noteCounts();
        if (currentNotebook != null) {
            currentNotebook = notebooks.stream()
                    .filter(notebook -> notebook.id() == currentNotebook.id())
                    .findFirst().orElse(currentNotebook);
        }
    }

    @FXML
    private void handleAddNote() {
        if (currentNotebook == null || !confirmBeforeSwitch()) {
            return;
        }
        loading = true;
        currentNote = null;
        creatingNote = true;
        dirty = false;
        noteTitleField.clear();
        noteChapterBox.setItems(FXCollections.observableArrayList(chapterOptions(currentNotebook.id())));
        noteChapterBox.setValue("");
        noteChapterBox.setDisable(chapterOptions(currentNotebook.id()).size() <= 1);
        canvasEditor.setDocument(CanvasDocument.empty(), List.of());
        noteEditorBox.setDisable(false);
        noteStatusLabel.setText("新笔记");
        noteStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        moveNotebookButton.getItems().clear();
        moveNotebookButton.setDisable(true);
        notebookNoteList.getSelectionModel().clearSelection();
        loading = false;
        noteTitleField.requestFocus();
    }

    @FXML
    private void handleSaveNote() {
        saveCurrent();
    }

    @FXML
    private void handleKeyPressed(KeyEvent event) {
        if (event.isControlDown() && event.getCode() == KeyCode.S) {
            saveCurrent();
            event.consume();
        }
    }

    private boolean saveCurrent() {
        if (currentNotebook == null || (!creatingNote && currentNote == null)) {
            return false;
        }
        try {
            String chapter = noteChapterBox.getValue() == null ? "" : noteChapterBox.getValue();
            CanvasDocument document = canvasEditor.document();
            String plainText = document.textBlocks().stream()
                    .map(CanvasTextBlock::text)
                    .filter(text -> text != null && !text.isBlank())
                    .collect(Collectors.joining("\n"));
            NotebookNoteDraft draft = new NotebookNoteDraft(currentNotebook.id(),
                    noteTitleField.getText(), plainText, chapter,
                    InkDataCodec.encode(document.strokes()),
                    CanvasDocumentCodec.encode(document));
            List<NewImage> images = canvasEditor.attachments().stream()
                    .map(ImageAttachment::asNewImage).toList();
            NotebookNote saved = creatingNote
                    ? service.createNote(draft, images)
                    : service.updateNote(currentNote.id(), draft, images);
            creatingNote = false;
            currentNote = saved;
            dirty = false;
            loading = true;
            notebookSearchField.setText("");
            loading = false;
            refreshNotebookTreeAndCounts();
            renderNotebookTree();
            NotebookNote selected = refreshVisibleNotes(saved.id(), true);
            loadNoteIntoEditor(selected == null ? saved : selected);
            return true;
        } catch (ValidationException | DataAccessException e) {
            setError(e.getMessage());
            return false;
        }
    }

    @FXML
    private void handleDeleteNote() {
        if (creatingNote) {
            showEmptyEditor("这个笔记本还没有笔记");
            return;
        }
        if (currentNote == null) {
            return;
        }
        boolean confirmed = ConfirmDialog.confirmDestructive(
                window(), stylesheets(), "删除笔记",
                "删除笔记「" + currentNote.title() + "」？",
                "文字、手写笔迹和图片会一并删除，且无法恢复。");
        if (!confirmed) {
            return;
        }
        try {
            service.deleteNote(currentNote.id());
            currentNote = null;
            dirty = false;
            refreshNotebookTreeAndCounts();
            renderNotebookTree();
            NotebookNote selected = refreshVisibleNotes(null, true);
            if (selected != null) {
                loadNoteIntoEditor(selected);
            } else {
                showEmptyEditor("这个笔记本还没有笔记");
            }
        } catch (ValidationException | DataAccessException e) {
            setError(e.getMessage());
        }
    }

    private void updateMoveMenu(long notebookId) {
        moveNotebookButton.getItems().clear();
        boolean canMove = currentNote != null && !creatingNote;
        moveNotebookButton.setDisable(!canMove);
        if (!canMove) {
            return;
        }
        for (Notebook notebook : notebooks) {
            if (notebook.id() == notebookId) {
                continue;
            }
            MenuItem item = new MenuItem(displayName(notebook));
            item.setOnAction(event -> moveCurrentNoteTo(notebook));
            moveNotebookButton.getItems().add(item);
        }
    }

    private void moveCurrentNoteTo(Notebook target) {
        if (currentNote == null || creatingNote) {
            return;
        }
        if (!confirmBeforeSwitch()) {
            return;
        }
        if (currentNote == null) {
            return;
        }
        try {
            NotebookNote moved = service.moveNote(currentNote.id(), target.id());
            currentNotebook = target;
            expandedGroups.add(target.subject());
            currentNote = moved;
            dirty = false;
            loading = true;
            notebookSearchField.setText("");
            loading = false;
            refreshNotebookTreeAndCounts();
            renderNotebookTree();
            NotebookNote selected = refreshVisibleNotes(moved.id(), true);
            loadNoteIntoEditor(selected == null ? moved : selected);
        } catch (ValidationException | DataAccessException e) {
            setError(e.getMessage());
        }
    }

    private static String displayName(Notebook notebook) {
        return notebook.subject() + " · " + notebook.name();
    }

    /** 离开笔记本页面前处理未保存修改。 */
    public boolean confirmLeave() {
        return confirmBeforeSwitch();
    }

    private boolean confirmBeforeSwitch() {
        if (!dirty) {
            return true;
        }
        String name = creatingNote ? "新笔记" :
                (currentNote == null ? "当前笔记" : currentNote.title());
        UnsavedChangesDialog.Decision decision =
                UnsavedChangesDialog.ask(window(), stylesheets(), name);
        if (decision == UnsavedChangesDialog.Decision.CANCEL) {
            return false;
        }
        if (decision == UnsavedChangesDialog.Decision.SAVE) {
            return saveCurrent();
        }
        dirty = false;
        return true;
    }

    private void markDirty() {
        if (loading || currentNotebook == null || (!creatingNote && currentNote == null)) {
            return;
        }
        dirty = true;
        noteStatusLabel.setText("未保存");
        noteStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
    }

    private void setSavedStatus(String text) {
        noteStatusLabel.setText(text);
        noteStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        noteStatusLabel.getStyleClass().add("status-ok");
    }

    private void setError(String message) {
        noteStatusLabel.setText(message == null ? "操作失败" : message);
        noteStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        noteStatusLabel.getStyleClass().add("status-error");
    }

    private static List<ImageAttachment> toAttachments(List<NoteImage> images) {
        return images.stream()
                .map(image -> new ImageAttachment(image.id(), image.originalName(),
                        image.mediaType(), image.data(), image.width(), image.height()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private javafx.stage.Window window() {
        return notebookRoot.getScene() == null ? null : notebookRoot.getScene().getWindow();
    }

    private List<String> stylesheets() {
        return notebookRoot.getScene() == null
                ? List.of() : List.copyOf(notebookRoot.getScene().getStylesheets());
    }

    private static long nonNull(Long value) {
        return value == null ? -1L : value;
    }

    private final class NotebookNoteCell extends ListCell<NotebookNote> {
        private final Label title = new Label();
        private final Label meta = new Label();
        private final Label excerpt = new Label();
        private final VBox card = new VBox(3.0, title, meta, excerpt);

        private NotebookNoteCell() {
            title.getStyleClass().add("note-list-title");
            meta.getStyleClass().add("note-list-meta");
            excerpt.getStyleClass().add("note-list-excerpt");
            excerpt.setMaxWidth(Double.MAX_VALUE);
            excerpt.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
            card.getStyleClass().add("note-list-card");
            getStyleClass().add("note-list-cell");
        }

        @Override
        protected void updateItem(NotebookNote item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            title.setText(item.title());
            String chapter = item.chapter() == null || item.chapter().isBlank()
                    ? "" : item.chapter() + " · ";
            meta.setText(chapter + item.updatedAt().format(TIME_FORMAT));
            String text = item.content() == null ? "" : item.content().strip();
            boolean hasInk = item.inkData() != null && !item.inkData().isBlank();
            excerpt.setText(text.isEmpty() ? (hasInk ? "手写草稿" : "草稿") : text);
            excerpt.setVisible(!excerpt.getText().isBlank());
            excerpt.setManaged(!excerpt.getText().isBlank());
            setGraphic(card);
        }
    }
}
