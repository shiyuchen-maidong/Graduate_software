package com.kaoyan11408.model;

/** 自由画布上的文字块；坐标和尺寸使用 0~1 的页面归一化值。 */
public record CanvasTextBlock(
        long id,
        double x,
        double y,
        double width,
        double height,
        int z,
        String text
) {
}
