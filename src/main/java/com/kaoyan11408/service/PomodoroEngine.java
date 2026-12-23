package com.kaoyan11408.service;

import java.util.Objects;

/** 纯计时状态机：专注 25 分钟、短休息 5 分钟、每 4 次专注后长休息 15 分钟。 */
public final class PomodoroEngine {
    public enum Phase {
        FOCUS, SHORT_BREAK, LONG_BREAK
    }

    public static final int DEFAULT_FOCUS_SECONDS = 25 * 60;
    public static final int DEFAULT_SHORT_BREAK_SECONDS = 5 * 60;
    public static final int DEFAULT_LONG_BREAK_SECONDS = 15 * 60;

    private final int focusSeconds;
    private final int shortBreakSeconds;
    private final int longBreakSeconds;
    private Phase phase = Phase.FOCUS;
    private int remainingSeconds;
    private int completedFocusSessions;
    private boolean running;

    public PomodoroEngine() {
        this(DEFAULT_FOCUS_SECONDS, DEFAULT_SHORT_BREAK_SECONDS, DEFAULT_LONG_BREAK_SECONDS);
    }

    public PomodoroEngine(int focusSeconds, int shortBreakSeconds, int longBreakSeconds) {
        if (focusSeconds <= 0 || shortBreakSeconds <= 0 || longBreakSeconds <= 0) {
            throw new IllegalArgumentException("计时时长必须为正数");
        }
        this.focusSeconds = focusSeconds;
        this.shortBreakSeconds = shortBreakSeconds;
        this.longBreakSeconds = longBreakSeconds;
        this.remainingSeconds = focusSeconds;
    }

    public void start() {
        running = true;
    }

    public void pause() {
        running = false;
    }

    public void reset() {
        running = false;
        remainingSeconds = durationSeconds(phase);
    }

    public void selectPhase(Phase newPhase) {
        phase = Objects.requireNonNull(newPhase);
        running = false;
        remainingSeconds = durationSeconds(phase);
    }

    /** 前进一秒；返回 true 表示刚完成了一次专注。 */
    public boolean tick() {
        if (!running) {
            return false;
        }
        if (remainingSeconds > 0) {
            remainingSeconds--;
        }
        if (remainingSeconds > 0) {
            return false;
        }
        running = false;
        boolean focusCompleted = phase == Phase.FOCUS;
        if (focusCompleted) {
            completedFocusSessions++;
            phase = completedFocusSessions % 4 == 0 ? Phase.LONG_BREAK : Phase.SHORT_BREAK;
        } else {
            phase = Phase.FOCUS;
        }
        remainingSeconds = durationSeconds(phase);
        return focusCompleted;
    }

    public Phase phase() {
        return phase;
    }

    public int remainingSeconds() {
        return remainingSeconds;
    }

    public boolean running() {
        return running;
    }

    public int completedFocusSessions() {
        return completedFocusSessions;
    }

    public int focusMinutes() {
        return Math.max(1, focusSeconds / 60);
    }

    public int durationSeconds(Phase target) {
        return switch (target) {
            case FOCUS -> focusSeconds;
            case SHORT_BREAK -> shortBreakSeconds;
            case LONG_BREAK -> longBreakSeconds;
        };
    }
}
