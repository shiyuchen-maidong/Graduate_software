package com.kaoyan11408.service;

import java.util.List;
import java.util.Map;

public final class StudyConstants {
    public static final String CS408 = "408";
    public static final String MATHEMATICS = "数学";
    public static final String ENGLISH = "英语";
    public static final String ALL = "全部";
    public static final List<String> SUBJECTS = List.of(MATHEMATICS, CS408, ENGLISH, "政治");
    public static final String ADVANCED_MATH = "高等数学";
    public static final List<String> MATH_SUBSUBJECTS =
            List.of(ADVANCED_MATH, "线性代数", "概率论");
    public static final List<String> CS408_SUBSUBJECTS =
            List.of("数据结构", "计算机组成原理", "操作系统", "计算机网络");
    /** 按用户提供的数学目录顺序排列；章节标题本身保留教材原文。 */
    public static final List<String> MATH_CHAPTERS = List.of(
            "第1讲 函数极限与连续",
            "第2讲 数列极限",
            "第3讲 一元函数微分学的概念",
            "第4讲 一元函数微分学的计算",
            "第5讲 一元函数微分学的应用（一）——几何应用",
            "第6讲 一元函数微分学的应用（二）——中值定理、微分等式与微分不等式",
            "第7讲 一元函数微分学的应用（三）——物理应用与经济应用",
            "第8讲 一元函数积分学的概念与性质",
            "第9讲 一元函数积分学的计算",
            "第10讲 一元函数积分学的应用（一）——几何应用",
            "第11讲 一元函数积分学的应用（二）——积分等式与积分不等式",
            "第12讲 一元函数积分学的应用（三）——物理应用与经济应用",
            "第13讲 多元函数微分学",
            "第14讲 二重积分",
            "第15讲 微分方程",
            "第16讲 无穷级数（仅数学一、数学三）",
            "第17讲 多元函数积分学的预备知识（仅数学一）",
            "第18讲 多元函数积分学（仅数学一）"
    );
    /** 408 四个子科目的章节目录，按用户提供的顺序排列。 */
    public static final Map<String, List<String>> CS408_CHAPTERS = Map.of(
            "数据结构", List.of(
                    "绪论", "线性表", "栈、队列和数组", "串",
                    "树与二叉树", "图", "查找", "排序"
            ),
            "计算机组成原理", List.of(
                    "计算机系统概述", "数据的表示和运算", "存储器", "指令系统",
                    "中央处理器", "总线", "输入输出系统"
            ),
            "操作系统", List.of(
                    "操作系统概述", "进程与线程", "内存管理", "文件管理", "I/O 管理"
            ),
            "计算机网络", List.of(
                    "计算机网络体系结构", "物理层", "数据链路层", "网络层", "传输层", "应用层"
            )
    );

    public static List<String> chaptersFor(String subject, String subsubject) {
        if (MATHEMATICS.equals(subject)) {
            return subsubject == null || subsubject.isBlank()
                    || ADVANCED_MATH.equals(subsubject) ? MATH_CHAPTERS : List.of();
        }
        if (CS408.equals(subject) && subsubject != null) {
            return CS408_CHAPTERS.getOrDefault(subsubject, List.of());
        }
        return List.of();
    }

    public static List<String> subsubjectsFor(String subject) {
        if (MATHEMATICS.equals(subject)) {
            return MATH_SUBSUBJECTS;
        }
        if (CS408.equals(subject)) {
            return CS408_SUBSUBJECTS;
        }
        return List.of();
    }

    private StudyConstants() {
    }
}
