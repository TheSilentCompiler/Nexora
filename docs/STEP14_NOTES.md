# Nexora Step 14 — final integration details

This is an incremental update on top of **Step 13**, not a replacement project.

## Included

- **Profile -> Change password:** calls the existing authenticated `POST /api/v1/auth/change-password` endpoint; no password is saved by JavaFX.
- **Integrations page:** shows the student's university integration statuses from MySQL. It does **not** pretend that Oracle CMS or e-learning are connected. Manual entry remains the Phase 1 workflow.
- **Integration REST endpoints:** `GET /api/v1/integrations` and `GET /api/v1/integrations/sync-logs`; both require a valid student JWT and return the API response envelope. No import or live sync calls are created.
- **Notification classification:** upcoming assignments use `ASSIGNMENT_DUE`; past-due active assignments use `ASSIGNMENT_OVERDUE` and a stable dedupe key to avoid daily duplicates.
- **Startup helpers:** `START_BACKEND.ps1` asks for your local MySQL password and creates an in-session JWT secret; `START_FRONTEND.ps1` launches JavaFX. Run in **separate VS Code PowerShell terminals**. Neither file saves secrets to disk.

## Important constraints

- This update changes **no SQL tables** and **none of the 95 original teammate Java files**.
- Authentication tokens are held in application memory and are invalid after a backend restart if the startup script generates a fresh JWT secret. That is expected; log in again.
- Do **not** publish the local development-token logging setting. Set `NEXORA_DEV_LOG_TOKENS=false` when not testing verification.
- Source code compiles and application launch have not yet been validated on your Windows installation for this update. Compile both projects before moving on.
- Full functional and integration tests are still pending.
