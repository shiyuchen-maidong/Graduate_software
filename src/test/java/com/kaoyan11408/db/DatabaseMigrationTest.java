package com.kaoyan11408.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseMigrationTest {
    @TempDir
    Path tempDir;

    @Test
    void flywayCreatesAllTablesAndRerunIsIdempotent() throws SQLException {
        Path dbFile = tempDir.resolve("nested").resolve("data").resolve("kaoyan.db");
        Database database = new Database(dbFile);
        database.migrate();
        database.migrate();

        assertThat(dbFile).exists();
        Set<String> tables = new HashSet<>();
        try (Connection connection = database.open();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT name FROM sqlite_master WHERE type = 'table'")) {
            while (rows.next()) {
                tables.add(rows.getString(1));
            }
        }
        assertThat(tables).contains(
                "questions", "review_logs", "study_logs", "settings", "question_images",
                "chapters", "answer_images", "study_plans", "daily_question_stats",
                "study_plan_images",
                "notebooks", "notebook_notes", "notebook_note_images",
                "quick_notes", "quick_note_images",
                "flyway_schema_history"
        );
    }

    @Test
    void foreignKeysAreEnabledOnEveryConnection() throws SQLException {
        Database database = new Database(tempDir.resolve("kaoyan.db"));
        database.migrate();
        try (Connection connection = database.open();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA foreign_keys")) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(1);
        }
    }

    @Test
    void systemPropertyOverridesDefaultDatabasePath() {
        String previous = System.getProperty("kaoyan.db.path");
        try {
            System.setProperty("kaoyan.db.path", tempDir.resolve("override.db").toString());
            assertThat(Database.defaultPath()).isEqualTo(tempDir.resolve("override.db"));
        } finally {
            if (previous == null) {
                System.clearProperty("kaoyan.db.path");
            } else {
                System.setProperty("kaoyan.db.path", previous);
            }
        }
    }
}
