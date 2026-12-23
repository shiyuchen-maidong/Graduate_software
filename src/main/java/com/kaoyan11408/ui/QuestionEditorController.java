package com.kaoyan11408.ui;

import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.util.ImageSupport;
import com.kaoyan11408.util.MathSymbolCatalog;
import com.kaoyan11408.viewmodel.QuestionBankViewModel;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import net.synedra.validatorfx.Validator;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** 添加/编辑错题弹窗的控制器；表单不再放在错题列表页面内。 */
public final class QuestionEditorController {
    private final QuestionBankViewModel viewModel;
    private final Stage stage;
    private final Validator validator = new Validator();
    private final ObservableList<String> chapterOptions = FXCollections.observableArrayList();
    private TextInputControl lastInput;
    private boolean saved;

    @FXML
    private BorderPane root;
    @FXML
    private ScrollPane formScroll;
    @FXML
    private ComboBox<String> subjectBox;
    @FXML
    private ComboBox<String> subsubjectBox;
    @FXML
    private TextField chapterField;
    @FXML
    private ComboBox<String> chapterBox;
    @FXML
    private TextField topicField;
    @FXML
    private TextArea summaryArea;
    @FXML
    private TextArea reasonArea;
    @FXML
    private TextArea noteArea;
    @FXML
    private ComboBox<MasteryLevel> levelBox;
    @FXML
    private MenuButton symbolMenu;
    @FXML
    private Button addImageButton;
    @FXML
    private Button pasteImageButton;
    @FXML
    private FlowPane attachmentsPane;
    @FXML
    private Button saveButton;
    @FXML
    private Button cancelButton;
    @FXML
    private Label editorStatusLabel;

    public QuestionEditorController(QuestionBankViewModel viewModel, Stage stage) {
        this.viewModel = viewModel;
        this.stage = stage;
    }

    @FXML
    private void initialize() {
        lastInput = summaryArea;
        bindForm();
        bindStatus();
        bindAttachments();
        configureSymbols();
        configureValidation();
        configureClipboardPaste();
        saveButton.setText(viewModel.isEditing() ? "保存修改" : "保存");
        stage.setOnCloseRequest(event -> {
            if (!saved) {
                viewModel.cancelEdit();
            }
        });
    }

    private void bindForm() {
        subjectBox.setItems(FXCollections.observableArrayList(StudyConstants.SUBJECTS));
        subjectBox.valueProperty().bindBidirectional(viewModel.subjectProperty());

        subsubjectBox.setItems(FXCollections.observableArrayList(StudyConstants.CS408_SUBSUBJECTS));
        subsubjectBox.valueProperty().bindBidirectional(viewModel.subsubjectProperty());
        subsubjectBox.disableProperty().bind(
                viewModel.subjectProperty().isNotEqualTo(StudyConstants.CS408));

        levelBox.setItems(FXCollections.observableArrayList(MasteryLevel.values()));
        levelBox.valueProperty().bindBidirectional(viewModel.masteryLevelProperty());

        chapterField.textProperty().bindBidirectional(viewModel.chapterProperty());
        chapterBox.setItems(chapterOptions);
        chapterBox.valueProperty().bindBidirectional(viewModel.chapterProperty());
        var isMath = viewModel.subjectProperty().isEqualTo(StudyConstants.MATHEMATICS);
        var usesChapterCatalog = isMath.or(
                viewModel.subjectProperty().isEqualTo(StudyConstants.CS408));
        chapterBox.visibleProperty().bind(usesChapterCatalog);
        chapterBox.managedProperty().bind(usesChapterCatalog);
        chapterField.visibleProperty().bind(usesChapterCatalog.not());
        chapterField.managedProperty().bind(usesChapterCatalog.not());
        updateChapterOptions();
        viewModel.subjectProperty().addListener((obs, oldValue, newValue) -> updateChapterOptions());
        viewModel.subsubjectProperty().addListener((obs, oldValue, newValue) -> {
            if (StudyConstants.CS408.equals(viewModel.subjectProperty().get())) {
                String current = viewModel.chapterProperty().get();
                updateChapterOptions();
                if (current != null && !current.isBlank() && !chapterOptions.contains(current)) {
                    chapterBox.setValue(null);
                }
            }
        });
        topicField.textProperty().bindBidirectional(viewModel.topicProperty());
        summaryArea.textProperty().bindBidirectional(viewModel.summaryProperty());
        reasonArea.textProperty().bindBidirectional(viewModel.reasonProperty());
        noteArea.textProperty().bindBidirectional(viewModel.noteProperty());
        trackFocus(chapterField);
        trackFocus(topicField);
        trackFocus(summaryArea);
        trackFocus(reasonArea);
        trackFocus(noteArea);
    }

    private void updateChapterOptions() {
        String subject = viewModel.subjectProperty().get();
        String subsubject = viewModel.subsubjectProperty().get();
        chapterOptions.setAll(StudyConstants.chaptersFor(subject, subsubject));
        chapterBox.setDisable(StudyConstants.CS408.equals(subject)
                && (subsubject == null || subsubject.isBlank()));
    }

    private void trackFocus(TextInputControl input) {
        input.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (isFocused) {
                lastInput = input;
            }
        });
    }

    private void bindStatus() {
        editorStatusLabel.textProperty().bind(viewModel.statusMessageProperty());
        viewModel.statusMessageProperty().addListener((obs, oldValue, newValue) -> updateStatusStyle());
        viewModel.statusErrorProperty().addListener((obs, oldValue, newValue) -> updateStatusStyle());
    }

    private void updateStatusStyle() {
        editorStatusLabel.getStyleClass().removeAll("status-error", "status-ok");
        String message = viewModel.statusMessageProperty().get();
        if (message == null || message.isBlank()) {
            return;
        }
        editorStatusLabel.getStyleClass().add(
                viewModel.statusErrorProperty().get() ? "status-error" : "status-ok");
    }

    private void bindAttachments() {
        viewModel.attachments().addListener((ListChangeListener<ImageAttachment>) change -> {
            while (change.next()) {
                rebuildAttachments();
            }
        });
        attachmentsPane.visibleProperty().bind(Bindings.isNotEmpty(viewModel.attachments()));
        attachmentsPane.managedProperty().bind(Bindings.isNotEmpty(viewModel.attachments()));
        rebuildAttachments();
    }

    private void rebuildAttachments() {
        attachmentsPane.getChildren().clear();
        for (ImageAttachment attachment : viewModel.attachments()) {
            Image image = new Image(new ByteArrayInputStream(attachment.data()));
            ImageView preview = new ImageView(image);
            preview.setFitWidth(96.0);
            preview.setFitHeight(66.0);
            preview.setPreserveRatio(true);
            preview.setSmooth(true);
            Button remove = new Button("×");
            remove.getStyleClass().add("attachment-remove");
            remove.setFocusTraversable(false);
            remove.setOnAction(event -> viewModel.removeAttachment(attachment));
            StackPane tile = new StackPane(preview, remove);
            StackPane.setAlignment(remove, Pos.TOP_RIGHT);
            tile.getStyleClass().add("attachment-tile");
            tile.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            attachmentsPane.getChildren().add(tile);
        }
    }

    private void configureSymbols() {
        VBox sections = new VBox(11.0);
        sections.getStyleClass().add("symbol-sections");
        for (MathSymbolCatalog.Section section : MathSymbolCatalog.SECTIONS) {
            Label heading = new Label(section.title());
            heading.getStyleClass().add("symbol-section-title");
            FlowPane row = new FlowPane(5.0, 5.0);
            row.setPrefWrapLength(620.0);
            for (MathSymbolCatalog.Item item : section.items()) {
                Button button = new Button(item.label());
                button.getStyleClass().add("symbol-button");
                if (item.label().length() > 4) {
                    button.getStyleClass().add("symbol-wide-button");
                }
                button.setFocusTraversable(false);
                button.setOnAction(event -> insertSymbol(item));
                row.getChildren().add(button);
            }
            sections.getChildren().add(new VBox(5.0, heading, row));
        }
        ScrollPane scroll = new ScrollPane(sections);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportWidth(650.0);
        scroll.setPrefViewportHeight(470.0);
        scroll.getStyleClass().add("symbol-scroll");
        symbolMenu.getItems().add(new CustomMenuItem(scroll, false));
    }

    private void insertSymbol(MathSymbolCatalog.Item item) {
        TextInputControl target = lastInput == null ? summaryArea : lastInput;
        int base = target.getSelection().getStart();
        target.replaceSelection(item.insertion());
        if (item.placesCaret()) {
            target.selectRange(base + item.selectionStart(), base + item.selectionEnd());
        }
        target.requestFocus();
        symbolMenu.hide();
    }

    private void configureClipboardPaste() {
        root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (!event.isControlDown() || event.getCode() != KeyCode.V) {
                return;
            }
            Clipboard clipboard = Clipboard.getSystemClipboard();
            boolean textInputFocused = root.getScene() != null
                    && root.getScene().getFocusOwner() instanceof TextInputControl;
            if (clipboard.hasImage() && (!clipboard.hasString() || !textInputFocused)) {
                handlePasteImage();
                event.consume();
            }
        });
    }

    @FXML
    private void handleAddImages() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("选择图片");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "图片", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
        List<File> files = chooser.showOpenMultipleDialog(stage);
        if (files == null) {
            return;
        }
        for (File file : files) {
            try {
                NewImage image = ImageSupport.loadFile(file.toPath());
                if (!viewModel.addAttachment(image)) {
                    break;
                }
            } catch (IOException e) {
                viewModel.showValidationError("无法读取图片：" + e.getMessage());
                break;
            }
        }
    }

    @FXML
    private void handlePasteImage() {
        try {
            Optional<NewImage> image = ImageSupport.fromClipboard(Clipboard.getSystemClipboard());
            if (image.isPresent()) {
                viewModel.addAttachment(image.get());
            } else {
                viewModel.showValidationError("剪贴板中没有图片");
            }
        } catch (IOException e) {
            viewModel.showValidationError("无法粘贴图片：" + e.getMessage());
        }
    }

    private void configureValidation() {
        validator.createCheck()
                .dependsOn("subject", viewModel.subjectProperty())
                .withMethod(context -> {
                    String value = context.get("subject");
                    if (value == null || value.isBlank()) {
                        context.error("请选择科目");
                    }
                })
                .decorates(subjectBox);
    }

    @FXML
    private void handleSave() {
        if (!validator.validate()) {
            viewModel.showValidationError("请先修正表单中标红的字段。");
            return;
        }
        if (!viewModel.save()) {
            return;
        }
        saved = true;
        stage.close();
    }

    @FXML
    private void handleCancel() {
        if (!saved) {
            viewModel.cancelEdit();
        }
        stage.close();
    }

    public boolean isSaved() {
        return saved;
    }
}
