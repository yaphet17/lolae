package io.lolae.api.run;

/** The fixed agent pipeline (A0 orchestrates A1→A5); A6 Prep runs on its own scheduled trigger. */
public enum PipelineAgent {
    ORCHESTRATOR,
    ANALYST,
    RESEARCHER,
    MEMORY,
    BACKLOG,
    BRIEFING,
    PREP
}
