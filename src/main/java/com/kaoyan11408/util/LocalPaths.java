package com.kaoyan11408.util;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class LocalPaths {
    private LocalPaths() {
    }

    public static Path appDataRoot() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Paths.get(localAppData, "Kaoyan11408");
        }
        return Paths.get(System.getProperty("user.home"), ".kaoyan11408");
    }

    public static Path logsDirectory() {
        return appDataRoot().resolve("logs");
    }
}
