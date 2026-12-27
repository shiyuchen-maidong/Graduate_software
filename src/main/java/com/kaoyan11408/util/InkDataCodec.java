package com.kaoyan11408.util;

import com.kaoyan11408.model.InkPoint;
import com.kaoyan11408.model.InkStroke;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** 手写笔画保存在本地数据库：点坐标使用 0~1 的归一化坐标。 */
public final class InkDataCodec {
    private InkDataCodec() {
    }

    public static String encode(List<InkStroke> strokes) {
        if (strokes == null || strokes.isEmpty()) {
            return "";
        }
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(strokes.size());
            for (InkStroke stroke : strokes) {
                out.writeUTF(stroke.color() == null ? "#2f2a20" : stroke.color());
                out.writeDouble(stroke.width());
                List<InkPoint> points = stroke.points();
                out.writeInt(points.size());
                for (InkPoint point : points) {
                    out.writeDouble(point.x());
                    out.writeDouble(point.y());
                }
            }
            out.flush();
            return Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("无法序列化手写笔迹", e);
        }
    }

    public static List<InkStroke> decode(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return List.of();
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
                int strokeCount = in.readInt();
                if (strokeCount < 0 || strokeCount > 20_000) {
                    return List.of();
                }
                List<InkStroke> strokes = new ArrayList<>();
                for (int i = 0; i < strokeCount; i++) {
                    String color = in.readUTF();
                    double width = in.readDouble();
                    int pointCount = in.readInt();
                    if (pointCount < 0 || pointCount > 100_000) {
                        return List.of();
                    }
                    List<InkPoint> points = new ArrayList<>(pointCount);
                    for (int j = 0; j < pointCount; j++) {
                        points.add(new InkPoint(in.readDouble(), in.readDouble()));
                    }
                    strokes.add(new InkStroke(color, width, List.copyOf(points)));
                }
                return List.copyOf(strokes);
            }
        } catch (IOException | IllegalArgumentException e) {
            return List.of();
        }
    }
}
