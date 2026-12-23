ALTER TABLE study_plans ADD COLUMN completed_at TEXT;

UPDATE study_plans
SET completed_at = updated_at
WHERE completed = 1 AND completed_at IS NULL;
