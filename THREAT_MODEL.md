# Keystone — Threat Model

## Assets
1. **Exam Integrity**: Preventing unauthorized apps, websites, AI assistants, and collaboration during exams.
2. **Database & Credentials**: PostgreSQL credentials, teacher/student password hashes, room passwords, unlock codes.
3. **Student Privacy & Evidence**: Violation screenshots, student roll numbers, and submitted answers/code.
4. **Availability**: Teacher PC and Student PCs must remain responsive against fork bombs, memory exhaustion, and network floods.

## Threat Actors
- **Malicious / Cheating Student**: Attempts to escape fullscreen, use AI sidebars/extensions, rename prohibited executables, kill monitoring helpers, or submit resource-exhausting code.
- **LAN Observer**: Attempts to connect to `ScreenShareServer` (port `8766`) or spoof `LanDiscoveryService` (port `54320`).

## Controls & Remaining Limitations
- **Implemented**: `WH_KEYBOARD_LL` hook, `PrecisionTouchPad` suppression, `ProcessSecurityValidator` PE inspection, `ManagedChromeLauncher` + `ExtensionInstallBlocklist`, `WindowsSandboxProvider` (Job Objects), DPAPI local secret encryption, `SecurityReadinessService`, token-authenticated screen sharing.
- **Remaining OS Limitations**: A standard Windows user-mode process cannot intercept `Ctrl+Alt+Del` (SAS) or defeat an administrator-level Task Manager kill without Windows Assigned Access / AppLocker policies.
