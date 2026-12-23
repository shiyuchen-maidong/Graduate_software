CREATE TABLE questions_v5 (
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
    answer_text TEXT NOT NULL DEFAULT '',
    CHECK (
        (subject = '408' AND (subsubject IS NULL OR subsubject IN
            ('数据结构','计算机组成原理','操作系统','计算机网络')))
        OR (subject <> '408' AND subsubject IS NULL)
    )
);

INSERT INTO questions_v5 (
    id, subject, subsubject, chapter, topic, question_summary,
    error_reason, personal_note, mastery_level, proficiency_step,
    created_at, next_review_at, answer_text
)
SELECT
    id, subject, subsubject, chapter, topic, question_summary,
    error_reason, personal_note, mastery_level, proficiency_step,
    created_at, next_review_at, answer_text
FROM questions;

DROP TABLE questions;
ALTER TABLE questions_v5 RENAME TO questions;
CREATE INDEX idx_questions_due ON questions(next_review_at);
