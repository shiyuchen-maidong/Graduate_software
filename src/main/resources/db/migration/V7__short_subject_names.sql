CREATE TABLE questions_v7 (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    subject TEXT NOT NULL CHECK (subject IN ('数学','408','英语','政治')),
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
    answer_text TEXT NOT NULL DEFAULT '',
    CHECK (
        (subject = '408' AND (subsubject IS NULL OR subsubject IN
            ('数据结构','计算机组成原理','操作系统','计算机网络')))
        OR (subject <> '408' AND subsubject IS NULL)
    )
);

INSERT INTO questions_v7 (
    id, subject, subsubject, chapter, topic, question_summary,
    error_reason, personal_note, mastery_level, proficiency_step,
    created_at, next_review_at, answer_text
)
SELECT
    id,
    CASE subject WHEN '数学一' THEN '数学' WHEN '英语一' THEN '英语' ELSE subject END,
    subsubject, chapter, topic, question_summary,
    error_reason, personal_note, mastery_level, proficiency_step,
    created_at, next_review_at, answer_text
FROM questions;

DROP TABLE questions;
ALTER TABLE questions_v7 RENAME TO questions;
CREATE INDEX idx_questions_due ON questions(next_review_at);

CREATE TABLE chapters_v7 (
    subject TEXT NOT NULL CHECK (subject IN ('数学','408','英语','政治')),
    subsubject TEXT NOT NULL DEFAULT '',
    name TEXT NOT NULL,
    sort_order INTEGER NOT NULL CHECK (sort_order > 0),
    PRIMARY KEY (subject, subsubject, name),
    UNIQUE (subject, subsubject, sort_order),
    CHECK (
        (subject = '408' AND subsubject IN
            ('数据结构','计算机组成原理','操作系统','计算机网络'))
        OR (subject <> '408' AND subsubject = '')
    )
);

INSERT INTO chapters_v7 (subject, subsubject, name, sort_order)
SELECT
    CASE subject WHEN '数学一' THEN '数学' WHEN '英语一' THEN '英语' ELSE subject END,
    subsubject, name, sort_order
FROM chapters;

DROP TABLE chapters;
ALTER TABLE chapters_v7 RENAME TO chapters;

CREATE TABLE study_logs_v7 (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    study_date TEXT NOT NULL,
    subject TEXT NOT NULL CHECK (subject IN ('数学','408','英语','政治')),
    minutes INTEGER NOT NULL CHECK (minutes > 0 AND minutes <= 1440),
    note TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL
);

INSERT INTO study_logs_v7 (id, study_date, subject, minutes, note, created_at)
SELECT
    id, study_date,
    CASE subject WHEN '数学一' THEN '数学' WHEN '英语一' THEN '英语' ELSE subject END,
    minutes, note, created_at
FROM study_logs;

DROP TABLE study_logs;
ALTER TABLE study_logs_v7 RENAME TO study_logs;
CREATE INDEX idx_study_logs_date ON study_logs(study_date);
