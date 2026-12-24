ALTER TABLE study_logs
    ADD COLUMN source TEXT NOT NULL DEFAULT 'pomodoro'
    CHECK (source IN ('pomodoro', 'manual'));
