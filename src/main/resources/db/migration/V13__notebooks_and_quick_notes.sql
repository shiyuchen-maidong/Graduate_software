CREATE TABLE notebooks (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    subject TEXT NOT NULL CHECK (subject IN ('数学', '408', '英语', '政治')),
    subsubject TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    CHECK (
        (subject = '数学' AND subsubject IN ('高等数学', '线性代数', '概率论'))
        OR (subject = '408' AND subsubject IN
            ('数据结构', '计算机组成原理', '操作系统', '计算机网络'))
        OR (subject IN ('英语', '政治') AND subsubject = '')
    )
);

CREATE TABLE notebook_notes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    notebook_id INTEGER NOT NULL REFERENCES notebooks(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    content TEXT NOT NULL DEFAULT '',
    chapter TEXT NOT NULL DEFAULT '',
    ink_data TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE notebook_note_images (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    note_id INTEGER NOT NULL REFERENCES notebook_notes(id) ON DELETE CASCADE,
    original_name TEXT NOT NULL DEFAULT '',
    media_type TEXT NOT NULL DEFAULT '',
    image_data BLOB NOT NULL,
    width INTEGER NOT NULL CHECK (width > 0),
    height INTEGER NOT NULL CHECK (height > 0),
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL
);

CREATE TABLE quick_notes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL DEFAULT '',
    content TEXT NOT NULL DEFAULT '',
    ink_data TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE quick_note_images (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    note_id INTEGER NOT NULL REFERENCES quick_notes(id) ON DELETE CASCADE,
    original_name TEXT NOT NULL DEFAULT '',
    media_type TEXT NOT NULL DEFAULT '',
    image_data BLOB NOT NULL,
    width INTEGER NOT NULL CHECK (width > 0),
    height INTEGER NOT NULL CHECK (height > 0),
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL
);

CREATE INDEX idx_notebooks_subject ON notebooks(subject, subsubject);
CREATE INDEX idx_notebook_notes_notebook ON notebook_notes(notebook_id, updated_at);
CREATE INDEX idx_notebook_note_images_note ON notebook_note_images(note_id);
CREATE INDEX idx_quick_notes_updated ON quick_notes(updated_at);
CREATE INDEX idx_quick_note_images_note ON quick_note_images(note_id);
