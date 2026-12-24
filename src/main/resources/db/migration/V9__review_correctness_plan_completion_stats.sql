ALTER TABLE review_logs ADD COLUMN is_correct INTEGER CHECK (is_correct IN (0, 1));

ALTER TABLE study_plans
    ADD COLUMN completed INTEGER NOT NULL DEFAULT 0 CHECK (completed IN (0, 1));

CREATE TABLE daily_question_stats (
    stat_date TEXT NOT NULL,
    subject TEXT NOT NULL CHECK (subject IN ('数学','408','英语','政治')),
    total_questions INTEGER NOT NULL CHECK (total_questions >= 0),
    due_questions INTEGER NOT NULL CHECK (due_questions >= 0),
    PRIMARY KEY (stat_date, subject)
);
