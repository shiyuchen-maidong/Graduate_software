package com.kaoyan11408.ui;

import com.kaoyan11408.App;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.service.StudyConstants;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.DataFormat;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Modality;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(ApplicationExtension.class)
class MainWindowSmokeTest {
    private App app;
    private Path dbPath;

    @Start
    void start(Stage stage) throws Exception {
        dbPath = Files.createTempDirectory("kaoyan-ui-test").resolve("ui-test.db");
        System.setProperty("kaoyan.db.path", dbPath.toString());
        app = new App();
        app.init();
        app.start(stage);
    }

    @AfterEach
    void stop() {
        if (app != null) {
            app.stop();
        }
        System.clearProperty("kaoyan.db.path");
    }

    @Test
    void questionListStartsEmptyAndAddsThroughPopupDialog(FxRobot robot) throws Exception {
        assertThat(questionList(robot).getItems()).isEmpty();
        assertThat(((Label) robot.lookup("#questionCountLabel").query()).getText())
                .contains("共 0 道错题");
        assertThat(robot.lookup("#subjectBox").queryAll()).isEmpty();
        assertThat(robot.lookup("#searchField").queryAs(TextField.class).getPromptText())
                .isEqualTo("搜索");

        openAddDialog(robot);
        assertThat(robot.lookup("#subjectBox").queryAll()).hasSize(1);
        saveNodeSnapshot(robot.lookup(".editor-root").query(), "phase1-add-dialog.png");
        fillMathQuestion(robot, 0, "极限", "First question", "Wrong expansion",
                "Remember the type", MasteryLevel.STILL_WRONG);
        saveDialog(robot);

        assertThat(robot.lookup("#subjectBox").queryAll()).isEmpty();
        Question saved = onlyRow(robot);
        assertThat(saved.questionSummary()).isEqualTo("First question");
        assertThat(saved.chapter()).isEqualTo(StudyConstants.MATH_CHAPTERS.get(0));
        assertThat(saved.topic()).isEqualTo("极限");
        assertThat(saved.errorReason()).isEqualTo("Wrong expansion");
        assertThat(saved.personalNote()).isEqualTo("Remember the type");
        assertThat(saved.masteryLevel()).isEqualTo(MasteryLevel.STILL_WRONG);
        assertThat(((Label) robot.lookup("#questionCountLabel").query()).getText())
                .isEqualTo("共 1 道错题");
        assertThat(robot.lookup(".question-card-title").queryAllAs(Label.class))
                .extracting(Label::getText).contains("First question");
        assertThat(robot.lookup(".badge").queryAllAs(Label.class))
                .extracting(Label::getText).contains("数学", "仍不会");
    }

    @Test
    void onlySubjectIsRequiredAndBlankQuestionCanBeSaved(FxRobot robot) throws Exception {
        openAddDialog(robot);
        saveDialog(robot);
        Question saved = onlyRow(robot);
        assertThat(saved.subject()).isEqualTo("数学");
        assertThat(saved.chapter()).isEmpty();
        assertThat(saved.topic()).isEmpty();
        assertThat(saved.questionSummary()).isEmpty();
        assertThat(saved.errorReason()).isEmpty();
        assertThat(saved.personalNote()).isEmpty();
        assertThat(saved.masteryLevel()).isEqualTo(MasteryLevel.STILL_WRONG);
        assertThat(robot.lookup("#subjectBox").queryAll()).isEmpty();
        assertThat(robot.lookup(".question-card-title").queryAllAs(Label.class))
                .extracting(Label::getText).containsOnly("");
    }

    @Test
    void missingSubjectIsTheOnlyValidationError(FxRobot robot) throws Exception {
        openAddDialog(robot);
        @SuppressWarnings({"unchecked", "rawtypes"})
        ComboBox<String> subjectBox = (ComboBox) robot.lookup("#subjectBox").queryComboBox();
        robot.interact(() -> subjectBox.setValue(null));
        WaitForAsyncUtils.waitForFxEvents();
        Button saveButton = robot.lookup("#saveButton").queryButton();
        robot.interact(saveButton::fire);
        WaitForAsyncUtils.waitForFxEvents();

        Label status = robot.lookup("#editorStatusLabel").queryAs(Label.class);
        assertThat(status.getText()).contains("请先修正");
        assertThat(robot.lookup("#saveButton").queryAll()).hasSize(1);
        cancelDialog(robot);
        assertThat(questionList(robot).getItems()).isEmpty();
    }

    @Test
    void subject408TogglesSubsubjectAndChapterInputsInsideDialog(FxRobot robot) throws Exception {
        openAddDialog(robot);
        @SuppressWarnings({"unchecked", "rawtypes"})
        ComboBox<String> subject = (ComboBox) robot.lookup("#subjectBox").queryComboBox();
        @SuppressWarnings({"unchecked", "rawtypes"})
        ComboBox<String> subsubject = (ComboBox) robot.lookup("#subsubjectBox").queryComboBox();
        @SuppressWarnings({"unchecked", "rawtypes"})
        ComboBox<String> chapterBox = (ComboBox) robot.lookup("#chapterBox").queryComboBox();
        TextField chapterField = robot.lookup("#chapterField").queryAs(TextField.class);
        assertThat(subject.getValue()).isEqualTo("数学");
        assertThat(subsubject.isDisabled()).isTrue();
        assertThat(chapterBox.isVisible()).isTrue();
        assertThat(chapterField.isVisible()).isFalse();

        robot.interact(() -> subject.setValue("408"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(subsubject.isDisabled()).isFalse();
        assertThat(chapterBox.isVisible()).isTrue();
        assertThat(chapterBox.isDisabled()).isTrue();
        assertThat(chapterField.isVisible()).isFalse();
        robot.interact(() -> subsubject.setValue("操作系统"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(subsubject.getValue()).isEqualTo("操作系统");
        assertThat(chapterBox.isDisabled()).isFalse();
        assertThat(chapterBox.getItems()).containsExactlyElementsOf(
                StudyConstants.CS408_CHAPTERS.get("操作系统"));
        robot.interact(() -> chapterBox.setValue("进程与线程"));
        assertThat(chapterBox.getValue()).isEqualTo("进程与线程");

        robot.interact(() -> subsubject.setValue("计算机网络"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(chapterBox.getItems()).containsExactlyElementsOf(
                StudyConstants.CS408_CHAPTERS.get("计算机网络"));
        assertThat(chapterBox.getValue()).isNull();

        robot.interact(() -> subject.setValue("英语"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(subsubject.isDisabled()).isTrue();
        assertThat(subsubject.getValue()).isNull();
        assertThat(chapterBox.isVisible()).isFalse();
        assertThat(chapterField.isVisible()).isTrue();
        cancelDialog(robot);
    }

    @Test
    void mathSymbolMenuInsertsAtCaretInEditorDialog(FxRobot robot) throws Exception {
        openAddDialog(robot);
        TextArea initialSummary = robot.lookup("#summaryArea").queryAs(TextArea.class);
        robot.interact(() -> {
            initialSummary.requestFocus();
            initialSummary.setText("x ");
            initialSummary.positionCaret(2);
        });
        WaitForAsyncUtils.waitForFxEvents();
        openSymbolMenu(robot);
        assertThat(robot.lookup(".symbol-button").queryAllAs(Button.class))
                .extracting(Button::getText)
                .contains("sin", "cos", "tan", "arcsin", "∫_{a}^{b}", "∫ 上下限",
                        "lim_{x→0}", "P(A|B)", "A^T", "χ²", "≤", "λ");
        saveNodeSnapshot(robot.lookup(".symbol-scroll").query(), "phase1-symbol-menu.png");
        Button sigma = robot.lookup(".symbol-button").queryAllAs(Button.class).stream()
                .filter(button -> "∑".equals(button.getText()))
                .findFirst().orElseThrow();
        robot.interact(sigma::fire);
        WaitForAsyncUtils.waitForFxEvents();

        TextArea summary = robot.lookup("#summaryArea").queryAs(TextArea.class);
        assertThat(summary.getText()).isEqualTo("x ∑");

        openSymbolMenu(robot);
        Button sine = robot.lookup(".symbol-button").queryAllAs(Button.class).stream()
                .filter(button -> "sin".equals(button.getText()))
                .findFirst().orElseThrow();
        robot.interact(sine::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(summary.getText()).isEqualTo("x ∑sin()");
        assertThat(summary.getCaretPosition()).isEqualTo(7);

        robot.interact(() -> {
            summary.setText("定积分：");
            summary.positionCaret(summary.getLength());
        });
        WaitForAsyncUtils.waitForFxEvents();
        openSymbolMenu(robot);
        Button definiteIntegral = robot.lookup(".symbol-button").queryAllAs(Button.class).stream()
                .filter(button -> "∫_{a}^{b}".equals(button.getText()))
                .findFirst().orElseThrow();
        robot.interact(definiteIntegral::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(summary.getText()).isEqualTo("定积分：∫_{a}^{b} f(x) dx");
        assertThat(summary.getSelectedText()).isEqualTo("a");
        cancelDialog(robot);
    }

    @Test
    void editDialogLoadsQuestionAndChangingMasteryReschedules(FxRobot robot) throws Exception {
        openAddDialog(robot);
        fillMathQuestion(robot, 0, "极限", "Original summary", "Original reason",
                "Original note", MasteryLevel.STILL_WRONG);
        saveDialog(robot);
        Question before = onlyRow(robot);

        selectFirstRow(robot);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#editButton").queryButton().isDisabled());
        Button edit = robot.lookup("#editButton").queryButton();
        Platform.runLater(edit::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#subjectBox").queryAll().isEmpty());
        assertChildWindowsAreIndependent(robot);

        TextArea summary = robot.lookup("#summaryArea").queryAs(TextArea.class);
        assertThat(summary.getText()).isEqualTo("Original summary");
        assertThat(robot.lookup("#saveButton").queryButton().getText()).isEqualTo("保存修改");
        @SuppressWarnings({"unchecked", "rawtypes"})
        ComboBox<MasteryLevel> levelBox = (ComboBox) robot.lookup("#levelBox").queryComboBox();
        assertThat(levelBox.isDisabled()).isFalse();
        robot.interact(() -> {
            summary.setText("Edited summary");
            levelBox.setValue(MasteryLevel.BARELY);
        });
        WaitForAsyncUtils.waitForFxEvents();
        saveDialog(robot);

        Question after = onlyRow(robot);
        assertThat(after.questionSummary()).isEqualTo("Edited summary");
        assertThat(after.masteryLevel()).isEqualTo(MasteryLevel.BARELY);
        assertThat(after.proficiencyStep()).isZero();
        assertThat(after.createdAt()).isEqualTo(before.createdAt());
        assertThat(after.nextReviewAt()).isEqualTo(LocalDate.now().plusDays(3));
        assertThat(robot.lookup(".question-card-title").queryAllAs(Label.class))
                .extracting(Label::getText).contains("Edited summary");
        assertThat(robot.lookup(".badge").queryAllAs(Label.class))
                .extracting(Label::getText).contains("勉强掌握");
    }

    @Test
    void batchSelectCanSetMasteryAndDeleteSelectedQuestions(FxRobot robot) throws Exception {
        openAddDialog(robot);
        fillMathQuestion(robot, 0, "极限", "Batch question one", "原因", "",
                MasteryLevel.STILL_WRONG);
        saveDialog(robot);
        openAddDialog(robot);
        fillMathQuestion(robot, 1, "数列", "Batch question two", "原因", "",
                MasteryLevel.STILL_WRONG);
        saveDialog(robot);
        assertThat(questionList(robot).getItems()).hasSize(2);
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 0 题");
        assertThat(robot.lookup("#batchMasteryButton").queryAs(MenuButton.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#batchBar").query().isVisible()).isFalse();
        assertThat(robot.lookup("#batchModeButton").queryAs(ToggleButton.class).getText())
                .isEqualTo("批量操作");
        assertThat(robot.lookup(".batch-check").queryAllAs(CheckBox.class).stream()
                .filter(Node::isVisible).count()).isZero();
        ToggleButton batchMode = robot.lookup("#batchModeButton").queryAs(ToggleButton.class);
        robot.interact(batchMode::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#batchBar").query().isVisible()).isTrue();
        assertThat(batchMode.getText()).isEqualTo("退出批量");

        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup(".batch-check").queryAllAs(CheckBox.class).stream()
                        .filter(Node::isVisible).count() == 2);
        List<CheckBox> checks = robot.lookup(".batch-check").queryAllAs(CheckBox.class).stream()
                .filter(Node::isVisible).toList();
        robot.interact(checks.get(0)::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 1 题");
        CheckBox selectAll = robot.lookup("#selectAllBox").queryAs(CheckBox.class);
        assertThat(selectAll.isIndeterminate()).isTrue();
        assertThat(checks.get(1).isSelected()).isFalse();
        assertThat(robot.lookup("#batchMasteryButton").queryAs(MenuButton.class).isDisabled()).isFalse();
        assertThat(robot.lookup("#deleteButton").queryButton().isDisabled()).isFalse();

        robot.interact(checks.get(1)::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(selectAll.isIndeterminate()).isFalse();
        assertThat(selectAll.isSelected()).isTrue();
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 2 题");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase1-batch-mode.png");

        robot.interact(selectAll::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 0 题");
        robot.interact(selectAll::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 2 题");

        MenuButton masteryMenu = robot.lookup("#batchMasteryButton").queryAs(MenuButton.class);
        MenuItem skilledItem = masteryMenu.getItems().stream()
                .filter(item -> "熟练".equals(item.getText()))
                .findFirst().orElseThrow();
        robot.interact(skilledItem::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(questionList(robot).getItems()).extracting(Question::masteryLevel)
                .containsOnly(MasteryLevel.SKILLED);
        String nextDate = LocalDate.now().plusDays(7).toString();
        assertThat(questionList(robot).getItems()).allSatisfy(question -> {
            assertThat(question.proficiencyStep()).isEqualTo(1);
            assertThat(question.nextReviewAt().toString()).isEqualTo(nextDate);
        });
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 0 题");
        assertThat(masteryMenu.isDisabled()).isTrue();
        assertThat(robot.lookup("#batchBar").query().isVisible()).isFalse();
        assertThat(batchMode.getText()).isEqualTo("批量操作");

        robot.interact(batchMode::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#batchBar").query().isVisible()).isTrue();
        robot.interact(selectAll::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 2 题");
        assertThat(robot.lookup("#deleteButton").queryButton().isDisabled()).isFalse();
        Button delete = robot.lookup("#deleteButton").queryButton();
        Platform.runLater(delete::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".dialog-pane").queryAll().isEmpty());
        DialogPane pane = robot.lookup(".dialog-pane").queryAs(DialogPane.class);
        assertThat(pane).isNotNull();
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup(".confirm-title").queryAllAs(Label.class).isEmpty());
        assertThat(robot.lookup(".confirm-title").queryAs(Label.class).getText())
                .isEqualTo("删除选中的 2 道错题？");
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#confirmDeleteButton").queryAll().isEmpty());
        Button confirm = robot.lookup("#confirmDeleteButton").queryButton();
        robot.interact(confirm::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup(".dialog-pane").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();

        assertThat(questionList(robot).getItems()).isEmpty();
        assertThat(((Label) robot.lookup("#questionCountLabel").query()).getText())
                .isEqualTo("共 0 道错题");
        assertThat(robot.lookup("#selectedCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 0 题");
        assertThat(scalar("SELECT COUNT(*) FROM questions")).isZero();
    }

    @Test
    void deleteSelectedCardRequiresConfirmation(FxRobot robot) throws Exception {
        openAddDialog(robot);
        fillMathQuestion(robot, 0, "Limits", "To be deleted", "Test reason", "", MasteryLevel.STILL_WRONG);
        saveDialog(robot);
        assertThat(onlyRow(robot).questionSummary()).isEqualTo("To be deleted");

        selectFirstRow(robot);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#deleteButton").queryButton().isDisabled());
        Button deleteButton = robot.lookup("#deleteButton").queryButton();
        Platform.runLater(deleteButton::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".dialog-pane").queryAll().isEmpty());
        DialogPane pane = robot.lookup(".dialog-pane").queryAs(DialogPane.class);
        assertChildWindowsAreIndependent(robot);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup(".confirm-title").queryAllAs(Label.class).isEmpty());
        assertThat(robot.lookup(".confirm-title").queryAs(Label.class).getText())
                .isEqualTo("删除这道错题？");
        assertThat(robot.lookup(".confirm-detail").queryAs(Label.class).getText())
                .contains("图片").contains("答案").contains("无法恢复");
        saveNodeSnapshot(robot.lookup(".dialog-pane").query(), "phase1-delete-confirm.png");
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#confirmDeleteButton").queryAll().isEmpty());
        Button confirm = robot.lookup("#confirmDeleteButton").queryButton();
        robot.interact(confirm::fire);
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup(".dialog-pane").queryAll().isEmpty());

        assertThat(questionList(robot).getItems()).isEmpty();
        assertThat(scalar("SELECT COUNT(*) FROM questions")).isZero();
        assertThat(robot.lookup("#formStatusLabel").queryAll()).isEmpty();
    }

    @Test
    void questionImageThumbnailOpensDetailAndZoomableViewer(FxRobot robot) throws Exception {
        openAddDialog(robot);
        WritableImage clipboardImage = testImage(640, 480);
        AtomicReference<String> originalText = rememberClipboardAndSetImage(robot, clipboardImage);
        try {
            Thread.sleep(250);
            WaitForAsyncUtils.waitForFxEvents();
            Button paste = robot.lookup("#pasteImageButton").queryButton();
            robot.interact(paste::fire);
            WaitForAsyncUtils.waitForFxEvents();
            WritableImage secondImage = testImage(360, 260);
            robot.interact(() -> Clipboard.getSystemClipboard()
                    .setContent(Map.of(DataFormat.IMAGE, secondImage)));
            Thread.sleep(250);
            WaitForAsyncUtils.waitForFxEvents();
            Button pasteSecond = robot.lookup("#pasteImageButton").queryButton();
            robot.interact(pasteSecond::fire);
            WaitForAsyncUtils.waitForFxEvents();
            selectMathChapter(robot, 8);
            setText(robot, "#topicField", "Integral");
            setText(robot, "#summaryArea", "View image question");
            setText(robot, "#reasonArea", "Need to see the figure");
            saveDialog(robot);
            assertThat(onlyRow(robot).questionSummary()).isEqualTo("View image question");

            WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                    () -> !robot.lookup(".question-card-thumb").queryAllAs(ImageView.class).isEmpty());
            ImageView thumbnail = robot.lookup(".question-card-thumb")
                    .queryAllAs(ImageView.class).stream().findFirst().orElseThrow();
            assertThat(thumbnail.getImage()).isNotNull();
            assertThat(thumbnail.getImage().getWidth()).isEqualTo(640.0);
            saveNodeSnapshot(robot.lookup("#root").query(), "phase1-image-thumbnail.png");

            selectFirstRow(robot);
            WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                    () -> !robot.lookup("#viewButton").queryButton().isDisabled());
            Button view = robot.lookup("#viewButton").queryButton();
            Platform.runLater(view::fire);
            WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                    () -> !robot.lookup(".detail-image").queryAllAs(ImageView.class).isEmpty());
            assertChildWindowsAreIndependent(robot);
            assertThat(robot.lookup(".detail-image").queryAllAs(ImageView.class)).hasSize(2);
            ImageView detailImage = robot.lookup(".detail-image")
                    .queryAllAs(ImageView.class).stream().findFirst().orElseThrow();
            assertThat(detailImage.getImage()).isNotNull();
            assertThat(detailImage.getImage().getWidth()).isEqualTo(640.0);
            assertThat(robot.lookup(".detail-title").queryAs(Label.class).getText())
                    .isEqualTo(StudyConstants.MATH_CHAPTERS.get(8));
            assertThat(robot.lookup(".detail-topic").queryAs(Label.class).getText())
                    .isEqualTo("Integral");
            assertThat(javafx.stage.Window.getWindows().stream()
                    .filter(window -> window.isShowing())
                    .filter(window -> window instanceof Stage)
                    .map(window -> ((Stage) window).getTitle()))
                    .contains(StudyConstants.MATH_CHAPTERS.get(8) + " · Integral");
            assertThat(robot.lookup(".detail-summary").queryAs(Label.class).getText())
                    .isEqualTo("View image question");
            assertThat(robot.lookup(".detail-card-title").queryAllAs(Label.class))
                    .extracting(Label::getText)
                    .contains("题目图片", "答案")
                    .allMatch(text -> !text.contains("张") && !text.contains("点击放大"));
            saveNodeSnapshot(robot.lookup(".detail-window").query(), "phase1-question-detail.png");

            robot.interact(() -> detailImage.getOnMouseClicked().handle(null));
            WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                    () -> !robot.lookup(".viewer-root").queryAll().isEmpty());
            assertChildWindowsAreIndependent(robot);
            assertThat(robot.lookup(".viewer-image").queryAllAs(ImageView.class))
                    .hasSize(2);
            assertThat(robot.lookup(".viewer-image").queryAllAs(ImageView.class).stream()
                    .filter(Node::isVisible).count()).isEqualTo(1);
            assertThat(robot.lookup("#imageIndexLabel").queryAs(Label.class).getText())
                    .isEqualTo("1 / 2");
            assertThat(robot.lookup("#viewModeButton").queryButton().getText())
                    .isEqualTo("并排查看全部");
            Thread.sleep(300);
            WaitForAsyncUtils.waitForFxEvents();
            Label zoom = robot.lookup("#zoomLabel").queryAs(Label.class);
            int before = parsePercent(zoom.getText());
            Button zoomIn = robot.lookup("#zoomInButton").queryButton();
            robot.interact(zoomIn::fire);
            WaitForAsyncUtils.waitForFxEvents();
            int after = parsePercent(zoom.getText());
            assertThat(after).isGreaterThan(before);
            Button actual = robot.lookup("#actualButton").queryButton();
            robot.interact(actual::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(zoom.getText()).isEqualTo("100%");

            Button next = robot.lookup("#nextImageButton").queryButton();
            robot.interact(next::fire);
            WaitForAsyncUtils.waitForFxEvents();
            Thread.sleep(300);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup("#imageIndexLabel").queryAs(Label.class).getText())
                    .isEqualTo("2 / 2");
            assertThat(robot.lookup(".viewer-image").queryAllAs(ImageView.class).stream()
                    .filter(Node::isVisible).map(image -> image.getImage().getWidth()).toList())
                    .containsExactly(360.0);

            Button mode = robot.lookup("#viewModeButton").queryButton();
            robot.interact(mode::fire);
            WaitForAsyncUtils.waitForFxEvents();
            Thread.sleep(300);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup("#viewModeButton").queryButton().getText())
                    .isEqualTo("单张查看");
            assertThat(robot.lookup(".viewer-image").queryAllAs(ImageView.class).stream()
                    .filter(Node::isVisible).count()).isEqualTo(2);
            assertThat(robot.lookup(".viewer-image").queryAllAs(ImageView.class).stream()
                    .filter(Node::isVisible).map(ImageView::getCursor).toList())
                    .containsOnly(Cursor.MOVE);
            Button actualAgain = robot.lookup("#actualButton").queryButton();
            robot.interact(actualAgain::fire);
            WaitForAsyncUtils.waitForFxEvents();
            saveNodeSnapshot(robot.lookup(".viewer-root").query(), "phase1-image-viewer.png");

            List<ImageView> sideBySideImages = robot.lookup(".viewer-image")
                    .queryAllAs(ImageView.class).stream().filter(Node::isVisible).toList();
            ImageView movable = sideBySideImages.getFirst();
            double originalX = movable.getTranslateX();
            double originalY = movable.getTranslateY();
            MouseEvent press = mock(MouseEvent.class);
            when(press.getButton()).thenReturn(MouseButton.PRIMARY);
            when(press.getSceneX()).thenReturn(100.0);
            when(press.getSceneY()).thenReturn(100.0);
            MouseEvent drag = mock(MouseEvent.class);
            when(drag.getSceneX()).thenReturn(180.0);
            when(drag.getSceneY()).thenReturn(145.0);
            MouseEvent release = mock(MouseEvent.class);
            robot.interact(() -> {
                movable.getOnMousePressed().handle(press);
                movable.getOnMouseDragged().handle(drag);
                movable.getOnMouseReleased().handle(release);
            });
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(movable.getTranslateX()).isEqualTo(originalX + 80.0);
            assertThat(movable.getTranslateY()).isEqualTo(originalY + 45.0);
            assertThat(sideBySideImages.get(1).getTranslateX()).isZero();
            assertThat(sideBySideImages.get(1).getTranslateY()).isZero();
            saveNodeSnapshot(robot.lookup(".viewer-root").query(), "phase1-image-viewer-dragged.png");

            robot.interact(mode::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup(".viewer-image").queryAllAs(ImageView.class).stream()
                    .filter(Node::isVisible).count()).isEqualTo(1);
            assertThat(robot.lookup(".viewer-image").queryAllAs(ImageView.class).stream()
                    .filter(Node::isVisible).map(ImageView::getCursor).toList())
                    .containsOnly(Cursor.DEFAULT);
            assertThat(robot.lookup("#imageIndexLabel").queryAs(Label.class).getText())
                    .isEqualTo("2 / 2");

            Button viewerClose = robot.lookup("#viewerCloseButton").queryButton();
            robot.interact(viewerClose::fire);
            WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                    () -> robot.lookup(".viewer-root").queryAll().isEmpty());
            closeDetail(robot);
        } finally {
            restoreClipboard(robot, originalText);
        }
    }

    @Test
    void answerCanBeAddedSeparatelyWithTextAndImageAndIsNotShownInList(FxRobot robot) throws Exception {
        openAddDialog(robot);
        fillMathQuestion(robot, 0, "Limits", "Question needing answer", "Reason", "",
                MasteryLevel.STILL_WRONG);
        saveDialog(robot);
        assertThat(scalar("SELECT COUNT(*) FROM question_images")).isZero();

        selectFirstRow(robot);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#viewButton").queryButton().isDisabled());
        Button view = robot.lookup("#viewButton").queryButton();
        Platform.runLater(view::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".detail-window").queryAll().isEmpty());
        Button addAnswer = robot.lookup("#answerEditButton").queryButton();
        assertThat(addAnswer.getText()).isEqualTo("添加答案");
        assertThat(robot.lookup(".detail-empty").queryAs(Label.class).getText()).contains("尚未添加答案");

        WritableImage answerImage = testImage(520, 320);
        AtomicReference<String> originalText = rememberClipboardAndSetImage(robot, answerImage);
        try {
            Platform.runLater(addAnswer::fire);
            WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                    () -> !robot.lookup("#answerArea").queryAll().isEmpty());
            assertChildWindowsAreIndependent(robot);
            setText(robot, "#answerArea", "This is the saved answer");
            Thread.sleep(250);
            WaitForAsyncUtils.waitForFxEvents();
            Button paste = robot.lookup("#answerPasteImageButton").queryButton();
            robot.interact(paste::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup("#answerAttachmentsPane").queryAs(FlowPane.class)
                    .getChildren()).hasSize(1);
            Button saveAnswer = robot.lookup("#answerSaveButton").queryButton();
            robot.interact(saveAnswer::fire);
            WaitForAsyncUtils.waitFor(4, TimeUnit.SECONDS,
                    () -> !robot.lookup(".detail-answer-text").queryAll().isEmpty());

            assertThat(robot.lookup(".detail-answer-text").queryAs(Label.class).getText())
                    .isEqualTo("This is the saved answer");
            assertThat(robot.lookup("#answerEditButton").queryButton().getText()).isEqualTo("编辑答案");
            assertThat(robot.lookup(".detail-section-label").queryAllAs(Label.class))
                    .extracting(Label::getText).contains("答案图片");
            ImageView detailImage = robot.lookup(".detail-image")
                    .queryAllAs(ImageView.class).stream().findFirst().orElseThrow();
            assertThat(detailImage.getImage().getWidth()).isEqualTo(520.0);
            assertThat(scalar("SELECT COUNT(*) FROM question_images")).isZero();
            assertThat(scalar("SELECT COUNT(*) FROM answer_images")).isEqualTo(1);
            assertThat(scalar("SELECT length(answer_text) FROM questions WHERE id=1"))
                    .isEqualTo("This is the saved answer".length());
            saveNodeSnapshot(robot.lookup(".detail-window").query(), "phase1-answer-detail.png");
            closeDetail(robot);

            assertThat(robot.lookup(".question-card-thumb-box").queryAll().stream()
                    .anyMatch(Node::isVisible)).isFalse();
            assertThat(onlyRow(robot).questionSummary()).isEqualTo("Question needing answer");
        } finally {
            restoreClipboard(robot, originalText);
        }
    }

    @Test
    void countdownCanBeSetFromHeaderDialog(FxRobot robot) throws Exception {
        Button countdown = robot.lookup("#countdownButton").queryButton();
        assertThat(countdown.getText()).isEqualTo("设置考试日期");
        LocalDate target = LocalDate.now().plusDays(100);
        setExamDateViaDialog(robot, target);
        assertThat(countdown.getText()).isEqualTo("距考研 100 天");
    }

    @Test
    void captureDarkCardListForVisualReview(FxRobot robot) throws Exception {
        openAddDialog(robot);
        fillMathQuestion(robot, 0, "函数极限", "函数极限与连续：等价无穷小替换条件", "忽略展开阶数",
                "先判断极限类型", MasteryLevel.STILL_WRONG);
        saveDialog(robot);

        openAddDialog(robot);
        fillMathQuestion(robot, 8, "变上限积分", "变上限积分函数求导：被积函数含参时先换元", "漏乘上限导数",
                "先换元再求导", MasteryLevel.BARELY);
        saveDialog(robot);

        openAddDialog(robot);
        fillMathQuestion(robot, 12, "多元微分", "多元函数可微、偏导连续之间的关系判断", "概念混淆",
                "画关系图记忆", MasteryLevel.SKILLED);
        saveDialog(robot);

        assertThat(questionList(robot).getItems()).hasSize(3);
        assertThat(((Label) robot.lookup("#questionCountLabel").query()).getText())
                .isEqualTo("共 3 道错题");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase1-main-window.png");
    }

    @Test
    void todayAndReviewHistoryHaveEmptyStatesWhenNothingIsDue(FxRobot robot) throws Exception {
        Button todayButton = robot.lookup("#navTodayButton").queryButton();
        robot.interact(todayButton::fire);
        WaitForAsyncUtils.waitForFxEvents();

        assertThat(robot.lookup("#dateLabel").queryAs(Label.class).getText())
                .contains(String.valueOf(LocalDate.now().getYear()));
        assertThat(robot.lookup("#dueCountLabel").queryAs(Label.class).getText()).isEqualTo("0");
        assertThat(robot.lookup("#reviewedCountLabel").queryAs(Label.class).getText()).isEqualTo("0");
        assertThat(robot.lookup("#todayHintLabel").queryAll()).isEmpty();
        assertThat(robot.lookup("#startReviewButton").queryButton().isDisabled()).isTrue();
        saveNodeSnapshot(robot.lookup("#root").query(), "phase2-today-empty.png");

        Button reviewButton = robot.lookup("#navReviewButton").queryButton();
        robot.interact(reviewButton::fire);
        WaitForAsyncUtils.waitForFxEvents();

        assertThat(robot.lookup("#historyRoot").queryAs(Node.class)).isNotNull();
        YearMonth currentMonth = YearMonth.from(LocalDate.now());
        assertThat(robot.lookup("#historyMonthLabel").queryAs(Label.class).getText())
                .isEqualTo(currentMonth.getYear() + "年" + currentMonth.getMonthValue() + "月");
        assertThat(robot.lookup("#historyDetailTitle").queryAs(Label.class).getText())
                .contains("已复习 0 题");
        assertThat(robot.lookup("#historyList").queryListView().getItems()).isEmpty();
        assertThat(robot.lookup("#progressLabel").queryAll()).isEmpty();
        assertThat(showingChildStages("复习记录")).isEmpty();
    }

    @Test
    void planCalendarCanAddEditAndDeleteDailyPlans(FxRobot robot) throws Exception {
        Button planNav = robot.lookup("#navPlanButton").queryButton();
        robot.interact(planNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        LocalDate today = LocalDate.now();
        YearMonth currentMonth = YearMonth.from(today);
        assertThat(robot.lookup("#monthLabel").queryAs(Label.class).getText())
                .isEqualTo(currentMonth.getYear() + "年" + currentMonth.getMonthValue() + "月");
        assertThat(planList(robot).getItems()).isEmpty();
        assertThat(robot.lookup("#selectedDateLabel").queryAs(Label.class).getText())
                .contains("0 项计划");

        Button addPlan = robot.lookup("#addPlanButton").queryButton();
        Platform.runLater(addPlan::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#planTitleField").queryAll().isEmpty());
        assertThat(robot.lookup("#planTitleField").queryAs(TextField.class).getPromptText())
                .isNullOrEmpty();
        assertThat(robot.lookup("#planContentArea").queryAs(TextArea.class).getPromptText())
                .isNullOrEmpty();
        Node editorRoot = robot.lookup(".plan-editor-root").query();
        assertThat(editorRoot.lookupAll(".field-label").stream()
                .filter(node -> node instanceof Label label && label.getText().contains("可选"))
                .count()).isZero();
        saveNodeSnapshot(editorRoot, "phase3-plan-editor.png");
        setText(robot, "#planTitleField", "高数复习");
        setText(robot, "#planContentArea", "第1讲 函数极限");
        choose(robot, "#planStartTimeBox", "08:15");
        choose(robot, "#planEndTimeBox", "09:15");
        Button savePlan = robot.lookup("#planSaveButton").queryButton();
        robot.interact(savePlan::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#planTitleField").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(planList(robot).getItems()).hasSize(1);
        assertThat(robot.lookup(".plan-title").queryAs(Label.class).getText())
                .isEqualTo("高数复习");
        assertThat(robot.lookup(".plan-time").queryAs(Label.class).getText())
                .isEqualTo("08:15 – 09:15");
        assertThat(textsIn(robot.lookup("#planDay-" + today).query(), ".calendar-day-count"))
                .containsExactly("1项");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase3-plan-calendar.png");

        Button addAgain = robot.lookup("#addPlanButton").queryButton();
        Platform.runLater(addAgain::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#planTitleField").queryAll().isEmpty());
        setText(robot, "#planTitleField", "重叠计划");
        choose(robot, "#planStartTimeBox", "08:30");
        choose(robot, "#planEndTimeBox", "09:30");
        Button saveOverlap = robot.lookup("#planSaveButton").queryButton();
        robot.interact(saveOverlap::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#planTitleField").queryAll()).hasSize(1);
        assertThat(robot.lookup("#planStatusLabel").queryAs(Label.class).getText())
                .contains("重叠").contains("高数复习");
        Button cancelOverlap = robot.lookup("#planCancelButton").queryButton();
        robot.interact(cancelOverlap::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#planTitleField").queryAll().isEmpty());

        Button nextMonth = robot.lookup("#nextMonthButton").queryButton();
        robot.interact(nextMonth::fire);
        WaitForAsyncUtils.waitForFxEvents();
        YearMonth following = currentMonth.plusMonths(1);
        assertThat(robot.lookup("#monthLabel").queryAs(Label.class).getText())
                .isEqualTo(following.getYear() + "年" + following.getMonthValue() + "月");
        Button todayButton = robot.lookup("#todayButton").queryButton();
        robot.interact(todayButton::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#monthLabel").queryAs(Label.class).getText())
                .isEqualTo(currentMonth.getYear() + "年" + currentMonth.getMonthValue() + "月");
        assertThat(planList(robot).getItems()).hasSize(1);

        robot.interact(() -> planList(robot).getSelectionModel().select(0));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#editPlanButton").queryButton().isDisabled()).isFalse();
        Button editPlan = robot.lookup("#editPlanButton").queryButton();
        Platform.runLater(editPlan::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#planTitleField").queryAll().isEmpty());
        assertThat(robot.lookup("#planTitleField").queryAs(TextField.class).getText())
                .isEqualTo("高数复习");
        setText(robot, "#planTitleField", "高数复习修改");
        choose(robot, "#planStartTimeBox", "08:30");
        choose(robot, "#planEndTimeBox", "09:30");
        Button saveEdit = robot.lookup("#planSaveButton").queryButton();
        robot.interact(saveEdit::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#planTitleField").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(planList(robot).getItems().getFirst().title()).isEqualTo("高数复习修改");
        assertThat(robot.lookup(".plan-title").queryAs(Label.class).getText())
                .isEqualTo("高数复习修改");
        assertThat(robot.lookup(".plan-time").queryAs(Label.class).getText())
                .isEqualTo("08:30 – 09:30");

        robot.interact(() -> planList(robot).getSelectionModel().select(0));
        WaitForAsyncUtils.waitForFxEvents();
        Button deletePlan = robot.lookup("#deletePlanButton").queryButton();
        Platform.runLater(deletePlan::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".confirm-title").queryAll().isEmpty());
        assertThat(robot.lookup(".confirm-title").queryAs(Label.class).getText())
                .isEqualTo("删除这项学习计划？");
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#confirmDeleteButton").queryAll().isEmpty());
        Button confirmDelete = robot.lookup("#confirmDeleteButton").queryButton();
        robot.interact(confirmDelete::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup(".dialog-pane").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(planList(robot).getItems()).isEmpty();
        assertThat(textsIn(robot.lookup("#planDay-" + today).query(), ".calendar-day-count"))
                .isEmpty();
        assertThat(textsIn(robot.lookup("#planDay-" + today).query(), ".calendar-day-number"))
                .containsExactly(Integer.toString(today.getDayOfMonth()));
        assertThat(robot.lookup("#selectedDateLabel").queryAs(Label.class).getText())
                .contains("0 项计划");
    }

    @Test
    void planSelectionEnablesActionsAndCompletionToggleHasNoCheckbox(FxRobot robot) throws Exception {
        LocalDate today = LocalDate.now();
        String stamp = today + " 07:00:00";
        executeSql("""
                INSERT INTO study_plans (
                    plan_date, subject, title, content, start_time, end_time,
                    completed, completed_at, created_at, updated_at
                ) VALUES
                    ('%s','数学','第一条计划','','','',0,NULL,'%s','%s'),
                    ('%s','英语','第二条计划','','','',0,NULL,'%s','%s')
                """.formatted(today, stamp, stamp, today, stamp, stamp));
        Button planNav = robot.lookup("#navPlanButton").queryButton();
        robot.interact(planNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        ListView<StudyPlan> list = planList(robot);
        assertThat(list.getItems()).hasSize(2);
        assertThat(robot.lookup("#editPlanButton").queryButton().isDisabled()).isTrue();
        assertThat(robot.lookup("#deletePlanButton").queryButton().isDisabled()).isTrue();
        assertThat(robot.lookup(".plan-list .check-box").queryAll().stream()
                .filter(Node::isVisible).toList()).isEmpty();
        assertThat(robot.lookup(".plan-completed-toggle").queryAllAs(Button.class))
                .hasSize(2).extracting(Button::getText).containsOnly("标记完成");

        Button secondToggle = robot.lookup(".plan-completed-toggle")
                .queryAllAs(Button.class).stream().toList().get(1);
        robot.interact(secondToggle::fire);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> scalar("SELECT COUNT(*) FROM study_plans "
                        + "WHERE completed=1 AND title='第二条计划'") == 1);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(list.getSelectionModel().getSelectedItem().title()).isEqualTo("第二条计划");
        assertThat(robot.lookup("#editPlanButton").queryButton().isDisabled()).isFalse();
        assertThat(robot.lookup("#deletePlanButton").queryButton().isDisabled()).isFalse();
        assertThat(robot.lookup(".plan-completed-toggle").queryAllAs(Button.class))
                .extracting(Button::getText).containsExactly("标记完成", "已完成");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase8-plan-selected.png");

        Button edit = robot.lookup("#editPlanButton").queryButton();
        Platform.runLater(edit::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#planTitleField").queryAll().isEmpty());
        assertThat(robot.lookup("#planTitleField").queryAs(TextField.class).getText())
                .isEqualTo("第二条计划");
        Button cancel = robot.lookup("#planCancelButton").queryButton();
        robot.interact(cancel::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#planTitleField").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(list.getSelectionModel().getSelectedItem().title()).isEqualTo("第二条计划");
        assertThat(robot.lookup("#editPlanButton").queryButton().isDisabled()).isFalse();
        assertThat(robot.lookup("#deletePlanButton").queryButton().isDisabled()).isFalse();
    }

    @Test
    void planCardsCanBatchCompletePendingAndDeleteSelectedItems(FxRobot robot) throws Exception {
        LocalDate today = LocalDate.now();
        String stamp = today + " 07:00:00";
        executeSql("""
                INSERT INTO study_plans (
                    plan_date, subject, title, content, start_time, end_time,
                    completed, completed_at, created_at, updated_at
                ) VALUES
                    ('%s','数学','批量计划一','','','',0,NULL,'%s','%s'),
                    ('%s','英语','批量计划二','','','',0,NULL,'%s','%s'),
                    ('%s','408','批量计划三','','','',0,NULL,'%s','%s')
                """.formatted(today, stamp, stamp, today, stamp, stamp, today, stamp, stamp));
        Button planNav = robot.lookup("#navPlanButton").queryButton();
        robot.interact(planNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#planBatchBar").query().isVisible()).isFalse();
        ToggleButton batchMode = robot.lookup("#planBatchModeButton").queryAs(ToggleButton.class);
        assertThat(batchMode.getText()).isEqualTo("批量操作");
        assertThat(robot.lookup(".plan-list .batch-check").queryAllAs(CheckBox.class).stream()
                .filter(Node::isVisible).toList()).isEmpty();

        robot.interact(batchMode::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#planBatchBar").query().isVisible()).isTrue();
        assertThat(batchMode.getText()).isEqualTo("退出批量");
        assertThat(robot.lookup("#editPlanButton").queryButton().isDisabled()).isTrue();
        assertThat(robot.lookup("#deletePlanButton").queryButton().isDisabled()).isTrue();
        assertThat(robot.lookup("#batchCompleteButton").queryButton().isDisabled()).isTrue();
        List<CheckBox> batchChecks = robot.lookup(".plan-list .batch-check")
                .queryAllAs(CheckBox.class).stream().filter(Node::isVisible).toList();
        assertThat(batchChecks).hasSize(3).allMatch(box -> !box.isSelected());
        robot.interact(batchChecks.get(0)::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedPlanCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 1 项");
        assertThat(robot.lookup("#batchCompleteButton").queryButton().isDisabled()).isFalse();
        robot.interact(() -> robot.lookup(".plan-list .batch-check")
                .queryAllAs(CheckBox.class).stream().filter(Node::isVisible)
                .toList().get(1).fire());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedPlanCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 2 项");
        CheckBox selectAll = robot.lookup("#selectAllPlansBox").queryAs(CheckBox.class);
        robot.interact(selectAll::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedPlanCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 3 项");
        robot.interact(() -> robot.lookup(".plan-list .batch-check")
                .queryAllAs(CheckBox.class).stream().filter(Node::isVisible)
                .toList().get(2).fire());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#selectedPlanCountLabel").queryAs(Label.class).getText())
                .isEqualTo("已选 2 项");

        Button batchComplete = robot.lookup("#batchCompleteButton").queryButton();
        robot.interact(batchComplete::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> scalar("SELECT COUNT(*) FROM study_plans "
                        + "WHERE completed=1 AND completed_at IS NOT NULL") == 2);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#planBatchBar").query().isVisible()).isFalse();
        assertThat(batchMode.getText()).isEqualTo("批量操作");
        assertThat(robot.lookup(".plan-completed-toggle").queryAllAs(Button.class))
                .extracting(Button::getText).containsExactly("已完成", "已完成", "标记完成");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase8-plan-batch-after-complete.png");

        robot.interact(batchMode::fire);
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(robot.lookup("#selectAllPlansBox").queryAs(CheckBox.class)::fire);
        WaitForAsyncUtils.waitForFxEvents();
        Button batchPending = robot.lookup("#batchPendingButton").queryButton();
        robot.interact(batchPending::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> scalar("SELECT COUNT(*) FROM study_plans WHERE completed=1") == 0);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup(".plan-completed-toggle").queryAllAs(Button.class))
                .extracting(Button::getText).containsOnly("标记完成");

        robot.interact(batchMode::fire);
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(robot.lookup("#selectAllPlansBox").queryAs(CheckBox.class)::fire);
        WaitForAsyncUtils.waitForFxEvents();
        saveNodeSnapshot(robot.lookup("#root").query(), "phase8-plan-batch-selected.png");
        Button batchDelete = robot.lookup("#batchDeleteButton").queryButton();
        Platform.runLater(batchDelete::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".confirm-title").queryAll().isEmpty());
        assertThat(robot.lookup(".confirm-title").queryAs(Label.class).getText())
                .isEqualTo("删除选中的 3 项学习计划？");
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#confirmDeleteButton").queryAll().isEmpty());
        Button confirmDelete = robot.lookup("#confirmDeleteButton").queryButton();
        robot.interact(confirmDelete::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup(".dialog-pane").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(planList(robot).getItems()).isEmpty();
        assertThat(scalar("SELECT COUNT(*) FROM study_plans")).isZero();
        assertThat(robot.lookup("#planBatchBar").query().isVisible()).isFalse();
    }

    @Test
    void studyPlanCanAttachViewAndRemovePastedImages(FxRobot robot) throws Exception {
        Button planNav = robot.lookup("#navPlanButton").queryButton();
        robot.interact(planNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        Button addPlan = robot.lookup("#addPlanButton").queryButton();
        Platform.runLater(addPlan::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#planTitleField").queryAll().isEmpty());
        setText(robot, "#planTitleField", "带图计划");
        AtomicReference<String> originalClipboard =
                rememberClipboardAndSetImage(robot, testImage(640, 480));
        try {
            Button paste = robot.lookup("#planPasteImageButton").queryButton();
            robot.interact(paste::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup("#planImagePane").query().isVisible()).isTrue();
            assertThat(robot.lookup(".plan-image-preview").queryAllAs(ImageView.class))
                    .hasSize(1);
            assertThat(robot.lookup(".plan-image-preview").queryAs(ImageView.class)
                    .getImage().getWidth()).isEqualTo(640.0);
            saveNodeSnapshot(robot.lookup(".plan-editor-root").query(),
                    "phase6-plan-editor-image.png");
            Button save = robot.lookup("#planSaveButton").queryButton();
            robot.interact(save::fire);
            WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                    () -> robot.lookup("#planTitleField").queryAll().isEmpty());
        } finally {
            restoreClipboard(robot, originalClipboard);
        }
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(planList(robot).getItems()).hasSize(1);
        assertThat(scalar("SELECT COUNT(*) FROM study_plan_images")).isEqualTo(1);
        assertThat(robot.lookup(".plan-image-thumb").queryAllAs(ImageView.class)).hasSize(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase6-plan-with-images.png");
        ImageView thumbnail = robot.lookup(".plan-image-thumb").queryAs(ImageView.class);
        Platform.runLater(() -> thumbnail.getOnMouseClicked().handle(null));
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".viewer-root").queryAll().isEmpty());
        Button viewerClose = robot.lookup("#viewerCloseButton").queryButton();
        robot.interact(viewerClose::fire);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup(".viewer-root").queryAll().isEmpty());

        robot.interact(() -> planList(robot).getSelectionModel().select(0));
        WaitForAsyncUtils.waitForFxEvents();
        Button edit = robot.lookup("#editPlanButton").queryButton();
        Platform.runLater(edit::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#planTitleField").queryAll().isEmpty());
        assertThat(robot.lookup(".plan-image-preview").queryAllAs(ImageView.class))
                .hasSize(1);
        Button removeImage = robot.lookup("#planImageRemove-0").queryButton();
        robot.interact(removeImage::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#planImagePane").query().isVisible()).isFalse();
        Button saveEdited = robot.lookup("#planSaveButton").queryButton();
        robot.interact(saveEdited::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#planTitleField").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(scalar("SELECT COUNT(*) FROM study_plan_images")).isZero();
        assertThat(robot.lookup(".plan-image-thumb").queryAll()).isEmpty();
    }

    @Test
    void planCalendarShowsHolidayWorkdayAndCombinedPlanMarkers(FxRobot robot) throws Exception {
        Button planNav = robot.lookup("#navPlanButton").queryButton();
        robot.interact(planNav::fire);
        WaitForAsyncUtils.waitForFxEvents();

        YearMonth targetMonth = YearMonth.of(2026, 2);
        YearMonth currentMonth = YearMonth.from(LocalDate.now());
        Button monthStep = robot.lookup(currentMonth.isAfter(targetMonth)
                ? "#prevMonthButton" : "#nextMonthButton").queryButton();
        while (!robot.lookup("#monthLabel").queryAs(Label.class).getText()
                .equals("2026年2月")) {
            robot.interact(monthStep::fire);
            WaitForAsyncUtils.waitForFxEvents();
        }
        assertThat(robot.lookup(".calendar-data-note").queryAll()).isEmpty();

        Button springFestival = robot.lookup("#planDay-2026-02-15").queryButton();
        assertThat(springFestival.getStyleClass()).contains("holiday", "weekend");
        assertThat(textsIn(springFestival, ".calendar-day-holiday")).containsExactly("春节");
        assertThat(textsIn(springFestival, ".calendar-day-workday")).isEmpty();

        Button adjustedWorkday = robot.lookup("#planDay-2026-02-14").queryButton();
        assertThat(adjustedWorkday.getStyleClass()).contains("workday-shift");
        assertThat(textsIn(adjustedWorkday, ".calendar-day-workday")).containsExactly("班");
        assertThat(adjustedWorkday.getTooltip().getText()).contains("调休上班");

        Button weekdayHoliday = robot.lookup("#planDay-2026-02-16").queryButton();
        assertThat(weekdayHoliday.getStyleClass()).contains("holiday");
        assertThat(weekdayHoliday.getStyleClass()).doesNotContain("weekend");
        assertThat(textsIn(weekdayHoliday, ".calendar-day-holiday")).containsExactly("春节");

        robot.interact(springFestival::fire);
        WaitForAsyncUtils.waitForFxEvents();
        Button addPlan = robot.lookup("#addPlanButton").queryButton();
        Platform.runLater(addPlan::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#planTitleField").queryAll().isEmpty());
        setText(robot, "#planTitleField", "春节复习");
        Button savePlan = robot.lookup("#planSaveButton").queryButton();
        robot.interact(savePlan::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#planTitleField").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();

        Button holidayWithPlan = robot.lookup("#planDay-2026-02-15").queryButton();
        assertThat(textsIn(holidayWithPlan, ".calendar-day-holiday")).containsExactly("春节");
        assertThat(textsIn(holidayWithPlan, ".calendar-day-count")).containsExactly("1项");
        assertThat(holidayWithPlan.getTooltip().getText())
                .contains("春节（放假）").contains("1 项学习计划");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase4-plan-holiday-calendar.png");
    }

    @Test
    void planCalendarCanSyncLocalIcsAndAutoRefresh(FxRobot robot) throws Exception {
        LocalDate today = LocalDate.now();
        String start = today.toString().replace("-", "");
        String end = today.plusDays(1).toString().replace("-", "");
        Path icsFile = dbPath.getParent().resolve("host-calendar.ics");
        String firstEvent = """
                BEGIN:VCALENDAR\r
                VERSION:2.0\r
                BEGIN:VEVENT\r
                UID:host-calendar-test\r
                DTSTART;VALUE=DATE:%s\r
                DTEND;VALUE=DATE:%s\r
                SUMMARY:本机日程测试\r
                LOCATION:自习室\r
                END:VEVENT\r
                END:VCALENDAR\r
                """.formatted(start, end);
        Files.writeString(icsFile, firstEvent);
        String sqlPath = icsFile.toAbsolutePath().toString().replace("'", "''");
        executeSql("INSERT OR REPLACE INTO settings(key,value) VALUES"
                + "('local_calendar_ics_path','" + sqlPath + "')");

        Button planNav = robot.lookup("#navPlanButton").queryButton();
        robot.interact(planNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".host-event-title").queryAllAs(Label.class).isEmpty());
        assertThat(robot.lookup("#hostEventsBox").query().isVisible()).isTrue();
        assertThat(robot.lookup(".host-event-title").queryAs(Label.class).getText())
                .isEqualTo("本机日程测试");
        assertThat(robot.lookup(".host-event-meta").queryAs(Label.class).getText())
                .contains("全天").contains("自习室");
        assertThat(robot.lookup("#planDay-" + today).queryButton().lookupAll(
                ".calendar-day-host-dot")).hasSize(1);
        assertThat(robot.lookup("#planDay-" + today).queryButton().getTooltip().getText())
                .contains("本机日程：本机日程测试");
        assertThat(robot.lookup("#hostCalendarButton").queryAs(MenuButton.class)
                .getTooltip().getText()).contains("host-calendar.ics");

        String updatedEvent = firstEvent.replace("本机日程测试", "本机日程更新啦");
        Files.writeString(icsFile, updatedEvent);
        WaitForAsyncUtils.waitFor(7, TimeUnit.SECONDS,
                () -> robot.lookup(".host-event-title").queryAllAs(Label.class).stream()
                        .anyMatch(label -> "本机日程更新啦".equals(label.getText())));
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup("#planDay-" + today).queryButton().lookupAll(
                        ".calendar-day-host-dot").size() == 1);
        assertThat(robot.lookup("#hostEventsBox").query().isVisible()).isTrue();
        assertThat(robot.lookup("#planDay-" + today).queryButton().lookupAll(
                ".calendar-day-host-dot")).hasSize(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase4-plan-host-calendar.png");
    }

    @Test
    void todayAndReviewShowTodayPlanCompletionAndSyncState(FxRobot robot) throws Exception {
        LocalDate today = LocalDate.now();
        String timestamp = today + " 09:00:00";
        executeSql("INSERT INTO study_plans(plan_date,subject,title,content,start_time,end_time,"
                + "created_at,updated_at) VALUES ('" + today + "','数学','高数复习','函数极限',"
                + "'','','" + timestamp + "','" + timestamp + "')");
        executeSql("INSERT INTO study_plans(plan_date,subject,title,content,start_time,end_time,"
                + "created_at,updated_at) VALUES ('" + today + "','408','408刷题','数据结构',"
                + "'','','" + timestamp + "','" + timestamp + "')");

        Button todayNav = robot.lookup("#navTodayButton").queryButton();
        robot.interact(todayNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#todayPlanProgressLabel").queryAs(Label.class).getText())
                .startsWith("已完成 0 / 2").contains("完成率 0%");
        assertThat(robot.lookup("#todayPlanOnTimeCount").queryAs(Label.class).getText())
                .isEqualTo("按时完成 0");
        assertThat(robot.lookup("#todayPlanPendingCount").queryAs(Label.class).getText())
                .isEqualTo("待完成 2");
        List<CheckBox> checks = robot.lookup(".today-plan-check").queryAllAs(CheckBox.class).stream().toList();
        assertThat(checks).hasSize(2);
        assertThat(checks).allMatch(checkBox -> !checkBox.isSelected());
        assertThat(robot.lookup(".today-plan-status").queryAllAs(Label.class))
                .extracting(Label::getText).containsExactly("待完成", "待完成");

        robot.interact(checks.get(0)::fire);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup("#todayPlanProgressLabel").queryAs(Label.class)
                        .getText().startsWith("已完成 1 / 2"));
        assertThat(robot.lookup("#todayPlanProgressLabel").queryAs(Label.class).getText())
                .contains("完成率 50%");
        assertThat(robot.lookup("#todayPlanOnTimeCount").queryAs(Label.class).getText())
                .isEqualTo("按时完成 1");
        assertThat(robot.lookup("#todayPlanPendingCount").queryAs(Label.class).getText())
                .isEqualTo("待完成 1");
        assertThat(scalar("SELECT COUNT(*) FROM study_plans WHERE completed=1")).isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM study_plans "
                + "WHERE completed=1 AND completed_at IS NOT NULL")).isEqualTo(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase5-today-plan-progress.png");

        Button reviewNav = robot.lookup("#navReviewButton").queryButton();
        robot.interact(reviewNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#todayPlanProgressLabel").queryAs(Label.class).getText())
                .startsWith("已完成 1 / 2").contains("完成率 50%");
        assertThat(robot.lookup(".today-plan-meta").queryAllAs(Label.class)).hasSize(2);
        assertThat(robot.lookup(".today-plan-status").queryAllAs(Label.class)).hasSize(2);
        assertThat(robot.lookup(".today-plan-check").queryAllAs(CheckBox.class).stream()
                .filter(CheckBox::isSelected).map(CheckBox::getText).toList())
                .containsExactly("高数复习");
        CheckBox second = robot.lookup(".today-plan-check").queryAllAs(CheckBox.class).stream()
                .filter(checkBox -> "408刷题".equals(checkBox.getText()))
                .findFirst().orElseThrow();
        robot.interact(second::fire);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup("#todayPlanProgressLabel").queryAs(Label.class)
                        .getText().startsWith("已完成 2 / 2"));
        assertThat(robot.lookup("#todayPlanProgressLabel").queryAs(Label.class).getText())
                .contains("完成率 100%");
        assertThat(robot.lookup("#todayPlanOnTimeCount").queryAs(Label.class).getText())
                .isEqualTo("按时完成 2");
        assertThat(scalar("SELECT COUNT(*) FROM study_plans WHERE completed=1")).isEqualTo(2);
        assertThat(scalar("SELECT COUNT(*) FROM study_plans "
                + "WHERE completed=1 AND completed_at IS NOT NULL")).isEqualTo(2);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase5-review-plan-progress.png");

        robot.interact(todayNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#todayPlanProgressLabel").queryAs(Label.class).getText())
                .startsWith("已完成 2 / 2").contains("完成率 100%");
        assertThat(robot.lookup(".today-plan-check").queryAllAs(CheckBox.class))
                .allMatch(CheckBox::isSelected);

        Button planNav = robot.lookup("#navPlanButton").queryButton();
        robot.interact(planNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup(".plan-completed-toggle").queryAllAs(Button.class))
                .hasSize(2).extracting(Button::getText).containsOnly("已完成");
    }

    @Test
    void todayCanManuallyCheckInAndStatsIncludeIt(FxRobot robot) throws Exception {
        Button todayNav = robot.lookup("#navTodayButton").queryButton();
        robot.interact(todayNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#todayStudySummaryLabel").queryAs(Label.class).getText())
                .isEqualTo("今日打卡 0 次 · 0 分钟");
        Button checkIn = robot.lookup("#checkInButton").queryButton();
        Platform.runLater(checkIn::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#checkInSubjectBox").queryAll().isEmpty());
        saveNodeSnapshot(robot.lookup(".plan-editor-root").query(), "phase7-checkin-dialog.png");
        @SuppressWarnings("unchecked")
        ComboBox<String> subjectBox = robot.lookup("#checkInSubjectBox")
                .queryAs(ComboBox.class);
        robot.interact(() -> subjectBox.setValue("408"));
        @SuppressWarnings("unchecked")
        javafx.scene.control.Spinner<Integer> minutes =
                robot.lookup("#checkInMinutesSpinner").queryAs(javafx.scene.control.Spinner.class);
        robot.interact(() -> minutes.getEditor().setText("40"));
        setText(robot, "#checkInNoteArea", "操作系统真题");
        Button saveCheckIn = robot.lookup("#checkInSaveButton").queryButton();
        robot.interact(saveCheckIn::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#checkInSubjectBox").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#todayStudySummaryLabel").queryAs(Label.class).getText())
                .isEqualTo("今日打卡 1 次 · 40 分钟");
        assertThat(scalar("SELECT COUNT(*) FROM study_logs WHERE subject='408' "
                + "AND minutes=40 AND note='操作系统真题'")).isEqualTo(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase7-today-checkin.png");

        Button statsNav = robot.lookup("#navStatsButton").queryButton();
        robot.interact(statsNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#checkinsTodayValue").queryAs(Label.class).getText())
                .isEqualTo("1");
        assertThat(robot.lookup("#minutesTodayValue").queryAs(Label.class).getText())
                .isEqualTo("40");
        assertThat(robot.lookup("#minutesSubjectValue-0").queryAs(Label.class).getText())
                .isEqualTo("0");
        assertThat(robot.lookup("#minutesSubjectValue-1").queryAs(Label.class).getText())
                .isEqualTo("40");
    }

    @Test
    void statisticsPageShowsTodayMetricsSubjectBreakdownsAndDailyCharts(FxRobot robot) throws Exception {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        executeSql("""
                INSERT INTO questions (
                    subject, subsubject, chapter, topic, question_summary, error_reason,
                    personal_note, mastery_level, proficiency_step, created_at, next_review_at
                ) VALUES
                    ('数学', NULL, '章节', '考点', '统计数学到期', '原因', '', '仍不会', 0,
                     '%s', '%s'),
                    ('数学', NULL, '章节', '考点', '统计数学稍后', '原因', '', '仍不会', 0,
                     '%s', '%s'),
                    ('408', NULL, '章节', '考点', '统计408到期', '原因', '', '仍不会', 0,
                     '%s', '%s')
                """.formatted(today.minusDays(2) + " 09:00:00", today,
                today.minusDays(1) + " 09:00:00", today.plusDays(7),
                today + " 09:00:00", today));
        long mathDue = scalar("SELECT id FROM questions WHERE question_summary='统计数学到期'");
        long mathLater = scalar("SELECT id FROM questions WHERE question_summary='统计数学稍后'");
        long csDue = scalar("SELECT id FROM questions WHERE question_summary='统计408到期'");
        String nextDate = today.plusDays(7).toString();
        String tomorrow = today.plusDays(1).toString();
        executeSql("""
                INSERT INTO review_logs (
                    question_id, reviewed_at, result, is_correct, interval_days,
                    next_review_at, note
                ) VALUES
                    (%d, '%s 09:00:00', '熟练', 1, 7, '%s', ''),
                    (%d, '%s 09:10:00', '勉强掌握', 0, 7, '%s', ''),
                    (%d, '%s 10:00:00', '熟练', 1, 7, '%s', ''),
                    (%d, '%s 09:20:00', '仍不会', NULL, 7, '%s', '')
                """.formatted(
                mathDue, today, nextDate,
                csDue, today, nextDate,
                mathLater, yesterday, nextDate,
                mathLater, today, tomorrow));
        executeSql("""
                INSERT INTO study_logs (study_date, subject, minutes, note, created_at) VALUES
                    ('%s', '数学', 25, '', '%s 09:00:00'),
                    ('%s', '408', 50, '', '%s 09:10:00'),
                    ('%s', '数学', 30, '', '%s 09:00:00')
                """.formatted(today, today, today, today, yesterday, yesterday));
        for (int age = 6; age >= 1; age--) {
            LocalDate date = today.minusDays(age);
            int mathTotal = age >= 4 ? 1 : 2;
            int csTotal = age >= 2 ? 1 : 0;
            int due = age % 2 == 0 ? 1 : 0;
            executeSql("""
                    INSERT OR REPLACE INTO daily_question_stats
                        (stat_date, subject, total_questions, due_questions)
                    VALUES
                        ('%s', '数学', %d, %d), ('%s', '408', %d, %d),
                        ('%s', '英语', 0, 0), ('%s', '政治', 0, 0)
                    """.formatted(date, mathTotal, due, date, csTotal, due, date, date));
        }
        String stamp = today + " 08:00:00";
        executeSql("""
                INSERT INTO study_plans (
                    plan_date, subject, title, content, start_time, end_time,
                    completed, completed_at, created_at, updated_at
                ) VALUES
                    ('%s','数学','计划按时','','08:00','09:00',1,'%s 08:30:00','%s','%s'),
                    ('%s','英语','计划延迟','','09:00','10:00',1,'%s 10:30:00','%s','%s'),
                    ('%s','政治','计划未完成','','','',0,NULL,'%s','%s'),
                    ('%s','数学','昨天按时','','08:00','09:00',1,'%s 08:20:00','%s','%s'),
                    ('%s','408','昨天未完成','','','',0,NULL,'%s','%s'),
                    ('%s','数学','前日按时','','','',1,'%s 20:00:00','%s','%s')
                """.formatted(
                today, today, stamp, stamp,
                today, today, stamp, stamp,
                today, stamp, stamp,
                yesterday, yesterday, stamp, stamp,
                yesterday, stamp, stamp,
                today.minusDays(2), today.minusDays(2), stamp, stamp));

        Button statsNav = robot.lookup("#navStatsButton").queryButton();
        robot.interact(statsNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#totalQuestionsValue").queryAs(Label.class).getText())
                .isEqualTo("3");
        assertThat(robot.lookup("#dueTodayValue").queryAs(Label.class).getText())
                .isEqualTo("2");
        assertThat(robot.lookup("#reviewsTodayValue").queryAs(Label.class).getText())
                .isEqualTo("3");
        assertThat(robot.lookup("#totalReviewsValue").queryAs(Label.class).getText())
                .isEqualTo("4");
        assertThat(robot.lookup("#accuracyTodayValue").queryAs(Label.class).getText())
                .isEqualTo("50%");
        assertThat(robot.lookup("#checkinsTodayValue").queryAs(Label.class).getText())
                .isEqualTo("2");
        assertThat(robot.lookup("#minutesTodayValue").queryAs(Label.class).getText())
                .isEqualTo("75");
        assertThat(robot.lookup("#questionSubjectValue-0").queryAs(Label.class).getText())
                .isEqualTo("2");
        assertThat(robot.lookup("#questionSubjectValue-1").queryAs(Label.class).getText())
                .isEqualTo("1");
        assertThat(robot.lookup("#minutesSubjectValue-0").queryAs(Label.class).getText())
                .isEqualTo("25");
        assertThat(robot.lookup("#minutesSubjectValue-1").queryAs(Label.class).getText())
                .isEqualTo("50");
        assertThat(robot.lookup("#accuracySubjectValue-0").queryAs(Label.class).getText())
                .isEqualTo("100%");
        assertThat(robot.lookup("#accuracySubjectValue-1").queryAs(Label.class).getText())
                .isEqualTo("0%");
        assertThat(robot.lookup("#accuracySubjectValue-2").queryAs(Label.class).getText())
                .isEqualTo("--");
        assertThat(robot.lookup("#accuracySubjectValue-3").queryAs(Label.class).getText())
                .isEqualTo("--");
        assertThat(robot.lookup("#todayPlanCompletionValue").queryAs(Label.class).getText())
                .isEqualTo("2 / 3");
        assertThat(robot.lookup("#todayPlanRateValue").queryAs(Label.class).getText())
                .isEqualTo("67%");
        assertThat(robot.lookup("#todayPlanOnTimeValue").queryAs(Label.class).getText())
                .isEqualTo("1");
        assertThat(robot.lookup("#todayPlanLateValue").queryAs(Label.class).getText())
                .isEqualTo("1");

        assertThat(robot.lookup("#chartQuestionTrend").queryAll()).hasSize(1);
        assertThat(robot.lookup("#chartAccuracyTrend").queryAll()).hasSize(1);
        assertThat(robot.lookup("#chartPlanRateTrend").queryAll()).hasSize(1);
        assertThat(robot.lookup("#chartReviewTrend").queryAll()).isEmpty();
        assertThat(robot.lookup("#chartMinutesTrend").queryAll()).isEmpty();
        @SuppressWarnings("rawtypes")
        javafx.scene.chart.LineChart accuracyChart =
                robot.lookup("#chartAccuracyTrend").queryAs(javafx.scene.chart.LineChart.class);
        assertThat(accuracyChart.getData()).hasSize(3);
        @SuppressWarnings("rawtypes")
        javafx.scene.chart.LineChart planRateChart =
                robot.lookup("#chartPlanRateTrend").queryAs(javafx.scene.chart.LineChart.class);
        assertThat(planRateChart.getData()).hasSize(2);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase5-statistics-top.png");

        ToggleButton accuracyToggle = robot.lookup("#chartToggle-accuracy").queryAs(ToggleButton.class);
        ToggleButton planCountsToggle = robot.lookup("#chartToggle-planCounts").queryAs(ToggleButton.class);
        assertThat(accuracyToggle.isSelected()).isTrue();
        assertThat(planCountsToggle.isSelected()).isFalse();
        robot.interact(planCountsToggle::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#chartPlanCountsTrend").queryAll()).hasSize(1);
        @SuppressWarnings("rawtypes")
        javafx.scene.chart.LineChart planCountsChart =
                robot.lookup("#chartPlanCountsTrend").queryAs(javafx.scene.chart.LineChart.class);
        assertThat(planCountsChart.getData()).hasSize(4);
        robot.interact(accuracyToggle::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#chartAccuracyTrend").queryAll()).isEmpty();
        assertThat(scalar("SELECT COUNT(*) FROM settings WHERE key='stats_visible_charts' "
                + "AND value='question,planCounts,planRate'")).isEqualTo(1);
        Button todayNav = robot.lookup("#navTodayButton").queryButton();
        robot.interact(todayNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(statsNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#chartToggle-accuracy").queryAs(ToggleButton.class).isSelected())
                .isFalse();
        assertThat(robot.lookup("#chartPlanCountsTrend").queryAll()).hasSize(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase7-statistics-selected-charts.png");

        Node scroll = robot.lookup(".stats-scroll").query();
        robot.interact(() -> ((javafx.scene.control.ScrollPane) scroll).setVvalue(1.0));
        WaitForAsyncUtils.waitForFxEvents();
        saveNodeSnapshot(robot.lookup("#root").query(), "phase5-statistics-charts.png");
    }

    @Test
    void pomodoroCanStartPauseResetAndSwitchModes(FxRobot robot) throws Exception {
        Button pomodoroNav = robot.lookup("#navPomodoroButton").queryButton();
        robot.interact(pomodoroNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#todayFocusLabel").queryAs(Label.class).getText())
                .isEqualTo("今日专注 0 分钟 · 0 个番茄");
        Label phase = robot.lookup("#phaseLabel").queryAs(Label.class);
        Label clock = robot.lookup("#timeLabel").queryAs(Label.class);
        Button startPause = robot.lookup("#startPauseButton").queryButton();
        assertThat(phase.getText()).isEqualTo("专注");
        assertThat(clock.getText()).isEqualTo("25:00");
        assertThat(startPause.getText()).isEqualTo("开始");
        assertThat(robot.lookup("#focusModeButton").queryButton().getStyleClass())
                .contains("active");

        robot.interact(startPause::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(startPause.getText()).isEqualTo("暂停");
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS, () -> !clock.getText().equals("25:00"));
        robot.interact(startPause::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(startPause.getText()).isEqualTo("继续");
        String pausedText = clock.getText();
        Thread.sleep(1100);
        assertThat(clock.getText()).isEqualTo(pausedText);

        Button reset = robot.lookup("#resetButton").queryButton();
        robot.interact(reset::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(clock.getText()).isEqualTo("25:00");
        assertThat(startPause.getText()).isEqualTo("开始");

        Button shortBreak = robot.lookup("#shortBreakModeButton").queryButton();
        robot.interact(shortBreak::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(phase.getText()).isEqualTo("短休息");
        assertThat(clock.getText()).isEqualTo("05:00");
        assertThat(shortBreak.getStyleClass()).contains("active");

        Button longBreak = robot.lookup("#longBreakModeButton").queryButton();
        robot.interact(longBreak::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(phase.getText()).isEqualTo("长休息");
        assertThat(clock.getText()).isEqualTo("15:00");

        Button focus = robot.lookup("#focusModeButton").queryButton();
        robot.interact(focus::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(phase.getText()).isEqualTo("专注");
        assertThat(clock.getText()).isEqualTo("25:00");
        assertThat(focus.getStyleClass()).contains("active");
        assertThat(robot.lookup("#subjectBox").queryAs(ComboBox.class).getValue()).isEqualTo("数学");
        assertThat(robot.lookup("#taskField").queryAs(TextField.class).getPromptText())
                .isNullOrEmpty();
        saveNodeSnapshot(robot.lookup("#root").query(), "phase3-pomodoro.png");
    }

    @Test
    void parentStaysOperableAndCanOpenAnotherChildWindow(FxRobot robot) throws Exception {
        openAddDialog(robot);
        List<Stage> firstDialogs = showingChildStages("添加错题");
        assertThat(firstDialogs).hasSize(1);
        Stage firstDialog = firstDialogs.getFirst();
        @SuppressWarnings("unchecked")
        TextArea firstSummary = (TextArea) firstDialog.getScene().lookup("#summaryArea");
        robot.interact(() -> firstSummary.setText("first dialog text"));
        WaitForAsyncUtils.waitForFxEvents();

        Button todayButton = robot.lookup("#navTodayButton").queryButton();
        robot.interact(todayButton::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#dateLabel").queryAs(Label.class).getText())
                .contains(String.valueOf(LocalDate.now().getYear()));
        assertThat(showingChildStages("添加错题")).hasSize(1);

        Button bankButton = robot.lookup("#navQuestionBankButton").queryButton();
        robot.interact(bankButton::fire);
        WaitForAsyncUtils.waitForFxEvents();
        Button addAgain = robot.lookup("#addQuestionButton").queryButton();
        Platform.runLater(addAgain::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> showingChildStages("添加错题").size() == 2);
        assertChildWindowsAreIndependent(robot);

        assertThat(firstSummary.getText()).isEqualTo("first dialog text");
        Stage secondDialog = showingChildStages("添加错题").stream()
                .filter(stage -> stage != firstDialog).findFirst().orElseThrow();
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> secondDialog.getScene() != null
                        && secondDialog.getScene().lookup("#summaryArea") != null);
        @SuppressWarnings("unchecked")
        TextArea secondSummary = (TextArea) secondDialog.getScene().lookup("#summaryArea");
        assertThat(secondSummary.getText()).isEmpty();
        robot.interact(() -> secondSummary.setText("second dialog text"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(firstSummary.getText()).isEqualTo("first dialog text");

        Button firstCancel = (Button) firstDialog.getScene().lookup("#cancelButton");
        robot.interact(firstCancel::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> showingChildStages("添加错题").size() == 1);
        Button secondCancel = (Button) secondDialog.getScene().lookup("#cancelButton");
        robot.interact(secondCancel::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> showingChildStages("添加错题").isEmpty());
        assertThat(robot.lookup(".app-shell").query().isDisabled()).isFalse();
        assertThat(questionList(robot).getItems()).isEmpty();
    }

    @Test
    void dueQuestionCanBeRevealedReviewedAndLeavesTodayQueue(FxRobot robot) throws Exception {
        openAddDialog(robot);
        fillMathQuestion(robot, 0, "极限", "Review flow question", "审题不清", "",
                MasteryLevel.STILL_WRONG);
        saveDialog(robot);
        Question q = onlyRow(robot);
        executeSql("UPDATE questions SET next_review_at = '" + LocalDate.now()
                + "', answer_text = '参考答案：先换元再求导' WHERE id = " + q.id());

        Button todayButton = robot.lookup("#navTodayButton").queryButton();
        robot.interact(todayButton::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#dueCountLabel").queryAs(Label.class).getText()).isEqualTo("1");
        assertThat(robot.lookup("#reviewedCountLabel").queryAs(Label.class).getText()).isEqualTo("0");
        assertThat(robot.lookup("#todayHintLabel").queryAll()).isEmpty();
        assertThat(robot.lookup("#startReviewButton").queryButton().isDisabled()).isFalse();
        saveNodeSnapshot(robot.lookup("#root").query(), "phase2-today-due.png");

        Button startReview = robot.lookup("#startReviewButton").queryButton();
        robot.interact(startReview::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#progressLabel").queryAs(Label.class).getText())
                .isEqualTo("第 1 / 1 题");
        assertThat(robot.lookup("#summaryLabel").queryAs(Label.class).getText())
                .isEqualTo("Review flow question");
        assertThat(robot.lookup("#subjectBadge").queryAs(Label.class).getText()).isEqualTo("数学");
        assertThat(robot.lookup("#answerContent").query().isVisible()).isFalse();
        assertThat(robot.lookup("#revealAnswerButton").queryButton().getText()).isEqualTo("显示答案");
        assertThat(robot.lookup("#againButton").queryButton().getText()).isEqualTo("仍不会 · 1 天后");
        assertThat(robot.lookup("#barelyButton").queryButton().getText()).isEqualTo("勉强掌握 · 3 天后");
        assertThat(robot.lookup("#skilledButton").queryButton().getText()).isEqualTo("熟练 · 7 天后");
        assertThat(robot.lookup("#againButton").queryButton().isDisabled()).isTrue();
        assertThat(robot.lookup("#skilledButton").queryButton().isDisabled()).isTrue();

        Button reveal = robot.lookup("#revealAnswerButton").queryButton();
        robot.interact(reveal::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#answerContent").query().isVisible()).isTrue();
        assertThat(robot.lookup("#answerTextLabel").queryAs(Label.class).getText())
                .isEqualTo("参考答案：先换元再求导");
        assertThat(robot.lookup("#revealAnswerButton").queryButton().getText()).isEqualTo("隐藏答案");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase2-review-question.png");

        ToggleButton wrongToggle = robot.lookup("#wrongToggle").queryAs(ToggleButton.class);
        robot.interact(() -> wrongToggle.setSelected(true));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#skilledButton").queryButton().isDisabled()).isFalse();
        saveNodeSnapshot(robot.lookup("#root").query(), "phase5-review-correctness.png");

        Button skilled = robot.lookup("#skilledButton").queryButton();
        robot.interact(skilled::fire);
        WaitForAsyncUtils.waitForFxEvents();

        assertThat(robot.lookup("#finishedPane").query().isVisible()).isTrue();
        assertThat(robot.lookup("#finishedTitle").queryAs(Label.class).getText())
                .isEqualTo("今天的复习完成了");
        assertThat(robot.lookup("#finishedText").queryAs(Label.class).getText())
                .isEqualTo("本次已复习 1 道错题");
        assertThat(robot.lookup("#progressLabel").queryAs(Label.class).getText()).isEmpty();
        String nextDate = LocalDate.now().plusDays(7).toString();
        assertThat(scalar("SELECT COUNT(*) FROM questions WHERE id=" + q.id()
                + " AND mastery_level='熟练' AND proficiency_step=1 AND next_review_at='" + nextDate + "'"))
                .isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM review_logs WHERE question_id=" + q.id()
                + " AND result='熟练' AND interval_days=7 AND next_review_at='" + nextDate + "'"))
                .isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM review_logs WHERE question_id=" + q.id()
                + " AND is_correct=0")).isEqualTo(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase2-review-finished.png");

        Button back = robot.lookup("#backButton").queryButton();
        robot.interact(back::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#dueCountLabel").queryAs(Label.class).getText()).isEqualTo("0");
        assertThat(robot.lookup("#reviewedCountLabel").queryAs(Label.class).getText()).isEqualTo("1");
        assertThat(robot.lookup("#todayHintLabel").queryAll()).isEmpty();
        assertThat(robot.lookup("#startReviewButton").queryButton().isDisabled()).isTrue();
        saveNodeSnapshot(robot.lookup("#root").query(), "phase2-today-done.png");

        robot.interact(() -> robot.lookup("#reviewedCard").query().getOnMouseClicked().handle(null));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#listTitleLabel").queryAs(Label.class).getText())
                .isEqualTo("已复习错题");
        assertThat(robot.lookup("#dueList").query().isVisible()).isFalse();
        assertThat(robot.lookup("#reviewedList").query().isVisible()).isTrue();
        assertThat(robot.lookup("#reviewedList").queryListView().getItems()).hasSize(1);
        assertThat(robot.lookup("#reviewedList .history-entry-title").queryAllAs(Label.class))
                .extracting(Label::getText).contains("Review flow question");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase2-today-reviewed.png");
        robot.interact(() -> robot.lookup("#dueCard").query().getOnMouseClicked().handle(null));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#listTitleLabel").queryAs(Label.class).getText())
                .isEqualTo("待复习错题");
        assertThat(robot.lookup("#dueList").query().isVisible()).isTrue();

        Button history = robot.lookup("#historyButton").queryButton();
        robot.interact(history::fire);
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup("#historyRoot").queryAll().isEmpty());
        assertThat(showingChildStages("复习记录")).isEmpty();
        LocalDate today = LocalDate.now();
        assertThat(robot.lookup("#historyMonthLabel").queryAs(Label.class).getText())
                .isEqualTo(today.getYear() + "年" + today.getMonthValue() + "月");
        assertThat(textsIn(robot.lookup("#historyDay-" + today).query(), ".calendar-day-count"))
                .containsExactly("1题");
        assertThat(robot.lookup("#historyDetailTitle").queryAs(Label.class).getText())
                .contains("已复习 1 题");
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".history-entry-title").queryAllAs(Label.class).isEmpty());
        assertThat(robot.lookup(".history-entry-title").queryAllAs(Label.class))
                .extracting(Label::getText).contains("Review flow question");
        assertThat(robot.lookup("#historyList .correctness-badge").queryAllAs(Label.class))
                .extracting(Label::getText).containsExactly("答错");
        saveNodeSnapshot(robot.lookup("#historyRoot").query(), "phase2-review-history.png");
        saveNodeSnapshot(robot.lookup("#root").query(), "phase4-review-history-embedded.png");

        Node historyEntry = robot.lookup("#historyList .history-entry").query();
        Platform.runLater(() -> historyEntry.getOnMouseClicked().handle(null));
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".detail-window").queryAll().isEmpty());
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> !robot.lookup(".detail-summary").queryAll().isEmpty());
        assertChildWindowsAreIndependent(robot);
        assertThat(robot.lookup("#historyRoot").query().isDisabled()).isFalse();
        assertThat(robot.lookup(".detail-summary").queryAs(Label.class).getText())
                .isEqualTo("Review flow question");
        closeDetail(robot);
        assertThat(robot.lookup("#historyRoot").query().isDisabled()).isFalse();
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup(".detail-window").queryAll().isEmpty());
        Button todayNavAgain = robot.lookup("#navTodayButton").queryButton();
        robot.interact(todayNavAgain::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#historyRoot").queryAll()).isEmpty();
        Button reviewNav = robot.lookup("#navReviewButton").queryButton();
        robot.interact(reviewNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#historyRoot").queryAs(Node.class)).isNotNull();
        assertThat(robot.lookup("#historyMonthLabel").queryAs(Label.class).getText())
                .isEqualTo(today.getYear() + "年" + today.getMonthValue() + "月");
        assertThat(showingChildStages("复习记录")).isEmpty();
    }

    @Test
    void notebookSupportsSubjectTreeTypingHandwritingImagesAndSearch(FxRobot robot)
            throws Exception {
        Button notebookNav = robot.lookup("#navNotebookButton").queryButton();
        robot.interact(notebookNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        List<Button> groupButtons = robot.lookup(".notebook-group-toggle")
                .queryAllAs(Button.class).stream().toList();
        assertThat(groupButtons).hasSize(4);
        assertThat(groupButtons).extracting(Button::getText)
                .anyMatch(text -> text.contains("数学"))
                .anyMatch(text -> text.contains("408"))
                .anyMatch(text -> text.contains("英语"))
                .anyMatch(text -> text.contains("政治"));
        assertThat(robot.lookup(".notebook-item").queryAllAs(Button.class))
                .hasSize(3)
                .extracting(Button::getText)
                .anyMatch(text -> text.startsWith("高等数学"))
                .anyMatch(text -> text.startsWith("线性代数"))
                .anyMatch(text -> text.startsWith("概率论"));
        Button group408 = robot.lookup("#notebookGroup-1").queryButton();
        robot.interact(group408::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup(".notebook-item").queryAllAs(Button.class))
                .hasSize(7)
                .extracting(Button::getText)
                .anyMatch(text -> text.startsWith("数据结构"))
                .anyMatch(text -> text.startsWith("计算机组成原理"))
                .anyMatch(text -> text.startsWith("操作系统"))
                .anyMatch(text -> text.startsWith("计算机网络"));
        robot.interact(robot.lookup("#notebookGroup-1").queryButton()::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup(".notebook-item").queryAllAs(Button.class)).hasSize(3);

        Button addNote = robot.lookup("#addNotebookNoteButton").queryButton();
        robot.interact(addNote::fire);
        WaitForAsyncUtils.waitForFxEvents();
        @SuppressWarnings("unchecked")
        ComboBox<String> chapterBox = robot.lookup("#noteChapterBox").queryAs(ComboBox.class);
        assertThat(chapterBox.getItems()).hasSize(StudyConstants.MATH_CHAPTERS.size() + 1);
        assertThat(chapterBox.getItems()).containsAll(StudyConstants.MATH_CHAPTERS);
        setText(robot, "#noteTitleField", "高数笔记");
        Button addText = robot.lookup("#notebookAddTextButton").queryButton();
        robot.interact(addText::fire);
        WaitForAsyncUtils.waitForFxEvents();
        TextArea canvasText = robot.lookup(".canvas-text-area").queryAs(TextArea.class);
        robot.interact(() -> canvasText.setText("函数极限与连续"));
        WaitForAsyncUtils.waitForFxEvents();
        Node textBlockHandle = robot.lookup(".canvas-text-block .canvas-block-grip").query();
        Region textBlockNode = robot.lookup(".canvas-text-block").queryAs(Region.class);
        double textStartX = textBlockNode.getLayoutX();
        MouseEvent movePress = mock(MouseEvent.class);
        when(movePress.getButton()).thenReturn(MouseButton.PRIMARY);
        when(movePress.getSceneX()).thenReturn(200.0);
        when(movePress.getSceneY()).thenReturn(100.0);
        MouseEvent moveDrag = mock(MouseEvent.class);
        when(moveDrag.getSceneX()).thenReturn(250.0);
        when(moveDrag.getSceneY()).thenReturn(130.0);
        robot.interact(() -> {
            textBlockHandle.getOnMousePressed().handle(movePress);
            textBlockHandle.getOnMouseDragged().handle(moveDrag);
        });
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(textBlockNode.getLayoutX()).isGreaterThan(textStartX);
        double movedTextX = textBlockNode.getLayoutX();
        choose(robot, "#noteChapterBox", StudyConstants.MATH_CHAPTERS.getFirst());

        AtomicReference<String> originalClipboard =
                rememberClipboardAndSetImage(robot, testImage(640, 480));
        try {
            Button paste = robot.lookup("#notebookPasteImageButton").queryButton();
            robot.interact(paste::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup(".canvas-image").queryAllAs(ImageView.class))
                    .hasSize(1);
            Button removeImage = robot.lookup(".canvas-image-block .canvas-block-delete")
                    .queryButton();
            robot.interact(removeImage::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup(".canvas-image").queryAllAs(ImageView.class)).isEmpty();
            robot.interact(paste::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup(".canvas-image").queryAllAs(ImageView.class))
                    .hasSize(1);
        } finally {
            restoreClipboard(robot, originalClipboard);
        }

        ToggleButton penTool = robot.lookup("#notebookPenButton").queryAs(ToggleButton.class);
        robot.interact(penTool::fire);
        WaitForAsyncUtils.waitForFxEvents();
        Canvas inkCanvas = robot.lookup("#notebookInkCanvas").queryAs(Canvas.class);
        drawOnCanvas(robot, inkCanvas);
        Button save = robot.lookup("#saveNoteButton").queryButton();
        robot.interact(save::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(scalar("SELECT COUNT(*) FROM notebook_notes WHERE title='高数笔记'"))
                .isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM notebook_notes "
                + "WHERE length(ink_data) > 0")).isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM notebook_notes "
                + "WHERE length(canvas_data) > 0")).isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM notebook_note_images")).isEqualTo(1);
        assertThat(robot.lookup("#notebookNoteList").queryListView().getItems()).hasSize(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase10-notebook-canvas.png");

        setText(robot, "#notebookSearchField", "不存在的关键词");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#notebookNoteList").queryListView().getItems()).isEmpty();
        setText(robot, "#notebookSearchField", "极限");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#notebookNoteList").queryListView().getItems()).hasSize(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase10-notebook-search.png");

        Button today = robot.lookup("#navTodayButton").queryButton();
        robot.interact(today::fire);
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(notebookNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#noteTitleField").queryAs(TextField.class).getText())
                .isEqualTo("高数笔记");
        assertThat(robot.lookup(".canvas-text-area").queryAs(TextArea.class).getText())
                .isEqualTo("函数极限与连续");
        assertThat(robot.lookup(".canvas-image").queryAllAs(ImageView.class)).hasSize(1);
        Region reloadedText = robot.lookup(".canvas-text-block").queryAs(Region.class);
        assertThat(Math.abs(reloadedText.getLayoutX() - movedTextX)).isLessThan(1.0);
    }

    @Test
    void quickWriteSupportsScratchTextHandwritingImagesAndPersists(FxRobot robot)
            throws Exception {
        Button quickNav = robot.lookup("#navQuickWriteButton").queryButton();
        robot.interact(quickNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#quickNoteList").queryListView().getItems()).isEmpty();
        assertThat(robot.lookup("#quickEditorBox").query().isDisabled()).isTrue();
        Button add = robot.lookup("#addQuickNoteButton").queryButton();
        robot.interact(add::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(scalar("SELECT COUNT(*) FROM quick_notes")).isEqualTo(1);
        assertThat(robot.lookup("#quickEditorBox").query().isDisabled()).isFalse();
        assertThat(robot.lookup("#quickTitleField").queryAs(TextField.class).getText()).isEmpty();
        Button addText = robot.lookup("#quickAddTextButton").queryButton();
        robot.interact(addText::fire);
        WaitForAsyncUtils.waitForFxEvents();
        TextArea canvasText = robot.lookup(".canvas-text-area").queryAs(TextArea.class);
        robot.interact(() -> canvasText.setText("突然想到：极限的保号性"));
        WaitForAsyncUtils.waitForFxEvents();

        AtomicReference<String> originalClipboard =
                rememberClipboardAndSetImage(robot, testImage(640, 480));
        try {
            Button paste = robot.lookup("#quickPasteImageButton").queryButton();
            robot.interact(paste::fire);
            WaitForAsyncUtils.waitForFxEvents();
            assertThat(robot.lookup(".canvas-image").queryAllAs(ImageView.class))
                    .hasSize(1);
        } finally {
            restoreClipboard(robot, originalClipboard);
        }
        ToggleButton penTool = robot.lookup("#quickPenButton").queryAs(ToggleButton.class);
        robot.interact(penTool::fire);
        WaitForAsyncUtils.waitForFxEvents();
        drawOnCanvas(robot, robot.lookup("#quickInkCanvas").queryAs(Canvas.class));
        Button save = robot.lookup("#quickSaveButton").queryButton();
        robot.interact(save::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(scalar("SELECT COUNT(*) FROM quick_notes WHERE content='突然想到：极限的保号性' "
                + "AND title='' AND length(ink_data) > 0 AND length(canvas_data) > 0")).isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM quick_note_images")).isEqualTo(1);
        assertThat(robot.lookup("#quickNoteList").queryListView().getItems()).hasSize(1);
        saveNodeSnapshot(robot.lookup("#root").query(), "phase10-quick-write-canvas.png");

        setText(robot, "#quickSearchField", "保号性");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#quickNoteList").queryListView().getItems()).hasSize(1);
        assertThat(robot.lookup("#quickListCountLabel").queryAs(Label.class).getText())
                .isEqualTo("共 1 条");
        setText(robot, "#quickSearchField", "没有这个内容");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#quickNoteList").queryListView().getItems()).isEmpty();
        assertThat(robot.lookup("#quickListCountLabel").queryAs(Label.class).getText())
                .isEqualTo("共 0 条");
        setText(robot, "#quickSearchField", "");

        Button today = robot.lookup("#navTodayButton").queryButton();
        robot.interact(today::fire);
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(quickNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup(".canvas-text-area").queryAs(TextArea.class).getText())
                .isEqualTo("突然想到：极限的保号性");
        assertThat(robot.lookup(".canvas-image").queryAllAs(ImageView.class)).hasSize(1);
    }

    @Test
    void notebookWarnsBeforeSwitchingOrLeavingWithUnsavedChanges(FxRobot robot)
            throws Exception {
        Button notebookNav = robot.lookup("#navNotebookButton").queryButton();
        robot.interact(notebookNav::fire);
        WaitForAsyncUtils.waitForFxEvents();
        Button addNote = robot.lookup("#addNotebookNoteButton").queryButton();
        robot.interact(addNote::fire);
        WaitForAsyncUtils.waitForFxEvents();
        setText(robot, "#noteTitleField", "提醒测试");
        Button addText = robot.lookup("#notebookAddTextButton").queryButton();
        robot.interact(addText::fire);
        WaitForAsyncUtils.waitForFxEvents();
        setText(robot, ".canvas-text-area", "原内容");
        Button save = robot.lookup("#saveNoteButton").queryButton();
        robot.interact(save::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(scalar("SELECT COUNT(*) FROM notebook_notes WHERE title='提醒测试'"))
                .isEqualTo(1);
        setText(robot, "#noteTitleField", "修改但未保存");

        Button linear = robot.lookup(".notebook-item").queryAllAs(Button.class).stream()
                .filter(button -> button.getText().startsWith("线性代数"))
                .findFirst().orElseThrow();
        Platform.runLater(linear::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#unsavedCancelButton").queryAll().isEmpty());
        assertThat(robot.lookup(".confirm-title").queryAs(Label.class).getText())
                .contains("提醒测试").contains("未保存");
        Button cancel = robot.lookup("#unsavedCancelButton").queryButton();
        robot.interact(cancel::fire);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup("#unsavedCancelButton").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#noteTitleField").queryAs(TextField.class).getText())
                .isEqualTo("修改但未保存");
        assertThat(robot.lookup(".notebook-item.selected").queryAs(Button.class).getText())
                .startsWith("高等数学");

        Platform.runLater(linear::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#unsavedSaveButton").queryAll().isEmpty());
        Button saveAndSwitch = robot.lookup("#unsavedSaveButton").queryButton();
        robot.interact(saveAndSwitch::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#noteTitleField").queryAs(TextField.class).getText().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(scalar("SELECT COUNT(*) FROM notebook_notes "
                + "WHERE title='修改但未保存'")).isEqualTo(1);

        Button math = robot.lookup(".notebook-item").queryAllAs(Button.class).stream()
                .filter(button -> button.getText().startsWith("高等数学"))
                .findFirst().orElseThrow();
        robot.interact(math::fire);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#noteTitleField").queryAs(TextField.class).getText())
                .isEqualTo("修改但未保存");
        setText(robot, ".canvas-text-area", "离开前的修改");
        Button today = robot.lookup("#navTodayButton").queryButton();
        Platform.runLater(today::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#unsavedCancelButton").queryAll().isEmpty());
        Button cancelLeave = robot.lookup("#unsavedCancelButton").queryButton();
        robot.interact(cancelLeave::fire);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup("#unsavedCancelButton").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#notebookRoot").queryAll()).hasSize(1);
        assertThat(robot.lookup(".canvas-text-area").queryAs(TextArea.class).getText())
                .isEqualTo("离开前的修改");

        Platform.runLater(today::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#unsavedDiscardButton").queryAll().isEmpty());
        Button discard = robot.lookup("#unsavedDiscardButton").queryButton();
        robot.interact(discard::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#notebookRoot").queryAll().isEmpty());
        assertThat(robot.lookup("#todayRoot").queryAll()).hasSize(1);
    }

    private static void drawOnCanvas(FxRobot robot, Canvas canvas) {
        MouseEvent press = mock(MouseEvent.class);
        when(press.getButton()).thenReturn(MouseButton.PRIMARY);
        when(press.getX()).thenReturn(36.0);
        when(press.getY()).thenReturn(40.0);
        MouseEvent drag = mock(MouseEvent.class);
        when(drag.getButton()).thenReturn(MouseButton.PRIMARY);
        when(drag.getX()).thenReturn(170.0);
        when(drag.getY()).thenReturn(120.0);
        MouseEvent release = mock(MouseEvent.class);
        when(release.getButton()).thenReturn(MouseButton.PRIMARY);
        robot.interact(() -> {
            canvas.getOnMousePressed().handle(press);
            canvas.getOnMouseDragged().handle(drag);
            canvas.getOnMouseReleased().handle(release);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void openAddDialog(FxRobot robot) throws Exception {
        Button add = robot.lookup("#addQuestionButton").queryButton();
        Platform.runLater(add::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup("#subjectBox").queryAll().isEmpty());
        assertChildWindowsAreIndependent(robot);
    }

    private static void assertChildWindowsAreIndependent(FxRobot robot) {
        List<Stage> childStages = javafx.stage.Window.getWindows().stream()
                .filter(window -> window instanceof Stage)
                .map(window -> (Stage) window)
                .filter(Stage::isShowing)
                .filter(stage -> !"考研 11408 备考".equals(stage.getTitle()))
                .toList();
        assertThat(childStages).isNotEmpty();
        assertThat(childStages).allSatisfy(stage -> {
            assertThat(stage.getModality()).isEqualTo(Modality.NONE);
            assertThat(stage.isAlwaysOnTop()).isFalse();
            assertThat(stage.getOwner()).isNull();
        });
        assertThat(robot.lookup(".app-shell").query().isDisabled()).isFalse();
    }

    private static List<Stage> showingChildStages(String title) {
        return javafx.stage.Window.getWindows().stream()
                .filter(window -> window instanceof Stage)
                .map(window -> (Stage) window)
                .filter(Stage::isShowing)
                .filter(stage -> stage.getTitle() != null && stage.getTitle().equals(title))
                .toList();
    }

    private static void fillMathQuestion(FxRobot robot, int chapterIndex, String topic, String summary,
                                         String reason, String note, MasteryLevel level) {
        selectMathChapter(robot, chapterIndex);
        setText(robot, "#topicField", topic);
        setText(robot, "#summaryArea", summary);
        setText(robot, "#reasonArea", reason);
        setText(robot, "#noteArea", note);
        @SuppressWarnings({"unchecked", "rawtypes"})
        ComboBox<MasteryLevel> levelBox = (ComboBox) robot.lookup("#levelBox").queryComboBox();
        robot.interact(() -> levelBox.setValue(level));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void openSymbolMenu(FxRobot robot) throws Exception {
        MenuButton menu = robot.lookup("#symbolMenu").queryAs(MenuButton.class);
        robot.interact(menu::show);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".symbol-button").queryAllAs(Button.class).isEmpty());
    }

    private static void saveDialog(FxRobot robot) throws Exception {
        Button save = robot.lookup("#saveButton").queryButton();
        robot.interact(save::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#subjectBox").queryAll().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup(".app-shell").query().isDisabled()).isFalse();
    }

    private static void cancelDialog(FxRobot robot) throws Exception {
        Button cancel = robot.lookup("#cancelButton").queryButton();
        robot.interact(cancel::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> robot.lookup("#subjectBox").queryAll().isEmpty());
        assertThat(robot.lookup(".app-shell").query().isDisabled()).isFalse();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void selectMathChapter(FxRobot robot, int index) {
        ComboBox<String> chapterBox = (ComboBox) robot.lookup("#chapterBox").queryComboBox();
        robot.interact(() -> chapterBox.getSelectionModel().select(index));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void setText(FxRobot robot, String selector, String text) {
        Node node = robot.lookup(selector).query();
        if (!(node instanceof javafx.scene.control.TextInputControl input)) {
            throw new IllegalArgumentException("Not a text input: " + selector);
        }
        robot.interact(() -> input.setText(text));
        WaitForAsyncUtils.waitForFxEvents();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ListView<Question> questionList(FxRobot robot) {
        return (ListView) robot.lookup("#questionList").queryListView();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ListView<StudyPlan> planList(FxRobot robot) {
        return (ListView) robot.lookup("#planList").queryListView();
    }

    private static List<String> textsIn(Node root, String selector) {
        return root.lookupAll(selector).stream()
                .filter(Label.class::isInstance)
                .map(node -> ((Label) node).getText())
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static void choose(FxRobot robot, String selector, String value) {
        robot.interact(() -> ((ComboBox<String>) robot.lookup(selector)
                .queryAs(ComboBox.class)).setValue(value));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static Question onlyRow(FxRobot robot) {
        ListView<Question> list = questionList(robot);
        assertThat(list.getItems()).hasSize(1);
        return list.getItems().getFirst();
    }

    private static void selectFirstRow(FxRobot robot) {
        robot.interact(() -> questionList(robot).getSelectionModel().select(0));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void closeDetail(FxRobot robot) throws Exception {
        Parent header = robot.lookup(".detail-header").queryAs(Parent.class);
        Button close = header.lookupAll(".button").stream()
                .filter(node -> node instanceof Button)
                .map(node -> (Button) node)
                .filter(button -> "关闭".equals(button.getText()))
                .findFirst().orElseThrow();
        robot.interact(close::fire);
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup(".detail-window").queryAll().isEmpty());
    }

    private static void setExamDateViaDialog(FxRobot robot, LocalDate date) throws Exception {
        Button countdown = robot.lookup("#countdownButton").queryButton();
        Platform.runLater(countdown::fire);
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS,
                () -> !robot.lookup(".date-picker").queryAll().isEmpty());
        DatePicker picker = robot.lookup(".date-picker").queryAs(DatePicker.class);
        robot.interact(() -> picker.setValue(date));
        WaitForAsyncUtils.waitForFxEvents();
        DialogPane pane = robot.lookup(".dialog-pane").queryAs(DialogPane.class);
        Button save = pane.lookupAll(".button").stream()
                .filter(node -> node instanceof Button)
                .map(node -> (Button) node)
                .filter(button -> "保存".equals(button.getText()))
                .findFirst().orElseThrow();
        robot.interact(save::fire);
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitFor(2, TimeUnit.SECONDS,
                () -> robot.lookup(".dialog-pane").queryAll().isEmpty());
    }

    private static WritableImage testImage(int width, int height) {
        WritableImage image = new WritableImage(width, height);
        PixelWriter writer = image.getPixelWriter();
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                writer.setColor(x, y, Color.rgb(47 + (x % 80), 91, 200 + (y % 55)));
            }
        }
        return image;
    }

    private static AtomicReference<String> rememberClipboardAndSetImage(FxRobot robot, Image image) {
        AtomicReference<String> originalText = new AtomicReference<>();
        robot.interact(() -> {
            originalText.set(Clipboard.getSystemClipboard().getString());
            Clipboard.getSystemClipboard().setContent(Map.of(DataFormat.IMAGE, image));
        });
        return originalText;
    }

    private static void restoreClipboard(FxRobot robot, AtomicReference<String> originalText) {
        robot.interact(() -> {
            if (originalText.get() != null) {
                Clipboard.getSystemClipboard().setContent(
                        Map.of(DataFormat.PLAIN_TEXT, originalText.get()));
            } else {
                Clipboard.getSystemClipboard().clear();
            }
        });
    }

    private static int parsePercent(String text) {
        return Integer.parseInt(text.replace("%", "").trim());
    }

    private static void saveNodeSnapshot(Node node, String fileName) throws Exception {
        AtomicReference<WritableImage> imageRef = new AtomicReference<>();
        Platform.runLater(() -> imageRef.set(node.snapshot(null, null)));
        WaitForAsyncUtils.waitForFxEvents();
        Path screenshot = Path.of("build", "screenshots", fileName);
        Files.createDirectories(screenshot.getParent());
        ImageIO.write(SwingFXUtils.fromFXImage(imageRef.get(), null), "png", screenshot.toFile());
        assertThat(screenshot).exists();
    }

    private int scalar(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
             Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery(sql)) {
            row.next();
            return row.getInt(1);
        }
    }

    private void executeSql(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}
