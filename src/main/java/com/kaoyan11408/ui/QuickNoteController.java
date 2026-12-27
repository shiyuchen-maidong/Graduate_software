package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.CanvasDocument;
import com.kaoyan11408.model.CanvasImageBlock;
import com.kaoyan11408.model.CanvasTextBlock;
import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NoteImage;
import com.kaoyan11408.model.QuickNote;
import com.kaoyan11408.model.QuickNoteDraft;
import com.kaoyan11408.service.NoteService;
import com.kaoyan11408.service.ValidationException;
import com.kaoyan11408.util.CanvasDocumentCodec;
import com.kaoyan11408.util.InkDataCodec;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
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
import java.util.stream.Collectors;

/** 随心写：无需分类和标题的随手草稿，支持文字、手写和图片。 */
public final class QuickNoteController {
    private static final DateTimeFormatter LIST_TIME =
            DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA);

    private final NoteService service;
    private final ObservableList<QuickNote> visibleNotes = FXCollections.observableArrayList();
    private QuickNote currentNote;
    private boolean dirty;
    private boolean loading;
    private FreeformCanvasEditor canvasEditor;

    @FXML
    private BorderPane quickRoot;
    @FXML
    private Button addQuickNoteButton;
    @FXML
    private TextField quickSearchField;
    @FXML
    private Label quickListCountLabel;
    @FXML
    private ListView<QuickNote> quickNoteList;
    @FXML
    private VBox quickEditorBox;
    @FXML
    private TextField quickTitleField;
    @FXML
    private Label quickStatusLabel;
    @FXML
    private VBox quickCanvasHolder;
    @FXML
    private Button quickSaveButton;
    @FXML
    private Button quickDeleteButton;

    public QuickNoteController(NoteService service) {
        this.service = service;
    }

    @FXML
    private void initialize() {
        quickNoteList.setItems(visibleNotes);
        quickNoteList.setPlaceholder(new Label("还没有随心写，点「新建」记点什么"));
        quickNoteList.setCellFactory(list -> new QuickNoteCell());
        quickNoteList.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldValue, newValue) -> handleNoteSelection(newValue));
        canvasEditor = new FreeformCanvasEditor("quick");
        canvasEditor.setOnChange(this::markDirty);
        quickCanvasHolder.getChildren().add(canvasEditor);
        VBox.setVgrow(canvasEditor, Priority.ALWAYS);
        quickTitleField.textProperty().addListener((obs, oldValue, newValue) -> markDirty());
        quickSearchField.textProperty().addListener(
                (obs, oldValue, newValue) -> applySearchFilter());
        refresh();
    }

    /** 从其他页面进入随心写页时刷新数据。 */
    public void refresh() {
        Long previousId = currentNote == null ? null : currentNote.id();
        loading = true;
        quickSearchField.setText("");
        loading = false;
        QuickNote selected = refreshVisibleNotes(previousId);
        if (selected != null) {
            loadIntoEditor(selected);
        } else {
            showEmptyEditor();
        }
    }

    private QuickNote refreshVisibleNotes(Long preferredId) {
        List<QuickNote> rows = service.quickNotes(quickSearchField.getText());
        loading = true;
        visibleNotes.setAll(rows);
        QuickNote selected = preferredId == null ? null : rows.stream()
                .filter(note -> note.id() == preferredId)
                .findFirst().orElse(null);
        if (selected == null && !rows.isEmpty()) {
            selected = rows.getFirst();
        }
        if (selected != null) {
            quickNoteList.getSelectionModel().select(selected);
        } else {
            quickNoteList.getSelectionModel().clearSelection();
        }
        loading = false;
        quickListCountLabel.setText("共 " + rows.size() + " 条");
        return selected;
    }

    private void loadIntoEditor(QuickNote note) {
        loading = true;
        currentNote = note;
        dirty = false;
        quickTitleField.setText(note.title());
        List<ImageAttachment> attachments = toAttachments(service.quickNoteImages(note.id()));
        canvasEditor.setDocument(documentFor(note, attachments.size()), attachments);
        quickEditorBox.setDisable(false);
        setSavedStatus();
        loading = false;
    }

    private void showEmptyEditor() {
        loading = true;
        currentNote = null;
        dirty = false;
        quickTitleField.clear();
        canvasEditor.setDocument(CanvasDocument.empty(), List.of());
        quickEditorBox.setDisable(true);
        quickStatusLabel.setText("还没有随心写");
        quickStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        loading = false;
    }

    private static CanvasDocument documentFor(QuickNote note, int imageCount) {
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

    private void handleNoteSelection(QuickNote newValue) {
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
        QuickNote target = visibleNotes.stream()
                .filter(note -> note.id() == newValue.id())
                .findFirst().orElse(null);
        if (target != null) {
            loading = true;
            quickNoteList.getSelectionModel().select(target);
            loading = false;
            loadIntoEditor(target);
        }
    }

    private void restoreListSelection() {
        loading = true;
        QuickNote selected = currentNote == null ? null : visibleNotes.stream()
                .filter(note -> note.id() == currentNote.id())
                .findFirst().orElse(null);
        if (selected != null) {
            quickNoteList.getSelectionModel().select(selected);
        } else {
            quickNoteList.getSelectionModel().clearSelection();
        }
        loading = false;
    }

    private void applySearchFilter() {
        if (loading) {
            return;
        }
        List<QuickNote> rows = service.quickNotes(quickSearchField.getText());
        loading = true;
        visibleNotes.setAll(rows);
        QuickNote selected = null;
        if (currentNote != null) {
            selected = rows.stream().filter(note -> note.id() == currentNote.id())
                    .findFirst().orElse(null);
        } else if (!rows.isEmpty()) {
            selected = rows.getFirst();
        }
        if (selected != null) {
            quickNoteList.getSelectionModel().select(selected);
        } else {
            quickNoteList.getSelectionModel().clearSelection();
        }
        loading = false;
        quickListCountLabel.setText("共 " + rows.size() + " 条");
        if (currentNote == null && selected != null) {
            loadIntoEditor(selected);
        }
    }

    @FXML
    private void handleAddQuickNote() {
        if (!confirmBeforeSwitch()) {
            return;
        }
        try {
            QuickNote created = service.createQuickNote(
                    new QuickNoteDraft("", "", ""), List.of());
            loading = true;
            quickSearchField.setText("");
            loading = false;
            QuickNote selected = refreshVisibleNotes(created.id());
            loadIntoEditor(selected == null ? created : selected);
        } catch (ValidationException | DataAccessException e) {
            setError(e.getMessage());
        }
    }

    @FXML
    private void handleSaveQuickNote() {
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
        if (currentNote == null) {
            return false;
        }
        try {
            CanvasDocument document = canvasEditor.document();
            String plainText = document.textBlocks().stream()
                    .map(CanvasTextBlock::text)
                    .filter(text -> text != null && !text.isBlank())
                    .collect(Collectors.joining("\n"));
            QuickNoteDraft draft = new QuickNoteDraft(quickTitleField.getText(),
                    plainText, InkDataCodec.encode(document.strokes()),
                    CanvasDocumentCodec.encode(document));
            List<NewImage> images = canvasEditor.attachments().stream()
                    .map(ImageAttachment::asNewImage).toList();
            QuickNote saved = service.updateQuickNote(currentNote.id(), draft, images);
            currentNote = saved;
            dirty = false;
            loading = true;
            quickSearchField.setText("");
            loading = false;
            QuickNote selected = refreshVisibleNotes(saved.id());
            loadIntoEditor(selected == null ? saved : selected);
            return true;
        } catch (ValidationException | DataAccessException e) {
            setError(e.getMessage());
            return false;
        }
    }

    @FXML
    private void handleDeleteQuickNote() {
        if (currentNote == null) {
            return;
        }
        boolean confirmed = ConfirmDialog.confirmDestructive(
                window(), stylesheets(), "删除随心写",
                "删除这条随心写？",
                "文字、手写笔迹和图片会一并删除，且无法恢复。");
        if (!confirmed) {
            return;
        }
        try {
            service.deleteQuickNote(currentNote.id());
            currentNote = null;
            dirty = false;
            QuickNote selected = refreshVisibleNotes(null);
            if (selected != null) {
                loadIntoEditor(selected);
            } else {
                showEmptyEditor();
            }
        } catch (ValidationException | DataAccessException e) {
            setError(e.getMessage());
        }
    }

    /** 离开随心写页面前处理未保存修改。 */
    public boolean confirmLeave() {
        return confirmBeforeSwitch();
    }

    private boolean confirmBeforeSwitch() {
        if (!dirty) {
            return true;
        }
        String name = currentNote == null ? "当前随心写" :
                (currentNote.title().isBlank() ? "这条随心写" : currentNote.title());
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
        if (loading || currentNote == null) {
            return;
        }
        dirty = true;
        quickStatusLabel.setText("未保存");
        quickStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
    }

    private void setSavedStatus() {
        quickStatusLabel.setText("已保存");
        quickStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        quickStatusLabel.getStyleClass().add("status-ok");
    }

    private void setError(String message) {
        quickStatusLabel.setText(message == null ? "操作失败" : message);
        quickStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        quickStatusLabel.getStyleClass().add("status-error");
    }

    private static List<ImageAttachment> toAttachments(List<NoteImage> images) {
        return images.stream()
                .map(image -> new ImageAttachment(image.id(), image.originalName(),
                        image.mediaType(), image.data(), image.width(), image.height()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private javafx.stage.Window window() {
        return quickRoot.getScene() == null ? null : quickRoot.getScene().getWindow();
    }

    private List<String> stylesheets() {
        return quickRoot.getScene() == null
                ? List.of() : List.copyOf(quickRoot.getScene().getStylesheets());
    }

    private final class QuickNoteCell extends ListCell<QuickNote> {
        private final Label title = new Label();
        private final Label meta = new Label();
        private final Label excerpt = new Label();
        private final VBox card = new VBox(3.0, title, meta, excerpt);

        private QuickNoteCell() {
            title.getStyleClass().add("note-list-title");
            meta.getStyleClass().add("note-list-meta");
            excerpt.getStyleClass().add("note-list-excerpt");
            excerpt.setMaxWidth(Double.MAX_VALUE);
            excerpt.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
            card.getStyleClass().add("note-list-card");
            getStyleClass().add("note-list-cell");
        }

        @Override
        protected void updateItem(QuickNote item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            String explicitTitle = item.title() == null ? "" : item.title().strip();
            String text = item.content() == null ? "" : item.content().strip();
            boolean hasInk = item.inkData() != null && !item.inkData().isBlank();
            String displayTitle;
            if (!explicitTitle.isEmpty()) {
                displayTitle = explicitTitle;
            } else {
                String firstLine = text.lines().map(String::strip)
                        .filter(line -> !line.isEmpty()).findFirst().orElse("");
                if (!firstLine.isEmpty()) {
                    displayTitle = firstLine.length() > 24
                            ? firstLine.substring(0, 24) + "…" : firstLine;
                } else if (hasInk) {
                    displayTitle = "手写草稿";
                } else {
                    displayTitle = "草稿 " + item.createdAt().format(LIST_TIME);
                }
            }
            title.setText(displayTitle);
            meta.setText((hasInk ? "手写 · " : "") + item.updatedAt().format(LIST_TIME));
            excerpt.setText(text);
            excerpt.setVisible(!text.isEmpty());
            excerpt.setManaged(!text.isEmpty());
            setGraphic(card);
        }
    }
}
