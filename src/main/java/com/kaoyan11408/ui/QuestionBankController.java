package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.model.MasteryLevel;
import com.kaoyan11408.model.Question;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.viewmodel.QuestionBankViewModel;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 错题本列表页：卡片式展示、筛选搜索；添加/编辑在独立弹窗中完成。 */
public final class QuestionBankController {
    private final QuestionBankViewModel viewModel;
    private final QuestionService questionService;

    @FXML
    private BorderPane root;
    @FXML
    private Label questionCountLabel;
    @FXML
    private ComboBox<String> subjectFilterBox;
    @FXML
    private ComboBox<String> subsubjectFilterBox;
    @FXML
    private ComboBox<String> masteryFilterBox;
    @FXML
    private TextField searchField;
    @FXML
    private Button viewButton;
    @FXML
    private Button editButton;
    @FXML
    private Button deleteButton;
    @FXML
    private Button addQuestionButton;
    @FXML
    private ListView<Question> questionList;
    @FXML
    private ToggleButton batchModeButton;
    @FXML
    private HBox batchBar;
    @FXML
    private CheckBox selectAllBox;
    @FXML
    private Label selectedCountLabel;
    @FXML
    private MenuButton batchMasteryButton;

    private final Set<Long> checkedIds = new LinkedHashSet<>();
    private boolean batchMode;
    private boolean updatingSelection;

    public QuestionBankController(QuestionBankViewModel viewModel, QuestionService questionService) {
        this.viewModel = viewModel;
        this.questionService = questionService;
    }

    @FXML
    private void initialize() {
        bindFilters();
        bindList();
        viewModel.imagePreviews().addListener(
                (MapChangeListener<Long, byte[]>) change -> questionList.refresh());
        viewModel.questions().addListener((ListChangeListener<Question>) change -> {
            pruneCheckedIds();
            updateBatchUi();
        });
        selectAllBox.setOnAction(event -> handleSelectAll());
        questionList.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldValue, newValue) -> updateBatchUi());
        batchModeButton.getStyleClass().add("batch-mode-button");
    }

    private void bindFilters() {
        List<String> subjects = new ArrayList<>();
        subjects.add(StudyConstants.ALL);
        subjects.addAll(StudyConstants.SUBJECTS);
        subjectFilterBox.setItems(FXCollections.observableArrayList(subjects));
        subjectFilterBox.valueProperty().bindBidirectional(viewModel.subjectFilterProperty());

        List<String> subsubjects = new ArrayList<>();
        subsubjects.add(StudyConstants.ALL);
        subsubjects.addAll(StudyConstants.CS408_SUBSUBJECTS);
        subsubjectFilterBox.setItems(FXCollections.observableArrayList(subsubjects));
        subsubjectFilterBox.valueProperty().bindBidirectional(viewModel.subsubjectFilterProperty());
        subsubjectFilterBox.disableProperty().bind(
                viewModel.subjectFilterProperty().isNotEqualTo(StudyConstants.ALL)
                        .and(viewModel.subjectFilterProperty().isNotEqualTo(StudyConstants.CS408)));

        List<String> mastery = new ArrayList<>();
        mastery.add(StudyConstants.ALL);
        for (MasteryLevel level : MasteryLevel.values()) {
            mastery.add(level.label());
        }
        masteryFilterBox.setItems(FXCollections.observableArrayList(mastery));
        masteryFilterBox.valueProperty().bindBidirectional(viewModel.masteryFilterProperty());
        searchField.textProperty().bindBidirectional(viewModel.searchTextProperty());
    }

    private void bindList() {
        questionList.setItems(viewModel.questions());
        Label placeholder = new Label("暂无错题");
        placeholder.getStyleClass().add("list-placeholder");
        questionList.setPlaceholder(placeholder);
        questionList.setCellFactory(list -> new QuestionCardCell());
        questionCountLabel.textProperty().bind(Bindings.createStringBinding(
                () -> "共 " + viewModel.questions().size() + " 道错题", viewModel.questions()));
        updateBatchUi();
    }

    private void pruneCheckedIds() {
        Set<Long> visibleIds = new LinkedHashSet<>();
        for (Question question : viewModel.questions()) {
            visibleIds.add(question.id());
        }
        checkedIds.retainAll(visibleIds);
    }

    private void handleSelectAll() {
        if (updatingSelection) {
            return;
        }
        boolean selectAll = checkedIds.size() < viewModel.questions().size();
        if (selectAll) {
            for (Question question : viewModel.questions()) {
                checkedIds.add(question.id());
            }
        } else {
            checkedIds.clear();
        }
        questionList.refresh();
        updateBatchUi();
    }

    private void toggleChecked(Question question, boolean selected) {
        if (selected) {
            checkedIds.add(question.id());
        } else {
            checkedIds.remove(question.id());
        }
        updateBatchUi();
    }

    private void updateBatchUi() {
        int selected = checkedIds.size();
        int total = viewModel.questions().size();
        selectedCountLabel.setText("已选 " + selected + " 题");
        batchMasteryButton.setDisable(selected == 0);
        boolean noSingleSelection = questionList.getSelectionModel().getSelectedItem() == null;
        viewButton.setDisable(batchMode || noSingleSelection);
        editButton.setDisable(batchMode || noSingleSelection);
        deleteButton.setDisable(batchMode ? selected == 0 : noSingleSelection);
        updatingSelection = true;
        selectAllBox.setDisable(total == 0);
        selectAllBox.setIndeterminate(selected > 0 && selected < total);
        selectAllBox.setSelected(total > 0 && selected == total);
        updatingSelection = false;
    }

    @FXML
    private void handleToggleBatchMode() {
        setBatchMode(batchModeButton.isSelected());
    }

    private void setBatchMode(boolean active) {
        batchMode = active;
        batchModeButton.setSelected(active);
        batchModeButton.setText(active ? "退出批量" : "批量操作");
        batchBar.setVisible(active);
        batchBar.setManaged(active);
        checkedIds.clear();
        questionList.getSelectionModel().clearSelection();
        questionList.refresh();
        updateBatchUi();
    }

    private WindowRef windowRef() {
        return new WindowRef(root.getScene() == null ? null : root.getScene().getWindow(),
                root.getScene() == null ? List.of() : List.copyOf(root.getScene().getStylesheets()));
    }

    private record WindowRef(javafx.stage.Window owner, List<String> stylesheets) {
    }

    @FXML
    private void handleAdd() {
        WindowRef ref = windowRef();
        QuestionEditorDialog.showAdd(ref.owner(), questionService, viewModel.appState(),
                ref.stylesheets());
    }

    @FXML
    private void handleEditSelected() {
        Question selected = questionList.getSelectionModel().getSelectedItem();
        if (selected != null) {
            WindowRef ref = windowRef();
            QuestionEditorDialog.showEdit(ref.owner(), questionService, viewModel.appState(),
                    selected, ref.stylesheets());
        }
    }

    @FXML
    private void handleViewSelected() {
        Question selected = questionList.getSelectionModel().getSelectedItem();
        if (selected != null) {
            openDetail(selected);
        }
    }

    @FXML
    private void handleDeleteSelected() {
        List<Long> ids;
        if (batchMode) {
            if (checkedIds.isEmpty()) {
                return;
            }
            ids = List.copyOf(checkedIds);
        } else {
            Question selected = questionList.getSelectionModel().getSelectedItem();
            if (selected == null) {
                return;
            }
            ids = List.of(selected.id());
        }
        if (!confirmDelete(ids.size())) {
            return;
        }
        try {
            int deleted = questionService.deleteQuestions(ids);
            if (deleted == 0) {
                showErrorAlert("没有可删除的错题");
                return;
            }
            questionList.getSelectionModel().clearSelection();
            if (batchMode) {
                setBatchMode(false);
            }
            viewModel.appState().markDataChanged();
        } catch (DataAccessException e) {
            showErrorAlert(e.getMessage());
        }
    }

    private boolean confirmDelete(int count) {
        WindowRef ref = windowRef();
        return ConfirmDialog.confirmDestructive(
                ref.owner(), ref.stylesheets(), "删除错题",
                count == 1 ? "删除这道错题？" : "删除选中的 " + count + " 道错题？",
                "题目、图片、答案和复习记录会一并删除，且无法恢复。"
        );
    }

    @FXML
    private void handleBatchStillWrong() {
        handleBatchMastery(MasteryLevel.STILL_WRONG);
    }

    @FXML
    private void handleBatchBarely() {
        handleBatchMastery(MasteryLevel.BARELY);
    }

    @FXML
    private void handleBatchSkilled() {
        handleBatchMastery(MasteryLevel.SKILLED);
    }

    private void handleBatchMastery(MasteryLevel level) {
        if (checkedIds.isEmpty()) {
            return;
        }
        try {
            int changed = questionService.setMasteryFor(List.copyOf(checkedIds), level);
            if (changed == 0) {
                showErrorAlert("没有可更新的错题");
                return;
            }
            setBatchMode(false);
            viewModel.appState().markDataChanged();
        } catch (DataAccessException e) {
            showErrorAlert(e.getMessage());
        }
    }

    private void openDetail(Question question) {
        try {
            WindowRef ref = windowRef();
            QuestionDetailDialog.show(ref.owner(), questionService, question, ref.stylesheets());
        } catch (DataAccessException e) {
            showErrorAlert(e.getMessage());
        }
    }

    private void showErrorAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("操作失败");
        alert.setHeaderText(null);
        alert.setContentText(message == null || message.isBlank() ? "发生未知错误" : message);
        WindowRef ref = windowRef();
        if (ref.owner() != null) {
            alert.getDialogPane().getStylesheets().addAll(root.getScene().getStylesheets());
        }
        ChildWindowSupport.showAndWait(alert);
    }

    private final class QuestionCardCell extends ListCell<Question> {
        private final HBox card = new HBox(14);
        private final StackPane thumbnailBox = new StackPane();
        private final ImageView thumbnail = new ImageView();
        private final Label title = new Label();
        private final Label meta = new Label();
        private final Label subjectBadge = new Label();
        private final Label masteryBadge = new Label();
        private final Label arrow = new Label("›");
        private final CheckBox checkedBox = new CheckBox();
        private final Tooltip titleTooltip = new Tooltip();

        private QuestionCardCell() {
            card.getStyleClass().add("question-card");
            card.setAlignment(Pos.CENTER_LEFT);
            thumbnail.setFitWidth(92.0);
            thumbnail.setFitHeight(62.0);
            thumbnail.setPreserveRatio(true);
            thumbnail.setSmooth(true);
            thumbnail.getStyleClass().add("question-card-thumb");
            thumbnail.setCursor(javafx.scene.Cursor.HAND);
            Tooltip.install(thumbnail, new Tooltip("点击查看图片"));
            thumbnail.setOnMouseClicked(event -> {
                Question item = getItem();
                if (item != null) {
                    openDetail(item);
                    event.consume();
                }
            });
            thumbnailBox.getStyleClass().add("question-card-thumb-box");
            thumbnailBox.getChildren().add(thumbnail);
            thumbnailBox.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

            title.getStyleClass().add("question-card-title");
            title.setMaxWidth(Double.MAX_VALUE);
            title.setTextOverrun(OverrunStyle.ELLIPSIS);
            title.setTooltip(titleTooltip);
            meta.getStyleClass().add("question-card-meta");
            meta.setTextOverrun(OverrunStyle.ELLIPSIS);
            meta.setMaxWidth(Double.MAX_VALUE);
            subjectBadge.getStyleClass().addAll("badge", "subject-badge");
            masteryBadge.getStyleClass().add("badge");
            arrow.getStyleClass().add("question-card-arrow");
            checkedBox.getStyleClass().add("batch-check");
            checkedBox.setFocusTraversable(false);
            checkedBox.setOnAction(event -> {
                Question item = getItem();
                if (item != null) {
                    toggleChecked(item, checkedBox.isSelected());
                }
            });
            checkedBox.setOnMouseClicked(MouseEvent::consume);

            HBox titleRow = new HBox(12.0, thumbnailBox, title);
            titleRow.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(title, Priority.ALWAYS);
            HBox bottomRow = new HBox(10.0, meta, subjectBadge, masteryBadge);
            bottomRow.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(meta, Priority.ALWAYS);
            VBox content = new VBox(9.0, titleRow, bottomRow);
            HBox.setHgrow(content, Priority.ALWAYS);
            content.setMaxWidth(Double.MAX_VALUE);
            card.getChildren().addAll(checkedBox, content, arrow);
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setMaxWidth(Double.MAX_VALUE);

            setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !isEmpty() && getItem() != null) {
                    openDetail(getItem());
                }
            });
        }

        @Override
        protected void updateItem(Question item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            checkedBox.setVisible(batchMode);
            checkedBox.setManaged(batchMode);
            checkedBox.setSelected(batchMode && checkedIds.contains(item.id()));
            String summaryText = item.questionSummary() == null ? "" : item.questionSummary();
            title.setText(summaryText);
            titleTooltip.setText(summaryText);
            List<String> metaParts = new ArrayList<>();
            if (item.chapter() != null && !item.chapter().isBlank()) {
                metaParts.add(item.chapter());
            }
            if (item.topic() != null && !item.topic().isBlank()) {
                metaParts.add(item.topic());
            }
            metaParts.add("下次复习 " + item.nextReviewAt());
            meta.setText(String.join("  ·  ", metaParts));
            subjectBadge.setText(item.subjectLabel());
            masteryBadge.setText(item.masteryLevel().label());
            masteryBadge.getStyleClass().removeAll("mastery-again", "mastery-shaky", "mastery-skilled");
            masteryBadge.getStyleClass().add(switch (item.masteryLevel()) {
                case STILL_WRONG -> "mastery-again";
                case BARELY -> "mastery-shaky";
                case SKILLED -> "mastery-skilled";
            });
            byte[] preview = viewModel.imagePreviews().get(item.id());
            if (preview != null && preview.length > 0) {
                thumbnail.setImage(new Image(new ByteArrayInputStream(preview)));
                thumbnailBox.setVisible(true);
                thumbnailBox.setManaged(true);
            } else {
                thumbnail.setImage(null);
                thumbnailBox.setVisible(false);
                thumbnailBox.setManaged(false);
            }
            setGraphic(card);
        }
    }
}
