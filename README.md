# Nexora — Student Progress Management (MVP)

Nexora is a student-only desktop application built for a Data Structures & Algorithms course. It uses a JavaFX client, Spring Boot REST API, and MySQL. The JavaFX client never connects directly to the database.

## Project layout

- `Backened/` — Spring Boot API. **This spelling is intentional** and matches the existing project directory.
- `Frontend/` — JavaFX desktop application.
- `Backened/src/main/resources/db/migration/V1__init_schema.sql` — Flyway migration for the MySQL schema.
- `Backened/Academic Progress`, `Backened/Attendance`, etc. — original teammate Java SE source files preserved as historical reference; not directly compiled by Maven.
- `docs/` — build notes and testing checklist.

## Prerequisites

Java 25 is installed on the primary development Windows machine; the project compiles with `--release 21` for portability. MySQL 8.x must be running. Maven is launched with the **provided Maven Wrapper**. Use VS Code's integrated **PowerShell** terminal.

Create an empty `nexora` database once; Flyway applies the schema during Spring Boot startup. Do not import the V1 SQL manually after Flyway has applied it.

## Start locally (two VS Code PowerShell terminals)

1. Terminal A:

   ```powershell
   Set-Location "D:\3rd semester\dsa\Nexora"
   powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\START_BACKEND.ps1"
   ```

   Type your local MySQL password when prompted. The backend will start on `http://localhost:8080` and remain running. The script generates a per-run JWT secret and enables verification token logging **only for local development**. Use an environment-managed stable JWT secret for deployed environments and disable development token logging.

2. Terminal B:

   ```powershell
   Set-Location "D:\3rd semester\dsa\Nexora"
   powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\START_FRONTEND.ps1"
   ```

3. Sign in through the JavaFX app. Its API base URL is set in `Frontend/src/main/resources/config.properties`.

Stop either process with `Ctrl+C` in its terminal. Neither script stores database passwords or tokens to disk.

## Build only

```powershell
Set-Location "D:\3rd semester\dsa\Nexora\Backened"
.\mvnw.cmd clean compile
Set-Location "D:\3rd semester\dsa\Nexora\Frontend"
.\mvnw.cmd clean compile
```

## Implemented source modules (subject to final testing)

Student registration, verification, JWT login, profile, semesters, courses, GPA/CGPA, assessments, attendance, assignments, personal tasks, scheduler based on a custom MinHeap, quizzes, habits, calendar, in-app notifications, analytics, fitness, DSA showcase, and a read-only integration-status view.

**Important:** MySQL-backed business flows and UI integration are not certified complete simply because they compile. Run the scenarios in `docs/TEST_PLAN.md` before demo or submission.

Oracle CMS and the university e-learning platform are **not live-integrated**. No official authorized API has been verified. Phase 1 remains manual-first.
