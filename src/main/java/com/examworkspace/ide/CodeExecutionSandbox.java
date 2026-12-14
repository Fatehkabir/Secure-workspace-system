package com.examworkspace.ide;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Abstraction for executing untrusted student compiler/interpreter processes
 * with resource limits, restricted environment variables, and guaranteed cleanup.
 */
public interface CodeExecutionSandbox {

    SandboxResult execute(
            List<String> command,
            Path workDir,
            String stdinText,
            Map<String, String> extraEnv,
            SandboxConfiguration config,
            CodeRunner.RunHandle handle) throws Exception;
}
