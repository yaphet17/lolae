package io.lolae.api.common.observability;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * Per-run / per-agent log correlation (NFR-4): binds the run (and tenant) id to the logging MDC so every
 * log line emitted while the pipeline runs — orchestrator, agents, and the vendor adapters underneath —
 * carries {@code run=} and pulls up as one reasoning chain in Cloud Logging ({@code jsonPayload.run="…"}).
 * Only ids are ever placed on the MDC; transcript content never is (NFR-5).
 */
public final class RunTrace {

    public static final String RUN = "run";
    public static final String TENANT = "tenant";
    public static final String AGENT = "agent";

    private RunTrace() {
    }

    /** Binds the run (and, when present, tenant) id for the enclosing pipeline execution. */
    public static Scope run(UUID runId, String tenantId) {
        Scope restoreRun = bind(RUN, runId.toString());
        Scope restoreTenant = bind(TENANT, tenantId);
        return () -> {
            restoreTenant.close();
            restoreRun.close();
        };
    }

    /** Binds the agent name for one agent step, restoring any prior value on close. */
    public static Scope agent(String name) {
        return bind(AGENT, name);
    }

    /** Puts {@code value} on the MDC (removing the key when {@code value} is null) and returns a scope
     * that restores whatever was there before — so nested binds of the same key don't clobber each other. */
    private static Scope bind(String key, String value) {
        String previous = MDC.get(key);
        if (value == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, value);
        }
        return () -> {
            if (previous == null) {
                MDC.remove(key);
            } else {
                MDC.put(key, previous);
            }
        };
    }

    /** An MDC binding scoped to a try-with-resources block; {@link #close()} never throws. */
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
