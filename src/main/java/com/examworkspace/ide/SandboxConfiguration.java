package com.examworkspace.ide;

/**
 * Resource and isolation limits for a single untrusted student code execution.
 */
public record SandboxConfiguration(
        int timeoutSeconds,
        long maxMemoryBytes,
        int maxActiveProcesses,
        int maxOutputBytes,
        boolean restrictEnvironment) {

    public static SandboxConfiguration defaults(int timeoutSeconds) {
        return new SandboxConfiguration(
                Math.max(1, timeoutSeconds),
                256L * 1024L * 1024L, // 256 MB per-process memory cap
                8,                    // max active processes in job
                CodeRunner.MAX_OUTPUT_BYTES,
                true
        );
    }
}
