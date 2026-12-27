package com.kaoyan11408.model;

import java.util.List;

/** 一篇笔记的统一自由画布内容。 */
public record CanvasDocument(
        List<CanvasTextBlock> textBlocks,
        List<CanvasImageBlock> imageBlocks,
        List<InkStroke> strokes
) {
    public CanvasDocument {
        textBlocks = textBlocks == null ? List.of() : List.copyOf(textBlocks);
        imageBlocks = imageBlocks == null ? List.of() : List.copyOf(imageBlocks);
        strokes = strokes == null ? List.of() : List.copyOf(strokes);
    }

    public static CanvasDocument empty() {
        return new CanvasDocument(List.of(), List.of(), List.of());
    }

    public boolean isEmpty() {
        return textBlocks.isEmpty() && imageBlocks.isEmpty() && strokes.isEmpty();
    }

    public boolean hasInk() {
        return !strokes.isEmpty();
    }
}
