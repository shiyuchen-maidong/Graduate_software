package com.kaoyan11408.ui;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.service.PomodoroEngine;
import com.kaoyan11408.service.StudyConstants;
import com.kaoyan11408.service.StudyLogService;
import com.kaoyan11408.service.ValidationException;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.util.Duration;


/** 番茄钟：25 分钟专注 / 5 分钟短休息 / 每 4 次专注后 15 分钟长休息。 */
public final class PomodoroController {
    private final StudyLogService studyLogService;
    private final PomodoroEngine engine = new PomodoroEngine();
    private Timeline timeline;

    @FXML
    private BorderPane pomodoroRoot;
    @FXML
    private Label todayFocusLabel;
    @FXML
    private Button focusModeButton;
    @FXML
    private Button shortBreakModeButton;
    @FXML
    private Button longBreakModeButton;
    @FXML
    private Label phaseLabel;
    @FXML
    private Label timeLabel;
    @FXML
    private Label completedLabel;
    @FXML
    private Button startPauseButton;
    @FXML
    private Button resetButton;
    @FXML
    private ComboBox<String> subjectBox;
    @FXML
    private TextField taskField;
    @FXML
    private Label statusLabel;

    public PomodoroController(StudyLogService studyLogService) {
        this.studyLogService = studyLogService;
    }

    @FXML
    private void initialize() {
        subjectBox.setItems(FXCollections.observableArrayList(StudyConstants.SUBJECTS));
        subjectBox.setValue(StudyConstants.SUBJECTS.getFirst());
        timeline = new Timeline(new KeyFrame(Duration.seconds(1), event -> tick()));
        timeline.setCycleCount(Animation.INDEFINITE);
        updateUi();
        refreshTodayStats();
    }

    public void refreshTodayStats() {
        todayFocusLabel.setText("今日专注 " + studyLogService.focusMinutesToday()
                + " 分钟 · " + studyLogService.focusSessionsToday() + " 个番茄");
    }

    @FXML
    private void handleFocusMode() {
        selectMode(PomodoroEngine.Phase.FOCUS);
    }

    @FXML
    private void handleShortBreakMode() {
        selectMode(PomodoroEngine.Phase.SHORT_BREAK);
    }

    @FXML
    private void handleLongBreakMode() {
        selectMode(PomodoroEngine.Phase.LONG_BREAK);
    }

    private void selectMode(PomodoroEngine.Phase phase) {
        timeline.stop();
        engine.selectPhase(phase);
        clearStatus();
        updateUi();
    }

    @FXML
    private void handleStartPause() {
        if (engine.running()) {
            engine.pause();
            timeline.pause();
        } else {
            clearStatus();
            engine.start();
            timeline.play();
        }
        updateUi();
    }

    @FXML
    private void handleReset() {
        timeline.stop();
        engine.reset();
        clearStatus();
        updateUi();
    }

    private void tick() {
        boolean focusDone = engine.tick();
        if (focusDone) {
            recordFocus();
        }
        if (!engine.running()) {
            timeline.stop();
        }
        updateUi();
    }

    private void recordFocus() {
        int minutes = engine.focusMinutes();
        try {
            studyLogService.recordFocus(subjectBox.getValue(), minutes, taskField.getText());
            statusLabel.setText("专注完成，已记录 " + minutes + " 分钟");
            statusLabel.getStyleClass().removeAll("status-error", "status-ok");
            statusLabel.getStyleClass().add("status-ok");
            refreshTodayStats();
        } catch (ValidationException | DataAccessException e) {
            statusLabel.setText(e.getMessage());
            statusLabel.getStyleClass().removeAll("status-error", "status-ok");
            statusLabel.getStyleClass().add("status-error");
        }
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.getStyleClass().removeAll("status-error", "status-ok");
    }

    private void updateUi() {
        PomodoroEngine.Phase phase = engine.phase();
        phaseLabel.setText(switch (phase) {
            case FOCUS -> "专注";
            case SHORT_BREAK -> "短休息";
            case LONG_BREAK -> "长休息";
        });
        int remaining = engine.remainingSeconds();
        timeLabel.setText(String.format("%02d:%02d", remaining / 60, remaining % 60));
        completedLabel.setText("本次已完成 " + engine.completedFocusSessions() + " 个专注");
        boolean atStart = remaining == engine.durationSeconds(phase);
        startPauseButton.setText(engine.running() ? "暂停" : atStart ? "开始" : "继续");
        focusModeButton.getStyleClass().remove("active");
        shortBreakModeButton.getStyleClass().remove("active");
        longBreakModeButton.getStyleClass().remove("active");
        (switch (phase) {
            case FOCUS -> focusModeButton;
            case SHORT_BREAK -> shortBreakModeButton;
            case LONG_BREAK -> longBreakModeButton;
        }).getStyleClass().add("active");
    }
}
