# Security Policy

## Supported Versions
Keystone `0.1.0` (Java 25, JavaFX 26, Windows 10/11 64-bit).

## Reporting a Vulnerability
Please report security issues privately to the repository maintainers rather than opening a public issue.

## Security Boundaries
Keystone provides application-level exam lockdown, Windows Job Object resource limits for student code, DPAPI-encrypted local credentials and offline evidence, and token-authenticated LAN screen sharing. For high-stakes proctored environments, pair Keystone with Windows Assigned Access / AppLocker and network-level firewall/proxy rules.
