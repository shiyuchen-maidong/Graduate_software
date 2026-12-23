package com.kaoyan11408.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PomodoroEngineTest {
    @Test
    void startPauseResetAndManualPhaseWork() {
        PomodoroEngine engine = new PomodoroEngine();
        assertThat(engine.phase()).isEqualTo(PomodoroEngine.Phase.FOCUS);
        assertThat(engine.remainingSeconds()).isEqualTo(25 * 60);
        assertThat(engine.running()).isFalse();

        engine.start();
        assertThat(engine.tick()).isFalse();
        assertThat(engine.remainingSeconds()).isEqualTo(25 * 60 - 1);
        engine.pause();
        engine.tick();
        assertThat(engine.remainingSeconds()).isEqualTo(25 * 60 - 1);
        engine.reset();
        assertThat(engine.remainingSeconds()).isEqualTo(25 * 60);
        assertThat(engine.running()).isFalse();

        engine.selectPhase(PomodoroEngine.Phase.LONG_BREAK);
        assertThat(engine.remainingSeconds()).isEqualTo(15 * 60);
        engine.selectPhase(PomodoroEngine.Phase.SHORT_BREAK);
        assertThat(engine.remainingSeconds()).isEqualTo(5 * 60);
    }

    @Test
    void fourFocusSessionsLeadToLongBreakThenBackToFocus() {
        PomodoroEngine engine = new PomodoroEngine(2, 1, 3);
        for (int i = 1; i <= 3; i++) {
            engine.start();
            assertThat(engine.tick()).isFalse();
            assertThat(engine.tick()).isTrue();
            assertThat(engine.completedFocusSessions()).isEqualTo(i);
            assertThat(engine.phase()).isEqualTo(PomodoroEngine.Phase.SHORT_BREAK);
            engine.start();
            engine.tick();
            assertThat(engine.phase()).isEqualTo(PomodoroEngine.Phase.FOCUS);
            assertThat(engine.remainingSeconds()).isEqualTo(2);
        }

        engine.start();
        engine.tick();
        assertThat(engine.tick()).isTrue();
        assertThat(engine.completedFocusSessions()).isEqualTo(4);
        assertThat(engine.phase()).isEqualTo(PomodoroEngine.Phase.LONG_BREAK);
        assertThat(engine.remainingSeconds()).isEqualTo(3);
        assertThat(engine.running()).isFalse();
        engine.start();
        assertThat(engine.tick()).isFalse();
        assertThat(engine.tick()).isFalse();
        assertThat(engine.tick()).isFalse();
        assertThat(engine.phase()).isEqualTo(PomodoroEngine.Phase.FOCUS);
        assertThat(engine.remainingSeconds()).isEqualTo(2);
    }
}
