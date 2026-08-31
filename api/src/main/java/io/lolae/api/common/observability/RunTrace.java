package io.lolae.api.common.observability;

import org.slf4j.MDC;

import java.util.UUID;

/** Binds run/tenant/agent ids to the logging MDC so a run's log lines pull up as one chain. */
public final class RunTrace {

    public static final String RUN = "run";
    public static final String TENANT = "tenant";
    public static final String AGENT = "agent";

    private RunTrace() {
    }

    public static Scope run(UUID runId, String tenantId) {
        Scope restoreRun = bind(RUN, runId.toString());
        Scope restoreTenant = bind(TENANT, tenantId);
        return () -> {
            restoreTenant.close();
            restoreRun.close();
        };
    }

    public static Scope agent(String name) {
        return bind(AGENT, name);
    }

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

    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
