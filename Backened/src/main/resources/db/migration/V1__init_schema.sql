-- Flyway migration for an already-created MySQL database named nexora.
-- Database creation and USE nexora removed; all original table definitions and seed data preserved.
-- =====================================================================
-- NEXORA DATABASE SCHEMA  (MySQL 8.0.16+ / 8.4 LTS)
-- Owner: Database Developer.  Version: V1 (contract v1.0)
-- Conventions: snake_case plural tables, BIGINT AUTO_INCREMENT `id`,
--   `<entity>_id` foreign keys, all instants stored in UTC (DATETIME(3)),
--   date-only values stored as DATE (student's local calendar date),
--   enums stored as VARCHAR-compatible MySQL ENUM using the exact
--   UPPER_SNAKE_CASE values defined in Nexora_Team_Blueprint.md section 4.
-- The backend must connect with `spring.jpa.hibernate.ddl-auto=validate`.
-- Never put real passwords, tokens, or university portal credentials here.
-- =====================================================================


SET time_zone = '+00:00';

-- ---------------------------------------------------------------------
-- 1. REFERENCE / UNIVERSITY CONFIGURATION
-- ---------------------------------------------------------------------

-- Purpose: one row per supported university (multi-university support).
CREATE TABLE universities (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  code          VARCHAR(20)  NOT NULL,
  name          VARCHAR(200) NOT NULL,
  country       VARCHAR(80)  NULL,
  email_domain  VARCHAR(120) NULL COMMENT 'Hint only; does NOT prove enrollment',
  timezone      VARCHAR(50)  NOT NULL DEFAULT 'Asia/Karachi',
  is_active     TINYINT(1)   NOT NULL DEFAULT 1,
  created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_universities_code (code),
  UNIQUE KEY uq_universities_name (name)
) ENGINE=InnoDB;

-- Purpose: departments inside a university (reference data for profiles).
CREATE TABLE departments (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  university_id  BIGINT       NOT NULL,
  name           VARCHAR(150) NOT NULL,
  code           VARCHAR(20)  NULL,
  created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_departments_univ_name (university_id, name),
  CONSTRAINT fk_departments_university FOREIGN KEY (university_id)
    REFERENCES universities (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Purpose: degree programs offered by a department.
CREATE TABLE degree_programs (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  department_id       BIGINT       NOT NULL,
  name                VARCHAR(150) NOT NULL,
  duration_semesters  TINYINT      NULL,
  created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_programs_dept_name (department_id, name),
  CONSTRAINT fk_programs_department FOREIGN KEY (department_id)
    REFERENCES departments (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Purpose: configurable grading scale per university (never assume one scale).
CREATE TABLE grading_scales (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  university_id     BIGINT        NOT NULL,
  name              VARCHAR(100)  NOT NULL,
  max_grade_points  DECIMAL(3,2)  NOT NULL DEFAULT 4.00,
  repeat_policy     ENUM('LATEST','BEST','AVERAGE') NOT NULL DEFAULT 'LATEST',
  is_default        TINYINT(1)    NOT NULL DEFAULT 0,
  created_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_scales_univ_name (university_id, name),
  CONSTRAINT fk_scales_university FOREIGN KEY (university_id)
    REFERENCES universities (id) ON DELETE CASCADE,
  CONSTRAINT ck_scales_max CHECK (max_grade_points > 0)
) ENGINE=InnoDB;

-- Purpose: letter grade -> grade points (+ percentage band) inside a scale.
CREATE TABLE grade_mappings (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  grading_scale_id  BIGINT        NOT NULL,
  letter_grade      VARCHAR(3)    NOT NULL,
  grade_points      DECIMAL(3,2)  NOT NULL,
  min_percentage    DECIMAL(5,2)  NULL,
  max_percentage    DECIMAL(5,2)  NULL,
  is_pass           TINYINT(1)    NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uq_mappings_scale_letter (grading_scale_id, letter_grade),
  CONSTRAINT fk_mappings_scale FOREIGN KEY (grading_scale_id)
    REFERENCES grading_scales (id) ON DELETE CASCADE,
  CONSTRAINT ck_mappings_points CHECK (grade_points >= 0),
  CONSTRAINT ck_mappings_pct CHECK (
    min_percentage IS NULL OR max_percentage IS NULL OR min_percentage <= max_percentage)
) ENGINE=InnoDB;

-- Purpose: attendance rules per university (one row per university).
CREATE TABLE attendance_policies (
  id                      BIGINT        NOT NULL AUTO_INCREMENT,
  university_id           BIGINT        NOT NULL,
  min_attendance_percent  DECIMAL(5,2)  NOT NULL DEFAULT 75.00,
  late_weight             DECIMAL(3,2)  NOT NULL DEFAULT 1.00 COMMENT '1.00 = Late counts as fully present',
  excused_enabled         TINYINT(1)    NOT NULL DEFAULT 1 COMMENT 'If 1, EXCUSED sessions are excluded from the total',
  updated_at              DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_att_policy_university (university_id),
  CONSTRAINT fk_att_policy_university FOREIGN KEY (university_id)
    REFERENCES universities (id) ON DELETE CASCADE,
  CONSTRAINT ck_att_policy_pct CHECK (min_attendance_percent BETWEEN 0 AND 100),
  CONSTRAINT ck_att_policy_late CHECK (late_weight BETWEEN 0 AND 1)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 2. STUDENTS AND AUTHENTICATION
-- ---------------------------------------------------------------------

-- Purpose: the Student account (credentials live here; password_hash only).
CREATE TABLE students (
  id                          BIGINT        NOT NULL AUTO_INCREMENT,
  university_id               BIGINT        NOT NULL,
  department_id               BIGINT        NULL,
  degree_program_id           BIGINT        NULL,
  grading_scale_id            BIGINT        NULL COMMENT 'NULL = university default scale',
  registration_id             VARCHAR(40)   NOT NULL,
  full_name                   VARCHAR(150)  NOT NULL,
  email                       VARCHAR(255)  NOT NULL,
  password_hash               VARCHAR(100)  NOT NULL COMMENT 'BCrypt hash only. Never plaintext.',
  email_verified              TINYINT(1)    NOT NULL DEFAULT 0,
  enrollment_verified         TINYINT(1)    NOT NULL DEFAULT 0 COMMENT 'Always 0 in MVP: enrollment is self-declared',
  timezone                    VARCHAR(50)   NOT NULL DEFAULT 'Asia/Karachi' COMMENT 'IANA zone name',
  target_cgpa                 DECIMAL(3,2)  NULL,
  email_notifications_enabled TINYINT(1)    NOT NULL DEFAULT 0,
  is_active                   TINYINT(1)    NOT NULL DEFAULT 1,
  last_login_at               DATETIME(3)   NULL,
  created_at                  DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at                  DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_students_email (email),
  UNIQUE KEY uq_students_univ_regid (university_id, registration_id),
  KEY ix_students_department (department_id),
  CONSTRAINT fk_students_university FOREIGN KEY (university_id)
    REFERENCES universities (id) ON DELETE RESTRICT,
  CONSTRAINT fk_students_department FOREIGN KEY (department_id)
    REFERENCES departments (id) ON DELETE SET NULL,
  CONSTRAINT fk_students_program FOREIGN KEY (degree_program_id)
    REFERENCES degree_programs (id) ON DELETE SET NULL,
  CONSTRAINT fk_students_scale FOREIGN KEY (grading_scale_id)
    REFERENCES grading_scales (id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- Purpose: single-use email-verification and password-reset tokens (hash stored).
CREATE TABLE auth_tokens (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  student_id  BIGINT       NOT NULL,
  token_hash  CHAR(64)     NOT NULL COMMENT 'SHA-256 hex of the raw token',
  token_type  ENUM('EMAIL_VERIFICATION','PASSWORD_RESET') NOT NULL,
  expires_at  DATETIME(3)  NOT NULL,
  used_at     DATETIME(3)  NULL,
  created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_auth_tokens_hash (token_hash),
  KEY ix_auth_tokens_student_type (student_id, token_type),
  CONSTRAINT fk_auth_tokens_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 3. ACADEMIC MANAGEMENT (all student-owned)
-- ---------------------------------------------------------------------

-- Purpose: a student's own semester (term).
CREATE TABLE semesters (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  student_id       BIGINT       NOT NULL,
  name             VARCHAR(80)  NOT NULL,
  semester_number  TINYINT      NULL,
  start_date       DATE         NOT NULL,
  end_date         DATE         NOT NULL,
  target_gpa       DECIMAL(3,2) NULL,
  is_current       TINYINT(1)   NOT NULL DEFAULT 0,
  created_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_semesters_student_name (student_id, name),
  KEY ix_semesters_student_current (student_id, is_current),
  CONSTRAINT fk_semesters_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT ck_semesters_dates CHECK (end_date >= start_date)
) ENGINE=InnoDB;

-- Purpose: a course a student takes in a semester (there is no shared catalog).
CREATE TABLE courses (
  id                      BIGINT        NOT NULL AUTO_INCREMENT,
  student_id              BIGINT        NOT NULL,
  semester_id             BIGINT        NOT NULL,
  course_code             VARCHAR(30)   NOT NULL,
  title                   VARCHAR(150)  NOT NULL,
  credit_hours            DECIMAL(3,1)  NOT NULL,
  instructor_name         VARCHAR(100)  NULL,
  expected_total_sessions SMALLINT      NULL COMMENT 'Needed for max-allowable-absences',
  min_attendance_percent  DECIMAL(5,2)  NULL COMMENT 'NULL = use university attendance policy',
  status                  ENUM('ACTIVE','COMPLETED','WITHDRAWN','INCOMPLETE') NOT NULL DEFAULT 'ACTIVE',
  repeat_of_course_id     BIGINT        NULL,
  color                   CHAR(7)       NULL COMMENT '#RRGGBB for UI',
  created_at              DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at              DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_courses_semester_code (semester_id, course_code),
  KEY ix_courses_student (student_id),
  KEY ix_courses_student_status (student_id, status),
  CONSTRAINT fk_courses_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT fk_courses_semester FOREIGN KEY (semester_id)
    REFERENCES semesters (id) ON DELETE CASCADE,
  CONSTRAINT fk_courses_repeat FOREIGN KEY (repeat_of_course_id)
    REFERENCES courses (id) ON DELETE SET NULL,
  CONSTRAINT ck_courses_credit CHECK (credit_hours > 0 AND credit_hours <= 12),
  CONSTRAINT ck_courses_sessions CHECK (expected_total_sessions IS NULL OR expected_total_sessions > 0)
) ENGINE=InnoDB;

-- Purpose: marks entered for individual assessments (midterm, project, ...).
CREATE TABLE assessment_items (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  course_id       BIGINT        NOT NULL,
  title           VARCHAR(150)  NOT NULL,
  category        ENUM('ASSIGNMENT','QUIZ','MIDTERM','FINAL','PROJECT','LAB','OTHER') NOT NULL DEFAULT 'OTHER',
  weight_percent  DECIMAL(5,2)  NOT NULL DEFAULT 0,
  marks_obtained  DECIMAL(7,2)  NULL,
  total_marks     DECIMAL(7,2)  NOT NULL,
  created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_assessment_course (course_id),
  CONSTRAINT fk_assessment_course FOREIGN KEY (course_id)
    REFERENCES courses (id) ON DELETE CASCADE,
  CONSTRAINT ck_assessment_total CHECK (total_marks > 0),
  CONSTRAINT ck_assessment_obtained CHECK (marks_obtained IS NULL OR (marks_obtained >= 0 AND marks_obtained <= total_marks)),
  CONSTRAINT ck_assessment_weight CHECK (weight_percent BETWEEN 0 AND 100)
) ENGINE=InnoDB;

-- Purpose: final grade of a course (1:1). Grade points come from grade_mappings.
CREATE TABLE course_results (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  course_id         BIGINT        NOT NULL,
  grade_mapping_id  BIGINT        NULL,
  percentage        DECIMAL(5,2)  NULL,
  is_final          TINYINT(1)    NOT NULL DEFAULT 0,
  updated_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_results_course (course_id),
  CONSTRAINT fk_results_course FOREIGN KEY (course_id)
    REFERENCES courses (id) ON DELETE CASCADE,
  CONSTRAINT fk_results_mapping FOREIGN KEY (grade_mapping_id)
    REFERENCES grade_mappings (id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 4. ATTENDANCE
-- ---------------------------------------------------------------------

-- Purpose: one class meeting for one course and its status (session == record).
CREATE TABLE attendance_sessions (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  student_id          BIGINT       NOT NULL,
  course_id           BIGINT       NOT NULL,
  session_date        DATE         NOT NULL,
  session_number      TINYINT      NOT NULL DEFAULT 1 COMMENT '2+ for a second meeting the same day (e.g. lab)',
  status              ENUM('PRESENT','ABSENT','LATE','EXCUSED') NOT NULL,
  source              ENUM('MANUAL','ORACLE_CMS','ELEARNING','IMPORT') NOT NULL DEFAULT 'MANUAL',
  external_id         VARCHAR(100) NULL,
  is_manually_edited  TINYINT(1)   NOT NULL DEFAULT 0,
  note                VARCHAR(255) NULL,
  created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_attendance_course_date (course_id, session_date, session_number),
  UNIQUE KEY uq_attendance_external (student_id, source, external_id),
  KEY ix_attendance_student_date (student_id, session_date),
  CONSTRAINT fk_attendance_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT fk_attendance_course FOREIGN KEY (course_id)
    REFERENCES courses (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 5. ASSIGNMENTS, PERSONAL TASKS, QUIZZES
-- ---------------------------------------------------------------------

-- Purpose: academic assignments (feed the Priority Queue).
-- due_at is NULL for assignments without a deadline. OVERDUE is never stored.
CREATE TABLE assignments (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  student_id          BIGINT       NOT NULL,
  course_id           BIGINT       NOT NULL,
  title               VARCHAR(200) NOT NULL,
  description         TEXT         NULL,
  assigned_date       DATE         NULL,
  due_at              DATETIME(3)  NULL,
  importance          ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  status              ENUM('PENDING','IN_PROGRESS','COMPLETED') NOT NULL DEFAULT 'PENDING',
  completed_at        DATETIME(3)  NULL,
  reference_link      VARCHAR(500) NULL,
  source              ENUM('MANUAL','ORACLE_CMS','ELEARNING','IMPORT') NOT NULL DEFAULT 'MANUAL',
  external_id         VARCHAR(100) NULL,
  is_manually_edited  TINYINT(1)   NOT NULL DEFAULT 0,
  created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_assignments_external (student_id, source, external_id),
  KEY ix_assignments_student_status_due (student_id, status, due_at),
  KEY ix_assignments_course (course_id),
  CONSTRAINT fk_assignments_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT fk_assignments_course FOREIGN KEY (course_id)
    REFERENCES courses (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Purpose: non-academic tasks (feed the Priority Queue).
CREATE TABLE personal_tasks (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  student_id    BIGINT       NOT NULL,
  title         VARCHAR(200) NOT NULL,
  description   TEXT         NULL,
  due_at        DATETIME(3)  NULL,
  importance    ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  status        ENUM('PENDING','IN_PROGRESS','COMPLETED') NOT NULL DEFAULT 'PENDING',
  completed_at  DATETIME(3)  NULL,
  created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_tasks_student_status_due (student_id, status, due_at),
  CONSTRAINT fk_tasks_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Purpose: quiz tracking (dedicated list; NEVER enters the Priority Queue).
CREATE TABLE quizzes (
  id                  BIGINT        NOT NULL AUTO_INCREMENT,
  student_id          BIGINT        NOT NULL,
  course_id           BIGINT        NOT NULL,
  title               VARCHAR(200)  NOT NULL,
  scheduled_at        DATETIME(3)   NULL,
  deadline_at         DATETIME(3)   NULL,
  marks_obtained      DECIMAL(7,2)  NULL,
  total_marks         DECIMAL(7,2)  NULL,
  attempt_number      TINYINT       NOT NULL DEFAULT 1,
  notes               VARCHAR(500)  NULL,
  source              ENUM('MANUAL','ORACLE_CMS','ELEARNING','IMPORT') NOT NULL DEFAULT 'MANUAL',
  external_id         VARCHAR(100)  NULL,
  is_manually_edited  TINYINT(1)    NOT NULL DEFAULT 0,
  created_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_quizzes_external (student_id, source, external_id),
  KEY ix_quizzes_student_scheduled (student_id, scheduled_at),
  KEY ix_quizzes_course (course_id),
  CONSTRAINT fk_quizzes_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT fk_quizzes_course FOREIGN KEY (course_id)
    REFERENCES courses (id) ON DELETE CASCADE,
  CONSTRAINT ck_quizzes_marks CHECK (
    (marks_obtained IS NULL AND total_marks IS NULL)
    OR (total_marks IS NOT NULL AND total_marks > 0 AND marks_obtained IS NOT NULL
        AND marks_obtained >= 0 AND marks_obtained <= total_marks)),
  CONSTRAINT ck_quizzes_attempt CHECK (attempt_number >= 1)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 6. HABITS AND FITNESS
-- ---------------------------------------------------------------------

-- Purpose: a recurring personal habit (predefined categories or CUSTOM).
CREATE TABLE habits (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  student_id        BIGINT        NOT NULL,
  name              VARCHAR(100)  NOT NULL,
  category          ENUM('STUDYING','READING','EXERCISE','SLEEP','WATER','MEDITATION','CODING','CUSTOM') NOT NULL DEFAULT 'CUSTOM',
  frequency         ENUM('DAILY','WEEKLY_TARGET') NOT NULL DEFAULT 'DAILY',
  target_per_week   TINYINT       NULL COMMENT 'Required when frequency = WEEKLY_TARGET (1-7)',
  daily_goal_value  DECIMAL(8,2)  NULL COMMENT 'e.g. 8 glasses, 30 minutes',
  unit              VARCHAR(20)   NULL,
  reminder_time     TIME          NULL COMMENT 'Local time of the student timezone',
  is_active         TINYINT(1)    NOT NULL DEFAULT 1,
  created_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_habits_student_name (student_id, name),
  CONSTRAINT fk_habits_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT ck_habits_target CHECK (target_per_week IS NULL OR target_per_week BETWEEN 1 AND 7),
  CONSTRAINT ck_habits_goal CHECK (daily_goal_value IS NULL OR daily_goal_value > 0)
) ENGINE=InnoDB;

-- Purpose: one log per habit per local calendar date.
CREATE TABLE habit_logs (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  habit_id    BIGINT        NOT NULL,
  log_date    DATE          NOT NULL COMMENT 'Student local date',
  value       DECIMAL(8,2)  NOT NULL DEFAULT 1,
  completed   TINYINT(1)    NOT NULL DEFAULT 1,
  note        VARCHAR(255)  NULL,
  created_at  DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at  DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_habit_logs_habit_date (habit_id, log_date),
  CONSTRAINT fk_habit_logs_habit FOREIGN KEY (habit_id)
    REFERENCES habits (id) ON DELETE CASCADE,
  CONSTRAINT ck_habit_logs_value CHECK (value >= 0)
) ENGINE=InnoDB;

-- Purpose: basic workout history (not a medical/fitness suite). Tier B.
CREATE TABLE fitness_activities (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  student_id        BIGINT       NOT NULL,
  habit_id          BIGINT       NULL,
  activity_type     VARCHAR(60)  NOT NULL,
  activity_date     DATE         NOT NULL,
  duration_minutes  SMALLINT     NOT NULL,
  notes             VARCHAR(255) NULL,
  created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_fitness_student_date (student_id, activity_date),
  CONSTRAINT fk_fitness_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT fk_fitness_habit FOREIGN KEY (habit_id)
    REFERENCES habits (id) ON DELETE SET NULL,
  CONSTRAINT ck_fitness_duration CHECK (duration_minutes > 0 AND duration_minutes <= 1440)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 7. NOTIFICATIONS AND ACTIVITY HISTORY
-- ---------------------------------------------------------------------

-- Purpose: in-app and email notifications with delivery tracking.
-- dedupe_key stops the scheduler creating the same reminder twice,
-- e.g. 'ASSIGNMENT_DUE:42:2026-11-12'.
CREATE TABLE notifications (
  id                    BIGINT        NOT NULL AUTO_INCREMENT,
  student_id            BIGINT        NOT NULL,
  type                  ENUM('ASSIGNMENT_DUE','ASSIGNMENT_OVERDUE','TASK_REMINDER','QUIZ_UPCOMING','HABIT_REMINDER','SYSTEM') NOT NULL,
  title                 VARCHAR(150)  NOT NULL,
  message               VARCHAR(500)  NOT NULL,
  related_entity_type   VARCHAR(30)   NULL,
  related_entity_id     BIGINT        NULL,
  channel               ENUM('IN_APP','EMAIL') NOT NULL DEFAULT 'IN_APP',
  delivery_status       ENUM('PENDING','SENT','FAILED') NOT NULL DEFAULT 'PENDING',
  is_read               TINYINT(1)    NOT NULL DEFAULT 0,
  dedupe_key            VARCHAR(100)  NOT NULL,
  attempts              TINYINT       NOT NULL DEFAULT 0,
  failure_reason        VARCHAR(255)  NULL,
  scheduled_for         DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  sent_at               DATETIME(3)   NULL,
  created_at            DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_notifications_dedupe (student_id, channel, dedupe_key),
  KEY ix_notifications_student_read (student_id, is_read, created_at),
  KEY ix_notifications_delivery (delivery_status, channel, scheduled_for),
  CONSTRAINT fk_notifications_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Purpose: audit trail of changes (supports Undo and the Linked List/Stack showcase).
CREATE TABLE activity_history (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  student_id     BIGINT       NOT NULL,
  action         ENUM('CREATE','UPDATE','DELETE','COMPLETE') NOT NULL,
  entity_type    VARCHAR(30)  NOT NULL,
  entity_id      BIGINT       NOT NULL,
  snapshot_json  JSON         NULL COMMENT 'State before the change (used for undo)',
  created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_history_student_created (student_id, created_at),
  CONSTRAINT fk_history_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 8. INTEGRATIONS (CONDITIONAL: nothing here assumes an API exists)
-- ---------------------------------------------------------------------

-- Purpose: feasibility status of each external system per university.
-- config_json must contain NO secrets and NO student portal credentials.
CREATE TABLE integration_configs (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  university_id     BIGINT       NOT NULL,
  integration_type  ENUM('ORACLE_CMS','ELEARNING') NOT NULL,
  status            ENUM('PENDING_INVESTIGATION','NOT_AVAILABLE','IMPORT_ONLY','API_AVAILABLE','DISABLED')
                      NOT NULL DEFAULT 'PENDING_INVESTIGATION',
  access_method     ENUM('OFFICIAL_API','APPROVED_EXPORT','MANUAL_IMPORT') NULL,
  notes             TEXT         NULL,
  config_json       JSON         NULL,
  updated_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_integration_univ_type (university_id, integration_type),
  CONSTRAINT fk_integration_university FOREIGN KEY (university_id)
    REFERENCES universities (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Purpose: history of each import/synchronization run.
CREATE TABLE sync_logs (
  id                     BIGINT       NOT NULL AUTO_INCREMENT,
  student_id             BIGINT       NOT NULL,
  integration_config_id  BIGINT       NOT NULL,
  data_type              ENUM('ATTENDANCE','ASSIGNMENTS','QUIZZES') NOT NULL,
  status                 ENUM('STARTED','SUCCESS','PARTIAL','FAILED') NOT NULL DEFAULT 'STARTED',
  records_created        INT          NOT NULL DEFAULT 0,
  records_updated        INT          NOT NULL DEFAULT 0,
  records_skipped        INT          NOT NULL DEFAULT 0,
  error_message          VARCHAR(500) NULL,
  started_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  finished_at            DATETIME(3)  NULL,
  PRIMARY KEY (id),
  KEY ix_sync_student_started (student_id, started_at),
  CONSTRAINT fk_sync_student FOREIGN KEY (student_id)
    REFERENCES students (id) ON DELETE CASCADE,
  CONSTRAINT fk_sync_config FOREIGN KEY (integration_config_id)
    REFERENCES integration_configs (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- =====================================================================
-- ESSENTIAL INITIAL RECORDS (reference data only; no student data)
-- =====================================================================

INSERT INTO universities (code, name, country, email_domain, timezone)
VALUES ('SIBAU', 'Sukkur IBA University', 'Pakistan', NULL, 'Asia/Karachi');

SET @sibau := (SELECT id FROM universities WHERE code = 'SIBAU');

-- ASSUMPTION - TO BE CONFIRMED against the official university handbook:
-- This is a generic 4.0 scale used as a PLACEHOLDER so GPA calculations work.
-- Do not present it as Sukkur IBA's official policy until verified.
INSERT INTO grading_scales (university_id, name, max_grade_points, repeat_policy, is_default)
VALUES (@sibau, 'Generic 4.0 scale (PLACEHOLDER - verify)', 4.00, 'LATEST', 1);

SET @scale := (SELECT id FROM grading_scales WHERE university_id = @sibau AND is_default = 1);

INSERT INTO grade_mappings (grading_scale_id, letter_grade, grade_points, min_percentage, max_percentage, is_pass) VALUES
  (@scale, 'A',  4.00, 90.00, 100.00, 1),
  (@scale, 'A-', 3.67, 85.00,  89.99, 1),
  (@scale, 'B+', 3.33, 80.00,  84.99, 1),
  (@scale, 'B',  3.00, 75.00,  79.99, 1),
  (@scale, 'B-', 2.67, 70.00,  74.99, 1),
  (@scale, 'C+', 2.33, 65.00,  69.99, 1),
  (@scale, 'C',  2.00, 60.00,  64.99, 1),
  (@scale, 'C-', 1.67, 55.00,  59.99, 1),
  (@scale, 'D',  1.00, 50.00,  54.99, 1),
  (@scale, 'F',  0.00,  0.00,  49.99, 0);

-- ASSUMPTION - TO BE CONFIRMED: common defaults, not verified university policy.
INSERT INTO attendance_policies (university_id, min_attendance_percent, late_weight, excused_enabled)
VALUES (@sibau, 75.00, 1.00, 1);

-- Integrations are NOT verified. Both start as PENDING_INVESTIGATION.
INSERT INTO integration_configs (university_id, integration_type, status, notes) VALUES
  (@sibau, 'ORACLE_CMS', 'PENDING_INVESTIGATION', 'Attendance. No official API verified. Investigate authorized access/export first.'),
  (@sibau, 'ELEARNING',  'PENDING_INVESTIGATION', 'Assignments and quizzes. No official API verified.');

-- =====================================================================
-- USEFUL QUERIES (reference for the Backend developer)
-- =====================================================================
-- Semester GPA (LATEST repeat policy is resolved in the service layer):
--   SELECT SUM(gm.grade_points * c.credit_hours) / SUM(c.credit_hours) AS gpa
--   FROM courses c
--   JOIN course_results r  ON r.course_id = c.id AND r.is_final = 1
--   JOIN grade_mappings gm ON gm.id = r.grade_mapping_id
--   WHERE c.student_id = ? AND c.semester_id = ? AND c.status IN ('ACTIVE','COMPLETED');
--
-- Attendance counts for one course:
--   SELECT status, COUNT(*) FROM attendance_sessions
--   WHERE student_id = ? AND course_id = ? GROUP BY status;
--
-- Open work items for the Priority Queue (built in Java, not ORDER BY):
--   SELECT * FROM assignments    WHERE student_id = ? AND status <> 'COMPLETED';
--   SELECT * FROM personal_tasks WHERE student_id = ? AND status <> 'COMPLETED';
