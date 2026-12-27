package com.kaoyan11408;

import com.kaoyan11408.db.Database;
import com.kaoyan11408.repository.JdbcQuestionRepository;
import com.kaoyan11408.repository.JdbcNoteRepository;
import com.kaoyan11408.repository.JdbcSettingsRepository;
import com.kaoyan11408.repository.JdbcStudyLogRepository;
import com.kaoyan11408.repository.JdbcStudyPlanRepository;
import com.kaoyan11408.repository.QuestionRepository;
import com.kaoyan11408.repository.SettingsRepository;
import com.kaoyan11408.service.AppState;
import com.kaoyan11408.service.CountdownService;
import com.kaoyan11408.service.QuestionService;
import com.kaoyan11408.service.NoteService;
import com.kaoyan11408.service.ReviewService;
import com.kaoyan11408.service.StudyLogService;
import com.kaoyan11408.service.StudyPlanService;

import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 手写依赖装配；小应用不引入 Spring/Dagger。 */
public final class AppContext implements AutoCloseable {
    private final Database database;
    private final QuestionRepository questionRepository;
    private final QuestionService questionService;
    private final ReviewService reviewService;
    private final StudyPlanService studyPlanService;
    private final StudyLogService studyLogService;
    private final NoteService noteService;
    private final SettingsRepository settingsRepository;
    private final CountdownService countdownService;
    private final AppState appState;
    private final ExecutorService backgroundExecutor;

    private AppContext(Database database, QuestionRepository questionRepository,
                       QuestionService questionService, SettingsRepository settingsRepository,
                       ReviewService reviewService, StudyPlanService studyPlanService,
                       StudyLogService studyLogService, NoteService noteService,
                       CountdownService countdownService,
                       AppState appState,
                       ExecutorService backgroundExecutor) {
        this.database = database;
        this.questionRepository = questionRepository;
        this.questionService = questionService;
        this.reviewService = reviewService;
        this.studyPlanService = studyPlanService;
        this.studyLogService = studyLogService;
        this.noteService = noteService;
        this.settingsRepository = settingsRepository;
        this.countdownService = countdownService;
        this.appState = appState;
        this.backgroundExecutor = backgroundExecutor;
    }

    public static AppContext create(Path dbPath) {
        Database database = new Database(dbPath);
        database.migrate();
        QuestionRepository questionRepository = new JdbcQuestionRepository(database);
        QuestionService questionService =
                new QuestionService(questionRepository, Clock.systemDefaultZone());
        ReviewService reviewService = new ReviewService(questionRepository, Clock.systemDefaultZone());
        StudyPlanService studyPlanService = new StudyPlanService(
                new JdbcStudyPlanRepository(database), Clock.systemDefaultZone());
        StudyLogService studyLogService = new StudyLogService(
                new JdbcStudyLogRepository(database), Clock.systemDefaultZone());
        NoteService noteService = new NoteService(
                new JdbcNoteRepository(database), Clock.systemDefaultZone());
        SettingsRepository settingsRepository = new JdbcSettingsRepository(database);
        CountdownService countdownService =
                new CountdownService(settingsRepository, Clock.systemDefaultZone());
        AppState appState = new AppState();
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        return new AppContext(database, questionRepository, questionService, settingsRepository,
                reviewService, studyPlanService, studyLogService,
                noteService, countdownService, appState, executor);
    }

    public Database database() {
        return database;
    }

    public QuestionRepository questionRepository() {
        return questionRepository;
    }

    public QuestionService questionService() {
        return questionService;
    }

    public ReviewService reviewService() {
        return reviewService;
    }

    public StudyPlanService studyPlanService() {
        return studyPlanService;
    }

    public StudyLogService studyLogService() {
        return studyLogService;
    }

    public NoteService noteService() {
        return noteService;
    }

    public SettingsRepository settingsRepository() {
        return settingsRepository;
    }

    public CountdownService countdownService() {
        return countdownService;
    }

    public AppState appState() {
        return appState;
    }

    public ExecutorService backgroundExecutor() {
        return backgroundExecutor;
    }

    @Override
    public void close() {
        backgroundExecutor.shutdownNow();
    }
}
