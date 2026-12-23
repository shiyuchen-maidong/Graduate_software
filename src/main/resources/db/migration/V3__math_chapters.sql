CREATE TABLE chapters (
    subject TEXT NOT NULL CHECK (subject IN ('数学一','408','英语一','政治')),
    name TEXT NOT NULL,
    sort_order INTEGER NOT NULL CHECK (sort_order > 0),
    PRIMARY KEY (subject, name),
    UNIQUE (subject, sort_order)
);

INSERT INTO chapters(subject, name, sort_order) VALUES
('数学一', '第1讲 函数极限与连续', 1),
('数学一', '第2讲 数列极限', 2),
('数学一', '第3讲 一元函数微分学的概念', 3),
('数学一', '第4讲 一元函数微分学的计算', 4),
('数学一', '第5讲 一元函数微分学的应用（一）——几何应用', 5),
('数学一', '第6讲 一元函数微分学的应用（二）——中值定理、微分等式与微分不等式', 6),
('数学一', '第7讲 一元函数微分学的应用（三）——物理应用与经济应用', 7),
('数学一', '第8讲 一元函数积分学的概念与性质', 8),
('数学一', '第9讲 一元函数积分学的计算', 9),
('数学一', '第10讲 一元函数积分学的应用（一）——几何应用', 10),
('数学一', '第11讲 一元函数积分学的应用（二）——积分等式与积分不等式', 11),
('数学一', '第12讲 一元函数积分学的应用（三）——物理应用与经济应用', 12),
('数学一', '第13讲 多元函数微分学', 13),
('数学一', '第14讲 二重积分', 14),
('数学一', '第15讲 微分方程', 15),
('数学一', '第16讲 无穷级数（仅数学一、数学三）', 16),
('数学一', '第17讲 多元函数积分学的预备知识（仅数学一）', 17),
('数学一', '第18讲 多元函数积分学（仅数学一）', 18);

-- 兼容旧记录：没有“第N讲 ”前缀但章节标题能对上时，规范成目录里的标准名称。
UPDATE questions
SET chapter = (
    SELECT c.name
    FROM chapters c
    WHERE c.subject = '数学一'
      AND (
          questions.chapter = c.name
          OR questions.chapter = substr(c.name, instr(c.name, '讲') + 2)
      )
)
WHERE subject = '数学一'
  AND EXISTS (
      SELECT 1
      FROM chapters c
      WHERE c.subject = '数学一'
        AND (
            questions.chapter = c.name
            OR questions.chapter = substr(c.name, instr(c.name, '讲') + 2)
        )
  );
