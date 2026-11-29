-- Preserve V1 history. Quiz completion is independent of marks.
ALTER TABLE quizzes
    ADD COLUMN is_completed TINYINT(1) NOT NULL DEFAULT 0;

-- Existing demo quizzes with recorded marks were already taken.
UPDATE quizzes SET is_completed = 1
WHERE marks_obtained IS NOT NULL AND total_marks IS NOT NULL;
