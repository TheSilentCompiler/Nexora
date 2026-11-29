# Nexora contract extension — 18 November 2026

User-requested change: allow students to mark their own quizzes completed and reopen them.

- Schema: `quizzes.is_completed` (`TINYINT(1)`, default `0`) via Flyway V2.
- API: `PATCH /api/v1/quizzes/{id}/completion` body `{ "completed": true }` or `false`. Student JWT required; ownership checked, other students' quizzes return 404.
- Response: quiz resource includes `isCompleted` Boolean; no change to marks, `attemptNumber`, scheduling or assignment queue.
- Frontend: buttons on quiz list and toggles on assignments and personal tasks; scheduler can mark work complete.
- Pending: update the authoritative Blueprint to include this approved feature before team merge.
