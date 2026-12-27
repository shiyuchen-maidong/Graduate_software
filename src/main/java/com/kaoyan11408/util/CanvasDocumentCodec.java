package com.kaoyan11408.util;

import com.kaoyan11408.model.CanvasDocument;
import com.kaoyan11408.model.CanvasImageBlock;
import com.kaoyan11408.model.CanvasTextBlock;
import com.kaoyan11408.model.InkPoint;
import com.kaoyan11408.model.InkStroke;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** 自由画布文档：文字块、图片位置与手写笔迹统一写入本地字符串。 */
public final class CanvasDocumentCodec {
    private CanvasDocumentCodec() {
    }

    public static String encode(CanvasDocument document) {
        if (document == null || document.isEmpty()) {
            return "";
        }
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(1);
            out.writeInt(document.textBlocks().size());
            for (CanvasTextBlock block : document.textBlocks()) {
                out.writeLong(block.id());
                out.writeDouble(block.x());
                out.writeDouble(block.y());
                out.writeDouble(block.width());
                out.writeDouble(block.height());
                out.writeInt(block.z());
                writeString(out, block.text());
            }
            out.writeInt(document.imageBlocks().size());
            for (CanvasImageBlock block : document.imageBlocks()) {
                out.writeLong(block.id());
                out.writeInt(block.imageIndex());
                out.writeDouble(block.x());
                out.writeDouble(block.y());
                out.writeDouble(block.width());
                out.writeDouble(block.height());
                out.writeInt(block.z());
            }
            out.writeInt(document.strokes().size());
            for (InkStroke stroke : document.strokes()) {
                writeString(out, stroke.color());
                out.writeDouble(stroke.width());
                out.writeInt(stroke.points().size());
                for (InkPoint point : stroke.points()) {
                    out.writeDouble(point.x());
                    out.writeDouble(point.y());
                }
            }
            out.flush();
            return Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("无法保存自由画布", e);
        }
    }

    public static CanvasDocument decode(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return CanvasDocument.empty();
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
                if (in.readInt() != 1) {
                    return CanvasDocument.empty();
                }
                int textCount = boundedCount(in.readInt(), 2_000);
                List<CanvasTextBlock> texts = new ArrayList<>();
                for (int i = 0; i < textCount; i++) {
                    texts.add(new CanvasTextBlock(
                            in.readLong(), in.readDouble(), in.readDouble(),
                            in.readDouble(), in.readDouble(), in.readInt(), readString(in)));
                }
                int imageCount = boundedCount(in.readInt(), 1_000);
                List<CanvasImageBlock> images = new ArrayList<>();
                for (int i = 0; i < imageCount; i++) {
                    images.add(new CanvasImageBlock(
                            in.readLong(), in.readInt(), in.readDouble(), in.readDouble(),
                            in.readDouble(), in.readDouble(), in.readInt()));
                }
                int strokeCount = boundedCount(in.readInt(), 20_000);
                List<InkStroke> strokes = new ArrayList<>();
                for (int i = 0; i < strokeCount; i++) {
                    String color = readString(in);
                    double width = in.readDouble();
                    int pointCount = boundedCount(in.readInt(), 200_000);
                    List<InkPoint> points = new ArrayList<>(pointCount);
                    for (int j = 0; j < pointCount; j++) {
                        points.add(new InkPoint(in.readDouble(), in.readDouble()));
                    }
                    strokes.add(new InkStroke(color, width, List.copyOf(points)));
                }
                return new CanvasDocument(texts, images, strokes);
            }
        } catch (IOException | IllegalArgumentException e) {
            return CanvasDocument.empty();
        }
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = (value == null ? "" : value).getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > 20_000_000) {
            throw new IOException("画布文字长度不合法");
        }
        byte[] bytes = in.readNBytes(length);
        if (bytes.length != length) {
            throw new IOException("画布内容不完整");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static int boundedCount(int value, int max) throws IOException {
        if (value < 0 || value > max) {
            throw new IOException("画布内容数量不合法");
        }
        return value;
    }
}
