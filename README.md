# Keystone — Secure Exam Workspace

> **A self-hosted Windows desktop workspace for automated exam monitoring, OS & browser lockdown, offline-resilient proctoring, LAN screen sharing, and an integrated 5-language Code IDE — with zero cloud fees or webcam surveillance.**

![Java 25](https://img.shields.io/badge/Java-25%20%2F%2026-2563EB?style=flat-square&logo=openjdk&logoColor=white)
![JavaFX 26](https://img.shields.io/badge/JavaFX-26.0.2-059669?style=flat-square)
![RichTextFX](https://img.shields.io/badge/RichTextFX-0.11.7-D97706?style=flat-square)
![PostgreSQL & H2](https://img.shields.io/badge/DB-PostgreSQL%2016%20%7C%20H2-336791?style=flat-square)
![Tests](https://img.shields.io/badge/JUnit%205-82%2F82%20Passing-10B981?style=flat-square)
![Platform](https://img.shields.io/badge/Platform-Windows%2010%2F11-0078D6?style=flat-square)

Developed as our **CSE 3200: System Development Project** at the **Department of Computer Science and Engineering, Khulna University of Engineering & Technology (KUET)** by **Shafkat Hossain Britto (2207071)** and **Fateh Kabir (2207079)**, under the supervision of **Dr. Sk. Imran Hossain**.

---

## Live Workspace Preview

| Teacher Console Sign-In (Dark / Light Fluent) | Live Proctoring Monitor & Remote Unlock |
| :---: | :---: |
| ![Teacher Console Sign-In](docs/screenshots/login-dark.png) | ![Live Monitor](docs/screenshots/teacher-monitor.png) |

| Live Roster (Active & Disconnected) & ZIP Exports | Built-In 5-Language Offline Code IDE |
| :---: | :---: |
| ![Roster and Submissions](docs/screenshots/roster-submissions.png) | ![Student Code IDE](docs/screenshots/student-code-ide.png) |

---

## System Architecture

```mermaid
flowchart LR
    subgraph T["Teacher Console (Single Modular JAR)"]
        T1["Room & Policy Controller<br/>OAuth · Schedules · App/URL Allowlists"]
        T2["Live Monitor & Grading<br/>2s Polling · Unlock Codes · Bulk ZIP"]
        T3["LAN Broadcast & Beacon<br/>TCP :8766 · UDP Auto-Discovery"]
    end

    subgraph D["Persistence & Discovery"]
        D1["PostgreSQL 16 (Primary)<br/>10 Tables · DB Clock Sync · 40–80+ PCs"]
        D2["Embedded H2 (Fallback)<br/>Zero-Config · 10–20 PCs · Identical DDL"]
        D3["UDP LAN Discovery<br/>Zero-IP Student Onboarding"]
    end

    subgraph S["Student Workstations (1..N)"]
        S1["4-Layer Security Agent<br/>Win32 Hook · 1s Path Guard · Incognito Block"]
        S2["Answer Sheet & Code IDE<br/>DOCX Autosave · RichTextFX 5-Lang IDE"]
        S3["Offline Queue & Stream Viewer<br/>Local JSON Sync · Disk Lock · TCP Viewer"]
    end

    T1 <-->|"JDBC"| D1
    T2 <-->|"JDBC"| D1
    D1 <-->|"JDBC"| S1
    D1 <-->|"JDBC"| S2
    T3 -->|"UDP"| D3 -->|"Auto-IP"| S3
    T3 ==>|"Direct LAN TCP :8766 (~4 FPS JPEG)"| S3
```

---

## Feature-by-Feature Code Map (How Everything Works)

Every major feature below explains **how it works under the hood** and links directly to its **source, UI, and test files**.

### 1. Authentication, Google OAuth & Role Separation
Teachers sign in with salted PBKDF2 credentials or optional Google OAuth desktop flow; students authenticate with roll number and display name to enter scheduled rooms.
- **Core Services:**
  - [AuthService.java](src/main/java/com/examworkspace/auth/AuthService.java) — Teacher signup, login, and credential verification.
  - [StudentAuthService.java](src/main/java/com/examworkspace/auth/StudentAuthService.java) — Student authentication and profile lookup.
  - [PasswordHasher.java](src/main/java/com/examworkspace/auth/PasswordHasher.java) — Salted PBKDF2 password hashing and constant-time verification.
  - [GoogleSignIn.java](src/main/java/com/examworkspace/auth/GoogleSignIn.java) — Optional Google OAuth 2.0 loopback browser sign-in flow (`google-oauth.properties`).
- **UI Views:**
  - [LoginView.java](src/main/java/com/examworkspace/ui/LoginView.java), [RegisterView.java](src/main/java/com/examworkspace/ui/RegisterView.java), [GoogleConnectDialog.java](src/main/java/com/examworkspace/ui/GoogleConnectDialog.java)
  - [StudentEntryView.java](src/main/java/com/examworkspace/ui/StudentEntryView.java), [StudentLoginView.java](src/main/java/com/examworkspace/ui/StudentLoginView.java), [StudentRegisterView.java](src/main/java/com/examworkspace/ui/StudentRegisterView.java), [AuthLayout.java](src/main/java/com/examworkspace/ui/AuthLayout.java)

---

### 2. Dual-Engine Persistence (PostgreSQL / H2) & UDP LAN Discovery
On startup, Keystone reads `~/.examworkspace/db.properties` and connects to PostgreSQL 16 (scaling cleanly to 40–80+ lab PCs). If no external server is configured, it transparently falls back to embedded **H2** (`AUTO_SERVER` TCP mode) using the exact same 10-table schema. Active-presence timestamps use `SELECT CURRENT_TIMESTAMP` from the database server so PC clock drift never causes roster flickering.
- **Database & Discovery:**
  - [Database.java](src/main/java/com/examworkspace/db/Database.java) — Dual PostgreSQL/H2 connection factory, portable 10-table DDL bootstrap, `ON DELETE CASCADE` room cleanup, and `currentDbTime()`.
  - [DataAccessException.java](src/main/java/com/examworkspace/db/DataAccessException.java) — Unified persistence exception wrapper.
  - [LanDiscoveryService.java](src/main/java/com/examworkspace/net/LanDiscoveryService.java) — Teacher UDP broadcast beacon and student LAN auto-discovery listener.
  - [ServerConfigDialog.java](src/main/java/com/examworkspace/ui/ServerConfigDialog.java) — In-app database connection & LAN discovery dialog.
- **Setup Guides:**
  - [POSTGRES_SETUP.md](POSTGRES_SETUP.md) | [DEPLOYMENT_GUIDE.md](DEPLOYMENT_GUIDE.md)

---

### 3. Exam Room Lifecycle, Scheduling & Live Roster
Teachers create timed rooms with join codes, passwords, allowed apps, and website policies. Student heartbeats maintain a live green **Connected** vs. red **Disconnected / Left** attendance roster.
- **Room Services & Models:**
  - [RoomService.java](src/main/java/com/examworkspace/room/RoomService.java) — Room creation, scheduling, join-code validation, heartbeat updates, and roster queries.
  - [StudentRoomService.java](src/main/java/com/examworkspace/room/StudentRoomService.java) — Student room joining, active membership, and policy fetching.
  - [Room.java](src/main/java/com/examworkspace/model/Room.java), [JoinableRoom.java](src/main/java/com/examworkspace/model/JoinableRoom.java), [RoomMember.java](src/main/java/com/examworkspace/model/RoomMember.java), [RoomStatus.java](src/main/java/com/examworkspace/model/RoomStatus.java), [Teacher.java](src/main/java/com/examworkspace/model/Teacher.java), [Student.java](src/main/java/com/examworkspace/model/Student.java), [AppEntry.java](src/main/java/com/examworkspace/model/AppEntry.java)
- **UI Views:**
  - [DashboardView.java](src/main/java/com/examworkspace/ui/DashboardView.java), [RoomView.java](src/main/java/com/examworkspace/ui/RoomView.java), [RoomDialogs.java](src/main/java/com/examworkspace/ui/RoomDialogs.java), [DateTimeFields.java](src/main/java/com/examworkspace/ui/DateTimeFields.java)
  - [StudentDashboardView.java](src/main/java/com/examworkspace/ui/StudentDashboardView.java), [StudentJoinDialog.java](src/main/java/com/examworkspace/ui/StudentJoinDialog.java)

---

### 4. Layer 1 — Win32 Input Guard & Fullscreen Lockdown
Installs a native Windows `WH_KEYBOARD_LL` keyboard hook via JNA (`user32.dll`) on a dedicated Win32 message-pump thread to block `Alt+Tab`, `Alt+Esc`, `Ctrl+Esc`, `Alt+F4`, and `Win` keys while preserving normal typing and code editor shortcuts. A JVM shutdown hook guarantees fail-safe release of both the keyboard hook and the Windows taskbar on exit.
- **Implementation:**
  - [SystemInputGuard.java](src/main/java/com/examworkspace/ui/SystemInputGuard.java) — Native `SetWindowsHookExW` low-level keyboard hook, fullscreen lockdown, and shutdown teardown.
  - [WindowsTaskbarHelper.java](src/main/java/com/examworkspace/ui/WindowsTaskbarHelper.java) — Hides and reliably restores the Windows taskbar during locked sessions.
- **Tests:**
  - [SystemInputGuardTest.java](src/test/java/com/examworkspace/ui/SystemInputGuardTest.java) (7 tests)

---

### 5. Layer 2 — 1-Second Foreground Process & Path Guard
Polls `GetForegroundWindow` and `GetWindowThreadProcessId` every second, resolves the **real executable path** via `ProcessHandle`, and validates it against the room's allowlist (`room_apps`) plus Keystone's own window markers — stopping students from renaming forbidden `.exe` binaries to approved names like `calc.exe`.
- **Implementation:**
  - [ForegroundMonitor.java](src/main/java/com/examworkspace/monitor/ForegroundMonitor.java) — 1-second Win32 foreground window & PID inspector.
  - [ProcessSecurityValidator.java](src/main/java/com/examworkspace/monitor/ProcessSecurityValidator.java) — Real executable path verification and anti-spoofing validator.
  - [AllowedApp.java](src/main/java/com/examworkspace/monitor/AllowedApp.java) — Allowed executable descriptor model.
  - [InstalledAppScanner.java](src/main/java/com/examworkspace/apps/InstalledAppScanner.java), [AppLauncher.java](src/main/java/com/examworkspace/apps/AppLauncher.java), [AppIdResolver.java](src/main/java/com/examworkspace/apps/AppIdResolver.java), [AppPickerDialog.java](src/main/java/com/examworkspace/ui/AppPickerDialog.java) — Scans installed Windows apps and launches approved tools cleanly.
- **Tests:**
  - [ProcessSecurityTest.java](src/test/java/com/examworkspace/ProcessSecurityTest.java) (5 tests)

---

### 6. Layers 3 & 4 — Chromium Extension/Incognito Shield & HTTPS URL Allowlist
Applies Chromium enterprise policy keys (`ExtensionInstallBlocklist=*`) across **Chrome, Edge, Brave, Vivaldi, and Opera** (restoring them on exit), audits Chromium `Preferences` JSON files to detect AI extensions specifically enabled for **incognito** windows, and inspects active browser tabs against teacher-defined HTTPS allowlists while blocking HTTP downgrades and `chrome://` / `edge://` / `file://` pages.
- **Implementation:**
  - [BrowserExtensionLockdown.java](src/main/java/com/examworkspace/browser/BrowserExtensionLockdown.java) — Multi-browser registry extension blocklist & clean restoration.
  - [IncognitoExtensionScanner.java](src/main/java/com/examworkspace/browser/IncognitoExtensionScanner.java) — Audits Chromium profile `Preferences` JSON for incognito-enabled extensions.
  - [ManagedChromeLauncher.java](src/main/java/com/examworkspace/browser/ManagedChromeLauncher.java) & [BrowserProcesses.java](src/main/java/com/examworkspace/browser/BrowserProcesses.java) — Launches managed Chrome under active tab inspection.
  - [BrowserUrlAgent.java](src/main/java/com/examworkspace/browser/BrowserUrlAgent.java), [UrlAllowlistPolicy.java](src/main/java/com/examworkspace/browser/UrlAllowlistPolicy.java), [RoomUrlPolicyService.java](src/main/java/com/examworkspace/room/RoomUrlPolicyService.java) — Per-room HTTPS domain matching and live URL enforcement.
- **Tests (44 tests across 4 suites):**
  - [WebsiteAllowlistTest.java](src/test/java/com/examworkspace/WebsiteAllowlistTest.java) (19 tests)
  - [IncognitoExtensionScannerTest.java](src/test/java/com/examworkspace/browser/IncognitoExtensionScannerTest.java) (10 tests)
  - [UrlAllowlistPolicyTest.java](src/test/java/com/examworkspace/browser/UrlAllowlistPolicyTest.java) (9 tests)
  - [BrowserExtensionLockdownTest.java](src/test/java/com/examworkspace/browser/BrowserExtensionLockdownTest.java) (6 tests)

---

### 7. 5-Second Grace Period, Evidence Capture, Lock Overlay & Offline Queue
When an unapproved app or blocked URL gains focus, Keystone shows a fair **5-second grace warning**. If the student doesn't return in time, it captures a compact multi-monitor JPEG (`~19 KB` in `175–215 ms`), writes a restart-proof local lock marker, displays the crimson **Workspace Locked** overlay (requiring 1-click teacher remote unlock or a unique 6-character code with 30s brute-force cooldown), and buffers events in local JSON if the network is unplugged — syncing automatically upon reconnect.
- **Implementation:**
  - [StudentRoomMonitor.java](src/main/java/com/examworkspace/monitor/StudentRoomMonitor.java) — Orchestrates 1s detection, 5s grace countdown, evidence capture, and lock triggers.
  - [ScreenshotCapture.java](src/main/java/com/examworkspace/monitor/ScreenshotCapture.java) — Multi-monitor `java.awt.Robot` capture & JPEG compression.
  - [ViolationStore.java](src/main/java/com/examworkspace/monitor/ViolationStore.java) & [LockStore.java](src/main/java/com/examworkspace/monitor/LockStore.java) — Database violation evidence storage, 6-char unlock codes, and lock state persistence.
  - [OfflineViolationQueue.java](src/main/java/com/examworkspace/monitor/OfflineViolationQueue.java) — Local JSON queue & automatic reconnect sync when LAN drops.
  - [SessionIdentity.java](src/main/java/com/examworkspace/monitor/SessionIdentity.java) & [RoomLookup.java](src/main/java/com/examworkspace/alerts/RoomLookup.java)
- **UI Views (with Multi-PC Polling Optimizations):**
  - [RoomMonitorPanel.java](src/main/java/com/examworkspace/ui/RoomMonitorPanel.java) — Teacher Live Monitor KPI cards, crimson lock alerts, evidence thumbnails, red disconnected roster styling, and snapshot equality guards (skips redundant UI redraws).
  - [StudentRoomView.java](src/main/java/com/examworkspace/ui/StudentRoomView.java) — Student room portal, lock overlay, deduplicated heartbeat loop (`-25%` DB load), and allowed app/website cards.
- **Tests:**
  - [SecureWorkspaceSystemTest.java](src/test/java/com/examworkspace/SecureWorkspaceSystemTest.java) (11 end-to-end tests)

---

### 8. Integrated Answer Sheet (DOCX) & 5-Language Offline Code IDE
Students switch smoothly inside the locked room between a formatted **DOCX Written Answer Sheet** (5-second local autosave) and a **VS Code-style 5-language Code IDE** (**Java, Python, C, C++, JavaScript**) powered by **RichTextFX**. Code compiles and runs silently via hidden `ProcessBuilder` (zero `cmd.exe` flash so `ForegroundMonitor` never false-locks), with 15s compile / 10s run timeouts, 256 KB output cap, and full descendant process-tree kill. Teachers preview both `.docx` and source code inline or export the entire room in one ZIP.
- **IDE Engine & Submissions:**
  - [CodeIdePane.java](src/main/java/com/examworkspace/ui/CodeIdePane.java) — RichTextFX `CodeArea` with line numbers, matching/auto-closing brackets, caret-anchored autocomplete popup, custom stdin, and output console.
  - [SyntaxHighlighter.java](src/main/java/com/examworkspace/ide/SyntaxHighlighter.java) — Pure-Java multi-language lexer supporting VS Code Dark+ and Light+ token palettes.
  - [CodeCompletionEngine.java](src/main/java/com/examworkspace/ide/CodeCompletionEngine.java) — 100% offline autocomplete (keywords, stdlib member hints after `.` / `::` / `->`, snippets like `sout`/`fori`/`cout`, and live local identifiers).
  - [CodeRunner.java](src/main/java/com/examworkspace/ide/CodeRunner.java) & [CodeLanguage.java](src/main/java/com/examworkspace/ide/CodeLanguage.java) — Toolchain auto-detection, hidden execution, stdin piping, timeout & process-tree termination.
  - [ExamEditorPanel.java](src/main/java/com/examworkspace/ui/ExamEditorPanel.java) — Segmented switcher between DOCX editor and Code IDE with 5s draft autosave.
  - [SubmissionService.java](src/main/java/com/examworkspace/submission/SubmissionService.java) & [SubmissionPanel.java](src/main/java/com/examworkspace/ui/SubmissionPanel.java) — Native DOCX/source submission persistence, inline teacher preview, and bulk ZIP export.
- **Tests (13 tests across 2 suites):**
  - [CodeRunnerTest.java](src/test/java/com/examworkspace/ide/CodeRunnerTest.java) (8 tests)
  - [SyntaxAndCompletionTest.java](src/test/java/com/examworkspace/ide/SyntaxAndCompletionTest.java) (5 tests)

---

### 9. Non-Blocking LAN Screen Sharing (`TCP :8766`)
Teachers broadcast slides or live code directly over LAN TCP port `8766` (`[4-byte length][N-byte JPEG]` at ~4 FPS), bypassing the database completely. Each connected student gets a dedicated `ClientSession` daemon thread with a **1-slot latest-frame buffer**, so a single slow Wi-Fi laptop drops only its own stale frames and never stalls the room (`< 50 ms` for 20×16 KB burst with a stalled client).
- **Implementation:**
  - [ScreenShareServer.java](src/main/java/com/examworkspace/screenshare/ScreenShareServer.java) — Non-blocking per-client TCP frame broadcaster.
  - [ScreenCaptureBroadcaster.java](src/main/java/com/examworkspace/screenshare/ScreenCaptureBroadcaster.java) — Captures and JPEG-encodes teacher screen frames.
  - [ScreenShareClient.java](src/main/java/com/examworkspace/screenshare/ScreenShareClient.java) & [ScreenShareWindow.java](src/main/java/com/examworkspace/screenshare/ScreenShareWindow.java) — Student live stream receiver and viewer window.
  - [ScreenShareSession.java](src/main/java/com/examworkspace/screenshare/ScreenShareSession.java), [ScreenShareSessionStore.java](src/main/java/com/examworkspace/screenshare/ScreenShareSessionStore.java), [LanAddress.java](src/main/java/com/examworkspace/screenshare/LanAddress.java)
- **Tests:**
  - [ScreenShareServerTest.java](src/test/java/com/examworkspace/screenshare/ScreenShareServerTest.java) (2 concurrency tests)

---

### 10. Dual-Theme Windows 11 Fluent UI & Entry Point
Instant Dark Fluent (`#0B0F19`) and Light Fluent (`#F3F6FB`) theme switching with synchronized Windows 11 DWM title bars (`dwmapi.dll`), custom geometric Keystone emblem, and modular JPMS entry point.
- **Entry & Module Files:**
  - [ExamWorkspaceApp.java](src/main/java/com/examworkspace/ExamWorkspaceApp.java) — JavaFX application entry point.
  - [AppInfo.java](src/main/java/com/examworkspace/AppInfo.java) — Application identity and own-window title markers.
  - [module-info.java](src/main/java/module-info.java) & [pom.xml](pom.xml) — JPMS module descriptor and Maven build configuration.
- **Design System & Shell:**
  - [app.css](src/main/resources/com/examworkspace/app.css) — Complete Dark Fluent & Light Fluent stylesheet + VS Code Dark+/Light+ IDE syntax palettes.
  - [Theme.java](src/main/java/com/examworkspace/ui/Theme.java), [WindowsWindowStyler.java](src/main/java/com/examworkspace/ui/WindowsWindowStyler.java), [BrandMark.java](src/main/java/com/examworkspace/ui/BrandMark.java)
  - [AppShell.java](src/main/java/com/examworkspace/ui/AppShell.java), [StudentShell.java](src/main/java/com/examworkspace/ui/StudentShell.java), [SegmentedTabs.java](src/main/java/com/examworkspace/ui/SegmentedTabs.java), [Motion.java](src/main/java/com/examworkspace/ui/Motion.java), [Icons.java](src/main/java/com/examworkspace/ui/Icons.java), [Ui.java](src/main/java/com/examworkspace/ui/Ui.java), [PasswordBox.java](src/main/java/com/examworkspace/ui/PasswordBox.java), [AppGlyph.java](src/main/java/com/examworkspace/ui/AppGlyph.java), [AppIconCache.java](src/main/java/com/examworkspace/ui/AppIconCache.java)

---

## Quick Start

### Prerequisites
- **Windows 10 / 11**
- **JDK 25 or JDK 26** (Maven Wrapper `mvnw.cmd` is bundled — no separate Maven install needed)
- Optional for local Code IDE languages: `python` (Python), `gcc`/`g++` (C/C++), `node` (JavaScript); Java uses your active JDK.

### Run the Application
```powershell
.\mvnw.cmd javafx:run
```
*(Zero-config embedded H2 starts automatically if no PostgreSQL `db.properties` is configured.)*

### Build & Run All 82 Automated Tests
```powershell
.\mvnw.cmd clean package
```

### Multi-PC Campus Lab Setup (PostgreSQL)
Create `C:\Users\<Username>\.examworkspace\db.properties` on the teacher/lab server PC (see [POSTGRES_SETUP.md](POSTGRES_SETUP.md) and [DEPLOYMENT_GUIDE.md](DEPLOYMENT_GUIDE.md)):
```properties
db.url=jdbc:postgresql://<TEACHER_OR_LAB_SERVER_IP>:5432/examworkspace
db.user=examuser
db.password=<STRONG_LAB_PASSWORD>
```
Student PCs on the same LAN can auto-discover the server IP via Keystone's built-in **LAN Discovery** dialog (`UDP` beacon).

---

## Automated Verification Summary (82 / 82 Passing)

| Test Suite | Subsystem | Tests |
| :--- | :--- | :---: |
| [WebsiteAllowlistTest.java](src/test/java/com/examworkspace/WebsiteAllowlistTest.java) | Browser URL allowlist & wildcard edge cases | 19 |
| [SecureWorkspaceSystemTest.java](src/test/java/com/examworkspace/SecureWorkspaceSystemTest.java) | End-to-end DB, DOCX, screenshots & offline sync | 11 |
| [IncognitoExtensionScannerTest.java](src/test/java/com/examworkspace/browser/IncognitoExtensionScannerTest.java) | Chromium `Preferences` JSON incognito audit | 10 |
| [UrlAllowlistPolicyTest.java](src/test/java/com/examworkspace/browser/UrlAllowlistPolicyTest.java) | HTTPS enforcement & internal-page blocking | 9 |
| [CodeRunnerTest.java](src/test/java/com/examworkspace/ide/CodeRunnerTest.java) | Multi-language execution, stdin & timeout kill | 8 |
| [SystemInputGuardTest.java](src/test/java/com/examworkspace/ui/SystemInputGuardTest.java) | Win32 keyboard hook & lockdown lifecycle | 7 |
| [BrowserExtensionLockdownTest.java](src/test/java/com/examworkspace/browser/BrowserExtensionLockdownTest.java) | Multi-browser extension blocklist & restore | 6 |
| [ProcessSecurityTest.java](src/test/java/com/examworkspace/ProcessSecurityTest.java) | Executable path validation & anti-spoofing | 5 |
| [SyntaxAndCompletionTest.java](src/test/java/com/examworkspace/ide/SyntaxAndCompletionTest.java) | Multi-language lexer & offline IntelliSense | 5 |
| [ScreenShareServerTest.java](src/test/java/com/examworkspace/screenshare/ScreenShareServerTest.java) | Non-blocking TCP broadcast with stalled client | 2 |
| **Total** | **10 JUnit 5 Suites — 0 Failures, 0 Errors** | **82** |

---

## Team & Academic Attribution

- **Shafkat Hossain Britto** (`2207071`) — Dual PostgreSQL/H2 persistence, UDP LAN discovery, Auth/OAuth, Dual-Theme Fluent UI & DWM chrome, Answer Sheet, RichTextFX Code IDE & ZIP exports.
- **Fateh Kabir** (`2207079`) — Win32 `WH_KEYBOARD_LL` guard, `ForegroundMonitor`, Chromium/Incognito shield, HTTPS URL policy, offline violation queue & non-blocking TCP screen sharing.
- **Supervisor:** Dr. Sk. Imran Hossain, Professor, Dept. of CSE, KUET.
