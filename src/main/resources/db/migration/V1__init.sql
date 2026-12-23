CREATE TABLE questions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    subject TEXT NOT NULL CHECK (subject IN ('数学一','408','英语一','政治')),
    subsubject TEXT,
    chapter TEXT NOT NULL,
    topic TEXT NOT NULL,
    question_summary TEXT NOT NULL,
    error_reason TEXT NOT NULL,
    personal_note TEXT NOT NULL DEFAULT '',
    mastery_level TEXT NOT NULL DEFAULT '仍不会'
        CHECK (mastery_level IN ('仍不会','勉强掌握','熟练')),
    proficiency_step INTEGER NOT NULL DEFAULT 0
        CHECK (proficiency_step BETWEEN 0 AND 3),
    created_at TEXT NOT NULL,
    next_review_at TEXT NOT NULL,
    CHECK (
        (subject = '408' AND subsubject IS NOT NULL AND subsubject IN
            ('数据结构','计算机组成原理','操作系统','计算机网络'))
        OR (subject <> '408' AND subsubject IS NULL)
    )
);

CREATE TABLE review_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    question_id INTEGER NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    reviewed_at TEXT NOT NULL,
    result TEXT NOT NULL CHECK (result IN ('仍不会','勉强掌握','熟练')),
    interval_days INTEGER NOT NULL CHECK (interval_days IN (1,3,7,15,30)),
    next_review_at TEXT NOT NULL,
    note TEXT NOT NULL DEFAULT ''
);

CREATE TABLE study_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    study_date TEXT NOT NULL,
    subject TEXT NOT NULL CHECK (subject IN ('数学一','408','英语一','政治')),
    minutes INTEGER NOT NULL CHECK (minutes > 0 AND minutes <= 1440),
    note TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL
);

CREATE TABLE settings (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

CREATE INDEX idx_questions_due ON questions(next_review_at);
CREATE INDEX idx_review_logs_question ON review_logs(question_id);
CREATE INDEX idx_review_logs_time ON review_logs(reviewed_at);
CREATE INDEX idx_study_logs_date ON study_logs(study_date);
