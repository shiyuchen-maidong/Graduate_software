package com.kaoyan11408.model;

/** 表单里正在编辑的图片；数据库已有图片有 id，新添加的图片 id 为 null。 */
public record ImageAttachment(
        Long id,
        String originalName,
        String mediaType,
        byte[] data,
        int width,
        int height
) {
    public NewImage asNewImage() {
        return new NewImage(originalName, mediaType, data, width, height);
    }
}
