package com.kaoyan11408.repository;

import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.model.NoteImage;
import com.kaoyan11408.model.Notebook;
import com.kaoyan11408.model.NotebookNote;
import com.kaoyan11408.model.NotebookNoteDraft;
import com.kaoyan11408.model.QuickNote;
import com.kaoyan11408.model.QuickNoteDraft;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NoteRepository {
    List<Notebook> findNotebooks();

    Optional<Notebook> findNotebook(long id);

    Notebook insertNotebook(String name, String subject, String subsubject,
                            LocalDateTime createdAt);

    boolean renameNotebook(long id, String name, LocalDateTime updatedAt);

    boolean deleteNotebook(long id);

    int countNotes(long notebookId);

    List<NotebookNote> findNotes(long notebookId);

    Optional<NotebookNote> findNote(long id);

    NotebookNote insertNote(NotebookNoteDraft draft, LocalDateTime createdAt);

    boolean updateNote(long id, NotebookNoteDraft draft, LocalDateTime updatedAt);

    boolean deleteNote(long id);

    List<NoteImage> findNoteImages(long noteId);

    void replaceNoteImages(long noteId, List<NewImage> images, LocalDateTime createdAt);

    List<QuickNote> findQuickNotes();

    Optional<QuickNote> findQuickNote(long id);

    QuickNote insertQuickNote(QuickNoteDraft draft, LocalDateTime createdAt);

    boolean updateQuickNote(long id, QuickNoteDraft draft, LocalDateTime updatedAt);

    boolean deleteQuickNote(long id);

    List<NoteImage> findQuickNoteImages(long noteId);

    void replaceQuickNoteImages(long noteId, List<NewImage> images, LocalDateTime createdAt);
}
