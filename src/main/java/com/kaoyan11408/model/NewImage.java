package com.kaoyan11408.model;

/** 待保存的错题图片；图片内容直接存放在本地 SQLite 中。 */
public record NewImage(
        String originalName,
        String mediaType,
        byte[] data,
        int width,
        int height
) {
}
