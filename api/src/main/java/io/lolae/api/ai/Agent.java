package io.lolae.api.ai;

import io.lolae.api.common.observability.RunTrace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Base for every fleet agent: a typed contract wrapped with per-step tracing and timing. */
public abstract class Agent<I, O> {

    private static final Logger log = LoggerFactory.getLogger(Agent.class);

    public abstract String name();

    protected abstract O run(I input);

    public final O invoke(I input) {
        try (RunTrace.Scope scope = RunTrace.agent(name())) {
            long startNanos = System.nanoTime();
            log.info("agent={} step=start", name());
            O output = run(input);
            long millis = (System.nanoTime() - startNanos) / 1_000_000;
            log.info("agent={} step=done durationMs={}", name(), millis);
            return output;
        }
    }
}
