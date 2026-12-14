# Keystone — Security Review & Architecture Audit

## 1. Current Architecture
Keystone is a Java 25 / JavaFX 26 Windows desktop examination platform:
- **Teacher & Student Clients**: Same binary (`Keystone.exe` / `exam-workspace-0.1.0.jar`).
- **Database Layer (`Database.java`)**: Embedded H2 (single-PC) or PostgreSQL (multi-PC LAN).
- **LAN Discovery (`LanDiscoveryService.java`)**: HMAC-signed UDP broadcast on port `54320`.
- **Lockdown & Monitoring (`SystemInputGuard.java`, `StudentRoomMonitor.java`, `ForegroundMonitor.java`)**: Win32 `WH_KEYBOARD_LL` hook, `PrecisionTouchPad` registry suppression, `OpenProcess` + `QueryFullProcessImageName` polling, `ManagedChromeLauncher` + `BrowserExtensionLockdown` + `BrowserUrlAgent`.
- **Code Execution (`CodeRunner.java`)**: Compiles and runs Java, Python, C, C++, and Node.js in an isolated `ide-run` folder with timeouts and output caps.
- **Screen Sharing (`ScreenShareServer.java`, `ScreenShareClient.java`)**: TCP JPEG frame server on port `8766`.

---

## 2. Security Boundaries & Threat Model
- **Trust Boundary 1 (Student PC OS ↔ Keystone App)**: The student has physical access to their own Windows PC. An unprivileged desktop app cannot defeat OS-level Secure Attention Sequence (`Ctrl+Alt+Del`) or kernel-level tools; OS-level Assigned Access / AppLocker is required for high-stakes exams.
- **Trust Boundary 2 (Student Code ↔ Student PC)**: Untrusted student code in the built-in IDE runs on the student's PC. Without OS-level process limits, fork bombs or memory exhaustion can hang the PC.
- **Trust Boundary 3 (Student Client ↔ Database / Screen Share)**: Direct PostgreSQL connections from student PCs expose a shared DB credential if stored in plaintext. Unauthenticated TCP screen-share sockets allow arbitrary LAN clients to connect.

---

## 3. Vulnerabilities & Weaknesses Discovered

| ID | Severity | Finding | Location | Remediation |
|----|----------|---------|----------|-------------|
| V-1 | **Critical** | Hardcoded fallback DB password (`"StrongPassword123!"`) and plaintext `db.password` in `db.properties` | `db/Database.java` | Remove hardcoded fallback; encrypt local secrets with Windows DPAPI (`Crypt32Util`); document API-tier migration. |
| V-2 | **High** | Untrusted student code lacks OS-level CPU/memory/process-count limits | `ide/CodeRunner.java` | Introduce `CodeExecutionSandbox` + `WindowsSandboxProvider` using Windows Job Objects (`KILL_ON_JOB_CLOSE`, memory/process limits) and restricted env. |
| V-3 | **High** | Unauthenticated TCP screen-share server accepts any LAN client | `screenshare/ScreenShareServer.java` | Require room-specific session token handshake, frame-size validation, max client cap, and socket timeouts. |
| V-4 | **Medium** | Mandatory lockdown failures (hook/monitor) only log without centralized readiness state | `ui/SystemInputGuard.java`, `monitor/StudentRoomMonitor.java` | Introduce `SecurityReadinessService` tracking `READY` / `DEGRADED` / `FAILED` per control. |
| V-5 | **Medium** | Offline violation screenshots stored as plaintext Base64 on disk; no retention purge | `monitor/OfflineViolationQueue.java`, `monitor/ViolationStore.java` | Encrypt offline payloads with Windows DPAPI; add configurable retention purge. |

---

## 4. Recommended Remediation & Migration Path
1. **Immediate (Implemented in this upgrade)**:
   - Remove hardcoded DB password fallback; protect `db.properties` secrets with Windows DPAPI.
   - Add `CodeExecutionSandbox` / `WindowsSandboxProvider` with Windows Job Objects.
   - Add `SecurityReadinessService` for centralized lockdown health reporting.
   - Add token authentication, frame-size limits, and client caps to `ScreenShareServer` / `ScreenShareClient`.
   - Encrypt `OfflineViolationQueue` entries with DPAPI and add `ViolationStore.purgeExpiredViolations(...)`.
2. **Long-Term Architectural Migration**:
   - Move from direct Student → PostgreSQL connections to an authenticated HTTPS/TLS application API (`Student Client → API → PostgreSQL`) so student PCs never hold database credentials.
