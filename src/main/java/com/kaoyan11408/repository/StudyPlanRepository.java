package com.kaoyan11408.repository;

import com.kaoyan11408.model.StudyPlan;
import com.kaoyan11408.model.StudyPlanDraft;
import com.kaoyan11408.model.StudyPlanImage;
import com.kaoyan11408.model.NewImage;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StudyPlanRepository {
    List<StudyPlan> findAll();

    Optional<StudyPlan> findById(long id);

    StudyPlan insert(StudyPlanDraft draft, LocalDateTime createdAt);

    boolean update(long id, StudyPlanDraft draft, LocalDateTime updatedAt);

    boolean delete(long id);

    boolean setCompleted(long id, boolean completed, LocalDateTime completedAt,
                         LocalDateTime updatedAt);

    List<StudyPlanImage> findImages(long planId);

    void replaceImages(long planId, List<NewImage> images, LocalDateTime createdAt);
}
