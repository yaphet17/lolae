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
        MDC.put(RUN, runId.toString());
        if (tenantId != null) {
            MDC.put(TENANT, tenantId);
        }
        return () -> {
            MDC.remove(RUN);
            MDC.remove(TENANT);
        };
    }

    /** Binds the agent name for one agent step, restoring any prior value on close. */
    public static Scope agent(String name) {
        String previous = MDC.get(AGENT);
        MDC.put(AGENT, name);
        return () -> {
            if (previous == null) {
                MDC.remove(AGENT);
            } else {
                MDC.put(AGENT, previous);
            }
        };
    }

    /** An MDC binding scoped to a try-with-resources block; {@link #close()} never throws. */
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
