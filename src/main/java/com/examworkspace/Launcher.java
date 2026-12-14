package com.examworkspace;

/**
 * Non-Application entry point for packaged/classpath launches (jpackage).
 * JavaFX refuses to launch a main class that directly extends {@code Application}
 * when loaded from the classpath; delegating from a plain {@code main} avoids that.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        ExamWorkspaceApp.main(args);
    }
}
