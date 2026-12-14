package com.examworkspace.ide;

/**
 * Outcome of executing a command inside {@link CodeExecutionSandbox}.
 */
public record SandboxResult(
        int exitCode,
        boolean timedOut,
        boolean cancelled,
        long durationMs,
        String stdout,
        String stderr,
        boolean jobObjectApplied) {
}
