package com.kaoyan11408.db;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.format.DateTimeFormatter;

/** 本地 SQLite 文件、Flyway 迁移和连接工厂。 */
public final class Database {
    private static final Logger LOGGER = LoggerFactory.getLogger(Database.class);
    public static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path path;
    private final String jdbcUrl;

    public Database(Path dbPath) {
        this.path = dbPath.toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + this.path;
    }

    public static Path defaultPath() {
        String override = System.getProperty("kaoyan.db.path");
        if (override != null && !override.isBlank()) {
            return Paths.get(override);
        }
        String localAppData = System.getenv("LOCALAPPDATA");
        Path root;
        if (localAppData != null && !localAppData.isBlank()) {
            root = Paths.get(localAppData, "Kaoyan11408");
        } else {
            root = Paths.get(System.getProperty("user.home"), ".kaoyan11408");
        }
        return root.resolve("data").resolve("kaoyan.db");
    }

    public Path path() {
        return path;
    }

    public void migrate() {
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new DataAccessException("无法创建数据目录：" + path.getParent(), e);
        }
        try {
            var result = Flyway.configure()
                    .dataSource(jdbcUrl, null, null)
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();
            LOGGER.info("数据库迁移完成：{}，执行迁移数：{}", path, result.migrationsExecuted);
        } catch (FlywayException e) {
            throw new DataAccessException("数据库迁移失败：" + e.getMessage(), e);
        }
    }

    public Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }
}
