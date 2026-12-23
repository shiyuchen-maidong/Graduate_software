package com.kaoyan11408.util;

import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.service.QuestionService;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

/** 图片只在本机读取；支持文件选择与剪贴板截图。 */
public final class ImageSupport {
    private static final DateTimeFormatter PASTE_NAME_TIME =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private ImageSupport() {
    }

    public static NewImage loadFile(Path path) throws IOException {
        long fileSize = Files.size(path);
        if (fileSize > QuestionService.MAX_IMAGE_BYTES) {
            throw new IOException("单张图片不能超过 8MB");
        }
        byte[] bytes = Files.readAllBytes(path);
        BufferedImage buffered = ImageIO.read(new ByteArrayInputStream(bytes));
        if (buffered == null) {
            throw new IOException("只支持 PNG、JPG、JPEG、GIF、BMP 图片");
        }
        String name = path.getFileName() == null ? "image" : path.getFileName().toString();
        return new NewImage(name, mediaType(path), bytes, buffered.getWidth(), buffered.getHeight());
    }

    public static Optional<NewImage> fromClipboard(Clipboard clipboard) throws IOException {
        if (clipboard == null || !clipboard.hasImage()) {
            return Optional.empty();
        }
        Image image = clipboard.getImage();
        if (image == null || image.isError()) {
            return Optional.empty();
        }
        BufferedImage buffered = SwingFXUtils.fromFXImage(image, null);
        if (buffered == null) {
            return Optional.empty();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(buffered, "png", out)) {
            throw new IOException("当前环境无法写入 PNG 图片");
        }
        String name = "截图-" + LocalDateTime.now().format(PASTE_NAME_TIME) + ".png";
        return Optional.of(new NewImage(
                name, "image/png", out.toByteArray(), buffered.getWidth(), buffered.getHeight()
        ));
    }

    private static String mediaType(Path path) {
        String name = path.getFileName() == null ? "" : path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (name.endsWith(".gif")) {
            return "image/gif";
        }
        if (name.endsWith(".bmp")) {
            return "image/bmp";
        }
        return "application/octet-stream";
    }
}
