# Nexora final acceptance checklist

Run after all build patches are installed. Perform the checks through the JavaFX desktop client where possible.

1. **Environment:** start MySQL, Spring Boot, and JavaFX; `/api/v1/health` returns `UP`; Flyway v1 remains applied.
2. **Authentication:** register a fictional student, verify via local token, log in, load profile, change password, sign out, and confirm the new password works.
3. **Ownership:** register a second fictional student and verify that one student's courses, tasks and other data cannot be viewed or modified by the other.
4. **Academics:** create a semester, set it current; add 3-credit course; store grade; validate GPA / CGPA; add midterm and lab assessment items; edit and delete items.
5. **Attendance:** add present, absent, late, and excused sessions; compare percentages with configured university policy; verify absences remaining and at-risk behavior.
6. **Assignments and tasks:** add two items with different deadlines and importance; change statuses; verify completed items disappear from scheduler and overdue is derived.
7. **Scheduler:** inspect priority score and custom MinHeap demonstration; quizzes must never appear in its priority queue.
8. **Quiz/calendar:** add a quiz; verify it appears in quiz list and calendar, but not in task scheduler.
9. **Habits and notifications:** log a habit and see streak progress; confirm a due item can generate exactly one reminder per dedupe key; read and delete the notification.
10. **Analytics/dashboard:** verify counts, GPA and attendance reflect stored data and show empty states for a brand new user.
11. **DSA:** run MIN_HEAP, STACK, QUEUE, HASH_TABLE, BST, AVL_TREE, BFS, DFS, MERGE_SORT, QUICK_SORT, LINEAR_SEARCH, BINARY_SEARCH; review resulting steps.
12. **Integrations:** show pending investigation statuses; confirm no CMS/e-learning sync is misrepresented as active.
13. **Persistence:** stop and restart both apps; log in again; confirm academic data and tasks remain in MySQL.
14. **Security / validation:** unknown/expired token => 401; another student's resource => 404; duplicate registration => 409; malformed input => 400; no stack traces in API responses.

**Do not present any item as passed until verified.** Fix blocking failures before recording the demo.
