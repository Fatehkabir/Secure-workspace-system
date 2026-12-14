package com.examworkspace;

import com.examworkspace.db.LocalSecretProtector;
import com.examworkspace.ide.CodeRunner;
import com.examworkspace.ide.SandboxConfiguration;
import com.examworkspace.ide.SandboxResult;
import com.examworkspace.ide.WindowsSandboxProvider;
import com.examworkspace.monitor.SecurityReadinessService;
import com.examworkspace.screenshare.ScreenShareServer;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecurityUpgradeTest {

    @Test
    void testDpapiSecretProtectionRoundTrip() {
        String secret = "SuperSecretExamDbPass!99";
        String protectedVal = LocalSecretProtector.protect(secret);
        assertTrue(LocalSecretProtector.isProtected(protectedVal));
        assertFalse(protectedVal.contains(secret));
        assertEquals(secret, LocalSecretProtector.unprotect(protectedVal));
    }

    @Test
    void testSecurityReadinessServiceLifecycle() {
        SecurityReadinessService.reset();
        assertEquals(SecurityReadinessService.Status.NOT_INITIALIZED, SecurityReadinessService.overallStatus());

        SecurityReadinessService.report(SecurityReadinessService.Component.KEYBOARD_HOOK,
                SecurityReadinessService.Status.READY, "ok");
        assertEquals(SecurityReadinessService.Status.READY, SecurityReadinessService.overallStatus());

        SecurityReadinessService.report(SecurityReadinessService.Component.BROWSER_POLICY,
                SecurityReadinessService.Status.DEGRADED, "partial");
        assertEquals(SecurityReadinessService.Status.DEGRADED, SecurityReadinessService.overallStatus());

        SecurityReadinessService.report(SecurityReadinessService.Component.FOREGROUND_MONITOR,
                SecurityReadinessService.Status.FAILED, "unavailable");
        assertEquals(SecurityReadinessService.Status.FAILED, SecurityReadinessService.overallStatus());
    }

    @Test
    void testWindowsSandboxTimeoutAndCleanup() throws Exception {
        Path workDir = Files.createTempDirectory("keystone-sb-test-");
        try {
            WindowsSandboxProvider sandbox = new WindowsSandboxProvider();
            SandboxConfiguration cfg = new SandboxConfiguration(1, 128L * 1024 * 1024, 4, 4096, true);
            SandboxResult res = sandbox.execute(
                    List.of("cmd.exe", "/c", "ping -n 10 127.0.0.1 >nul"),
                    workDir, "", Map.of(), cfg, new CodeRunner.RunHandle());
            assertTrue(res.timedOut(), "Long-running process should time out");
        } finally {
            Files.deleteIfExists(workDir);
        }
    }

    @Test
    void testScreenShareServerTokenAuthentication() throws Exception {
        ScreenShareServer server = new ScreenShareServer(0, "room-secret-token");
        server.start();
        try {
            int port = server.getPort();
            // Unauthorized client (wrong token) should be rejected
            try (Socket bad = new Socket("127.0.0.1", port);
                 DataOutputStream dos = new DataOutputStream(bad.getOutputStream())) {
                dos.writeUTF("wrong-token");
                dos.flush();
                Thread.sleep(150);
                assertEquals(0, server.clientCount());
            }

            // Authorized client (matching token) should be accepted
            try (Socket good = new Socket("127.0.0.1", port);
                 DataOutputStream dos = new DataOutputStream(good.getOutputStream())) {
                dos.writeUTF("room-secret-token");
                dos.flush();
                Thread.sleep(150);
                assertEquals(1, server.clientCount());
            }
        } finally {
            server.stop();
        }
    }
}
