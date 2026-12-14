# Privacy and Data Retention Policy

## Data Collected
- **Identity**: Display name, username, and roll number.
- **Exam Work**: Written `.docx` answers and source code submissions stored in `exam_submissions`.
- **Violation Evidence**: Foreground process name/path, timestamp, and a single screenshot captured only when a violation is triggered after the grace period. Keystone does **not** perform continuous webcam or background screen recording.

## Protection & Retention
- **Local Offline Queue**: Protected with Windows DPAPI encryption (`OfflineViolationQueue`).
- **Local Drafts**: Automatically deleted when the student leaves the room or closes the app (`SubmissionService.cleanupStudentLocalWorkspace`).
- **Retention**: Teachers/administrators can purge expired violation evidence via `ViolationStore.purgeExpiredViolations(retentionDays)`.
