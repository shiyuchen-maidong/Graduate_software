CREATE TABLE study_plans (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    plan_date TEXT NOT NULL,
    subject TEXT NOT NULL CHECK (subject IN ('数学','408','英语','政治')),
    title TEXT NOT NULL,
    content TEXT NOT NULL DEFAULT '',
    start_time TEXT NOT NULL DEFAULT '',
    end_time TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    CHECK (start_time = '' OR length(start_time) = 5),
    CHECK (end_time = '' OR length(end_time) = 5)
);

CREATE INDEX idx_study_plans_date ON study_plans(plan_date);
