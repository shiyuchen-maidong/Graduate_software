package com.kaoyan11408;

import com.kaoyan11408.util.LocalPaths;
import javafx.application.Application;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 普通 main 类作为入口，避免 fat-jar/classpath 启动 JavaFX 时的模块提示问题。 */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) {
        configureLogDirectory();
        Application.launch(App.class, args);
    }

    private static void configureLogDirectory() {
        if (System.getProperty("kaoyan.log.dir") != null) {
            return;
        }
        Path logs = LocalPaths.logsDirectory();
        try {
            Files.createDirectories(logs);
        } catch (IOException ignored) {
            // Logback 仍会尝试创建目录；失败时控制台日志仍可用。
        }
        System.setProperty("kaoyan.log.dir", logs.toString());
    }
}
