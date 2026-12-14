package com.examworkspace.monitor;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Centralized readiness tracker for mandatory examination security controls.
 * Distinguishes READY, DEGRADED, and FAILED states so the system never silently
 * treats a failed security control as secure.
 */
public final class SecurityReadinessService {

    public enum Status {
        NOT_INITIALIZED,
        INITIALIZING,
        READY,
        DEGRADED,
        FAILED,
        STOPPED
    }

    public enum Component {
        KEYBOARD_HOOK,
        FOREGROUND_MONITOR,
        BROWSER_POLICY,
        BROWSER_URL_AGENT,
        LOCAL_LOCK_STORE
    }

    public record ComponentState(Status status, String detail, long updatedAtMs) {
    }

    private static final Map<Component, ComponentState> STATES = new ConcurrentHashMap<>();

    static {
        reset();
    }

    private SecurityReadinessService() {
    }

    public static void reset() {
        long now = System.currentTimeMillis();
        for (Component c : Component.values()) {
            STATES.put(c, new ComponentState(Status.NOT_INITIALIZED, "", now));
        }
    }

    public static void report(Component component, Status status, String detail) {
        if (component == null || status == null) {
            return;
        }
        STATES.put(component, new ComponentState(status, detail == null ? "" : detail, System.currentTimeMillis()));
    }

    public static ComponentState stateOf(Component component) {
        return STATES.getOrDefault(component, new ComponentState(Status.NOT_INITIALIZED, "", 0L));
    }

    public static Status overallStatus() {
        boolean anyFailed = false;
        boolean anyDegraded = false;
        boolean anyInitializing = false;
        boolean allStoppedOrUninit = true;

        for (ComponentState s : STATES.values()) {
            switch (s.status()) {
                case FAILED -> {
                    anyFailed = true;
                    allStoppedOrUninit = false;
                }
                case DEGRADED -> {
                    anyDegraded = true;
                    allStoppedOrUninit = false;
                }
                case INITIALIZING -> {
                    anyInitializing = true;
                    allStoppedOrUninit = false;
                }
                case READY -> allStoppedOrUninit = false;
                case NOT_INITIALIZED, STOPPED -> { }
            }
        }
        if (anyFailed) return Status.FAILED;
        if (anyDegraded) return Status.DEGRADED;
        if (anyInitializing) return Status.INITIALIZING;
        if (allStoppedOrUninit) return Status.NOT_INITIALIZED;
        return Status.READY;
    }

    public static Map<Component, ComponentState> snapshot() {
        return new EnumMap<>(STATES);
    }
}
