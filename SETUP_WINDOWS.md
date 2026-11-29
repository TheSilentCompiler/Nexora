# Nexora — Windows Setup Guide

This guide is intended for a **new Windows computer** with access to MySQL. The `Backened` folder spelling is deliberate.

## Prerequisites

- Windows with PowerShell and VS Code (or another code editor).
- JDK **21 or newer** installed. `java -version` should work in a new terminal. The project currently compiles with Java `--release 21` and was developed with JDK 25.
- MySQL Server 8.x running locally, with an account allowed to create/modify the `nexora` database.
- Network access for Maven Wrapper to obtain dependencies on first run.
- Git only if cloning from GitHub; Maven global installation is **not required**.

## 1. Get the source

Clone the repository to a convenient folder or extract the submitted source ZIP. Open the **Nexora** folder in VS Code. Do not change the internal folder names `Backened` or `Frontend`.

## 2. Create an empty MySQL database

Connect using MySQL Workbench and run:

```sql
CREATE DATABASE IF NOT EXISTS nexora;
```

**Do not manually execute** `V1__init_schema.sql` or `V2__quiz_completion.sql` on a new database: Spring Boot runs Flyway migrations automatically. The 13-table ERD proposal is not the schema used by this build.

## 3. Run the backend

In a PowerShell terminal opened at the Nexora repository root:

```powershell
powershell -ExecutionPolicy Bypass -File .\START_BACKEND.ps1
```

When prompted, provide the MySQL password for your local MySQL account (`root` by default). The script keeps the password in the process environment; it does not write it to source files. It generates a JWT signing key for the current session. The backend listens at `http://localhost:8080`.

If your MySQL username is different from root, set it first in that terminal:

```powershell
$env:NEXORA_DB_USER = "your_mysql_user"
```

The startup script enables auth token logging for **local classroom testing only**; do not expose logs or enable this setting in a real deployment. Do not commit any real database password or JWT secret.

## 4. Run the frontend

Open a **second** PowerShell terminal in the repository root. Leave the backend running:

```powershell
powershell -ExecutionPolicy Bypass -File .\START_FRONTEND.ps1
```

JavaFX should open a desktop window. Register a student account and follow the local verification flow shown in the backend terminal, or log in using an account already present in the local database.

## 5. Build and test (separately)

```powershell
Set-Location .\Backened
.\mvnw.cmd clean test
Set-Location ..\Frontend
.\mvnw.cmd clean compile
```

A `BUILD SUCCESS` output means these build checks passed; it does not replace manual UI testing. See `docs/TEST_PLAN.md` for more.

## 6. Stop the application

Press `Ctrl+C` in each running terminal. The MySQL database remains on disk. A backend restart generates a new JWT secret unless `NEXORA_JWT_SECRET` is set explicitly, so prior login tokens might need a fresh login.

## Architecture (short)

JavaFX frontend → Spring Boot REST API (localhost:8080) → MySQL. Active compiled code resides in `Backened/src/main/java` and `Frontend/src/main/java`. Custom DSA features include a task MinHeap, course lookup Hash Table, attendance undo Stack, and notification Queue.

## Known limits

University CMS/eLearning imports are not connected (manual-first MVP). The program is designed for local classroom use, not hardened production deployment. User content and accounts are stored in the local MySQL database, not within the repository.
