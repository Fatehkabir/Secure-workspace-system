package com.examworkspace.ide;

import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.BaseTSD;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Windows-hardened {@link CodeExecutionSandbox} that:
 * <ul>
 *   <li>clears inherited environment variables and passes only minimal safe paths,</li>
 *   <li>attaches the child process to a Windows Job Object with {@code KILL_ON_JOB_CLOSE},
 *       per-process memory limits, and active-process caps,</li>
 *   <li>caps stdout/stderr at {@link SandboxConfiguration#maxOutputBytes()}, and</li>
 *   <li>terminates the entire process tree on timeout, cancellation, or completion.</li>
 * </ul>
 */
public final class WindowsSandboxProvider implements CodeExecutionSandbox {

    private static final int JOB_OBJECT_LIMIT_ACTIVE_PROCESS = 0x00000008;
    private static final int JOB_OBJECT_LIMIT_PROCESS_MEMORY = 0x00000100;
    private static final int JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE = 0x00002000;
    private static final int JOB_OBJECT_EXTENDED_LIMIT_INFO_CLASS = 9;

    private interface JobKernel32 extends StdCallLibrary {
        JobKernel32 INSTANCE = Native.load("kernel32", JobKernel32.class, W32APIOptions.DEFAULT_OPTIONS);

        WinNT.HANDLE CreateJobObjectW(Pointer lpJobAttributes, String lpName);

        boolean SetInformationJobObject(WinNT.HANDLE hJob, int jobObjectInformationClass,
                                        Pointer lpJobObjectInformation, int cbJobObjectInformationLength);

        boolean AssignProcessToJobObject(WinNT.HANDLE hJob, WinNT.HANDLE hProcess);
    }

    @Override
    public SandboxResult execute(List<String> command, Path workDir, String stdinText,
                                 Map<String, String> extraEnv, SandboxConfiguration config,
                                 CodeRunner.RunHandle handle) throws Exception {
        if (workDir == null || !Files.isDirectory(workDir)) {
            throw new IllegalArgumentException("Sandbox working directory does not exist: " + workDir);
        }
        long t0 = System.currentTimeMillis();
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(workDir.toFile());

        if (config.restrictEnvironment()) {
            Map<String, String> parentEnv = Map.copyOf(pb.environment());
            pb.environment().clear();
            for (String key : List.of("PATH", "Path", "SystemRoot", "TEMP", "TMP")) {
                String val = parentEnv.get(key);
                if (val != null) {
                    pb.environment().put(key, val);
                }
            }
        }
        if (extraEnv != null && !extraEnv.isEmpty()) {
            pb.environment().putAll(extraEnv);
        }

        WinNT.HANDLE jobHandle = null;
        boolean jobApplied = false;
        Process process = pb.start();
        handle.attach(process);

        if (Platform.isWindows()) {
            jobHandle = createAndAssignJob(process, config);
            jobApplied = jobHandle != null;
        }

        try {
            BoundedCollector stdoutCollector = new BoundedCollector(process.getInputStream(), config.maxOutputBytes());
            BoundedCollector stderrCollector = new BoundedCollector(process.getErrorStream(), config.maxOutputBytes());
            Thread tOut = new Thread(stdoutCollector, "sandbox-stdout-reader");
            Thread tErr = new Thread(stderrCollector, "sandbox-stderr-reader");
            tOut.setDaemon(true);
            tErr.setDaemon(true);
            tOut.start();
            tErr.start();

            Thread tIn = new Thread(() -> {
                try (OutputStream os = process.getOutputStream()) {
                    if (stdinText != null && !stdinText.isEmpty()) {
                        os.write(stdinText.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                    }
                } catch (IOException ignored) {
                }
            }, "sandbox-stdin-writer");
            tIn.setDaemon(true);
            tIn.start();

            boolean finished = process.waitFor(config.timeoutSeconds(), TimeUnit.SECONDS);
            boolean timedOut = !finished && !handle.isCancelled();
            if (!finished) {
                killProcessTree(process);
                process.waitFor(2, TimeUnit.SECONDS);
            }

            tOut.join(1000);
            tErr.join(1000);
            int code = finished ? process.exitValue() : -1;
            long elapsed = System.currentTimeMillis() - t0;
            return new SandboxResult(code, timedOut, handle.isCancelled(), elapsed,
                    stdoutCollector.text(), stderrCollector.text(), jobApplied);
        } finally {
            if (jobHandle != null) {
                try {
                    // Closing the job handle with KILL_ON_JOB_CLOSE terminates any surviving child processes.
                    Kernel32.INSTANCE.CloseHandle(jobHandle);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static WinNT.HANDLE createAndAssignJob(Process process, SandboxConfiguration config) {
        try {
            WinNT.HANDLE job = JobKernel32.INSTANCE.CreateJobObjectW(null, null);
            if (job == null) {
                return null;
            }
            WinNT.HANDLE procHandle = Kernel32.INSTANCE.OpenProcess(
                    WinNT.PROCESS_SET_QUOTA | WinNT.PROCESS_TERMINATE, false, (int) process.pid());
            if (procHandle == null) {
                Kernel32.INSTANCE.CloseHandle(job);
                return null;
            }
            try {
                // JOBOBJECT_EXTENDED_LIMIT_INFORMATION is 144 bytes on 64-bit Windows
                int structSize = Native.POINTER_SIZE == 8 ? 144 : 112;
                com.sun.jna.Memory mem = new com.sun.jna.Memory(structSize);
                mem.clear();
                // BasicLimitInformation.LimitFlags is at offset 16
                int flags = JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE
                        | JOB_OBJECT_LIMIT_ACTIVE_PROCESS
                        | JOB_OBJECT_LIMIT_PROCESS_MEMORY;
                mem.setInt(16, flags);
                // ActiveProcessLimit is at offset 24 (after BasicLimitInformation.Affinity/Priority/SchedulingClass)
                int activeProcOffset = Native.POINTER_SIZE == 8 ? 32 : 24;
                mem.setInt(activeProcOffset, Math.max(1, config.maxActiveProcesses()));
                // ProcessMemoryLimit is at offset 112 on x64 (88 on x86)
                int procMemOffset = Native.POINTER_SIZE == 8 ? 112 : 88;
                if (Native.POINTER_SIZE == 8) {
                    mem.setLong(procMemOffset, config.maxMemoryBytes());
                } else {
                    mem.setInt(procMemOffset, (int) Math.min(Integer.MAX_VALUE, config.maxMemoryBytes()));
                }
                JobKernel32.INSTANCE.SetInformationJobObject(
                        job, JOB_OBJECT_EXTENDED_LIMIT_INFO_CLASS, mem, structSize);

                if (JobKernel32.INSTANCE.AssignProcessToJobObject(job, procHandle)) {
                    return job;
                }
            } finally {
                Kernel32.INSTANCE.CloseHandle(procHandle);
            }
            Kernel32.INSTANCE.CloseHandle(job);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void killProcessTree(Process process) {
        try {
            process.descendants().forEach(ph -> {
                try { ph.destroyForcibly(); } catch (Throwable ignored) {}
            });
            process.destroyForcibly();
        } catch (Throwable ignored) {
        }
    }

    private static final class BoundedCollector implements Runnable {
        private final InputStream in;
        private final int maxBytes;
        private final ByteArrayOutputStream buf = new ByteArrayOutputStream();
        private boolean truncated = false;

        BoundedCollector(InputStream in, int maxBytes) {
            this.in = in;
            this.maxBytes = maxBytes;
        }

        @Override
        public void run() {
            byte[] chunk = new byte[4096];
            try (InputStream stream = in) {
                int n;
                while ((n = stream.read(chunk)) != -1) {
                    int remaining = maxBytes - buf.size();
                    if (remaining > 0) {
                        buf.write(chunk, 0, Math.min(n, remaining));
                    }
                    if (n > remaining) {
                        truncated = true;
                    }
                }
            } catch (IOException ignored) {
            }
        }

        String text() {
            String s = buf.toString(StandardCharsets.UTF_8);
            return truncated ? s + "\n... [output truncated at " + (maxBytes / 1024) + " KB limit]" : s;
        }
    }
}
