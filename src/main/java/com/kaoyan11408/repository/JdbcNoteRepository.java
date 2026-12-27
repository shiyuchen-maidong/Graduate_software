package com.kaoyan11408.repository;

import com.kaoyan11408.db.DataAccessException;
import com.kaoyan11408.db.Database;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NoteImage;
import com.kaoyan11408.model.Notebook;
import com.kaoyan11408.model.NotebookNote;
import com.kaoyan11408.model.NotebookNoteDraft;
import com.kaoyan11408.model.QuickNote;
import com.kaoyan11408.model.QuickNoteDraft;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcNoteRepository implements NoteRepository {
    private final Database database;

    public JdbcNoteRepository(Database database) {
        this.database = database;
    }

    @Override
    public List<Notebook> findNotebooks() {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM notebooks ORDER BY id ASC");
             ResultSet rows = statement.executeQuery()) {
            List<Notebook> notebooks = new ArrayList<>();
            while (rows.next()) {
                notebooks.add(mapNotebook(rows));
            }
            return notebooks;
        } catch (SQLException e) {
            throw new DataAccessException("读取笔记本失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Notebook> findNotebook(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM notebooks WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapNotebook(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取笔记本失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Notebook insertNotebook(String name, String subject, String subsubject,
                                   LocalDateTime createdAt) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO notebooks (name, subject, subsubject, created_at, updated_at)
                     VALUES (?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, subject);
            statement.setString(3, subsubject);
            String timestamp = createdAt.format(Database.TIMESTAMP_FORMAT);
            statement.setString(4, timestamp);
            statement.setString(5, timestamp);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("保存笔记本后未取得 id");
                }
                return new Notebook(keys.getLong(1), name, subject, subsubject,
                        createdAt, createdAt);
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存笔记本失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean renameNotebook(long id, String name, LocalDateTime updatedAt) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE notebooks SET name = ?, updated_at = ? WHERE id = ?")) {
            statement.setString(1, name);
            statement.setString(2, updatedAt.format(Database.TIMESTAMP_FORMAT));
            statement.setLong(3, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("重命名笔记本失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteNotebook(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM notebooks WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("删除笔记本失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int countNotes(long notebookId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM notebook_notes WHERE notebook_id = ?")) {
            statement.setLong(1, notebookId);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取笔记数量失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<NotebookNote> findNotes(long notebookId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT * FROM notebook_notes
                     WHERE notebook_id = ?
                     ORDER BY updated_at DESC, id DESC
                     """)) {
            statement.setLong(1, notebookId);
            try (ResultSet rows = statement.executeQuery()) {
                List<NotebookNote> notes = new ArrayList<>();
                while (rows.next()) {
                    notes.add(mapNote(rows));
                }
                return notes;
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取笔记失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Optional<NotebookNote> findNote(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM notebook_notes WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapNote(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取笔记失败：" + e.getMessage(), e);
        }
    }

    @Override
    public NotebookNote insertNote(NotebookNoteDraft draft, LocalDateTime createdAt) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO notebook_notes (
                         notebook_id, title, content, chapter, ink_data, canvas_data,
                         created_at, updated_at
                     ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, draft.notebookId());
            statement.setString(2, draft.title());
            statement.setString(3, draft.content());
            statement.setString(4, draft.chapter());
            statement.setString(5, draft.inkData());
            statement.setString(6, draft.canvasData());
            String timestamp = createdAt.format(Database.TIMESTAMP_FORMAT);
            statement.setString(7, timestamp);
            statement.setString(8, timestamp);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("保存笔记后未取得 id");
                }
                return new NotebookNote(keys.getLong(1), draft.notebookId(), draft.title(),
                        draft.content(), draft.chapter(), draft.inkData(), draft.canvasData(),
                        createdAt, createdAt);
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存笔记失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateNote(long id, NotebookNoteDraft draft, LocalDateTime updatedAt) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE notebook_notes
                     SET notebook_id = ?, title = ?, content = ?, chapter = ?,
                         ink_data = ?, canvas_data = ?, updated_at = ?
                     WHERE id = ?
                     """)) {
            statement.setLong(1, draft.notebookId());
            statement.setString(2, draft.title());
            statement.setString(3, draft.content());
            statement.setString(4, draft.chapter());
            statement.setString(5, draft.inkData());
            statement.setString(6, draft.canvasData());
            statement.setString(7, updatedAt.format(Database.TIMESTAMP_FORMAT));
            statement.setLong(8, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("更新笔记失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteNote(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM notebook_notes WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("删除笔记失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<NoteImage> findNoteImages(long noteId) {
        return findImages("notebook_note_images", noteId);
    }

    @Override
    public void replaceNoteImages(long noteId, List<NewImage> images, LocalDateTime createdAt) {
        replaceImages("notebook_note_images", noteId, images, createdAt);
    }

    @Override
    public List<QuickNote> findQuickNotes() {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM quick_notes ORDER BY updated_at DESC, id DESC");
             ResultSet rows = statement.executeQuery()) {
            List<QuickNote> notes = new ArrayList<>();
            while (rows.next()) {
                notes.add(mapQuickNote(rows));
            }
            return notes;
        } catch (SQLException e) {
            throw new DataAccessException("读取随心写失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Optional<QuickNote> findQuickNote(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM quick_notes WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapQuickNote(rows)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取随心写失败：" + e.getMessage(), e);
        }
    }

    @Override
    public QuickNote insertQuickNote(QuickNoteDraft draft, LocalDateTime createdAt) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO quick_notes (
                         title, content, ink_data, canvas_data, created_at, updated_at
                     ) VALUES (?, ?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, draft.title());
            statement.setString(2, draft.content());
            statement.setString(3, draft.inkData());
            statement.setString(4, draft.canvasData());
            String timestamp = createdAt.format(Database.TIMESTAMP_FORMAT);
            statement.setString(5, timestamp);
            statement.setString(6, timestamp);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("保存随心写后未取得 id");
                }
                return new QuickNote(keys.getLong(1), draft.title(), draft.content(),
                        draft.inkData(), draft.canvasData(), createdAt, createdAt);
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存随心写失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateQuickNote(long id, QuickNoteDraft draft, LocalDateTime updatedAt) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE quick_notes
                     SET title = ?, content = ?, ink_data = ?, canvas_data = ?, updated_at = ?
                     WHERE id = ?
                     """)) {
            statement.setString(1, draft.title());
            statement.setString(2, draft.content());
            statement.setString(3, draft.inkData());
            statement.setString(4, draft.canvasData());
            statement.setString(5, updatedAt.format(Database.TIMESTAMP_FORMAT));
            statement.setLong(6, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("更新随心写失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteQuickNote(long id) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM quick_notes WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("删除随心写失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<NoteImage> findQuickNoteImages(long noteId) {
        return findImages("quick_note_images", noteId);
    }

    @Override
    public void replaceQuickNoteImages(long noteId, List<NewImage> images,
                                       LocalDateTime createdAt) {
        replaceImages("quick_note_images", noteId, images, createdAt);
    }

    private static Notebook mapNotebook(ResultSet rows) throws SQLException {
        return new Notebook(
                rows.getLong("id"),
                rows.getString("name"),
                rows.getString("subject"),
                rows.getString("subsubject"),
                LocalDateTime.parse(rows.getString("created_at"), Database.TIMESTAMP_FORMAT),
                LocalDateTime.parse(rows.getString("updated_at"), Database.TIMESTAMP_FORMAT)
        );
    }

    private static NotebookNote mapNote(ResultSet rows) throws SQLException {
        return new NotebookNote(
                rows.getLong("id"),
                rows.getLong("notebook_id"),
                rows.getString("title"),
                rows.getString("content"),
                rows.getString("chapter"),
                rows.getString("ink_data"),
                rows.getString("canvas_data"),
                LocalDateTime.parse(rows.getString("created_at"), Database.TIMESTAMP_FORMAT),
                LocalDateTime.parse(rows.getString("updated_at"), Database.TIMESTAMP_FORMAT)
        );
    }

    private static QuickNote mapQuickNote(ResultSet rows) throws SQLException {
        return new QuickNote(
                rows.getLong("id"),
                rows.getString("title"),
                rows.getString("content"),
                rows.getString("ink_data"),
                rows.getString("canvas_data"),
                LocalDateTime.parse(rows.getString("created_at"), Database.TIMESTAMP_FORMAT),
                LocalDateTime.parse(rows.getString("updated_at"), Database.TIMESTAMP_FORMAT)
        );
    }

    private List<NoteImage> findImages(String table, long noteId) {
        try (Connection connection = database.open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM " + table + " WHERE note_id = ? ORDER BY sort_order, id")) {
            statement.setLong(1, noteId);
            try (ResultSet rows = statement.executeQuery()) {
                List<NoteImage> images = new ArrayList<>();
                while (rows.next()) {
                    images.add(new NoteImage(
                            rows.getLong("id"),
                            rows.getLong("note_id"),
                            rows.getString("original_name"),
                            rows.getString("media_type"),
                            rows.getBytes("image_data"),
                            rows.getInt("width"),
                            rows.getInt("height"),
                            rows.getInt("sort_order"),
                            LocalDateTime.parse(rows.getString("created_at"),
                                    Database.TIMESTAMP_FORMAT)
                    ));
                }
                return images;
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取笔记图片失败：" + e.getMessage(), e);
        }
    }

    private void replaceImages(String table, long noteId, List<NewImage> images,
                               LocalDateTime createdAt) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM " + table + " WHERE note_id = ?");
                 PreparedStatement insert = connection.prepareStatement("""
                         INSERT INTO %s (
                             note_id, original_name, media_type, image_data,
                             width, height, sort_order, created_at
                         ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                         """.formatted(table))) {
                delete.setLong(1, noteId);
                delete.executeUpdate();
                int order = 0;
                for (NewImage image : images) {
                    insert.setLong(1, noteId);
                    insert.setString(2, image.originalName() == null ? "" : image.originalName());
                    insert.setString(3, image.mediaType() == null ? "" : image.mediaType());
                    insert.setBytes(4, image.data());
                    insert.setInt(5, image.width());
                    insert.setInt(6, image.height());
                    insert.setInt(7, order++);
                    insert.setString(8, createdAt.format(Database.TIMESTAMP_FORMAT));
                    insert.addBatch();
                }
                insert.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("保存笔记图片失败：" + e.getMessage(), e);
        }
    }

    private static void rollbackQuietly(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }
}
