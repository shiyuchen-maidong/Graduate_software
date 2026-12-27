package com.kaoyan11408.model;

/** 自由画布上的图片块；imageIndex 对应笔记图片附件列表的顺序。 */
public record CanvasImageBlock(
        long id,
        int imageIndex,
        double x,
        double y,
        double width,
        double height,
        int z
) {
}
