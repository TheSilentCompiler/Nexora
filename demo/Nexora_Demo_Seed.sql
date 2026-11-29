-- ============================================================================
-- NEXORA • SAFE SAMPLE DATA FOR MYSQL WORKBENCH
-- Use on an existing LOCAL Nexora database only, AFTER Flyway V1 has run.
-- Student: nexora.demo2026@example.com (the fictional account you registered).
-- No passwords, auth tokens, university configuration, or schema are changed.
-- Re-running this script skips matching records and does not overwrite edits.
-- Note: existing grade mappings are sample / configurable, NOT official policy.
-- ============================================================================

USE nexora;
SET time_zone = '+00:00';
SET @demo_student_id := (
    SELECT id FROM students
    WHERE email = 'nexora.demo2026@example.com'
    LIMIT 1
);
SELECT IF(@demo_student_id IS NULL,
          'STOP: demo account not found; no data will be inserted.',
          CONCAT('Demo account found: student ID ', @demo_student_id)) AS preflight;

START TRANSACTION;

-- 1. SEMESTERS (preserve an existing Fall 2026, if you created one yourself).
INSERT INTO semesters
 (student_id, name, semester_number, start_date, end_date, target_gpa, is_current)
SELECT @demo_student_id, 'Fall 2026', 3, '2026-09-01', '2027-01-15', 3.70, 1
WHERE @demo_student_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM semesters WHERE student_id = @demo_student_id AND name = 'Fall 2026');

INSERT INTO semesters
 (student_id, name, semester_number, start_date, end_date, target_gpa, is_current)
SELECT @demo_student_id, 'Spring 2026 (Demo)', 2, '2026-01-12', '2026-05-31', 3.60, 0
WHERE @demo_student_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM semesters WHERE student_id = @demo_student_id AND name = 'Spring 2026 (Demo)');

SET @fall_id := (SELECT id FROM semesters WHERE student_id=@demo_student_id AND name='Fall 2026' LIMIT 1);
SET @spring_id := (SELECT id FROM semesters WHERE student_id=@demo_student_id AND name='Spring 2026 (Demo)' LIMIT 1);

-- 2. COURSES (unique per semester and course code).
INSERT INTO courses (student_id,semester_id,course_code,title,credit_hours,expected_total_sessions,min_attendance_percent,status,color)
SELECT @demo_student_id,@fall_id,'CS-201','Data Structures',3.0,32,75.00,'ACTIVE','#A8B89A'
WHERE @fall_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM courses WHERE semester_id=@fall_id AND course_code='CS-201');

INSERT INTO courses (student_id,semester_id,course_code,title,credit_hours,expected_total_sessions,min_attendance_percent,status,color)
SELECT @demo_student_id,@fall_id,'CS-203','Computer Networks',3.0,32,75.00,'ACTIVE','#D6A18D'
WHERE @fall_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM courses WHERE semester_id=@fall_id AND course_code='CS-203');

INSERT INTO courses (student_id,semester_id,course_code,title,credit_hours,expected_total_sessions,min_attendance_percent,status,color)
SELECT @demo_student_id,@fall_id,'CS-204','Software Engineering',3.0,32,75.00,'ACTIVE','#C5D2C0'
WHERE @fall_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM courses WHERE semester_id=@fall_id AND course_code='CS-204');

INSERT INTO courses (student_id,semester_id,course_code,title,credit_hours,expected_total_sessions,min_attendance_percent,status,color)
SELECT @demo_student_id,@fall_id,'EE-201','Digital Logic Design',3.0,32,75.00,'ACTIVE','#E9DDCB'
WHERE @fall_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM courses WHERE semester_id=@fall_id AND course_code='EE-201');

INSERT INTO courses (student_id,semester_id,course_code,title,credit_hours,status,color)
SELECT @demo_student_id,@spring_id,'CS-102','Programming Fundamentals',3.0,'COMPLETED','#A8B89A'
WHERE @spring_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM courses WHERE semester_id=@spring_id AND course_code='CS-102');

INSERT INTO courses (student_id,semester_id,course_code,title,credit_hours,status,color)
SELECT @demo_student_id,@spring_id,'CS-112','Object Oriented Programming',3.0,'COMPLETED','#D6A18D'
WHERE @spring_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM courses WHERE semester_id=@spring_id AND course_code='CS-112');

SET @dsa_course_id := (SELECT id FROM courses WHERE semester_id=@fall_id AND course_code='CS-201' LIMIT 1);
SET @net_course_id := (SELECT id FROM courses WHERE semester_id=@fall_id AND course_code='CS-203' LIMIT 1);
SET @se_course_id  := (SELECT id FROM courses WHERE semester_id=@fall_id AND course_code='CS-204' LIMIT 1);
SET @pf_course_id  := (SELECT id FROM courses WHERE semester_id=@spring_id AND course_code='CS-102' LIMIT 1);
SET @oop_course_id := (SELECT id FROM courses WHERE semester_id=@spring_id AND course_code='CS-112' LIMIT 1);

-- 3. COMPLETED RESULTS (use the existing university's configured mapping).
SET @demo_scale_id := (
 SELECT COALESCE(s.grading_scale_id,
    (SELECT gs.id FROM grading_scales gs WHERE gs.university_id=s.university_id AND gs.is_default=1 LIMIT 1))
 FROM students s WHERE s.id=@demo_student_id
);
INSERT INTO course_results(course_id,grade_mapping_id,percentage,is_final)
SELECT @pf_course_id, gm.id,92.00,1 FROM grade_mappings gm
WHERE gm.grading_scale_id=@demo_scale_id AND gm.letter_grade='A' AND @pf_course_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM course_results WHERE course_id=@pf_course_id);
INSERT INTO course_results(course_id,grade_mapping_id,percentage,is_final)
SELECT @oop_course_id, gm.id,82.00,1 FROM grade_mappings gm
WHERE gm.grading_scale_id=@demo_scale_id AND gm.letter_grade='B+' AND @oop_course_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM course_results WHERE course_id=@oop_course_id);

-- 4. MARKS COMPONENTS (separate from the quizzes scheduling list).
INSERT INTO assessment_items(course_id,title,category,weight_percent,marks_obtained,total_marks)
SELECT @dsa_course_id,'Demo: Midterm','MIDTERM',20,16,20 WHERE @dsa_course_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM assessment_items WHERE course_id=@dsa_course_id AND title='Demo: Midterm');
INSERT INTO assessment_items(course_id,title,category,weight_percent,marks_obtained,total_marks)
SELECT @dsa_course_id,'Demo: Labs','LAB',20,18,20 WHERE @dsa_course_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM assessment_items WHERE course_id=@dsa_course_id AND title='Demo: Labs');
INSERT INTO assessment_items(course_id,title,category,weight_percent,marks_obtained,total_marks)
SELECT @dsa_course_id,'Demo: Project','PROJECT',30,42,50 WHERE @dsa_course_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM assessment_items WHERE course_id=@dsa_course_id AND title='Demo: Project');
INSERT INTO assessment_items(course_id,title,category,weight_percent,marks_obtained,total_marks)
SELECT @dsa_course_id,'Demo: Final','FINAL',30,NULL,100 WHERE @dsa_course_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM assessment_items WHERE course_id=@dsa_course_id AND title='Demo: Final');

-- 5. ATTENDANCE • manually recorded session examples.
INSERT INTO attendance_sessions(student_id,course_id,session_date,session_number,status,source,note)
SELECT @demo_student_id,@dsa_course_id,d.session_date,1,d.status,'MANUAL','Demo manual session'
FROM (
 SELECT DATE('2026-10-05') AS session_date, 'PRESENT' AS status UNION ALL
 SELECT DATE('2026-10-07'),'PRESENT' UNION ALL
 SELECT DATE('2026-10-12'),'PRESENT' UNION ALL
 SELECT DATE('2026-10-14'),'ABSENT' UNION ALL
 SELECT DATE('2026-10-19'),'PRESENT' UNION ALL
 SELECT DATE('2026-10-21'),'LATE' UNION ALL
 SELECT DATE('2026-10-26'),'PRESENT' UNION ALL
 SELECT DATE('2026-10-28'),'PRESENT'
) AS d
WHERE @dsa_course_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM attendance_sessions a WHERE a.course_id=@dsa_course_id
 AND a.session_date=d.session_date AND a.session_number=1);

INSERT INTO attendance_sessions(student_id,course_id,session_date,session_number,status,source,note)
SELECT @demo_student_id,@net_course_id,d.session_date,1,d.status,'MANUAL','Demo manual session'
FROM (
 SELECT DATE('2026-10-06') AS session_date, 'PRESENT' AS status UNION ALL
 SELECT DATE('2026-10-08'),'ABSENT' UNION ALL
 SELECT DATE('2026-10-13'),'PRESENT' UNION ALL
 SELECT DATE('2026-10-15'),'PRESENT' UNION ALL
 SELECT DATE('2026-10-20'),'PRESENT' UNION ALL
 SELECT DATE('2026-10-22'),'ABSENT'
) AS d
WHERE @net_course_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM attendance_sessions a WHERE a.course_id=@net_course_id
 AND a.session_date=d.session_date AND a.session_number=1);

-- 6. ASSIGNMENTS & PERSONAL TASKS. Due instants are UTC; overdue is derived.
INSERT INTO assignments(student_id,course_id,title,description,due_at,importance,status,source)
SELECT @demo_student_id,@dsa_course_id,'Nexora Demo: AVL Tree Report',
       'Explain LL, RR, LR, RL rotations with diagrams.',UTC_TIMESTAMP(3)+INTERVAL 2 DAY,'HIGH','PENDING','MANUAL'
WHERE @dsa_course_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM assignments WHERE student_id=@demo_student_id AND title='Nexora Demo: AVL Tree Report');

INSERT INTO assignments(student_id,course_id,title,description,due_at,importance,status,source)
SELECT @demo_student_id,@net_course_id,'Nexora Demo: VLAN Lab',
       'Practice inter-VLAN routing and document results.',UTC_TIMESTAMP(3)-INTERVAL 1 DAY,'CRITICAL','IN_PROGRESS','MANUAL'
WHERE @net_course_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM assignments WHERE student_id=@demo_student_id AND title='Nexora Demo: VLAN Lab');

INSERT INTO personal_tasks(student_id,title,description,due_at,importance,status)
SELECT @demo_student_id,'Nexora Demo: Revise DSA heaps','Dry-run insert and extract-min.',
       UTC_TIMESTAMP(3)+INTERVAL 1 DAY,'HIGH','PENDING'
WHERE @demo_student_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM personal_tasks WHERE student_id=@demo_student_id AND title='Nexora Demo: Revise DSA heaps');

INSERT INTO personal_tasks(student_id,title,description,due_at,importance,status)
SELECT @demo_student_id,'Nexora Demo: Read networking notes','Review DNS, HTTP and TCP.',
       UTC_TIMESTAMP(3)+INTERVAL 4 DAY,'MEDIUM','PENDING'
WHERE @demo_student_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM personal_tasks WHERE student_id=@demo_student_id AND title='Nexora Demo: Read networking notes');

-- 7. QUIZZES (dedicated tracking list; NOT entered into the scheduler).
INSERT INTO quizzes(student_id,course_id,title,scheduled_at,deadline_at,attempt_number,source,notes)
SELECT @demo_student_id,@dsa_course_id,'Nexora Demo: DSA Quiz 3',
       UTC_TIMESTAMP(3)+INTERVAL 3 DAY,UTC_TIMESTAMP(3)+INTERVAL 3 DAY+INTERVAL 2 HOUR,1,'MANUAL','Practice BST and heaps'
WHERE @dsa_course_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM quizzes WHERE student_id=@demo_student_id AND title='Nexora Demo: DSA Quiz 3');

INSERT INTO quizzes(student_id,course_id,title,scheduled_at,marks_obtained,total_marks,attempt_number,source,notes)
SELECT @demo_student_id,@net_course_id,'Nexora Demo: Networks Quiz 2',
       UTC_TIMESTAMP(3)-INTERVAL 5 DAY,8,10,1,'MANUAL','HTTP and DNS sample quiz'
WHERE @net_course_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM quizzes WHERE student_id=@demo_student_id AND title='Nexora Demo: Networks Quiz 2');

-- 8. HABITS, STREAK LOGS and a basic workout.
INSERT INTO habits(student_id,name,category,frequency,daily_goal_value,unit,is_active)
SELECT @demo_student_id,'Nexora Demo: Coding Practice','CODING','DAILY',1,'session',1
WHERE @demo_student_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM habits WHERE student_id=@demo_student_id AND name='Nexora Demo: Coding Practice');

INSERT INTO habits(student_id,name,category,frequency,daily_goal_value,unit,is_active)
SELECT @demo_student_id,'Nexora Demo: Reading','READING','DAILY',20,'minutes',1
WHERE @demo_student_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM habits WHERE student_id=@demo_student_id AND name='Nexora Demo: Reading');

SET @coding_habit_id := (SELECT id FROM habits WHERE student_id=@demo_student_id AND name='Nexora Demo: Coding Practice' LIMIT 1);
SET @today_local := DATE(UTC_TIMESTAMP() + INTERVAL 5 HOUR);
INSERT INTO habit_logs(habit_id,log_date,value,completed,note)
SELECT @coding_habit_id, DATE_SUB(@today_local,INTERVAL d.days_ago DAY),1,1,'Demo completed day'
FROM (SELECT 0 AS days_ago UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3) AS d
WHERE @coding_habit_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM habit_logs h WHERE h.habit_id=@coding_habit_id
 AND h.log_date=DATE_SUB(@today_local,INTERVAL d.days_ago DAY));

INSERT INTO fitness_activities(student_id,habit_id,activity_type,activity_date,duration_minutes,notes)
SELECT @demo_student_id,NULL,'Nexora Demo: Brisk Walk',@today_local,30,'Sample activity'
WHERE @demo_student_id IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM fitness_activities WHERE student_id=@demo_student_id
 AND activity_type='Nexora Demo: Brisk Walk' AND activity_date=@today_local);

COMMIT;

-- 9. VERIFICATION SUMMARY (no private credentials displayed).
SELECT 'semesters' AS category, COUNT(*) AS records FROM semesters WHERE student_id=@demo_student_id
UNION ALL SELECT 'courses',COUNT(*) FROM courses WHERE student_id=@demo_student_id
UNION ALL SELECT 'attendance sessions',COUNT(*) FROM attendance_sessions WHERE student_id=@demo_student_id
UNION ALL SELECT 'assignments',COUNT(*) FROM assignments WHERE student_id=@demo_student_id
UNION ALL SELECT 'personal tasks',COUNT(*) FROM personal_tasks WHERE student_id=@demo_student_id
UNION ALL SELECT 'quizzes',COUNT(*) FROM quizzes WHERE student_id=@demo_student_id
UNION ALL SELECT 'habits',COUNT(*) FROM habits WHERE student_id=@demo_student_id
UNION ALL SELECT 'fitness activities',COUNT(*) FROM fitness_activities WHERE student_id=@demo_student_id;

SELECT 'Demo seed complete. Refresh your JavaFX screens to see the records.' AS status;
