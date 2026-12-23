CREATE TABLE chapters_v6 (
    subject TEXT NOT NULL CHECK (subject IN ('数学一','408','英语一','政治')),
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

INSERT INTO chapters_v6 (subject, subsubject, name, sort_order)
SELECT subject, '', name, sort_order
FROM chapters;

INSERT INTO chapters_v6 (subject, subsubject, name, sort_order) VALUES
('408', '数据结构', '绪论', 1),
('408', '数据结构', '线性表', 2),
('408', '数据结构', '栈、队列和数组', 3),
('408', '数据结构', '串', 4),
('408', '数据结构', '树与二叉树', 5),
('408', '数据结构', '图', 6),
('408', '数据结构', '查找', 7),
('408', '数据结构', '排序', 8),
('408', '计算机组成原理', '计算机系统概述', 1),
('408', '计算机组成原理', '数据的表示和运算', 2),
('408', '计算机组成原理', '存储器', 3),
('408', '计算机组成原理', '指令系统', 4),
('408', '计算机组成原理', '中央处理器', 5),
('408', '计算机组成原理', '总线', 6),
('408', '计算机组成原理', '输入输出系统', 7),
('408', '操作系统', '操作系统概述', 1),
('408', '操作系统', '进程与线程', 2),
('408', '操作系统', '内存管理', 3),
('408', '操作系统', '文件管理', 4),
('408', '操作系统', 'I/O 管理', 5),
('408', '计算机网络', '计算机网络体系结构', 1),
('408', '计算机网络', '物理层', 2),
('408', '计算机网络', '数据链路层', 3),
('408', '计算机网络', '网络层', 4),
('408', '计算机网络', '传输层', 5),
('408', '计算机网络', '应用层', 6);

DROP TABLE chapters;
ALTER TABLE chapters_v6 RENAME TO chapters;
