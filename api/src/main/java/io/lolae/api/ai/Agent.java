package io.lolae.api.ai;

import io.lolae.api.common.observability.RunTrace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Base for every fleet agent (A1–A6): a typed contract ({@code I} in, {@code O} out) wrapped with the
 * tracing hooks the observability story needs (NFR-4 — per-agent-step structured logging with timing).
 * The real Gemini transport lives behind the {@link LanguageModel} port and, for agents that call a
 * model, the ADK adapter under {@code integration/vertex}; deterministic agents (e.g. Memory) simply
 * do not touch the model. Orchestration wraps {@link #invoke} in its own skip-and-log (NFR-3).
 */
public abstract class Agent<I, O> {

    private static final Logger log = LoggerFactory.getLogger(Agent.class);

    /** Stable agent name for logs/traces (e.g. {@code "analyst"}). */
    public abstract String name();

    /** The agent's work. Implementations stay side-effect-focused; tracing is handled by {@link #invoke}. */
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
