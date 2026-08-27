package io.lolae.api.messaging;

/**
 * Domain-owned port for posting to the team's chat (DC-2). Shared by the Briefing (A5) and Prep (A6)
 * agents; the Slack adapter lives in {@code integration/slack}. The {@code log} adapter is the default
 * and is what {@code DRY_RUN} binds. {@link #simulated()} lets a caller record the resulting action as
 * simulated without branching on a flag (DC-3, FR-5.3).
 */
public interface TeamMessenger {

    /** Posts a vendor-neutral {@link TeamMessage} to {@code channel} and returns a reference to it. */
    MessageRef post(String channel, TeamMessage message);

    /** True when this adapter only simulates the post (the DRY_RUN log adapter); a real adapter returns false. */
    default boolean simulated() {
        return false;
    }

    record MessageRef(String channel, String ref, String url) {
    }
}
